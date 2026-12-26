//! Logowanie kontem Microsoft w przeglądarce: Microsoft -> Xbox Live -> Minecraft.
//! Hasło wpisujesz wyłącznie na stronie Microsoftu, launcher go nie widzi.
use super::model::{write_atomic, Paths};
use super::net::{agent, explain, hex, route};
use anyhow::{anyhow, bail, Context, Result};
use serde::{Deserialize, Serialize};
use serde_json::{json, Value};
use sha2::{Digest, Sha256};
use std::io::{BufRead, BufReader, Read, Write};
use std::net::{TcpListener, TcpStream};
use std::sync::atomic::{AtomicBool, Ordering::Relaxed};
use std::time::{Duration, Instant};

const MS: &str = "https://login.microsoftonline.com/consumers/oauth2/v2.0";
const FILE: &str = "konto.dat";

#[derive(Clone, Debug)]
pub struct Session {
    pub name: String,
    pub uuid: String,
    pub token: String,
    pub skin: Option<String>,
    /// Brak internetu: konto potwierdzone wcześniej, gra tylko w świecie jednoosobowym.
    pub offline: bool,
}

/// Rozpoczęte logowanie: adres dla przeglądarki i nasłuch na jej powrót.
pub struct Flow {
    pub url: String,
    redirect: String,
    state: String,
    verifier: String,
    listeners: Vec<TcpListener>,
}

/// Numer tego launchera u Microsoftu z pliku `microsoft-id.txt`. Jest jawny, wspólny dla wszystkich graczy.
pub fn client_id() -> &'static str {
    include_str!("../../microsoft-id.txt").trim()
}

#[derive(Serialize, Deserialize)]
struct Saved {
    refresh: String,
    name: String,
    uuid: String,
}

fn form(url: &str, data: &[(&str, &str)]) -> Result<(u16, Value)> {
    match agent().post(&route(url)).send_form(data) {
        Ok(r) => Ok((r.status(), r.into_json()?)),
        Err(ureq::Error::Status(c, r)) => Ok((c, r.into_json().unwrap_or(Value::Null))),
        Err(e) => Err(explain(e, url)),
    }
}

fn post(url: &str, body: Value) -> Result<(u16, Value)> {
    match agent().post(&route(url)).set("Accept", "application/json").send_json(body) {
        Ok(r) => Ok((r.status(), r.into_json()?)),
        Err(ureq::Error::Status(c, r)) => Ok((c, r.into_json().unwrap_or(Value::Null))),
        Err(e) => Err(explain(e, url)),
    }
}

fn random() -> Result<String> {
    let mut b = [0u8; 32];
    getrandom::fill(&mut b).map_err(|e| anyhow!("System nie podał losowych danych: {e}"))?;
    Ok(hex(&b))
}

/// Dowód PKCE: Base64 (wariant URL, bez dopełnienia) ze skrótu SHA-256.
fn challenge(verifier: &str) -> String {
    const ABC: &[u8; 64] = b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    let mut out = String::new();
    for c in Sha256::digest(verifier.as_bytes()).chunks(3) {
        let n = (c[0] as u32) << 16 | (*c.get(1).unwrap_or(&0) as u32) << 8 | *c.get(2).unwrap_or(&0) as u32;
        for i in 0..=c.len() {
            out.push(ABC[(n >> (18 - 6 * i) & 63) as usize] as char);
        }
    }
    out
}

