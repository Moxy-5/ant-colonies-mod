# Start a distinct GameTest JVM per stage on a copied disposable world, never a player's save.
# Usage: .\tools\termite-p8-replay.ps1 -Lane daughter|flight [-Name fresh-tag]
param(
    [Parameter(Mandatory = $true)] [ValidateSet('daughter','flight')] [string]$Lane,
    [ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "$(Get-Date -Format yyyyMMdd-HHmmss)"
)
$ErrorActionPreference = 'Stop'
$Lane = $Lane.ToLowerInvariant()
$entries = 'ANTCOLONIES_TESTS','TERMITE_P8_DAUGHTER','TERMITE_P8_FLIGHT','TERMITE_P8_ROYAL','TERMITE_P8_FIRST_LOSS'
$previousEnvironment = @{}
foreach ($entry in $entries) {
    $previousEnvironment[$entry] = [Environment]::GetEnvironmentVariable($entry, 'Process')
}
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $root = "build/p8-$Lane-replay/$Name"
    if (Test-Path -LiteralPath $root) { throw 'Choose a fresh replay tag.' }
    New-Item -Path $root -ItemType Directory | Out-Null
    foreach ($entry in $entries) { [Environment]::SetEnvironmentVariable($entry, $null, 'Process') }
    $test = "phase8native${Lane}acrossrestart"
    $trace = "p8-$Lane-trace.nbt"
    $previousLevel = "p8-$Lane-previous-level.dat"
    $marker = "[p8-$Lane-replay]"
    $env:ANTCOLONIES_TESTS = "=$test"

    function Invoke-ReplayStage([string]$Stage, [string]$Prior = '') {
        $dest = "$root/$Stage"
        $log = "$root/$Stage.log"
        New-Item -Path "$dest/1" -ItemType Directory | Out-Null
        if ($Prior) {
            foreach ($file in 'level.dat',$trace) {
                $original = Get-Item -LiteralPath "$Prior/$file"
                if ($original.Length -eq 0) { throw "Empty checkpoint file: $original" }
            }
            Copy-Item -LiteralPath $Prior -Destination "$dest/1/world" -Recurse
            Copy-Item -LiteralPath "$Prior/$trace" -Destination "$dest/1/$trace"
            Copy-Item -LiteralPath "$Prior/level.dat" -Destination "$dest/1/$previousLevel"
            $worldHash = (Get-FileHash -LiteralPath "$dest/1/world/level.dat").Hash
            $clockHash = (Get-FileHash -LiteralPath "$dest/1/$previousLevel").Hash
            if ($worldHash -ne $clockHash) { throw 'Copied level.dat clocks differ.' }
        }
        if ($Lane -eq 'daughter') { $env:TERMITE_P8_DAUGHTER = $Stage }
        else { $env:TERMITE_P8_FLIGHT = $Stage }
        .\gradlew.bat --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 *> $log
        if ($LASTEXITCODE -or !(Select-String -LiteralPath $log -SimpleMatch "$test passed" -Quiet) -or
                !(Select-String -LiteralPath $log -SimpleMatch 'All 1 required tests passed' -Quiet) -or
                !(Select-String -LiteralPath $log -SimpleMatch $marker -Quiet)) {
            throw "Stage $Stage did not verify. Check $log"
        }
        Select-String -LiteralPath $log -SimpleMatch $marker
    }

    if ($Lane -eq 'daughter') {
        Invoke-ReplayStage 'bind'
        Invoke-ReplayStage 'king-loss' "$root/bind/1/checkpoint"
        Invoke-ReplayStage 'confirm' "$root/king-loss/1/checkpoint"
    } else {
        Invoke-ReplayStage 'flight'
        $failures = @()
        $landed = $true
        try { Invoke-ReplayStage 'land' "$root/flight/1/checkpoint" }
        catch { $failures += $_.Exception.Message; $landed = $false }
        try { Invoke-ReplayStage 'blocked-landing' "$root/flight/1/checkpoint" }
        catch { $failures += $_.Exception.Message }
        if ($landed) {
            try { Invoke-ReplayStage 'dawn' "$root/land/1/checkpoint" }
            catch { $failures += $_.Exception.Message }
        } else {
            $failures += 'Dawn not run: no verified landing checkpoint.'
        }
        if ($failures.Count -gt 0) { throw ($failures -join [Environment]::NewLine) }
    }
    Write-Output "Verified $Lane replay. World checkpoints and logs: $root"
} finally {
    foreach ($entry in $entries) {
        [Environment]::SetEnvironmentVariable($entry, $previousEnvironment[$entry], 'Process')
    }
    Pop-Location
}
