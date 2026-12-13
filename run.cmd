@echo off
setlocal
if not defined JAVA_HOME (
  if exist "D:\jdk-21.0.6\bin\javaw.exe" (
    set "JAVA_HOME=D:\jdk-21.0.6"
  )
)
set "JAR=%~dp0target\fesc-watch.jar"
if not exist "%JAR%" (
  echo No existe el jar. Ejecuta primero: build.cmd
  exit /b 1
)
start "" "%JAVA_HOME%\bin\javaw.exe" -jar "%JAR%" %*
