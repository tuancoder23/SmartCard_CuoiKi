param([string]$OutputDirectory)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$source=Join-Path $projectRoot 'smartcard-applet/src/main/java/vn/edu/smartcard'
$jcideRoot=if($OutputDirectory){[IO.Path]::GetFullPath((Join-Path $projectRoot $OutputDirectory))}else{Join-Path $projectRoot '.tools/jcide/EquipmentCard'}
if(-not $jcideRoot.StartsWith($projectRoot+[IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)){throw 'Generated project must stay inside the workspace.'}
$sourceTarget=Join-Path $jcideRoot 'src/vn/edu/smartcard'
$sdk='E:/TheThongMinh/JavaCardKit/SDK/Tools/ChipPack/JAVACOS/lib/java_card_kit/3_0_4'
$jdk8='C:/Program Files/Eclipse Adoptium/jdk-8.0.492.9-hotspot'
foreach($required in @($source,(Join-Path $sdk 'lib/api_classic.jar'),(Join-Path $jdk8 'bin/javac.exe'))){if(-not(Test-Path -LiteralPath $required)){throw "Missing prerequisite: $required"}}
New-Item -ItemType Directory -Path $sourceTarget,(Join-Path $jcideRoot 'bin') -Force | Out-Null
Get-ChildItem -LiteralPath $source -Filter '*.java' -File | ForEach-Object {Copy-Item -LiteralPath $_.FullName -Destination $sourceTarget -Force}
$pointFile=Join-Path $projectRoot '.tools/local-issuer/public-point.txt'
$parameter=''
if(Test-Path -LiteralPath $pointFile){$parameter=([IO.File]::ReadAllText($pointFile)).Trim();if($parameter -notmatch '^04[0-9A-Fa-f]{128}$'){throw 'Issuer public point must be 65-byte uncompressed P-256.'}}
$classIndex=-2
$classEntries=@(Get-ChildItem -LiteralPath $source -Filter '*.java' -File | Where-Object {$_.BaseName -ne 'EquipmentCard'} | Sort-Object Name | ForEach-Object {'<CLASS name="'+$_.BaseName+'" index="'+($classIndex--)+'"/>'}) -join "`n"
$projectXml=@"
<JavaCardProject name="EquipmentCard" version="2">
<USER location="src/">
<PKG name="vn.edu.smartcard" aid="F0 45 51 55 49 50 01" major="1" minor="0">
<APPLET aid="F0 45 51 55 49 50 01 01" instanceaid="F0 45 51 55 49 50 01 01" parameter="$parameter" authority="" privileges="" index="-1" name="EquipmentCard"/>
$classEntries
</PKG>
<Libs/>
</USER>
</JavaCardProject>
"@
$jdkXml=@"
<Local_Env_Config><Javac_Option>
<ClassPaths><item>$sdk/lib/api_classic.jar</item></ClassPaths>
<localJavaHomePath>$jdk8</localJavaHomePath>
<_Source>1.7</_Source><_Target>1.7</_Target><_Encoding>UTF-8</_Encoding>
<_InheritClassPath>1</_InheritClassPath><_GenAllDegugInfo>1</_GenAllDegugInfo>
</Javac_Option></Local_Env_Config>
"@
$sdkXml=@"
<Local_Env_Config><JCKit_Option>
<ClassPaths/>
<localJcHomePath>$sdk</localJcHomePath>
<_OutPutRootDir>$jcideRoot/bin</_OutPutRootDir>
<OutType>EXP JCA CAP</OutType><_InheritClassPath>1</_InheritClassPath>
<_verbos>0</_verbos><_nowarn>0</_nowarn><_debug>1</_debug><_nobanner>0</_nobanner><_noverify>0</_noverify><_mask>0</_mask>
</JCKit_Option></Local_Env_Config>
"@
$utf8=[Text.UTF8Encoding]::new($false)
[IO.File]::WriteAllText((Join-Path $jcideRoot 'EquipmentCard.jcproj'),$projectXml,$utf8)
[IO.File]::WriteAllText((Join-Path $jcideRoot 'LocalJavahomeProperty.xml'),$jdkXml,$utf8)
[IO.File]::WriteAllText((Join-Path $jcideRoot 'LocalJChomeProperty.xml'),$sdkXml,$utf8)
$notes=@'
Generated JCIDE workspace snapshot; canonical source is smartcard-applet/src/main/java/vn/edu/smartcard.
Re-running PrepareJcideProject.ps1 replaces this generated snapshot. Make permanent changes in canonical source.
The project metadata follows the installed JCIDE sample project format. JCIDE GUI Build/Run on JAVACOS is not yet validated.
The verified Java Card 3.0.4 CAP build remains scripts/BuildCap.ps1, output target/cap/vn/edu/smartcard/javacard/smartcard.cap.
An issuer public point (65 bytes, uncompressed P-256) is REQUIRED for INSTALL. Empty parameters deliberately cannot install this Applet.
No issuer private key or PIN is included in this project. No JavaFX/Backend/Card Agent source is compiled into the CAP.
'@
[IO.File]::WriteAllText((Join-Path $jcideRoot 'README.txt'),$notes,$utf8)
[xml]$validation=$projectXml
Write-Output "JCIDE project: $jcideRoot/EquipmentCard.jcproj"
Write-Output "Applet source snapshot: $sourceTarget/EquipmentCard.java"
Write-Output 'Source files: 7. Package AID: F0455155495001. Applet AID: F045515549500101.'
if(-not $parameter){Write-Warning 'INSTALL parameters are empty. Build is possible; do not Run/INSTALL until the issuer public point is configured.'}
