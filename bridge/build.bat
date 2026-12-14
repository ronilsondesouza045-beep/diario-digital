@echo off
setlocal
cd /d "%~dp0"

set GRADLE_BIN=gradle
if exist "%USERPROFILE%\..\.tools\gradle-8.7\bin\gradle.bat" set GRADLE_BIN=%USERPROFILE%\..\.tools\gradle-8.7\bin\gradle.bat
if exist "%~dp0..\..\.tools\gradle-8.7\bin\gradle.bat" set GRADLE_BIN=%~dp0..\..\.tools\gradle-8.7\bin\gradle.bat

call "%GRADLE_BIN%" assembleRelease --console=plain
if errorlevel 1 exit /b 1

copy /Y "app\build\outputs\apk\release\app-release.apk" "..\bridge.apk" >nul
echo.
echo APK gerado: ..\bridge.apk
