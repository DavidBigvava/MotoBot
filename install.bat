@echo off
setlocal
set ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe
set APK=%USERPROFILE%\.ridevolume-build\app\outputs\apk\debug\app-debug.apk
if not exist "%APK%" set APK=%~dp0app\build\outputs\apk\debug\app-debug.apk
if not exist "%APK%" set APK=%~dp0RideVolume.apk

if not exist "%APK%" (
  echo APK not found. Build it first.
  echo.
  pause
  exit /b 1
)

if not exist "%ADB%" (
  echo adb not found at:
  echo   %ADB%
  echo Copy the APK to your phone instead:
  echo   %APK%
  echo.
  pause
  exit /b 1
)

echo Looking for a phone with USB debugging...
"%ADB%" devices
echo.
"%ADB%" install -r "%APK%"
if errorlevel 1 (
  echo.
  echo Could not install over USB.
  echo Enable Developer options - USB debugging, plug in the phone, then run this again.
  echo Or copy this file onto the phone and open it:
  echo   %APK%
  echo.
) else (
  echo.
  echo Ride Volume installed. Open it on the phone, grant location, then tap START.
  echo.
)
pause
