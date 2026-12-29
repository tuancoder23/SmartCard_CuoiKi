$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
& node (Join-Path $projectRoot 'scripts/WritePhase3Report.mjs')
if($LASTEXITCODE -ne 0){throw 'Phase3 evidence is incomplete or contains failing tests'}
