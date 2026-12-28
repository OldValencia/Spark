{ The parts of the window, used by the setup and by the uninstaller. The ground, texts and layout are ours; the
  buttons, checkbox and field are Inno's Windows 11 style. A scene (scenes.iss) puts parts under each other in the
  form Host: the wizard, whose Next and Cancel stay the real ones so that Enter, Esc and Tab work, or a form of the
  uninstaller. Measures are pixels at 100 %. }
const
  WindowWidth = 500;
  WindowHeight = 384;
  Side = 40;
  FootSide = 20;
  ButtonHeight = 32;
  ButtonWidth = 88;
  MarkSize = 72;
  { Blue, green, red: the colours of docs/readme/mascot.mjs. }
  InkColour = $DCEAF2;
  QuietColour = $B9B1B3;
  WarmColour = $84B5DF;
  TrackColour = $4A4345;

var
  Host: TSetupForm;
  Mark: TBitmapImage;
  Title, Subtitle, Lead, FieldLabel, Place, Note, OptionNote: TNewStaticText;
  Field: TNewEdit;
  Change, Primary, Secondary: TNewButton;
  Option: TNewCheckBox;
  { Inno's bar stays under ours for a screen reader. }
  Bar: TNewProgressBar;
  Track, Done: TPanel;
  Link: TNewLinkLabel;
  { Never seen: takes the width of a button's caption. }
  Ruler: TNewStaticText;
  { Where the next part of the scene goes. }
  Below: Integer;

type
  { LITEM of commctrl.h. }
  TLinkItem = record
    Mask: Cardinal;
    Index: Integer;
    State, StateMask: Cardinal;
    Id: array [0..47] of Word;
    Url: array [0..2083] of Word;
  end;

function SetLinkItem(Window: HWND; Message: Cardinal; Unused: LongInt; var Item: TLinkItem): LongInt;
external 'SendMessageW@user32.dll stdcall';

{ Windows draws a link in a blue too dark for our ground: told to, it takes the text's colour. }
procedure ColourLink;
var
  Item: TLinkItem;
begin
  if HighContrastActive then Exit;
  Item.Mask := 3; { LIF_ITEMINDEX or LIF_STATE }
  Item.Index := 0;
  Item.State := $10; { LIS_DEFAULTCOLORS }
  Item.StateMask := $10;
  SetLinkItem(Link.Handle, $702 { LM_SETITEM }, 0, Item);
end;

function MakeStrip(Colour: TColor): TPanel;
begin
  Result := TPanel.Create(Host);
  Result.Parent := Host;
  Result.BevelOuter := bvNone;
  Result.StyleElements := [];
  Result.ParentBackground := False;
  Result.Color := Colour;
end;

function MakeText(Size: Integer; Colour: TColor; Centred: Boolean): TNewStaticText;
begin
  Result := TNewStaticText.Create(Host);
  Result.Parent := Host;
  Result.AutoSize := False;
  Result.WordWrap := True;
  Result.ShowAccelChar := False;
  Result.Left := ScaleX(Side);
  Result.Width := Host.ClientWidth - 2 * ScaleX(Side);
  Result.Font.Height := -ScaleY(Size);
  if not HighContrastActive then begin
    Result.StyleElements := Result.StyleElements - [seFont];
    Result.Font.Color := Colour;
  end;
  if Centred then Result.Alignment := taCenter;
end;

{ Sparky drawn for this scale, or the next larger one: shrinking keeps the edges, growing blurs them. }
function MarkFile: String;
var
  Percents: array [0..6] of Integer;
  I: Integer;
begin
  Percents[0] := 100; Percents[1] := 125; Percents[2] := 150; Percents[3] := 175;
  Percents[4] := 200; Percents[5] := 250; Percents[6] := 300;
  I := 0;
  while (I < 6) and (MarkSize * Percents[I] div 100 < ScaleY(MarkSize)) do I := I + 1;
  Result := Format('sparky-%d.png', [Percents[I]]);
end;

procedure LicenseClicked(Sender: TObject; const Url: String; Kind: TSysLinkType);
var
  Code: Integer;
begin
  ExtractTemporaryFile('Spark-license.txt');
  ShellExec('open', ExpandConstant('{tmp}\Spark-license.txt'), '', '', SW_SHOWNORMAL, ewNoWait, Code);
end;

procedure ChangeClicked(Sender: TObject); forward;

{ Makes the parts in Host. Primary, Secondary and Bar are the caller's: the wizard has its own. }
procedure CreateParts(const MarkFolder: String);
begin
  Mark := TBitmapImage.Create(Host);
  Mark.Parent := Host;
  Mark.SetBounds((Host.ClientWidth - ScaleY(MarkSize)) div 2, ScaleY(18), ScaleY(MarkSize), ScaleY(MarkSize));
  Mark.Stretch := True;
  Mark.BackColor := clNone;
  Mark.PngImage.LoadFromFile(MarkFolder + '\' + MarkFile);

  Title := MakeText(22, InkColour, True);
  Title.Font.Name := 'Segoe UI Semibold';
  Subtitle := MakeText(13, QuietColour, True);
  Lead := MakeText(13, InkColour, False);
  FieldLabel := MakeText(13, QuietColour, False);
  Place := MakeText(13, QuietColour, False);
  Note := MakeText(12, QuietColour, False);
  OptionNote := MakeText(12, QuietColour, False);

  Field := TNewEdit.Create(Host);
  Field.Parent := Host;
  Field.ReadOnly := True;
  Field.Font.Height := -ScaleY(13);
  Change := TNewButton.Create(Host);
  Change.Parent := Host;
  Change.Caption := 'Change…';
  Change.OnClick := @ChangeClicked;

  Option := TNewCheckBox.Create(Host);
  Option.Parent := Host;
  Option.Font.Height := -ScaleY(13);

  Track := MakeStrip(TrackColour);
  Done := MakeStrip(WarmColour);

  Ruler := TNewStaticText.Create(Host);
  Ruler.Parent := Host;
  Ruler.Visible := False;

  Link := TNewLinkLabel.Create(Host);
  Link.Parent := Host;
  Link.Font.Height := -ScaleY(13);
  Link.OnLinkClick := @LicenseClicked;
end;

procedure HideParts;
begin
  Subtitle.Hide; Lead.Hide; FieldLabel.Hide; Place.Hide; Note.Hide; OptionNote.Hide;
  Field.Hide; Change.Hide; Option.Hide; Bar.Hide; Track.Hide; Done.Hide; Link.Hide;
end;

procedure PutText(const Part: TNewStaticText; const Text: String; Gap: Integer);
begin
  Part.Caption := Text;
  Part.Top := Below + ScaleY(Gap);
  Part.AdjustHeight;
  Part.Show;
  Below := Part.Top + Part.Height;
end;

procedure Head(const Text, Under: String);
begin
  Below := Mark.Top + Mark.Height;
  PutText(Title, Text, 10);
  if Under <> '' then PutText(Subtitle, Under, 4);
  Below := Below + ScaleY(22);
end;

{ A folder's name has no space to break at: what does not fit loses its middle. }
procedure PutPath(const Path: String; Gap: Integer);
begin
  PutText(Place, MinimizePathName(Path, Place.Font, Place.Width), Gap);
end;

procedure PutPlace(const Folder: String);
begin
  PutText(FieldLabel, 'Installed in', 16);
  PutPath(Folder, 6);
end;

procedure PutOption(const Text: String; Checked: Boolean; Gap: Integer);
begin
  Option.SetBounds(ScaleX(Side), Below + ScaleY(Gap), Host.ClientWidth - 2 * ScaleX(Side), ScaleY(20));
  Option.Caption := Text;
  Option.Checked := Checked;
  Option.Show;
  Below := Option.Top + Option.Height;
end;

procedure MoveBar(Now, Whole: Integer);
begin
  { 1.0: two integers divide to an integer here, and their product would overflow on bytes. }
  if Whole > 0 then Done.Width := Round(Track.Width * (1.0 * Now / Whole));
end;

procedure PutBar;
begin
  Bar.SetBounds(ScaleX(Side), Below + ScaleY(12), Host.ClientWidth - 2 * ScaleX(Side), ScaleY(4));
  Bar.Show;
  Track.SetBounds(Bar.Left, Bar.Top, Bar.Width, Bar.Height);
  Done.SetBounds(Bar.Left, Bar.Top, 0, Bar.Height);
  Track.Show;
  Track.BringToFront;
  Done.Show;
  Done.BringToFront;
  Below := Bar.Top + Bar.Height;
  PutText(Note, '', 10);
end;

procedure PutField(const Path: String);
begin
  Field.Text := Path;
  Change.SetBounds(Host.ClientWidth - ScaleX(Side + ButtonWidth), Below + ScaleY(6), ScaleX(ButtonWidth), ScaleY(ButtonHeight));
  Field.Left := ScaleX(Side);
  Field.Width := Change.Left - ScaleX(8) - Field.Left;
  Field.Top := Change.Top + (Change.Height - Field.Height) div 2;
  Field.Show;
  Change.Show;
  Below := Change.Top + Change.Height;
end;

{ The row of buttons, the one Enter presses at the right end. An empty caption hides its button. }
procedure Foot(const Leave, Act: String);
var
  Right: Integer;
begin
  Right := Host.ClientWidth - ScaleX(FootSide);
  Primary.Visible := Act <> '';
  if Act <> '' then begin
    Primary.Caption := Act;
    Primary.SetBounds(0, Host.ClientHeight - ScaleY(16 + ButtonHeight), ScaleX(ButtonWidth), ScaleY(ButtonHeight));
    Ruler.Caption := Act;
    if Ruler.Width + ScaleX(28) > Primary.Width then Primary.Width := Ruler.Width + ScaleX(28);
    Primary.Left := Right - Primary.Width;
    Right := Primary.Left - ScaleX(8);
  end;
  Secondary.Visible := Leave <> '';
  if Leave <> '' then begin
    Secondary.Caption := Leave;
    Secondary.SetBounds(Right - ScaleX(ButtonWidth), Host.ClientHeight - ScaleY(16 + ButtonHeight), ScaleX(ButtonWidth), ScaleY(ButtonHeight));
  end;
end;

procedure PutLicense;
begin
  Link.Caption := '<a>License</a>';
  Link.Left := ScaleX(FootSide);
  Link.AdjustHeight;
  Link.Top := Host.ClientHeight - ScaleY(16) - (ScaleY(ButtonHeight) + Link.Height) div 2;
  Link.Show;
  ColourLink;
end;
