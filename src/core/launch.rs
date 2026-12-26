//! Składanie argumentów i uruchamianie gry.
use super::auth::Session;
use super::install::{allowed, Features, Installed};
use super::model::{Instance, Paths};
use anyhow::{Context, Result};
use serde_json::Value;
use std::process::{Child, Command, Stdio};

fn flatten(args: &[Value], f: Features) -> Vec<String> {
    let mut out = Vec::new();
    for a in args {
        match a {
            Value::String(s) => out.push(s.clone()),
            Value::Object(o) if allowed(o.get("rules"), f) => match &o["value"] {
                Value::String(s) => out.push(s.clone()),
                Value::Array(v) => out.extend(v.iter().filter_map(|x| x.as_str().map(str::to_owned))),
                _ => {}
            },
            _ => {}
        }
    }
    out
}

/// Nick widoczny w demo. Minecraft przyjmuje od 3 do 16 liter, cyfr i podkreśleń.
pub fn demo_nick(name: &str) -> String {
    let n = name.trim();
    let ok = (3..=16).contains(&n.len()) && n.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'_');
    if ok { n.to_owned() } else { "Player".to_owned() }
}

/// Bez sesji gra startuje w oficjalnym trybie demo.
pub fn command_line(
    paths: &Paths,
    inst: &Instance,
    game: &Installed,
    session: Option<&Session>,
    server: Option<&str>,
    extra_jvm: &str,
    demo_name: &str,
) -> Vec<String> {
    let f = Features { demo: session.is_none(), quick_server: server.is_some() };
    let sep = if cfg!(windows) { ";" } else { ":" };
    let cp = game.classpath.iter().map(|p| p.to_string_lossy()).collect::<Vec<_>>().join(sep);
    let game_dir = paths.game_dir(inst);
    let vars: Vec<(&str, String)> = vec![
        ("auth_player_name", session.map_or_else(|| demo_nick(demo_name), |s| s.name.clone())),
        ("version_name", game.version_name.clone()),
        ("game_directory", game_dir.to_string_lossy().into()),
        ("assets_root", paths.assets().to_string_lossy().into()),
        ("game_assets", game.assets_dir.to_string_lossy().into()),
        ("assets_index_name", game.asset_index.clone()),
        ("auth_uuid", session.map_or("0".repeat(32), |s| s.uuid.clone())),
        ("auth_access_token", session.map_or("0".into(), |s| s.token.clone())),
        ("auth_session", session.map_or("0".into(), |s| s.token.clone())),
        ("clientid", String::new()),
        ("auth_xuid", String::new()),
        ("user_type", "msa".into()),
        ("user_properties", "{}".into()),
        ("version_type", game.version_type.clone()),
        ("quickPlayMultiplayer", server.unwrap_or("").into()),
        ("natives_directory", game.natives.to_string_lossy().into()),
        ("launcher_name", "VantaClient".into()),
        ("launcher_version", env!("CARGO_PKG_VERSION").into()),
        ("library_directory", paths.libraries().to_string_lossy().into()),
        ("classpath_separator", sep.into()),
        ("classpath", cp.clone()),
    ];
    let fill = |s: String| vars.iter().fold(s, |s, (k, v)| s.replace(&format!("${{{k}}}"), v));

    // Połowa pamięci od razu, żeby gra nie ścinała przy jej powiększaniu.
    let mut out = vec![format!("-Xmx{}M", inst.ram_mb), format!("-Xms{}M", (inst.ram_mb / 2).max(512).min(inst.ram_mb))];
    // Te same ustawienia sprzątania pamięci, których używa oficjalny launcher: krótsze i rzadsze przerwy.
    out.extend([
        "-XX:+UnlockExperimentalVMOptions",
        "-XX:+UseG1GC",
        "-XX:G1NewSizePercent=20",
        "-XX:G1ReservePercent=20",
        "-XX:MaxGCPauseMillis=50",
        "-XX:G1HeapRegionSize=32M",
        "-XX:+PerfDisableSharedMem",
        "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
        "-Dstderr.encoding=UTF-8",
    ].map(String::from));
    out.extend(extra_jvm.split_whitespace().map(str::to_owned));
    out.extend(game.log_arg.clone());
    if game.jvm_args.is_empty() {
        out.push(format!("-Djava.library.path={}", game.natives.to_string_lossy()));
        out.extend(["-cp".into(), cp]);
    } else {
        out.extend(flatten(&game.jvm_args, f).into_iter().map(fill));
        if !out.iter().any(|a| a == "-cp") {
            out.extend(["-cp".into(), cp]); // Profil Fabric dla starych wersji ma tylko własne argumenty.
            out.push(format!("-Djava.library.path={}", game.natives.to_string_lossy()));
        }
    }
    out.push(game.main_class.clone());
    if let Some(legacy) = &game.legacy_args {
        out.extend(legacy.split_whitespace().map(|s| fill(s.to_owned())));
        if session.is_none() {
            out.push("--demo".into());
        }
    }
    out.extend(flatten(&game.game_args, f).into_iter().map(fill));
    if let Some(addr) = server {
        if !out.iter().any(|a| a.starts_with("--quickPlayMultiplayer")) {
            // Wersje przed 1.20 mają starsze argumenty.
            let (host, port) = super::ping::split_address(addr);
            out.extend(["--server".into(), host, "--port".into(), port.unwrap_or(25565).to_string()]);
        }
    }
    out
}

/// Na laptopach Windows potrafi uruchomić Javę na słabszej, wbudowanej karcie. Prosimy o mocniejszą,
/// tak samo jak w Ustawieniach pod „Grafika”. Wybór gracza, jeśli już jest, zostaje.
#[cfg(windows)]
fn prefer_fast_gpu(java: &std::path::Path) {
    use std::os::windows::process::CommandExt;
    const KEY: &str = r"HKCU\Software\Microsoft\DirectX\UserGpuPreferences";
    let java = java.to_string_lossy().into_owned();
    let reg = |args: &[&str]| {
        Command::new("reg").args(args).creation_flags(0x0800_0000).stdout(Stdio::null()).stderr(Stdio::null()).status().is_ok_and(|s| s.success())
    };
    if !reg(&["query", KEY, "/v", &java]) {
        reg(&["add", KEY, "/v", &java, "/t", "REG_SZ", "/d", "GpuPreference=2;", "/f"]);
    }
}

pub fn spawn(paths: &Paths, inst: &Instance, game: &Installed, args: &[String]) -> Result<Child> {
    let dir = paths.game_dir(inst);
    std::fs::create_dir_all(&dir)?;
    let mut c = Command::new(&game.java);
    c.args(args).current_dir(dir).stdin(Stdio::null()).stdout(Stdio::piped()).stderr(Stdio::piped());
    #[cfg(windows)]
    {
        use std::os::windows::process::CommandExt;
        c.creation_flags(0x0800_0000 | 0x0000_8000); // Bez okna konsoli i z trochę wyższym priorytetem niż programy w tle.
        prefer_fast_gpu(&game.java);
    }
    c.spawn().context("Java nie chce się uruchomić. Usuń folder „java” w danych launchera i spróbuj ponownie")
}
