param([string]$Keystore,[string]$Alias='issuer')
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
$issuerDirectory=Join-Path $projectRoot '.tools/local-issuer'
if(-not $Keystore){$Keystore=Join-Path $issuerDirectory 'issuer.p12'}
$keytool=(Get-Command keytool.exe -ErrorAction Stop).Source
New-Item -ItemType Directory -Path $issuerDirectory -Force | Out-Null
$existing=Test-Path -LiteralPath $Keystore
if($existing){Write-Host 'Existing issuer will be read; its private key will not be replaced.'}else{New-Item -ItemType Directory -Path (Split-Path -Parent $Keystore) -Force | Out-Null;Write-Host 'Create a new P-256 issuer for a fresh Applet. Keep the keystore and its password for Card Agent.'}
$first=Read-Host 'Keystore password (at least 12 characters for a new key)' -AsSecureString
$firstPointer=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($first)
$secondPointer=[IntPtr]::Zero
$oldSecret=[Environment]::GetEnvironmentVariable('SMARTCARD_ISSUER_PASSWORD','Process')
try{
 $password=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($firstPointer)
 if(-not $existing){
  if($password.Length -lt 12){throw 'Use at least 12 characters for the new keystore password.'}
  $second=Read-Host 'Confirm keystore password' -AsSecureString
  $secondPointer=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($second)
  if($password -cne [Runtime.InteropServices.Marshal]::PtrToStringBSTR($secondPointer)){throw 'Passwords do not match. No key was created.'}
 }
 $env:SMARTCARD_ISSUER_PASSWORD=$password
 if(-not $existing){
  $previousPreference=$ErrorActionPreference;$ErrorActionPreference='Continue'
  try{& $keytool -genkeypair -alias $Alias -keyalg EC -groupname secp256r1 -dname 'CN=SmartCard Local Issuer' -validity 3650 -storetype PKCS12 -keystore $Keystore -storepass:env SMARTCARD_ISSUER_PASSWORD -keypass:env SMARTCARD_ISSUER_PASSWORD;$keyExit=$LASTEXITCODE}finally{$ErrorActionPreference=$previousPreference}
  if($keyExit -ne 0){throw 'Issuer generation failed. Existing keys were not replaced.'}
 }
 $certificatePath=Join-Path $issuerDirectory 'issuer-public.cer'
 $previousPreference=$ErrorActionPreference;$ErrorActionPreference='Continue'
 try{& $keytool -exportcert -alias $Alias -keystore $Keystore -storepass:env SMARTCARD_ISSUER_PASSWORD -file $certificatePath;$keyExit=$LASTEXITCODE}finally{$ErrorActionPreference=$previousPreference}
 if($keyExit -ne 0){throw 'Could not read the certificate. Check the keystore password and alias.'}
 $certificate=[Security.Cryptography.X509Certificates.X509Certificate2]::new($certificatePath)
 try{
  $point=$certificate.PublicKey.EncodedKeyValue.RawData
  $curve=([BitConverter]::ToString($certificate.PublicKey.EncodedParameters.RawData)).Replace('-','')
  if($certificate.PublicKey.Oid.Value -ne '1.2.840.10045.2.1' -or $curve -ne '06082A8648CE3D030107' -or $point.Length -ne 65 -or $point[0] -ne 4){throw 'The issuer certificate must use secp256r1 / P-256.'}
  $pointPath=Join-Path $issuerDirectory 'public-point.txt'
  [IO.File]::WriteAllText($pointPath,([BitConverter]::ToString($point)).Replace('-',''),[Text.Encoding]::ASCII)
 }finally{$certificate.Dispose()}
 & (Join-Path $PSScriptRoot 'SetJcideIssuer.ps1') -PublicPointFile $pointPath
 Write-Output "Issuer keystore: $Keystore"
 Write-Output "Issuer alias: $Alias"
 Write-Output "Public INSTALL parameter: $pointPath"
 Write-Output 'READY. Use this same keystore and alias with Card Agent. No PIN or private key was exported.'
}finally{
 [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($firstPointer)
 if($secondPointer -ne [IntPtr]::Zero){[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($secondPointer)}
 if($null -eq $oldSecret){Remove-Item Env:SMARTCARD_ISSUER_PASSWORD -ErrorAction SilentlyContinue}else{$env:SMARTCARD_ISSUER_PASSWORD=$oldSecret}
 $password=$null;$first=$null;$second=$null
}
