{ The Spark that is installed already. Up to 0.4.3 it came as an MSI made by jpackage; that one is uninstalled before
  any file is copied, as its uninstall deletes the whole folder. The settings are elsewhere and stay. }
const
  MsiDone = 0;
  MsiUnknownProduct = 1605;
  MsiRestart = 3010;

var
  { Empty when Spark is not installed. }
  OldFolder, OldVersion: String;
  { Empty when the installed Spark came with this kind of setup. }
  MsiCode: String;

function MsiEnumRelatedProducts(UpgradeCode: String; Reserved, Index: Cardinal; Product: String): Cardinal;
external 'MsiEnumRelatedProductsW@msi.dll stdcall setuponly';
function MsiGetProductInfo(Product, Name, Value: String; var Size: Cardinal): Cardinal;
external 'MsiGetProductInfoW@msi.dll stdcall setuponly';

function MsiInfo(const Name: String): String;
var
  Size: Cardinal;
begin
  Size := 1024;
  SetLength(Result, Size);
  if MsiGetProductInfo(MsiCode, Name, Result, Size) = 0 then SetLength(Result, Size) else Result := '';
end;

procedure FindInstalled;
var
  Key, Code: String;
begin
  OldFolder := '';
  OldVersion := '';
  MsiCode := '';
  Key := 'Software\Microsoft\Windows\CurrentVersion\Uninstall\{#OwnId}_is1';
  if RegQueryStringValue(HKCU, Key, 'Inno Setup: App Path', OldFolder) then
    RegQueryStringValue(HKCU, Key, 'DisplayVersion', OldVersion);
  Code := StringOfChar(' ', 39);
  if MsiEnumRelatedProducts('{#MsiUpgradeCode}', 0, 0, Code) = 0 then begin
    MsiCode := Copy(Code, 1, 38);
    OldVersion := MsiInfo('VersionString');
    OldFolder := MsiInfo('InstallLocation');
    if OldFolder = '' then OldFolder := ExpandConstant('{userpf}\{#Own}');
  end;
  OldFolder := RemoveBackslashUnlessRoot(OldFolder);
  if (OldFolder <> '') and (OldVersion = '') then OldVersion := 'an earlier version';
  Log(Format('Installed: "%s" in "%s", MSI "%s"', [OldVersion, OldFolder, MsiCode]));
end;

{ 0.4.4-fix counts as 0.4.4 here. }
function Numbers(const Version: String): String;
begin
  Result := Version;
  if Pos('-', Result) > 0 then Result := Copy(Result, 1, Pos('-', Result) - 1);
end;

{ Below 0 when the installed Spark is older than this one, above when it is newer. }
function OldAgainstNew: Integer;
var
  Old, New: Int64;
begin
  Result := -1;
  if StrToVersion(Numbers(OldVersion), Old) and StrToVersion('{#NumericVersion}', New) then
    Result := ComparePackedVersion(Old, New);
end;

{ What Spark's installers put at the top of their folder. }
function IsSparks(const Name: String): Boolean;
begin
  case Lowercase(Name) of
    '.', '..', 'spark.exe', 'spark.ico', 'app', 'runtime', 'setup', 'desktop.ini',
    'unins000.exe', 'unins000.dat', 'unins000.msg': Result := True;
  else
    Result := False;
  end;
end;

{ The first thing in the folder that is not Spark's; empty when there is none. }
function ForeignIn(const Folder: String): String;
var
  Found: TFindRec;
begin
  Result := '';
  if not FindFirst(AddBackslash(Folder) + '*', Found) then Exit;
  try
    repeat
      if not IsSparks(Found.Name) then Result := AddBackslash(Folder) + Found.Name;
    until (Result <> '') or not FindNext(Found);
  finally
    FindClose(Found);
  end;
end;

{ What went wrong, or nothing. }
function RemoveMsi: String;
var
  Code: Integer;
begin
  Result := '';
  if not Exec(ExpandConstant('{sys}\msiexec.exe'), '/x ' + MsiCode + ' /qn /norestart', '', SW_HIDE, ewWaitUntilTerminated, Code) then
    Result := 'Windows could not start removing Spark ' + OldVersion + ': ' + SysErrorMessage(Code)
  else if (Code <> MsiDone) and (Code <> MsiUnknownProduct) and (Code <> MsiRestart) then
    Result := Format('Windows could not remove Spark %s (error %d): %s', [OldVersion, Code, SysErrorMessage(Code)]);
  Log(Format('Removing the MSI: %d', [Code]));
end;

{ For [InstallDelete]: only a folder that holds a Spark is cleaned. }
function ReplacesSpark: Boolean;
begin
  Result := FileExists(ExpandConstant('{app}\Spark.exe'));
end;
