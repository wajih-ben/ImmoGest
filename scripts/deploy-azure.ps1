<#
.SYNOPSIS
    Build ImmoGest (core-business, web-interface, incident-service) et deploie automatiquement sur la VM Azure.
.USAGE
    .\scripts\deploy-azure.ps1
    .\scripts\deploy-azure.ps1 -WithTests
    .\scripts\deploy-azure.ps1 -PullImages
#>
[CmdletBinding()]
param(
    [string]$VmHost = "158.158.41.134",
    [string]$VmUser = "azureuser",
    [string]$SshKey = "$env:USERPROFILE\Downloads\immogest-vm_key.pem",
    [string]$RemoteDir = "/opt/immogest",
    [string]$PublicUrl = "https://configurations-incorporate-taking-patent.trycloudflare.com/immogest/accueil",
    [switch]$WithTests,
    [switch]$PullImages,
    [switch]$SyncEnv
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $RepoRoot

try {
    if (-not (Test-Path $SshKey)) {
        throw "Cle SSH introuvable : $SshKey"
    }

    $skipFlag = if ($WithTests) { "" } else { "-DskipTests" }

    Write-Host "`n[1/4] Build Maven : core-business + web-interface (immogest.war)..." -ForegroundColor Cyan
    if ($WithTests) {
        & .\mvnw.cmd -B -pl web-interface -am package
    } else {
        & .\mvnw.cmd -B -pl web-interface -am package -DskipTests
    }
    if ($LASTEXITCODE -ne 0) { throw "Echec du build web-interface." }

    Write-Host "`n[2/4] Build Maven : incident-service..." -ForegroundColor Cyan
    if ($WithTests) {
        & .\mvnw.cmd -B -f microservices-integration/pom.xml -pl incident-service -am package
    } else {
        & .\mvnw.cmd -B -f microservices-integration/pom.xml -pl incident-service -am package -DskipTests
    }
    if ($LASTEXITCODE -ne 0) { throw "Echec du build incident-service." }

    $warPath = Join-Path $RepoRoot "web-interface\target\immogest.war"
    $incJar = Get-ChildItem (Join-Path $RepoRoot "microservices-integration\incident-service\target\incident-service-*-exec.jar") | Select-Object -First 1
    if (-not (Test-Path $warPath)) { throw "WAR introuvable : $warPath" }
    if (-not $incJar) { throw "JAR incident-service introuvable." }

    Write-Host "`n[3/4] Envoi des artefacts vers Azure ($VmUser@$VmHost`:$RemoteDir)..." -ForegroundColor Cyan
    $sshTarget = "$VmUser@$VmHost"
    $scpOpts = @("-o", "BatchMode=yes", "-o", "ConnectTimeout=10", "-i", $SshKey)

    & scp @scpOpts $warPath "${sshTarget}:${RemoteDir}/immogest.war.tmp"
    if ($LASTEXITCODE -ne 0) { throw "Echec upload immogest.war" }

    & scp @scpOpts $incJar.FullName "${sshTarget}:${RemoteDir}/incident-service.jar.tmp"
    if ($LASTEXITCODE -ne 0) { throw "Echec upload incident-service.jar" }

    & scp @scpOpts (Join-Path $RepoRoot "docker-compose.prod.yml") "${sshTarget}:${RemoteDir}/docker-compose.prod.yml"
    if ($LASTEXITCODE -ne 0) { throw "Echec upload docker-compose.prod.yml" }

    if ($SyncEnv) {
        $localEnv = Join-Path $RepoRoot ".env.local"
        if (Test-Path $localEnv) {
            & scp @scpOpts $localEnv "${sshTarget}:${RemoteDir}/.env.local"
            if ($LASTEXITCODE -ne 0) { throw "Echec upload .env.local" }
        }
    }

    Write-Host "`n[4/4] Mise a jour des conteneurs Docker sur Azure..." -ForegroundColor Cyan
    $pullStep = if ($PullImages) { "docker compose -f docker-compose.prod.yml pull && " } else { "" }
    $remoteCmd = @'
set -e
cd __REMOTE_DIR__
mv -f immogest.war.tmp immogest.war
mv -f incident-service.jar.tmp incident-service.jar
cat > docker-compose.override.yml <<'EOF'
services:
  web:
    volumes:
      - /opt/immogest/immogest.war:/opt/jboss/wildfly/standalone/deployments/immogest.war:ro
  incident-service:
    volumes:
      - /opt/immogest/incident-service.jar:/app/app.jar:ro
EOF
__PULL_STEP__docker compose -f docker-compose.prod.yml -f docker-compose.override.yml up -d --force-recreate web incident-service
for svc in immogest-web immogest-incident; do
  echo "Attente healthcheck : $svc"
  for i in $(seq 1 40); do
    st=$(docker inspect --format '{{.State.Health.Status}}' "$svc" 2>/dev/null || echo starting)
    if [ "$st" = "healthy" ]; then
      echo "  -> $svc : healthy"
      break
    fi
    sleep 3
  done
done
docker ps --format 'table {{.Names}}\t{{.Status}}'
'@
    $remoteCmdUnix = ($remoteCmd.Replace("__REMOTE_DIR__", $RemoteDir).Replace("__PULL_STEP__", $pullStep)) -replace "`r`n", "`n"
    $remoteCmdUnix | & ssh -o BatchMode=yes -o ConnectTimeout=10 -i $SshKey $sshTarget "bash -s"
    if ($LASTEXITCODE -ne 0) { throw "Echec du redemarrage Docker sur Azure." }

    Write-Host "`nVerification HTTP publique ($PublicUrl)..." -ForegroundColor Cyan
    $code = & curl.exe -s -o NUL -w "%{http_code}" $PublicUrl
    Write-Host "HTTP Status : $code" -ForegroundColor Green
    Write-Host "`nDeploiement termine avec succes !" -ForegroundColor Green
}
finally {
    Pop-Location
}
