//! Co teraz gra na komputerze: Spotify, przeglądarka, VLC i inne programy, które zgłaszają się systemowi.
//! Launcher zapisuje to do pliku, a klient w grze go czyta. Nic nie trafia do sieci.
use super::model::write_atomic;
use anyhow::Result;
use serde::Serialize;
use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, Ordering::Relaxed};
use std::sync::Arc;
use std::time::{Duration, SystemTime, UNIX_EPOCH};

#[derive(Clone, Debug, Default, PartialEq, Serialize)]
pub struct Track {
    pub title: String,
    pub artist: String,
    pub album: String,
    pub app: String,
    pub playing: bool,
    /// Milisekundy.
    pub duration: i64,
    pub position: i64,
    /// Chwila (ms od 1970), dla której podano `position`.
    pub at: i64,
    /// Zmienia się razem z okładką w pliku vanta-cover.png.
    pub cover: u32,
}

fn now() -> i64 {
    SystemTime::now().duration_since(UNIX_EPOCH).map_or(0, |d| d.as_millis() as i64)
}

pub fn watch(dir: PathBuf, run: Arc<AtomicBool>) -> std::thread::JoinHandle<()> {
    std::thread::spawn(move || {
        let (mut last, mut song, mut cover) = (Track::default(), String::new(), 0);
        while run.load(Relaxed) {
            let (mut t, image) = current(&song).unwrap_or_default();
            let key = format!("{}\n{}\n{}", t.title, t.artist, t.album);
            if key != song {
                // Okładka bywa gotowa chwilę po tytule, wtedy `current` zwróci ją przy kolejnym pytaniu.
                let saved = image.as_deref().is_some_and(|b| save_cover(&dir, b).is_ok());
                if saved || t.title.is_empty() || last.title != t.title {
                    cover += 1;
                }
                if saved || t.title.is_empty() {
                    song = key;
                } else {
                    let _ = std::fs::remove_file(dir.join("vanta-cover.png"));
                }
            }
            t.cover = cover;
            if t != last {
                if let Ok(json) = serde_json::to_vec(&t) {
                    let _ = write_atomic(&dir.join("vanta-music.json"), &json);
                }
                last = t;
            }
            std::thread::sleep(Duration::from_millis(400));
        }
        let _ = std::fs::remove_file(dir.join("vanta-music.json"));
    })
}

fn save_cover(dir: &std::path::Path, bytes: &[u8]) -> Result<()> {
    let img = image::load_from_memory(bytes)?.resize_to_fill(128, 128, image::imageops::FilterType::Triangle);
    let mut out = std::io::Cursor::new(Vec::new());
    img.to_rgba8().write_to(&mut out, image::ImageFormat::Png)?;
    write_atomic(&dir.join("vanta-cover.png"), out.get_ref())
}

/// Zwraca utwór i okładkę. Okładkę pobiera tylko dla piosenki innej niż `known`.
#[cfg(windows)]
fn current(known: &str) -> Result<(Track, Option<Vec<u8>>)> {
    use windows::Media::Control::{
        GlobalSystemMediaTransportControlsSessionManager as Manager,
        GlobalSystemMediaTransportControlsSessionPlaybackStatus as Status,
    };
    use windows::Storage::Streams::DataReader;

    let manager = Manager::RequestAsync()?.get()?;
    // Pierwszeństwo ma program, który naprawdę gra, a nie ten użyty ostatnio.
    let mut session = manager.GetCurrentSession().ok();
    let is_playing = |s: &windows::Media::Control::GlobalSystemMediaTransportControlsSession| {
        s.GetPlaybackInfo().and_then(|i| i.PlaybackStatus()).is_ok_and(|p| p == Status::Playing)
    };
    if !session.as_ref().is_some_and(is_playing) {
        let list = manager.GetSessions()?;
        for i in 0..list.Size()? {
            let s = list.GetAt(i)?;
            if is_playing(&s) {
                session = Some(s);
                break;
            }
        }
    }
    let Some(session) = session else { return Ok(Default::default()) };
    let props = session.TryGetMediaPropertiesAsync()?.get()?;
    let time = session.GetTimelineProperties()?;
    const TICKS: i64 = 10_000; // 100 ns na milisekundę
    const EPOCH: i64 = 11_644_473_600_000; // 1601 -> 1970
    let at = time.LastUpdatedTime()?.UniversalTime / TICKS - EPOCH;
    let t = Track {
        title: props.Title()?.to_string(),
        artist: props.Artist()?.to_string(),
        album: props.AlbumTitle()?.to_string(),
        app: session.SourceAppUserModelId()?.to_string(),
        playing: is_playing(&session),
        duration: (time.EndTime()?.Duration - time.StartTime()?.Duration) / TICKS,
        position: time.Position()?.Duration / TICKS,
        // Niektóre programy nie podają czasu, wtedy bierzemy obecną chwilę zaokrągloną do sekundy.
        at: if at > 0 { at } else { now() / 1000 * 1000 },
        cover: 0,
    };
    let mut image = None;
    if !t.title.is_empty() && known != format!("{}\n{}\n{}", t.title, t.artist, t.album) {
        if let Ok(thumb) = props.Thumbnail() {
            let stream = thumb.OpenReadAsync()?.get()?;
            let size = stream.Size()?.min(8 << 20) as u32;
            let reader = DataReader::CreateDataReader(&stream.GetInputStreamAt(0)?)?;
            let got = reader.LoadAsync(size)?.get()?;
            let mut bytes = vec![0; got as usize];
            reader.ReadBytes(&mut bytes)?;
            image = Some(bytes);
        }
    }
    Ok((t, image))
}

