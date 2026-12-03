# Carro Launcher — installer voor Android-headunits (Windows / PowerShell).
# Zelfde stappen als install-carro.sh. Start via install-carro.bat (dubbelklik).
#
#   .\install-carro.ps1 [-Apk pad\CarroLauncher.apk] [-Ip 192.168.x.x] [-Force] [-Yes]
param(
    [string]$Apk = "",
    [string]$Ip = "",
    [switch]$Force,
    [switch]$Yes
)
$ErrorActionPreference = "Continue"   # adb schrijft naar stderr; Windows PowerShell 5.1 zou anders afbreken
$Pkg = "nl.carroautomotive.launcher"
$Component = "$Pkg/.MainActivity"
$Listener = "$Pkg/$Pkg.media.CarroMediaListener"
$Here = Split-Path -Parent $MyInvocation.MyCommand.Path
$StateFile = Join-Path $Here "carro-disabled-launchers.txt"
$PkgPattern = '^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$'

function Step($t) { Write-Host "`n> $t" -ForegroundColor White }
function Ok($t)   { Write-Host "  OK  $t" -ForegroundColor Green }
function Fail($t) { Write-Host "  FOUT  $t" -ForegroundColor Red; Read-Host "Druk op Enter om af te sluiten"; exit 1 }
# adb.exe: uit PATH, of uit een map 'platform-tools' naast dit script
$AdbExe = (Get-Command adb.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1).Source
if (-not $AdbExe) {
    $local = Join-Path $Here "platform-tools\adb.exe"
    if (Test-Path $local) { $AdbExe = $local } else { Fail "adb niet gevonden. Zet de map 'platform-tools' naast dit script of installeer Android platform-tools." }
}
function Invoke-Adb { & $AdbExe @args 2>$null }
if (-not $Apk) { $Apk = (Get-ChildItem -Path $Here -Filter *.apk | Select-Object -First 1).FullName }
if (-not $Apk -or -not (Test-Path $Apk)) { Fail "APK niet gevonden. Zet CarroLauncher.apk naast dit script." }

Step "Verbinden met de headunit"
if ($Ip) { Invoke-Adb connect "$($Ip):5555" | Out-Null }
& $AdbExe wait-for-device
$Sdk = [int]((Invoke-Adb shell getprop ro.build.version.sdk) -join "").Trim()
$Model = ((Invoke-Adb shell getprop ro.product.model) -join "").Trim()
Ok "Verbonden: $Model (Android API $Sdk)"

Step "Carro Launcher installeren"
& $AdbExe install -r -g "$Apk" | Out-Null
if ($LASTEXITCODE -ne 0) { Fail "Installeren mislukt." }
Ok "Geinstalleerd"
Invoke-Adb shell pm grant $Pkg android.permission.ACCESS_FINE_LOCATION | Out-Null
Invoke-Adb shell cmd notification allow_listener $Listener | Out-Null
if ($LASTEXITCODE -eq 0) { Ok "Muziekbediening toegestaan" } else { Write-Host "  (muziekbediening: sta later toe in de app)" }
# Systeemrechten voor Dev Settings en de probleemoplossers (werkt via adb, zonder root)
Invoke-Adb shell pm grant $Pkg android.permission.WRITE_SECURE_SETTINGS | Out-Null
if ($LASTEXITCODE -eq 0) { Ok "Systeemrechten voor Dev Settings gegeven" } else { Write-Host "  (systeemrechten niet toegekend: Dev Settings werkt dan alleen-lezen)" }
Invoke-Adb shell pm grant $Pkg android.permission.READ_LOGS | Out-Null
Invoke-Adb shell dumpsys deviceidle whitelist "+$Pkg" | Out-Null
# Updates installeren zonder extra toestemmingsscherm
Invoke-Adb shell appops set $Pkg REQUEST_INSTALL_PACKAGES allow 2>$null | Out-Null

Step "CarPlay-app (ZLink / CPLink) zoeken"
$carplay = Invoke-Adb shell pm list packages | ForEach-Object { $_.Trim() -replace '^package:', '' } |
    Where-Object { $_ -match 'zlink|cplink|carplay|autokit|carlink' -and $_ -notmatch 'projection\.gearhead' -and $_ -match $PkgPattern }
if (-not $carplay) {
    Write-Host "  Geen CarPlay-app gevonden. Installeer ZLink/CPLink en draai dit script opnieuw (of koppel hem later in Carro)."
} else {
    foreach ($p in $carplay) {
        Invoke-Adb shell dumpsys deviceidle whitelist "+$p" | Out-Null
        if ($LASTEXITCODE -eq 0) { Ok "$p blijft actief op de achtergrond (draadloos CarPlay valt niet weg)" }
    }
}

