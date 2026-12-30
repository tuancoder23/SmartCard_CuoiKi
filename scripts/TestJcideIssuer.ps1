param()
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$fixture=Join-Path $projectRoot ('.tools/install-debug/config-'+[Guid]::NewGuid().ToString('N'))
$cache=Join-Path $fixture '.jcideslndata/EquipmentCard/BuildAndDebugConfigItem'
New-Item -ItemType Directory -Path $cache -Force|Out-Null
$xml='<JavaCardProject name="EquipmentCard"><USER><PKG aid="F0455155495001"><APPLET name="EquipmentCard" parameter="" aid="F045515549500101" custom="keep"/></PKG></USER></JavaCardProject>'
$paths=@((Join-Path $fixture 'EquipmentCard.jcproj'),(Join-Path $cache 'EquipmentCard.examplehash'))
foreach($p in $paths){[IO.File]::WriteAllText($p,$xml,[Text.UTF8Encoding]::new($false))}
& (Join-Path $PSScriptRoot 'SetJcideIssuer.ps1') -ProjectDirectory $fixture -PublicPointFile (Join-Path $projectRoot '.tools/local-issuer/public-point.txt')
foreach($p in $paths){[xml]$actual=[IO.File]::ReadAllText($p);$a=$actual.SelectSingleNode('//APPLET');if($a.parameter.Length -ne 130){throw 'Project/cache install parameters not synchronized'};if($a.custom -ne 'keep'){throw 'Unrelated project metadata changed'}}
Write-Output 'PASS: project and cached debug project both preserve issuer parameters and unrelated metadata'
