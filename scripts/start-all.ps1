# ==============================================================================
# ImmoGest - CLI de lancement : E1 (WildFly) + E3 (microservices) + console UI
#
# Usage :
#   .\scripts\start-all.ps1             # CLI interactive (menu + statut)
#   .\scripts\start-all.ps1 -All        # mode one-shot : tout demarrer
#   .\scripts\start-all.ps1 -Status     # afficher le statut puis quitter
#   .\scripts\start-all.ps1 -Stop       # arreter tous les processus suivis
#
# Options (menu et one-shot) :
#   -SkipBuild       reutilise les artefacts E1/E3 existants
#   -NoE1 / -NoE3 / -NoDiscovery / -NoGateway / -NoUi   (forcent le one-shot)
#   -GatewayPort 8091, -UiPort 5500, -EnvFile .env.local
#   Charge .env puis -EnvFile (par defaut .env.local, prioritaire).
#   -E3TimeoutSeconds 90, -E1TimeoutSeconds 300
#
# Les logs et le suivi des PID sont dans data/run-all/ (ignore par git).
# ==============================================================================
param(
    [switch]$All,
    [switch]$Status,
    [switch]$Stop,
    [switch]$SkipBuild,
    [switch]$NoE1,
    [switch]$NoE3,
    [switch]$NoDiscovery,
    [switch]$NoGateway,
    [switch]$NoUi,
    [int]$GatewayPort = 8091,
    [int]$UiPort = 5500,
    [string]$EnvFile = ".env.local",
    [int]$E3TimeoutSeconds = 90,
    [int]$E1TimeoutSeconds = 300
)

$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'load-env.ps1')
. (Join-Path $PSScriptRoot 'resolve-tools.ps1')
$StateDir = Join-Path $ProjectRoot "data\run-all"
$LogDir = Join-Path $StateDir "logs"
$StateFile = Join-Path $StateDir "processes.json"
$EnvFilePath = if ([System.IO.Path]::IsPathRooted($EnvFile)) { $EnvFile } else { Join-Path $ProjectRoot $EnvFile }
$E1Base = "http://localhost:8080/immogest"
$E1HealthUrl = "http://127.0.0.1:8080/immogest/accueil"
$UiUrl = "http://localhost:$UiPort"
$UiProbeUrl = "http://127.0.0.1:$UiPort/__proxy_info"

# ------------------------------------------------------------------ composants
$e1Component = [PSCustomObject]@{
    Name = 'e1-wildfly'; Type = 'E1'; Group = 'e1'; Module = $null; Main = $null
    Port = 8080; HealthPath = '/accueil'; ExtraArgs = @(); Url = $E1HealthUrl
}

$e3Components = @(
    [PSCustomObject]@{ Name = 'discovery-service'; Type = 'E3'; Group = 'discovery'; Module = 'discovery-service'; Main = 'com.immogest.ms.discoveryservice.DiscoveryServiceApplication'; Port = 8761; HealthPath = '/actuator/health'; ExtraArgs = @() },
    [PSCustomObject]@{ Name = 'api-gateway'; Type = 'E3'; Group = 'gateway'; Module = 'api-gateway'; Main = 'com.immogest.ms.apigateway.ApiGatewayApplication'; Port = $GatewayPort; HealthPath = '/actuator/health'; ExtraArgs = @("--server.port=$GatewayPort") },
    [PSCustomObject]@{ Name = 'maintenance-service'; Type = 'E3'; Group = 'service'; Module = 'maintenance-service'; Main = 'com.immogest.ms.maintenanceservice.MaintenanceServiceApplication'; Port = 8081; HealthPath = '/actuator/health'; ExtraArgs = @() },
    [PSCustomObject]@{ Name = 'incident-service'; Type = 'E3'; Group = 'service'; Module = 'incident-service'; Main = 'com.immogest.ms.incidentservice.IncidentServiceApplication'; Port = 8082; HealthPath = '/actuator/health'; ExtraArgs = @() },
    [PSCustomObject]@{ Name = 'rent-service'; Type = 'E3'; Group = 'service'; Module = 'rent-service'; Main = 'com.immogest.ms.rentservice.RentServiceApplication'; Port = 8083; HealthPath = '/actuator/health'; ExtraArgs = @() },
    [PSCustomObject]@{ Name = 'notification-service'; Type = 'E3'; Group = 'service'; Module = 'notification-service'; Main = 'com.immogest.ms.notificationservice.NotificationServiceApplication'; Port = 8084; HealthPath = '/actuator/health'; ExtraArgs = @() },
    [PSCustomObject]@{ Name = 'garantie-soap-service'; Type = 'E3'; Group = 'service'; Module = 'garantie-soap-service'; Main = 'com.immogest.ms.garantiesoapservice.GarantieSoapApplication'; Port = 8085; HealthPath = '/actuator/health'; ExtraArgs = @() }
)
foreach ($svc in $e3Components) {
    $svc | Add-Member -NotePropertyName Url -NotePropertyValue ("http://127.0.0.1:{0}{1}" -f $svc.Port, $svc.HealthPath)
}

$uiComponent = [PSCustomObject]@{
    Name = 'ui-test-e1-e3'; Type = 'UI'; Group = 'ui'; Module = $null; Main = $null
    Port = $UiPort; HealthPath = '/__proxy_info'; ExtraArgs = @(); Url = $UiProbeUrl
}

$components = @($e1Component) + $e3Components + @($uiComponent)

$requirements = @{
    'discovery-service'     = @()
    'garantie-soap-service' = @()
    'maintenance-service'   = @('NEON_MAINTENANCE_DB_URL', 'NEON_CORE_DB_USER', 'NEON_CORE_DB_PASSWORD', 'CLERK_ISSUER_URL')
    'incident-service'      = @('NEON_INCIDENT_DB_URL', 'NEON_CORE_DB_USER', 'NEON_CORE_DB_PASSWORD', 'CLERK_ISSUER_URL')
    'rent-service'          = @('NEON_RENT_DB_URL', 'NEON_CORE_DB_USER', 'NEON_CORE_DB_PASSWORD', 'CLERK_ISSUER_URL')
    'notification-service'  = @('MONGODB_ATLAS_URI', 'RESEND_API_KEY', 'CLERK_ISSUER_URL')
    'api-gateway'           = @('CLERK_ISSUER_URL')
}

