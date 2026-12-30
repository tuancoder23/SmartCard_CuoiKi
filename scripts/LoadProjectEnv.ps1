$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$envFile=Join-Path $projectRoot '.env'
if(Test-Path -LiteralPath $envFile){
    foreach($line in Get-Content -LiteralPath $envFile -Encoding UTF8){
        if($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=(.*)$'){
            $key=$Matches[1];$value=$Matches[2].Trim()
            if($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))){$value=$value.Substring(1,$value.Length-2)}
            # Explicit process configuration wins, particularly a dedicated test schema.
            if($value.Length -gt 0 -and [string]::IsNullOrEmpty([Environment]::GetEnvironmentVariable($key,'Process'))){[Environment]::SetEnvironmentVariable($key,$value,'Process')}
        }
    }
}
