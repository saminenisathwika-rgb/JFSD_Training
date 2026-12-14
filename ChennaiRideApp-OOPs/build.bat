@echo off
setlocal enabledelayedexpansion
if not exist out mkdir out
if exist sources.txt del sources.txt
for /r src\main\java\com\ridehailing %%f in (*.java) do (
    set "p=%%f"
    set "p=!p:\=/!"
    echo "!p!">> sources.txt
)
javac --release 17 -encoding UTF-8 -d out @sources.txt
del sources.txt
if errorlevel 1 exit /b 1
echo Running SelfCheck...
java -cp out com.ridehailing.check.SelfCheck
if errorlevel 1 exit /b 1
echo.
echo Running ChennaiRideApp...
java -cp out com.ridehailing.app.ChennaiRideApp