# ------------------------------------------------------------------ etat memoire
$script:entries = @{}
$script:procs = @{}
$script:skipReasons = @{}
$script:runtimeReady = $false
$script:envLoaded = $false
$script:mvnCmd = $null
$script:releaseArg = $null
$script:javaExe = $null

# ------------------------------------------------------------------ utilitaires de base
function Ensure-ProcessDirs {
    if (-not (Test-Path $StateDir)) { New-Item -ItemType Directory -Path $StateDir -Force | Out-Null }
    if (-not (Test-Path $LogDir)) { New-Item -ItemType Directory -Path $LogDir -Force | Out-Null }
}

function Test-PortListening {
    param([int]$Port)
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect("127.0.0.1", $Port, $null, $null)
        $ok = $async.AsyncWaitHandle.WaitOne(300, $false)
        if ($ok -and $client.Connected) {
            $client.EndConnect($async)
            $client.Close()
            return $true
        }
        $client.Close()
    } catch {
        try { $client.Close() } catch {}
    }
    return $false
}

function Get-HttpProbe {
    param([string]$Url)
    try {
        $resp = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 2 -ErrorAction Stop
        return [PSCustomObject]@{ Responded = $true; Code = [int]$resp.StatusCode }
    } catch {
        $response = $_.Exception.Response
        if ($response) {
            $code = 0
            try { $code = [int]$response.StatusCode } catch {}
            if ($code -gt 0) {
                return [PSCustomObject]@{ Responded = $true; Code = $code }
            }
        }
    }
    return [PSCustomObject]@{ Responded = $false; Code = 0 }
}

function Load-State {
    $script:entries = @{}
    if (-not (Test-Path $StateFile)) { return }
    try {
        $raw = Get-Content -Path $StateFile -Encoding UTF8 -Raw
        if (-not $raw -or -not $raw.Trim()) { return }
        $parsed = $raw | ConvertFrom-Json
        $items = @()
        if ($parsed -is [System.Array]) { $items = $parsed } elseif ($null -ne $parsed) { $items = @($parsed) }
        foreach ($item in $items) {
            if ($item -and $item.name) {
                $key = [string]$item.name
                $existing = $script:entries[$key]
                if ($existing) {
                    $newTs = 0L
                    $oldTs = 0L
                    try { if ($item.startedAt) { $newTs = [long]$item.startedAt } } catch {}
                    try { if ($existing.startedAt) { $oldTs = [long]$existing.startedAt } } catch {}
                    if ($newTs -lt $oldTs) { continue }
                }
                $script:entries[$key] = $item
            }
        }
    } catch {
        Write-Host "Etat precedent illisible ($StateFile) : $($_.Exception.Message)" -ForegroundColor Yellow
    }
}

function Save-State {
    Ensure-ProcessDirs
    $names = @()
    foreach ($c in $components) {
        if ($script:entries.ContainsKey($c.Name)) { $names += $c.Name }
    }
    foreach ($k in $script:entries.Keys) {
        if ($names -notcontains $k) { $names += $k }
    }
    if ($names.Count -eq 0) {
        Remove-Item -Path $StateFile -Force -ErrorAction SilentlyContinue
        return
    }
    $records = @($names | ForEach-Object { $script:entries[$_] })
    ConvertTo-Json -InputObject $records -Depth 4 | Set-Content -Path $StateFile -Encoding UTF8
}

function Get-EntryProcessState {
    param([string]$Name)
    $entry = $script:entries[$Name]
    if (-not $entry) {
        return [PSCustomObject]@{ Exists = $false; Alive = $false; ExitCode = $null; Pid = 0 }
    }
    $pidValue = 0
    [void][int]::TryParse([string]$entry.pid, [ref]$pidValue)
    $proc = $script:procs[$Name]
    if ($proc) {
        try {
            $proc.Refresh()
            if ($proc.HasExited) {
                $ec = $null
                try { $ec = $proc.ExitCode } catch {}
                return [PSCustomObject]@{ Exists = $true; Alive = $false; ExitCode = $ec; Pid = $pidValue }
            }
            return [PSCustomObject]@{ Exists = $true; Alive = $true; ExitCode = $null; Pid = $pidValue }
        } catch { }
    }
    $p = $null
    if ($pidValue -gt 0) {
        $p = Get-Process -Id $pidValue -ErrorAction SilentlyContinue
    }
    if ($p) {
        try {
            $startedAt = [long]$entry.startedAt
            $actualStart = ([DateTimeOffset]$p.StartTime).ToUnixTimeSeconds()
            if ($startedAt -le 0 -or [Math]::Abs($actualStart - $startedAt) -gt 60) { $p = $null }
        } catch { $p = $null }
    }
    return [PSCustomObject]@{ Exists = $true; Alive = [bool]$p; ExitCode = $null; Pid = $pidValue }
}

function Stop-Component {
    param([string]$Name)
    $entry = $script:entries[$Name]
    if (-not $entry) {
        Write-Host ("  [INFO] {0} n'est pas suivi." -f $Name) -ForegroundColor DarkGray
        return
    }
    $pidValue = 0
    [void][int]::TryParse([string]$entry.pid, [ref]$pidValue)
    if ($pidValue -gt 0) {
        $procState = Get-EntryProcessState -Name $Name
        if ($procState.Alive) {
            & taskkill /T /F /PID $pidValue 2>$null | Out-Null
            Start-Sleep -Milliseconds 200
            Write-Host ("  [ARRETE] {0} (PID {1})" -f $Name, $pidValue) -ForegroundColor Yellow
        } else {
            Write-Host ("  [DEJA ARRETE] {0} (PID {1})" -f $Name, $pidValue) -ForegroundColor DarkGray
        }
    }
    $script:entries.Remove($Name)
    $script:procs.Remove($Name)
    $script:skipReasons.Remove($Name)
    Save-State
}

function Stop-AllComponents {
    if ($script:entries.Count -eq 0) {
        Write-Host "Aucun processus suivi." -ForegroundColor Yellow
        return
    }
    $names = @($script:entries.Keys)
    foreach ($name in $names) {
        Stop-Component -Name $name
    }
    $script:entries = @{}
    $script:procs = @{}
    $script:skipReasons = @{}
    Remove-Item -Path $StateFile -Force -ErrorAction SilentlyContinue
}

