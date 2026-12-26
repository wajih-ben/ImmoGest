# Cree la topologie RabbitMQ ImmoGest (exchange topic + files) via l'API HTTP de gestion.
param(
    [string]$ManagementHost = '127.0.0.1',
    [int]$ManagementPort = 15672
)

$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot
. "$PSScriptRoot\load-env.ps1"
Import-ImmoGestEnv -RepoRoot $ProjectRoot
Initialize-ImmoGestEnvDefaults

$user = $env:BROKER_USER
$pass = $env:BROKER_PASSWORD
if ([string]::IsNullOrWhiteSpace($user) -or [string]::IsNullOrWhiteSpace($pass)) {
    Write-Host "BROKER_USER / BROKER_PASSWORD requis dans .env ou .env.local." -ForegroundColor Yellow
    exit 1
}

$pair = "${user}:${pass}"
$bytes = [System.Text.Encoding]::ASCII.GetBytes($pair)
$auth = [Convert]::ToBase64String($bytes)
$base = "http://${ManagementHost}:${ManagementPort}/api"
$headers = @{ Authorization = "Basic $auth" }

function Invoke-Rmq {
    param([string]$Method, [string]$Path, $Body = $null)
    $uri = "$base$Path"
    if ($null -eq $Body) {
        return Invoke-RestMethod -Method $Method -Uri $uri -Headers $headers -TimeoutSec 15
    }
    return Invoke-RestMethod -Method $Method -Uri $uri -Headers $headers -ContentType 'application/json' `
        -Body ($Body | ConvertTo-Json -Compress) -TimeoutSec 15
}

try {
    Write-Host "=== RabbitMQ : immogest.events.topic + files ===" -ForegroundColor Cyan
    Invoke-Rmq Put '/exchanges/%2F/immogest.events.topic' @{
        type = 'topic'; durable = $true; auto_delete = $false; internal = $false; arguments = @{}
    } | Out-Null
    foreach ($queue in @('immogest.events.topic', 'immogest.incidents.queue', 'immogest.dlq')) {
        Invoke-Rmq Put "/queues/%2F/$queue" @{
            durable = $true; auto_delete = $false; arguments = @{}
        } | Out-Null
    }
    Invoke-Rmq Post '/bindings/%2F/e/immogest.events.topic/q/immogest.events.topic' @{
        routing_key = '#'; arguments = @{}
    } | Out-Null
    Write-Host "[OK] Topologie declaree sur ${ManagementHost}:${ManagementPort}" -ForegroundColor Green
} catch {
    Write-Host "[ERREUR] RabbitMQ injoignable ou refus d'acces : $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "Demarrez RabbitMQ (127.0.0.1:5672) et activez le plugin management (port 15672)." -ForegroundColor Yellow
    exit 1
} finally {
    Pop-Location
}