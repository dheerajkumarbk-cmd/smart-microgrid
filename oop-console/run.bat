@echo off
setlocal EnableDelayedExpansion
REM Smart Microgrid - terminal (OOP) version. Needs Java 17+. Usage:  .\run.bat
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
REM Forward slashes in quotes, so paths with spaces also work.
for /r src %%f in (*.java) do (
  set "file=%%f"
  echo "!file:\=/!">> out\sources.txt
)
javac.exe -nowarn -d out @out\sources.txt
if errorlevel 1 (
  echo Build failed. See the errors above.
  exit /b 1
)
java.exe -cp out microgrid.app.Main
