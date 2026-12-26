# Execute un fichier SQL sur immogest_core via NEON_CORE_DB_* (.env.local).
param(
    [Parameter(Mandatory = $true)]
    [string]$SqlFile
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot
. "$PSScriptRoot\load-env.ps1"
. "$PSScriptRoot\resolve-tools.ps1"
Import-ImmoGestEnv -RepoRoot $ProjectRoot

try {
    if (-not (Test-Path -LiteralPath $SqlFile)) {
        throw "Fichier SQL introuvable : $SqlFile"
    }
    $jdbc = $env:NEON_CORE_DB_URL
    $user = $env:NEON_CORE_DB_USER
    $pass = $env:NEON_CORE_DB_PASSWORD
    if ([string]::IsNullOrWhiteSpace($jdbc) -or [string]::IsNullOrWhiteSpace($user) -or [string]::IsNullOrWhiteSpace($pass)) {
        throw "NEON_CORE_DB_URL / NEON_CORE_DB_USER / NEON_CORE_DB_PASSWORD requis dans .env ou .env.local."
    }

    $tools = Initialize-ImmoGestTools -RepoRoot $ProjectRoot
    if (-not $tools.SelectedJdk) {
        throw "JDK requis pour neon-apply-sql."
    }

    $pgJar = Join-Path $env:USERPROFILE ".m2\repository\org\postgresql\postgresql\42.7.4\postgresql-42.7.4.jar"
    if (-not (Test-Path $pgJar)) {
        Write-Host "Telechargement du driver PostgreSQL (premiere fois)..." -ForegroundColor Cyan
        & $tools.MavenCommand -q dependency:get "-Dartifact=org.postgresql:postgresql:42.7.4" -Dtransitive=false
    }
    if (-not (Test-Path $pgJar)) {
        throw "Driver PostgreSQL introuvable ($pgJar)."
    }

    $srcDir = Join-Path $PSScriptRoot "jdbc"
    $classDir = Join-Path $ProjectRoot "data\tools\neon-sql"
    New-Item -ItemType Directory -Force -Path $classDir | Out-Null
    $javaFile = Join-Path $srcDir "NeonSqlApply.java"
    & javac -encoding UTF-8 -d $classDir $javaFile
    if ($LASTEXITCODE -ne 0) {
        throw "Echec compilation NeonSqlApply.java"
    }

    $cp = "$classDir;$pgJar"
    $resolvedSql = (Resolve-Path -LiteralPath $SqlFile).Path
    & java -cp $cp NeonSqlApply $jdbc $user $pass $resolvedSql
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }
    Write-Host "[OK] SQL applique sur immogest_core." -ForegroundColor Green
} finally {
    Pop-Location
}