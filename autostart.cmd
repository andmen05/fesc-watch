@echo off
setlocal
set "EXE=%~dp0dist\FESC Watch\FESC Watch.exe"
set "LNK=%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\FESC Watch.lnk"

if /i "%~1"=="off" goto quitar
if /i "%~1"=="quitar" goto quitar

if not exist "%EXE%" (
  echo Primero ejecuta package.cmd para generar el exe.
  exit /b 1
)

rem Por defecto abre la ventana. Con "bandeja" arranca minimizado junto al reloj.
set "ARGS="
if /i "%~1"=="bandeja" set "ARGS=--tray"
if /i "%~1"=="--tray" set "ARGS=--tray"

for %%I in ("%EXE%") do set "DIR=%%~dpI"

powershell -NoProfile -Command ^
  "$s = (New-Object -ComObject WScript.Shell).CreateShortcut('%LNK%');" ^
  "$s.TargetPath = '%EXE%';" ^
  "$s.Arguments = '%ARGS%';" ^
  "$s.WorkingDirectory = '%DIR%';" ^
  "$s.IconLocation = '%EXE%,0';" ^
  "$s.Description = 'FESC Watch - tareas del Aula Virtual';" ^
  "$s.Save()"

if errorlevel 1 (
  echo No pude crear el acceso directo.
  exit /b 1
)

if defined ARGS (
  echo Arranque automatico ACTIVADO en modo bandeja: no abre ventana, queda junto al reloj.
) else (
  echo Arranque automatico ACTIVADO con la ventana abierta.
)
echo Para quitarlo: autostart.cmd off
exit /b 0

:quitar
if exist "%LNK%" (
  del "%LNK%"
  echo Arranque automatico DESACTIVADO.
) else (
  echo No habia arranque automatico configurado.
)
