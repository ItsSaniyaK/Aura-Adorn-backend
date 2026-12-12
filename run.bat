@echo off
cd /d "%~dp0"
echo ==========================================================
echo  Starting Aura Adorn E-Commerce Platform
echo ==========================================================
powershell -ExecutionPolicy Bypass -File "%~dp0scripts\start-all.ps1"
