param([switch]$Install,[string]$BackendUrl='http://127.0.0.1:8080')
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
foreach($tool in @('node','npm.cmd')){if(-not(Get-Command $tool -ErrorAction SilentlyContinue)){throw "Missing $tool"}}
if(Get-NetTCPConnection -State Listen -LocalPort 3000 -ErrorAction SilentlyContinue){throw 'Port 3000 is occupied. No process was stopped.'}
Push-Location (Join-Path $projectRoot 'admin-web')
try{
 if($Install){& npm.cmd ci --no-fund;if($LASTEXITCODE -ne 0){throw 'npm ci failed'}}
 if(-not(Test-Path node_modules/vite/bin/vite.js)){throw 'Run with -Install first'}
 $env:BACKEND_URL=$BackendUrl
 & npm.cmd run dev
 if($LASTEXITCODE -ne 0){throw 'Admin Website stopped with an error'}
}finally{Pop-Location}
