param([string]$Tag = "comb-$(Get-Date -Format yyyyMMdd-HHmmss)")
$ErrorActionPreference = 'Stop'
if ($Tag -notmatch '^[A-Za-z0-9_-]+$') { throw 'Choose an alphanumeric replay tag' }
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $root = "build/p8-comb-replay/$Tag"
    if (Test-Path $root) { throw 'Choose a fresh replay tag' }
    New-Item -ItemType Directory -Path $root | Out-Null
    $env:ANTCOLONIES_TESTS = '=phase8firstcombacrossrestart'
    $previous = ''
    foreach ($stage in @('dormant', 'pack', 'again')) {
        $env:TERMITE_P8_COMB = $stage
        $dest = "$root/$stage"
        $log = "$root/$stage.log"
        if ($previous) {
            $checkpoint = "$previous/1/checkpoint"
            New-Item -ItemType Directory -Path "$dest/1" | Out-Null
            Copy-Item -Recurse $checkpoint "$dest/1/world"
            Copy-Item "$checkpoint/p8-comb-trace.nbt" "$dest/1/p8-comb-trace.nbt"
            Copy-Item "$checkpoint/level.dat" "$dest/1/p8-comb-previous-level.dat"
        }
        & .\gradlew.bat --console=plain '-PtestShards=1' "-PtestShardsFolder=$dest" runGameTestShard1 *> $log
        if ($LASTEXITCODE -ne 0 -or -not (Select-String -Quiet -SimpleMatch 'All 1 required tests passed' $log)) { throw "Check $log" }
        Select-String -SimpleMatch '[p8-comb-replay]' $log
        $previous = $dest
    }
} finally {
    Remove-Item Env:TERMITE_P8_COMB -ErrorAction SilentlyContinue
    Remove-Item Env:ANTCOLONIES_TESTS -ErrorAction SilentlyContinue
    Pop-Location
}
