@echo off
setlocal
cd /d "%~dp0"
if errorlevel 1 exit /b 1

call "%~dp0build.bat"
if errorlevel 1 exit /b 1

chcp 65001 >nul
java -Dfile.encoding=UTF-8 -cp "%~dp0build" CanteenDemoApplication
exit /b %ERRORLEVEL%
