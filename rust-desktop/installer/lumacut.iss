#define MyAppName "LumaCut Studio"
#define MyAppVersion "2.1.0"
#define MyAppPublisher "LumaCut Studio"
#define MyAppExeName "LumaCut.exe"

[Setup]
AppId={{7F6C4B92-3E45-4A89-9D2B-88A1F5E72C19}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppPublisher={#MyAppPublisher}
DefaultDirName={autopf}\LumaCut Studio
DefaultGroupName={#MyAppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
SetupIconFile=..\crates\lumacut-app\assets\lumacut.ico
UninstallDisplayIcon={app}\lumacut.ico
OutputDir=..\..\dist
OutputBaseFilename=LumaCut-Windows-Setup
Compression=lzma2/fast
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
Source: "..\..\dist\windows-portable\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; IconFilename: "{app}\lumacut.ico"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; IconFilename: "{app}\lumacut.ico"; Tasks: desktopicon

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "{cm:LaunchProgram,{#StringChange(MyAppName, '&', '&&')}}"; Flags: nowait postinstall skipifsilent

[Code]
function ExtractJsonStringField(const JsonText, FieldName: String): String;
var
  KeyPattern: String;
  StartPos, ColonPos, QuoteStart, QuoteEnd: Integer;
  Remainder, RawVal: String;
begin
  Result := '';
  KeyPattern := '"' + FieldName + '"';
  StartPos := Pos(KeyPattern, JsonText);
  if StartPos = 0 then
    Exit;

  Remainder := Copy(JsonText, StartPos + Length(KeyPattern), Length(JsonText));
  ColonPos := Pos(':', Remainder);
  if ColonPos = 0 then
    Exit;

  Remainder := Copy(Remainder, ColonPos + 1, Length(Remainder));
  QuoteStart := Pos('"', Remainder);
  if QuoteStart = 0 then
    Exit;

  Remainder := Copy(Remainder, QuoteStart + 1, Length(Remainder));
  QuoteEnd := Pos('"', Remainder);
  if QuoteEnd <= 1 then
    Exit;

  RawVal := Copy(Remainder, 1, QuoteEnd - 1);
  StringChangeEx(RawVal, '\\', '\', True);
  Result := Trim(RawVal);
end;

function IsSafeCleanDir(const DirPath: String): Boolean;
var
  Norm, LowerPath: String;
begin
  Result := False;
  Norm := RemoveBackslashUnlessRoot(Trim(DirPath));
  if (Length(Norm) <= 3) or (not DirExists(Norm)) then
    Exit;

  LowerPath := LowerCase(Norm);
  if (LowerPath = LowerCase(RemoveBackslashUnlessRoot(ExpandConstant('{win}')))) or
     (LowerPath = LowerCase(RemoveBackslashUnlessRoot(ExpandConstant('{sys}')))) or
     (LowerPath = LowerCase(RemoveBackslashUnlessRoot(ExpandConstant('{autopf}')))) or
     (LowerPath = LowerCase(RemoveBackslashUnlessRoot(ExpandConstant('{userappdata}')))) or
     (LowerPath = LowerCase(RemoveBackslashUnlessRoot(ExpandConstant('{localappdata}')))) or
     (LowerPath = LowerCase(RemoveBackslashUnlessRoot(ExpandConstant('{userdocs}')))) then
    Exit;

  Result := True;
end;

procedure CleanupTempArtifacts();
var
  FindRec: TFindRec;
  TmpDir, FullPath: String;
begin
  TmpDir := AddBackslash(ExpandConstant('{tmp}'));
  if FindFirst(TmpDir + 'lumacut_*', FindRec) then
  begin
    try
      repeat
        if (FindRec.Name <> '.') and (FindRec.Name <> '..') then
        begin
          FullPath := TmpDir + FindRec.Name;
          if (FindRec.Attributes and FILE_ATTRIBUTE_DIRECTORY) <> 0 then
            DelTree(FullPath, True, True, True)
          else
            DeleteFile(FullPath);
        end;
      until not FindNext(FindRec);
    finally
      FindClose(FindRec);
    end;
  end;
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  ShouldClean: Boolean;
  RoamingRoot, LocalRoot, SettingsFile, CustomModelsDir: String;
  RawAnsi: AnsiString;
  JsonText: String;
  PromptText: String;
begin
  if CurUninstallStep <> usPostUninstall then
    Exit;

  ShouldClean := False;
  if UninstallSilent then
  begin
    ShouldClean := LowerCase(ExpandConstant('{param:cleanuninstall|0}')) = '1';
  end
  else
  begin
    PromptText :=
      'Clean Uninstall — Remove All Saved AI Models & User Data?' + #13#10 + #13#10 +
      'Would you also like to permanently delete all saved LumaCut Studio data, including:' + #13#10 +
      '  • Downloaded Offline AI Models (Whisper & GGUF LLMs)' + #13#10 +
      '  • Saved Cloud AI API Keys & Workspace Settings' + #13#10 +
      '  • Crash-Recovery Snapshots, 720p Proxies & Thumbnail Caches' + #13#10 + #13#10 +
      'Select YES for a complete Clean Uninstall, or NO to keep your models and settings.';
    ShouldClean := MsgBox(PromptText, mbConfirmation, MB_YESNO or MB_DEFBUTTON2) = IDYES;
  end;

  if not ShouldClean then
    Exit;

  RoamingRoot := ExpandConstant('{userappdata}\LumaCut');
  LocalRoot := ExpandConstant('{localappdata}\LumaCut');
  SettingsFile := RoamingRoot + '\LumaCutStudio\config\workspace_settings.json';

  if FileExists(SettingsFile) then
  begin
    if LoadStringFromFile(SettingsFile, RawAnsi) then
    begin
      JsonText := String(RawAnsi);
      CustomModelsDir := ExtractJsonStringField(JsonText, 'offline_models_dir');
      if IsSafeCleanDir(CustomModelsDir) then
        DelTree(CustomModelsDir, True, True, True);
    end;
  end;

  if DirExists(RoamingRoot) then
    DelTree(RoamingRoot, True, True, True);
  if DirExists(LocalRoot) then
    DelTree(LocalRoot, True, True, True);

  CleanupTempArtifacts();
end;
