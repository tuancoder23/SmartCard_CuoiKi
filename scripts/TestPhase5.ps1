param([ValidateRange(1024,65535)][int]$WebPort=3000,[switch]$Preview)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
$projectRoot=Split-Path -Parent $PSScriptRoot
foreach($port in @(18080,18766,18768,18769,$WebPort)){if(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue){throw "Test port $port occupied. No process was stopped."}}
if($env:DB_TEST_URL -and $env:DB_TEST_URL -notmatch '^jdbc:mysql://127\.0\.0\.1:8081/[a-zA-Z0-9_]+_test(\?.*)?$'){throw 'Dedicated MySQL8 loopback:8081 _test URL required'}
if(-not $env:DB_USERNAME -or -not $env:DB_PASSWORD){throw 'Configure test database credentials privately first'}
if($Preview -and -not(Test-Path (Join-Path $projectRoot 'admin-web/dist/index.html'))){throw 'Build Admin first with scripts/TestAdminWeb.ps1 before using -Preview'}
$owned=[Collections.Generic.List[object]]::new()
function Start-Owned([string]$Program,[string[]]$Arguments,[string]$Name){
 $p=Start-Process -FilePath $Program -ArgumentList $Arguments -WorkingDirectory $projectRoot -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $projectRoot ".tools/phase5-$Name.log") -RedirectStandardError (Join-Path $projectRoot ".tools/phase5-$Name-error.log")
 $entry=[pscustomobject]@{Process=$p;Started=$p.StartTime.ToUniversalTime().ToString('o');Name=$Name}
 $owned.Add($entry)
 return $entry
}
function Stop-Owned($Entry){
 $p=Get-Process -Id $Entry.Process.Id -ErrorAction SilentlyContinue
 if($p -and $p.StartTime.ToUniversalTime().ToString('o') -eq $Entry.Started){Stop-Process -Id $p.Id -ErrorAction Stop; $p.WaitForExit(10000)|Out-Null}
}
function Wait-Port([int]$Port,$Entry){
 for($i=0;$i -lt 90;$i++){
  if($Entry.Process.HasExited){throw "Owned $($Entry.Name) exited; inspect its phase5 log"}
  if(Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue){return}
  Start-Sleep -Milliseconds 500
 }
 throw "Port $Port did not become ready"
}
$java=(Get-Command java).Source
$node=(Get-Command node).Source
$backendCp="$projectRoot/backend/target/test-classes;$projectRoot/backend/target/classes;"+(Get-Content (Join-Path $projectRoot '.tools/phase4-backend-classpath.txt') -Raw).Trim()
$uiCp="$projectRoot/student-desktop/target/test-classes;$projectRoot/student-desktop/target/classes;"+(Get-Content (Join-Path $projectRoot '.tools/phase4-ui-classpath.txt') -Raw).Trim()
$oldBackend=$env:BACKEND_URL;$oldPhase3=$env:PHASE3_BROWSER_TEST;$oldPhase4=$env:PHASE4_SYSTEM_TEST;$oldUi=$env:PHASE4_UI_TEST;$oldWebUrl=$env:PHASE5_WEB_URL
try{
 $env:BACKEND_URL='http://127.0.0.1:18080'
 $env:PHASE5_WEB_URL="http://127.0.0.1:$WebPort"
 $webArguments=@(('"'+(Join-Path $projectRoot 'admin-web/node_modules/vite/bin/vite.js')+'"'))
 if($Preview){$webArguments+=@('preview')}
 $webArguments+=@(('"'+(Join-Path $projectRoot 'admin-web')+'"'),'--host','127.0.0.1','--port',"$WebPort",'--strictPort')
 $web=Start-Owned $node $webArguments 'e2e-web'
 Wait-Port $WebPort $web
 $env:PHASE3_BROWSER_TEST='true'
 $phase3=Start-Owned $java @('-Dcom.licel.jcardsim.randomdata.secure=1','-cp',('"'+$backendCp+'"'),'vn.edu.smartcard.backend.BrowserFixture') 'browser-fixture'
 Wait-Port 18080 $phase3;Wait-Port 18766 $phase3
 Push-Location (Join-Path $projectRoot 'admin-web')
 try{& npx.cmd playwright test --config=playwright.config.ts;if($LASTEXITCODE -ne 0){throw 'Phase3 browser E2E failed'}}finally{Pop-Location}
 Stop-Owned $phase3
 $env:PHASE3_BROWSER_TEST=$oldPhase3
 $env:PHASE4_SYSTEM_TEST='true'
 $phase4=Start-Owned $java @('-Dcom.licel.jcardsim.randomdata.secure=1','-cp',('"'+$backendCp+'"'),'vn.edu.smartcard.backend.StudentSystemFixture') 'system-fixture'
 Wait-Port 18080 $phase4;Wait-Port 18768 $phase4
 $env:PHASE4_UI_TEST='true'
 $ui=Start-Owned $java @('-Dcom.licel.jcardsim.randomdata.secure=1','-cp',('"'+$uiCp+'"'),'vn.edu.smartcard.student.StudentUiFixtureMain') 'javafx-fixture'
 Wait-Port 18769 $ui
 & (Join-Path $PSScriptRoot 'TestFullSystem.ps1') -WebPort $WebPort
 if($LASTEXITCODE -ne 0){throw 'Full system E2E failed'}
 Write-Host 'PASS: Phase3 browser + real JavaFX/shared-jCardSim E2E on test schema. JAVACOS NOT_RUN by this script.'
}finally{
 for($i=$owned.Count-1;$i -ge 0;$i--){Stop-Owned $owned[$i]}
 $env:BACKEND_URL=$oldBackend;$env:PHASE3_BROWSER_TEST=$oldPhase3;$env:PHASE4_SYSTEM_TEST=$oldPhase4;$env:PHASE4_UI_TEST=$oldUi;$env:PHASE5_WEB_URL=$oldWebUrl
}
