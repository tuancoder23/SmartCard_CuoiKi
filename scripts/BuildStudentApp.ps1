param([switch]$Offline,[switch]$Package)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$arguments=@('-f',"$projectRoot/student-desktop/pom.xml",'-B','-ntp',"-Dmaven.repo.local=$projectRoot/.tools/m2",'-Dmaven.test.skip=true','package')
if($Offline){$arguments=@('-o')+$arguments}
& mvn.cmd @arguments
if($LASTEXITCODE -ne 0){throw 'Student package failed'}
$jarPath=Join-Path $projectRoot 'student-desktop/target/student-desktop-0.4.0-SNAPSHOT.jar'
$artifact=@{jar=$jarPath;jarSha256=(Get-FileHash -LiteralPath $jarPath -Algorithm SHA256).Hash}
if($Package){
 foreach($tool in @('jlink','jpackage')){if(-not(Get-Command $tool -ErrorAction SilentlyContinue)){throw "$tool requires a full JDK21 on PATH"}}
 $stamp=Get-Date -Format 'yyyyMMdd-HHmmss-fff'
 $stagePath=Join-Path $projectRoot "student-desktop/target/staging-$stamp"
 $runtimePath=Join-Path $projectRoot "student-desktop/target/runtime-$stamp"
 $packagePath=Join-Path $projectRoot "student-desktop/target/package-$stamp"
 New-Item -ItemType Directory -Path $stagePath -Force | Out-Null
 Copy-Item -LiteralPath $jarPath -Destination $stagePath
 Copy-Item -LiteralPath (Join-Path $projectRoot 'student-desktop/target/lib') -Destination $stagePath -Recurse
 & jlink --add-modules java.se,java.smartcardio,jdk.crypto.ec,jdk.unsupported --strip-debug --no-header-files --no-man-pages --output $runtimePath
 if($LASTEXITCODE -ne 0){throw 'JDK runtime image failed'}
 & jpackage --type app-image --input $stagePath --dest $packagePath --name SmartCardStudent --main-jar (Split-Path $jarPath -Leaf) --main-class vn.edu.smartcard.student.app.StudentLauncher --app-version 0.4.0 --vendor 'Smart Card Project' --runtime-image $runtimePath
 if($LASTEXITCODE -ne 0){throw 'jpackage app-image failed'}
 $executablePath=Join-Path $packagePath 'SmartCardStudent/SmartCardStudent.exe'
 $artifact.appImage=$executablePath;$artifact.exeSha256=(Get-FileHash -LiteralPath $executablePath -Algorithm SHA256).Hash
}
New-Item -ItemType Directory -Path (Join-Path $projectRoot '.tools') -Force | Out-Null
$artifact | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $projectRoot '.tools/student-build.json') -Encoding UTF8
Write-Output "Student JAR: $jarPath"
if($Package){Write-Output "Student app-image: $executablePath"}
