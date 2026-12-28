{ Microsoft's WebView2 Runtime, which draws the sites. Windows 11 has it; on Windows 10 it may be missing. Its small
  setup is packed into ours and downloads the rest from Microsoft. }
const
  WebViewKey = 'Microsoft\EdgeUpdate\Clients\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}';

function HasVersion(Root: Integer; const Key: String): Boolean;
var
  Version: String;
begin
  Result := RegQueryStringValue(Root, Key, 'pv', Version) and (Version <> '') and (Version <> '0.0.0.0');
end;

function WebViewIsHere: Boolean;
begin
#ifdef Preview
  if ExpandConstant('{param:WEBVIEW}') = 'missing' then begin
    Result := False;
    Exit;
  end;
#endif
  Result := HasVersion(HKLM32, 'SOFTWARE\' + WebViewKey) or HasVersion(HKCU, 'Software\' + WebViewKey);
end;

procedure InstallWebView;
var
  Code: Integer;
begin
  if WebViewIsHere then Exit;
#ifdef Preview
  Exit;
#endif
  try
    ExtractTemporaryFile('webview2-setup.exe');
    if Exec(ExpandConstant('{tmp}\webview2-setup.exe'), '/silent /install', '', SW_SHOWNORMAL, ewWaitUntilTerminated, Code) then
      Log(Format('WebView2: %d', [Code]))
    else
      Log('WebView2 was not started: ' + SysErrorMessage(Code));
  except
    Log('WebView2: ' + GetExceptionMessage);
  end;
end;
