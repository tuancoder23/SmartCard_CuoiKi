param([string]$Reader='JAVACOS Virtual Contact Reader 0',[switch]$Inspect,[switch]$Registry)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$classes=Join-Path $projectRoot 'target/test-classes'
if(-not(Test-Path (Join-Path $classes 'vn/edu/smartcard/host/CardDiagnostics.class'))){throw 'Compile host first: mvn.cmd -o "-Dmaven.repo.local=.tools/m2" -DskipTests test-compile'}
$arguments=@('-cp',$classes,'vn.edu.smartcard.host.CardDiagnostics')
if($Inspect){$arguments+=@('--status',$Reader);Write-Host 'SELECT clears the current Applet authentication. Close JavaFX/Debug Shell and wait for Agent jobs to finish first.'}
& java @arguments
if($LASTEXITCODE -ne 0){throw 'Reader/status check failed. No INIT/VERIFY/INSTALL/DELETE was sent.'}
if($Registry){
 $gp=Join-Path $projectRoot '.tools/gp-25.10.20.jar'
 if(-not(Test-Path $gp)){throw 'GlobalPlatformPro is missing. No provider or keys were substituted.'}
 & java -jar $gp -r $Reader --list
 if($LASTEXITCODE -ne 0){throw 'Registry unavailable. Check card presence and approved GP authentication; do not infer duplicate package from this result.'}
}
