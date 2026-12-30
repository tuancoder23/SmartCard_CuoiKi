param([switch]$Build)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
if(Get-NetTCPConnection -State Listen -LocalPort 18769 -ErrorAction SilentlyContinue){throw 'Test UI port occupied; no process stopped'}
Push-Location $projectRoot
try{
 if(-not(Test-Path .tools/phase4-fixture.json)){throw 'StartStudentFixture.ps1 must run first'}
 if($Build){& mvn.cmd -o -f student-desktop/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests test-compile;if($LASTEXITCODE -ne 0){throw 'UI test compile failed'}}
 & mvn.cmd -o -f student-desktop/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath '-Dmdep.includeScope=test' "-Dmdep.outputFile=$projectRoot/.tools/phase4-ui-classpath.txt"
 if($LASTEXITCODE -ne 0){throw 'UI fixture classpath failed'}
 $fixtureClassPath="$projectRoot/student-desktop/target/test-classes;$projectRoot/student-desktop/target/classes;"+(Get-Content .tools/phase4-ui-classpath.txt -Raw).Trim()
 $env:PHASE4_UI_TEST='true'
 & java '-Dcom.licel.jcardsim.randomdata.secure=1' -cp $fixtureClassPath vn.edu.smartcard.student.StudentUiFixtureMain
 if($LASTEXITCODE -ne 0){throw 'UI fixture failed'}
}finally{Remove-Item Env:PHASE4_UI_TEST -ErrorAction SilentlyContinue;Pop-Location}
