param([switch]$Offline)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$arguments=@('-f',"$projectRoot/student-desktop/pom.xml",'-B','-ntp',"-Dmaven.repo.local=$projectRoot/.tools/m2",'verify')
if($Offline){$arguments=@('-o')+$arguments}
& mvn.cmd @arguments
if($LASTEXITCODE -ne 0){throw 'Student tests failed; inspect student-desktop/target/surefire-reports'}
