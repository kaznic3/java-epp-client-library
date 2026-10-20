@echo off
setlocal

set "MODULE_DIR=%~dp0"
set "APP_JAR=%MODULE_DIR%target\epp-client-web-0.1.0-SNAPSHOT.jar"
set "STAGING=%MODULE_DIR%target\jpackage-input"
set "OUTPUT=%MODULE_DIR%target\windows-image"

if not exist "%APP_JAR%" (
    echo Build the web module first: mvn -pl epp-client-web -am package
    exit /b 1
)
if exist "%OUTPUT%\KazNIC-EPP" (
    echo The image already exists: %OUTPUT%\KazNIC-EPP
    echo Move it elsewhere or run a clean build before packaging again.
    exit /b 1
)

if defined JAVA_HOME (
    set "JPACKAGE_BIN=%JAVA_HOME%\bin\jpackage.exe"
) else (
    set "JPACKAGE_BIN=jpackage.exe"
)

if not exist "%STAGING%" mkdir "%STAGING%"
if not exist "%OUTPUT%" mkdir "%OUTPUT%"
copy /Y "%APP_JAR%" "%STAGING%\epp-client-web-0.1.0-SNAPSHOT.jar" >nul
if errorlevel 1 exit /b 1

"%JPACKAGE_BIN%" --type app-image --name KazNIC-EPP --app-version 0.1.0 --input "%STAGING%" --main-jar epp-client-web-0.1.0-SNAPSHOT.jar --dest "%OUTPUT%" --java-options "-Depp.packageRoot=$ROOTDIR" --add-launcher "KazNIC-EPP-Debug=%MODULE_DIR%package\debug-launcher.properties"
if errorlevel 1 exit /b 1

rem jpackage marks the image read-only, which makes a later "mvn clean" fail.
attrib -R "%OUTPUT%\KazNIC-EPP\*" /S /D >nul
if not exist "%OUTPUT%\KazNIC-EPP\private-input" mkdir "%OUTPUT%\KazNIC-EPP\private-input"
echo Ready: %OUTPUT%\KazNIC-EPP\KazNIC-EPP.exe
echo Copy only your own .properties and key material to private-input before connecting.
