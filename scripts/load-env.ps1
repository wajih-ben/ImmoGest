# Charge .env puis .env.local (priorité locale) dans le processus courant.
# Usage : . "$PSScriptRoot\load-env.ps1"; Import-ImmoGestEnv -RepoRoot $ProjectRoot

function Import-ImmoGestEnv {
    param(
        [Parameter(Mandatory = $true)]
        [string]$RepoRoot,
        [string[]]$ExtraFiles = @()
    )

    $paths = @(
        (Join-Path $RepoRoot '.env'),
        (Join-Path $RepoRoot '.env.local')
    ) + $ExtraFiles

    foreach ($path in $paths) {
        if (-not (Test-Path -LiteralPath $path)) {
            Write-Host "  [SKIP] $path introuvable." -ForegroundColor DarkGray
            continue
        }
        Write-Host "=== Chargement de $path ===" -ForegroundColor Cyan
        Get-Content -LiteralPath $path -Encoding UTF8 | ForEach-Object {
            $line = $_.Trim().TrimStart([char]0xFEFF)
            if ($line -and -not $line.StartsWith('#') -and $line.Contains('=')) {
                $parts = $line -split '=', 2
                $key = $parts[0].Trim()
                $val = $parts[1].Trim().Trim('"').Trim("'")
                if ($key) {
                    [Environment]::SetEnvironmentVariable($key, $val, 'Process')
                }
            }
        }
    }
}

function Set-ImmoGestEnvDefault {
    param([string]$Name, [string]$Default)
    $current = [Environment]::GetEnvironmentVariable($Name, 'Process')
    if ([string]::IsNullOrWhiteSpace($current)) {
        [Environment]::SetEnvironmentVariable($Name, $Default, 'Process')
    }
}

function Initialize-ImmoGestEnvDefaults {
    Set-ImmoGestEnvDefault 'UPLOAD_STORAGE_DIR' (Join-Path (Get-Location) 'data\uploads')
    Set-ImmoGestEnvDefault 'RABBITMQ_HOST' '127.0.0.1'
    Set-ImmoGestEnvDefault 'RABBITMQ_PORT' '5672'
    Set-ImmoGestEnvDefault 'DISCOVERY_PORT' '8761'
    Set-ImmoGestEnvDefault 'GATEWAY_PORT' '8091'
    Set-ImmoGestEnvDefault 'MAINTENANCE_PORT' '8081'
    Set-ImmoGestEnvDefault 'INCIDENT_PORT' '8082'
    Set-ImmoGestEnvDefault 'RENT_PORT' '8083'
    Set-ImmoGestEnvDefault 'NOTIFICATION_PORT' '8084'
    Set-ImmoGestEnvDefault 'GARANTIE_SOAP_PORT' '8085'
    Set-ImmoGestEnvDefault 'MAINTENANCE_SERVICE_BASE_URL' "http://localhost:$($env:MAINTENANCE_PORT)"
    Set-ImmoGestEnvDefault 'INCIDENT_SERVICE_BASE_URL' "http://localhost:$($env:INCIDENT_PORT)"
    Set-ImmoGestEnvDefault 'RENT_SERVICE_BASE_URL' "http://localhost:$($env:RENT_PORT)"
    Set-ImmoGestEnvDefault 'API_GATEWAY_BASE_URL' "http://localhost:$($env:GATEWAY_PORT)"
    Set-ImmoGestEnvDefault 'GARANTIE_SOAP_URL' "http://localhost:$($env:GARANTIE_SOAP_PORT)/ws"
    Set-ImmoGestEnvDefault 'EUREKA_URL' "http://localhost:$($env:DISCOVERY_PORT)/eureka/"
}

function Ensure-ImmoGestDataDirs {
    param([string]$RepoRoot)
    foreach ($rel in @('data\uploads', 'data\run-all', 'data\run-all\logs')) {
        $dir = Join-Path $RepoRoot $rel
        if (-not (Test-Path $dir)) {
            New-Item -ItemType Directory -Force -Path $dir | Out-Null
            Write-Host "Cree : $dir" -ForegroundColor Green
        }
    }
}