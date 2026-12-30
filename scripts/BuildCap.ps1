param(
    [string]$SdkHome = $env:JC304_HOME,
    [string]$ToolsHome = $env:JC_TOOLS_HOME,
    [string]$Jdk8Home = $env:JDK8_HOME,
    [switch]$DebugMetadata
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
if (-not $SdkHome) { $SdkHome = 'E:/TheThongMinh/JavaCardKit/SDK/Tools/ChipPack/JAVACOS/lib/java_card_kit/3_0_4' }
if (-not $ToolsHome) { $ToolsHome = 'E:/Smart_Card/Smart_Card/java_card_devkit_tools' }
if (-not $Jdk8Home) { $Jdk8Home = 'C:/Program Files/Eclipse Adoptium/jdk-8.0.492.9-hotspot' }
$api = Join-Path $SdkHome 'lib/api_classic.jar'
$compiler = Join-Path $Jdk8Home 'bin/javac.exe'
foreach ($required in @($api, $compiler, (Join-Path $ToolsHome 'lib/tools.jar'))) {
    if (-not (Test-Path -LiteralPath $required)) { throw "Missing required tool: $required" }
}
$classes = Join-Path $projectRoot $(if($DebugMetadata){'target/card-classes-debug'}else{'target/card-classes'})
$capRoot = Join-Path $projectRoot $(if($DebugMetadata){'target/cap-debug'}else{'target/cap'})
New-Item -ItemType Directory -Force -Path $classes, $capRoot | Out-Null
$cap = Join-Path $capRoot 'vn/edu/smartcard/javacard/smartcard.cap'
if (Test-Path -LiteralPath $cap) { Remove-Item -LiteralPath $cap }
$sources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'smartcard-applet/src/main/java') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
$debugOption=if($DebugMetadata){'-g'}else{'-g:none'}
& $compiler -encoding UTF-8 -source 7 -target 7 $debugOption -classpath $api -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation against Java Card 3.0.4 API failed' }
$previousPreference=$ErrorActionPreference
$ErrorActionPreference='Continue'
try {
    [string[]]$converterDebug=if($DebugMetadata){@('-debug')}else{@()}
    $conversion = @(& java "-Djc.home=$ToolsHome" -cp "$ToolsHome/lib/*" com.sun.javacard.converter.Main @converterDebug -target 3.0.4 -classdir $classes -exportpath (Join-Path $SdkHome 'export_files') -d $capRoot -applet '0xF0:0x45:0x51:0x55:0x49:0x50:0x01:0x01' vn.edu.smartcard.EquipmentCard -out CAP EXP JCA vn.edu.smartcard '0xF0:0x45:0x51:0x55:0x49:0x50:0x01' 1.0 2>&1 | ForEach-Object { $_.ToString() })
    $exitCode=$LASTEXITCODE
} finally { $ErrorActionPreference=$previousPreference }
Set-Content -LiteralPath (Join-Path $projectRoot $(if($DebugMetadata){'target/cap-debug-build.log'}else{'target/cap-build.log'})) -Value ($conversion -join "`r`n") -Encoding UTF8
$conversion | ForEach-Object { Write-Output $_ }
if ($exitCode -ne 0 -or (($conversion -join "`n") -match '\[ SEVERE \]')) { throw 'CAP conversion or verification failed' }
if (-not (Test-Path -LiteralPath $cap)) { throw 'Converter did not produce the expected CAP' }
Get-Item -LiteralPath $cap | Select-Object FullName, Length
Get-FileHash -LiteralPath $cap -Algorithm SHA256 | Format-List Algorithm,Hash,Path
