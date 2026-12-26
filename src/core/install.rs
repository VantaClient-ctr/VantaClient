//! Instalacja wersji gry: plik wersji, biblioteki, zasoby, Java i Fabric.
use super::model::{write_atomic, Instance, Loader, Paths};
use super::net::{download_all, get_bytes, get_json, safe_join, Job};
use anyhow::{bail, Context, Result};
use serde::{Deserialize, Serialize};
use serde_json::Value;
use std::collections::{BTreeMap, HashMap};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering::Relaxed};

const MANIFEST: &str = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
const JAVA_INDEX: &str =
    "https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";
const FABRIC: &str = "https://meta.fabricmc.net/v2/versions/loader";

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct VersionEntry {
    pub id: String,
    #[serde(rename = "type")]
    pub kind: String,
    pub url: String,
    #[serde(default)]
    pub sha1: Option<String>,
}

#[derive(Serialize, Deserialize)]
struct Manifest {
    versions: Vec<VersionEntry>,
}

/// Lista wersji. Bez internetu używa ostatnio zapisanej.
pub fn versions(paths: &Paths) -> Result<Vec<VersionEntry>> {
    match get_json::<Manifest>(MANIFEST) {
        Ok(m) => {
            let _ = paths.save("versions.json", &m);
            Ok(m.versions)
        }
        Err(e) => paths.load::<Manifest>("versions.json").map(|m| m.versions).ok_or(e),
    }
}

pub const OS_NAME: &str = if cfg!(windows) {
    "windows"
} else if cfg!(target_os = "macos") {
    "osx"
} else {
    "linux"
};

#[derive(Clone, Copy, Default)]
pub struct Features {
    pub demo: bool,
    pub quick_server: bool,
}

/// Ocena reguł `rules` z pliku wersji Mojangu.
pub fn allowed(rules: Option<&Value>, f: Features) -> bool {
    let Some(rules) = rules.and_then(Value::as_array) else { return true };
    let mut ok = false;
    for r in rules {
        let os = &r["os"];
        let os_ok = os["name"].as_str().is_none_or(|n| n == OS_NAME)
            && os["arch"].as_str().is_none_or(|a| (a == "x86") == cfg!(target_arch = "x86"))
            // Pole "version" odróżnia tylko Windows 10+ i bardzo stare systemy macOS.
            && os["version"].as_str().is_none_or(|v| cfg!(windows) && v.contains("10"));
        let feat_ok = r["features"].as_object().is_none_or(|m| {
            m.iter().all(|(k, want)| {
                let have = match k.as_str() {
                    "is_demo_user" => f.demo,
                    "is_quick_play_multiplayer" => f.quick_server,
                    _ => false,
                };
                want.as_bool() == Some(have)
            })
        });
        if os_ok && feat_ok {
            ok = r["action"] == "allow";
        }
    }
    ok
}

/// `net.fabricmc:sponge-mixin:0.15` -> ścieżka w repozytorium Maven.
pub fn maven_path(name: &str) -> Option<String> {
    let (coords, ext) = name.split_once('@').unwrap_or((name, "jar"));
    let p: Vec<&str> = coords.split(':').collect();
    if p.len() < 3 {
        return None;
    }
    let class = p.get(3).map(|c| format!("-{c}")).unwrap_or_default();
    Some(format!("{}/{}/{}/{}-{}{class}.{ext}", p[0].replace('.', "/"), p[1], p[2], p[1], p[2]))
}

/// Klucz do usuwania duplikatów: ta sama biblioteka w innej wersji to wciąż ona.
fn lib_key(name: &str) -> String {
    let p: Vec<&str> = name.split(':').collect();
    format!("{}:{}:{}", p.first().unwrap_or(&""), p.get(1).unwrap_or(&""), p.get(3).unwrap_or(&""))
}

pub struct Installed {
    pub java: PathBuf,
    pub classpath: Vec<PathBuf>,
    pub natives: PathBuf,
    pub main_class: String,
    pub game_args: Vec<Value>,
    pub jvm_args: Vec<Value>,
    pub legacy_args: Option<String>,
    pub asset_index: String,
    pub assets_dir: PathBuf,
    pub version_name: String,
    pub version_type: String,
    pub log_arg: Option<String>,
}

pub type Progress<'a> = &'a (dyn Fn(&str, f32) + Sync);

