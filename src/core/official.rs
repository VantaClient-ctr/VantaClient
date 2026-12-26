//! Granie na koncie premium przez oficjalny launcher Minecrafta.
//! Vanta przygotowuje wersję, Fabric i mody, a konto obsługuje wyłącznie oficjalny launcher.
use super::install::fabric_profile;
use super::model::{write_atomic, Instance, Loader, Paths};
use super::net::safe_join;
use anyhow::{bail, Context, Result};
use serde_json::{json, Value};
use std::path::{Path, PathBuf};
use std::process::Command;

/// Launcher ze sklepu Microsoft i ten z minecraft.net trzymają listę gier w osobnych plikach.
const PROFILES: [&str; 2] = ["launcher_profiles.json", "launcher_profiles_microsoft_store.json"];

pub fn game_root() -> PathBuf {
    let home = |v: &str| std::env::var_os(v).map(PathBuf::from).unwrap_or_default();
    if cfg!(windows) {
        home("APPDATA").join(".minecraft")
    } else if cfg!(target_os = "macos") {
        home("HOME").join("Library/Application Support/minecraft")
    } else {
        home("HOME").join(".minecraft")
    }
}

/// Otwarty launcher przy zamykaniu nadpisuje swoją listę, więc nasz wpis by zniknął.
pub fn is_running() -> bool {
    let mut sys = sysinfo::System::new();
    sys.refresh_processes(sysinfo::ProcessesToUpdate::All, true);
    sys.processes().values().any(|p| {
        let n = p.name().to_string_lossy().to_lowercase();
        matches!(n.as_str(), "minecraft.exe" | "minecraftlauncher.exe" | "minecraft-launc" | "minecraft-launcher")
    })
}

/// Z pliku kont czytamy wyłącznie nick. Pola z tokenami są pomijane i nigdzie nie trafiają.
#[derive(serde::Deserialize)]
#[serde(rename_all = "camelCase")]
struct Accounts {
    #[serde(default)]
    accounts: std::collections::HashMap<String, Account>,
    #[serde(default)]
    active_account_local_id: Option<String>,
}
#[derive(serde::Deserialize)]
#[serde(rename_all = "camelCase")]
struct Account {
    minecraft_profile: Option<Profile>,
}
#[derive(serde::Deserialize)]
struct Profile {
    name: String,
}

/// Nick konta zalogowanego w oficjalnym launcherze.
pub fn account(root: &Path) -> Option<String> {
    let mut files: Vec<_> = ["launcher_accounts.json", "launcher_accounts_microsoft_store.json"]
        .iter()
        .map(|f| root.join(f))
        .filter_map(|p| Some((p.metadata().ok()?.modified().ok()?, p)))
        .collect();
    files.sort();
    files.iter().rev().find_map(|(_, p)| {
        let mut a: Accounts = serde_json::from_slice(&std::fs::read(p).ok()?).ok()?;
        let active = a.accounts.remove(&a.active_account_local_id?)?;
        active.minecraft_profile.map(|p| p.name).filter(|n| !n.is_empty())
    })
}

fn key(inst: &Instance) -> String {
    format!("vanta-{}", inst.id)
}

pub fn profile_name(inst: &Instance) -> String {
    format!("Vanta: {}", inst.name)
}

/// Dodaje instancję do listy gier w oficjalnym launcherze.
pub fn prepare(paths: &Paths, root: &Path, inst: &Instance, extra_jvm: &str) -> Result<()> {
    let files: Vec<PathBuf> = PROFILES.iter().map(|f| root.join(f)).filter(|p| p.exists()).collect();
    if files.is_empty() {
        bail!("Nie widzę oficjalnego launchera. Zainstaluj go z minecraft.net, zaloguj się i otwórz go raz");
    }
    let version = match inst.loader {
        Loader::Vanilla => inst.version.clone(),
        Loader::Fabric => {
            let profile = fabric_profile(&paths.versions().join(&inst.version), &inst.version)?;
            let id = profile["id"].as_str().context("Profil Fabric jest niekompletny")?.to_owned();
            let dir = safe_join(&root.join("versions"), &id)?;
            write_atomic(&dir.join(format!("{id}.json")), &serde_json::to_vec_pretty(&profile)?)?;
            let jar = dir.join(format!("{id}.jar"));
            if !jar.exists() {
                std::fs::write(jar, b"")?; // Launcher oczekuje tego pliku, instalator Fabric też tworzy pusty.
            }
            id
        }
    };
    let game_dir = paths.game_dir(inst);
    std::fs::create_dir_all(&game_dir)?;
    let args = format!("-Xmx{}M -XX:+UseG1GC -XX:MaxGCPauseMillis=40 {}", inst.ram_mb, extra_jvm.trim());
    let now = iso(std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH)?.as_secs());
    for file in files {
        edit(&file, |profiles| {
            let old = &profiles[key(inst)]["created"];
            let created = if old.is_string() { old.clone() } else { json!(now) };
            profiles[key(inst)] = json!({
                "name": profile_name(inst),
                "type": "custom",
                "created": created,
                "lastUsed": now,
                "icon": format!("data:image/png;base64,{}", base64(include_bytes!("../../assets/icon-128.png"))),
                "lastVersionId": version,
                "gameDir": game_dir.to_string_lossy(),
                "javaArgs": args.trim(),
            });
        })?;
    }
    Ok(())
}

/// Usuwa wpis skasowanej instancji. Inne gry na liście zostają nietknięte.
pub fn forget(root: &Path, inst: &Instance) -> Result<()> {
    for file in PROFILES.iter().map(|f| root.join(f)).filter(|p| p.exists()) {
        edit(&file, |profiles| {
            if let Some(m) = profiles.as_object_mut() {
                m.remove(&key(inst));
            }
        })?;
    }
    Ok(())
}