function Import-EnvFile {
    if ($script:envLoaded) { return }
    Import-ImmoGestEnv -RepoRoot $ProjectRoot -ExtraFiles @($EnvFilePath)
    Initialize-ImmoGestEnvDefaults
    Ensure-ImmoGestDataDirs -RepoRoot $ProjectRoot
    $uploadDir = [Environment]::GetEnvironmentVariable("UPLOAD_STORAGE_DIR", "Process")
    if ($uploadDir -and -not [System.IO.Path]::IsPathRooted($uploadDir)) {
        $resolved = Join-Path $ProjectRoot ($uploadDir -replace "^\./", "")
        [Environment]::SetEnvironmentVariable("UPLOAD_STORAGE_DIR", $resolved, "Process")
    }
    Write-Host "  [OK] Variables et defauts charges." -ForegroundColor Green
    $script:envLoaded = $true
}

function Validate-JavaHome {
    if (-not $env:JAVA_HOME) {
        throw "La variable d'environnement JAVA_HOME n'est pas definie. Veuillez la configurer pour pointer vers une installation JDK."
    }
    $javaExe = Join-Path $env:JAVA_HOME 'bin\java.exe'
    if (-not (Test-Path $javaExe)) {
        throw "java.exe introuvable dans JAVA_HOME ('$env:JAVA_HOME'). Verifiez que JAVA_HOME est correctement configure."
    }
    Write-Host "  [OK] JAVA_HOME valide : $env:JAVA_HOME" -ForegroundColor Green
}

function Initialize-Runtime {
    if ($script:runtimeReady) { return }
    Import-EnvFile
    Validate-JavaHome
    $tools = Initialize-ImmoGestTools -RepoRoot $ProjectRoot
    if (-not $tools.SelectedJdk) { throw "Aucun JDK detecte. Lancez .\scripts\setup.ps1" }
    $script:mvnCmd = $tools.MavenCommand
    $script:releaseArg = "-Dmaven.compiler.release=$($tools.CompilerRelease)"
    $script:javaExe = Join-Path $env:JAVA_HOME 'bin\java.exe'
    $script:runtimeReady = $true
}

function Invoke-Maven {
    param([string[]]$Arguments)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & $script:mvnCmd @Arguments 2>&1 | Out-Host
    $code = $LASTEXITCODE
    $ErrorActionPreference = $prev
    return $code
}

function Test-Preflight {
    param([object[]]$Services = @(), [switch]$IncludeE1)
    if (-not $script:envLoaded) { Import-EnvFile }
    $requiredBy = @{}
    foreach ($svc in $Services) {
        $vars = $requirements[$svc.Name]
        if (-not $vars) { continue }
        foreach ($var in $vars) {
            if (-not $requiredBy.ContainsKey($var)) { $requiredBy[$var] = @() }
            $requiredBy[$var] += $svc.Name
        }
    }
    if ($IncludeE1) {
        foreach ($var in @('NEON_CORE_DB_URL', 'NEON_CORE_DB_USER', 'NEON_CORE_DB_PASSWORD')) {
            if (-not $requiredBy.ContainsKey($var)) { $requiredBy[$var] = @() }
            $requiredBy[$var] += 'e1-wildfly'
        }
    }
    if ($requiredBy.Count -eq 0) { return 0 }
    Write-Host "=== Verification des variables d'environnement ===" -ForegroundColor Cyan
    $warnings = 0
    $placeholderRegex = '(?i)(ep-example|YOUR-INSTANCE|CHANGE_ME|USER:PASSWORD|example\.clerk\.accounts\.dev|cluster0\.example)'
    foreach ($var in ($requiredBy.Keys | Sort-Object)) {
        $val = [Environment]::GetEnvironmentVariable($var, 'Process')
        $users = $requiredBy[$var] -join ', '
        if ([string]::IsNullOrWhiteSpace($val)) {
            Write-Host ("  [ATTENTION] {0} absent - requis par : {1}" -f $var, $users) -ForegroundColor Yellow
            $warnings++
        } elseif ($val -match $placeholderRegex) {
            Write-Host ("  [ATTENTION] {0} contient une valeur d'exemple/placeholder - requis par : {1}" -f $var, $users) -ForegroundColor Yellow
            $warnings++
        }
    }
    if ($warnings -eq 0) {
        Write-Host "  [OK] Variables requises presentes." -ForegroundColor Green
    } else {
        Write-Host "  Les services concernes risquent de demarrer puis echouer (voir logs)." -ForegroundColor Yellow
    }
    return $warnings
}

function Test-E3BytecodeNeedsRebuild {
    param([object[]]$Services)
    $runtimeMajor = Get-JavaMajorVersion -JavaExe $script:javaExe
    $maxClass = Get-MaxClassFileVersionForJavaMajor -JavaMajor $runtimeMajor
    if ($maxClass -le 0) { return $null }

    foreach ($svc in $Services) {
        if (-not $svc.Module -or -not $svc.Main) { continue }
        $modDir = Join-Path $ProjectRoot "microservices-integration\$($svc.Module)"
        $classPath = Convert-MainClassToClassFilePath -ModuleDir $modDir -MainClass $svc.Main
        $classVersion = Get-ClassFileMajorVersion -ClassFilePath $classPath
        if ($classVersion -gt $maxClass) {
            $compiledJava = Get-JavaMajorFromClassFileVersion -ClassFileVersion $classVersion
            return [PSCustomObject]@{ Service = $svc.Name; CompiledJava = $compiledJava; RuntimeJava = $runtimeMajor }
        }
    }
    return $null
}

