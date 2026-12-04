@echo off
setlocal
cd /d "%~dp0"
if not exist sim.bat if exist "..\sim.bat" cd ..
if not exist sim.bat (
  echo Put this file in the simulator folder beside sim.bat.
  pause
  exit /b 1
)
where javac >nul 2>&1 || goto nojava
where java >nul 2>&1 || goto nojava
set "log=%TEMP%\CSC301-Windows-%RANDOM%-%RANDOM%.txt"
ver > "%log%"
echo Verification started %date% %time% >> "%log%"
git rev-parse HEAD >> "%log%" 2>nul
javac -version >> "%log%" 2>&1
java -version >> "%log%" 2>&1
echo Running the automated suite. This can take a minute.
call sim.bat test >> "%log%" 2>&1
if errorlevel 1 goto failed
call sim.bat demo >> "%log%" 2>&1
if errorlevel 1 goto failed
findstr /L /C:"Last event at 27.8 ms" "%log%" >nul || goto failed
if not exist exports\current\events.csv goto failed
echo PASS - automated tests and integrated demo >> "%log%"
echo Passed. Review the log at "%log%".
echo Double-click sim.bat to check the dashboard.
pause
exit /b 0

:nojava
echo Install a JDK 17 or 21 and add its bin folder to PATH. Then try again.
pause
exit /b 1

:failed
echo FAIL - inspect the first failing step >> "%log%"
echo Verification failed. Review "%log%".
pause
exit /b 1
