param([switch]$Build)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
$projectRoot=Split-Path -Parent $PSScriptRoot
if(-not $env:DB_USERNAME -or -not $env:DB_PASSWORD){throw 'Configure MySQL test credentials privately in .env first.'}
if(Get-NetTCPConnection -State Listen -LocalPort 18080 -ErrorAction SilentlyContinue){throw 'Port 18080 occupied; no process was stopped.'}
$env:DB_HOST='127.0.0.1';$env:DB_PORT='8081';$env:DB_NAME='smartcard_equipment_management_test'
$env:SERVER_PORT='18080';$env:SERVER_ADDRESS='127.0.0.1';$env:SPRING_PROFILES_ACTIVE='dev'
Write-Host 'Integration Backend: MySQL8 8081 / smartcard_equipment_management_test / HTTP 18080. No Admin reset or account creation.'
& (Join-Path $PSScriptRoot 'StartBackend.ps1') -Build:$Build
if($LASTEXITCODE -ne 0){throw 'Integration Backend failed'}