pub fn begin(client_id: &str) -> Result<Flow> {
    let v4 = TcpListener::bind("127.0.0.1:0").context("Nie udało się przygotować logowania")?;
    let port = v4.local_addr()?.port();
    let mut listeners = vec![v4];
    // Część przeglądarek zamienia „localhost” najpierw na adres IPv6.
    listeners.extend(TcpListener::bind(("::1", port)));
    for l in &listeners {
        l.set_nonblocking(true)?;
    }
    let (state, verifier) = (random()?, random()?);
    let redirect = format!("http://localhost:{port}");
    let url = format!(
        "{MS}/authorize?client_id={client_id}&response_type=code&response_mode=query&prompt=select_account\
         &redirect_uri=http%3A%2F%2Flocalhost%3A{port}&scope=XboxLive.signin%20offline_access\
         &state={state}&code_challenge={}&code_challenge_method=S256",
        challenge(&verifier)
    );
    Ok(Flow { url, redirect, state, verifier, listeners })
}

/// Czeka, aż przeglądarka wróci z potwierdzeniem logowania.
pub fn finish(paths: &Paths, client_id: &str, flow: &Flow, cancel: &AtomicBool) -> Result<Session> {
    let end = Instant::now() + Duration::from_secs(600);
    let code = loop {
        if cancel.load(Relaxed) {
            bail!("Przerwano");
        }
        if Instant::now() > end {
            bail!("Minął czas na logowanie. Spróbuj ponownie");
        }
        let Some(mut s) = flow.listeners.iter().find_map(|l| l.accept().ok()).map(|x| x.0) else {
            std::thread::sleep(Duration::from_millis(100));
            continue;
        };
        let answer = read_answer(&mut s, &flow.state);
        let text = match &answer {
            None => "",
            Some(Ok(_)) => "Gotowe. Możesz zamknąć tę kartę i wrócić do Vanta Client.",
            Some(Err(_)) => "Logowanie przerwane. Wróć do Vanta Client i spróbuj ponownie.",
        };
        let status = if answer.is_some() { "200 OK" } else { "404 Not Found" };
        let html = format!(
            "<!doctype html><meta charset=utf-8><title>Vanta Client</title><body style=\"background:#050608;color:#f2f4f6;\
             font:20px system-ui;display:grid;place-items:center;height:95vh\"><p>{text}</p>"
        );
        let _ = write!(
            s,
            "HTTP/1.1 {status}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{html}",
            html.len()
        );
        if let Some(r) = answer {
            break r?;
        }
    };
    let (status, v) = form(
        &format!("{MS}/token"),
        &[
            ("grant_type", "authorization_code"),
            ("client_id", client_id),
            ("code", &code),
            ("redirect_uri", &flow.redirect),
            ("code_verifier", &flow.verifier),
            ("scope", "XboxLive.signin offline_access"),
        ],
    )?;
    if status != 200 {
        bail!("Microsoft nie potwierdził logowania. Spróbuj ponownie");
    }
    complete(paths, &v)
}

/// `None`, gdy to nie jest odpowiedź na nasze logowanie, tylko na przykład pytanie o ikonę strony.
fn read_answer(s: &mut TcpStream, state: &str) -> Option<Result<String>> {
    s.set_nonblocking(false).ok()?;
    s.set_read_timeout(Some(Duration::from_secs(3))).ok()?;
    let mut line = String::new();
    BufReader::new(Read::take(&mut *s, 16 * 1024)).read_line(&mut line).ok()?;
    let query = line.split_whitespace().nth(1)?.split_once('?')?.1.to_owned();
    let get = |k: &str| query.split('&').find_map(|p| p.strip_prefix(k)?.strip_prefix('=')).map(decode);
    if get("state")? != state {
        return None;
    }
    Some(get("code").ok_or_else(|| anyhow!("Logowanie przerwane w przeglądarce")))
}

fn decode(s: &str) -> String {
    let b = s.as_bytes();
    let (mut out, mut i) = (Vec::new(), 0);
    while i < b.len() {
        let hex = (b[i] == b'%').then(|| b.get(i + 1..i + 3)).flatten();
        match hex.and_then(|h| u8::from_str_radix(std::str::from_utf8(h).ok()?, 16).ok()) {
            Some(v) => {
                out.push(v);
                i += 3;
            }
            None => {
                out.push(b[i]);
                i += 1;
            }
        }
    }
    String::from_utf8_lossy(&out).into_owned()
}

