@echo off
setlocal
chcp 65001 >nul
if not defined JAVA_HOME (
  if exist "D:\jdk-21.0.6\bin\java.exe" (
    set "JAVA_HOME=D:\jdk-21.0.6"
  )
)
set "JAR=%~dp0target\fesc-watch.jar"
if not exist "%JAR%" (
  echo No existe el jar. Ejecuta primero: build.cmd
  exit /b 1
)
"%JAVA_HOME%\bin\java.exe" -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "%JAR%" %*
echo.
pause
