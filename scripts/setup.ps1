# ==============================================================================
# ImmoGest - Script d installation et preparation apres git clone
# ==============================================================================
param(
    [switch]$SkipBuild,
    [switch]$SkipRabbitMq
)

$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot
. "$PSScriptRoot\load-env.ps1"
. "$PSScriptRoot\resolve-tools.ps1"

try {
    Write-Host "=== 1. Detection du JDK et de Maven ===" -ForegroundColor Cyan
    $tools = Initialize-ImmoGestTools -RepoRoot $ProjectRoot
    if (-not $tools.SelectedJdk) {
        Write-Host "Aucun JDK trouve. Installation via winget (Eclipse Temurin 21)..." -ForegroundColor Yellow
        if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
            Write-Host "winget introuvable. Installez un JDK : https://adoptium.net/" -ForegroundColor Red
            exit 1
        }
        winget install --id EclipseAdoptium.Temurin.21.JDK --exact --silent --accept-package-agreements --accept-source-agreements
        $tools = Initialize-ImmoGestTools -RepoRoot $ProjectRoot
    }
    if (-not $tools.SelectedJdk -or $tools.SelectedJdk.MajorVersion -lt 17) {
        Write-Host "JDK 17+ requis (Jakarta EE 10 / WildFly 31)." -ForegroundColor Red
        exit 1
    }
    Write-Host "JDK $($tools.SelectedJdk.Version) - Maven $($tools.MavenCommand)" -ForegroundColor Green

    Write-Host "`n=== 2. Fichiers environnement ===" -ForegroundColor Cyan
    if (-not (Test-Path ".env.local")) {
        if (Test-Path ".env.example") {
            Copy-Item ".env.example" ".env.local"
            Write-Host "Copie .env.example -> .env.local (a completer avec Neon, Clerk, etc.)." -ForegroundColor Yellow
        } else {
            Write-Host "ATTENTION : aucun .env.local - creez-le depuis .env.example." -ForegroundColor Yellow
        }
    } else {
        Write-Host ".env.local deja present." -ForegroundColor Green
    }

    Import-ImmoGestEnv -RepoRoot $ProjectRoot
    Initialize-ImmoGestEnvDefaults
    $uploadDir = [Environment]::GetEnvironmentVariable("UPLOAD_STORAGE_DIR", "Process")
    if (-not [System.IO.Path]::IsPathRooted($uploadDir)) {
        $uploadDir = Join-Path $ProjectRoot ($uploadDir -replace "^\./", "")
        [Environment]::SetEnvironmentVariable("UPLOAD_STORAGE_DIR", $uploadDir, "Process")
    }

    Write-Host "`n=== 3. Dossiers locaux ===" -ForegroundColor Cyan
    Ensure-ImmoGestDataDirs -RepoRoot $ProjectRoot

    if (-not $SkipRabbitMq) {
        Write-Host "`n=== 4. RabbitMQ (optionnel) ===" -ForegroundColor Cyan
        & "$PSScriptRoot\bootstrap-rabbitmq.ps1"
        if ($LASTEXITCODE -ne 0) {
            Write-Host "Broker non configure - continuez sans JMS E3 ou installez RabbitMQ plus tard." -ForegroundColor Yellow
        }
    }

    if (-not $SkipBuild) {
        Write-Host "`n=== 5. Build Maven (sans tests) ===" -ForegroundColor Cyan
        & $tools.MavenCommand clean package -DskipTests "-Dmaven.compiler.release=$($tools.CompilerRelease)"
        if ($LASTEXITCODE -ne 0) {
            Write-Host "Echec du build Maven." -ForegroundColor Red
            exit $LASTEXITCODE
        }
    } else {
        Write-Host "`n=== 5. Build ignore (-SkipBuild) ===" -ForegroundColor DarkGray
    }

    Write-Host "`n=== Setup termine ===" -ForegroundColor Green
    Write-Host "Etapes suivantes :" -ForegroundColor Cyan
    Write-Host "  1. Editer .env.local (Neon immogest_core, Clerk, MongoDB, Resend, BROKER_*)."
    Write-Host "  2. .\scripts\start-all.ps1 -All          # E1 + E3 + console test"
    Write-Host "  3. .\scripts\start-wildfly.ps1           # E1 seul (port 8080)"
    Write-Host "  4. .\scripts\clean-build.ps1 -WithTests  # CI locale + JaCoCo"
    Write-Host "Guide detaille : scripts\SETUP.md"
} finally {
    Pop-Location
}