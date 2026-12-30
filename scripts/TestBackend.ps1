param([switch]$Offline)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
if($env:DB_TEST_URL -and $env:DB_TEST_URL -notmatch '^jdbc:mysql://127\.0\.0\.1:8081/[a-zA-Z0-9_]+_test(\?.*)?$'){throw 'DB_TEST_URL must use MySQL8 loopback:8081 and a dedicated _test schema. No tests were started.'}
if(-not $env:DB_USERNAME -or -not $env:DB_PASSWORD){throw 'Set DB_USERNAME and DB_PASSWORD for a dedicated MySQL test schema first'}
$projectRoot=Split-Path -Parent $PSScriptRoot
$argsList=@('-f',(Join-Path $projectRoot 'backend/pom.xml'),'-B','-ntp',"-Dmaven.repo.local=$projectRoot/.tools/m2",'verify')
if($Offline){$argsList=@('-o')+$argsList}
& mvn.cmd @argsList
if($LASTEXITCODE -ne 0){throw 'Backend tests/build failed; see backend/target/surefire-reports'}
