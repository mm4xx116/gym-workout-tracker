@echo off
cd /d "%~dp0"
set "JAVA_HOME="
for /d %%J in ("%USERPROFILE%\.jdks\*21*") do if exist "%%J\bin\javac.exe" set "JAVA_HOME=%%J"
if not defined JAVA_HOME set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
if not exist "%JAVA_HOME%\bin\java.exe" (
    echo Java 21 not found
    pause
    exit /b 1
)
if not exist "server\gymtracker.db" call gradlew.bat :server:demoData
call gradlew.bat :server:run --console=plain
pause
