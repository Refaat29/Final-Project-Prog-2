@echo off
rem Builds the whole Smart Hospital app from every team member's folder into out\
rem Usage: build.bat        build only
rem        build.bat run    build, then start the app
rem        build.bat test   build, then run every module's tests
cd /d "%~dp0"
set P4=Person 4\SmartHospital\SmartHospital
if exist out rmdir /s /q out
mkdir out
(
  dir /s /b "Shared core\src\*.java"
  dir /s /b "Person 1\src\*.java" "Person 1\test\*.java"
  dir /s /b "Person 2\service\*.java" "Person 2\gui\*.java" "Person 2\test\*.java"
  dir /s /b "Person 3\src\*.java" "Person 3\test\*.java"
  dir /s /b "%P4%\src\hospital\app\*.java" "%P4%\test\*.java"
  echo %CD%\%P4%\src\hospital\Main.java
) > out\list.txt
powershell -NoProfile -Command "Get-Content out\list.txt | ForEach-Object { '\"' + ($_ -replace '\\','/') + '\"' } | Set-Content out\sources.txt"
javac -encoding UTF-8 -d out @out\sources.txt
if errorlevel 1 (echo BUILD FAILED & exit /b 1)
echo BUILD OK
if "%1"=="run" java -cp out hospital.Main
if "%1"=="test" java -cp out hospital.AllTests
