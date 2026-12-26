#!/usr/bin/env python3
"""Lokalny zamiennik serwerów Mojang, Fabric, Modrinth i Microsoft do testów bez internetu.

Uruchom:  python3 tests/mock/server.py 8099
Potem:    VANTA_TEST_SERVER=http://127.0.0.1:8099 cargo run      (tylko kompilacja debug)
"""
import hashlib, io, json, os, shutil, struct, subprocess, sys, tempfile, threading, time, zipfile, socketserver
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import unquote

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8099
SLOW = float(os.environ.get("MOCK_DELAY", "0"))
FILES, HERE = {}, os.path.dirname(os.path.abspath(__file__))

def put(path, data):
    data = data if isinstance(data, bytes) else json.dumps(data).encode()
    FILES[path] = data
    return {"url": "https://" + path, "sha1": hashlib.sha1(data).hexdigest(), "size": len(data)}

def jar(files):
    b = io.BytesIO()
    with zipfile.ZipFile(b, "w") as z:
        for n, d in files.items():
            z.writestr(n, d)
    return b.getvalue()

tmp = tempfile.mkdtemp()
subprocess.run(["javac", "--release", "8", "-d", tmp, *[os.path.join(HERE, "java", f) for f in ("Main.java", "KnotClient.java")]], check=True, stderr=subprocess.DEVNULL)
classes = {}
for r, _, fs in os.walk(tmp):
    for f in fs:
        p = os.path.join(r, f)
        classes[os.path.relpath(p, tmp)] = open(p, "rb").read()
shutil.rmtree(tmp)

OS = {"linux": "linux", "win32": "windows", "darwin": "osx"}[sys.platform]
lib = lambda p, c: dict(put("libraries.minecraft.net/" + p, jar({"x.txt": c})), path=p)
objects = {f"minecraft/sounds/{i}.ogg": f"dzwiek {i}".encode() for i in range(120)}
index = {"objects": {}}
for n, d in objects.items():
    h = hashlib.sha1(d).hexdigest()
    put(f"resources.download.minecraft.net/{h[:2]}/{h}", d)
    index["objects"][n] = {"hash": h, "size": len(d)}
idx = put("piston-meta.mojang.com/idx/19.json", index)

def version(vid):
    return {
        "id": vid, "type": "release", "mainClass": "net.minecraft.client.main.Main",
        "javaVersion": {"component": "java-runtime-delta", "majorVersion": 21},
        "assetIndex": dict(idx, id="19"),
        "downloads": {"client": put(f"piston-data.mojang.com/{vid}.jar", jar(classes))},
        "logging": {"client": {"argument": "-Dlog4j.configurationFile=${path}", "file": dict(put("piston-data.mojang.com/log.xml", b"<x/>"), id="client.xml")}},
        "libraries": [
            {"name": "org.ow2.asm:asm:9.6", "downloads": {"artifact": lib("org/ow2/asm/asm/9.6/asm-9.6.jar", "stary")}},
            {"name": "com.mojang:ok:1", "downloads": {"artifact": lib("com/mojang/ok/1/ok-1.jar", "ok")}, "rules": [{"action": "allow", "os": {"name": OS}}]},
            {"name": "com.mojang:obcy:1", "downloads": {"artifact": lib("com/mojang/obcy/1/obcy-1.jar", "nie")}, "rules": [{"action": "allow", "os": {"name": "inny"}}]},
        ],
        "arguments": {
            "game": ["--username", "${auth_player_name}", "--version", "${version_name}", "--gameDir", "${game_directory}",
                     "--assetsDir", "${assets_root}", "--assetIndex", "${assets_index_name}", "--uuid", "${auth_uuid}", "--accessToken", "${auth_access_token}",
                     {"rules": [{"action": "allow", "features": {"is_demo_user": True}}], "value": "--demo"},
                     {"rules": [{"action": "allow", "features": {"is_quick_play_multiplayer": True}}], "value": ["--quickPlayMultiplayer", "${quickPlayMultiplayer}"]}],
            "jvm": ["-Djava.library.path=${natives_directory}", "-Dminecraft.launcher.brand=${launcher_name}", "-cp", "${classpath}"],
        },
    }

ids = ["1.21.4", "1.21.3", "1.21.1", "1.20.1", "1.19.4", "1.16.5", "1.12.2", "1.8.9"]
put("piston-meta.mojang.com/mc/game/version_manifest_v2.json",
    {"versions": [dict(put(f"piston-meta.mojang.com/v/{v}.json", version(v)), id=v, type="release") for v in ids]
     + [{"id": "25w02a", "type": "snapshot", "url": "https://x/"}]})

# „Java”: skrypt, który przekazuje argumenty do Javy z systemu testowego.
java = put("piston-data.mojang.com/java", f'#!/bin/sh\nexec "{shutil.which("java")}" "$@"\n'.encode())
man = put("piston-meta.mojang.com/java.json", {"files": {
    "bin": {"type": "directory"}, "bin/java": {"type": "file", "executable": True, "downloads": {"raw": java}},
    "lib/a.txt": {"type": "file", "executable": False, "downloads": {"raw": put("piston-data.mojang.com/a", b"a" * 50000)}}}})
