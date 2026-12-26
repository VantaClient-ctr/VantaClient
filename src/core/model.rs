use anyhow::Result;
use serde::{de::DeserializeOwned, Deserialize, Serialize};
use std::path::{Path, PathBuf};

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub enum Loader {
    Vanilla,
    Fabric,
}

impl Loader {
    pub fn label(self) -> &'static str {
        match self {
            Loader::Vanilla => "Bez modów",
            Loader::Fabric => "Fabric",
        }
    }
}

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct Instance {
    pub id: String,
    pub name: String,
    pub version: String,
    pub loader: Loader,
    pub ram_mb: u32,
    #[serde(default)]
    pub play_secs: u64,
    /// Czy po instalacji dołożyć zestaw modów zwiększających FPS.
    #[serde(default)]
    pub fps_pack: bool,
    /// Klient Vanty w grze: HUD, menu pod prawym Shiftem, zoom.
    #[serde(default = "yes")]
    pub vanta: bool,
}

fn yes() -> bool {
    true
}

impl Instance {
    pub fn new(name: &str, version: &str, loader: Loader, ram_mb: u32) -> Self {
        Self {
            id: new_id(name),
            name: name.trim().to_owned(),
            version: version.to_owned(),
            loader,
            ram_mb,
            play_secs: 0,
            fps_pack: false,
            vanta: true,
        }
    }
    pub fn playtime(&self) -> String {
        let (h, m) = (self.play_secs / 3600, self.play_secs / 60 % 60);
        match (h, m) {
            (0, 0) => "jeszcze nie grana".into(),
            (0, m) => format!("{m} min w grze"),
            (h, m) => format!("{h} godz. {m} min w grze"),
        }
    }
}

fn new_id(name: &str) -> String {
    let slug: String = name
        .to_lowercase()
        .chars()
        .map(|c| if c.is_ascii_alphanumeric() { c } else { '-' })
        .collect();
    let t = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis())
        .unwrap_or(0);
    format!("{}-{:x}", slug.trim_matches('-'), t & 0xffff_ffff)
}

#[derive(Clone, Debug, Serialize, Deserialize, PartialEq, Eq)]
pub struct Server {
    pub name: String,
    pub address: String,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(default)]
pub struct Settings {
    pub flavor: usize,
    pub animations: bool,
    /// 0 oszczędnie, 1 normalnie, 2 wysoko.
    pub quality: u8,
    pub minimize_on_launch: bool,
    pub jvm_args: String,
    pub demo_name: String,
    pub selected: usize,
}

impl Default for Settings {
    fn default() -> Self {
        Self {
            flavor: 0,
            animations: true,
            quality: 1,
            minimize_on_launch: true,
            jvm_args: String::new(),
            demo_name: String::new(),
            selected: 0,
        }
    }
}

#[derive(Clone, Debug)]
pub struct Paths {
    pub root: PathBuf,
}

impl Paths {
    pub fn default_root() -> PathBuf {
        if let Ok(p) = std::env::var("VANTA_HOME") {
            return p.into();
        }
        #[cfg(windows)]
        let base = std::env::var_os("APPDATA").map(PathBuf::from);
        #[cfg(target_os = "macos")]
        let base = std::env::var_os("HOME").map(|h| PathBuf::from(h).join("Library/Application Support"));
        #[cfg(not(any(windows, target_os = "macos")))]
        let base = std::env::var_os("XDG_DATA_HOME")
            .map(PathBuf::from)
            .or_else(|| std::env::var_os("HOME").map(|h| PathBuf::from(h).join(".local/share")));
        base.unwrap_or_else(|| PathBuf::from(".")).join("VantaClient")
    }
    pub fn new(root: PathBuf) -> Self {
        Self { root }
    }
    pub fn versions(&self) -> PathBuf {
        self.root.join("versions")
    }
    pub fn libraries(&self) -> PathBuf {
        self.root.join("libraries")
    }
    pub fn assets(&self) -> PathBuf {
        self.root.join("assets")
    }
    pub fn java(&self) -> PathBuf {
        self.root.join("java")
    }
    pub fn game_dir(&self, inst: &Instance) -> PathBuf {
        self.root.join("instances").join(&inst.id)
    }
    pub fn load<T: DeserializeOwned>(&self, file: &str) -> Option<T> {
        serde_json::from_slice(&std::fs::read(self.root.join(file)).ok()?).ok()
    }
    pub fn save<T: Serialize>(&self, file: &str, value: &T) -> Result<()> {
        write_atomic(&self.root.join(file), &serde_json::to_vec_pretty(value)?)
    }
}

/// Zapis przez plik tymczasowy, żeby przerwanie nie zostawiło uszkodzonego pliku.
pub fn write_atomic(path: &Path, data: &[u8]) -> Result<()> {
    if let Some(dir) = path.parent() {
        std::fs::create_dir_all(dir)?;
    }
    let tmp = path.with_extension("tmp");
    std::fs::write(&tmp, data)?;
    std::fs::rename(&tmp, path)?;
    Ok(())
}
