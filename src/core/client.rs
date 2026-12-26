//! Klient Vanty w grze: mod Fabric dołączony do launchera.
use super::model::{write_atomic, Instance, Loader};
use super::mods;
use anyhow::Result;
use std::path::Path;
use std::sync::atomic::AtomicBool;

const FILE: &str = "vanta-klient.jar";
/// Każda wersja gry ma własną kompilację.
const BUILDS: &[(&str, &[u8])] = &[("1.21.4", include_bytes!("../../assets/klient/1.21.4.jar"))];

pub fn supports(version: &str) -> bool {
    BUILDS.iter().any(|b| b.0 == version)
}

/// Dodaje, aktualizuje albo usuwa klienta zgodnie z ustawieniem instancji.
pub fn sync(mods_dir: &Path, inst: &Instance, cancel: &AtomicBool) -> Result<bool> {
    let path = mods_dir.join(FILE);
    let build = BUILDS.iter().find(|b| b.0 == inst.version && inst.vanta && inst.loader == Loader::Fabric);
    let Some((_, jar)) = build else {
        if path.exists() {
            std::fs::remove_file(path)?;
        }
        return Ok(false);
    };
    mods::install(mods_dir, &["fabric-api"], &inst.version, cancel)?;
    if std::fs::read(&path).ok().as_deref() != Some(*jar) {
        write_atomic(&path, jar)?;
    }
    Ok(true)
}
