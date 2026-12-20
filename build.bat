@echo off
rem Smart Hospital: double-click this file to compile everything and open the app.
rem   build.bat         compile, then start the app
rem   build.bat test    compile, then run every module's tests
rem   build.bat build   compile only
setlocal EnableDelayedExpansion
cd /d "%~dp0"
set "P4=Person 4\SmartHospital\SmartHospital"

rem ---- find a Java JDK (17 or newer) ----
javac -version >nul 2>nul
if errorlevel 1 if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" set "PATH=%JAVA_HOME%\bin;%PATH%"
javac -version >nul 2>nul
if errorlevel 1 for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-*" "%ProgramFiles%\Java\jdk*" "%ProgramFiles%\Microsoft\jdk-*" "%ProgramFiles%\Zulu\zulu*" "%USERPROFILE%\.jdks\*") do if exist "%%~D\bin\javac.exe" set "PATH=%%~D\bin;!PATH!"
javac -version >nul 2>nul
if errorlevel 1 (
  echo Java JDK not found. Install it once with:   winget install EclipseAdoptium.Temurin.21.JDK
  pause
  exit /b 1
)

rem ---- list every source file from every team member's folder ----
if exist out rmdir /s /q out
mkdir out
> out\sources.txt (
  for %%R in ("Shared core\src" "Person 1\src" "Person 1\test" "Person 2\service" "Person 2\gui" "Person 2\test" "Person 3\src" "Person 3\test" "%P4%\src\hospital\app" "%P4%\test") do (
    pushd "%%~R"
    for /r %%F in (*.java) do (
      set "f=%%F"
      echo "!f:\=/!"
    )
    popd
  )
  set "m=%CD%\%P4%\src\hospital\Main.java"
  echo "!m:\=/!"
)

rem ---- compile ----
javac -encoding UTF-8 -d out @out\sources.txt
if errorlevel 1 (
  echo BUILD FAILED
  pause
  exit /b 1
)
echo BUILD OK

if /i "%~1"=="build" exit /b 0
if /i "%~1"=="test" (
  java -cp out hospital.AllTests
  if /i not "%~2"=="nopause" pause
  exit /b 0
)

rem ---- default: open the app (log in as admin / admin123) ----
java -cp out hospital.Main
if errorlevel 1 pause
