use anyhow::{anyhow, bail, Context, Result};
use serde::de::DeserializeOwned;
use sha1::{Digest, Sha1};
use std::io::{Read, Write};
use std::path::{Component, Path, PathBuf};
use std::sync::atomic::{AtomicBool, AtomicU64, AtomicUsize, Ordering::Relaxed};
use std::sync::{Mutex, OnceLock};
use std::time::Duration;

pub fn agent() -> &'static ureq::Agent {
    static AGENT: OnceLock<ureq::Agent> = OnceLock::new();
    AGENT.get_or_init(|| {
        ureq::AgentBuilder::new()
            .timeout_connect(Duration::from_secs(12))
            .timeout_read(Duration::from_secs(30))
            .max_idle_connections_per_host(16)
            .user_agent(concat!("VantaClient/", env!("CARGO_PKG_VERSION")))
            .build()
    })
}

/// W kompilacji testowej można przekierować ruch na lokalny serwer.
pub fn route(url: &str) -> String {
    #[cfg(debug_assertions)]
    if let Ok(base) = std::env::var("VANTA_TEST_SERVER") {
        if let Some(rest) = url.strip_prefix("https://") {
            return format!("{base}/{rest}");
        }
    }
    url.to_owned()
}

/// Zamienia błąd sieci na zdanie, które mówi, co zrobić.
pub fn explain(e: ureq::Error, url: &str) -> anyhow::Error {
    let host = url.split('/').nth(2).unwrap_or(url).to_owned();
    match e {
        ureq::Error::Status(code, _) => anyhow!("Serwer {host} odpowiedział błędem {code}"),
        ureq::Error::Transport(_) => anyhow!("Brak połączenia z {host}. Sprawdź internet i spróbuj ponownie"),
    }
}

pub fn get_json<T: DeserializeOwned>(url: &str) -> Result<T> {
    let resp = agent().get(&route(url)).call().map_err(|e| explain(e, url))?;
    resp.into_json().with_context(|| format!("Nieczytelna odpowiedź z {url}"))
}

pub fn get_bytes(url: &str, limit: u64) -> Result<Vec<u8>> {
    let resp = agent().get(&route(url)).call().map_err(|e| explain(e, url))?;
    let mut out = Vec::new();
    resp.into_reader().take(limit).read_to_end(&mut out)?;
    Ok(out)
}

pub fn hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

pub fn sha1_file(path: &Path) -> Result<String> {
    let mut f = std::fs::File::open(path)?;
    let mut h = Sha1::new();
    std::io::copy(&mut f, &mut h)?;
    Ok(hex(&h.finalize()))
}

/// Łączy ścieżkę z sieci z katalogiem i odrzuca próby wyjścia poza niego.
pub fn safe_join(root: &Path, rel: &str) -> Result<PathBuf> {
    let rel = Path::new(rel);
    if rel.as_os_str().is_empty() || !rel.components().all(|c| matches!(c, Component::Normal(_))) {
        bail!("Niedozwolona ścieżka pliku: {}", rel.display());
    }
    Ok(root.join(rel))
}

#[derive(Clone, Debug)]
pub struct Job {
    pub url: String,
    pub path: PathBuf,
    pub sha1: Option<String>,
    pub size: Option<u64>,
}

impl Job {
    fn ready(&self) -> bool {
        match (std::fs::metadata(&self.path), self.size) {
            (Ok(m), Some(s)) => m.len() == s,
            (Ok(m), None) => {
                m.len() > 0 && self.sha1.as_ref().is_none_or(|s| sha1_file(&self.path).is_ok_and(|x| x == *s))
            }
            _ => false,
        }
    }

    fn fetch(&self, bytes: &AtomicU64, cancel: &AtomicBool) -> Result<()> {
        let dir = self.path.parent().context("Brak katalogu docelowego")?;
        std::fs::create_dir_all(dir)?;
        let mut name = self.path.file_name().context("Brak nazwy pliku")?.to_owned();
        name.push(".part");
        let part = dir.join(name);
        let resp = agent().get(&route(&self.url)).call().map_err(|e| explain(e, &self.url))?;
        let mut reader = resp.into_reader();
        let mut file = std::fs::File::create(&part)?;
        let mut hash = Sha1::new();
        let mut buf = vec![0u8; 64 * 1024];
        loop {
            if cancel.load(Relaxed) {
                bail!("Przerwano");
            }
            let n = reader.read(&mut buf)?;
            if n == 0 {
                break;
            }
            file.write_all(&buf[..n])?;
            hash.update(&buf[..n]);
            bytes.fetch_add(n as u64, Relaxed);
        }
        drop(file);
        if let Some(want) = &self.sha1 {
            if !hex(&hash.finalize()).eq_ignore_ascii_case(want) {
                let _ = std::fs::remove_file(&part);
                bail!("Plik {} pobrał się z błędem", self.path.display());
            }
        }
        std::fs::rename(&part, &self.path)?;
        Ok(())
    }
}

/// Pobiera brakujące pliki wieloma wątkami. `progress(pobrane, wszystkie)` liczy pliki.
pub fn download_all(jobs: Vec<Job>, cancel: &AtomicBool, progress: &(dyn Fn(u64, u64) + Sync)) -> Result<u64> {
    let mut seen = std::collections::HashSet::new();
    let todo: Vec<Job> = jobs.into_iter().filter(|j| seen.insert(j.path.clone()) && !j.ready()).collect();
    let total = todo.len() as u64;
    if total == 0 {
        return Ok(0);
    }
    let (next, done, bytes) = (AtomicUsize::new(0), AtomicU64::new(0), AtomicU64::new(0));
    let failed = AtomicBool::new(false);
    let error: Mutex<Option<anyhow::Error>> = Mutex::new(None);
    progress(0, total);
    std::thread::scope(|s| {
        for _ in 0..todo.len().min(16) {
            s.spawn(|| loop {
                if failed.load(Relaxed) || cancel.load(Relaxed) {
                    return;
                }
                let Some(job) = todo.get(next.fetch_add(1, Relaxed)) else { return };
                let mut result = job.fetch(&bytes, cancel);
                for attempt in 1..4 {
                    if result.is_ok() || cancel.load(Relaxed) {
                        break;
                    }
                    std::thread::sleep(Duration::from_millis(400 * attempt));
                    result = job.fetch(&bytes, cancel);
                }
                match result {
                    Ok(()) => progress(done.fetch_add(1, Relaxed) + 1, total),
                    Err(e) => {
                        failed.store(true, Relaxed);
                        error.lock().unwrap().get_or_insert(e);
                    }
                }
            });
        }
    });
    if cancel.load(Relaxed) {
        bail!("Przerwano");
    }
    match error.into_inner().unwrap() {
        Some(e) => Err(e),
        None => Ok(total),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn blocks_path_escape() {
        let r = Path::new("/a");
        assert!(safe_join(r, "x/y.jar").is_ok());
        for bad in ["../x", "/etc/x", "a/../../b", ""] {
            assert!(safe_join(r, bad).is_err(), "{bad}");
        }
    }
}
