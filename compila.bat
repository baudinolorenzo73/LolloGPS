@echo off
rem Compila l'app Android di questa cartella - doppio clic. by Lollo (R)2026
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0compila.ps1" %*
