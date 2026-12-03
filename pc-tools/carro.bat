@echo off
REM Carro pc-hulpprogramma: carro server | carro publish <apk> [notities] | carro status | carro install <ip> <apk> | carro popup-uit <ip>
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0carro.ps1" %*