function Build-E3Modules {
    param([object[]]$Services)
    $moduleNames = @($Services | ForEach-Object { $_.Module } | Sort-Object -Unique)
    if ($moduleNames.Count -eq 0) { return $true }
    $moduleList = ($moduleNames | ForEach-Object { "microservices-integration/$_" }) -join ','
    $bytecodeMismatch = Test-E3BytecodeNeedsRebuild -Services $Services

    if ($bytecodeMismatch) {
        Write-Host ("=== RECOMPILATION E3 OBLIGATOIRE : bytecode Java {0} (service {1}) > JAVA_HOME {2} ===" -f `
            $bytecodeMismatch.CompiledJava, $bytecodeMismatch.Service, $bytecodeMismatch.RuntimeJava) -ForegroundColor Yellow
        Write-Host "  Astuce : installez JDK $($bytecodeMismatch.CompiledJava) (.\scripts\setup.ps1) ou relancez sans -SkipBuild." -ForegroundColor DarkGray
        $SkipBuild = $false # Force recompilation
    }

    if (-not $SkipBuild) {
        Write-Host "=== Compilation Maven E3 (clean install) : $($moduleNames -join ', ') ===" -ForegroundColor Cyan
        $code = Invoke-Maven -Arguments @('-q', '-pl', $moduleList, 'clean', 'install', '-DskipTests', $script:releaseArg)
        if ($code -ne 0) {
            Write-Host "Echec de la compilation E3 (code $code)." -ForegroundColor Red
            return $false
        }
        $postBuildMismatch = Test-E3BytecodeNeedsRebuild -Services $Services
        if ($postBuildMismatch) {
            Write-Host ("Echec : bytecode E3 toujours incompatible apres compilation. Service {0} est Java {1}, JAVA_HOME est Java {2}." -f `
                $postBuildMismatch.Service, $postBuildMismatch.CompiledJava, $postBuildMismatch.RuntimeJava) -ForegroundColor Red
            Write-Host "  Verifiez release Maven ($($script:releaseArg)) et le JDK selectionne par resolve-tools.ps1." -ForegroundColor Yellow
            return $false
        }
    } else {
        Write-Host "=== Compilation E3 ignoree (-SkipBuild) ===" -ForegroundColor DarkGray
    }
    Write-Host "=== Calcul des classpaths d'execution E3 ===" -ForegroundColor Cyan
    $code = Invoke-Maven -Arguments @('-q', '-pl', $moduleList, 'org.apache.maven.plugins:maven-dependency-plugin:3.11.0:build-classpath', '-Dmdep.outputFile=target/runtime-classpath.txt', '-DincludeScope=runtime', $script:releaseArg)
    if ($code -ne 0) {
        Write-Host "Echec de la generation des classpaths E3 (code $code)." -ForegroundColor Red
        return $false
    }
    foreach ($mod in $moduleNames) {
        $cpFile = Join-Path $ProjectRoot "microservices-integration\$mod\target\runtime-classpath.txt"
        if (-not (Test-Path $cpFile)) {
            Write-Host "Classpath manquant pour $mod ($cpFile)." -ForegroundColor Red
            return $false
        }
    }
    return $true
}

function Start-TrackedProcess {
    param($Component, [string]$FilePath, [string[]]$ArgumentList, [string]$WorkingDirectory)
    Ensure-ProcessDirs
    $logOut = Join-Path $LogDir "$($Component.Name).out.log"
    $logErr = Join-Path $LogDir "$($Component.Name).err.log"
    Remove-Item -Path $logOut, $logErr -Force -ErrorAction SilentlyContinue
    $proc = Start-Process -FilePath $FilePath -ArgumentList $ArgumentList -WorkingDirectory $WorkingDirectory -RedirectStandardOutput $logOut -RedirectStandardError $logErr -PassThru -WindowStyle Hidden
    $script:procs[$Component.Name] = $proc
    $entry = [PSCustomObject]@{
        name = $Component.Name; type = $Component.Type; pid = $proc.Id; port = $Component.Port
        url = $Component.Url; logOut = $logOut; logErr = $logErr
        startedAt = [DateTimeOffset]::Now.ToUnixTimeSeconds()
    }
    $script:entries[$Component.Name] = $entry
    $script:skipReasons.Remove($Component.Name)
    Save-State
    return $entry
}

function Start-E3JavaProcess {
    param($Service)
    $modDir = Join-Path $ProjectRoot "microservices-integration\$($Service.Module)"
    $classesDir = Join-Path $modDir 'target\classes'
    $cpFile = Join-Path $modDir 'target\runtime-classpath.txt'
    if (-not (Test-Path $classesDir)) { throw "classes absentes ($classesDir) - relancez sans -SkipBuild" }
    if (-not (Test-Path $cpFile)) { throw "classpath absent ($cpFile)" }
    $deps = (Get-Content -Path $cpFile -Raw -Encoding UTF8).Trim()
    $classpath = $classesDir + ';' + $deps
    $javaArgs = @('-Dfile.encoding=UTF-8', '-cp', ('"' + $classpath + '"'), $Service.Main)
    if ($Service.ExtraArgs -and $Service.ExtraArgs.Count -gt 0) { $javaArgs += $Service.ExtraArgs }
    return (Start-TrackedProcess -Component $Service -FilePath $script:javaExe -ArgumentList $javaArgs -WorkingDirectory $ProjectRoot)
}

function Start-E3Group {
    param([object[]]$Services)
    if (-not $Services -or $Services.Count -eq 0) { return }
    Initialize-Runtime
    $toStart = New-Object System.Collections.ArrayList
    foreach ($svc in $Services) {
        $procState = Get-EntryProcessState -Name $svc.Name
        if ($procState.Alive) {
            Write-Host ("  [DEJA ACTIF] {0} (PID {1})" -f $svc.Name, $script:entries[$svc.Name].pid) -ForegroundColor DarkGray
            continue
        }
        if (Test-PortListening -Port $svc.Port) {
            Write-Host ("  [SKIP] {0} : port {1} deja utilise." -f $svc.Name, $svc.Port) -ForegroundColor Yellow
            $script:skipReasons[$svc.Name] = "port $($svc.Port) deja utilise"
            continue
        }
        [void]$toStart.Add($svc)
    }
    if ($toStart.Count -eq 0) { return }
    $requested = @($toStart.ToArray())
    [void](Test-Preflight -Services $requested)
    if (-not (Build-E3Modules -Services $requested)) {
        foreach ($svc in $requested) { $script:skipReasons[$svc.Name] = 'compilation/classpath en echec' }
        return
    }
    Write-Host "=== Demarrage des microservices E3 ===" -ForegroundColor Cyan
    foreach ($svc in $requested) {
        try {
            $entry = Start-E3JavaProcess -Service $svc
            Write-Host ("  [START] {0} (PID {1}, port {2})" -f $svc.Name, $entry.pid, $svc.Port) -ForegroundColor Green
        } catch {
            Write-Host ("  [ECHEC] {0} : {1}" -f $svc.Name, $_.Exception.Message) -ForegroundColor Red
            $script:skipReasons[$svc.Name] = $_.Exception.Message
        }
    }
}

