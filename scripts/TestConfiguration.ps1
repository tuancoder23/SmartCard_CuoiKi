param()
$ErrorActionPreference='Stop'
$previousName=$env:DB_NAME
try{
 $env:DB_NAME='phase5_configuration_test'
 . (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
 if($env:DB_NAME -ne 'phase5_configuration_test'){throw 'Explicit DB_NAME was overwritten by .env'}
 Write-Host 'PASS: explicit environment configuration takes precedence over .env defaults'
}finally{if($null -eq $previousName){Remove-Item Env:DB_NAME -ErrorAction SilentlyContinue}else{$env:DB_NAME=$previousName}}
