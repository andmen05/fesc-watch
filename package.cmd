@echo off
setlocal
set "VERSION=1.0.0"
if not defined JAVA_HOME (
  if exist "D:\jdk-21.0.6\bin\jpackage.exe" set "JAVA_HOME=D:\jdk-21.0.6"
)
if not exist "%JAVA_HOME%\bin\jpackage.exe" (
  echo No encontre jpackage en %JAVA_HOME%\bin
  echo Ajusta JAVA_HOME o edita este archivo.
  exit /b 1
)

call "%~dp0build.cmd" || exit /b 1

echo.
echo Empaquetando la aplicacion...
if exist "%~dp0build\app" rmdir /s /q "%~dp0build\app"
mkdir "%~dp0build\app" 2>nul
copy /y "%~dp0target\fesc-watch.jar" "%~dp0build\app\fesc-watch.jar" >nul

rem Mover falla sin tocar nada si la app esta abierta; borrar la dejaria a medias
if exist "%~dp0build\anterior" rmdir /s /q "%~dp0build\anterior"
if exist "%~dp0dist\FESC Watch" move "%~dp0dist\FESC Watch" "%~dp0build\anterior" >nul || (
  echo FESC Watch esta abierto. Cierralo desde el icono junto al reloj ^(Salir^) y repite.
  exit /b 1
)

"%JAVA_HOME%\bin\jpackage.exe" ^
  --type app-image ^
  --name "FESC Watch" ^
  --app-version %VERSION% ^
  --icon "%~dp0logo\fesc-watch.ico" ^
  --vendor "FESC Watch" ^
  --description "Resumen de tareas del Aula Virtual FESC" ^
  --input "%~dp0build\app" ^
  --main-jar "fesc-watch.jar" ^
  --main-class co.fesc.watch.Main ^
  --java-options "-Xms16m -Xmx128m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=30" ^
  --dest "%~dp0dist"

if errorlevel 1 (
  echo Fallo el empaquetado.
  exit /b 1
)

rem Version portable: un zip para quien no quiera instalar
"%SystemRoot%\System32\tar.exe" -a -c -f "%~dp0dist\FESC-Watch-portable.zip" -C "%~dp0dist" "FESC Watch" || exit /b 1

set "ISCC="
for %%I in ("%LOCALAPPDATA%\Programs\Inno Setup 6\ISCC.exe" "%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe" "%ProgramFiles%\Inno Setup 6\ISCC.exe") do if exist %%I set "ISCC=%%~I"
if not defined ISCC (
  echo.
  echo Listo el programa y el zip en "%~dp0dist", pero falta el instalador.
  echo Para generarlo: winget install JRSoftware.InnoSetup  y repite package.cmd
  exit /b 1
)
"%ISCC%" /Qp "/DVersion=%VERSION%" "%~dp0instalador.iss" || exit /b 1

echo.
echo Instalador: "%~dp0dist\FESC-Watch-Instalador.exe"
echo Portable:   "%~dp0dist\FESC-Watch-portable.zip"