function Start-E1Component {
    Initialize-Runtime
    $c = $e1Component
    $procState = Get-EntryProcessState -Name $c.Name
    if ($procState.Alive) {
        Write-Host ("  [DEJA ACTIF] {0} (PID {1})" -f $c.Name, $script:entries[$c.Name].pid) -ForegroundColor DarkGray
        return
    }
    if (Test-PortListening -Port 8080) {
        $probe = Get-HttpProbe -Url $c.Url
        if ($probe.Code -ge 200 -and $probe.Code -lt 300) {
            Write-Host "  [DEJA ACTIF] e1-wildfly (hors suivi, HTTP $($probe.Code))" -ForegroundColor DarkGray
        } else {
            Write-Host "  [SKIP] e1-wildfly : port 8080 deja utilise." -ForegroundColor Yellow
            $script:skipReasons[$c.Name] = 'port 8080 deja utilise'
        }
        return
    }
    [void](Test-Preflight -Services @() -IncludeE1)
    try {
        $psExe = (Get-Process -Id $PID).Path
        if (-not $psExe) { $psExe = Join-Path $PSHOME 'powershell.exe' }
        $e1Args = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', ('"' + (Join-Path $PSScriptRoot 'start-wildfly.ps1') + '"'), '-EnvFile', ('"' + $EnvFilePath + '"'))
        if ($SkipBuild) { $e1Args += '-SkipBuild' }
        $entry = Start-TrackedProcess -Component $c -FilePath $psExe -ArgumentList $e1Args -WorkingDirectory $ProjectRoot
        Write-Host ("  [START] e1-wildfly (PID {0}, port 8080)" -f $entry.pid) -ForegroundColor Green
    } catch {
        Write-Host ("  [ECHEC] e1-wildfly : {0}" -f $_.Exception.Message) -ForegroundColor Red
        $script:skipReasons[$c.Name] = $_.Exception.Message
    }
}

function Start-UiComponent {
    $c = $uiComponent
    $procState = Get-EntryProcessState -Name $c.Name
    if ($procState.Alive) {
        Write-Host ("  [DEJA ACTIF] {0} (PID {1})" -f $c.Name, $script:entries[$c.Name].pid) -ForegroundColor DarkGray
        return
    }
    if (Test-PortListening -Port $UiPort) {
        Write-Host "  [SKIP] ui-test-e1-e3 : port $UiPort deja utilise." -ForegroundColor Yellow
        $script:skipReasons[$c.Name] = "port $UiPort deja utilise"
        return
    }
    $node = Get-Command node -ErrorAction SilentlyContinue
    $uiScript = Join-Path $ProjectRoot "test-e1-e3\server.mjs"
    if (-not $node) {
        Write-Host "  [SKIP] ui-test-e1-e3 : node introuvable." -ForegroundColor Yellow
        $script:skipReasons[$c.Name] = 'node introuvable'
        return
    }
    if (-not (Test-Path $uiScript)) {
        Write-Host "  [SKIP] ui-test-e1-e3 : $uiScript introuvable." -ForegroundColor Yellow
        $script:skipReasons[$c.Name] = 'test-e1-e3/server.mjs introuvable'
        return
    }
    $env:PORT = [string]$UiPort
    $env:E1_URL = $E1Base
    $env:GATEWAY_URL = "http://localhost:$GatewayPort"
    $env:MAINTENANCE_URL = 'http://localhost:8081'
    $env:INCIDENT_URL = 'http://localhost:8082'
    $env:RENT_URL = 'http://localhost:8083'
    $env:NOTIFICATION_URL = 'http://localhost:8084'
    $env:SOAP_URL = 'http://localhost:8085'
    try {
        $uiArgs = @(('"' + $uiScript + '"'))
        $entry = Start-TrackedProcess -Component $c -FilePath $node.Source -ArgumentList $uiArgs -WorkingDirectory $ProjectRoot
        Write-Host ("  [START] ui-test-e1-e3 (PID {0}, port {1})" -f $entry.pid, $UiPort) -ForegroundColor Green
    } catch {
        Write-Host ("  [ECHEC] ui-test-e1-e3 : {0}" -f $_.Exception.Message) -ForegroundColor Red
        $script:skipReasons[$c.Name] = $_.Exception.Message
    }
}

function Start-AllComponents {
    Initialize-Runtime
    $selected = @()
    if (-not $NoE3) {
        $selected = @($e3Components | Where-Object {
            if ($_.Group -eq 'discovery' -and $NoDiscovery) { return $false }
            if ($_.Group -eq 'gateway' -and $NoGateway) { return $false }
            return $true
        })
    }
    if ($selected.Count -gt 0) { Start-E3Group -Services $selected }
    if (-not $NoE1) { Start-E1Component }
    if (-not $NoUi) { Start-UiComponent }
}

# ------------------------------------------------------------------ statut
function Get-LogFailureHint {
    param($Entry)
    if (-not $Entry) { return $null }
    foreach ($f in @($Entry.logOut, $Entry.logErr)) {
        if (-not $f -or -not (Test-Path $f)) { continue }
        try {
            $tail = @(Get-Content -Path $f -Tail 400 -Encoding UTF8 -ErrorAction Stop)
            for ($i = $tail.Count - 1; $i -ge 0; $i--) {
                $line = $tail[$i]
                if ($line -match 'UnsupportedClassVersionError') {
                    if ($line -match 'class file version (\d+\.\d+)') {
                        return "bytecode Java trop recent (class $($Matches[1])) pour JAVA_HOME - relancez sans -SkipBuild ou installez JDK 21"
                    }
                    return 'bytecode Java trop recent pour JAVA_HOME - relancez sans -SkipBuild ou JDK 21'
                }
                if ($line -match 'ClassNotFoundException:\s*(.+)$') { return ('classe manquante: ' + $Matches[1].Trim().Replace('/', '.')) }
                if ($line -match 'NoClassDefFoundError:\s*(.+)$') { return ('classe manquante: ' + $Matches[1].Trim().Replace('/', '.')) }
                if ($line -match 'Could not resolve placeholder\s+(.+)$') { return ('variable manquante: ' + $Matches[1].Trim()) }
                if ($line -match 'Failed to configure a DataSource') { return 'datasource E3 non configuree' }
                if ($line -match 'ServiceNotFoundException:\s*(.+)$') { return ('echec deploiement: ' + $Matches[1].Trim()) }
                if ($line -match 'AmqpConnectException') { return 'RabbitMQ injoignable (localhost:5672)' }
                if ($line -match 'Web server failed to start.*?(Port \d+.*)$') { return $Matches[1].Trim() }
                if ($line -match 'Address already in use') { return 'port deja utilise' }
                if ($line -match 'ERROR:\s*(.+)$') { return $Matches[1].Trim() }
                if ($line -match 'BUILD FAILURE') { return 'build Maven en echec (voir log)' }
            }
        } catch {}
    }
    return $null
}

