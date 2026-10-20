@echo off
setlocal
set "APP_JAR=%~dp0target\epp-client-web-0.1.0-SNAPSHOT.jar"
if not exist "%APP_JAR%" (
    echo The web client has not been built yet.
    echo From the source directory run: mvn -pl epp-client-web -am package
    pause
    exit /b 1
)

if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\java.exe" (
        set "JAVA_BIN=%JAVA_HOME%\bin\java.exe"
    ) else (
        echo JAVA_HOME does not contain bin\java.exe
        pause
        exit /b 1
    )
) else (
    set "JAVA_BIN=java"
)

cd /d "%~dp0.."
"%JAVA_BIN%" -jar "%APP_JAR%" %*
if errorlevel 1 (
    echo The web client exited with an error.
    pause
    exit /b 1
)
