param([Parameter(Mandatory=$true)][string]$IssuerKeystore,[Parameter(Mandatory=$true)][string]$IssuerAlias,[string]$BackendUrl='http://127.0.0.1:8080',[switch]$Build)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
if(-not(Test-Path -LiteralPath $IssuerKeystore -PathType Leaf)){throw 'Existing Issuer PKCS12 is required. No key is generated.'}
$keyPath=(Resolve-Path -LiteralPath $IssuerKeystore).Path
Push-Location $projectRoot
try{
 if($Build){& mvn.cmd -f card-agent/pom.xml -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests package;if($LASTEXITCODE -ne 0){throw 'Card Agent build failed'}}
 $jar=Join-Path $projectRoot 'card-agent/target/card-agent-0.3.0-SNAPSHOT.jar'
 if(-not(Test-Path -LiteralPath $jar)){throw 'Build the Agent first using -Build or TestCardAgent.ps1'}
 Write-Host 'Create a pairing code in Website > Card Agent. Enter it at the local prompt. Ctrl+C stops Agent.'
 & java -jar $jar "$($BackendUrl.TrimEnd('/'))/api/v1/agent/" $keyPath $IssuerAlias
 if($LASTEXITCODE -ne 0){throw 'Card Agent exited with an error'}
}finally{Pop-Location}
