//! Odpytywanie serwera Minecrafta o graczy i opóźnienie (Server List Ping).
use super::net::{agent, route};
use anyhow::{bail, Context, Result};
use serde_json::Value;
use std::io::{Read, Write};
use std::net::{TcpStream, ToSocketAddrs};
use std::time::{Duration, Instant};

#[derive(Clone, Debug, PartialEq)]
pub struct Status {
    pub online: i64,
    pub max: i64,
    pub version: String,
    pub motd: String,
    pub ms: u32,
}

pub fn split_address(a: &str) -> (String, Option<u16>) {
    match a.trim().rsplit_once(':') {
        Some((h, p)) if !h.contains(':') => match p.parse() {
            Ok(p) => (h.to_owned(), Some(p)),
            Err(_) => (a.trim().to_owned(), None),
        },
        _ => (a.trim().to_owned(), None),
    }
}

fn varint(out: &mut Vec<u8>, mut v: u32) {
    while v >= 0x80 {
        out.push(v as u8 | 0x80);
        v >>= 7;
    }
    out.push(v as u8);
}

fn read_varint(r: &mut impl Read) -> Result<u32> {
    let mut v = 0u32;
    for i in 0..5 {
        let mut b = [0u8];
        r.read_exact(&mut b)?;
        v |= ((b[0] & 0x7f) as u32) << (7 * i);
        if b[0] & 0x80 == 0 {
            return Ok(v);
        }
    }
    bail!("Nieprawidłowa odpowiedź serwera")
}

fn packet(body: &[u8]) -> Vec<u8> {
    let mut p = Vec::with_capacity(body.len() + 3);
    varint(&mut p, body.len() as u32);
    p.extend(body);
    p
}

/// Wiele serwerów ukrywa prawdziwy adres w rekordzie DNS typu SRV.
fn srv(host: &str) -> Option<(String, u16)> {
    if !host.chars().all(|c| c.is_ascii_alphanumeric() || c == '.' || c == '-') || host.parse::<std::net::IpAddr>().is_ok() || !host.contains('.') {
        return None;
    }
    let url = format!("https://cloudflare-dns.com/dns-query?name=_minecraft._tcp.{host}&type=SRV");
    let v: Value = agent()
        .get(&route(&url))
        .set("Accept", "application/dns-json")
        .timeout(Duration::from_secs(4))
        .call()
        .ok()?
        .into_json()
        .ok()?;
    let data = v["Answer"].as_array()?.iter().find(|a| a["type"] == 33)?["data"].as_str()?.to_owned();
    let p: Vec<&str> = data.split_whitespace().collect();
    Some((p.get(3)?.trim_end_matches('.').to_owned(), p.get(2)?.parse().ok()?))
}

fn plain(v: &Value) -> String {
    let mut s = match v {
        Value::String(s) => s.clone(),
        Value::Object(o) => {
            let mut s = o.get("text").and_then(Value::as_str).unwrap_or("").to_owned();
            for e in o.get("extra").and_then(Value::as_array).into_iter().flatten() {
                s += &plain(e);
            }
            s
        }
        Value::Array(a) => a.iter().map(plain).collect(),
        _ => String::new(),
    };
    while let Some(i) = s.find('§') {
        let end = s[i..].char_indices().nth(2).map_or(s.len(), |(j, _)| i + j);
        s.replace_range(i..end, "");
    }
    s
}

pub fn ping(address: &str) -> Result<Status> {
    let (host, port) = split_address(address);
    let (host, port) = match port {
        Some(p) => (host, p),
        None => srv(&host).unwrap_or((host, 25565)),
    };
    let t = Duration::from_secs(5);
    let addr = (host.as_str(), port).to_socket_addrs().context("Nie ma takiego adresu")?.next().context("Nie ma takiego adresu")?;
    let mut s = TcpStream::connect_timeout(&addr, t).context("Serwer nie odpowiada")?;
    s.set_read_timeout(Some(t))?;
    s.set_write_timeout(Some(t))?;
    s.set_nodelay(true)?;

    let mut hello = vec![0u8];
    varint(&mut hello, 767);
    varint(&mut hello, host.len() as u32);
    hello.extend(host.as_bytes());
    hello.extend(port.to_be_bytes());
    varint(&mut hello, 1);
    let mut out = packet(&hello);
    out.extend(packet(&[0]));
    s.write_all(&out)?;

    let _len = read_varint(&mut s)?;
    if read_varint(&mut s)? != 0 {
        bail!("Nieprawidłowa odpowiedź serwera");
    }
    let n = read_varint(&mut s)? as usize;
    if n > 1 << 20 {
        bail!("Nieprawidłowa odpowiedź serwera");
    }
    let mut buf = vec![0; n];
    s.read_exact(&mut buf)?;
    let v: Value = serde_json::from_slice(&buf)?;

    let start = Instant::now();
    let mut body = vec![1u8];
    body.extend(42u64.to_be_bytes());
    s.write_all(&packet(&body))?;
    let mut pong = [0u8; 10];
    s.read_exact(&mut pong)?;
    Ok(Status {
        online: v["players"]["online"].as_i64().unwrap_or(0),
        max: v["players"]["max"].as_i64().unwrap_or(0),
        version: v["version"]["name"].as_str().unwrap_or("").to_owned(),
        motd: plain(&v["description"]).split_whitespace().collect::<Vec<_>>().join(" "),
        ms: start.elapsed().as_millis() as u32,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn text_and_address() {
        assert_eq!(plain(&serde_json::json!({"text":"§aHej","extra":[" ",{"text":"§lty"}]})), "Hej ty");
        assert_eq!(plain(&serde_json::json!("koniec§")), "koniec");
        assert_eq!(split_address("a.pl:123"), ("a.pl".into(), Some(123)));
        assert_eq!(split_address("a.pl"), ("a.pl".into(), None));
    }
}
