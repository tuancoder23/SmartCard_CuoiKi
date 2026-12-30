param([ValidateSet('Plan','Inspect','Install','InstallPublic')][string]$Mode='Plan',[string]$Reader='JAVACOS Virtual Contact Reader 0',[string]$IssuerKeystore,[string]$IssuerAlias='issuer',[string]$PublicPointFile,[string]$PublicCertificate,[string]$GpConfigPath='E:\TheThongMinh\JavaCardKit\SDK\Tools\ChipPack\JAVACOS\config.ini',[switch]$LoadIfMissing)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
if(-not $IssuerKeystore){$IssuerKeystore=Join-Path $projectRoot '.tools/local-issuer/issuer.p12'}
if(-not $PublicPointFile){$PublicPointFile=Join-Path $projectRoot '.tools/local-issuer/public-point.txt'}
if(-not $PublicCertificate){$PublicCertificate=Join-Path $projectRoot '.tools/local-issuer/issuer-public.cer'}
$cap=Join-Path $projectRoot 'target/cap/vn/edu/smartcard/javacard/smartcard.cap'
$gp=Join-Path $projectRoot '.tools/gp-25.10.20.jar'
$hostClasses=Join-Path $projectRoot 'target/test-classes'
foreach($p in @($cap,$gp,$IssuerKeystore,$PublicPointFile,$PublicCertificate,(Join-Path $hostClasses 'vn/edu/smartcard/host/CardClient.class'))){if(-not(Test-Path -LiteralPath $p -PathType Leaf)){throw "Missing prerequisite: $p"}}
$classes=Join-Path $projectRoot '.tools/javacos-installer/classes'
New-Item -ItemType Directory -Path $classes -Force|Out-Null
$cp="$gp;$hostClasses"
& javac -encoding UTF-8 -cp $cp -d $classes (Join-Path $projectRoot 'tools/javacos/InstallJavacosApplet.java')
if($LASTEXITCODE -ne 0){throw 'Installer compile failed'}
$arguments=@('-Dorg.slf4j.simpleLogger.defaultLogLevel=off','-cp',"$classes;$cp",'vn.edu.smartcard.provisioning.InstallJavacosApplet','--mode',$Mode.ToLowerInvariant(),'--reader',$Reader,'--cap',$cap,'--keystore',$IssuerKeystore,'--alias',$IssuerAlias,'--point',$PublicPointFile,'--certificate',$PublicCertificate,'--gp-config',$GpConfigPath,'--load-if-missing',$LoadIfMissing.IsPresent.ToString().ToLowerInvariant())
Write-Host 'Existing issuer and GP configuration; no default GP key, DELETE, reset, INIT or PIN. Do not enable JVM/library debug logs.'
& java @arguments
if($LASTEXITCODE -ne 0){throw 'Installer failed at the phase printed above. No automatic retry.'}