function Get-StatusRow {
    param($Component)
    $entry = $script:entries[$Component.Name]
    if (-not $entry) {
        if ($Component.Name -eq 'e1-wildfly' -and (Test-PortListening -Port 8080)) {
            $probe = Get-HttpProbe -Url $Component.Url
            if ($probe.Code -ge 200 -and $probe.Code -lt 300) {
                return [PSCustomObject]@{ Pid = '-'; State = 'UP'; Detail = "HTTP $($probe.Code) (hors suivi)"; Uptime = '-'; Color = 'Green' }
            }
            if ($probe.Responded) {
                return [PSCustomObject]@{ Pid = '-'; State = 'WARN'; Detail = "HTTP $($probe.Code) (hors suivi)"; Uptime = '-'; Color = 'Yellow' }
            }
        }
        return [PSCustomObject]@{ Pid = '-'; State = 'NON DEMARRE'; Detail = '-'; Uptime = '-'; Color = 'DarkGray' }
    }
    $procState = Get-EntryProcessState -Name $Component.Name
    $pidText = if ($procState.Pid -gt 0) { [string]$procState.Pid } else { '-' }
    $uptime = '-'
    $startedUnix = 0L
    if ($entry.startedAt) {
        try { $startedUnix = [long]$entry.startedAt } catch {}
    }
    if ($startedUnix -gt 0) {
        $span = (Get-Date) - [DateTimeOffset]::FromUnixTimeSeconds($startedUnix).LocalDateTime
        if ($span.TotalSeconds -lt 0) { $span = [TimeSpan]::Zero }
        if ($span.TotalHours -ge 1) { $uptime = '{0}h{1:00}m' -f [int]$span.TotalHours, $span.Minutes }
        elseif ($span.TotalMinutes -ge 1) { $uptime = '{0}m{1:00}s' -f [int]$span.TotalMinutes, $span.Seconds }
        else { $uptime = '{0}s' -f [int]$span.TotalSeconds }
    }
    if (-not $procState.Alive) {
        $hint = Get-LogFailureHint -Entry $entry
        if ($hint) {
            $detail = $hint
        } elseif ($null -ne $procState.ExitCode) {
            $detail = "processus termine (code $($procState.ExitCode))"
        } else {
            $detail = 'processus arrete'
        }
        return [PSCustomObject]@{ Pid = $pidText; State = 'ARRETE'; Detail = $detail; Uptime = '-'; Color = 'Red' }
    }
    $probe = Get-HttpProbe -Url $Component.Url
    if ($probe.Responded) {
        if ($probe.Code -ge 200 -and $probe.Code -lt 300) {
            return [PSCustomObject]@{ Pid = $pidText; State = 'UP'; Detail = "HTTP $($probe.Code)"; Uptime = $uptime; Color = 'Green' }
        }
        $warnHint = Get-LogFailureHint -Entry $entry
        $warnDetail = "HTTP $($probe.Code)"
        if ($warnHint) { $warnDetail = "$warnDetail - $warnHint" }
        return [PSCustomObject]@{ Pid = $pidText; State = 'WARN'; Detail = $warnDetail; Uptime = $uptime; Color = 'Yellow' }
    }
    return [PSCustomObject]@{ Pid = $pidText; State = 'EN COURS'; Detail = 'health pas encore pret'; Uptime = $uptime; Color = 'Yellow' }
}

function Show-StatusTable {
    Write-Host ("  {0,-2} {1,-22} {2,-4} {3,-5} {4,-8} {5,-11} {6,-60} {7}" -f '#', 'Composant', 'Type', 'Port', 'PID', 'Etat', 'Detail', 'Uptime') -ForegroundColor DarkGray
    Write-Host ("  " + ('-' * 129)) -ForegroundColor DarkGray
    $i = 1
    foreach ($c in $components) {
        $row = Get-StatusRow -Component $c
        $detail = if ($row.Detail.Length -gt 60) { $row.Detail.Substring(0, 57) + '...' } else { $row.Detail }
        Write-Host ("  {0,-2} {1,-22} {2,-4} {3,-5} {4,-8} {5,-11} {6,-60} {7}" -f $i, $c.Name, $c.Type, $c.Port, $row.Pid, $row.State, $detail, $row.Uptime) -ForegroundColor $row.Color
        $i++
    }
}

function Show-LiveStatus {
    if ([Console]::IsInputRedirected) {
        Show-StatusTable
        return
    }
    while ($true) {
        Clear-Host
        Write-Host "=== ImmoGest - SUIVI EN DIRECT $(Get-Date -Format 'HH:mm:ss') ===" -ForegroundColor Magenta
        Write-Host "Rafraichissement toutes les 2s - [Entree] ou [q] pour revenir au menu" -ForegroundColor DarkGray
        Show-StatusTable
        $deadline = (Get-Date).AddSeconds(2)
        $leave = $false
        while ((Get-Date) -lt $deadline) {
            try {
                if ([Console]::KeyAvailable) {
                    $key = [Console]::ReadKey($true)
                    if ($key.Key -eq [ConsoleKey]::Enter -or $key.Key -eq [ConsoleKey]::Escape -or $key.Key -eq [ConsoleKey]::Q) {
                        $leave = $true
                        break
                    }
                }
            } catch {
                return
            }
            Start-Sleep -Milliseconds 100
        }
        if ($leave) { return }
    }
}