fn cached_json(path: &Path, url: &str) -> Result<Value> {
    if let Some(v) = std::fs::read(path).ok().and_then(|b| serde_json::from_slice(&b).ok()) {
        return Ok(v);
    }
    let bytes = get_bytes(url, 64 << 20)?;
    let v = serde_json::from_slice(&bytes).with_context(|| format!("Nieczytelna odpowiedź z {url}"))?;
    write_atomic(path, &bytes)?;
    Ok(v)
}

fn job(d: &Value, path: PathBuf) -> Option<Job> {
    Some(Job {
        url: d["url"].as_str().filter(|u| !u.is_empty())?.to_owned(),
        path,
        sha1: d["sha1"].as_str().map(str::to_owned),
        size: d["size"].as_u64(),
    })
}

pub fn install(paths: &Paths, inst: &Instance, cancel: &AtomicBool, progress: Progress) -> Result<Installed> {
    let check = || if cancel.load(Relaxed) { bail!("Przerwano") } else { Ok(()) };
    progress("Sprawdzam wersję gry", 0.0);

    let vdir = paths.versions().join(&inst.version);
    let vjson = vdir.join(format!("{}.json", inst.version));
    let version: Value = if vjson.exists() {
        cached_json(&vjson, "")?
    } else {
        let list = versions(paths)?;
        let entry = list
            .iter()
            .find(|v| v.id == inst.version)
            .with_context(|| format!("Nie ma wersji {}. Wybierz inną w edycji instancji", inst.version))?;
        cached_json(&vjson, &entry.url)?
    };

    let fabric: Option<Value> = match inst.loader {
        Loader::Vanilla => None,
        Loader::Fabric => Some(fabric_profile(&vdir, &inst.version)?),
    };
    check()?;

    // Biblioteki: Fabric idzie pierwszy, więc wygrywa przy konflikcie wersji.
    let natives = vdir.join("natives");
    let mut jobs = Vec::new();
    let mut classpath = Vec::new();
    let mut native_zips = Vec::new();
    let mut seen: HashMap<String, ()> = HashMap::new();
    let empty = vec![];
    let fab_libs = fabric.as_ref().and_then(|f| f["libraries"].as_array()).unwrap_or(&empty);
    let van_libs = version["libraries"].as_array().unwrap_or(&empty);
    for lib in fab_libs.iter().chain(van_libs) {
        if !allowed(lib.get("rules"), Features::default()) {
            continue;
        }
        let name = lib["name"].as_str().unwrap_or("");
        let dl = &lib["downloads"];
        if let Some(classifier) = lib["natives"][OS_NAME].as_str() {
            let classifier = classifier.replace("${arch}", if cfg!(target_pointer_width = "64") { "64" } else { "32" });
            let c = &dl["classifiers"][&classifier];
            if let Some(p) = c["path"].as_str() {
                let path = safe_join(&paths.libraries(), p)?;
                jobs.extend(job(c, path.clone()));
                native_zips.push(path);
            }
        }
        let art = &dl["artifact"];
        let rel = art["path"].as_str().map(str::to_owned).or_else(|| maven_path(name));
        let Some(rel) = rel else { continue };
        if dl.is_object() && !art.is_object() {
            continue; // Sam pakiet natywny, bez jar-a.
        }
        if seen.insert(lib_key(name), ()).is_some() {
            continue;
        }
        let path = safe_join(&paths.libraries(), &rel)?;
        if art.is_object() {
            jobs.extend(job(art, path.clone()));
        } else {
            let base = lib["url"].as_str().unwrap_or("https://libraries.minecraft.net/");
            jobs.push(Job {
                url: format!("{}/{rel}", base.trim_end_matches('/')),
                path: path.clone(),
                sha1: lib["sha1"].as_str().map(str::to_owned),
                size: lib["size"].as_u64(),
            });
        }
        classpath.push(path);
    }

    let client = vdir.join(format!("{}.jar", inst.version));
    jobs.push(job(&version["downloads"]["client"], client.clone()).context("Ta wersja nie ma pliku klienta")?);
    classpath.push(client);

    // Konfiguracja logowania od Mojangu zawiera też poprawkę luki Log4Shell w starszych wersjach.
    let mut log_arg = None;
    let log = &version["logging"]["client"];
    if let (Some(id), Some(arg)) = (log["file"]["id"].as_str(), log["argument"].as_str()) {
        let path = safe_join(&paths.assets().join("log_configs"), id)?;
        log_arg = Some(arg.replace("${path}", &path.to_string_lossy()));
        jobs.extend(job(&log["file"], path));
    }

    download_all(jobs, cancel, &|d, t| progress("Pobieram grę i biblioteki", 0.02 + 0.28 * d as f32 / t as f32))?;

    std::fs::create_dir_all(&natives)?;
    for z in &native_zips {
        extract_natives(z, &natives)?;
    }
    check()?;

    // Java w wersji, której wymaga dana wersja gry.
    let component = version["javaVersion"]["component"].as_str().unwrap_or("jre-legacy");
    let java = install_java(paths, component, cancel, &|p| progress("Pobieram Javę", 0.30 + 0.25 * p))?;
    check()?;

    // Dźwięki, języki i inne zasoby.
    let index_id = version["assetIndex"]["id"].as_str().unwrap_or("legacy").to_owned();
    let index_path = safe_join(&paths.assets().join("indexes"), &format!("{index_id}.json"))?;
    let index = cached_json(&index_path, version["assetIndex"]["url"].as_str().unwrap_or(""))?;
    let objects = index["objects"].as_object().cloned().unwrap_or_default();
    let mut jobs = Vec::with_capacity(objects.len());
    for o in objects.values() {
        let hash = o["hash"].as_str().unwrap_or("");
        if hash.len() != 40 || !hash.bytes().all(|b| b.is_ascii_hexdigit()) {
            continue;
        }
        let rel = format!("{}/{hash}", &hash[..2]);
        jobs.push(Job {
            url: format!("https://resources.download.minecraft.net/{rel}"),
            path: paths.assets().join("objects").join(&hash[..2]).join(hash),
            sha1: Some(hash.to_owned()),
            size: o["size"].as_u64(),
        });
    }
    download_all(jobs, cancel, &|d, t| progress("Pobieram dźwięki i tekstury", 0.55 + 0.43 * d as f32 / t as f32))?;

    let mut assets_dir = paths.assets();
    let game_dir = paths.game_dir(inst);
    std::fs::create_dir_all(&game_dir)?;
    if index["virtual"] == true || index["map_to_resources"] == true {
        // Wersje sprzed 1.7.3 czytają zasoby pod zwykłymi nazwami.
        assets_dir = if index["virtual"] == true { paths.assets().join("virtual").join(&index_id) } else { game_dir.join("resources") };
        for (name, o) in &objects {
            let hash = o["hash"].as_str().unwrap_or("");
            let to = safe_join(&assets_dir, name)?;
            if hash.len() == 40 && !to.exists() {
                std::fs::create_dir_all(to.parent().unwrap())?;
                std::fs::copy(paths.assets().join("objects").join(&hash[..2]).join(hash), to)?;
            }
        }
    }

    let args = |v: &Value, k: &str| v["arguments"][k].as_array().cloned().unwrap_or_default();
    let (mut game_args, mut jvm_args) = (args(&version, "game"), args(&version, "jvm"));
    let mut main_class = version["mainClass"].as_str().context("Plik wersji nie podaje klasy startowej")?.to_owned();
    let mut version_name = inst.version.clone();
    if let Some(f) = &fabric {
        game_args.extend(args(f, "game"));
        jvm_args.extend(args(f, "jvm"));
        main_class = f["mainClass"].as_str().context("Profil Fabric jest niekompletny")?.to_owned();
        version_name = f["id"].as_str().unwrap_or(&inst.version).to_owned();
    }
    Ok(Installed {
        java,
        classpath,
        natives,
        main_class,
        game_args,
        jvm_args,
        legacy_args: version["minecraftArguments"].as_str().map(str::to_owned),
        asset_index: index_id,
        assets_dir,
        version_name,
        version_type: version["type"].as_str().unwrap_or("release").to_owned(),
        log_arg,
    })
}

