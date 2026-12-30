param([string]$PublicPointFile,[string]$ProjectDirectory,[switch]$DryRun)
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
if(-not $PublicPointFile){$PublicPointFile=Join-Path $projectRoot '.tools/local-issuer/public-point.txt'}
if(-not(Test-Path -LiteralPath $PublicPointFile)){throw 'Issuer public point is missing. Run scripts/InitializeIssuer.ps1 first.'}
$point=([IO.File]::ReadAllText((Resolve-Path -LiteralPath $PublicPointFile).Path)).Trim().ToUpperInvariant()
if($point -notmatch '^04[0-9A-F]{128}$'){throw 'INSTALL requires exactly 65 bytes: uncompressed P-256 public point starting with 04.'}
$jcideRoot=if($ProjectDirectory){[IO.Path]::GetFullPath($ProjectDirectory)}else{Join-Path $projectRoot '.tools/jcide/EquipmentCard'}
if(-not $jcideRoot.StartsWith($projectRoot+[IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)){throw 'JCIDE project directory must stay inside this workspace.'}
$files=@(Get-ChildItem -LiteralPath $jcideRoot -Recurse -File | Where-Object {$_.Extension -eq '.jcproj' -or $_.Name -eq 'debugConfig.xml' -or ($_.Directory.Name -eq 'BuildAndDebugConfigItem' -and $_.Extension -ne '.bak')})
if($files.Count -eq 0){throw 'JCIDE project not found. Run scripts/PrepareJcideProject.ps1 first.'}
$updated=0
foreach($file in $files){
 [xml]$project=[IO.File]::ReadAllText($file.FullName)
 $applet=$project.SelectSingleNode('/JavaCardProject/USER/PKG/APPLET[@name="EquipmentCard"]')
 if($null -eq $applet){continue}
 if($DryRun){Write-Output "Would update $($file.FullName) (application data 65 bytes)";$updated++;continue}
 $backup=$file.FullName+'.before-issuer.'+[DateTime]::UtcNow.ToString('yyyyMMddHHmmssfff')+'.bak'
 Copy-Item -LiteralPath $file.FullName -Destination $backup
 $applet.SetAttribute('parameter',$point)
 $settings=[Xml.XmlWriterSettings]::new();$settings.Indent=$true;$settings.Encoding=[Text.UTF8Encoding]::new($false)
 $writer=[Xml.XmlWriter]::Create($file.FullName,$settings)
 try{$project.Save($writer)}finally{$writer.Dispose()}
 [xml]$verified=[IO.File]::ReadAllText($file.FullName)
 if($verified.SelectSingleNode('/JavaCardProject/USER/PKG/APPLET[@name="EquipmentCard"]').GetAttribute('parameter') -cne $point){throw 'JCIDE parameter verification failed.'}
 $updated++
}
if($updated -eq 0){throw 'No EquipmentCard Applet entry was found.'}
Write-Output "Matched $updated JCIDE config file(s). INSTALL application parameter: 65 bytes. DryRun=$DryRun"
Write-Output 'Close/save the project before updating files so JCIDE does not write stale in-memory settings back. Reload the project without resetting the simulator. This does not prove the separate GlobalPlatform Manager Install button reads project parameters; use the authenticated installer for that path.'
