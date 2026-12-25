# Charge .env puis .env.local (prioritaire), verifie les connexions cloud, compile et demarre WildFly 31+
$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot
. "$PSScriptRoot\resolve-tools.ps1"

function Test-TcpPort {
    param([string]$HostName, [int]$Port)
    try {
        $client = New-Object System.Net.Sockets.TcpClient
        $async = $client.BeginConnect($HostName, $Port, $null, $null)
        $ok = $async.AsyncWaitHandle.WaitOne(4000, $false)
        if ($ok -and $client.Connected) {
            $client.EndConnect($async)
            $client.Close()
            return $true
        }
        $client.Close()
    } catch {}
    return $false
}

try {
    $tools = Initialize-ImmoGestTools -RepoRoot $ProjectRoot
    if (-not $tools.SelectedJdk) {
        Write-Host "Aucun JDK detecte. Lancez .\scripts\setup.ps1" -ForegroundColor Red
        exit 1
    }

    $mvnCmd = $tools.MavenCommand
    $releaseArg = "-Dmaven.compiler.release=$($tools.CompilerRelease)"

    foreach ($envPath in @('.env', '.env.local')) {
        if (Test-Path -LiteralPath $envPath) {
            Write-Host "=== Chargement de $envPath ===" -ForegroundColor Cyan
            Get-Content -LiteralPath $envPath -Encoding UTF8 | ForEach-Object {
                $line = $_.Trim().TrimStart([char]0xFEFF)
                if ($line -and -not $line.StartsWith('#') -and $line.Contains('=')) {
                    $parts = $line -split '=', 2
                    $key = $parts[0].Trim()
                    $val = $parts[1].Trim().Trim('"').Trim("'")
                    if ($key) { [Environment]::SetEnvironmentVariable($key, $val, 'Process') }
                }
            }
        } else {
            Write-Host "ATTENTION : $envPath introuvable." -ForegroundColor Yellow
        }
    }

    Write-Host "`n=== Verification des services externes ===" -ForegroundColor Cyan

    # 1. Neon PostgreSQL
    if ($env:NEON_CORE_DB_URL -and $env:NEON_CORE_DB_URL -match 'jdbc:postgresql://([^:/]+)') {
        $neonHost = $Matches[1]
        if (Test-TcpPort -HostName $neonHost -Port 5432) {
            Write-Host "  [OK] Connexion reussie a Neon PostgreSQL ($neonHost)" -ForegroundColor Green
        } else {
            Write-Host "  [ERREUR] Impossible de joindre Neon PostgreSQL ($neonHost)" -ForegroundColor Red
        }
    } else {
        Write-Host "  [SKIP] NEON_CORE_DB_URL non configuree" -ForegroundColor Yellow
    }

    # 2. MongoDB Atlas
    if ($env:MONGODB_ATLAS_URI -and $env:MONGODB_ATLAS_URI -match '@([^/?]+)') {
        $mongoHost = $Matches[1]
        try {
            $srv = Resolve-DnsName -Name "_mongodb._tcp.$mongoHost" -Type SRV -ErrorAction Stop | Select-Object -First 1
            if ($srv -and (Test-TcpPort -HostName $srv.NameTarget -Port $srv.Port)) {
                Write-Host "  [OK] Connexion reussie a MongoDB Atlas ($mongoHost)" -ForegroundColor Green
            } else {
                Write-Host "  [ERREUR] Cluster MongoDB Atlas injoignable ($mongoHost)" -ForegroundColor Red
            }
        } catch {
            Write-Host "  [ERREUR] Echec verification MongoDB Atlas : $($_.Exception.Message)" -ForegroundColor Red
        }
    } else {
        Write-Host "  [SKIP] MONGODB_ATLAS_URI non configuree" -ForegroundColor Yellow
    }

    # 3. Resend
    if ($env:RESEND_API_KEY -and $env:RESEND_API_KEY -ne "re_CHANGE_ME") {
        try {
            Invoke-RestMethod -Uri "https://api.resend.com/domains" -Headers @{ Authorization = "Bearer $($env:RESEND_API_KEY)" } -TimeoutSec 5 | Out-Null
            Write-Host "  [OK] Connexion reussie a Resend (API valide)" -ForegroundColor Green
        } catch {
            Write-Host "  [ERREUR] Cle Resend invalide ou hors ligne" -ForegroundColor Red
        }
    }

    # 4. Clerk
    if ($env:CLERK_JWKS_URL -and $env:CLERK_JWKS_URL -notlike "*YOUR-INSTANCE*") {
        try {
            $jwks = Invoke-RestMethod -Uri $env:CLERK_JWKS_URL -TimeoutSec 5
            Write-Host "  [OK] Connexion reussie a Clerk Auth ($($jwks.keys.Count) cle JWKS)" -ForegroundColor Green
        } catch {
            Write-Host "  [ERREUR] Clerk JWKS injoignable" -ForegroundColor Red
        }
    }

    # 5. OpenAI
    if ($env:OPENAI_API_KEY -and $env:OPENAI_API_KEY -ne "sk-proj-CHANGE_ME") {
        try {
            Invoke-RestMethod -Uri "https://api.openai.com/v1/models" -Headers @{ Authorization = "Bearer $($env:OPENAI_API_KEY)" } -TimeoutSec 5 | Out-Null
            Write-Host "  [OK] Connexion reussie a OpenAI API" -ForegroundColor Green
        } catch {
            Write-Host "  [ERREUR] OpenAI API inaccessible" -ForegroundColor Red
        }
    }

    Write-Host "`n=== Compilation de core-business et web-interface ===" -ForegroundColor Cyan
    & $mvnCmd -pl web-interface -am clean install -DskipTests $releaseArg
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Echec de la compilation Maven." -ForegroundColor Red
        exit $LASTEXITCODE
    }

    Write-Host "`n=== Tout est bien configure et compile ! ===" -ForegroundColor Green
    Write-Host "Demarrage de WildFly 31+ sur http://localhost:8080/immogest (Ctrl+C pour arreter)..." -ForegroundColor Green
    & $mvnCmd -pl web-interface wildfly:run $releaseArg
} finally {
    Pop-Location
}
