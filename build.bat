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

if exist out rmdir /s /q out
mkdir out
javac -encoding UTF-8 -d out src\*.java
if errorlevel 1 (
    echo [ERROR] Compilation failed.
    pause
    exit /b 1
)

jar cfe MARD-Bead-Maker.jar Main -C out .
if errorlevel 1 (
    echo [ERROR] Jar build failed.
    pause
    exit /b 1
)

echo Built MARD-Bead-Maker.jar
exit /b 0
