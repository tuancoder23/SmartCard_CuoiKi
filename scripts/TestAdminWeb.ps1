param([switch]$Install,[switch]$E2E)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
Push-Location (Join-Path $projectRoot 'admin-web')
try{
 if($Install){& npm.cmd ci --no-fund;if($LASTEXITCODE -ne 0){throw 'npm ci failed'}}
 & npm.cmd test;if($LASTEXITCODE -ne 0){throw 'Frontend unit tests failed'}
 & npm.cmd run build;if($LASTEXITCODE -ne 0){throw 'Type check or production build failed'}
 if($E2E){
  if(-not(Test-Path -LiteralPath '../.tools/browser-fixture.json')){throw 'Start scripts/StartBrowserFixture.ps1 -Build and StartAdminWeb.ps1 -BackendUrl http://127.0.0.1:18080 first'}
  & npm.cmd run test:e2e;if($LASTEXITCODE -ne 0){throw 'Live browser E2E failed'}
 }
}finally{Pop-Location}
