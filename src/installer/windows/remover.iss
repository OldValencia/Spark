{ The uninstaller: its windows, and the order of its steps. }
var
  BarTimer: NativeUInt;
  CameForward: Boolean;

function SetTimer(Window: HWND; Id: NativeUInt; Every: Cardinal; Callback: NativeInt): NativeUInt;
external 'SetTimer@user32.dll stdcall uninstallonly';
function KillTimer(Window: HWND; Id: NativeUInt): Boolean;
external 'KillTimer@user32.dll stdcall uninstallonly';
function AllowSetForegroundWindow(Process: Cardinal): Boolean;
external 'AllowSetForegroundWindow@user32.dll stdcall uninstallonly';
function SetForegroundWindow(Window: HWND): Boolean;
external 'SetForegroundWindow@user32.dll stdcall uninstallonly';
function IsWindowVisible(Window: HWND): Boolean;
external 'IsWindowVisible@user32.dll stdcall uninstallonly';

{ A form of our own with the parts in it; its buttons answer the dialog. }
function OwnWindow(const MarkFolder: String): TSetupForm;
begin
  Result := CreateCustomForm(WindowWidth, WindowHeight, True, True);
  Result.Caption := 'Remove Spark';
  Host := Result;
  Primary := TNewButton.Create(Result);
  Primary.Parent := Result;
  Primary.Default := True;
  Primary.ModalResult := mrOk;
  Secondary := TNewButton.Create(Result);
  Secondary.Parent := Result;
  Secondary.Cancel := True;
  Secondary.ModalResult := mrCancel;
  Bar := TNewProgressBar.Create(Result);
  Bar.Parent := Result;
  CreateParts(MarkFolder);
end;

{ Inno asks a question of its own after InitializeUninstall unless it is silent, so the uninstaller is started again
  as a silent one with the answer. The place in front is handed over to it, while it is ours to give. }
procedure RemoveClicked(Sender: TObject);
var
  Code: Integer;
  Answer: String;
begin
  Answer := '/SILENT /ASKED=1';
  if Option.Checked then Answer := Answer + ' /REMOVEDATA=1';
  AllowSetForegroundWindow($FFFFFFFF); { ASFW_ANY }
  Exec(ExpandConstant('{uninstallexe}'), Answer, '', SW_SHOWNORMAL, ewNoWait, Code);
  Host.Close;
end;

function InitializeUninstall: Boolean;
var
  Form: TSetupForm;
begin
  Result := UninstallSilent;
  DataWanted := ExpandConstant('{param:REMOVEDATA|0}') = '1';
  if Result then begin
    Result := CloseSpark(ExpandConstant('{app}'), True);
    if not Result and (ExpandConstant('{param:ASKED|0}') = '1') then
      MsgBox('Spark is still open and could not be closed. Right-click its tray icon, choose Exit Spark, then try again.', mbError, MB_OK);
    Exit;
  end;
  Form := OwnWindow(ExpandConstant('{app}\setup'));
  try
    Primary.ModalResult := mrNone;
    Primary.OnClick := @RemoveClicked;
    DrawScene('remove', '');
    Form.ShowModal;
  finally
    Form.Free;
  end;
end;

{ No event tells how far the uninstaller is: its own bar is asked. The first time also brings the window in front. }
procedure FollowBar(Window: HWND; Message: Cardinal; Id: NativeUInt; Time: Cardinal);
begin
  if Scene = 'removing' then MoveBar(Bar.Position, Bar.Max);
  if CameForward or not IsWindowVisible(Host.Handle) then Exit;
  CameForward := True;
  SetForegroundWindow(Host.Handle);
end;

procedure InitializeUninstallProgressForm;
begin
  Host := UninstallProgressForm;
  Host.Caption := 'Remove Spark';
  Host.ClientWidth := ScaleX(WindowWidth);
  Host.ClientHeight := ScaleY(WindowHeight);
  UninstallProgressForm.OuterNotebook.Hide;
  UninstallProgressForm.Bevel.Hide;
  UninstallProgressForm.BeveledLabel.Hide;
  Bar := UninstallProgressForm.ProgressBar;
  Bar.Parent := Host;
  Secondary := UninstallProgressForm.CancelButton;
  Primary := TNewButton.Create(Host);
  Primary.Parent := Host;
  CreateParts(ExpandConstant('{app}\setup'));
  { The last window opens when the program's folder is gone. }
  CopyFile(ExpandConstant('{app}\setup\') + MarkFile, ExpandConstant('{tmp}\') + MarkFile, False);
  DrawScene('removing', '');
  BarTimer := SetTimer(0, 0, 50, CreateCallback(@FollowBar));
end;

procedure ShowRemoved;
var
  Form: TSetupForm;
begin
  Form := OwnWindow(ExpandConstant('{tmp}'));
  try
    DrawScene('removed', '');
    Form.ActiveControl := Primary;
    Form.ShowModal;
  finally
    Form.Free;
  end;
end;

procedure CurUninstallStepChanged(Step: TUninstallStep);
begin
  if Step <> usPostUninstall then Exit;
  { The form with the bar goes away. }
  KillTimer(0, BarTimer);
  RemoveAutoStart;
  if DataWanted then begin
    RemoveData;
    DataLeft := DirExists(DataFolder);
  end;
  if ExpandConstant('{param:ASKED|0}') = '1' then ShowRemoved;
end;
