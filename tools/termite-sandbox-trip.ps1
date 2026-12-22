# Three fresh server processes. The real sandbox and normal saves are never used.
param([ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "fork-$(Get-Date -Format yyyyMMdd-HHmmss)")
$ErrorActionPreference = 'Stop'
$oldStep = $env:TERMITE_PLOT_CHECK
$oldFilter = $env:ANTCOLONIES_TESTS
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $root = "build/plot-trip/$Name"
    if (Test-Path $root) { throw "Choose a fresh run name" }
    New-Item -Path $root -ItemType Directory | Out-Null
    foreach ($stage in 'cut','deliver','verify') {
        $dest = "$root/$stage"
        $env:TERMITE_PLOT_CHECK = $stage
        $env:ANTCOLONIES_TESTS = '=sandboxForkRecruitment'
        if ($stage -ne 'cut') {
            $env:ANTCOLONIES_TESTS = '=stressForkResume'
            New-Item -Path "$dest/1" -ItemType Directory | Out-Null
            Copy-Item -LiteralPath "$previous/1/checkpoint" -Destination "$dest/1/world" -Recurse
            Copy-Item -LiteralPath "$dest/1/world/plot.txt" -Destination "$dest/1/plot.txt"
        }
        .\gradlew.bat --offline --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 *> "$dest.log"
        if ($LASTEXITCODE -or !(Select-String -Path "$dest.log" -SimpleMatch 'All 1 required tests passed' -Quiet)) {
            throw "Check $dest.log"
        }
        Select-String -Path "$dest.log" -SimpleMatch '[plot]' | ForEach-Object Line
        $previous = $dest
    }
} finally {
    $env:TERMITE_PLOT_CHECK = $oldStep
    $env:ANTCOLONIES_TESTS = $oldFilter
    Pop-Location
}
