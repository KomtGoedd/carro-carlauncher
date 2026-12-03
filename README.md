# Carro Launcher

Een eigen startscherm voor Android-headunits in de huisstijl van **Carro Automotive**: diep zwart, Carro-rood en wit. Bedoeld als strakke vervanger van de standaard Chinese launchers op onder meer de Junsun-units die Carro inbouwt.

![Startscherm](app/src/test/snapshots/images/nl.carroautomotive.launcher.ui_ScreenshotTest_home_playing.png)

## Wat zit erin

| | |
|---|---|
| **Startscherm** | Grote klok met datum en begroeting, GPS-snelheid met geanimeerde snelheidsboog en rijrichting, een navigatiekaart die je gekozen navigatie-app opent, een *Nu speelt*-kaart (hoes, titel, voortgang, bediening) voor elke muziek-app, een CarPlay-tegel en vijf vrij in te delen app-tegels. |
| **CarPlay / Android Auto** | Integratie met ontvanger-apps als **ZLink** en **CPLink**. De tegel ziet wanneer een iPhone of Android-telefoon via USB wordt aangesloten (rode gloed, pulserend icoon) en kan de app dan automatisch openen. Lang indrukken kiest een andere app. |
| **Alles aanpasbaar** | Houd een tegel, de navigatiekaart, de muziekhoes, de CarPlay-tegel of een knop in de zijbalk ingedrukt en kies een andere app. Alles staat ook overzichtelijk onder *Instellingen › Startscherm indelen*. |
| **Dev Settings** | Een aparte app (eigen rood icoon) voor installateurs, beveiligd met een pincode. Bevat automatische probleemoplossers, ontwikkelaarsopties, systeeminfo, een diagnoserapport en service-acties. Zie hieronder. |
| **App-lade** | Alle apps op alfabet, zoeken, vloeiend inschuiven. Lang indrukken: op een tegel zetten, als navigatie/muziek/telefoon kiezen, of app-info. |
| **Animaties** | Kaarten komen gespreid binnen. Knoppen veren mee (spring). De klok schuift per minuut door. Op de kaart loopt de route en pulseert je positie. De equalizer beweegt mee met de muziek en apps zoomen open. |
| **Touch-geluid** | Eigen, zachte geluiden (tik, openen, terug, schakelaar) in plaats van de schelle systeemklik. Volume instelbaar, uit te zetten, met haptische tik. |
| **Automatische inrichting** | Herkent bij de eerste start de juiste apps voor navigatie, muziek, telefoon (BT), radio, camera/DVR en auto-instellingen. Dat gebeurt via bekende pakketnamen en trefwoorden (`com.syu.*`, `com.microntek.*`, `com.junsun.*`…). |
| **Installatie-assistent** | Eén scherm met vijf stappen en hun status: standaard-startscherm, GPS, muziekbediening, oude launcher uitschakelen en opstartlogo. |
| **Oude launcher uitschakelen** | Met root vanuit de app, zonder root via het PC-script. Veilig: launchers die ook autodiensten draaien blijven aan (zie hieronder). Alles is terug te draaien. |
| **Opstartlogo** | Een geanimeerde Carro-bootanimatie (1280×720) en een statisch logo voor het fabrieksmenu. Ze verschijnen alleen bij een volledige herstart, niet bij terugkomen uit standby. |

## Installeren op een headunit

Er zijn drie routes, van meest naar minst compleet.

### Route A: via de PC (aanbevolen, geen root nodig)

1. Zet op de headunit **USB-foutopsporing** aan. Dat zit meestal onder *Instellingen › Over › 7× tikken op buildnummer › Ontwikkelaarsopties*. Sommige units hebben in plaats daarvan *adb via wifi*.
2. Zet `CarroLauncher.apk` in de map `installer/`. Zet daar ook Android *platform-tools* neer (`installer/platform-tools/adb.exe`), of zorg dat `adb` in je PATH staat.
3. Start het script:
   - **Windows**: dubbelklik `installer/install-carro.bat` (via wifi: `install-carro.bat -Ip 192.168.1.50`).
   - **macOS/Linux**: `./installer/install-carro.sh` (via wifi: `--ip 192.168.1.50`).

