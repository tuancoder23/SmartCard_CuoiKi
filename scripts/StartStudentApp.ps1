param([string]$BackendUrl='http://127.0.0.1:8080/api/v1',[switch]$Build,[switch]$Offline)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
if($Build){& (Join-Path $PSScriptRoot 'BuildStudentApp.ps1') -Offline:$Offline}
$jarPath=Join-Path $projectRoot 'student-desktop/target/student-desktop-0.4.0-SNAPSHOT.jar'
if(-not(Test-Path -LiteralPath $jarPath)){throw 'Run BuildStudentApp.ps1 first, or use -Build'}
$oldUrl=$env:SMARTCARD_API_URL
try{$env:SMARTCARD_API_URL=$BackendUrl;& java -jar $jarPath;if($LASTEXITCODE -ne 0){throw 'Student app exited with an error'}}finally{if($null -eq $oldUrl){Remove-Item Env:SMARTCARD_API_URL -ErrorAction SilentlyContinue}else{$env:SMARTCARD_API_URL=$oldUrl}}
