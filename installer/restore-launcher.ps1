# Zet de oude launcher(s) terug die door install-carro.ps1 zijn uitgeschakeld.
#   .\restore-launcher.ps1 [-Ip 192.168.x.x] [-Uninstall]
param([string]$Ip = "", [switch]$Uninstall)
$Pkg = "nl.carroautomotive.launcher"
$Here = Split-Path -Parent $MyInvocation.MyCommand.Path
$StateFile = Join-Path $Here "carro-disabled-launchers.txt"
$AdbExe = (Get-Command adb.exe -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1).Source
if (-not $AdbExe) { $AdbExe = Join-Path $Here "platform-tools\adb.exe" }
function Invoke-Adb { & $AdbExe @args 2>$null }
if ($Ip) { Invoke-Adb connect "$($Ip):5555" | Out-Null }
Invoke-Adb wait-for-device

if (Test-Path $StateFile) {
    Get-Content $StateFile | Sort-Object -Unique | Where-Object { $_ -match '^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$' } | ForEach-Object {
        Invoke-Adb shell pm enable $_ | Out-Null
        Write-Host "  OK  Weer ingeschakeld: $_" -ForegroundColor Green
    }
    Remove-Item $StateFile
} else {
    Write-Host "Geen lijst gevonden; zoek uitgeschakelde launchers..."
    Invoke-Adb shell pm list packages -d | ForEach-Object { $_.Trim() -replace '^package:', '' } | Where-Object { $_ -match 'launcher|home' } | ForEach-Object {
        Invoke-Adb shell pm enable $_ | Out-Null
        Write-Host "  OK  Weer ingeschakeld: $_" -ForegroundColor Green
    }
}
$Sdk = [int]((Invoke-Adb shell getprop ro.build.version.sdk) -join "").Trim()
if ($Sdk -ge 29) { Invoke-Adb shell cmd role remove-role-holder --user 0 android.app.role.HOME $Pkg 2>$null | Out-Null }
if ($Sdk -ge 29) { Invoke-Adb shell cmd role remove-role-holder --user 0 android.app.role.DIALER $Pkg 2>$null | Out-Null }
if ($Uninstall) { Invoke-Adb uninstall $Pkg | Out-Null; Write-Host "  OK  Carro Launcher verwijderd" -ForegroundColor Green }
Invoke-Adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME | Out-Null
Write-Host "Klaar. Kies op de headunit het gewenste startscherm."
Read-Host "Druk op Enter om af te sluiten"
