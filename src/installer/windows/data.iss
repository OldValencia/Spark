{ What Spark itself wrote outside its folder, for the uninstaller. }
const
  LinkAttribute = $400; { FILE_ATTRIBUTE_REPARSE_POINT }

var
  DataWanted, DataLeft: Boolean;

{ As AppPaths.java names it. }
function DataFolder: String;
begin
  Result := ExpandConstant('{%USERPROFILE}\AppData\Local\OldValencia\{#Own}');
end;

function IsLink(const Folder: String): Boolean;
var
  Found: TFindRec;
begin
  Result := FindFirst(Folder, Found);
  if not Result then Exit;
  Result := (Found.Attributes and LinkAttribute) <> 0;
  FindClose(Found);
end;

{ The browser's processes end a moment after Spark and hold their profile until then. }
procedure RemoveData;
var
  Tries: Integer;
begin
  { A folder the user has moved elsewhere with a link is not ours to empty. }
  if IsLink(DataFolder) or IsLink(ExtractFileDir(DataFolder)) then Exit;
  Tries := 0;
  while DirExists(DataFolder) and not DelTree(DataFolder, True, True, True) and (Tries < 10) do begin
    Sleep(500);
    Tries := Tries + 1;
  end;
  { Goes only when nothing else of ours is in it. }
  RemoveDir(ExtractFileDir(DataFolder));
end;

{ Without this Windows would look for the removed Spark at every sign-in. }
procedure RemoveAutoStart;
var
  Key, Command: String;
begin
  Key := 'Software\Microsoft\Windows\CurrentVersion\Run';
  if RegQueryStringValue(HKCU, Key, '{#Own}', Command)
    and (Pos(Lowercase(ExpandConstant('{app}\Spark.exe')), Lowercase(Command)) > 0) then
    RegDeleteValue(HKCU, Key, '{#Own}');
end;
