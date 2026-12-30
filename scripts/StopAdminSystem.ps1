param([ValidatePattern('^[a-zA-Z0-9-]{1,40}$')][string]$StateName='admin-system')
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$record=Join-Path $projectRoot ".tools/$StateName-processes.json"
if(-not(Test-Path -LiteralPath $record)){Write-Host 'No process record exists.';return}
$ownedProcesses=ConvertFrom-Json -InputObject (Get-Content -LiteralPath $record -Raw)
foreach($entry in $ownedProcesses){
 $process=Get-Process -Id $entry.id -ErrorAction SilentlyContinue
 if(-not $process){continue}
 if($process.StartTime.ToUniversalTime().ToString('o') -ne $entry.started){Write-Warning 'PID was reused; process was not stopped.';continue}
 $command=(Get-CimInstance Win32_Process -Filter "ProcessId=$($entry.id)").CommandLine
 if(-not $command -or $command.IndexOf($projectRoot,[StringComparison]::OrdinalIgnoreCase) -lt 0){Write-Warning 'Process does not match this workspace; process was not stopped.';continue}
 if($entry.module -notin @('backend','web','agent')){continue}
 Stop-Process -Id $entry.id
}
Remove-Item -LiteralPath $record
Write-Host 'Stopped matching project processes only. MySQL was not changed.'
