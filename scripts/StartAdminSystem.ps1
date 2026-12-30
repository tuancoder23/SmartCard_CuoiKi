param([switch]$Build,[switch]$AutoStartAgent,[ValidateRange(1024,65535)][int]$BackendPort=8080,[ValidateRange(1024,65535)][int]$WebPort=3000,[switch]$Preview,[ValidatePattern('^[a-zA-Z0-9-]{1,40}$')][string]$StateName='admin-system')
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
$projectRoot=Split-Path -Parent $PSScriptRoot
$record=Join-Path $projectRoot ".tools/$StateName-processes.json"
if(-not $env:DB_USERNAME -or -not $env:DB_PASSWORD){throw 'Configure DB_USERNAME and DB_PASSWORD first. No Admin account is created by this launcher.'}
if($BackendPort -eq $WebPort){throw 'BackendPort and WebPort must differ.'}
if(-not $env:DB_PORT){$env:DB_PORT='8081'}
if($env:DB_PORT -ne '8081'){throw 'Existing MySQL loopback port 8081 is required.'}
if(-not $env:DB_HOST){$env:DB_HOST='127.0.0.1'}
if($env:DB_HOST -notin @('127.0.0.1','localhost')){throw 'Existing loopback MySQL host is required.'}
$mysql=[Net.Sockets.TcpClient]::new()
try{if(-not $mysql.ConnectAsync('127.0.0.1',8081).Wait(3000)){throw 'MySQL readiness timed out.'}}finally{$mysql.Dispose()}
$env:SERVER_PORT="$BackendPort";$env:SERVER_ADDRESS='127.0.0.1';$env:SPRING_PROFILES_ACTIVE='dev';$env:BACKEND_URL="http://127.0.0.1:$BackendPort"
if($Build){
 & mvn.cmd -f (Join-Path $projectRoot 'backend/pom.xml') -Plauncher -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests package;if($LASTEXITCODE -ne 0){throw 'Backend build failed'}
 & mvn.cmd -f (Join-Path $projectRoot 'card-agent/pom.xml') -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests package;if($LASTEXITCODE -ne 0){throw 'Agent build failed'}
 & npm.cmd --prefix (Join-Path $projectRoot 'admin-web') run build;if($LASTEXITCODE -ne 0){throw 'Admin build failed'}
}
$startupLock=$null
try{$startupLock=[IO.File]::Open((Join-Path $projectRoot ".tools/$StateName-start.lock"),[IO.FileMode]::OpenOrCreate,[IO.FileAccess]::ReadWrite,[IO.FileShare]::None)}catch{throw 'Another system launcher is running. Wait for it to finish.'}
$owned=[Collections.Generic.List[object]]::new();$new=[Collections.Generic.List[object]]::new()
function Save-Processes {
 $temporary=$record+'.tmp'
 ConvertTo-Json -InputObject @($owned.ToArray()) | Set-Content -LiteralPath $temporary -Encoding UTF8
 Move-Item -LiteralPath $temporary -Destination $record -Force
}
function Start-Owned([string]$Program,[string[]]$Arguments,[string]$Module,[string]$Directory){
 $process=Start-Process -FilePath $Program -ArgumentList $Arguments -WorkingDirectory $Directory -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $projectRoot ".tools/$StateName-$Module.log") -RedirectStandardError (Join-Path $projectRoot ".tools/$StateName-$Module-error.log")
 $entry=[pscustomobject]@{id=$process.Id;started=$process.StartTime.ToUniversalTime().ToString('o');module=$Module}
 $owned.Add($entry);$new.Add($entry);Save-Processes
 return $process
}
function Existing-Project([int]$Port,[string]$Marker){
 $listener=Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue | Select-Object -First 1
 if(-not $listener){return $false}
 $command=(Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)").CommandLine
 if(-not $command -or $command.IndexOf($projectRoot,[StringComparison]::OrdinalIgnoreCase) -lt 0 -or $command.IndexOf($Marker,[StringComparison]::OrdinalIgnoreCase) -lt 0){throw "Port $Port belongs to another process. No process was stopped."}
 return $true
}
function Wait-Http([string]$Url,[int]$Expected,$Process){
 $deadline=[DateTime]::UtcNow.AddSeconds(90)
 do{
  if($Process){$Process.Refresh();if($Process.HasExited){throw 'Owned process exited. Inspect .tools/admin-system-*-error.log'}}
  try{$response=Invoke-WebRequest $Url -UseBasicParsing -TimeoutSec 2;if([int]$response.StatusCode -eq $Expected){return}}catch{if($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq $Expected){return}}
  Start-Sleep -Milliseconds 500
 }while([DateTime]::UtcNow -lt $deadline)
 throw "Readiness timed out: $Url"
}
try{
 if(Test-Path -LiteralPath $record){foreach($entry in (ConvertFrom-Json -InputObject (Get-Content -LiteralPath $record -Raw))){if(-not $entry.id){continue};$process=Get-Process -Id $entry.id -ErrorAction SilentlyContinue;if($process -and $process.StartTime.ToUniversalTime().ToString('o') -eq $entry.started){$owned.Add($entry)}}}
 $backend=$null;$web=$null
 $jar=Join-Path $projectRoot 'backend/target/launcher/equipment-backend-0.2.0-SNAPSHOT.jar'
 if(-not(Existing-Project $BackendPort 'equipment-backend')){
  if(-not(Test-Path -LiteralPath $jar)){throw 'Build Backend first using -Build.'}
  $backend=Start-Owned (Get-Command java).Source @('-jar',('"'+$jar+'"')) 'backend' $projectRoot
 }
 Wait-Http "$env:BACKEND_URL/api/v1/auth/me" 401 $backend
 if(-not(Existing-Project $WebPort 'vite')){
  $vite=Join-Path $projectRoot 'admin-web/node_modules/vite/bin/vite.js'
  if(-not(Test-Path -LiteralPath $vite)){throw 'Install frontend dependencies using npm ci in admin-web.'}
  if($Preview -and -not(Test-Path (Join-Path $projectRoot 'admin-web/dist/index.html'))){throw 'Build frontend before using -Preview.'}
  $webArgs=@(('"'+$vite+'"'));if($Preview){$webArgs+='preview'}
  $webArgs+=@('--host','127.0.0.1','--port',"$WebPort",'--strictPort')
  $web=Start-Owned (Get-Command node).Source $webArgs 'web' (Join-Path $projectRoot 'admin-web')
 }
 Wait-Http "http://127.0.0.1:$WebPort" 200 $web
 if($AutoStartAgent){
  $expectedAgentUrl="$env:BACKEND_URL/api/v1/agent/"
  try{$null=Invoke-WebRequest ($expectedAgentUrl+'auth/challenge') -Method Post -ContentType 'application/json' -Body '{}' -UseBasicParsing -TimeoutSec 5;throw 'Unexpected authentication endpoint response.'}catch{if(-not $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 400){throw 'Running Backend lacks the Trusted Agent API. Restart only the Backend process you own with the rebuilt JAR before using -AutoStartAgent.'}}
  $credential=Join-Path $env:LOCALAPPDATA 'SmartCard/TrustedAgent/credential.dpapi'
  if(-not(Test-Path -LiteralPath $credential)){throw 'Trusted credential missing. Log in on Website, then run scripts/RegisterTrustedAgent.ps1 interactively. Consent to remember issuer password is required for hidden auto start.'}
  $agentJar=Join-Path $projectRoot 'card-agent/target/card-agent-0.3.0-SNAPSHOT.jar'
  $running=Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object {$_.CommandLine -and $_.CommandLine.Contains($agentJar) -and $_.CommandLine.Contains('--trusted') -and $_.CommandLine.Contains($expectedAgentUrl)}
  if(-not $running){
   $agent=Start-Owned (Get-Command java).Source @('-jar',('"'+$agentJar+'"'),'--trusted',$expectedAgentUrl) 'agent' $projectRoot
   $deadline=[DateTime]::UtcNow.AddSeconds(45);$authenticated=$false
   do{
    $agent.Refresh();if($agent.HasExited){throw 'Agent exited: inspect .tools/admin-system-agent-error.log. Missing/corrupt DPAPI or no saved issuer password requires interactive registration.'}
    $log=Get-Content -LiteralPath (Join-Path $projectRoot ".tools/$StateName-agent.log") -Raw -ErrorAction SilentlyContinue
    if($log -and $log.Contains('Agent authenticated.')){$authenticated=$true;break}
    Start-Sleep -Milliseconds 500
   }while([DateTime]::UtcNow -lt $deadline)
   if(-not $authenticated){throw 'Agent authentication timed out; inspect safe Agent logs. No card operations were retried.'}
  }
 }
 Save-Processes
 Write-Host "Backend ready: $env:BACKEND_URL | Admin Website: http://127.0.0.1:$WebPort"
 if($AutoStartAgent){Write-Host 'Trusted Agent started or already running. Online does not mean Card Ready; check Website > Card Agent.'}else{Write-Host 'First run: log in, then run scripts/RegisterTrustedAgent.ps1. Later runs: add -AutoStartAgent.'}
 Write-Host 'Stop only launcher-owned processes: scripts/StopAdminSystem.ps1. JavaFX and JAVACOS are unchanged.'
}catch{
 foreach($entry in $new){$process=Get-Process -Id $entry.id -ErrorAction SilentlyContinue;if($process -and $process.StartTime.ToUniversalTime().ToString('o') -eq $entry.started){Stop-Process -Id $entry.id}}
 foreach($entry in @($new.ToArray())){$null=$owned.Remove($entry)};Save-Processes
 throw
}finally{$startupLock.Dispose()}
