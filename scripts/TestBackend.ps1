param([switch]$Offline)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
if(-not $env:DB_USERNAME -or -not $env:DB_PASSWORD){throw 'Set DB_USERNAME and DB_PASSWORD for a dedicated MySQL test schema first'}
$projectRoot=Split-Path -Parent $PSScriptRoot
$argsList=@('-f',(Join-Path $projectRoot 'backend/pom.xml'),'-B','-ntp',"-Dmaven.repo.local=$projectRoot/.tools/m2",'verify')
if($Offline){$argsList=@('-o')+$argsList}
& mvn.cmd @argsList
if($LASTEXITCODE -ne 0){throw 'Backend tests/build failed; see backend/target/surefire-reports'}
