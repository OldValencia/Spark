; Spark's setup for Windows, compiled by Inno Setup 7. The Gradle task createInstaller passes every /D value.
; The window is drawn in parts.iss and scenes.iss; /DPreview makes a setup for trials beside an installed Spark.
#ifndef Payload
  #error Compile it with the Gradle task createInstaller
#endif
#ifdef Preview
  ; Another program to Windows: it must not touch the Spark installed here.
  #define Own "SparkSetupPreview"
  #define SetupId "Spark.SetupPreview"
  #define OwnId SetupId
  #define MsiUpgradeCode "{0B6E1F52-8D0C-4A57-9C5E-6D0E2B7A9F31}"
#else
  #define Own "Spark"
  ; Never changes: an update finds the Spark it replaces by it.
  #define SetupId "{{7C1D5B0E-52A4-4F0B-9E63-2A8F14C6D3B7}"
  #define OwnId "{7C1D5B0E-52A4-4F0B-9E63-2A8F14C6D3B7}"
  ; The --win-upgrade-uuid of the installers up to 0.4.3, which were made by jpackage.
  #define MsiUpgradeCode "{F3C4E5D6-A7B8-9C0D-1E2F-3A4B5C6D7E8F}"
#endif

[Setup]
AppId={#SetupId}
AppName=Spark
AppVersion={#AppVersion}
AppVerName=Spark {#AppVersion}
AppPublisher=OldValencia
VersionInfoVersion={#NumericVersion}
; Where Windows keeps programs of one user: %LOCALAPPDATA%\Programs. An update stays in the folder it finds.
DefaultDirName={userpf}\{#Own}
UsePreviousAppDir=no
PrivilegesRequired=lowest
SetupArchitecture=x64
ArchitecturesAllowed=x64compatible
SetupIconFile=..\..\main\resources\app-icons\icon.ico
UninstallDisplayIcon={app}\Spark.exe
UninstallDisplayName={#Own}
SetupMutex={#Own}.Setup
SetupLogging=yes
Compression=lzma2/ultra64
SolidCompression=yes
LZMAUseSeparateProcess=yes
; Java refuses the AOT cache when the time of a .jar differs from the one at training, even by a second.
TimeStampsInUTC=yes
TimeStampRounding=0
; closing.iss does it: Inno's own way lists Spark's two processes and asks the user.
CloseApplications=no
RestartApplications=no
; One screen asks everything (scenes.iss); the stock pages never show.
DisableWelcomePage=yes
DisableDirPage=yes
DisableProgramGroupPage=yes
DisableReadyPage=yes
WizardSizePercent=100
WizardImageFile=
WizardSmallImageFile=
; Spark itself is always dark.
WizardStyle=modern dark windows11 hidebevels
WizardBackColor=#191a1e

[LangOptions]
DialogFontName=Segoe UI
DialogFontSize=9

; What the setup itself opens stands first: a file is unpacked together with all that is packed before it.
[Files]
Source: "marks\*.png"; Flags: dontcopy
Source: "..\..\..\LICENSE"; DestName: "Spark-license.txt"; Flags: dontcopy
Source: "{#WebViewSetup}"; DestName: "webview2-setup.exe"; Flags: dontcopy
Source: "{#Payload}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs solidbreak
Source: "marks\*.png"; DestDir: "{app}\setup"; Flags: ignoreversion

; The libraries of an older Spark have other names and would stay beside the new ones.
[InstallDelete]
Type: filesandordirs; Name: "{app}\app"; Check: ReplacesSpark
Type: filesandordirs; Name: "{app}\runtime"; Check: ReplacesSpark

[Icons]
Name: "{autoprograms}\{#Own}"; Filename: "{app}\Spark.exe"
Name: "{autodesktop}\{#Own}"; Filename: "{app}\Spark.exe"; Check: WantsShortcut

[Code]
#include "parts.iss"
#include "closing.iss"
#include "webview.iss"
#include "previous.iss"
#include "data.iss"
#include "scenes.iss"
#include "wizard.iss"
#include "remover.iss"
