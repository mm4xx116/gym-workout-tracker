@echo off
setlocal
cd /d "%~dp0"
if not exist logs mkdir logs
set "JAVA_HOME="
for /d %%J in ("%USERPROFILE%\.jdks\*21*") do if exist "%%J\bin\javac.exe" set "JAVA_HOME=%%J"
if not defined JAVA_HOME set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if exist "D:\Android\Sdk\platform-tools\adb.exe" set "ANDROID_HOME=D:\Android\Sdk"
set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
set "EMU=%ANDROID_HOME%\emulator\emulator.exe"
>logs\start.log echo started %DATE% %TIME%

if not exist "%JAVA_HOME%\bin\java.exe" (
    set "MSG=Android Studio not found"
    goto fail
)
if not exist "%ADB%" (
    set "MSG=Android SDK not found in %ANDROID_HOME%. Open Android Studio and finish its setup wizard"
    goto fail
)
>local.properties echo sdk.dir=%ANDROID_HOME:\=/%

echo [1/5] Building, the first run takes several minutes...
call gradlew.bat :app:assembleDebug :server:installDist --console=plain > logs\build.log 2>&1
if errorlevel 1 (
    set "MSG=Build failed, see logs\build.log"
    goto fail
)

echo [2/5] Starting the server...
curl.exe -s -f -o nul http://localhost:8080/api/health
if errorlevel 1 start "Gym server" cmd /c run-server.bat
set TRIES=0
:waitserver
curl.exe -s -f -o nul http://localhost:8080/api/health
if not errorlevel 1 goto serverok
set /a TRIES+=1
if %TRIES% GEQ 60 (
    set "MSG=The server did not start"
    goto fail
)
timeout /t 2 /nobreak >nul
goto waitserver
:serverok
echo server ok>> logs\start.log

echo [3/5] Starting the emulator...
"%ADB%" start-server >nul 2>&1
"%ADB%" get-state >nul 2>&1
if not errorlevel 1 goto deviceready
if not exist "%EMU%" (
    set "MSG=Emulator not found. Create a device in Android Studio, Device Manager"
    goto fail
)
set "AVD="
for /f "delims=" %%a in ('%EMU% -list-avds ^| findstr /v "INFO WARNING"') do if not defined AVD set "AVD=%%a"
if exist "%USERPROFILE%\.android\avd\GymPhone.ini" set "AVD=GymPhone"
if not defined AVD (
    set "MSG=No virtual device. Create one in Android Studio, Device Manager"
    goto fail
)
>>logs\start.log echo avd %AVD%
start "" "%EMU%" -avd "%AVD%"
"%ADB%" wait-for-device
:deviceready
set TRIES=0
:waitboot
"%ADB%" shell getprop sys.boot_completed 2>nul | findstr "1" >nul
if not errorlevel 1 goto booted
set /a TRIES+=1
if %TRIES% GEQ 90 (
    set "MSG=The emulator did not finish booting"
    goto fail
)
timeout /t 3 /nobreak >nul
goto waitboot
:booted

echo [4/5] Installing the app...
"%ADB%" install -r app\build\outputs\apk\debug\app-debug.apk > logs\install.log 2>&1
if errorlevel 1 (
    set "MSG=Install failed, see logs\install.log"
    goto fail
)

echo [5/5] Opening the app...
"%ADB%" logcat -c
"%ADB%" shell am start -n ua.kpi.gymtracker/.MainActivity >> logs\start.log 2>&1
timeout /t 10 /nobreak >nul
"%ADB%" exec-out screencap -p > logs\first-screen.png
"%ADB%" logcat -d -b crash > logs\crash.log 2>&1
echo DONE>> logs\start.log
echo.
echo DONE. Sign in from the profile screen: demo@example.com / demo12345
pause
exit /b 0

:fail
>>logs\start.log echo FAILED: %MSG%
echo.
echo FAILED: %MSG%
pause
exit /b 1
