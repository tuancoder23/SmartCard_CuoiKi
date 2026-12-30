param([string]$IssuerKeystore='.tools/local-issuer/issuer.p12',[string]$IssuerAlias='issuer',[string]$BackendUrl='http://127.0.0.1:8080',[switch]$Build)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
Push-Location $projectRoot
try{
 if(-not(Test-Path -LiteralPath $IssuerKeystore -PathType Leaf)){throw 'Existing issuer keystore required. No issuer key will be generated.'}
 $endpoint=$null
 if(-not [Uri]::TryCreate($BackendUrl,[UriKind]::Absolute,[ref]$endpoint) -or $endpoint.UserInfo -or $endpoint.Query -or $endpoint.Fragment -or $endpoint.AbsolutePath -ne '/' -or ($endpoint.Scheme -ne 'https' -and -not($endpoint.Scheme -eq 'http' -and $endpoint.Host -in @('127.0.0.1','localhost')))){throw 'Use HTTPS or explicit loopback HTTP Backend base URL.'}
 if($Build){& mvn.cmd -f card-agent/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests package;if($LASTEXITCODE -ne 0){throw 'Agent build failed'}}
 $jar=Join-Path $projectRoot 'card-agent/target/card-agent-0.3.0-SNAPSHOT.jar'
 if(-not(Test-Path -LiteralPath $jar)){throw 'Build Card Agent before registration.'}
 Write-Host 'Keep Admin logged in. Password and pairing code are entered privately in this terminal.'
 Write-Host 'Issuer password is remembered ONLY when you explicitly type YES at the consent prompt.'
 & java -jar $jar --register ($endpoint.AbsoluteUri.TrimEnd('/')+'/api/v1/agent/') (Resolve-Path -LiteralPath $IssuerKeystore).Path $IssuerAlias
 if($LASTEXITCODE -ne 0){throw 'Trusted Agent registration failed; inspect the safe error code above.'}
}finally{Pop-Location}
