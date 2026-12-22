# Three fresh server processes on separate disposable copies of one saved trial.
param([ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "prey-$(Get-Date -Format yyyyMMdd-HHmmss)")
$ErrorActionPreference = 'Stop'
$oldStep = $env:TERMITE_P7_PREY
$oldFilter = $env:ANTCOLONIES_TESTS
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $root = "build/p7-prey-trip/$Name"
    if (Test-Path $root) { throw "Choose a fresh run name" }
    New-Item -Path $root -ItemType Directory | Out-Null
    $env:ANTCOLONIES_TESTS = '=stressphase7defensepreyreturnsacrossrestart'
    foreach ($stage in 'outbound','arrive','again') {
        $env:TERMITE_P7_PREY = $stage
        $dest = "$root/$stage"
        $log = "$root/$stage.log"
        if ($stage -ne 'outbound') {
            New-Item -Path "$dest/1" -ItemType Directory | Out-Null
            Copy-Item -LiteralPath "$previous/1/checkpoint" -Destination "$dest/1/world" -Recurse
            Copy-Item -LiteralPath "$dest/1/world/p7-prey-checkpoint.txt" -Destination "$dest/1/p7-prey-checkpoint.txt"
        }
        .\gradlew.bat --offline --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 *> $log
        if ($LASTEXITCODE -or !(Select-String -Path $log -SimpleMatch 'stressphase7defensepreyreturnsacrossrestart passed' -Quiet) -or !(Select-String -Path $log -SimpleMatch 'All 1 required tests passed' -Quiet)) {
            throw "Check $log"
        }
        Select-String -Path $log -Pattern '\[p7-(prey|replay)\]' | ForEach-Object Line
        $previous = $dest
    }
} finally {
    $env:TERMITE_P7_PREY = $oldStep
    $env:ANTCOLONIES_TESTS = $oldFilter
    Pop-Location
}
