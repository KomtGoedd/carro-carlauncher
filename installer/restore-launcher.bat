@echo off
REM Dubbelklik om de oude launcher terug te zetten. Met -Uninstall wordt Carro ook verwijderd.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0restore-launcher.ps1" %*