put("launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json",
    {p: {"java-runtime-delta": [{"manifest": man}]} for p in ("linux", "mac-os", "mac-os-arm64", "windows-x64")})

put("maven.fabricmc.net/net/fabricmc/loader/0.16/loader-0.16.jar", jar({"f.txt": "f"}))
put("maven.fabricmc.net/org/ow2/asm/asm/9.7/asm-9.7.jar", jar({"f.txt": "nowy"}))
for v in ids:
    put(f"meta.fabricmc.net/v2/versions/loader/{v}", [{"loader": {"version": "0.17-beta", "stable": False}}, {"loader": {"version": "0.16", "stable": True}}])
    put(f"meta.fabricmc.net/v2/versions/loader/{v}/0.16/profile/json", {
        "id": f"fabric-loader-0.16-{v}", "inheritsFrom": v, "mainClass": "net.fabricmc.loader.impl.launch.knot.KnotClient",
        "arguments": {"game": [], "jvm": ["-DFabricMcEmu= net.minecraft.client.main.Main "]},
        "libraries": [{"name": "net.fabricmc:loader:0.16", "url": "https://maven.fabricmc.net/"},
                      {"name": "org.ow2.asm:asm:9.7", "url": "https://maven.fabricmc.net/"}]})

MODS = {n: (t, d, k) for n, t, d, k in [
    ("sodium", "Sodium", "Nowy silnik renderowania, wyraźnie więcej klatek", 98000000), ("lithium", "Lithium", "Szybsza logika gry bez zmiany mechanik", 51000000),
    ("ferrite-core", "FerriteCore", "Mniejsze zużycie pamięci", 62000000), ("entityculling", "Entity Culling", "Pomija to, czego nie widać", 57000000),
    ("immediatelyfast", "ImmediatelyFast", "Szybsze rysowanie interfejsu", 41000000), ("iris", "Iris Shaders", "Shadery zgodne z Sodium", 73000000),
    ("dynamic-fps", "Dynamic FPS", "Oszczędza kartę, gdy gra jest w tle", 19500000)]}
for n in [*MODS, "fabric-api"]:
    data = jar({"fabric.mod.json": json.dumps({"id": n})})
    f = put(f"cdn.modrinth.com/{n}.jar", data)
    FILES["api.modrinth.com/v2/project/" + n + "/version"] = json.dumps([{"project_id": n, "dependencies": [{"project_id": "sodium", "dependency_type": "required"}] if n == "iris" else [],
        "files": [{"url": f["url"], "filename": n + "-1.0.jar", "primary": True, "size": f["size"], "hashes": {"sha1": f["sha1"]}}]}]).encode()
put("api.modrinth.com/v2/project/modernfix/version", [])

put("login.microsoftonline.com/consumers/oauth2/v2.0/token", {"access_token": "ms", "refresh_token": "odswiez"})
put("user.auth.xboxlive.com/user/authenticate", {"Token": "xbl"})
put("xsts.auth.xboxlive.com/xsts/authorize", {"Token": "xsts", "DisplayClaims": {"xui": [{"uhs": "1"}]}})
put("api.minecraftservices.com/authentication/login_with_xbox", {"access_token": "TAJNY_TOKEN"})
put("api.minecraftservices.com/minecraft/profile", {"id": "0123456789abcdef0123456789abcdef", "name": "VantaGracz", "skins": []})

class H(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def log_message(self, *a): pass
    def send(self, code, data):
        self.send_response(code); self.send_header("Content-Length", str(len(data))); self.end_headers(); self.wfile.write(data)
    def do_GET(self):
        path, _, q = unquote(self.path[1:]).partition("?")
        time.sleep(SLOW)
        if path == "api.modrinth.com/v2/search":
            want = next((x[6:] for x in q.split("&") if x.startswith("query=")), "").lower()
            return self.send(200, json.dumps({"hits": [{"project_id": n, "title": t, "description": d, "downloads": k, "author": "mock"} for n, (t, d, k) in MODS.items() if want in t.lower()]}).encode())
        self.send(200, FILES[path]) if path in FILES else self.send(404, b"{}")
    def do_POST(self):
        self.rfile.read(int(self.headers.get("Content-Length", 0)))
        self.do_GET()

class Mc(socketserver.BaseRequestHandler):
    def handle(self):
        def vi(v):
            o = b""
            while v > 127: o += bytes([v & 127 | 128]); v >>= 7
            return o + bytes([v])
        self.request.recv(1024); time.sleep(0.02)
        j = json.dumps({"version": {"name": "1.21.4"}, "players": {"online": 37, "max": 200}, "description": {"text": "§aSurvival", "extra": [" bez cheatów, wstęp wolny"]}}).encode()
        body = b"\0" + vi(len(j)) + j
        self.request.sendall(vi(len(body)) + body)
        ping = self.request.recv(64)
        time.sleep(0.02); self.request.sendall(ping)

class S(socketserver.ThreadingTCPServer): allow_reuse_address = True
threading.Thread(target=S(("127.0.0.1", 25599), Mc).serve_forever, daemon=True).start()
print("gotowe", flush=True)
ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
