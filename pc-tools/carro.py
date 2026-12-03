#!/usr/bin/env python3
"""
Carro pc-hulpprogramma (zelfde werking als carro.ps1 voor Windows).

  carro server [map]                 Update-server starten: deelt de map 'updates' via wifi.
                                      Headunits op hetzelfde netwerk vinden hem vanzelf.
  carro publish <apk> [notities]     Nieuwe versie klaarzetten (kopieert de APK naar 'updates').
  carro status                       Laat zien welke versie klaarstaat.
  carro install <ip-unit> <apk>      Direct installeren via adb over wifi.
  carro popup-uit <ip-unit>          Junsun-belpopup ('Call Active') uitschakelen via adb.
  carro popup-aan <ip-unit>          Junsun-belpopup weer aanzetten.
  carro overlay <ip-unit>            Carro-belscherm boven alles toestaan via adb.

APK-namen: CarroLauncher-<versie>-<code>.apk (zo lever ik ze aan), bijv. CarroLauncher-1.7.0-13.apk.
"""
import hashlib
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

HTTP_PORT = 8765
UDP_PORT = 8766
PKG = "nl.carroautomotive.launcher"
VENDOR_CALL_UI = "com.autochips.bluetooth"
NAME = re.compile(r"^CarroLauncher-(?P<name>[0-9][0-9A-Za-z.\-]*?)-(?P<code>\d+)\.apk$")
HERE = Path(__file__).resolve().parent


def updates_dir(arg=None) -> Path:
    d = Path(arg) if arg else HERE / "updates"
    d.mkdir(parents=True, exist_ok=True)
    return d


def newest(d: Path):
    best = None
    for f in d.iterdir():
        m = NAME.match(f.name)
        if m and (best is None or int(m["code"]) > best[1]):
            best = (f, int(m["code"]), m["name"])
    return best


_sha_cache = {}


def sha256(f: Path) -> str:
    key = (f.name, f.stat().st_size, f.stat().st_mtime)
    if key not in _sha_cache:
        h = hashlib.sha256()
        with f.open("rb") as fh:
            for chunk in iter(lambda: fh.read(1 << 20), b""):
                h.update(chunk)
        _sha_cache[key] = h.hexdigest()
    return _sha_cache[key]


def manifest(d: Path):
    n = newest(d)
    if not n:
        return None
    f, code, name = n
    notes = (d / (f.name + ".txt")).read_text("utf-8").strip() if (d / (f.name + ".txt")).exists() else ""
    return {"versionCode": code, "versionName": name, "apk": f.name, "sha256": sha256(f), "notes": notes}


def local_ips():
    ips = set()
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("10.255.255.255", 1))
        ips.add(s.getsockname()[0])
        s.close()
    except OSError:
        pass
    try:
        for info in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
            ips.add(info[4][0])
    except OSError:
        pass
    return sorted(ip for ip in ips if not ip.startswith("127."))


def serve(d: Path):
    class H(BaseHTTPRequestHandler):
        def log_message(self, fmt, *a):
            print(f"  {self.client_address[0]}  {fmt % a}")

        def do_GET(self):
            path = self.path.split("?")[0].lstrip("/")
            if path == "update.json":
                m = manifest(d)
                if not m:
                    return self.send_error(404, "Nog geen APK in de map updates")
                body = json.dumps(m).encode()
                self.send_response(200)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)
                return
            f = d / path
            if not NAME.match(path) or not f.is_file():
                return self.send_error(404)
            self.send_response(200)
            self.send_header("Content-Type", "application/vnd.android.package-archive")
            self.send_header("Content-Length", str(f.stat().st_size))
            self.end_headers()
            with f.open("rb") as fh:
                shutil.copyfileobj(fh, self.wfile)

    srv = ThreadingHTTPServer(("0.0.0.0", HTTP_PORT), H)

    def announce():
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
        while True:
            for ip in local_ips():
                msg = f"CARRO-UPDATE 1 http://{ip}:{HTTP_PORT}/update.json".encode()
                for target in ("255.255.255.255", ip.rsplit(".", 1)[0] + ".255"):
                    try:
                        s.sendto(msg, (target, UDP_PORT))
                    except OSError:
                        pass
            time.sleep(2)

    threading.Thread(target=announce, daemon=True).start()
    m = manifest(d)
    print("Carro update-server draait.")
    print(f"  Map:     {d}")
    print(f"  Adres:   " + ", ".join(f"http://{ip}:{HTTP_PORT}/update.json" for ip in local_ips()))
    print(f"  Versie:  {m['versionName']} (code {m['versionCode']})" if m else "  Versie:  nog geen APK — gebruik: carro publish <apk>")
    print("Laat dit venster open. Headunits op hetzelfde wifi vinden de server vanzelf (Instellingen > Updates).")
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        print("Gestopt.")


def publish(apk: str, notes: str, d: Path):
    src = Path(apk)
    if not src.is_file():
        sys.exit(f"Bestand niet gevonden: {apk}")
    if not NAME.match(src.name):
        sys.exit("Naam moet zijn: CarroLauncher-<versie>-<code>.apk (bijv. CarroLauncher-1.7.0-13.apk)")
    shutil.copyfile(src, d / src.name)
    if notes:
        (d / (src.name + ".txt")).write_text(notes, "utf-8")
    m = manifest(d)
    print(f"Klaar: {src.name} staat in {d}. Nieuwste versie: {m['versionName']} (code {m['versionCode']}).")
    print("Start de server (carro server) als die nog niet draait; de headunit haalt hem op via Instellingen > Updates.")


def adb(ip: str, *args):
    exe = shutil.which("adb") or str(HERE / "adb")
    subprocess.run([exe, "connect", f"{ip}:5555"], check=False)
    return subprocess.run([exe, "-s", f"{ip}:5555", *args], check=False).returncode


def main(argv):
    if len(argv) < 2 or argv[1] in ("-h", "--help", "help"):
        print(__doc__)
        return 0
    cmd, rest = argv[1], argv[2:]
    if cmd == "server":
        serve(updates_dir(rest[0] if rest else None))
    elif cmd == "publish" and rest:
        publish(rest[0], " ".join(rest[1:]), updates_dir())
    elif cmd == "status":
        m = manifest(updates_dir())
        print(json.dumps(m, indent=2) if m else "Nog geen APK in de map updates.")
    elif cmd == "install" and len(rest) == 2:
        return adb(rest[0], "install", "-r", rest[1])
    elif cmd == "popup-uit" and rest:
        return adb(rest[0], "shell", "pm", "disable-user", "--user", "0", VENDOR_CALL_UI)
    elif cmd == "popup-aan" and rest:
        return adb(rest[0], "shell", "pm", "enable", VENDOR_CALL_UI)
    elif cmd == "overlay" and rest:
        return adb(rest[0], "shell", "appops", "set", PKG, "SYSTEM_ALERT_WINDOW", "allow")
    else:
        print(__doc__)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
