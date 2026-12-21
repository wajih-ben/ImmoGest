# ==============================================================================
# ImmoGest — Script d'installation et de préparation après "git clone"
# À lancer une fois par chaque membre de l'équipe (Windows PowerShell)
# ==============================================================================
$ErrorActionPreference = "Stop"

Write-Host "=== 1. Verification de Java (JDK 21 requis) ===" -ForegroundColor Cyan
$jdk21 = Get-ChildItem "C:\Program Files\Eclipse Adoptium", "C:\Program Files\Java", "C:\Program Files\Microsoft" -Directory -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -like "jdk-21*" } |
    Select-Object -First 1

if (-not $jdk21) {
    Write-Host "JDK 21 non trouve. Installation via winget (Eclipse Temurin 21)..." -ForegroundColor Yellow
    if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
        Write-Host "winget introuvable. Installez JDK 21 manuellement : https://adoptium.net/" -ForegroundColor Red
        exit 1
    }
    winget install --id EclipseAdoptium.Temurin.21.JDK --exact --silent --accept-package-agreements --accept-source-agreements
    $jdk21 = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -like "jdk-21*" } |
        Select-Object -First 1
}

if ($jdk21) {
    Write-Host "JDK 21 detecte : $($jdk21.FullName)" -ForegroundColor Green
    [Environment]::SetEnvironmentVariable("JAVA_HOME", $jdk21.FullName, "User")
    $userPath = [Environment]::GetEnvironmentVariable("Path", "User")
    if ($userPath -notlike "*$($jdk21.FullName)\bin*") {
        [Environment]::SetEnvironmentVariable("Path", "$($jdk21.FullName)\bin;$userPath", "User")
    }
    $env:JAVA_HOME = $jdk21.FullName
    $env:Path = "$($jdk21.FullName)\bin;$env:Path"
} else {
    Write-Host "Impossible de localiser JDK 21 apres installation." -ForegroundColor Red
    exit 1
}

Write-Host "`n=== 2. Preparation des dossiers locaux ===" -ForegroundColor Cyan
if (-not (Test-Path "data\uploads")) {
    New-Item -ItemType Directory -Force -Path "data\uploads" | Out-Null
    Write-Host "Dossier data\uploads cree." -ForegroundColor Green
} else {
    Write-Host "Dossier data\uploads deja present." -ForegroundColor Green
}

Write-Host "`n=== 3. Premier build Maven (via .\mvnw.cmd) ===" -ForegroundColor Cyan
.\mvnw.cmd clean package -DskipTests
if ($LASTEXITCODE -ne 0) {
    Write-Host "Echec du build Maven." -ForegroundColor Red
    exit $LASTEXITCODE
}

Write-Host "`n=== Setup termine avec succes ! ===" -ForegroundColor Green
Write-Host "Commandes utiles :" -ForegroundColor Cyan
Write-Host "  .\scripts\clean-build.ps1          -> Nettoyer et compiler le projet"
Write-Host "  .\scripts\clean-build.ps1 -WithTests -> Compiler + lancer les tests + JaCoCo"
Write-Host "  .\scripts\start-wildfly.ps1        -> Lancer le serveur WildFly 31+"
Write-Host "  Consultez votre fiche dans : shared-documentation\repartition-equipe\"
