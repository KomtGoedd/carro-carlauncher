#!/usr/bin/env bash
# Zet de oude launcher(s) terug die door install-carro.sh zijn uitgeschakeld.
# Gebruik: ./restore-launcher.sh [--ip 192.168.x.x] [--uninstall]
set -euo pipefail
PKG="nl.carroautomotive.launcher"
HERE="$(cd "$(dirname "$0")" && pwd)"
STATE_FILE="$HERE/carro-disabled-launchers.txt"
IP=""; UNINSTALL=0
while [ $# -gt 0 ]; do
  case "$1" in --ip) IP="$2"; shift 2 ;; --uninstall) UNINSTALL=1; shift ;; *) shift ;; esac
done
[ -n "$IP" ] && adb connect "$IP:5555" >/dev/null
adb wait-for-device

if [ -f "$STATE_FILE" ]; then
  sort -u "$STATE_FILE" | while read -r p; do
    [[ "$p" =~ ^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$ ]] || continue
    adb shell pm enable "$p" >/dev/null && echo "✔ Weer ingeschakeld: $p"
  done
  rm -f "$STATE_FILE"
else
  echo "Geen lijst gevonden; zoek uitgeschakelde launchers…"
  adb shell pm list packages -d | tr -d '\r' | sed 's/package://' | grep -iE 'launcher|home' | while read -r p; do
    adb shell pm enable "$p" >/dev/null && echo "✔ Weer ingeschakeld: $p"
  done
fi

SDK="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
[ "$SDK" -ge 29 ] && adb shell cmd role remove-role-holder --user 0 android.app.role.HOME "$PKG" >/dev/null 2>&1 || true
[ "$SDK" -ge 29 ] && adb shell cmd role remove-role-holder --user 0 android.app.role.DIALER "$PKG" >/dev/null 2>&1 || true
if [ "$UNINSTALL" -eq 1 ]; then adb uninstall "$PKG" >/dev/null && echo "✔ Carro Launcher verwijderd"; fi
adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null
echo "Klaar. Kies op de headunit het gewenste startscherm."
