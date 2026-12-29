$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$startedAt=(Get-Date).ToUniversalTime().ToString('o')
$mysqlBefore=(Get-Service MySQL80 -ErrorAction Stop).Status.ToString()
$didStart=$false
try{
 & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'StartAdminSystem.ps1')
 if($LASTEXITCODE -ne 0){throw 'StartAdminSystem failed'}
 $didStart=$true
 $web=Invoke-WebRequest 'http://127.0.0.1:3000' -UseBasicParsing -TimeoutSec 5
 if($web.StatusCode -ne 200){throw 'Website health check failed'}
 $authRequired=$false
 try{$null=Invoke-WebRequest 'http://127.0.0.1:8080/api/v1/auth/me' -UseBasicParsing -TimeoutSec 5}catch{if($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq 401){$authRequired=$true}else{throw}}
 if(-not $authRequired){throw 'Backend authentication check failed'}
}finally{
 if($didStart){
  & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'StopAdminSystem.ps1')
  if($LASTEXITCODE -ne 0){throw 'StopAdminSystem failed'}
 }
}
foreach($port in @(8080,3000)){if(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue){throw "Owned process still listening on $port"}}
if((Get-Service MySQL80).Status.ToString() -ne $mysqlBefore){throw 'MySQL service status unexpectedly changed'}
$evidence=@{startedAt=$startedAt;completedAt=(Get-Date).ToUniversalTime().ToString('o');start='PASS';backendAuthentication='PASS';websiteHealth='PASS';stopOwnedProcesses='PASS';mysqlPreserved='PASS'}
$evidence|ConvertTo-Json|Set-Content -LiteralPath (Join-Path $projectRoot '.tools/admin-system-check.json') -Encoding UTF8
Write-Host 'PASS: start, Backend auth, Website health, owned-process stop, MySQL preserved.'