Het script:
- installeert de app met alle rechten, inclusief de systeemrechten voor Dev Settings;
- zet ZLink/CPLink op de witte lijst van energiebesparing;
- maakt Carro het standaard-startscherm;
- schakelt de oude launcher(s) uit met `pm disable-user`;
- zet het opstartlogo in `Download/Carro` op de unit.

De lijst van uitgeschakelde launchers wordt bewaard. Terugdraaien kan met `restore-launcher.bat` / `.sh` (`-Uninstall` verwijdert Carro ook).

### Route B: op de unit zelf, met root

Installeer de APK (bijvoorbeeld via USB-stick en een bestandsbeheerder) en open Carro. De assistent detecteert root en doet alles zelf, ook de geanimeerde bootanimatie.

### Route C: geen root, geen PC

Installeer de APK en kies in de assistent **Carro als startscherm**. De oude launcher blijft geïnstalleerd, maar de Home-knop gaat voortaan naar Carro. Android staat een gewone app niet toe om een andere app uit te schakelen, dus daarvoor is route A of B nodig.

## CarPlay met ZLink / CPLink

Carro zoekt bij de eerste start zelf naar een CarPlay-ontvanger-app. Dat gebeurt op app-naam en pakketnaam (`zlink`, `cplink`, `carplay`, `autokit`, `carlink`) en die app wordt aan de CarPlay-tegel gekoppeld. Zo werkt het:
- **Bedraad:** sluit je een iPhone of Android-telefoon via USB aan terwijl het startscherm open is, dan meldt de tegel dat. Staat *CarPlay automatisch openen* aan (standaard), dan start Carro de app direct.
- **Draadloos:** tik op de tegel. Het PC-script zet ZLink/CPLink op de witte lijst van energiebesparing. Anders kan Android de app op de achtergrond afsluiten, en dan valt draadloos CarPlay weg.
- Met meerdere ontvanger-apps of een andere naam: houd de tegel ingedrukt en kies de juiste app.

## Carro Telefoon

Een aparte app met eigen icoon (*Telefoon*), in dezelfde installatie. Hij vervangt de Bluetooth-telefoonapp van Junsun: toetsenblok met T9-zoeken (op naam en nummer), recente oproepen (gegroepeerd, gemiste in rood), contacten met snel-naar-letter, favorieten als grote tegels, gekoppelde telefoons, en een volledig belscherm met opnemen/weigeren, dempen, toetsen (DTMF), *via telefoon* (privé) en wacht.

**Hoe bellen werkt.** Junsun-units gebruiken de MediaTek-combichip (MT6625N), dus de Bluetooth-telefoon loopt via de standaard Android-Bluetooth (HFP-client + PBAP). Is Carro de *standaard telefoon-app*, dan geeft Android elk gesprek aan Carro (`InCallService`) en verschijnt het Carro-belscherm, ook bovenop navigatie. Contacten en belgeschiedenis haalt Android zelf van de telefoon (PBAP) in de gewone Contacten/Oproeplijst, en Carro leest die.

Het PC-script regelt dat (rechten + `role DIALER`) en meldt of Android Bluetooth-gesprekken doorgeeft. Lukt dat op een unit niet (de fabrieks-app `com.ts.MainUI` regelt dan alles zelf), dan valt Carro automatisch terug op de fabrieks-app: bellen opent het Junsun-belscherm, met knoppen naar contacten/recent in die app. Dev Settings › *Bellen via Carro Telefoon* laat zien welke route actief is en zet het zo nodig recht.

Het startscherm (telefoonknop en de tegel *Telefoon*) opent na de update eenmalig Carro Telefoon; via lang indrukken kies je weer iets anders.

## Weergave, widgets en extra's (1.6)