Step "Carro als standaard-startscherm"
if ($Sdk -ge 29) {
    Invoke-Adb shell cmd role add-role-holder --user 0 android.app.role.HOME $Pkg | Out-Null
    if ($LASTEXITCODE -ne 0) { Invoke-Adb shell cmd package set-home-activity $Component | Out-Null }
} else {
    Invoke-Adb shell cmd package set-home-activity $Component | Out-Null
}
Ok "Standaard-startscherm ingesteld"

Step "Carro Telefoon als standaard telefoon-app"
foreach ($perm in 'READ_CONTACTS','READ_CALL_LOG','CALL_PHONE','READ_PHONE_STATE') {
    Invoke-Adb shell pm grant $Pkg "android.permission.$perm" 2>$null | Out-Null
}
if ($Sdk -ge 29) {
    Invoke-Adb shell cmd role add-role-holder --user 0 android.app.role.DIALER $Pkg 2>$null | Out-Null
} else {
    Invoke-Adb shell telecom set-default-dialer $Pkg 2>$null | Out-Null
}
$telecom = (Invoke-Adb shell dumpsys telecom 2>$null) -join "`n"
if ($telecom -match "(?i)hfpclient|HfpClientConnectionService") {
    Ok "Android geeft Bluetooth-gesprekken door (beste route)"
} else {
    Write-Host "  Let op: Android meldt (nog) geen Bluetooth-telefoon. Verbind een telefoon en kijk in Dev Settings > Probleemoplossers > 'Bellen via Carro Telefoon'."
}

Step "Oude launcher(s) zoeken"
function PackagesFrom($lines) {
    $lines | ForEach-Object { $_.Trim() } | Where-Object { $_ -match '/' } | ForEach-Object { ($_ -split '/')[0].Trim() } | Sort-Object -Unique
}
$homes = PackagesFrom (Invoke-Adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME)
$boot = PackagesFrom (Invoke-Adb shell cmd package query-receivers --brief -a android.intent.action.BOOT_COMPLETED)

$toDisable = @()
foreach ($p in $homes) {
    if ($p -eq $Pkg -or $p -eq "com.android.settings" -or $p -eq "com.android.provision" -or $p -like "*setupwizard*" -or $p -like "*provision*") { continue }
    if ($p -notmatch $PkgPattern) { continue }
    if (-not $Force -and ($boot -contains $p)) {
        Write-Host "  - $p blijft AAN: start mee bij opstarten (mogelijk autofuncties). Gebruik -Force om toch uit te schakelen."
        continue
    }
    $toDisable += $p
}
if ($toDisable.Count -eq 0) {
    Ok "Geen launchers om uit te schakelen"
} else {
    Write-Host "  Uit te schakelen: $($toDisable -join ', ')"
    $go = $true
    if (-not $Yes) { $a = Read-Host "  Doorgaan? [j/N]"; $go = $a -match '^[jJyY]' }
    if ($go) {
        foreach ($p in $toDisable) {
            Invoke-Adb shell pm disable-user --user 0 $p | Out-Null
            if ($LASTEXITCODE -eq 0) { Add-Content -Path $StateFile -Value $p; Ok "Uitgeschakeld: $p" }
        }
    } else { Write-Host "  Overgeslagen." }
}

Step "Opstartlogo klaarzetten"
Invoke-Adb shell mkdir -p /sdcard/Download/Carro | Out-Null
$logos = @()
$logos += Get-ChildItem -Path (Join-Path $Here "..\bootlogo") -Filter "carro_bootlogo_*" -ErrorAction SilentlyContinue
$logos += Get-ChildItem -Path $Here -Filter "carro_bootlogo_*" -ErrorAction SilentlyContinue
foreach ($f in $logos) { Invoke-Adb push $f.FullName /sdcard/Download/Carro/ | Out-Null }
Ok "Logo staat in Download/Carro - kies het in het fabrieksmenu bij 'Opstartlogo'"
$su = (Invoke-Adb shell "su -c id") -join ""
if ($su -match "uid=0") { Write-Host "  Root gevonden: open Carro > Instellingen > 'Carro-bootanimatie installeren' voor het geanimeerde logo." }

Step "Klaar"
Invoke-Adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME | Out-Null
Ok "Carro Launcher is actief. Terugdraaien kan met restore-launcher.bat"
Read-Host "Druk op Enter om af te sluiten"
