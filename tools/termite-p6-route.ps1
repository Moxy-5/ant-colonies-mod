# Three fresh server processes. The real sandbox and normal saves are never used.
param([ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "route-$(Get-Date -Format yyyyMMdd-HHmmss)")
$ErrorActionPreference = 'Stop'
$oldStep = $env:TERMITE_P6_ROUTE
$oldFilter = $env:ANTCOLONIES_TESTS
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $root = "build/p6-route-trip/$Name"
    if (Test-Path $root) { throw "Choose a fresh run name" }
    New-Item -Path $root -ItemType Directory | Out-Null
    foreach ($stage in 'blocked','reopen','verify') {
        $dest = "$root/$stage"
        $env:TERMITE_P6_ROUTE = $stage
        $env:ANTCOLONIES_TESTS = '=stressPhase6RouteRestart'
        if ($stage -ne 'blocked') {
            New-Item -Path "$dest/1" -ItemType Directory | Out-Null
            Copy-Item -LiteralPath "$previous/1/checkpoint" -Destination "$dest/1/world" -Recurse
            Copy-Item -LiteralPath "$dest/1/world/p6-route.txt" -Destination "$dest/1/p6-route.txt"
        }
        .\gradlew.bat --offline --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 *> "$dest.log"
        if ($LASTEXITCODE -or !(Select-String -Path "$dest.log" -SimpleMatch "stressphase6routerestart passed" -Quiet) -or !(Select-String -Path "$dest.log" -SimpleMatch 'All 1 required tests passed' -Quiet)) {
            throw "Check $dest.log"
        }
        Select-String -Path "$dest.log" -SimpleMatch '[p6-route-replay]' | ForEach-Object Line
        $previous = $dest
    }
} finally {
    $env:TERMITE_P6_ROUTE = $oldStep
    $env:ANTCOLONIES_TESTS = $oldFilter
    Pop-Location
}
