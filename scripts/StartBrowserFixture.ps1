param([switch]$Build)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
$projectRoot=Split-Path -Parent $PSScriptRoot
foreach($port in @(18080,18766)){if(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue){throw "Test port $port is occupied; no process was stopped"}}
if(-not $env:DB_USERNAME -or -not $env:DB_PASSWORD){throw 'DB_USERNAME and DB_PASSWORD are required for the dedicated _test schema'}
Push-Location $projectRoot
try{
 if($Build){& mvn.cmd -f backend/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests test-compile;if($LASTEXITCODE -ne 0){throw 'Fixture compile failed'}}
 & mvn.cmd -f backend/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath '-Dmdep.includeScope=test' "-Dmdep.outputFile=$projectRoot/.tools/browser-classpath.txt"
 if($LASTEXITCODE -ne 0){throw 'Could not resolve test classpath'}
 $fixtureClassPath="$projectRoot/backend/target/test-classes;$projectRoot/backend/target/classes;"+(Get-Content -LiteralPath "$projectRoot/.tools/browser-classpath.txt" -Raw).Trim()
 $env:PHASE3_BROWSER_TEST='true'
 & java '-Dcom.licel.jcardsim.randomdata.secure=1' -cp $fixtureClassPath vn.edu.smartcard.backend.BrowserFixture
 if($LASTEXITCODE -ne 0){throw 'Browser fixture failed'}
}finally{Remove-Item Env:PHASE3_BROWSER_TEST -ErrorAction SilentlyContinue;Pop-Location}