pub fn fabric_profile(vdir: &Path, version: &str) -> Result<Value> {
    let path = vdir.join("fabric.json");
    if path.exists() {
        return cached_json(&path, "");
    }
    let list: Vec<Value> = get_json(&format!("{FABRIC}/{version}"))?;
    let loader = list
        .iter()
        .find(|l| l["loader"]["stable"] == true)
        .or(list.first())
        .and_then(|l| l["loader"]["version"].as_str())
        .with_context(|| format!("Fabric nie obsługuje jeszcze wersji {version}"))?;
    cached_json(&path, &format!("{FABRIC}/{version}/{loader}/profile/json"))
}

fn extract_natives(zip: &Path, to: &Path) -> Result<()> {
    let mut z = zip::ZipArchive::new(std::fs::File::open(zip)?)?;
    for i in 0..z.len() {
        let mut f = z.by_index(i)?;
        let Some(name) = f.enclosed_name() else { continue };
        if f.is_dir() || name.starts_with("META-INF") {
            continue;
        }
        let out = to.join(name);
        if out.metadata().is_ok_and(|m| m.len() == f.size()) {
            continue;
        }
        std::fs::create_dir_all(out.parent().unwrap())?;
        std::io::copy(&mut f, &mut std::fs::File::create(out)?)?;
    }
    Ok(())
}

