param([switch]$BootstrapAdmin,[switch]$Build)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'LoadProjectEnv.ps1')
$projectRoot=Split-Path -Parent $PSScriptRoot
if(-not $env:DB_USERNAME -or -not $env:DB_PASSWORD){throw 'Configure DB_USERNAME and DB_PASSWORD before starting'}
if(-not $env:DB_PORT){$env:DB_PORT='8081'}
if(-not $env:SPRING_PROFILES_ACTIVE){$env:SPRING_PROFILES_ACTIVE='dev'}
if($BootstrapAdmin){
    if(-not $env:ADMIN_USERNAME){$env:ADMIN_USERNAME=Read-Host 'Initial administrator username'}
    if(-not $env:ADMIN_INITIAL_PASSWORD){
        $secure=Read-Host 'Initial administrator password (12-72 UTF-8 bytes)' -AsSecureString
        $pointer=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
        try{$env:ADMIN_INITIAL_PASSWORD=[Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)}finally{[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)}
    }
}
if($Build){& mvn.cmd -f (Join-Path $projectRoot 'backend/pom.xml') -B -ntp "-Dmaven.repo.local=$projectRoot/.tools/m2" -DskipTests package;if($LASTEXITCODE -ne 0){throw 'Backend build failed'}}
$jar=Join-Path $projectRoot 'backend/target/equipment-backend-0.2.0-SNAPSHOT.jar'
if(-not (Test-Path -LiteralPath $jar)){throw 'Build first with scripts/TestBackend.ps1 or -Build'}
& java -jar $jar
if($LASTEXITCODE -ne 0){throw 'Backend exited with an error'}
