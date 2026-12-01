@echo off
setlocal EnableDelayedExpansion
REM Smart Microgrid Power Manager: compile + start + open http://localhost:8080
REM Needs Java 17 or newer. Usage:  .\run.bat   (extra options are passed on, e.g. --port 8090)
cd /d "%~dp0"
title Smart Microgrid Power Manager

REM If an earlier copy of this app (java) is still running on port 8080, stop it first.
powershell -NoProfile -Command "Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | ForEach-Object { $p = Get-Process -Id $_.OwningProcess -ErrorAction SilentlyContinue; if ($p -and $p.ProcessName -like 'java*') { Stop-Process -Id $p.Id -Force } }" >nul 2>&1

if exist out rmdir /s /q out
mkdir out

REM List every .java file. Forward slashes, because javac reads backslashes in quotes as escapes.
for /r src %%f in (*.java) do (
  set "file=%%f"
  echo "!file:\=/!">> out\sources.txt
)

echo Building...
javac.exe -nowarn -d out -cp "lib/*" -sourcepath src @out\sources.txt
if errorlevel 1 (
  echo Build failed. See the errors above.
  pause
  exit /b 1
)

java.exe -cp "out;lib/*" microgrid.Main %*
pause
