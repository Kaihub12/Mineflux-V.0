@echo off
cd /d "%~dp0"
py -3 mineflux_configurador.py
if errorlevel 1 pause