/// Linux: program `playerctl` zna wszystkie odtwarzacze zgodne z MPRIS.
#[cfg(target_os = "linux")]
fn current(known: &str) -> Result<(Track, Option<Vec<u8>>)> {
    let format = "{{title}}\t{{artist}}\t{{album}}\t{{playerName}}\t{{status}}\t{{mpris:length}}\t{{position}}\t{{mpris:artUrl}}";
    let out = std::process::Command::new("playerctl").args(["metadata", "--format", format]).output()?;
    let text = String::from_utf8_lossy(&out.stdout).trim_end().to_owned();
    let f: Vec<&str> = text.split('\t').collect();
    if f.len() < 8 {
        return Ok(Default::default());
    }
    let us = |s: &str| s.parse::<i64>().unwrap_or(0) / 1000;
    let t = Track {
        title: f[0].into(),
        artist: f[1].into(),
        album: f[2].into(),
        app: f[3].into(),
        playing: f[4] == "Playing",
        duration: us(f[5]),
        position: us(f[6]),
        at: now(),
        cover: 0,
    };
    let new = known != format!("{}\n{}\n{}", t.title, t.artist, t.album);
    let image = match f[7] {
        u if new && u.starts_with("https://") => super::net::get_bytes(u, 8 << 20).ok(),
        u if new && u.starts_with("file://") => std::fs::read(&u[7..]).ok(),
        _ => None,
    };
    Ok((t, image))
}

#[cfg(not(any(windows, target_os = "linux")))]
fn current(_: &str) -> Result<(Track, Option<Vec<u8>>)> {
    Ok(Default::default())
}

#[cfg(all(test, windows))]
mod tests {
    /// Udaje odtwarzacz i sprawdza, czy widzimy jego piosenkę. Wymaga zwykłej sesji Windows.
    #[test]
    #[ignore]
    fn sees_a_playing_song() {
        use windows::core::HSTRING;
        use windows::Foundation::TimeSpan;
        use windows::Media::Playback::MediaPlayer;
        use windows::Media::{MediaPlaybackStatus, MediaPlaybackType, SystemMediaTransportControlsTimelineProperties};
        let player = MediaPlayer::new().unwrap();
        player.CommandManager().unwrap().SetIsEnabled(false).unwrap();
        let c = player.SystemMediaTransportControls().unwrap();
        c.SetIsEnabled(true).unwrap();
        c.SetIsPlayEnabled(true).unwrap();
        c.SetIsPauseEnabled(true).unwrap();
        c.SetPlaybackStatus(MediaPlaybackStatus::Playing).unwrap();
        let d = c.DisplayUpdater().unwrap();
        d.SetType(MediaPlaybackType::Music).unwrap();
        d.MusicProperties().unwrap().SetTitle(&HSTRING::from("Próba Vanty")).unwrap();
        d.MusicProperties().unwrap().SetArtist(&HSTRING::from("Szklanka")).unwrap();
        d.Update().unwrap();
        let t = SystemMediaTransportControlsTimelineProperties::new().unwrap();
        t.SetEndTime(TimeSpan { Duration: 1_800_000_000 }).unwrap();
        t.SetMaxSeekTime(TimeSpan { Duration: 1_800_000_000 }).unwrap();
        t.SetPosition(TimeSpan { Duration: 420_000_000 }).unwrap();
        c.UpdateTimelineProperties(&t).unwrap();
        std::thread::sleep(std::time::Duration::from_secs(3));
        let (track, _) = super::current("").unwrap();
        println!("{track:?}");
        assert_eq!((track.title.as_str(), track.artist.as_str()), ("Próba Vanty", "Szklanka"));
        assert!(track.playing && track.duration == 180_000 && track.position == 42_000);
        assert!((super::now() - track.at).abs() < 20_000, "zły zegar: {} {}", super::now(), track.at);
    }
}
