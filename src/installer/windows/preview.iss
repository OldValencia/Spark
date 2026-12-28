{ Pictures of the window: /SCENE=<name> shows one scene with sample values and installs nothing. }
procedure PreviewScene(const Name: String);
var
  Drawn, Folder: String;
begin
  Drawn := Name;
  OldVersion := '';
  if Name = 'update' then OldVersion := '0.4.3'
  else if Name = 'again' then OldVersion := '{#AppVersion}'
  else if Name = 'older' then OldVersion := '9.0.0';
  if OldVersion <> '' then Drawn := 'replace';
  Folder := 'C:\Users\Anna\AppData\Local\Programs\Spark';
  if Name = 'taken' then begin
    Folder := 'D:\Programs\Spark';
    TakenFolder := 'D:\Programs';
    Drawn := 'install';
  end;
  if Name = 'kept' then Drawn := 'removed';
  DataWanted := Name = 'removed';
  FailedWhy := 'Removing Spark 0.4.3 would also delete a file that is not its own. Move it somewhere else, then try again: '
    + 'D:\Programs\Spark\Holiday photos';
  DrawScene(Drawn, Folder);
  if not Bar.Visible then Exit;
  MoveBar(62, 100);
  Note.Caption := 'runtime\lib\modules';
end;
