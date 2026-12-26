//! Pełna ścieżka na lokalnym serwerze: instalacja, Fabric, mody, logowanie, ping i start gry.
//! Wymaga pythona i JDK, dlatego uruchamia się na życzenie: cargo test -- --ignored
use std::io::{BufRead, BufReader, Read};
use std::process::{Child, Command, Stdio};
use std::sync::atomic::AtomicBool;
use vanta::core::{auth, client, install, launch, model::*, mods, ping};

struct Kill(Child);
impl Drop for Kill {
    fn drop(&mut self) {
        let _ = self.0.kill();
    }
}

fn run(paths: &Paths, inst: &Instance, s: Option<&auth::Session>, server: Option<&str>) -> (String, install::Installed) {
    let game = install::install(paths, inst, &AtomicBool::new(false), &|_, p| assert!((0.0..=1.0).contains(&p))).unwrap();
    let args = launch::command_line(paths, inst, &game, s, server, "-Dmoje=1", "Milek_2");
    assert!(!args.iter().any(|a| a.contains("${")), "niewypełniona zmienna: {args:?}");
    let mut c = launch::spawn(paths, inst, &game, &args).unwrap();
    let mut out = String::new();
    c.stdout.take().unwrap().read_to_string(&mut out).unwrap();
    assert!(c.wait().unwrap().success(), "{out}");
    (out, game)
}

#[test]
#[ignore]
fn everything() {
    let port = 8155;
    let mut srv = Kill(
        Command::new("python3").args(["tests/mock/server.py", &port.to_string()]).stdout(Stdio::piped()).spawn().unwrap(),
    );
    let mut line = String::new();
    BufReader::new(srv.0.stdout.take().unwrap()).read_line(&mut line).unwrap();
    std::env::set_var("VANTA_TEST_SERVER", format!("http://127.0.0.1:{port}"));
    let root = std::env::temp_dir().join(format!("vanta-test-{}", std::process::id()));
    let paths = Paths::new(root.clone());

    // Bez konta: demo, bez modów.
    let v = Instance::new("Zwykła żółć", "1.21.4", Loader::Vanilla, 1024);
    let (out, _) = run(&paths, &v, None, None);
    assert!(out.contains("Milek_2"), "{out}");
    assert_eq!(launch::demo_nick("zły nick"), "Player");
    assert!(out.contains("ARG=--demo") && out.contains("ARG=1.21.4") && out.contains("asm-9.6.jar"), "{out}");
    assert!(!out.contains("obcy"), "biblioteka innego systemu trafiła do gry");

    // Logowanie w przeglądarce: obce zapytanie jest pomijane, właściwe kończy logowanie.
    let flow = auth::begin("id").unwrap();
    let part = |k: &str| flow.url.split(['?', '&']).find_map(|p| p.strip_prefix(k)).unwrap().to_owned();
    let (state, back) = (part("state="), part("redirect_uri=").replace("%3A", ":").replace("%2F", "/"));
    let browser = std::thread::spawn(move || {
        let get = |q: String| ureq::get(&format!("{back}/{q}")).call().map(|r| r.into_string().unwrap());
        assert!(get("favicon.ico".into()).is_err());
        assert!(get("?code=zly&state=obcy".into()).is_err());
        assert!(get(format!("?code=dobry&state={state}")).unwrap().contains("Gotowe"));
    });
    let s = auth::finish(&paths, "id", &flow, &AtomicBool::new(false)).unwrap();
    browser.join().unwrap();
    let flow = auth::begin("id").unwrap();
    assert!(auth::finish(&paths, "id", &flow, &AtomicBool::new(true)).is_err());
    assert_eq!(auth::restore(&paths, "id").unwrap().unwrap().name, s.name);

    // Fabric z kontem i dołączaniem do serwera. Biblioteka Fabric zastępuje starszą.
    let f = Instance::new("Fabric", "1.21.4", Loader::Fabric, 1024);
    let (out, _) = run(&paths, &f, Some(&s), Some("127.0.0.1:25599"));
    for want in ["Fabric Loader", "ARG=VantaGracz", "ARG=--quickPlayMultiplayer", "ARG=127.0.0.1:25599", "asm-9.7.jar", "fabric-loader-0.16-1.21.4"] {
        assert!(out.contains(want), "brak {want}: {out}");
    }
    assert!(!out.contains("--demo") && !out.contains("asm-9.6.jar"), "{out}");

    // Mody: zależności, brakujące wydania, ponowna instalacja, wyłączanie.
    let dir = paths.game_dir(&f).join("mods");
    let no = AtomicBool::new(false);
    assert_eq!(mods::install(&dir, &["iris"], "1.21.4", &no).unwrap().0, 2);
    let (n, missing) = mods::install(&dir, mods::FPS_PACK, "1.21.4", &no).unwrap();
    assert_eq!((n, missing), (5, vec!["modernfix".to_owned()]));
    assert_eq!(mods::install(&dir, &["iris"], "1.21.4", &no).unwrap().0, 0);
    mods::toggle(&mods::local(&dir)[0]).unwrap();
    assert_eq!(mods::local(&dir).iter().filter(|m| !m.enabled).count(), 1);
    assert_eq!(mods::registry(&dir).len(), 7);

    // Klient Vanty: dodanie z Fabric API, usunięcie po wyłączeniu i brak w innych wersjach.
    let mut c = f.clone();
    assert!(client::sync(&dir, &c, &no).unwrap() && dir.join("vanta-klient.jar").exists());
    assert!(mods::registry(&dir).contains_key("fabric-api"));
    c.vanta = false;
    assert!(!client::sync(&dir, &c, &no).unwrap() && !dir.join("vanta-klient.jar").exists());
    c.vanta = true;
    c.version = "1.20.1".into();
    assert!(!client::sync(&dir, &c, &no).unwrap());

    let p = ping::ping("127.0.0.1:25599").unwrap();
    assert_eq!((p.online, p.max, p.motd.as_str()), (37, 200, "Survival bez cheatów, wstęp wolny"));

    // Uszkodzony plik zostaje pobrany ponownie.
    let jar = paths.versions().join("1.21.4/1.21.4.jar");
    std::fs::write(&jar, b"zepsuty").unwrap();
    run(&paths, &v, None, None);
    let _ = std::fs::remove_dir_all(root);
}
