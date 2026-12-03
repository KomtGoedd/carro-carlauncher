@echo off
REM Dubbelklik om Carro Launcher te installeren. Extra opties: install-carro.bat -Ip 192.168.1.50
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0install-carro.ps1" %*
