@echo off
call build.bat || exit /b 1
java -cp out hospital.AllTests
