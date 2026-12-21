# ==============================================================================
# ImmoGest — Script d'installation et de preparation apres "git clone"
# Fonctionne sur n'importe quel PC Windows (quel que soit le dossier d'appel)
# ==============================================================================
$ErrorActionPreference = "Stop"

# Se placer a la racine du depot (parent de scripts/)
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot

function Get-JavaMajorVersion {
    param([string]$JavaExe)
    try {
        $out = & $JavaExe -version 2>&1 | Out-String
        if ($out -match 'version "(\d+)') {
            return [int]$Matches[1]
        }
    } catch {}
    return 0
}

try {
    Write-Host "=== 1. Verification de Java (JDK 21 requis) ===" -ForegroundColor Cyan
    $hasJdk21 = $false

    # 1a. Verifier JAVA_HOME actuel
    if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")) {
        if ((Get-JavaMajorVersion "$env:JAVA_HOME\bin\java.exe") -eq 21) {
            Write-Host "JDK 21 deja configure via JAVA_HOME : $env:JAVA_HOME" -ForegroundColor Green
            $hasJdk21 = $true
        }
    }

    # 1b. Verifier java dans le PATH
    if (-not $hasJdk21 -and (Get-Command java -ErrorAction SilentlyContinue)) {
        if ((Get-JavaMajorVersion "java") -eq 21) {
            Write-Host "JDK 21 deja disponible dans le PATH." -ForegroundColor Green
            $hasJdk21 = $true
        }
    }

    # 1c. Chercher une installation existante sur le PC
    if (-not $hasJdk21) {
        $searchRoots = @(
            "C:\Program Files\Eclipse Adoptium",
            "C:\Program Files\Java",
            "C:\Program Files\Microsoft",
            "C:\Program Files\Zulu",
            "C:\Program Files\Amazon Corretto",
            (Join-Path $env:USERPROFILE ".jdks")
        )
        $jdk21Dir = Get-ChildItem -Path $searchRoots -Directory -ErrorAction SilentlyContinue |
            Where-Object { $_.Name -match "21" -and (Test-Path (Join-Path $_.FullName "bin\java.exe")) } |
            Select-Object -First 1

        if (-not $jdk21Dir) {
            Write-Host "JDK 21 non trouve. Installation via winget (Eclipse Temurin 21)..." -ForegroundColor Yellow
            if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
                Write-Host "winget introuvable. Installez JDK 21 manuellement : https://adoptium.net/" -ForegroundColor Red
                exit 1
            }
            winget install --id EclipseAdoptium.Temurin.21.JDK --exact --silent --accept-package-agreements --accept-source-agreements
            $jdk21Dir = Get-ChildItem -Path $searchRoots -Directory -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -match "21" -and (Test-Path (Join-Path $_.FullName "bin\java.exe")) } |
                Select-Object -First 1
        }

        if ($jdk21Dir) {
            Write-Host "JDK 21 detecte : $($jdk21Dir.FullName)" -ForegroundColor Green
            [Environment]::SetEnvironmentVariable("JAVA_HOME", $jdk21Dir.FullName, "User")
            $userPath = [Environment]::GetEnvironmentVariable("Path", "User")
            if ($userPath -notlike "*$($jdk21Dir.FullName)\bin*") {
                [Environment]::SetEnvironmentVariable("Path", "$($jdk21Dir.FullName)\bin;$userPath", "User")
            }
            $env:JAVA_HOME = $jdk21Dir.FullName
            $env:Path = "$($jdk21Dir.FullName)\bin;$env:Path"
        } else {
            Write-Host "Impossible de localiser JDK 21 apres installation." -ForegroundColor Red
            exit 1
        }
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
    Write-Host "  .\scripts\clean-build.ps1            -> Nettoyer et compiler le projet"
    Write-Host "  .\scripts\clean-build.ps1 -WithTests -> Compiler + lancer les tests + JaCoCo"
    Write-Host "  .\scripts\start-wildfly.ps1          -> Lancer le serveur WildFly 31+"
    Write-Host "  Consultez votre fiche dans : shared-documentation\repartition-equipe\"
} finally {
    Pop-Location
}
