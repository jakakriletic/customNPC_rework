@echo off
cd /d "%~dp0"
title M2.6 baseline (~3,5 h) - customNPC_rework
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0baseline-run.ps1" -AcceptEula
echo.
echo ===== BAT EXIT %ERRORLEVEL% =====
pause
