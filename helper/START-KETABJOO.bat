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
rem --open: the helper opens the browser itself on the port it actually got
rem (8486 may be busy, in which case it moves on to 8487, 8488, ...)
node server.js --open
pause
