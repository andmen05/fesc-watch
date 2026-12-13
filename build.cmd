@echo off
setlocal
if not defined JAVA_HOME (
  if exist "D:\jdk-21.0.6\bin\javac.exe" (
    set "JAVA_HOME=D:\jdk-21.0.6"
  )
)
set "MVN=C:\Program Files\NetBeans-24\netbeans\java\maven\bin\mvn.cmd"
if not exist "%MVN%" for /f "delims=" %%I in ('where mvn.cmd 2^>nul') do set "MVN=%%I"
if not exist "%MVN%" (
  echo No encontre Maven. Tampoco esta en:
  echo   %MVN%
  echo Instala Maven y agregalo al PATH, o edita la ruta en build.cmd.
  exit /b 1
)
cd /d "%~dp0"
call "%MVN%" -B -DskipTests package %*
