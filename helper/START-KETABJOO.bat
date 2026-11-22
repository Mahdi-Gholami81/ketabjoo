@echo off
chcp 65001 >nul
title Ketabjoo - کتاب‌جو
cd /d "%~dp0"

where node >nul 2>nul
if errorlevel 1 (
  echo [!] Node.js peyda nashod / Node.js was not found on PATH.
  echo     Node.js ra az https://nodejs.org nasb konid.
  pause
  exit /b 1
)

echo Starting Ketabjoo local helper...
start "" cmd /c "timeout /t 2 /nobreak >nul & start http://127.0.0.1:8486/"
node server.js
pause
