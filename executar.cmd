@echo off
cd /d "%~dp0"
where mvn >nul 2>nul
if errorlevel 1 (
  echo Instale o JDK 21 e o Maven ou utilize o pacote Windows com EcoGestor.exe.
  pause
  exit /b 1
)
call mvn javafx:run
if errorlevel 1 pause
