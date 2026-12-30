# Charge l'environnement, compile si necessaire et demarre WildFly 31+.
param(
    [switch]$SkipBuild,
    [string]$EnvFile = '.env.local'
)
$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot
. "$PSScriptRoot\load-env.ps1"
. "$PSScriptRoot\resolve-tools.ps1"

try {
    $tools = Initialize-ImmoGestTools -RepoRoot $ProjectRoot
    if (-not $tools.SelectedJdk) {
        Write-Host "Aucun JDK detecte. Lancez .\scripts\setup.ps1" -ForegroundColor Red
        exit 1
    }

    $mvnCmd = $tools.MavenCommand
    $releaseArg = "-Dmaven.compiler.release=$($tools.CompilerRelease)"

    $envFilePath = if ([System.IO.Path]::IsPathRooted($EnvFile)) { $EnvFile } else { Join-Path $ProjectRoot $EnvFile }
    Import-ImmoGestEnv -RepoRoot $ProjectRoot -ExtraFiles @($envFilePath)
    Initialize-ImmoGestEnvDefaults
    Ensure-ImmoGestDataDirs -RepoRoot $ProjectRoot
    $uploadDir = [Environment]::GetEnvironmentVariable("UPLOAD_STORAGE_DIR", "Process")
    if ($uploadDir -and -not [System.IO.Path]::IsPathRooted($uploadDir)) {
        $resolved = Join-Path $ProjectRoot ($uploadDir -replace "^\./", "")
        [Environment]::SetEnvironmentVariable("UPLOAD_STORAGE_DIR", $resolved, "Process")
    }

    $warPath = Join-Path $ProjectRoot 'web-interface\target\immogest.war'
    if ($SkipBuild -and -not (Test-Path $warPath)) {
        Write-Host "WAR absent ($warPath) : compilation necessaire." -ForegroundColor Yellow
        $SkipBuild = $false
    }
    if (-not $SkipBuild) {
        Write-Host "`n=== Compilation incrementale de core-business et web-interface ===" -ForegroundColor Cyan
        & $mvnCmd -q -pl web-interface -am install -DskipTests $releaseArg
        if ($LASTEXITCODE -ne 0) {
            Write-Host "Echec de la compilation Maven." -ForegroundColor Red
            exit $LASTEXITCODE
        }
    } else {
        Write-Host "`n=== Reutilisation du WAR existant (-SkipBuild) ===" -ForegroundColor Cyan
    }

    Write-Host "Demarrage de WildFly 31+ sur http://localhost:8080/immogest (Ctrl+C pour arreter)..." -ForegroundColor Green
    & $mvnCmd -pl web-interface wildfly:run -DskipTests '-Djacoco.skip=true' $releaseArg
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
