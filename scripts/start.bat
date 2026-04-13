@echo off
setlocal
set "SCRIPT_DIR=%~dp0"
for %%I in ("%SCRIPT_DIR%..") do set "PROJECT_DIR=%%~fI"
set "JAR_PATH=%PROJECT_DIR%\target\oracle-data-exporter-1.0.0.jar"
set "EXPORTER_BASE_DIR=D:\export\output"
if not "%~1"=="" set "EXPORTER_BASE_DIR=%~1"
if not exist "%JAR_PATH%" (
  echo 未找到可运行jar: %JAR_PATH%
  echo 请先执行 scripts\build.bat
  exit /b 1
)
echo 当前导出根目录: %EXPORTER_BASE_DIR%
java -jar "%JAR_PATH%" --exporter.base-dir="%EXPORTER_BASE_DIR%"
endlocal
