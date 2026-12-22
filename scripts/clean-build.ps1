# Nettoyage et compilation Maven de tout le projet ImmoGest
param(
    [switch]$WithTests,
    [switch]$CleanOnly
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot
. "$PSScriptRoot\resolve-tools.ps1"

try {
    $tools = Initialize-ImmoGestTools -RepoRoot $ProjectRoot
    if (-not $tools.SelectedJdk) {
        Write-Host "Aucun JDK detecte. Lancez .\scripts\setup.ps1" -ForegroundColor Red
        exit 1
    }

    $mvnCmd = $tools.MavenCommand
    $releaseArg = "-Dmaven.compiler.release=$($tools.CompilerRelease)"

    if ($CleanOnly) {
        Write-Host "=== Nettoyage simple (mvn clean) ===" -ForegroundColor Cyan
        & $mvnCmd clean
    } elseif ($WithTests) {
        Write-Host "=== Clean + Compilation + Tests + Rapport JaCoCo ===" -ForegroundColor Yellow
        & $mvnCmd clean verify $releaseArg
    } else {
        Write-Host "=== Clean + Compilation + Packaging (sans tests) ===" -ForegroundColor Yellow
        & $mvnCmd clean package -DskipTests $releaseArg
    }

    if ($LASTEXITCODE -eq 0) {
        Write-Host "=== Operation terminee avec succes ===" -ForegroundColor Green
    } else {
        Write-Host "=== Erreur lors de l'execution Maven ===" -ForegroundColor Red
        exit $LASTEXITCODE
    }
} finally {
    Pop-Location
}
