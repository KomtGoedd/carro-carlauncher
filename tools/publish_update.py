#!/usr/bin/env python3
"""
Maakt een update klaar voor de Carro update-server.

    python3 tools/publish_update.py [--notes "Wat is er nieuw"] [--out dist]

Leest versionCode/versionName uit app/build.gradle.kts, kopieert de release-APK naar
<out>/CarroLauncher.apk en schrijft <out>/update.json met de SHA-256. Upload daarna BEIDE
bestanden naar de plek waar 'updateUrl' naar wijst. Standaard is dat een GitHub Release
(publieke repo), dan worden ze automatisch 'latest':

    gh release create v1.3.0 dist/CarroLauncher.apk dist/update.json --title "Carro 1.3.0" --notes "…"

Units halen de update vanzelf op (bij opstarten en elke 6 uur), of via Instellingen › Updates.
"""
import argparse
import hashlib
import json
import pathlib
import re
import shutil
import sys

root = pathlib.Path(__file__).resolve().parent.parent
ap = argparse.ArgumentParser()
ap.add_argument("--notes", default="")
ap.add_argument("--out", default=str(root / "dist"))
ap.add_argument("--apk", default=str(root / "app/build/outputs/apk/release/app-release.apk"))
a = ap.parse_args()

gradle = (root / "app/build.gradle.kts").read_text()
code = int(re.search(r"versionCode\s*=\s*(\d+)", gradle).group(1))
name = re.search(r'versionName\s*=\s*"([^"]+)"', gradle).group(1)

apk = pathlib.Path(a.apk)
if not apk.exists():
    sys.exit(f"Geen APK op {apk}. Bouw eerst: ./gradlew assembleRelease")
if not (root / "keystore.properties").exists():
    sys.exit("keystore.properties ontbreekt: zonder de Carro-sleutel weigeren units de update.")

out = pathlib.Path(a.out)
out.mkdir(parents=True, exist_ok=True)
shutil.copyfile(apk, out / "CarroLauncher.apk")
sha = hashlib.sha256((out / "CarroLauncher.apk").read_bytes()).hexdigest()
manifest = {"versionCode": code, "versionName": name, "apk": "CarroLauncher.apk", "sha256": sha, "notes": a.notes}
(out / "update.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
print(f"Klaar: {out}/CarroLauncher.apk + update.json  (versie {name}, code {code})")
