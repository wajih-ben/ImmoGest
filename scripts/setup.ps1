# ==============================================================================
# ImmoGest — Script d'installation et de preparation apres "git clone"
# Utilise le JDK et Maven deja presents sur le PC
# ==============================================================================
$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot
. "$PSScriptRoot\resolve-tools.ps1"

try {
    Write-Host "=== 1. Detection du JDK et de Maven deja installes ===" -ForegroundColor Cyan
    $tools = Initialize-ImmoGestTools -RepoRoot $ProjectRoot
    $jdk = $tools.SelectedJdk

    if (-not $jdk) {
        Write-Host "Aucun JDK trouve. Installation via winget (Eclipse Temurin 21)..." -ForegroundColor Yellow
        if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
            Write-Host "winget introuvable. Installez un JDK manuellement : https://adoptium.net/" -ForegroundColor Red
            exit 1
        }
        winget install --id EclipseAdoptium.Temurin.21.JDK --exact --silent --accept-package-agreements --accept-source-agreements
        $tools = Initialize-ImmoGestTools -RepoRoot $ProjectRoot
        $jdk = $tools.SelectedJdk
    }

    if (-not $jdk) {
        Write-Host "Impossible de localiser un JDK apres installation." -ForegroundColor Red
        exit 1
    }

    if ($jdk.MajorVersion -lt 17) {
        Write-Host "Le JDK detecte est trop ancien pour Jakarta EE 10 / WildFly 31 (Java 17 minimum)." -ForegroundColor Red
        exit 1
    }

    Write-Host "`n=== 2. Preparation des dossiers locaux ===" -ForegroundColor Cyan
    if (-not (Test-Path "data\uploads")) {
        New-Item -ItemType Directory -Force -Path "data\uploads" | Out-Null
        Write-Host "Dossier data\uploads cree." -ForegroundColor Green
    } else {
        Write-Host "Dossier data\uploads deja present." -ForegroundColor Green
    }

    Write-Host "`n=== 3. Premier build Maven ($($tools.MavenCommand)) ===" -ForegroundColor Cyan
    & $tools.MavenCommand clean package -DskipTests "-Dmaven.compiler.release=$($tools.CompilerRelease)"
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Echec du build Maven." -ForegroundColor Red
        exit $LASTEXITCODE
    }

    Write-Host "`n=== Setup termine avec succes ! ===" -ForegroundColor Green
    Write-Host "Commandes utiles :" -ForegroundColor Cyan
    Write-Host "  .\scripts\clean-build.ps1            -> Nettoyer et compiler le projet"
    Write-Host "  .\scripts\clean-build.ps1 -WithTests -> Compiler + lancer les tests + JaCoCo"
    Write-Host "  .\scripts\start-wildfly.ps1          -> Lancer le serveur WildFly 31+"
    Write-Host "  Consultez votre fiche dans : shared-documentation\repartition-equipe\"
} finally {
    Pop-Location
}
