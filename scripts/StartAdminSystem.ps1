param([switch]$Build)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
$projectRoot=Split-Path -Parent $PSScriptRoot
if(-not $env:DB_USERNAME -or -not $env:DB_PASSWORD){throw 'Configure DB_USERNAME and DB_PASSWORD first. Bootstrap Admin with StartBackend.ps1 -BootstrapAdmin if needed.'}
foreach($port in @(8080,3000)){if(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue){throw "Port $port is occupied. No process was stopped."}}
if(-not $env:DB_PORT){$env:DB_PORT='8081'}
$env:SERVER_PORT='8080';$env:SERVER_ADDRESS='127.0.0.1';$env:SPRING_PROFILES_ACTIVE='dev';$env:BACKEND_URL='http://127.0.0.1:8080'
if($Build){& mvn.cmd -f (Join-Path $projectRoot 'backend/pom.xml') -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests package;if($LASTEXITCODE -ne 0){throw 'Backend build failed'};& npm.cmd --prefix (Join-Path $projectRoot 'admin-web') ci --no-fund;if($LASTEXITCODE -ne 0){throw 'npm ci failed'}}
$jar=Join-Path $projectRoot 'backend/target/equipment-backend-0.2.0-SNAPSHOT.jar';$vite=Join-Path $projectRoot 'admin-web/node_modules/vite/bin/vite.js'
foreach($path in @($jar,$vite)){if(-not(Test-Path -LiteralPath $path)){throw 'Build dependencies first using -Build'}}
$owned=@()
try{
 $backend=Start-Process -FilePath (Get-Command java).Source -ArgumentList @('-jar',('"'+$jar+'"')) -WorkingDirectory $projectRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $projectRoot '.tools/admin-system-backend.log') -RedirectStandardError (Join-Path $projectRoot '.tools/admin-system-backend-error.log')
 $owned+=@{id=$backend.Id;started=$backend.StartTime.ToUniversalTime().ToString('o');module='backend'}
 $web=Start-Process -FilePath (Get-Command node).Source -ArgumentList @(('"'+$vite+'"'),'--host','127.0.0.1','--port','3000','--strictPort') -WorkingDirectory (Join-Path $projectRoot 'admin-web') -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $projectRoot '.tools/admin-system-web.log') -RedirectStandardError (Join-Path $projectRoot '.tools/admin-system-web-error.log')
 $owned+=@{id=$web.Id;started=$web.StartTime.ToUniversalTime().ToString('o');module='web'}
 $owned|ConvertTo-Json|Set-Content -LiteralPath (Join-Path $projectRoot '.tools/admin-system-processes.json') -Encoding UTF8
 $ready=$false
 for($attempt=0;$attempt -lt 45;$attempt++){
  if($backend.HasExited -or $web.HasExited){throw 'A project process exited. Inspect .tools/admin-system-*.log'}
  try{$response=Invoke-WebRequest 'http://127.0.0.1:8080/api/v1/auth/me' -UseBasicParsing -TimeoutSec 2}catch{if($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq 401){$ready=$true}}
  if($ready){try{$null=Invoke-WebRequest 'http://127.0.0.1:3000' -UseBasicParsing -TimeoutSec 2;break}catch{$ready=$false}}
  Start-Sleep -Seconds 1
 }
 if(-not $ready){throw 'Health check timed out'}
 Write-Host 'Backend ready: http://127.0.0.1:8080 | Admin Website: http://127.0.0.1:3000'
 Write-Host 'Agent is interactive for private keystore/PIN input. Start it in a terminal with scripts/StartCardAgent.ps1 -IssuerKeystore <existing.p12> -IssuerAlias <alias>.'
 Write-Host 'Stop owned Backend/Website processes using scripts/StopAdminSystem.ps1.'
}catch{
 foreach($entry in $owned){$process=Get-Process -Id $entry.id -ErrorAction SilentlyContinue;if($process -and $process.StartTime.ToUniversalTime().ToString('o') -eq $entry.started){Stop-Process -Id $entry.id}}
 throw
}