- **Zoom** (Instellingen › Weergave): Klein/Normaal/Groot/Extra groot. Kleine schermen (bijv. 7 inch 1024×600) starten automatisch op *Groot*. Alles schaalt mee; kaarten passen hun inhoud aan de breedte aan.
- **Kleurthema's**: Carro (rood, standaard), Oceaan, Smaragd, Amber, Violet, Roze, Zilver.
- **Widgets**: drie vrije plekken (lang indrukken of Instellingen): Klok & snelheid, Navigatie, Muziek, Snelheidsmeter, Favorieten (één tik bellen), Snelinstellingen (volume, helderheid, wifi, Bluetooth, scherm uit).
- **Phone Link**-tegel (CarPlay / Android Auto via ZLink/CPLink) met *pauzeren*: stopt de app en houdt de wifi van de unit aan, zodat YouTube e.d. internet hebben zonder Bluetooth op de telefoon uit te zetten.
- **Bluetooth**-scherm in de zijbalk: aan/uit, zichtbaar maken, zoeken, koppelen, verbinden, verbreken, verwijderen.
- **Opstartlogo zonder root/pc**: Instellingen › Opstartlogo › *Opstartlogo instellen* maakt het logo in schermresolutie (BMP/PNG/JPG) en begeleidt naar het fabrieksmenu.
- Terug op het startscherm doet niets meer (voorheen kon je in het oude fabrieksmenu belanden).

## Releases via GitHub

Nieuwe versie uitbrengen: verhoog `versionCode`/`versionName` in `app/build.gradle.kts`, commit, en push een tag:

```
git tag -a v1.8.0 -m "Wat is er nieuw"
git push origin main v1.8.0
```

De workflow `.github/workflows/release.yml` genereert de assets (o.a. de bootanimatie, die niet in git staat — lokaal: `python3 tools/generate_assets.py`), bouwt de ondertekende APK en maakt een release met `CarroLauncher.apk` + `update.json`. Alle units vinden hem via internet (Instellingen › Updates, bij opstarten en elke 6 uur). Sleutel staat in de repository-secrets `CARRO_KEYSTORE_B64` / `CARRO_KEYSTORE_PASSWORD`.

## Updates (update-server)

**Eigen pc als update-server (aanbevolen):** map `pc-tools/`. Dubbelklik *Start update-server.bat* (of `carro server`), zet nieuwe APK's (`CarroLauncher-<versie>-<code>.apk`) in `pc-tools/updates` of gebruik `carro publish <apk> "notities"`. De server roept zich elke 2 s via UDP-broadcast (poort 8766) aan op het netwerk; Carro vindt hem bij *Instellingen › Updates*, bij opstarten en zodra de unit met wifi verbindt. http wordt alleen naar privé-adressen toegestaan; de APK wordt gecontroleerd met SHA-256 en moet met de Carro-sleutel ondertekend zijn. `pc-tools/carro.py` doet hetzelfde op Mac/Linux.


Carro controleert zelf op updates: bij opstarten (na 45 s) en daarna elke 6 uur, of via *Instellingen › Updates*. Gevonden versie → melding; *Installeren* downloadt de APK, controleert de SHA-256 en installeert (met root stil, anders één bevestiging van Android; het PC-script zet die toestemming alvast aan).

- Standaard-adres: `https://github.com/KomtGoedd/carro-carlauncher/releases/latest/download/update.json` (werkt zodra die repo **publiek** is). Ander adres: `updateUrl=https://…/update.json` in `carro.properties`.
- Nieuwe versie uitbrengen: versionCode ophogen, `./gradlew assembleRelease`, `python3 tools/publish_update.py --notes "…"`, en `dist/CarroLauncher.apk` + `dist/update.json` uploaden (bijv. `gh release create v1.3.1 dist/* --notes "…"`).
- **Bewaar de ondertekeningssleutel** (`carro-release.p12` + `keystore.properties`) veilig: zonder dezelfde sleutel weigeren de units elke update.

## Dev Settings