function Show-LogsMenu {
    Write-Host "`n--- Logs par composant ---" -ForegroundColor Cyan
    $i = 1
    foreach ($c in $components) {
        $entry = $script:entries[$c.Name]
        $info = if ($entry -and (Test-Path $entry.logOut)) { [string]$entry.logOut } else { '(aucun log)' }
        Write-Host ("  [{0,2}] {1,-22} {2}" -f $i, $c.Name, $info)
        $i++
    }
    $sel = Read-Host "Numero du composant (0 = retour)"
    if ($null -eq $sel) { return }
    $n = 0
    if (-not [int]::TryParse($sel.Trim(), [ref]$n) -or $n -le 0 -or $n -gt $components.Count) { return }
    $comp = $components[$n - 1]
    $entry = $script:entries[$comp.Name]
    if (-not $entry) {
        Write-Host "Aucun log pour $($comp.Name)." -ForegroundColor Yellow
        Start-Sleep -Milliseconds 800
        return
    }
    Write-Host "--- stdout : $($entry.logOut) ---" -ForegroundColor Cyan
    if (Test-Path $entry.logOut) {
        Get-Content -Path $entry.logOut -Tail 40 -Encoding UTF8 | ForEach-Object { Write-Host $_ }
    } else { Write-Host '(absent)' -ForegroundColor DarkGray }
    Write-Host "--- stderr : $($entry.logErr) ---" -ForegroundColor Cyan
    if ((Test-Path $entry.logErr) -and ((Get-Item $entry.logErr).Length -gt 0)) {
        Get-Content -Path $entry.logErr -Tail 20 -Encoding UTF8 | ForEach-Object { Write-Host $_ }
    } else { Write-Host '(vide)' -ForegroundColor DarkGray }
    [void](Read-Host "Entree pour revenir au menu")
}

function Show-StopMenu {
    Show-StatusTable
    $sel = Read-Host "Numero(s) a arreter (ex: 1,3), 'a' = tout, 0 = retour"
    if ($null -eq $sel) { return }
    $sel = $sel.Trim().ToLower()
    if ($sel -eq '' -or $sel -eq '0') { return }
    if ($sel -eq 'a' -or $sel -eq 'all' -or $sel -eq 'tous') {
        Stop-AllComponents
        return
    }
    $indices = @()
    foreach ($tok in ($sel -split '[,\s;]+')) {
        $n = 0
        if ([int]::TryParse($tok, [ref]$n) -and $n -ge 1 -and $n -le $components.Count) { $indices += $n }
    }
    if ($indices.Count -eq 0) {
        Write-Host "Selection invalide." -ForegroundColor Yellow
        Start-Sleep -Milliseconds 800
        return
    }
    foreach ($n in ($indices | Sort-Object -Unique)) {
        Stop-Component -Name $components[$n - 1].Name
    }
}

function Show-MicroserviceMenu {
    while ($true) {
        Write-Host "`n--- Microservices E3 (choix) ---" -ForegroundColor Cyan
        Write-Host "  [a] Tous les microservices E3"
        $i = 1
        foreach ($svc in $e3Components) {
            $row = Get-StatusRow -Component $svc
            Write-Host ("  [{0}] {1,-24} port {2,-5} {3}" -f $i, $svc.Name, $svc.Port, $row.State)
            $i++
        }
        Write-Host "  [0] Retour"
        $sel = Read-Host "Choix (ex: 1,3,4 ou a)"
        if ($null -eq $sel) { return }
        $sel = $sel.Trim().ToLower()
        if ($sel -eq '' -or $sel -eq '0') { return }
        if ($sel -eq 'a' -or $sel -eq 'all' -or $sel -eq 'tous') {
            Start-E3Group -Services $e3Components
            return
        }
        $indices = @()
        foreach ($tok in ($sel -split '[,\s;]+')) {
            $n = 0
            if ([int]::TryParse($tok, [ref]$n) -and $n -ge 1 -and $n -le $e3Components.Count) { $indices += $n }
        }
        if ($indices.Count -eq 0) {
            Write-Host "Selection invalide." -ForegroundColor Yellow
            continue
        }
        $chosen = @($indices | Sort-Object -Unique | ForEach-Object { $e3Components[$_ - 1] })
        Start-E3Group -Services $chosen
        return
    }
}

# ------------------------------------------------------------------ attente / one-shot
function Wait-ServiceHealth {
    param([string]$Name, [string]$Url, [int]$TimeoutSeconds)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    $healthyProbes = 0
    $lastHttpCode = 0
    while ((Get-Date) -lt $deadline) {
        $procState = Get-EntryProcessState -Name $Name
        if ($procState.Exists -and -not $procState.Alive) {
            $detail = if ($null -ne $procState.ExitCode) { "processus termine (code $($procState.ExitCode))" } else { 'processus termine' }
            return [PSCustomObject]@{ State = 'FAIL'; Status = 0; Detail = $detail; Url = $Url }
        }
        $probe = Get-HttpProbe -Url $Url
        if ($probe.Code -ge 200 -and $probe.Code -lt 300) {
            $healthyProbes++
            if ($healthyProbes -ge 2) {
                return [PSCustomObject]@{ State = 'OK'; Status = $probe.Code; Detail = ''; Url = $Url }
            }
        } else {
            $healthyProbes = 0
            if ($probe.Responded) { $lastHttpCode = $probe.Code }
        }
        Start-Sleep -Milliseconds 800
    }
    if ($lastHttpCode -gt 0) {
        return [PSCustomObject]@{ State = 'WARN'; Status = $lastHttpCode; Detail = "endpoint joignable mais HTTP $lastHttpCode"; Url = $Url }
    }
    return [PSCustomObject]@{ State = 'FAIL'; Status = 0; Detail = "delai depasse (${TimeoutSeconds}s)"; Url = $Url }
}

function Write-HealthResult {
    param([string]$Name, $Health)
    $color = if ($Health.State -eq 'OK') { 'Green' } elseif ($Health.State -eq 'WARN') { 'Yellow' } else { 'Red' }
    $detail = if ($Health.Status -gt 0) { "HTTP $($Health.Status)" } else { $Health.Detail }
    Write-Host ("  [{0,-5}] {1,-22} {2}" -f $Health.State, $Name, $detail) -ForegroundColor $color
}

