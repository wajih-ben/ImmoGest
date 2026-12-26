# ==============================================================================
# Detection du JDK et de Maven deja installes sur le PC
# ==============================================================================

function Get-JavaMajorVersion {
    param([string]$JavaExe)

    if (-not $JavaExe) { return 0 }

    $previous = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        $out = & $JavaExe -version 2>&1 | Out-String
    } catch {
        return 0
    } finally {
        $ErrorActionPreference = $previous
    }

    if ($out -match 'version "1\.(\d+)') { return [int]$Matches[1] }
    if ($out -match 'version "(\d+)') { return [int]$Matches[1] }
    return 0
}

function Get-JavaVersionLabel {
    param([string]$JavaExe)

    $previous = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        $out = & $JavaExe -version 2>&1 | Out-String
    } catch {
        return "inconnue"
    } finally {
        $ErrorActionPreference = $previous
    }

    if ($out -match 'version "([^"]+)"') { return $Matches[1] }
    return "inconnue"
}

function Add-DetectedJdk {
    param(
        [Parameter(Mandatory = $true)]
        [AllowEmptyCollection()]
        [System.Collections.Generic.List[object]]$Jdks,
        [string]$JavaHome
    )

    if ([string]::IsNullOrWhiteSpace($JavaHome)) { return }

    $normalized = $JavaHome.Trim().Trim('"').TrimEnd('\', '/')
    if ($normalized -match '[\\/]bin[\\/](java|javac)(\.exe)?$') {
        $normalized = Split-Path (Split-Path $normalized -Parent) -Parent
    } elseif ((Split-Path $normalized -Leaf) -eq "bin") {
        $normalized = Split-Path $normalized -Parent
    }

    $javaExe = Join-Path $normalized "bin\java.exe"
    $javacExe = Join-Path $normalized "bin\javac.exe"
    if (-not (Test-Path $javaExe) -or -not (Test-Path $javacExe)) { return }

    $resolved = (Resolve-Path $normalized).Path
    foreach ($existing in $Jdks) {
        if ($existing.Home -eq $resolved) { return }
    }

    $major = Get-JavaMajorVersion -JavaExe $javaExe
    if ($major -le 0) { return }

    $Jdks.Add([PSCustomObject]@{
        Home         = $resolved
        MajorVersion = $major
        Version      = Get-JavaVersionLabel -JavaExe $javaExe
    }) | Out-Null
}

function Find-InstalledJdks {
    $jdks = New-Object 'System.Collections.Generic.List[object]'

    foreach ($scope in @("Process", "User", "Machine")) {
        Add-DetectedJdk -Jdks $jdks -JavaHome ([Environment]::GetEnvironmentVariable("JAVA_HOME", $scope))
    }

    foreach ($commandName in @("javac", "java")) {
        $command = Get-Command $commandName -ErrorAction SilentlyContinue
        if ($command -and $command.Source) {
            Add-DetectedJdk -Jdks $jdks -JavaHome $command.Source
        }
    }

    $searchRoots = @(
        "${env:ProgramFiles}\Java",
        "${env:ProgramFiles}\Eclipse Adoptium",
        "${env:ProgramFiles}\Eclipse Foundation",
        "${env:ProgramFiles}\Microsoft",
        "${env:ProgramFiles}\Amazon Corretto",
        "${env:ProgramFiles}\Zulu",
        "${env:ProgramFiles}\BellSoft",
        "${env:ProgramFiles}\Semeru",
        "${env:ProgramFiles(x86)}\Java",
        "$env:LOCALAPPDATA\Programs\Eclipse Adoptium",
        "$env:USERPROFILE\.jdks"
    )

    foreach ($root in $searchRoots) {
        if (-not $root -or -not (Test-Path $root)) { continue }
        Add-DetectedJdk -Jdks $jdks -JavaHome $root
        Get-ChildItem -Path $root -Directory -ErrorAction SilentlyContinue | ForEach-Object {
            Add-DetectedJdk -Jdks $jdks -JavaHome $_.FullName
        }
    }

    return @($jdks | Sort-Object MajorVersion, Version)
}

function Select-AvailableJdk {
    param([object[]]$Jdks)

    if (-not $Jdks -or $Jdks.Count -eq 0) { return $null }

    $jdk21 = @($Jdks | Where-Object { $_.MajorVersion -eq 21 } | Select-Object -First 1)
    if ($jdk21.Count -gt 0) { return $jdk21[0] }

    $newer = @($Jdks | Where-Object { $_.MajorVersion -gt 21 } | Sort-Object MajorVersion | Select-Object -First 1)
    if ($newer.Count -gt 0) { return $newer[0] }

    return ($Jdks | Sort-Object MajorVersion -Descending | Select-Object -First 1)
}

function Use-Jdk {
    param([Parameter(Mandatory = $true)]$Jdk)

    $env:JAVA_HOME = $Jdk.Home
    $bin = Join-Path $Jdk.Home "bin"
    $pathParts = @($env:Path -split ';' | Where-Object { $_ -and ($_ -ne $bin) })
    $env:Path = (@($bin) + $pathParts) -join ';'
}

function Find-MavenCommand {
    param([string]$RepoRoot)

    foreach ($scope in @("Process", "User", "Machine")) {
        foreach ($varName in @("MAVEN_HOME", "M2_HOME")) {
            $mavenHome = [Environment]::GetEnvironmentVariable($varName, $scope)
            if ($mavenHome) {
                $candidate = Join-Path $mavenHome.TrimEnd('\') "bin\mvn.cmd"
                if (Test-Path $candidate) { return (Resolve-Path $candidate).Path }
            }
        }
    }

    foreach ($commandName in @("mvn.cmd", "mvn")) {
        $command = Get-Command $commandName -ErrorAction SilentlyContinue
        if ($command -and $command.Source) {
            return $command.Source
        }
    }

    $wrapper = Join-Path $RepoRoot "mvnw.cmd"
    if (Test-Path $wrapper) { return (Resolve-Path $wrapper).Path }
    return $null
}

function Get-CompilerRelease {
    param([int]$JavaMajor)

    if ($JavaMajor -ge 21) { return 21 }
    return $JavaMajor
}

function Get-ClassFileMajorVersion {
    param([Parameter(Mandatory = $true)][string]$ClassFilePath)

    if (-not (Test-Path -LiteralPath $ClassFilePath)) { return 0 }
    try {
        $stream = [System.IO.File]::OpenRead($ClassFilePath)
        try {
            $buf = New-Object byte[] 8
            if ($stream.Read($buf, 0, 8) -lt 8) { return 0 }
            if ($buf[0] -ne 0xCA -or $buf[1] -ne 0xFE -or $buf[2] -ne 0xBA -or $buf[3] -ne 0xBE) { return 0 }
            return ([int]$buf[6] -shl 8) -bor [int]$buf[7]
        } finally {
            $stream.Dispose()
        }
    } catch {
        return 0
    }
}

function Get-JavaMajorFromClassFileVersion {
    param([int]$ClassFileVersion)

    if ($ClassFileVersion -le 0) { return 0 }
    # 44 + Java major for recent releases (17 -> 61, 21 -> 65)
    return $ClassFileVersion - 44
}

function Get-MaxClassFileVersionForJavaMajor {
    param([int]$JavaMajor)

    if ($JavaMajor -le 0) { return 0 }
    return $JavaMajor + 44
}

function Convert-MainClassToClassFilePath {
    param([string]$ModuleDir, [string]$MainClass)

    $rel = ($MainClass -replace '\.', '/') + '.class'
    return Join-Path $ModuleDir ("target\classes\$rel")
}

function Initialize-ImmoGestTools {
    param([string]$RepoRoot)

    $jdks = @(Find-InstalledJdks)
    $selected = Select-AvailableJdk -Jdks $jdks
    $maven = Find-MavenCommand -RepoRoot $RepoRoot

    Write-Host "JDK detectes :" -ForegroundColor Cyan
    if ($jdks.Count -eq 0) {
        Write-Host "  (aucun JDK trouve)" -ForegroundColor Yellow
    } else {
        foreach ($jdk in $jdks) {
            Write-Host ("  - Java {0}  ({1})" -f $jdk.Version, $jdk.Home)
        }
    }

    if ($maven) {
        Write-Host "Maven detecte : $maven" -ForegroundColor Cyan
    } else {
        Write-Host "Maven introuvable (ni mvn, ni mvnw.cmd)." -ForegroundColor Red
        exit 1
    }

    if (-not $selected) {
        return [PSCustomObject]@{
            Jdks            = $jdks
            SelectedJdk     = $null
            MavenCommand    = $maven
            CompilerRelease = $null
        }
    }

    Use-Jdk -Jdk $selected
    $release = Get-CompilerRelease -JavaMajor $selected.MajorVersion
    Write-Host ("JDK utilise : Java {0}  ({1})" -f $selected.Version, $selected.Home) -ForegroundColor Green
    Write-Host ("Compilation Maven avec release {0}" -f $release) -ForegroundColor Green

    return [PSCustomObject]@{
        Jdks            = $jdks
        SelectedJdk     = $selected
        MavenCommand    = $maven
        CompilerRelease = $release
    }
}
