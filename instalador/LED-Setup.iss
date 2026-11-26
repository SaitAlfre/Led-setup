; Instalador de LED Setup para Windows (Inno Setup 6).
; Lo llama instalador\construir.ps1, que pasa /DVersion y /DOrigen (carpeta generada por jpackage).

#ifndef Version
  #define Version "1.0.0"
#endif
#ifndef Origen
  #define Origen "..\target\instalador\app\LED Setup"
#endif

[Setup]
AppId={{73DDCDFE-9AB6-48CE-A5F0-7AAC3D685CE2}
AppName=LED Setup
AppVersion={#Version}
AppVerName=LED Setup {#Version}
AppPublisher=Equipo SaDuJoEr
AppPublisherURL=https://github.com/SaitAlfre/Led-setup
AppSupportURL=https://github.com/SaitAlfre/Led-setup/issues
AppCopyright=© 2026 Equipo SaDuJoEr. Todos los derechos reservados.
; Se instala para el usuario actual (no pide administrador) y la carpeta queda con permiso de escritura,
; donde la app guarda led-setup.db y registros\.
PrivilegesRequired=lowest
DefaultDirName={autopf}\LED Setup
DefaultGroupName=LED Setup
DisableProgramGroupPage=yes
LicenseFile=..\LICENSE
SetupIconFile=icono.ico
UninstallDisplayIcon={app}\LED Setup.exe
UninstallDisplayName=LED Setup
OutputBaseFilename=LED-Setup-Windows-Instalador
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible

[Languages]
Name: "spanish"; MessagesFile: "compiler:Languages\Spanish.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "{#Origen}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\LED Setup"; Filename: "{app}\LED Setup.exe"; WorkingDir: "{app}"
Name: "{group}\Desinstalar LED Setup"; Filename: "{uninstallexe}"
Name: "{autodesktop}\LED Setup"; Filename: "{app}\LED Setup.exe"; WorkingDir: "{app}"; Tasks: desktopicon

[Run]
Filename: "{app}\LED Setup.exe"; Description: "{cm:LaunchProgram,LED Setup}"; WorkingDir: "{app}"; Flags: nowait postinstall skipifsilent