fn edit(file: &Path, change: impl FnOnce(&mut Value)) -> Result<()> {
    let raw = std::fs::read(file)?;
    // Uszkodzonego pliku nie ruszamy, żeby nie skasować cudzych ustawień.
    let mut v: Value = serde_json::from_slice(&raw).context("Lista gier oficjalnego launchera jest uszkodzona. Otwórz go i zamknij")?;
    if !v.is_object() {
        bail!("Lista gier oficjalnego launchera jest uszkodzona. Otwórz go i zamknij");
    }
    let backup = file.with_extension("json.vanta-kopia");
    if !backup.exists() {
        std::fs::write(backup, &raw)?;
    }
    if !v["profiles"].is_object() {
        v["profiles"] = json!({});
    }
    change(&mut v["profiles"]);
    write_atomic(file, &serde_json::to_vec_pretty(&v)?)
}

pub fn open_launcher() -> Result<()> {
    let mut cmd;
    if cfg!(windows) {
        let classic = std::env::var_os("ProgramFiles(x86)")
            .map(|p| PathBuf::from(p).join("Minecraft Launcher").join("MinecraftLauncher.exe"))
            .filter(|p| p.exists());
        cmd = match classic {
            Some(p) => Command::new(p),
            None => {
                let mut c = Command::new("explorer.exe");
                c.arg("shell:AppsFolder\\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft");
                c
            }
        };
    } else if cfg!(target_os = "macos") {
        cmd = Command::new("open");
        cmd.args(["-a", "Minecraft"]);
    } else {
        cmd = Command::new("minecraft-launcher");
    }
    cmd.spawn().context("Nie udało się otworzyć oficjalnego launchera. Otwórz go ręcznie")?;
    Ok(())
}

fn base64(data: &[u8]) -> String {
    const ABC: &[u8; 64] = b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    let mut out = String::with_capacity(data.len() * 4 / 3 + 4);
    for c in data.chunks(3) {
        let n = (c[0] as u32) << 16 | (*c.get(1).unwrap_or(&0) as u32) << 8 | *c.get(2).unwrap_or(&0) as u32;
        for i in 0..4 {
            out.push(if i <= c.len() { ABC[(n >> (18 - 6 * i) & 63) as usize] as char } else { '=' });
        }
    }
    out
}

/// Sekundy od 1970 roku jako data ISO 8601.
fn iso(secs: u64) -> String {
    let (z, s) = (secs as i64 / 86400 + 719_468, secs % 86400);
    let era = z / 146_097;
    let doe = z - era * 146_097;
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let (d, m) = (doy - (153 * mp + 2) / 5 + 1, if mp < 10 { mp + 3 } else { mp - 9 });
    let y = yoe + era * 400 + (m <= 2) as i64;
    format!("{y:04}-{m:02}-{d:02}T{:02}:{:02}:{:02}.000Z", s / 3600, s / 60 % 60, s % 60)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn formats() {
        assert_eq!(iso(0), "1970-01-01T00:00:00.000Z");
        assert_eq!(iso(1_709_210_096), "2024-02-29T12:34:56.000Z");
        assert_eq!((base64(b"M"), base64(b"Ma"), base64(b"Man")), ("TQ==".into(), "TWE=".into(), "TWFu".into()));
    }

    #[test]
    fn reads_only_the_nick() {
        let dir = std::env::temp_dir().join(format!("vanta-account-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        assert_eq!(account(&dir), None);
        let file = dir.join("launcher_accounts_microsoft_store.json");
        std::fs::write(&file, r#"{"accounts":{},"activeAccountLocalId":""}"#).unwrap();
        assert_eq!(account(&dir), None);
        std::fs::write(&file, r#"{"accounts":{"a":{"accessToken":"x","minecraftProfile":{"id":"1","name":"Milek"}},"b":{}},"activeAccountLocalId":"a"}"#).unwrap();
        assert_eq!(account(&dir).as_deref(), Some("Milek"));
        std::fs::remove_dir_all(dir).unwrap();
    }

    #[test]
    fn keeps_other_games() {
        let dir = std::env::temp_dir().join(format!("vanta-profile-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let file = dir.join(PROFILES[1]);
        std::fs::write(&file, r#"{"profiles":{"moja":{"name":"Moja gra"}},"settings":{"locale":"pl-pl"},"version":4}"#).unwrap();
        let paths = Paths::new(dir.join("vanta"));
        let i = Instance::new("Test", "1.21.4", Loader::Vanilla, 2048);
        prepare(&paths, &dir, &i, "").unwrap();
        prepare(&paths, &dir, &i, "-Da=1").unwrap();
        let v: Value = serde_json::from_slice(&std::fs::read(&file).unwrap()).unwrap();
        assert_eq!(v["profiles"].as_object().unwrap().len(), 2);
        assert_eq!((&v["profiles"]["moja"]["name"], &v["settings"]["locale"]), (&json!("Moja gra"), &json!("pl-pl")));
        assert_eq!(v["profiles"][key(&i)]["lastVersionId"], "1.21.4");
        assert!(v["profiles"][key(&i)]["javaArgs"].as_str().unwrap().ends_with("-Da=1"));
        forget(&dir, &i).unwrap();
        let v: Value = serde_json::from_slice(&std::fs::read(&file).unwrap()).unwrap();
        assert_eq!(v["profiles"].as_object().unwrap().len(), 1);
        std::fs::write(&file, "zepsuty").unwrap();
        assert!(prepare(&paths, &dir, &i, "").is_err());
        assert_eq!(std::fs::read(&file).unwrap(), b"zepsuty");
        std::fs::remove_dir_all(dir).unwrap();
    }
}