/// Odświeża zapisane konto. `Ok(None)` oznacza, że nikt nie jest zalogowany.
pub fn restore(paths: &Paths, client_id: &str) -> Result<Option<Session>> {
    let Ok(raw) = std::fs::read(paths.root.join(FILE)) else { return Ok(None) };
    let saved: Saved = serde_json::from_slice(&unprotect(&raw)?)?;
    let answer = form(
        &format!("{MS}/token"),
        &[
            ("grant_type", "refresh_token"),
            ("client_id", client_id),
            ("refresh_token", &saved.refresh),
            ("scope", "XboxLive.signin offline_access"),
        ],
    );
    // Zapis powstaje dopiero po sprawdzeniu, że konto ma kupioną grę, więc bez sieci mu ufamy.
    let Ok((code, v)) = answer else {
        return Ok(Some(Session { name: saved.name, uuid: saved.uuid, token: "0".into(), skin: None, offline: true }));
    };
    if code >= 500 {
        bail!("Serwery Microsoftu chwilowo nie działają. Spróbuj za kilka minut");
    }
    if code != 200 {
        logout(paths);
        bail!("Sesja wygasła. Zaloguj się ponownie");
    }
    complete(paths, &v).map(Some)
}

pub fn logout(paths: &Paths) {
    let _ = std::fs::remove_file(paths.root.join(FILE));
}

fn complete(paths: &Paths, tokens: &Value) -> Result<Session> {
    let access = tokens["access_token"].as_str().context("Brak tokenu Microsoft")?;
    let session = minecraft(access)?;
    if let Some(refresh) = tokens["refresh_token"].as_str() {
        let data = serde_json::to_vec(&Saved { refresh: refresh.to_owned(), name: session.name.clone(), uuid: session.uuid.clone() })?;
        let path = paths.root.join(FILE);
        write_atomic(&path, &protect(&data)?)?;
        #[cfg(unix)]
        {
            use std::os::unix::fs::PermissionsExt;
            std::fs::set_permissions(&path, std::fs::Permissions::from_mode(0o600))?;
        }
    }
    Ok(session)
}

fn minecraft(ms_token: &str) -> Result<Session> {
    let (c, xbl) = post(
        "https://user.auth.xboxlive.com/user/authenticate",
        json!({"Properties":{"AuthMethod":"RPS","SiteName":"user.auth.xboxlive.com","RpsTicket":format!("d={ms_token}")},
               "RelyingParty":"http://auth.xboxlive.com","TokenType":"JWT"}),
    )?;
    if c != 200 {
        bail!("Xbox Live odrzucił logowanie (błąd {c})");
    }
    let (c, xsts) = post(
        "https://xsts.auth.xboxlive.com/xsts/authorize",
        json!({"Properties":{"SandboxId":"RETAIL","UserTokens":[xbl["Token"]]},
               "RelyingParty":"rp://api.minecraftservices.com/","TokenType":"JWT"}),
    )?;
    if c != 200 {
        return Err(match xsts["XErr"].as_u64() {
            Some(2148916233) => anyhow!("To konto nie ma profilu Xbox. Załóż go na xbox.com i wróć tutaj"),
            Some(2148916238) => anyhow!("To konto dziecka. Dorosły musi dodać je do rodziny Microsoft"),
            Some(2148916235) => anyhow!("Xbox Live nie działa w kraju tego konta"),
            _ => anyhow!("Xbox Live odrzucił logowanie (błąd {c})"),
        });
    }
    let uhs = xsts["DisplayClaims"]["xui"][0]["uhs"].as_str().context("Niepełna odpowiedź Xbox Live")?;
    let xt = xsts["Token"].as_str().context("Niepełna odpowiedź Xbox Live")?;
    let (c, mc) = post(
        "https://api.minecraftservices.com/authentication/login_with_xbox",
        json!({"identityToken": format!("XBL3.0 x={uhs};{xt}")}),
    )?;
    if c == 403 {
        bail!("Mojang nie zatwierdził jeszcze tego launchera. Logowanie zadziała po jego zgodzie");
    }
    let token = mc["access_token"].as_str().with_context(|| format!("Minecraft odrzucił logowanie (błąd {c})"))?.to_owned();
    let url = "https://api.minecraftservices.com/minecraft/profile";
    match agent().get(&route(url)).set("Authorization", &format!("Bearer {token}")).call() {
        Ok(r) => {
            let p: Value = r.into_json()?;
            let get = |k: &str| p[k].as_str().map(str::to_owned).context("Niepełny profil gracza");
            let skin = p["skins"].as_array().and_then(|s| s.iter().find(|s| s["state"] == "ACTIVE"));
            Ok(Session {
                name: get("name")?,
                uuid: get("id")?,
                skin: skin.and_then(|s| s["url"].as_str()).map(|u| u.replace("http://", "https://")),
                token,
                offline: false,
            })
        }
        Err(ureq::Error::Status(404, _)) => bail!("To konto nie ma kupionego Minecrafta: Java Edition"),
        Err(e) => Err(explain(e, url)),
    }
}

