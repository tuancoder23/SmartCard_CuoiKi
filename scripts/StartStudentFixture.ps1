param([switch]$Build)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
$projectRoot=Split-Path -Parent $PSScriptRoot
foreach($port in @(18080,18768)){if(Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue){throw "Test port $port is occupied; no process was stopped"}}
if(-not $env:DB_USERNAME -or -not $env:DB_PASSWORD){throw 'Dedicated MySQL _test credentials are required'}
Push-Location $projectRoot
try{
 if($Build){& mvn.cmd -f backend/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests test-compile;if($LASTEXITCODE -ne 0){throw 'Fixture compile failed'}}
 & mvn.cmd -o -f backend/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath '-Dmdep.includeScope=test' "-Dmdep.outputFile=$projectRoot/.tools/phase4-backend-classpath.txt"
 if($LASTEXITCODE -ne 0){throw 'Fixture classpath failed'}
 $fixtureClassPath="$projectRoot/backend/target/test-classes;$projectRoot/backend/target/classes;"+(Get-Content "$projectRoot/.tools/phase4-backend-classpath.txt" -Raw).Trim()
 $env:PHASE4_SYSTEM_TEST='true'
 & java '-Dcom.licel.jcardsim.randomdata.secure=1' -cp $fixtureClassPath vn.edu.smartcard.backend.StudentSystemFixture
 if($LASTEXITCODE -ne 0){throw 'Student fixture failed'}
}finally{Remove-Item Env:PHASE4_SYSTEM_TEST -ErrorAction SilentlyContinue;Pop-Location}
