param([ValidateRange(1024,65535)][int]$WebPort=3000)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
foreach($port in @(18080,18768,18769,$WebPort)){if(-not(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue)){throw "Required test port $port missing. See STUDENT_APP_SETUP_GUIDE.md (test terminals)."}}
if(-not(Test-Path (Join-Path $projectRoot '.tools/phase4-fixture.json'))){throw 'StartStudentFixture.ps1 first'}
Push-Location (Join-Path $projectRoot 'admin-web')
$oldWebUrl=$env:PHASE5_WEB_URL
try{$env:PHASE5_WEB_URL="http://127.0.0.1:$WebPort";& npx.cmd playwright test --config=playwright.phase4.config.ts;if($LASTEXITCODE -ne 0){throw 'Full system JavaFX E2E failed'}}finally{$env:PHASE5_WEB_URL=$oldWebUrl;Pop-Location}
