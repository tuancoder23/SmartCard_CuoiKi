param()
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
foreach($name in @('java','mvn.cmd','node','npm.cmd')){
 $command=Get-Command $name -ErrorAction SilentlyContinue
 if($command){Write-Host "$name : $($command.Source)"}else{Write-Warning "$name missing"}
}
foreach($port in @(8081,8080,3000)){
 $listener=Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue
 Write-Host "Port $port listening: $([bool]$listener)"
}
Write-Host 'Use MySQL8 on 8081. Port 3306 is not the project test database.'
foreach($path in @('.tools/local-issuer/issuer.p12','.tools/local-issuer/public-point.txt','target/cap/vn/edu/smartcard/javacard/smartcard.cap')){
 $full=Join-Path $projectRoot $path
 Write-Host "$path exists: $(Test-Path -LiteralPath $full)"
 if($path.EndsWith('.cap') -and (Test-Path $full)){Write-Host "CAP SHA256: $((Get-FileHash -LiteralPath $full -Algorithm SHA256).Hash)"}
}
try{$null=Invoke-WebRequest 'http://127.0.0.1:8080/api/v1/auth/me' -UseBasicParsing -TimeoutSec 3;Write-Warning 'Unexpected anonymous auth/me success'}catch{if($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq 401){Write-Host 'Backend authentication health: PASS (401 expected)'}else{Write-Host 'Backend authentication health: NOT_READY'}}
Write-Host 'No process, database, key or card was changed. Pairing requires an authenticated Admin and live Agent heartbeat.'
