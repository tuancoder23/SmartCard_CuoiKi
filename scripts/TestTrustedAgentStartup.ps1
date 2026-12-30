$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
$projectRoot=Split-Path -Parent $PSScriptRoot
$testUrl=$env:DB_TEST_URL
if(-not $testUrl){$testUrl='jdbc:mysql://127.0.0.1:8081/smartcard_equipment_management_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'}
if($testUrl -notmatch '^jdbc:mysql://127\.0\.0\.1:8081/[a-zA-Z0-9_]+_test(\?.*)?$'){throw 'Dedicated MySQL loopback:8081 _test schema required.'}
foreach($port in @(18083,13001)){if(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue){throw 'Test port occupied; no process stopped.'}}
$record=Join-Path $projectRoot '.tools/trusted-startup-test-processes.json'
if(Test-Path -LiteralPath $record){
 $previous=@(ConvertFrom-Json -InputObject (Get-Content -LiteralPath $record -Raw) | Where-Object {$_ -and $_.id})
 if($previous.Count){throw 'Existing test record found; inspect/stop that owned test run before retrying.'}
 Remove-Item -LiteralPath $record
}
$oldUrl=$env:SPRING_DATASOURCE_URL;$oldSchedule=$env:SCHEDULER_ENABLED;$oldLocal=$env:LOCALAPPDATA;$oldOptIn=$env:TRUSTED_AGENT_STARTUP_TEST;$started=$false
$fixtureClassPath="$projectRoot/backend/target/test-classes;$projectRoot/backend/target/classes;"+(Get-Content (Join-Path $projectRoot '.tools/phase4-backend-classpath.txt') -Raw).Trim()
function Fixture([string]$Action){
 & java -cp $fixtureClassPath vn.edu.smartcard.backend.TrustedAgentStartupFixture $Action 'http://127.0.0.1:18083/api/v1'
 if($LASTEXITCODE -ne 0){throw 'Synthetic Trusted Agent fixture failed; no card jobs were created.'}
}
try{
 $env:SPRING_DATASOURCE_URL=$testUrl;$env:SCHEDULER_ENABLED='false'
 $env:LOCALAPPDATA=Join-Path $projectRoot '.tools/trusted-startup-local';$env:TRUSTED_AGENT_STARTUP_TEST='true'
 & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'StartAdminSystem.ps1') -BackendPort 18083 -WebPort 13001 -Preview -StateName trusted-startup-test
 if($LASTEXITCODE -ne 0){throw 'First startup failed'}
 $started=$true;$before=ConvertFrom-Json -InputObject (Get-Content -LiteralPath $record -Raw)
 & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'StartAdminSystem.ps1') -BackendPort 18083 -WebPort 13001 -Preview -StateName trusted-startup-test
 if($LASTEXITCODE -ne 0){throw 'Repeated startup failed'}
 $after=ConvertFrom-Json -InputObject (Get-Content -LiteralPath $record -Raw)
 if(($before.id -join ',') -ne ($after.id -join ',') -or $after.Count -ne 2){throw 'Duplicate or replaced owned processes detected'}
 Fixture 'setup'
 & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'StartAdminSystem.ps1') -BackendPort 18083 -WebPort 13001 -Preview -StateName trusted-startup-test -AutoStartAgent
 if($LASTEXITCODE -ne 0){throw 'AutoStartAgent failed'}
 Fixture 'online'
 $withAgent=ConvertFrom-Json -InputObject (Get-Content -LiteralPath $record -Raw)
 if($withAgent.Count -ne 3){throw 'Expected exactly Backend, Website and Agent.'}
 foreach($entry in $before){if($withAgent.id -notcontains $entry.id){throw 'AutoStart replaced a pre-existing process.'}}
 & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'StartAdminSystem.ps1') -BackendPort 18083 -WebPort 13001 -Preview -StateName trusted-startup-test -AutoStartAgent
 if($LASTEXITCODE -ne 0){throw 'Repeated AutoStartAgent failed'}
 $repeated=ConvertFrom-Json -InputObject (Get-Content -LiteralPath $record -Raw)
 if(($withAgent.id -join ',') -ne ($repeated.id -join ',')){throw 'Repeated AutoStartAgent duplicated a process.'}
 & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'StopAdminSystem.ps1') -StateName trusted-startup-test
 if($LASTEXITCODE -ne 0){throw 'Stopping first test runtime failed'}
 $started=$false
 & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'StartAdminSystem.ps1') -BackendPort 18083 -WebPort 13001 -Preview -StateName trusted-startup-test -AutoStartAgent
 if($LASTEXITCODE -ne 0){throw 'Restart with saved DPAPI credential failed'}
 $started=$true;Fixture 'online'
 $restarted=ConvertFrom-Json -InputObject (Get-Content -LiteralPath $record -Raw)
 if($restarted.Count -ne 3 -or ($restarted | Where-Object module -eq 'backend').id -eq ($withAgent | Where-Object module -eq 'backend').id){throw 'Backend did not restart into a new owned process.'}
}finally{
 if($started){& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'StopAdminSystem.ps1') -StateName trusted-startup-test;if($LASTEXITCODE -ne 0){throw 'Owned process cleanup failed'}}
 $env:SPRING_DATASOURCE_URL=$oldUrl;$env:SCHEDULER_ENABLED=$oldSchedule;$env:LOCALAPPDATA=$oldLocal;$env:TRUSTED_AGENT_STARTUP_TEST=$oldOptIn
}
foreach($port in @(18083,13001)){if(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue){throw 'Test listener was not released'}}
Write-Host 'PASS: actual AutoStartAgent, DPAPI registration, repeat launch without duplication, Backend/Agent process restart without pairing, heartbeat and owned PID cleanup. Synthetic test issuer; JAVACOS NOT_RUN.'
