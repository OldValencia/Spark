{ The setup: Inno's wizard, walked unseen under our scenes. }
var
  StartPage: TWizardPage;
  { Stands where Inno disables or lacks a button: `Try again` after a failure, `Close` without WebView2. }
  SpareButton: TNewButton;

const
  ClickButton = $00F5; { BM_CLICK }

function WantsShortcut: Boolean;
begin
  Result := ShortcutWanted;
end;

{ Started by Spark itself, whose user has pressed `Update`: the window goes on by itself for as long as all is well. }
function UpdatesItself: Boolean;
begin
  Result := (ExpandConstant('{param:UPDATE|0}') = '1') and (OldFolder <> '') and (FailedWhy = '') and not WizardSilent;
end;

procedure Press(const Button: TNewButton);
begin
  PostMessage(Button.Handle, ClickButton, 0, 0);
end;

{ ---- The folder }

procedure ChooseFolder(const Folder: String);
begin
  TakenFolder := '';
  WizardForm.DirEdit.Text := Folder;
  if FileExists(AddBackslash(Folder) + 'Spark.exe') or (ForeignIn(Folder) = '') then Exit;
  TakenFolder := Folder;
  WizardForm.DirEdit.Text := AddBackslash(Folder) + 'Spark';
end;

procedure ChangeClicked(Sender: TObject);
var
  Folder: String;
begin
  Folder := WizardForm.DirEdit.Text;
  if not BrowseForFolder('Where should Spark be installed?', Folder, False) then Exit;
  ShortcutWanted := Option.Checked;
  ChooseFolder(Folder);
  DrawScene('install', WizardForm.DirEdit.Text);
end;

{ ---- The pages }

procedure SpareClicked(Sender: TObject);
begin
  if Scene = 'webview' then begin
    Scene := 'left';
    WizardForm.NextButton.OnClick(WizardForm.NextButton);
    Exit;
  end;
  SpareButton.Hide;
  Primary := WizardForm.NextButton;
  FailedWhy := '';
  FindInstalled;
  WizardForm.BackButton.OnClick(WizardForm.BackButton);
end;

procedure InitializeWizard;
begin
  FindInstalled;
  { An update keeps the folder and the choice of a shortcut, neither is asked again. }
  if ExpandConstant('{param:DIR}') = '' then
    if OldFolder <> '' then WizardForm.DirEdit.Text := OldFolder else ChooseFolder(WizardForm.DirEdit.Text);
  ShortcutWanted := (OldFolder = '') or FileExists(ExpandConstant('{autodesktop}\{#Own}.lnk'));
  LaunchWanted := True;
  Host := WizardForm;
  WizardForm.Caption := 'Spark Setup';
  WizardForm.ClientWidth := ScaleX(WindowWidth);
  WizardForm.ClientHeight := ScaleY(WindowHeight);
  { Inno's own pages stay where they are, unseen: the wizard still walks them. }
  WizardForm.OuterNotebook.Hide;
  WizardForm.Bevel.Hide;
  WizardForm.BeveledLabel.Hide;
  Primary := WizardForm.NextButton;
  Secondary := WizardForm.CancelButton;
  SpareButton := TNewButton.Create(WizardForm);
  SpareButton.Parent := WizardForm;
  SpareButton.Visible := False;
  SpareButton.OnClick := @SpareClicked;
  Bar := WizardForm.ProgressGauge;
  Bar.Parent := WizardForm;
  ExtractTemporaryFile(MarkFile);
  CreateParts(ExpandConstant('{tmp}'));
  StartPage := CreateCustomPage(wpWelcome, '', '');
end;

procedure DrawStart;
begin
  if UpdatesItself then begin
    DrawScene('progress', '');
    Press(WizardForm.NextButton);
  end else if OldFolder = '' then DrawScene('install', WizardForm.DirEdit.Text)
  else DrawScene('replace', WizardForm.DirEdit.Text);
end;

procedure DrawEnd;
begin
  { Nothing is drawn for a silent setup, and nobody is there to press. }
  if WizardSilent then Exit;
  WizardForm.CancelButton.Hide;
  if WebViewIsHere then begin
    SpareButton.Hide;
    Secondary := WizardForm.CancelButton;
    DrawScene('done', '');
    if UpdatesItself then Press(Primary);
  end else begin
    Secondary := SpareButton;
    DrawScene('webview', '');
  end;
end;

#ifdef Preview
#include "preview.iss"
#endif

procedure CurPageChanged(Page: Integer);
begin
  WizardForm.BackButton.Hide;
#ifdef Preview
  if (Page = StartPage.ID) and (ExpandConstant('{param:SCENE}') <> '') then begin
    PreviewScene(ExpandConstant('{param:SCENE}'));
    Exit;
  end;
#endif
  if Page = StartPage.ID then DrawStart
  else if (Page = wpPreparing) and (FailedWhy <> '') then begin
    { Inno disables Next when it cannot go on. }
    Primary.Hide;
    Primary := SpareButton;
    DrawScene('failed', '');
  end else if (Page = wpPreparing) or (Page = wpInstalling) then DrawScene('progress', '')
  else if Page = wpFinished then DrawEnd;
end;

function NextButtonClick(Page: Integer): Boolean;
begin
  Result := True;
#ifdef Preview
  Result := (Page <> StartPage.ID) or (ExpandConstant('{param:SCENE}') = '');
#endif
  if WizardSilent then Exit;
  if (Page = StartPage.ID) and (Scene = 'install') then ShortcutWanted := Option.Checked;
  if Page <> wpFinished then Exit;
  if Scene = 'webview' then begin
    Primary.Enabled := False;
    Secondary.Enabled := False;
    InstallWebView;
    Primary.Enabled := True;
    Secondary.Enabled := True;
    DrawEnd;
    Result := False;
  end else
    LaunchWanted := (Scene = 'done') and Option.Checked;
end;

procedure CancelButtonClick(Page: Integer; var Cancel, Confirm: Boolean);
begin
  Confirm := False;
  if Page <> wpInstalling then Exit;
  Cancel := TaskDialogMsgBox('Stop the setup?', 'Spark will not start until the setup is run again. Your settings are kept.',
    mbConfirmation, MB_YESNO, ['Keep going', 'Stop'], 0) = IDNO;
end;

{ ---- The work }

procedure Say(const Text: String);
begin
  Note.Caption := Text;
  Note.Update;
end;

{ The last moment nothing has been changed. Returns what stands in the way, or nothing. }
function ReadyToReplace: String;
begin
  Result := '';
  if OldFolder = '' then Exit;
  if (MsiCode <> '') and (ForeignIn(OldFolder) <> '') then begin
    Result := 'Removing Spark ' + OldVersion + ' would also delete a file that is not its own. Move it somewhere else, then try again: '
      + ForeignIn(OldFolder);
    Exit;
  end;
  Say('Closing Spark');
  { Spark that started this setup is quitting already, and never takes longer. }
  if UpdatesItself then ClosesWithin(OldFolder, 3000);
  if not CloseSpark(OldFolder, MsiCode = '') then begin
    Result := 'Spark is still open and could not be closed. Right-click its tray icon, choose Exit Spark, then try again.';
    Exit;
  end;
  if MsiCode = '' then Exit;
  Say('Removing Spark ' + OldVersion);
  Result := RemoveMsi;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
begin
  Result := ReadyToReplace;
  FailedWhy := Result;
end;

procedure CurInstallProgressChanged(Now, Whole: Integer);
var
  Name: String;
begin
  Name := WizardForm.FilenameLabel.Caption;
  if Pos(AddBackslash(WizardDirValue), Name) = 1 then Delete(Name, 1, Length(AddBackslash(WizardDirValue)));
  if Name <> Note.Caption then Note.Caption := Name;
  MoveBar(Now, Whole);
end;

procedure CurStepChanged(Step: TSetupStep);
var
  Code: Integer;
begin
  if (Step = ssPostInstall) and not WebViewIsHere then begin
    Say('Downloading and installing Microsoft WebView2');
    InstallWebView;
  end;
  if (Step = ssDone) and LaunchWanted and not WizardSilent then
    Exec(ExpandConstant('{app}\Spark.exe'), '', ExpandConstant('{app}'), SW_SHOWNORMAL, ewNoWait, Code);
end;
