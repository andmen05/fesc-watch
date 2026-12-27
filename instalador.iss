; Instalador de FESC Watch (Inno Setup 6). Lo compila package.cmd.
#ifndef Version
  #define Version "1.1.0"
#endif
#define App "FESC Watch"

[Setup]
; No cambiar AppId: es lo que permite actualizar encima de una version anterior
AppId={{6E0B5C1A-3F7D-4B52-9C0E-FE5C0A7C2027}
AppName={#App}
AppVersion={#Version}
AppPublisher={#App}
VersionInfoVersion={#Version}
; Se instala solo para el usuario actual: no pide permisos de administrador
PrivilegesRequired=lowest
DefaultDirName={autopf}\{#App}
DisableProgramGroupPage=yes
LicenseFile=docs\TERMINOS.md
SetupIconFile=logo\fesc-watch.ico
UninstallDisplayIcon={app}\{#App}.exe
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
WizardStyle=modern
Compression=lzma2
SolidCompression=yes
; La ventana se esconde en la bandeja al cerrarla, por eso hay que forzar el cierre
CloseApplications=force
RestartApplications=no
OutputDir=dist
OutputBaseFilename=FESC-Watch-Instalador

[Languages]
Name: "es"; MessagesFile: "compiler:Languages\Spanish.isl"

[Tasks]
Name: "escritorio"; Description: "Crear un acceso directo en el escritorio"
Name: "inicio"; Description: "Abrir FESC Watch al iniciar Windows (en la bandeja)"; Flags: unchecked

[InstallDelete]
; Evita mezclar el Java de una version anterior con el nuevo
Type: filesandordirs; Name: "{app}\app"
Type: filesandordirs; Name: "{app}\runtime"

[Files]
Source: "dist\{#App}\*"; DestDir: "{app}"; Flags: recursesubdirs ignoreversion
Source: "docs\PRIVACIDAD.md"; DestDir: "{app}"; DestName: "Privacidad.txt"; Flags: ignoreversion
Source: "docs\TERMINOS.md"; DestDir: "{app}"; DestName: "Terminos.txt"; Flags: ignoreversion

[Icons]
Name: "{autoprograms}\{#App}"; Filename: "{app}\{#App}.exe"
Name: "{autodesktop}\{#App}"; Filename: "{app}\{#App}.exe"; Tasks: escritorio
Name: "{userstartup}\{#App}"; Filename: "{app}\{#App}.exe"; Parameters: "--tray"; Tasks: inicio

[Run]
Filename: "{app}\{#App}.exe"; Description: "Abrir FESC Watch"; Flags: nowait postinstall skipifsilent

[UninstallDelete]
; El acceso directo de inicio también se puede crear desde la app
Type: files; Name: "{userstartup}\{#App}.lnk"

[UninstallRun]
Filename: "{sys}\taskkill.exe"; Parameters: "/F /IM ""{#App}.exe"""; Flags: runhidden; RunOnceId: "CerrarApp"

[Code]
procedure CurUninstallStepChanged(Paso: TUninstallStep);
begin
  if (Paso = usPostUninstall) and DirExists(ExpandConstant('{userappdata}\FescWatch')) then
    if SuppressibleMsgBox('¿Borrar también tu sesión y los datos guardados en este equipo?' + #13#10#13#10 +
        'Si vinculaste Telegram, escribe /desvincular al bot para borrar lo que guarda.',
        mbConfirmation, MB_YESNO or MB_DEFBUTTON2, IDNO) = IDYES then
      DelTree(ExpandConstant('{userappdata}\FescWatch'), True, True, True);
end;
