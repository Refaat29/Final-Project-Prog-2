@echo off
if exist out rmdir /s /q out
mkdir out
dir /s /b src\*.java test\*.java > sources.txt
javac -d out @sources.txt
if errorlevel 1 (echo BUILD FAILED & del sources.txt & exit /b 1)
del sources.txt
echo BUILD OK
