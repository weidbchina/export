@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
for %%I in ("%SCRIPT_DIR%..") do set "PROJECT_DIR=%%~fI"
cd /d "%PROJECT_DIR%"
mvn package -DskipTests
if errorlevel 1 exit /b %errorlevel%
echo 打包完成: %PROJECT_DIR%\target\oracle-data-exporter-1.0.0.jar
endlocal
