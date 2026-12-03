@echo off
REM Dubbelklik: start de Carro update-server (laat het venster open)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0carro.ps1" server
pause
