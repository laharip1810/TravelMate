@echo off
rem ---------------------------------------------------------------------------
rem TravelMate Maven launcher for Windows.
rem Uses "mvn" from PATH when available; otherwise downloads Apache Maven once
rem into %USERPROFILE%\.m2\wrapper\dists and uses that copy.
rem Usage:  .\mvnw.cmd spring-boot:run      .\mvnw.cmd test      .\mvnw.cmd package
rem ---------------------------------------------------------------------------
setlocal
set "MAVEN_VERSION=3.9.9"
set "MAVEN_HOME_DIR=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%"

where mvn >nul 2>nul
if errorlevel 1 goto useLocal
call mvn %*
exit /b %ERRORLEVEL%

:useLocal
if exist "%MAVEN_HOME_DIR%\bin\mvn.cmd" goto run
echo Maven was not found on PATH. Downloading Apache Maven %MAVEN_VERSION% (one-time)...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; $u='https://archive.apache.org/dist/maven/maven-3/%MAVEN_VERSION%/binaries/apache-maven-%MAVEN_VERSION%-bin.zip'; $z=Join-Path $env:TEMP 'apache-maven-%MAVEN_VERSION%-bin.zip'; Invoke-WebRequest -UseBasicParsing -Uri $u -OutFile $z; $d=Join-Path $env:USERPROFILE '.m2\wrapper\dists'; New-Item -ItemType Directory -Force -Path $d | Out-Null; Expand-Archive -Path $z -DestinationPath $d -Force; Remove-Item $z"
if errorlevel 1 goto downloadFailed

:run
call "%MAVEN_HOME_DIR%\bin\mvn.cmd" %*
exit /b %ERRORLEVEL%

:downloadFailed
echo.
echo Could not download Maven automatically. Install it manually from https://maven.apache.org/download.cgi
echo and make sure "mvn -v" works in a new terminal.
exit /b 1