function Invoke-OneShot {
    Write-Host "`n=== Mode one-shot : E1 + E3 + console ===" -ForegroundColor Cyan
    Initialize-Runtime
    $selectedE3 = @()
    if (-not $NoE3) {
        $selectedE3 = @($e3Components | Where-Object {
            if ($_.Group -eq 'discovery' -and $NoDiscovery) { return $false }
            if ($_.Group -eq 'gateway' -and $NoGateway) { return $false }
            return $true
        })
    }
    $intended = New-Object System.Collections.ArrayList
    if ($selectedE3.Count -gt 0) {
        Start-E3Group -Services $selectedE3
        foreach ($svc in $selectedE3) { [void]$intended.Add($svc) }
    }
    if (-not $NoE1) {
        Start-E1Component
        [void]$intended.Add($e1Component)
    }
    if (-not $NoUi) {
        Start-UiComponent
        [void]$intended.Add($uiComponent)
    }

    $health = @{}
    Write-Host "`n=== Attente de disponibilite ===" -ForegroundColor Cyan
    foreach ($c in $intended) {
        if (-not $script:entries.ContainsKey($c.Name)) { continue }
        $timeout = if ($c.Type -eq 'E1') { $E1TimeoutSeconds } elseif ($c.Type -eq 'UI') { 20 } else { $E3TimeoutSeconds }
        $h = Wait-ServiceHealth -Name $c.Name -Url $c.Url -TimeoutSeconds $timeout
        $health[$c.Name] = $h
        Write-HealthResult -Name $c.Name -Health $h
    }

    Write-Host "`n===================== RESUME =====================" -ForegroundColor Magenta
    $anyFailed = $false
    foreach ($c in $intended) {
        $entry = $script:entries[$c.Name]
        if (-not $entry) {
            if ($c.Name -eq 'e1-wildfly' -and (Test-PortListening -Port 8080)) {
                $probe = Get-HttpProbe -Url $c.Url
                if ($probe.Code -ge 200 -and $probe.Code -lt 300) {
                    Write-Host ("  [OK   ] {0,-22} {1,-42} HTTP {2} (hors suivi)" -f $c.Name, $c.Url, $probe.Code) -ForegroundColor Green
                    continue
                }
            }
            $reason = if ($script:skipReasons.ContainsKey($c.Name)) { $script:skipReasons[$c.Name] } else { 'non demarre' }
            Write-Host ("  [SKIP ] {0,-22} {1,-42} {2}" -f $c.Name, $c.Url, $reason) -ForegroundColor Yellow
            continue
        }
        $h = $health[$c.Name]
        if (-not $h) { $h = [PSCustomObject]@{ State = 'WARN'; Status = 0; Detail = 'non verifie'; Url = $c.Url } }
        if ($h.State -eq 'FAIL') { $anyFailed = $true }
        $color = if ($h.State -eq 'OK') { 'Green' } elseif ($h.State -eq 'WARN') { 'Yellow' } else { 'Red' }
        $label = switch ($h.State) { 'OK' { 'OK' } 'WARN' { 'WARN' } default { 'ECHEC' } }
        $detail = if ($h.Status -gt 0) { "HTTP $($h.Status)" } else { $h.Detail }
        Write-Host ("  [{0,-5}] {1,-22} {2,-42} {3}" -f $label, $c.Name, $c.Url, $detail) -ForegroundColor $color
    }
    Write-Host "`nLogs : $LogDir" -ForegroundColor Cyan
    if (-not $NoUi -and $script:entries.ContainsKey($uiComponent.Name)) {
        Write-Host "Console de test : $UiUrl" -ForegroundColor Green
    }
    Write-Host "Arreter tout   : .\scripts\start-all.ps1 -Stop" -ForegroundColor Cyan
    Write-Host "Rappels :" -ForegroundColor DarkGray
    Write-Host "  - E1 attend la datasource WildFly java:jboss/datasources/ImmoGestDS et les bindings JNDI E3." -ForegroundColor DarkGray
    Write-Host "  - Les services E3 valident le JWT Clerk via CLERK_ISSUER_URL (placeholder = echec au demarrage)." -ForegroundColor DarkGray
    if ($anyFailed) { return 1 }
    return 0
}

# ------------------------------------------------------------------ menu interactif
function Show-MainMenu {
    while ($true) {
        Write-Host ""
        Write-Host "===================== STATUT =====================" -ForegroundColor Magenta
        Show-StatusTable
        Write-Host ""
        Write-Host "===================== MENU =======================" -ForegroundColor Cyan
        Write-Host "  [1] Tout demarrer (E1 main + E3 + console HTML test)"
        Write-Host "  [2] Demarrer E1 uniquement (WildFly / main)"
        Write-Host "  [3] Demarrer des microservices E3 (choix)"
        Write-Host "  [4] Demarrer la console HTML de test"
        Write-Host "  [5] Suivre le statut en direct (live)"
        Write-Host "  [6] Rafraichir le statut"
        Write-Host "  [7] Voir les logs"
        Write-Host "  [8] Arreter un ou plusieurs services"
        Write-Host "  [9] Tout arreter"
        Write-Host "  [0] Quitter (laisse les services tourner)"
        $choice = Read-Host "Choix"
        if ($null -eq $choice) { return }
        switch ($choice.Trim().ToLower()) {
            '1' { Start-AllComponents }
            '2' { Start-E1Component }
            '3' { Show-MicroserviceMenu }
            '4' { Start-UiComponent }
            '5' { Show-LiveStatus }
            '6' { }
            '7' { Show-LogsMenu }
            '8' { Show-StopMenu }
            '9' { Stop-AllComponents }
            '0' { return }
            default {
                Write-Host "Choix invalide." -ForegroundColor Yellow
                Start-Sleep -Milliseconds 700
            }
        }
    }
}

# ------------------------------------------------------------------ dispatch
Ensure-ProcessDirs
Load-State

if ($Stop) {
    Write-Host "=== Arret des processus ImmoGest suivis ===" -ForegroundColor Cyan
    Stop-AllComponents
    exit 0
}

if ($Status) {
    Show-StatusTable
    exit 0
}

$oneShot = $All -or $NoE1 -or $NoE3 -or $NoDiscovery -or $NoGateway -or $NoUi

Push-Location $ProjectRoot
try {
    Initialize-Runtime
    if ($oneShot) {
        $exitCode = Invoke-OneShot
        exit $exitCode
    } else {
        Write-Host "ImmoGest CLI - E1 / E3 / console de test" -ForegroundColor Magenta
        Show-MainMenu
        exit 0
    }
} catch {
    Write-Host "`nErreur : $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "Utilisez .\scripts\start-all.ps1 -Stop pour arreter les processus deja lances." -ForegroundColor Yellow
    exit 1
} finally {
    Pop-Location
}



