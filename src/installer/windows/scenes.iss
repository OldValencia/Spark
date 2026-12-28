{ What each scene of the window says. }
var
  Scene, TakenFolder, FailedWhy: String;
  ShortcutWanted, LaunchWanted: Boolean;

const
  ClosesSpark = 'If Spark is open, it is closed first. Finish or copy any unsent text.';

procedure DrawInstall(const Folder: String);
begin
  Head('Spark {#AppVersion}', 'Your sites, one shortcut away');
  PutText(FieldLabel, 'Install to', 0);
  PutField(Folder);
  if TakenFolder <> '' then
    PutText(Note, TakenFolder + ' holds other files, so Spark gets a folder of its own in it.', 8)
  else if not WebViewIsHere then
    PutText(Note, 'Needs {#PayloadSize} MB. Microsoft WebView2 is downloaded too: Spark shows the sites with it.', 8)
  else
    PutText(Note, 'Needs {#PayloadSize} MB. For your account only, no administrator needed.', 8);
  PutOption('Desktop shortcut', ShortcutWanted, 14);
  Foot('Cancel', 'Install');
  PutLicense;
end;

procedure DrawReplace(const Folder: String);
begin
  if OldAgainstNew < 0 then begin
    Head('Update Spark', OldVersion + ' → {#AppVersion}');
    PutText(Lead, 'Your sites, sign-ins and settings stay as they are.', 0);
  end else if OldAgainstNew = 0 then begin
    Head('Install Spark again', OldVersion + ' is already installed');
    PutText(Lead, 'This puts its files back as they should be. Your sites, sign-ins and settings stay as they are.', 0);
  end else begin
    Head('Go back to an older Spark?', OldVersion + ' → {#AppVersion}');
    PutText(Lead, 'The installed Spark is newer than this one. Your settings stay, but the older Spark may not know all of them.', 0);
  end;
  PutText(Note, ClosesSpark, 8);
  PutPlace(Folder);
  if OldAgainstNew < 0 then Foot('Cancel', 'Update')
  else if OldAgainstNew = 0 then Foot('Cancel', 'Install again')
  else Foot('Cancel', 'Install {#AppVersion}');
  PutLicense;
end;

procedure DrawProgress;
begin
  if (OldVersion <> '') and (OldAgainstNew < 0) then Head('Updating to Spark {#AppVersion}', '')
  else Head('Installing Spark {#AppVersion}', '');
  PutBar;
  Foot('Cancel', '');
  { Cancel is the one button, and would take the focus and the next Enter with it. }
  Host.ActiveControl := nil;
end;

procedure DrawRemoved;
begin
  Head('Spark is removed', '');
  if not DataWanted then
    PutText(Lead, 'Your sites, sign-ins and settings are kept. If you install Spark again, it finds them here:', 0)
  else if DataLeft then
    PutText(Lead, 'Some of its data could not be deleted. You can delete this folder yourself:', 0)
  else
    PutText(Lead, 'Its sites, sign-ins and settings are gone too.', 0);
  if not DataWanted or DataLeft then PutPath(DataFolder, 16);
  Foot('', 'Close');
end;

procedure DrawScene(const Name, Folder: String);
begin
  Scene := Name;
  HideParts;
  if Name = 'install' then DrawInstall(Folder)
  else if Name = 'replace' then DrawReplace(Folder)
  else if Name = 'progress' then DrawProgress
  else if Name = 'done' then begin
    if (OldVersion <> '') and (OldAgainstNew < 0) then Head('Spark is updated', 'Version {#AppVersion}')
    else Head('Spark is installed', 'Version {#AppVersion}');
    PutOption('Launch Spark', LaunchWanted, 0);
    Foot('', 'Finish');
  end else if Name = 'webview' then begin
    Head('One part is missing', 'Spark is installed');
    PutText(Lead, 'Spark shows the sites with Microsoft WebView2, and it could not be installed. Check your connection and try again.', 0);
    PutText(Note, 'You can also get it from Microsoft later: developer.microsoft.com/microsoft-edge/webview2', 16);
    Foot('Close', 'Try again');
  end else if Name = 'failed' then begin
    Head('Spark was not installed', '');
    PutText(Lead, FailedWhy, 0);
    PutText(Note, 'Your sites, sign-ins and settings are kept.', 16);
    Foot('Close', 'Try again');
  end else if Name = 'remove' then begin
    Head('Remove Spark?', '');
    PutText(Lead, ClosesSpark, 0);
    PutOption('Also remove sites, sign-ins, extensions and settings', DataWanted, 16);
    PutText(OptionNote, MinimizePathName(DataFolder, OptionNote.Font, OptionNote.Width - ScaleX(24)), 2);
    OptionNote.Left := ScaleX(Side + 24);
    Foot('Cancel', 'Remove');
  end else if Name = 'removing' then begin
    Head('Removing Spark', '');
    PutBar;
    Foot('', '');
  end else if Name = 'removed' then DrawRemoved;
end;
