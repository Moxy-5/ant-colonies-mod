# Three fresh server processes. The real sandbox and normal saves are never used.
param([ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "molt-$(Get-Date -Format yyyyMMdd-HHmmss)")
$ErrorActionPreference = 'Stop'
$oldStep = $env:TERMITE_P5_MOLT
$oldFilter = $env:ANTCOLONIES_TESTS
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $root = "build/p5-molt-trip/$Name"
    if (Test-Path $root) { throw "Choose a fresh run name" }
    New-Item -Path $root -ItemType Directory | Out-Null
    foreach ($stage in 'middle','resume','verify') {
        $dest = "$root/$stage"
        $env:TERMITE_P5_MOLT = $stage
        $env:ANTCOLONIES_TESTS = '=stressP5PresoldierRestart'
        if ($stage -ne 'middle') {
            New-Item -Path "$dest/1" -ItemType Directory | Out-Null
            Copy-Item -LiteralPath "$previous/1/checkpoint" -Destination "$dest/1/world" -Recurse
            Copy-Item -LiteralPath "$dest/1/world/p5-molt.txt" -Destination "$dest/1/p5-molt.txt"
        }
        .\gradlew.bat --offline --console=plain -PtestShards=1 "-PtestShardsFolder=$dest" runGameTestShard1 *> "$dest.log"
        if ($LASTEXITCODE -or !(Select-String -Path "$dest.log" -SimpleMatch "stressp5presoldierrestart passed" -Quiet) -or !(Select-String -Path "$dest.log" -SimpleMatch 'All 1 required tests passed' -Quiet)) {
            throw "Check $dest.log"
        }
        Select-String -Path "$dest.log" -SimpleMatch '[p5-molt]' | ForEach-Object Line
        $previous = $dest
    }
} finally {
    $env:TERMITE_P5_MOLT = $oldStep
    $env:ANTCOLONIES_TESTS = $oldFilter
    Pop-Location
}
