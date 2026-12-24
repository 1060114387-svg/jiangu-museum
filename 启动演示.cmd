@echo off
setlocal
cd /d "%~dp0"
set "JAVA=java.exe"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
for /d %%d in (".local\jdk17*") do if exist "%%~fd\bin\java.exe" set "JAVA=%%~fd\bin\java.exe"
if exist "runtime\bin\java.exe" set "JAVA=%CD%\runtime\bin\java.exe"
if not exist "release\jiangu.jar" (
  echo Missing release\jiangu.jar. See README.md for build instructions.
  pause
  exit /b 1
)
powershell.exe -NoProfile -Command "try { if ((Invoke-RestMethod http://127.0.0.1:18080/api/categories -TimeoutSec 2).success) { exit 0 } } catch {} exit 1"
if not errorlevel 1 (
  start "" http://127.0.0.1:18080/
  exit /b 0
)
echo Jiangu Museum   http://127.0.0.1:18080/   Press Ctrl+C to stop.
start "" /b powershell.exe -NoProfile -Command "for ($i=0;$i -lt 45;$i++) {try {if ((Invoke-RestMethod http://127.0.0.1:18080/api/categories -TimeoutSec 2).success) {Start-Process 'http://127.0.0.1:18080/';break}}catch{}; Start-Sleep -Seconds 1}"
"%JAVA%" -Dfile.encoding=UTF-8 -jar release\jiangu.jar --spring.profiles.active=demo --server.port=18080
if errorlevel 1 pause
