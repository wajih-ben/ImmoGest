# Nettoyage et compilation Maven de tout le projet ImmoGest
param(
    [switch]$WithTests,
    [switch]$CleanOnly
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot

try {
    $mvnCmd = if (Get-Command mvn -ErrorAction SilentlyContinue) { "mvn" } else { ".\mvnw.cmd" }

    if ($CleanOnly) {
        Write-Host "=== Nettoyage simple (mvn clean) ===" -ForegroundColor Cyan
        & $mvnCmd clean
    } elseif ($WithTests) {
        Write-Host "=== Clean + Compilation + Tests + Rapport JaCoCo ===" -ForegroundColor Yellow
        & $mvnCmd clean verify
    } else {
        Write-Host "=== Clean + Compilation + Packaging (sans tests) ===" -ForegroundColor Yellow
        & $mvnCmd clean package -DskipTests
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
