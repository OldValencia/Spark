{ Closing the Spark whose files are replaced or removed. Only the one in the given folder: another program may be
  called Spark.exe too. }
const
  GenericWrite = $40000000;
  OpenExisting = 3;
  InvalidFile = -1;
  SharingViolation = 32;

function OpenForWriting(Name: String; Access, Share: Cardinal; Security: NativeInt; Disposition, Flags: Cardinal; Template: THandle): THandle;
external 'CreateFileW@kernel32.dll stdcall';
function CloseHandle(Handle: THandle): Boolean;
external 'CloseHandle@kernel32.dll stdcall';

{ A program that runs cannot be opened for writing. }
function SparkRuns(const Folder: String): Boolean;
var
  Handle: THandle;
begin
  Result := False;
  if not FileExists(AddBackslash(Folder) + 'Spark.exe') then Exit;
  Handle := OpenForWriting(AddBackslash(Folder) + 'Spark.exe', GenericWrite, 0, 0, OpenExisting, 0, 0);
  if Handle = InvalidFile then Result := DLLGetLastError = SharingViolation else CloseHandle(Handle);
end;

function ClosesWithin(const Folder: String; Milliseconds: Integer): Boolean;
var
  Waited: Integer;
begin
  Waited := 0;
  while SparkRuns(Folder) and (Waited < Milliseconds) do begin
    Sleep(100);
    Waited := Waited + 100;
  end;
  Result := not SparkRuns(Folder);
end;

{ Ends both of its processes, the launcher and the application itself. }
procedure EndSpark(const Folder: String);
var
  Locator, Service, Processes, Process: Variant;
  I: Integer;
begin
  Log('Ending Spark');
  try
    Locator := CreateOleObject('WbemScripting.SWbemLocator');
    Service := Locator.ConnectServer('', 'root\CIMV2');
    Processes := Service.ExecQuery('SELECT * FROM Win32_Process WHERE Name = ''Spark.exe''');
    for I := 0 to Processes.Count - 1 do begin
      Process := Processes.ItemIndex(I);
      if not VarIsNull(Process.ExecutablePath) then
        if CompareText(Process.ExecutablePath, AddBackslash(Folder) + 'Spark.exe') = 0 then Process.Terminate;
    end;
  except
    Log('Spark was not ended: ' + GetExceptionMessage);
  end;
end;

{ KnowsQuit: this Spark came with our setup, so it takes --quit. An older one would only show its window. }
function CloseSpark(const Folder: String; KnowsQuit: Boolean): Boolean;
var
  Code: Integer;
begin
  Result := not SparkRuns(Folder);
  if Result then Exit;
  if KnowsQuit then begin
    Log('Asking Spark to quit');
    if Exec(AddBackslash(Folder) + 'Spark.exe', '--quit', Folder, SW_SHOWNORMAL, ewNoWait, Code) then
      Result := ClosesWithin(Folder, 10000);
  end;
  if Result then Exit;
  EndSpark(Folder);
  Result := ClosesWithin(Folder, 5000);
end;
