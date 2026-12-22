# Charge .env.local (si present), compile le coeur + interface web et demarre WildFly 31+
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

    if (Test-Path ".env.local") {
        Write-Host "=== Chargement de .env.local ===" -ForegroundColor Cyan
        Get-Content ".env.local" | ForEach-Object {
            $line = $_.Trim()
            if ($line -and -not $line.StartsWith("#") -and $line.Contains("=")) {
                $parts = $line -split "=", 2
                $key = $parts[0].Trim()
                $val = $parts[1].Trim().Trim('"').Trim("'")
                [Environment]::SetEnvironmentVariable($key, $val, "Process")
            }
        }
    }

    Write-Host "=== Compilation de core-business et web-interface ===" -ForegroundColor Cyan
    & $mvnCmd -pl web-interface -am clean package -DskipTests $releaseArg
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Echec de la compilation Maven." -ForegroundColor Red
        exit $LASTEXITCODE
    }

    Write-Host "=== Demarrage de WildFly 31+ (wildfly:run) ===" -ForegroundColor Green
    Write-Host "Appuyez sur Ctrl+C pour arreter le serveur." -ForegroundColor Yellow
    & $mvnCmd -pl web-interface wildfly:run
} finally {
    Pop-Location
}
