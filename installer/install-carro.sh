#!/usr/bin/env bash
# Carro Launcher — installer voor Android-headunits (macOS/Linux).
#
# Werkt ZONDER root via adb (USB-debugging of adb over wifi):
#   1. installeert de Carro Launcher met alle rechten
#   2. maakt Carro het standaard-startscherm
#   3. schakelt de oude launcher(s) uit (veilig: launchers die ook autodiensten draaien blijven aan)
#   4. zet het opstartlogo klaar in Download/Carro voor het fabrieksmenu
#
# Gebruik:  ./install-carro.sh [pad/naar/CarroLauncher.apk] [--ip 192.168.x.x] [--force] [--yes]
#   --force  ook launchers uitschakelen die autodiensten lijken te draaien (alleen als je zeker bent)
#   --yes    niet om bevestiging vragen
# Terugdraaien: ./restore-launcher.sh
set -euo pipefail

PKG="nl.carroautomotive.launcher"
COMPONENT="$PKG/.MainActivity"
LISTENER="$PKG/$PKG.media.CarroMediaListener"
HERE="$(cd "$(dirname "$0")" && pwd)"
APK=""
IP=""
FORCE=0
YES=0
STATE_FILE="$HERE/carro-disabled-launchers.txt"

while [ $# -gt 0 ]; do
  case "$1" in
    --ip) IP="$2"; shift 2 ;;
    --force) FORCE=1; shift ;;
    --yes|-y) YES=1; shift ;;
    -h|--help) sed -n '2,16p' "$0"; exit 0 ;;
    *) APK="$1"; shift ;;
  esac
done
[ -z "$APK" ] && APK="$(ls "$HERE"/*.apk 2>/dev/null | head -n1 || true)"

red()  { printf '\033[31m%s\033[0m\n' "$*"; }
ok()   { printf '\033[32m✔\033[0m %s\n' "$*"; }
step() { printf '\n\033[1m▶ %s\033[0m\n' "$*"; }

command -v adb >/dev/null || { red "adb niet gevonden. Installeer Android platform-tools."; exit 1; }
[ -f "$APK" ] || { red "APK niet gevonden. Geef het pad op: ./install-carro.sh CarroLauncher.apk"; exit 1; }

step "Verbinden met de headunit"
if [ -n "$IP" ]; then adb connect "$IP:5555" >/dev/null; fi
adb wait-for-device
SDK="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
MODEL="$(adb shell getprop ro.product.model | tr -d '\r')"
ok "Verbonden: $MODEL (Android API $SDK)"

step "Carro Launcher installeren"
adb install -r -g "$APK" >/dev/null
ok "Geïnstalleerd"
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true
adb shell cmd notification allow_listener "$LISTENER" 2>/dev/null && ok "Muziekbediening toegestaan" || echo "  (muziekbediening: sta later toe in de app)"
# Systeemrechten voor Dev Settings en de probleemoplossers (werkt via adb, zonder root)
adb shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS 2>/dev/null && ok "Systeemrechten voor Dev Settings gegeven" || echo "  (systeemrechten niet toegekend: Dev Settings werkt dan alleen-lezen)"
adb shell pm grant "$PKG" android.permission.READ_LOGS 2>/dev/null || true
adb shell dumpsys deviceidle whitelist +"$PKG" >/dev/null 2>&1 || true
# Updates installeren zonder extra toestemmingsscherm
adb shell appops set "$PKG" REQUEST_INSTALL_PACKAGES allow >/dev/null 2>&1 || true

step "CarPlay-app (ZLink / CPLink) zoeken"
CARPLAY="$(adb shell pm list packages 2>/dev/null | tr -d '\r' | sed 's/^package://' | grep -iE 'zlink|cplink|carplay|autokit|carlink' | grep -v 'projection.gearhead' || true)"
if [ -z "$CARPLAY" ]; then
  echo "  Geen CarPlay-app gevonden. Installeer ZLink/CPLink en draai dit script opnieuw (of koppel hem later in Carro)."
else
  for p in $CARPLAY; do
    [[ "$p" =~ ^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$ ]] || continue
    adb shell dumpsys deviceidle whitelist +"$p" >/dev/null 2>&1 && ok "$p blijft actief op de achtergrond (draadloos CarPlay valt niet weg)"
  done