Je opent Dev Settings via het eigen app-icoon, of via *Instellingen › Over › Dev Settings*. Hij vraagt altijd een pincode: 4 tot 8 cijfers, en na 5 foute pogingen een lockout die steeds verdubbelt (30 s, 60 s, …). Ben je langer dan een minuut weg, dan vergrendelt hij weer.

**Standaard-pincode instellen:** maak `carro.properties` in de projectroot (staat in `.gitignore`) met `devPin=123456` en bouw opnieuw. Zonder dat bestand is de pin `0000` en toont Dev Settings een waarschuwing. Per unit kan de pin ook in Dev Settings zelf gewijzigd worden; dan wordt alleen een gezouten hash bewaard.

| Onderdeel | Inhoud |
|---|---|
| **Probleemoplossers** | 14 automatische controles, elk met *Oplossen* en bovenaan *Alles oplossen*: Carro als startscherm, bellen via Carro Telefoon, oude launcher weer actief (bijv. na firmware-update), CarPlay-app gekoppeld, CarPlay blijft actief op de achtergrond, muziekbediening, GPS, Bluetooth, internet, automatische tijd, opslag, werkgeheugen, systeemanimaties en de bootanimatie. Wat Android niet automatisch toestaat, opent direct het juiste instellingenscherm. |
| **Ontwikkelaar** | USB-foutopsporing, ADB via wifi (root), scherm aan houden, aanrakingen tonen, aanwijzerlocatie, animatiesnelheid, plus snelkoppelingen naar Android-ontwikkelaarsopties en de fabrieksinstellingen. |
| **Systeem** | Toestel, firmware, platform, scherm, opslag, IP-adres en rechten. *Diagnoserapport exporteren* zet info, controles en log in `Download/Carro`, handig voor support. Verder launcher herstarten en headunit/recovery herstarten (root). |
| **Launcher** | Indeling terugzetten, iconen verversen, installatie-assistent opnieuw tonen. |
| **Beveiliging** | Pincode wijzigen, nu vergrendelen. |

Ontwikkelaarsopties wijzigen vereist systeemrechten. Het PC-script geeft die via adb (`WRITE_SECURE_SETTINGS`, `READ_LOGS`), zonder root. Is de unit zonder het script geïnstalleerd en niet geroot, dan toont Dev Settings ze alleen-lezen.

## Veiligheid: wanneer blijft de oude launcher aan?

Op Chinese headunits zit fabriekslogica (MCU, CAN-bus, achteruitrijcamera) soms in hetzelfde pakket als de launcher. Zo'n pakket uitschakelen kan autofuncties breken. Carro schakelt een launcher daarom **niet** uit als die:
- mee start bij het opstarten (BOOT_COMPLETED-receiver), of
- als systeemproces draait, of
- een permanente dienst is.

Carro is dan wél het startscherm; je ziet de oude launcher niet meer. Weet je zeker dat het kan, gebruik dan `--force` / `-Force`. Android's eigen vangnet (`com.android.settings` FallbackHome) en setup-wizards worden nooit aangeraakt.

## Opstartlogo

Een headunit toont bij een koude start twee dingen na elkaar:

| Laag | Wat | Hoe vervang je het |
|---|---|---|
| **1. Bootloader-logo** | Het eerste stilstaande beeld direct na stroom aan | Via het **fabrieksmenu** van de unit (vaak *Instellingen › Auto/Fabrieksinstellingen › Opstartlogo*). Kies `carro_bootlogo_1280x720.png` (of `.bmp`/`.jpg`, afhankelijk van wat het menu accepteert) uit `Download/Carro` of van een USB-stick. De code voor het fabrieksmenu verschilt per firmware; vraag die bij Junsun op of zoek hem in de handleiding. |
| **2. Bootanimatie** | De animatie terwijl Android opstart | **Root nodig.** In Carro: *Instellingen › Carro-bootanimatie installeren*. Met Magisk gebeurt dat systemless als module. Zonder Magisk vervangt Carro het bestand op de actieve locatie (`/product`, `/oem` of `/system/media`), met een back-up in `/sdcard/Carro/backup`. Terugzetten kan vanuit hetzelfde menu. |

