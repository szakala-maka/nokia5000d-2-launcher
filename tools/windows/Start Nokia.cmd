@echo off
setlocal
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Run-Nokia.ps1"
if errorlevel 1 pause
