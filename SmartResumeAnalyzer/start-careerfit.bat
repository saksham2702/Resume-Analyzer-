@echo off
setlocal
cd /d "%~dp0"

where mvn >nul 2>nul
if errorlevel 1 (
  echo Apache Maven and JDK 17 or newer are required. Add both to PATH.
  pause
  exit /b 1
)

mvn -f "backend\pom.xml" compile exec:java
if errorlevel 1 (
  echo CareerFit could not be started. Review the Maven output above.
  pause
  exit /b 1
)
