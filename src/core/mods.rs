//! Mody z Modrinth i pliki w folderze `mods`.
use super::model::write_atomic;
use super::net::{download_all, get_json, safe_join, Job};
use anyhow::{Context, Result};
use serde::Deserialize;
use std::collections::{BTreeMap, HashSet};
use std::path::{Path, PathBuf};
use std::sync::atomic::AtomicBool;

const API: &str = "https://api.modrinth.com/v2";
/// Mody tylko po stronie klienta, które przyspieszają grę.
pub const FPS_PACK: &[&str] =
    &["sodium", "lithium", "ferrite-core", "entityculling", "immediatelyfast", "modernfix", "dynamic-fps"];

#[derive(Clone, Debug, Deserialize)]
pub struct Hit {
    pub project_id: String,
    pub title: String,
    pub description: String,
    #[serde(default)]
    pub icon_url: Option<String>,
    #[serde(default)]
    pub downloads: u64,
    #[serde(default)]
    pub author: String,
}

#[derive(Deserialize)]
struct Search {
    hits: Vec<Hit>,
}

#[derive(Deserialize)]
struct ModVersion {
    project_id: String,
    files: Vec<ModFile>,
    #[serde(default)]
    dependencies: Vec<Dep>,
}
#[derive(Deserialize)]
struct ModFile {
    url: String,
    filename: String,
    #[serde(default)]
    primary: bool,
    size: u64,
    hashes: Hashes,
}
#[derive(Deserialize)]
struct Hashes {
    sha1: String,
}
#[derive(Deserialize)]
struct Dep {
    project_id: Option<String>,
    dependency_type: String,
}

fn encode(s: &str) -> String {
    s.bytes()
        .map(|b| if b.is_ascii_alphanumeric() { (b as char).to_string() } else { format!("%{b:02X}") })
        .collect()
}

pub fn search(query: &str, version: &str) -> Result<Vec<Hit>> {
    let facets = format!(r#"[["project_type:mod"],["categories:fabric"],["versions:{version}"]]"#);
    let url = format!("{API}/search?limit=30&query={}&facets={}", encode(query), encode(&facets));
    Ok(get_json::<Search>(&url)?.hits)
}

/// Spis: id projektu -> nazwa pliku. Pozwala poznać, co już jest zainstalowane.
pub fn registry(mods_dir: &Path) -> BTreeMap<String, String> {
    let mut reg: BTreeMap<String, String> =
        std::fs::read(mods_dir.join("vanta.json")).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default();
    reg.retain(|_, f| mods_dir.join(&*f).exists() || mods_dir.join(format!("{f}.disabled")).exists());
    reg
}

/// Instaluje mody razem z wymaganymi zależnościami. Zwraca liczbę nowych plików
/// i listę projektów, które nie mają wydania dla tej wersji gry.
pub fn install(mods_dir: &Path, projects: &[&str], version: &str, cancel: &AtomicBool) -> Result<(usize, Vec<String>)> {
    std::fs::create_dir_all(mods_dir)?;
    let mut reg = registry(mods_dir);
    let mut queue: Vec<(String, bool)> = projects.iter().map(|p| (p.to_string(), false)).collect();
    let (mut seen, mut jobs, mut missing) = (HashSet::new(), Vec::new(), Vec::new());
    let mut added = BTreeMap::new();
    while let Some((id, is_dep)) = queue.pop() {
        if !seen.insert(id.clone()) || (is_dep && reg.contains_key(&id)) {
            continue;
        }
        let url = format!(
            "{API}/project/{}/version?loaders={}&game_versions={}",
            encode(&id).replace("%2D", "-"),
            encode(r#"["fabric"]"#),
            encode(&format!(r#"["{version}"]"#))
        );
        let list: Vec<ModVersion> = get_json(&url)?;
        let Some(v) = list.into_iter().next() else {
            missing.push(id);
            continue;
        };
        if reg.contains_key(&v.project_id) || added.contains_key(&v.project_id) {
            continue;
        }
        let f = v.files.iter().find(|f| f.primary).or(v.files.first()).context("Mod nie ma pliku do pobrania")?;
        jobs.push(Job {
            url: f.url.clone(),
            path: safe_join(mods_dir, &f.filename)?,
            sha1: Some(f.hashes.sha1.clone()),
            size: Some(f.size),
        });
        added.insert(v.project_id.clone(), f.filename.clone());
        queue.extend(
            v.dependencies.into_iter().filter(|d| d.dependency_type == "required").filter_map(|d| Some((d.project_id?, true))),
        );
    }
    let n = jobs.len();
    download_all(jobs, cancel, &|_, _| {})?;
    reg.extend(added);
    write_atomic(&mods_dir.join("vanta.json"), &serde_json::to_vec_pretty(&reg)?)?;
    Ok((n, missing))
}

#[derive(Clone, Debug)]
pub struct LocalMod {
    pub path: PathBuf,
    pub name: String,
    pub enabled: bool,
}

pub fn local(mods_dir: &Path) -> Vec<LocalMod> {
    let mut out: Vec<LocalMod> = std::fs::read_dir(mods_dir)
        .into_iter()
        .flatten()
        .flatten()
        .filter_map(|e| {
            let file = e.file_name().to_string_lossy().into_owned();
            let (base, enabled) = match file.strip_suffix(".disabled") {
                Some(b) => (b.to_owned(), false),
                None => (file.clone(), true),
            };
            let name = base.strip_suffix(".jar")?.to_owned();
            Some(LocalMod { path: e.path(), name, enabled })
        })
        .collect();
    out.sort_by_key(|m| m.name.to_lowercase());
    out
}

pub fn toggle(m: &LocalMod) -> Result<()> {
    let s = m.path.to_string_lossy();
    let to = if m.enabled { format!("{s}.disabled") } else { s.trim_end_matches(".disabled").to_owned() };
    Ok(std::fs::rename(&m.path, to)?)
}