Terugkomen uit standby (contact aan) slaat beide lagen over. Het logo zie je dus alleen bij een volledige herstart, precies zoals bedoeld.

De bestanden staan ook los in [`bootlogo/`](bootlogo/), handig voor de USB-stick-route.

## Ontwikkelen

Vereist: JDK 17+, Android SDK (platform 35, build-tools 35).

```bash
./gradlew :app:testDebugUnitTest          # unit-tests + screenshot-verificatie
./gradlew :app:recordPaparazziDebug       # screenshots opnieuw renderen (1280x720, mdpi)
./gradlew :app:assembleRelease            # APK in app/build/outputs/apk/release/
python3 tools/generate_assets.py          # logo, iconen, geluiden, bootanimatie opnieuw genereren
```

**Release-signing:** maak `keystore.properties` in de projectroot (staat in `.gitignore`):

```properties
storeFile=carro-release.jks
storePassword=…
keyAlias=carro
keyPassword=…
```

Zonder dat bestand wordt de release met de debug-sleutel getekend. Dat is prima om te testen, maar gebruik voor uitrol één vaste sleutel en bewaar die goed. Updates moeten met dezelfde sleutel getekend zijn, anders moet de app eerst verwijderd worden.

### Projectstructuur

```
app/src/main/java/nl/carroautomotive/launcher/
├── MainActivity.kt / LauncherViewModel.kt / CarroApp.kt
├── apps/      AppRepository (alle apps, live), DefaultApps (automatische app-keuze)
├── carplay/   PhoneProjection (telefoon/ZLink-herkenning, getest), CarPlayRepository (USB)
├── dev/       Dev Settings: PinGuard, Troubleshooter + Checks, DevSettingsActivity
├── media/     MediaRepository (actieve mediasessie), CarroMediaListener
├── drive/     DriveRepository (GPS-snelheid, rijrichting)
├── status/    StatusRepository (bluetooth, netwerk)
├── sound/     SoundFx (touch-geluiden)
├── system/    TakeoverPlanner, BootAnimationPlanner (pure logica, getest),
│              RootShell, HomeLaunchers, SystemActions (de 'installer'), Privileged
└── ui/        theme, components (pressable/feedback), home, apps, settings, setup
installer/     PC-scripts (Windows .bat/.ps1, macOS/Linux .sh)
bootlogo/      statische opstartlogo's (1280x720, 1024x600)
tools/         generate_assets.py + bronlogo
```

## Bekende beperkingen / volgende stappen

- **Carro Telefoon is op internet-onderzoek gebaseerd, niet op een eigen Junsun-unit.** Of Android de Bluetooth-gesprekken doorgeeft (de mooie route), blijkt pas op de unit; het installatiescript en Dev Settings melden het. Anders werkt de terugvalroute via de Junsun-app.

- **Nog niet op een echte Junsun-unit getest.** De UI is pixel-gerenderd op 1280×720 (zie `app/src/test/snapshots/images/`) en de installer-logica is met tests en een gesimuleerde adb gecontroleerd. Eerst op één unit proberen voordat je breed uitrolt.
- De PowerShell-scripts zijn zorgvuldig nagelezen, maar niet op Windows uitgevoerd.
- De pakketnaam van CPLink kon ik niet verifiëren; die wordt herkend op app-naam. Heet de app op jullie units anders, koppel hem dan één keer handmatig (lang indrukken op de CarPlay-tegel).
- Automatisch openen bij aansluiten werkt als het startscherm zichtbaar is. Draait er al een andere app op de voorgrond, dan laat Android Carro die niet onderbreken.
- De fabrieks-radio en -instellingen worden als app geopend. Een eigen radio-widget vereist de (niet-publieke) MCU-API van de fabrikant.
- Wil je stuurwielknoppen anders laten werken, dan gaat dat via de fabrieksinstellingen van de unit, niet via de launcher.
