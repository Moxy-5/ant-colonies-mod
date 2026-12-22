# Four fresh server processes. The real sandbox and normal saves are never used.
param([ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "major-$(Get-Date -Format yyyyMMdd-HHmmss)")
$ErrorActionPreference = 'Stop'
$oldStep = $env:TERMITE_P7_MAJOR
$oldFilter = $env:ANTCOLONIES_TESTS
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $root = "build/p7-major-trip/$Name"
    if (Test-Path $root) { throw "Choose a fresh run name" }
    New-Item -Path $root -ItemType Directory | Out-Null
    foreach ($stage in 'precursor','full','adult','verify') {
        $dest = "$root/$stage"
        $env:TERMITE_P7_MAJOR = $stage
        $env:ANTCOLONIES_TESTS = '=stressPhase7MajorRestart'
        if ($stage -ne 'precursor') {
            New-Item -Path "$dest/1" -ItemType Directory | Out-Null
            Copy-Item -LiteralPath "$previous/1/checkpoint" -Destination "$dest/1/world" -Recurse
            Copy-Item -LiteralPath "$dest/1/world/p7-major.txt" -Destination "$dest/1/p7-major.txt"
        }
        .\gradlew.bat --offline --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 *> "$dest.log"
        if ($LASTEXITCODE -or !(Select-String -Path "$dest.log" -SimpleMatch "stressphase7majorrestart passed" -Quiet) -or !(Select-String -Path "$dest.log" -SimpleMatch 'All 1 required tests passed' -Quiet)) {
            throw "Check $dest.log"
        }
        Select-String -Path "$dest.log" -SimpleMatch '[p7-major-replay]' | ForEach-Object Line
        $previous = $dest
    }
} finally {
    $env:TERMITE_P7_MAJOR = $oldStep
    $env:ANTCOLONIES_TESTS = $oldFilter
    Pop-Location
}