/// Windows szyfruje zapis kluczem bieżącego użytkownika (DPAPI).
#[cfg(windows)]
fn dpapi(data: &[u8], encrypt: bool) -> Result<Vec<u8>> {
    use windows_sys::Win32::Foundation::LocalFree;
    use windows_sys::Win32::Security::Cryptography::*;
    let input = CRYPT_INTEGER_BLOB { cbData: data.len() as u32, pbData: data.as_ptr() as *mut u8 };
    let mut out = CRYPT_INTEGER_BLOB { cbData: 0, pbData: std::ptr::null_mut() };
    let null = std::ptr::null();
    // SAFETY: bufor wejściowy żyje przez całe wywołanie, a wyjściowy zwalniamy przez LocalFree.
    unsafe {
        let ok = if encrypt {
            CryptProtectData(&input, null, null as _, null as _, null as _, CRYPTPROTECT_UI_FORBIDDEN, &mut out)
        } else {
            CryptUnprotectData(&input, null as _, null as _, null as _, null as _, CRYPTPROTECT_UI_FORBIDDEN, &mut out)
        };
        if ok == 0 {
            bail!("Windows nie odczytał zapisanego konta. Zaloguj się ponownie");
        }
        let v = std::slice::from_raw_parts(out.pbData, out.cbData as usize).to_vec();
        LocalFree(out.pbData as _);
        Ok(v)
    }
}
#[cfg(windows)]
fn protect(d: &[u8]) -> Result<Vec<u8>> {
    dpapi(d, true)
}
#[cfg(windows)]
fn unprotect(d: &[u8]) -> Result<Vec<u8>> {
    dpapi(d, false)
}
#[cfg(not(windows))]
fn protect(d: &[u8]) -> Result<Vec<u8>> {
    Ok(d.to_vec())
}
#[cfg(not(windows))]
fn unprotect(d: &[u8]) -> Result<Vec<u8>> {
    Ok(d.to_vec())
}

#[cfg(test)]
mod tests {
    #[test]
    fn pkce_and_decoding() {
        // Przykład z RFC 7636.
        assert_eq!(super::challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"), "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");
        assert_eq!(super::decode("M.C5%2Ea%21%"), "M.C5.a!%");
    }

    #[test]
    fn saved_account_roundtrip() {
        let secret = b"token z polskimi znakami: \xc5\xbc".repeat(100);
        let stored = super::protect(&secret).unwrap();
        #[cfg(windows)]
        assert!(!stored.windows(5).any(|w| w == b"token"));
        assert_eq!(super::unprotect(&stored).unwrap(), secret);
    }
}
