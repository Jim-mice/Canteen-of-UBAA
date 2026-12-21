@echo off
setlocal
cd /d "%~dp0"
if errorlevel 1 exit /b 1

call "%~dp0run-demo.bat"
exit /b %ERRORLEVEL%
