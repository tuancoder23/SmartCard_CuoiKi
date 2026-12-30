param()
$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
$classes=Join-Path $root '.tools/javacos-installer/classes'
$cp=(Join-Path $root '.tools/gp-25.10.20.jar')+';'+(Join-Path $root 'target/test-classes')
New-Item -ItemType Directory -Path $classes -Force|Out-Null
& javac -encoding UTF-8 -cp $cp -d $classes (Join-Path $root 'tools/javacos/InstallJavacosApplet.java') (Join-Path $root 'tools/javacos/InstallJavacosAppletTest.java')
if($LASTEXITCODE -ne 0){throw 'Installer contract compile failed'}
& java '-Dorg.slf4j.simpleLogger.defaultLogLevel=off' -cp "$classes;$cp" vn.edu.smartcard.provisioning.InstallJavacosAppletTest $root
if($LASTEXITCODE -ne 0){throw 'Installer offline contract checks failed'}
