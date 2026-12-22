# Three fresh server processes. The real sandbox and normal saves are never used.
param([switch]$Royal, [ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "egg-$(Get-Date -Format yyyyMMdd-HHmmss)")
$ErrorActionPreference = 'Stop'
$oldCarrier = $env:TERMITE_EGG_CARRIER
$oldStep = $env:TERMITE_EGG_CHECK
$oldFilter = $env:ANTCOLONIES_TESTS
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $env:TERMITE_EGG_CARRIER = if ($Royal) { 'king' } else { 'worker' }
    $root = "build/egg-trip/$Name"
    if (Test-Path $root) { throw "Choose a fresh run name" }
    New-Item -Path $root -ItemType Directory | Out-Null
    foreach ($stage in 'pickup','deliver','verify') {
        $dest = "$root/$stage"
        $env:TERMITE_EGG_CHECK = $stage
        $env:ANTCOLONIES_TESTS = '=stressTrialEggRestart'
        if ($stage -ne 'pickup') {
            New-Item -Path "$dest/1" -ItemType Directory | Out-Null
            Copy-Item -LiteralPath "$previous/1/checkpoint" -Destination "$dest/1/world" -Recurse
            Copy-Item -LiteralPath "$dest/1/world/egg.txt" -Destination "$dest/1/egg.txt"
        }
        .\gradlew.bat --offline --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 *> "$dest.log"
        if ($LASTEXITCODE -or !(Select-String -Path "$dest.log" -SimpleMatch 'All 1 required tests passed' -Quiet)) {
            throw "Check $dest.log"
        }
        Select-String -Path "$dest.log" -SimpleMatch '[egg]' | ForEach-Object Line
        $previous = $dest
    }
} finally {
    $env:TERMITE_EGG_CARRIER = $oldCarrier
    $env:TERMITE_EGG_CHECK = $oldStep
    $env:ANTCOLONIES_TESTS = $oldFilter
    Pop-Location
}
