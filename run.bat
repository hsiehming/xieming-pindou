@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 (
    echo [ERROR] JDK 8+ was not found. Install a JDK and add it to PATH.
    pause
    exit /b 1
)

if not exist out mkdir out
javac -encoding UTF-8 -d out src\*.java
if errorlevel 1 (
    echo [ERROR] Compilation failed.
    pause
    exit /b 1
)

where javaw >nul 2>nul
if errorlevel 1 (
    set "LAUNCHER=java"
) else (
    set "LAUNCHER=javaw"
)
start "" %LAUNCHER% -Dfile.encoding=UTF-8 -cp "out" Main %*
exit /b 0