fn java_platform() -> &'static str {
    match (OS_NAME, cfg!(target_arch = "aarch64"), cfg!(target_pointer_width = "64")) {
        ("windows", true, _) => "windows-arm64",
        ("windows", _, true) => "windows-x64",
        ("windows", _, _) => "windows-x86",
        ("osx", true, _) => "mac-os-arm64",
        ("osx", _, _) => "mac-os",
        (_, _, true) => "linux",
        _ => "linux-i386",
    }
}

fn install_java(paths: &Paths, component: &str, cancel: &AtomicBool, progress: &(dyn Fn(f32) + Sync)) -> Result<PathBuf> {
    let dir = safe_join(&paths.java(), component)?;
    let exe = dir.join(match OS_NAME {
        "windows" => "bin/javaw.exe",
        "osx" => "jre.bundle/Contents/Home/bin/java",
        _ => "bin/java",
    });
    let mark = dir.join(".gotowe");
    if mark.exists() && exe.exists() {
        return Ok(exe);
    }
    let index: BTreeMap<String, BTreeMap<String, Vec<Value>>> = get_json(JAVA_INDEX)?;
    let url = index
        .get(java_platform())
        .and_then(|p| p.get(component))
        .and_then(|v| v.first())
        .and_then(|v| v["manifest"]["url"].as_str())
        .with_context(|| format!("Mojang nie udostępnia Javy ({component}) dla tego systemu"))?;
    let manifest: Value = get_json(url)?;
    let files = manifest["files"].as_object().context("Pusta lista plików Javy")?;
    let mut jobs = Vec::new();
    for (name, f) in files {
        if f["type"] == "file" {
            jobs.extend(job(&f["downloads"]["raw"], safe_join(&dir, name)?));
        }
    }
    download_all(jobs, cancel, &|d, t| progress(d as f32 / t as f32))?;
    #[cfg(unix)]
    for (name, f) in files {
        use std::os::unix::fs::{symlink, PermissionsExt};
        let path = safe_join(&dir, name)?;
        if f["executable"] == true {
            std::fs::set_permissions(&path, std::fs::Permissions::from_mode(0o755))?;
        } else if let (true, Some(target)) = (f["type"] == "link", f["target"].as_str()) {
            let up = Path::new(name).components().count().saturating_sub(1);
            let climbs = Path::new(target).components().filter(|c| matches!(c, std::path::Component::ParentDir)).count();
            if climbs <= up && !Path::new(target).is_absolute() {
                std::fs::create_dir_all(path.parent().unwrap())?;
                let _ = symlink(target, &path);
            }
        }
    }
    std::fs::write(mark, b"")?;
    Ok(exe)
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn maven() {
        assert_eq!(maven_path("org.ow2.asm:asm:9.7").unwrap(), "org/ow2/asm/asm/9.7/asm-9.7.jar");
        assert_eq!(maven_path("a.b:c:1:natives-windows").unwrap(), "a/b/c/1/c-1-natives-windows.jar");
        assert!(maven_path("zle").is_none());
    }

    #[test]
    fn rules() {
        let f = Features::default();
        assert!(allowed(None, f));
        assert!(allowed(Some(&json!([{"action":"allow","os":{"name":OS_NAME}}])), f));
        assert!(!allowed(Some(&json!([{"action":"allow","os":{"name":"inny"}}])), f));
        assert!(!allowed(Some(&json!([{"action":"allow"},{"action":"disallow","os":{"name":OS_NAME}}])), f));
        let demo = json!([{"action":"allow","features":{"is_demo_user":true}}]);
        assert!(!allowed(Some(&demo), f));
        assert!(allowed(Some(&demo), Features { demo: true, ..f }));
    }
}
