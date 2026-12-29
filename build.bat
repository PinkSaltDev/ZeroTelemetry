@echo off
setlocal
cd /d %~dp0
if exist out rmdir /s /q out
mkdir out\classes
mkdir out\package
javac --release 8 -cp lib\asm-relocated.jar -d out\classes src\zt\*.java
if errorlevel 1 exit /b 1
xcopy out\classes\* out\package\ /e /i /q >nul
if exist resources\ xcopy resources\* out\package\ /e /i /q >nul
pushd out\package
jar xf ..\..\lib\asm-relocated.jar
popd
(
  echo Manifest-Version: 1.0
  echo Premain-Class: zt.Agent
  echo Agent-Class: zt.Agent
  echo Main-Class: zt.Installer
  echo Can-Retransform-Classes: true
  echo.
) > out\MANIFEST.MF
jar cfm out\ZeroTelemetry.jar out\MANIFEST.MF -C out\package .
if errorlevel 1 exit /b 1
echo Built out\ZeroTelemetry.jar
endlocal
