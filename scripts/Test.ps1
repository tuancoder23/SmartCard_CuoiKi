param([switch]$Offline)
$ErrorActionPreference='Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $projectRoot
try {
    $mavenArgs=@('-B','-ntp',"-Dmaven.repo.local=$projectRoot/.tools/m2",'test')
    if($Offline) { $mavenArgs=@('-o')+$mavenArgs }
    & mvn.cmd @mavenArgs
    if($LASTEXITCODE -ne 0) { throw 'Host/jCardSim test suite failed' }
} finally { Pop-Location }
