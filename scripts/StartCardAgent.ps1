[CmdletBinding(DefaultParameterSetName='Legacy')]
param([Parameter(Mandatory=$true,ParameterSetName='Legacy')][string]$IssuerKeystore,[Parameter(Mandatory=$true,ParameterSetName='Legacy')][string]$IssuerAlias,[string]$BackendUrl='http://127.0.0.1:8080',[switch]$Build,[Parameter(Mandatory=$true,ParameterSetName='Trusted')][switch]$Trusted)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
if($Trusted){
 Push-Location $projectRoot
 try{
  if($Build){& mvn.cmd -f card-agent/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests package;if($LASTEXITCODE -ne 0){throw 'Agent build failed'}}
  $trustedJar=Join-Path $projectRoot 'card-agent/target/card-agent-0.3.0-SNAPSHOT.jar'
  if(-not(Test-Path -LiteralPath $trustedJar)){throw 'Build the Agent first.'}
  $trustedEndpoint=$null
  if(-not [Uri]::TryCreate($BackendUrl,[UriKind]::Absolute,[ref]$trustedEndpoint) -or $trustedEndpoint.UserInfo -or $trustedEndpoint.Query -or $trustedEndpoint.Fragment -or $trustedEndpoint.AbsolutePath -ne '/' -or ($trustedEndpoint.Scheme -ne 'https' -and -not($trustedEndpoint.Scheme -eq 'http' -and $trustedEndpoint.Host -in @('127.0.0.1','localhost')))){throw 'BackendUrl must be HTTPS or explicit loopback HTTP without credentials/path/query/fragment.'}
  & java -jar $trustedJar --trusted ($trustedEndpoint.AbsoluteUri.TrimEnd('/')+'/api/v1/agent/')
  if($LASTEXITCODE -ne 0){throw 'Trusted Agent exited; inspect the safe error code above.'}
 }finally{Pop-Location}
 return
}
if(-not(Test-Path -LiteralPath $IssuerKeystore -PathType Leaf)){throw 'Existing Issuer PKCS12 is required. No key is generated.'}
$keyPath=(Resolve-Path -LiteralPath $IssuerKeystore).Path
$endpoint=$null
if(-not [Uri]::TryCreate($BackendUrl,[UriKind]::Absolute,[ref]$endpoint) -or $endpoint.UserInfo -or $endpoint.Query -or $endpoint.Fragment -or $endpoint.AbsolutePath -ne '/' -or ($endpoint.Scheme -ne 'https' -and -not($endpoint.Scheme -eq 'http' -and $endpoint.Host -in @('127.0.0.1','localhost')))){throw 'BackendUrl must be an HTTPS server base URL, or explicit loopback HTTP, without credentials/path/query/fragment.'}
$backendAgentUrl=$endpoint.AbsoluteUri.TrimEnd('/')+'/api/v1/agent/'
Push-Location $projectRoot
try{
 if($Build){& mvn.cmd -f card-agent/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests package;if($LASTEXITCODE -ne 0){throw 'Card Agent build failed'}}
 $jar=Join-Path $projectRoot 'card-agent/target/card-agent-0.3.0-SNAPSHOT.jar'
 if(-not(Test-Path -LiteralPath $jar)){throw 'Build the Agent first using -Build or TestCardAgent.ps1'}
 Write-Host "Agent Backend: $backendAgentUrl"
 Write-Host 'After the keystore prompt, create a NEW pairing code in Website > Card Agent and click Sao chep ma ghep doi.'
 Write-Host 'Paste the full 43-character code within 2 minutes. The 8-character Agent ID is NOT a pairing code. Ctrl+C stops Agent.'
 & java -jar $jar $backendAgentUrl $keyPath $IssuerAlias
 if($LASTEXITCODE -ne 0){throw 'Card Agent exited with an error'}
}finally{Pop-Location}
