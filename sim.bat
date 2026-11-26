@echo off
rem one script for everything (windows). run it from anywhere, or just double click it:
rem    sim          builds then opens the dashboard
rem    sim test     builds then runs every automated test in the console
rem    sim build    only builds
cd /d "%~dp0"

if not exist out mkdir out
javac --release 17 -encoding UTF-8 -d out src\model\*.java src\engine\*.java src\managers\*.java src\tests\*.java src\dashboard\*.java
if errorlevel 1 (
   echo BUILD FAILED
   exit /b 1
)

if /i "%1"=="build" goto done
if /i "%1"=="test" goto test
if /i "%1"=="demo" goto demo
java -cp out dashboard.SimulatorDriver
goto done

:demo
java -cp out dashboard.MilestoneDemo
exit /b %errorlevel%

:test
java -cp out tests.TestRunner
exit /b %errorlevel%

:done
echo Done.
