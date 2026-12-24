# ==============================================================================
# ImmoGest (E3) — Lanceur centralise de tous les tests Java (*Test.java)
# Usage : .\microservices-integration\run-tests.ps1
# ==============================================================================
$ErrorActionPreference = "Stop"

$E3Root = $PSScriptRoot
$RepoRoot = Split-Path -Parent $E3Root
Push-Location $RepoRoot
. "$RepoRoot\scripts\resolve-tools.ps1"

try {
    $tools = Initialize-ImmoGestTools -RepoRoot $RepoRoot
    if (-not $tools.SelectedJdk) {
        Write-Host "Aucun JDK detecte. Lancez .\scripts\setup.ps1" -ForegroundColor Red
        exit 1
    }

    $mvnCmd = $tools.MavenCommand
    $releaseArg = "-Dmaven.compiler.release=$($tools.CompilerRelease)"

    Write-Host "`n============================================================" -ForegroundColor Magenta
    Write-Host "  ImmoGest E3 - Compilation & Execution des tests Java (F-xx)" -ForegroundColor Magenta
    Write-Host "============================================================`n" -ForegroundColor Magenta

    $prevPref = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & $mvnCmd -pl microservices-integration/tests -am install -DskipTests $releaseArg -q 2>&1 | Out-Null
    $compileExit = $LASTEXITCODE
    $ErrorActionPreference = $prevPref

    if ($compileExit -ne 0) {
        Write-Host "Echec de la compilation des modules E3 / tests." -ForegroundColor Red
        & $mvnCmd -pl microservices-integration/tests -am install -DskipTests $releaseArg
        exit $compileExit
    }

    $testDir = "$E3Root\tests\src\test\java\com\immogest\ms\tests"
    $testFiles = Get-ChildItem -Path $testDir -Filter "*Test.java" | Sort-Object Name
    if (-not $testFiles) {
        Write-Host "Aucun fichier *Test.java trouve dans $testDir" -ForegroundColor Yellow
        exit 0
    }

    $failed = 0
    foreach ($file in $testFiles) {
        $testName = [System.IO.Path]::GetFileNameWithoutExtension($file.Name)
        Write-Host "------------------------------------------------------------" -ForegroundColor Cyan
        Write-Host "  Test de $testName ($($file.Name))" -ForegroundColor Cyan
        Write-Host "------------------------------------------------------------" -ForegroundColor Cyan

        $prevPref = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        $output = & $mvnCmd -pl microservices-integration/tests test "-Dtest=$testName" $releaseArg 2>&1 | Out-String
        $exitCode = $LASTEXITCODE
        $ErrorActionPreference = $prevPref

        foreach ($line in ($output -split "`r?`n")) {
            if ($line -match '^\[COND-OK\]\s*(.+)$') {
                Write-Host "    [OK] $($Matches[1])" -ForegroundColor Green
            } elseif ($line -match '^\[COND-FAIL\]\s*(.+)$') {
                Write-Host "    [ECHEC] $($Matches[1])" -ForegroundColor Red
            }
        }

        $matchesList = [regex]::Matches($output, 'Tests run:\s*(\d+),\s*Failures:\s*(\d+),\s*Errors:\s*(\d+),\s*Skipped:\s*(\d+)')
        if ($matchesList.Count -gt 0) {
            $last = $matchesList[$matchesList.Count - 1]
            $run = $last.Groups[1].Value; $fail = $last.Groups[2].Value
            $err = $last.Groups[3].Value; $skip = $last.Groups[4].Value
        } else {
            $run = "?"; $fail = "?"; $err = "?"; $skip = "?"
        }

        if ($exitCode -eq 0) {
            Write-Host "  [BILAN $testName] $run/$run conditions passees (0 echec, 0 erreur)`n" -ForegroundColor Green
        } else {
            if (-not ($output -match '\[COND-FAIL\]')) {
                Write-Host $output
            }
            Write-Host "  [BILAN $testName] ECHEC ($run tests, $fail echec, $err erreur)`n" -ForegroundColor Red
            $failed++
        }
    }

    Write-Host "============================================================" -ForegroundColor Magenta
    if ($failed -eq 0) {
        Write-Host "  BILAN E3 : Tous les fichiers de test ($($testFiles.Count)/$($testFiles.Count)) sont PASSES !" -ForegroundColor Green
        exit 0
    } else {
        Write-Host "  BILAN E3 : $failed fichier(s) de test en ECHEC sur $($testFiles.Count)." -ForegroundColor Red
        exit 1
    }
} finally {
    Pop-Location
}
