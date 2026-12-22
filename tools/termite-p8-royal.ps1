# Exact one-test process replay on disposable saved checkpoints; never use the owner's sandbox save.
param(
    [ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "royal-$(Get-Date -Format yyyyMMdd-HHmmss)",
    [ValidateSet('king','queen')] [string]$FirstLoss = 'king',
    [ValidateSet('decline','success')] [string]$Route = 'decline'
)
$ErrorActionPreference = 'Stop'
$oldStage = $env:TERMITE_P8_ROYAL
$oldFirst = $env:TERMITE_P8_FIRST_LOSS
$oldFilter = $env:ANTCOLONIES_TESTS
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $root = "build/p8-royal-replay/$Name"
    if (Test-Path $root) { throw "Choose a fresh replay tag" }
    New-Item -Path $root -ItemType Directory | Out-Null
    if ($Route -eq 'success') {
        if ($FirstLoss -ne 'king') { throw "The controlled success lane is king-first." }
        $test = 'phase8restoredpairacrossrestart'
        $stages = 'success-loss','success-raising','success-settle','success-again'
    } else {
        $test = 'phase8royallineageacrossrestart'
        $stages = 'loss','attempt','again'
    }
    $env:ANTCOLONIES_TESTS = "=$test"
    $env:TERMITE_P8_FIRST_LOSS = $FirstLoss
    $previous = $null
    foreach ($stage in $stages) {
        $env:TERMITE_P8_ROYAL = $stage
        $dest = "$root/$stage"
        $log = "$root/$stage.log"
        if ($previous) {
            New-Item -Path "$dest/1" -ItemType Directory | Out-Null
            Copy-Item -LiteralPath "$previous/1/checkpoint" -Destination "$dest/1/world" -Recurse
            Copy-Item -LiteralPath "$previous/1/checkpoint/p8-royal-trace.txt" -Destination "$dest/1/p8-royal-trace.txt"
            Copy-Item -LiteralPath "$previous/1/checkpoint/level.dat" -Destination "$dest/1/p8-previous-level.dat"
        }
        .\gradlew.bat --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 *> $log
        if ($LASTEXITCODE -or !(Select-String -Path $log -SimpleMatch "$test passed" -Quiet) -or !(Select-String -Path $log -SimpleMatch 'All 1 required tests passed' -Quiet)) {
            throw "Check $log"
        }
        Select-String -Path $log -SimpleMatch '[p8-royal]'
        $previous = $dest
    }
} finally {
    $env:TERMITE_P8_ROYAL = $oldStage
    $env:TERMITE_P8_FIRST_LOSS = $oldFirst
    $env:ANTCOLONIES_TESTS = $oldFilter
    Pop-Location
}