fi

step "Carro als standaard-startscherm"
if [ "$SDK" -ge 29 ]; then
  adb shell cmd role add-role-holder --user 0 android.app.role.HOME "$PKG" >/dev/null 2>&1 \
    || adb shell cmd package set-home-activity "$COMPONENT" >/dev/null
else
  adb shell cmd package set-home-activity "$COMPONENT" >/dev/null
fi
ok "Standaard-startscherm ingesteld"

step "Carro Telefoon als standaard telefoon-app"
for perm in READ_CONTACTS READ_CALL_LOG CALL_PHONE READ_PHONE_STATE; do
  adb shell pm grant "$PKG" "android.permission.$perm" >/dev/null 2>&1 || true
done
if [ "$SDK" -ge 29 ]; then
  adb shell cmd role add-role-holder --user 0 android.app.role.DIALER "$PKG" >/dev/null 2>&1 || true
else
  adb shell telecom set-default-dialer "$PKG" >/dev/null 2>&1 || true
fi
if [ "$(adb shell telecom get-default-dialer 2>/dev/null | tr -d '\r')" = "$PKG" ]; then ok "Gesprekken verschijnen op het Carro-belscherm"; else echo "  (niet gelukt: kies later in Carro Telefoon 'Instellen')"; fi
if adb shell dumpsys telecom 2>/dev/null | tr -d '\r' | grep -qi "hfpclient\|bluetooth.*PhoneAccount\|HfpClientConnectionService"; then
  ok "Android geeft Bluetooth-gesprekken door (beste route)"
else
  echo "  Let op: Android meldt (nog) geen Bluetooth-telefoon. Verbind een telefoon en kijk in Dev Settings › Probleemoplossers › 'Bellen via Carro Telefoon'."
fi

step "Oude launcher(s) zoeken"
HOMES="$(adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null \
  | tr -d '\r' | grep '/' | sed 's#/.*##' | sed 's/^ *//' | sort -u)"
BOOT="$(adb shell cmd package query-receivers --brief -a android.intent.action.BOOT_COMPLETED 2>/dev/null \
  | tr -d '\r' | grep '/' | sed 's#/.*##' | sed 's/^ *//' | sort -u || true)"

TO_DISABLE=()
for p in $HOMES; do
  case "$p" in
    "$PKG"|com.android.settings|com.android.provision|*setupwizard*|*provision*) continue ;;
  esac
  [[ "$p" =~ ^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$ ]] || continue
  if [ "$FORCE" -eq 0 ] && grep -qx "$p" <<<"$BOOT"; then
    echo "  • $p blijft AAN: start mee bij opstarten (mogelijk autofuncties). Gebruik --force om toch uit te schakelen."
    continue
  fi
  TO_DISABLE+=("$p")
done

if [ ${#TO_DISABLE[@]} -eq 0 ]; then
  ok "Geen launchers om uit te schakelen"
else
  echo "  Uit te schakelen: ${TO_DISABLE[*]}"
  if [ "$YES" -eq 0 ]; then
    read -r -p "  Doorgaan? [j/N] " a
    [[ "$a" =~ ^[jJyY] ]] || { echo "  Overgeslagen."; TO_DISABLE=(); }
  fi
  for p in "${TO_DISABLE[@]}"; do
    adb shell pm disable-user --user 0 "$p" >/dev/null && { echo "$p" >> "$STATE_FILE"; ok "Uitgeschakeld: $p"; }
  done
fi

step "Opstartlogo klaarzetten"
adb shell mkdir -p /sdcard/Download/Carro
for f in "$HERE"/../bootlogo/carro_bootlogo_*.{png,bmp,jpg} "$HERE"/carro_bootlogo_*.{png,bmp,jpg}; do
  [ -f "$f" ] && adb push "$f" /sdcard/Download/Carro/ >/dev/null
done
ok "Logo staat in Download/Carro — kies het in het fabrieksmenu bij 'Opstartlogo'"
if adb shell 'su -c id' 2>/dev/null | grep -q 'uid=0'; then
  echo "  Root gevonden: open Carro › Instellingen › 'Carro-bootanimatie installeren' voor het geanimeerde logo."
fi

step "Klaar"
adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null
ok "Carro Launcher is actief. Terugdraaien kan met ./restore-launcher.sh"
