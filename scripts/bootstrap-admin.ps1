# Premier compte ADMIN sans acces au dashboard Clerk : API Backend + Neon.
#
# Prerequis dans .env.local (teammate E4 peut fournir les cles) :
#   CLERK_SECRET_KEY, NEON_CORE_DB_* (si -ApplySql)
#
# Usage :
#   .\scripts\bootstrap-admin.ps1 -Email admin@votre.agence -Password "MotDePasse8+" -ApplySql
#   .\scripts\bootstrap-admin.ps1 -Email admin@votre.agence -GeneratePassword -ApplySql
param(
    [Parameter(Mandatory = $true)]
    [string]$Email,
    [string]$Password,
    [switch]$GeneratePassword,
    [string]$ClerkUserId,
    [string]$Prenom = "Admin",
    [string]$Nom = "ImmoGest",
    [string]$Login,
    [switch]$ApplySql,
    [switch]$SkipClerk,
    [switch]$SkipSql
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $ProjectRoot
. "$PSScriptRoot\load-env.ps1"
Import-ImmoGestEnv -RepoRoot $ProjectRoot

$script:ClerkMinPasswordLength = 15

function New-RandomPassword {
    param([int]$Length = 18)
    $chars = 'abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789!@#$%'
    $bytes = New-Object byte[] $Length
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $sb = New-Object System.Text.StringBuilder
    for ($i = 0; $i -lt $Length; $i++) {
        [void]$sb.Append($chars[$bytes[$i] % $chars.Length])
    }
    return $sb.ToString()
}

function Invoke-ClerkApi {
    param(
        [string]$Secret,
        [string]$Method,
        [string]$Path,
        [string]$JsonBody = $null
    )
    $uri = "https://api.clerk.com/v1$Path"
    $headers = @{
        Authorization  = "Bearer $Secret"
        "Content-Type" = "application/json"
    }
    if ($JsonBody) {
        return Invoke-RestMethod -Method $Method -Uri $uri -Headers $headers -Body $JsonBody -TimeoutSec 30
    }
    return Invoke-RestMethod -Method $Method -Uri $uri -Headers $headers -TimeoutSec 30
}

function Get-ClerkUserIdByEmail {
    param([string]$Secret, [string]$UserEmail)
    $enc = [uri]::EscapeDataString($UserEmail.Trim())
    try {
        $list = Invoke-ClerkApi -Secret $Secret -Method Get -Path "/users?email_address=$enc&limit=5"
    } catch {
        return $null
    }
    if ($null -eq $list) { return $null }
    if ($list -is [array] -and $list.Count -gt 0) {
        return [string]$list[0].id
    }
    if ($list.PSObject.Properties['id']) {
        return [string]$list.id
    }
    return $null
}

function Get-ClerkUsername {
    param([string]$UserEmail)
    # Same derivation as ClerkAdminClient.deriveUsername: Clerk requires a
    # username on API user creation in this instance.
    $local = $UserEmail.Trim().ToLowerInvariant()
    $at = $local.IndexOf('@')
    if ($at -gt 0) { $local = $local.Substring(0, $at) }
    $plus = $local.IndexOf('+')
    if ($plus -gt 0) { $local = $local.Substring(0, $plus) }
    $username = $local -replace '[^a-z0-9_]', '_'
    if ($username.Length -lt 4) { $username = "${username}_user" }
    return $username
}

function New-ClerkAdminUser {
    param(
        [string]$Secret,
        [string]$UserEmail,
        [string]$PlainPassword,
        [string]$FirstName,
        [string]$LastName
    )
    $payload = @{
        email_address   = @($UserEmail.Trim())
        username        = Get-ClerkUsername -UserEmail $UserEmail
        password        = $PlainPassword
        first_name      = $FirstName
        last_name       = $LastName
        public_metadata = @{ role = "ADMIN" }
    } | ConvertTo-Json -Compress
    $created = Invoke-ClerkApi -Secret $Secret -Method Post -Path "/users" -JsonBody $payload
    return [string]$created.id
}

function Set-ClerkAdminRole {
    param([string]$Secret, [string]$UserId)
    $body = '{"public_metadata":{"role":"ADMIN"}}'
    Invoke-ClerkApi -Secret $Secret -Method Patch -Path "/users/$([uri]::EscapeDataString($UserId))/metadata" -JsonBody $body | Out-Null
}

function Set-ClerkUserPassword {
    param([string]$Secret, [string]$UserId, [string]$PlainPassword)
    $payload = @{ password = $PlainPassword } | ConvertTo-Json -Compress
    Invoke-ClerkApi -Secret $Secret -Method Patch -Path "/users/$([uri]::EscapeDataString($UserId))" -JsonBody $payload | Out-Null
}

function Convert-NeonJdbcToPsqlConnectionString {
    param([string]$JdbcUrl, [string]$User, [string]$Password)
    if ($JdbcUrl -notmatch '^jdbc:postgresql://([^/]+)/([^?]+)') {
        throw "NEON_CORE_DB_URL invalide (jdbc:postgresql attendu)."
    }
    $hostPort = $Matches[1]
    $db = $Matches[2]
    $escPass = [uri]::EscapeDataString($Password)
    return "postgresql://${User}:${escPass}@${hostPort}/${db}?sslmode=require"
}

function Invoke-SeedAdminSql {
    param(
        [string]$ClerkId,
        [string]$UserEmail,
        [string]$UserLogin,
        [string]$FirstName,
        [string]$LastName
    )
    $sql = @"
INSERT INTO agence (nom, ville, adresse, telephone, email)
SELECT 'ImmoGest Demo', 'Paris', '1 rue de la Demo', NULL, 'contact@immogest.demo'
WHERE NOT EXISTS (SELECT 1 FROM agence LIMIT 1);

INSERT INTO utilisateur (
    clerk_id, login, email, nom, prenom, telephone, role, actif, agence_id
)
VALUES (
    '$($ClerkId -replace "'", "''")',
    '$($UserLogin -replace "'", "''")',
    '$($UserEmail -replace "'", "''")',
    '$($LastName -replace "'", "''")',
    '$($FirstName -replace "'", "''")',
    NULL,
    'ADMIN',
    TRUE,
    (SELECT id FROM agence ORDER BY id LIMIT 1)
)
ON CONFLICT (email) DO UPDATE SET
    clerk_id = EXCLUDED.clerk_id,
    role = 'ADMIN',
    actif = TRUE,
    nom = EXCLUDED.nom,
    prenom = EXCLUDED.prenom;
"@
    $outFile = Join-Path $ProjectRoot "data\bootstrap-admin-last.sql"
    New-Item -ItemType Directory -Force -Path (Split-Path $outFile) | Out-Null
    $utf8NoBom = New-Object System.Text.UTF8Encoding $false
    [System.IO.File]::WriteAllText($outFile, $sql, $utf8NoBom)

    if ($SkipSql) {
        Write-Host "SQL genere : $outFile" -ForegroundColor Yellow
        return
    }
    if (-not $ApplySql) {
        Write-Host "SQL genere : $outFile (Neon SQL Editor ou -ApplySql avec psql)." -ForegroundColor Yellow
        return
    }

    if (-not $env:NEON_CORE_DB_URL -or -not $env:NEON_CORE_DB_USER -or -not $env:NEON_CORE_DB_PASSWORD) {
        Write-Host "[INFO] NEON_CORE_DB_* absents : SQL dans $outFile (Neon ou .\scripts\neon-apply-sql.ps1)." -ForegroundColor Yellow
        return
    }
    $psql = Get-Command psql -ErrorAction SilentlyContinue
    if ($psql) {
        $conn = Convert-NeonJdbcToPsqlConnectionString -JdbcUrl $env:NEON_CORE_DB_URL `
            -User $env:NEON_CORE_DB_USER -Password $env:NEON_CORE_DB_PASSWORD
        & $psql.Source $conn -v ON_ERROR_STOP=1 -f $outFile
        if ($LASTEXITCODE -ne 0) {
            throw "psql a echoue (code $LASTEXITCODE)."
        }
    } else {
        & "$PSScriptRoot\neon-apply-sql.ps1" -SqlFile $outFile
        if ($LASTEXITCODE -ne 0) {
            throw "neon-apply-sql a echoue (code $LASTEXITCODE)."
        }
    }
    Write-Host "[OK] utilisateur ADMIN dans immogest_core." -ForegroundColor Green
}

try {
    $emailNorm = $Email.Trim().ToLowerInvariant()
    if ([string]::IsNullOrWhiteSpace($Login)) {
        $Login = $emailNorm
    }

    $plainPassword = $Password
    if ($GeneratePassword) {
        $plainPassword = New-RandomPassword
    }

    if (-not $SkipClerk) {
        $secret = $env:CLERK_SECRET_KEY
        if ([string]::IsNullOrWhiteSpace($secret) -or $secret -like "*CHANGE_ME*") {
            throw "Demandez a E4 CLERK_SECRET_KEY (sk_test_... ou sk_live_...) dans .env.local."
        }

        if (-not [string]::IsNullOrWhiteSpace($ClerkUserId)) {
            Set-ClerkAdminRole -Secret $secret -UserId $ClerkUserId.Trim()
            Write-Host "[OK] Metadata ADMIN sur $($ClerkUserId.Trim())" -ForegroundColor Green
        } else {
            $existingId = Get-ClerkUserIdByEmail -Secret $secret -UserEmail $emailNorm
            if ($existingId) {
                $ClerkUserId = $existingId
                Set-ClerkAdminRole -Secret $secret -UserId $ClerkUserId
                if ($plainPassword) {
                    if ($plainPassword.Length -lt $script:ClerkMinPasswordLength) {
                        throw "Mot de passe Clerk : minimum $script:ClerkMinPasswordLength caracteres (regle de votre instance Clerk)."
                    }
                    Set-ClerkUserPassword -Secret $secret -UserId $ClerkUserId -PlainPassword $plainPassword
                    Write-Host "[OK] Mot de passe Clerk mis a jour." -ForegroundColor Green
                }
                Write-Host "[OK] Compte Clerk existant ; role ADMIN applique ($ClerkUserId)" -ForegroundColor Green
            } else {
                if ([string]::IsNullOrWhiteSpace($plainPassword)) {
                    throw "Compte inexistant dans Clerk : fournissez -Password ou -GeneratePassword (min $script:ClerkMinPasswordLength caracteres)."
                }
                if ($plainPassword.Length -lt $script:ClerkMinPasswordLength) {
                    throw "Mot de passe Clerk : minimum $script:ClerkMinPasswordLength caracteres (regle de votre instance Clerk)."
                }
                $ClerkUserId = New-ClerkAdminUser -Secret $secret -UserEmail $emailNorm `
                    -PlainPassword $plainPassword -FirstName $Prenom -LastName $Nom
                Write-Host "[OK] Compte Clerk cree avec role ADMIN ($ClerkUserId)" -ForegroundColor Green
            }
        }
    }

    if ([string]::IsNullOrWhiteSpace($ClerkUserId)) {
        throw "ClerkUserId manquant (API Clerk non executee ou echec)."
    }

    if ($GeneratePassword -and $plainPassword) {
        $credFile = Join-Path $ProjectRoot "data\bootstrap-admin-credentials.txt"
        $utf8NoBom = New-Object System.Text.UTF8Encoding $false
        [System.IO.File]::WriteAllLines($credFile, @(
            "ImmoGest admin local (ne pas commiter)"
            "Email: $emailNorm"
            "Password: $plainPassword"
            "Clerk user id: $ClerkUserId"
            "Created: $(Get-Date -Format o)"
        ), $utf8NoBom)
        Write-Host "Mot de passe enregistre dans $credFile (dossier data/ ignore par git)." -ForegroundColor Yellow
    }

    Invoke-SeedAdminSql -ClerkId $ClerkUserId.Trim() -UserEmail $emailNorm -UserLogin $Login.Trim() `
        -FirstName $Prenom -LastName $Nom

    Write-Host ""
    Write-Host "Connexion : http://localhost:8080/immogest" -ForegroundColor Cyan
    Write-Host "Admin UI  : http://localhost:8080/immogest/admin/users" -ForegroundColor Cyan
} finally {
    Pop-Location
}