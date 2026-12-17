@echo off
setlocal
cd /d "%~dp0"
if not exist screens mkdir screens
set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
if exist "D:\Android\Sdk\platform-tools\adb.exe" set "ADB=D:\Android\Sdk\platform-tools\adb.exe"
"%ADB%" get-state >nul 2>&1
if errorlevel 1 (
    echo Emulator is not running. Run start-all.bat first.
    pause
    exit /b 1
)
echo Open the named screen in the emulator, then press any key here.
echo.
echo Main screen
pause >nul
"%ADB%" exec-out screencap -p > screens\home.png
echo Programs tab
pause >nul
"%ADB%" exec-out screencap -p > screens\plans.png
echo Programs, Edit
pause >nul
"%ADB%" exec-out screencap -p > screens\plan_edit.png
echo Exercises tab
pause >nul
"%ADB%" exec-out screencap -p > screens\exercises.png
echo Exercises, open the squat
pause >nul
"%ADB%" exec-out screencap -p > screens\exercise.png
echo History tab
pause >nul
"%ADB%" exec-out screencap -p > screens\history.png
echo Progress tab
pause >nul
"%ADB%" exec-out screencap -p > screens\progress.png
echo Profile, signed in
pause >nul
"%ADB%" exec-out screencap -p > screens\profile_signed.png
echo Main screen, start a workout, mark two sets, keep the rest timer visible
pause >nul
"%ADB%" exec-out screencap -p > screens\workout.png
echo Finish this workout, summary screen
pause >nul
"%ADB%" exec-out screencap -p > screens\details.png
echo Return to the main screen, dark theme will be switched on
pause >nul
"%ADB%" shell cmd uimode night yes >nul
timeout /t 3 /nobreak >nul
"%ADB%" exec-out screencap -p > screens\home_dark.png
"%ADB%" shell cmd uimode night no >nul
echo.
echo DONE. Files are in the screens folder.
pause
