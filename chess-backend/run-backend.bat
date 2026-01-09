@echo off
REM Run the backend via the bootstrap PowerShell script (downloads local Maven if needed)
powershell -ExecutionPolicy Bypass -NoProfile -File "%~dp0start-backend.ps1"
