# Four independent, disposable GameTest servers. No player saves or live worktrees are opened.
param(
    [ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "incident-$(Get-Date -Format yyyyMMdd-HHmmss)",
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
$oldStage = $env:TERMITE_P7_INCIDENT
$oldFilter = $env:ANTCOLONIES_TESTS
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $root = "build/p7-incident-replay/$Name"
    if (Test-Path $root) { throw 'Choose a fresh run name' }
    New-Item -Path $root -ItemType Directory | Out-Null
    foreach ($stage in 'interrupt','close','reopen','verify') {
        $dest = "$root/$stage"
        $env:TERMITE_P7_INCIDENT = $stage
        $env:ANTCOLONIES_TESTS = '=stressPhase7IncidentRestart'
        if ($stage -ne 'interrupt') {
            New-Item -Path "$dest/1" -ItemType Directory | Out-Null
            Copy-Item -LiteralPath "$previous/1/checkpoint" -Destination "$dest/1/world" -Recurse
            Copy-Item -LiteralPath "$dest/1/world/p7-incident.txt" -Destination "$dest/1/p7-incident.txt"
        }
        $gradleArgs = @('--console=plain', '-PtestShards=1', "-PtestShardsFolder=$dest", 'runGameTestShard1')
        if ($Offline) { $gradleArgs = @('--offline') + $gradleArgs }
        & .\gradlew.bat @gradleArgs *> "$dest.log"
        if ($LASTEXITCODE -or !(Select-String -Path "$dest.log" -SimpleMatch 'stressphase7incidentrestart passed' -Quiet) -or !(Select-String -Path "$dest.log" -SimpleMatch 'All 1 required tests passed' -Quiet)) {
            throw "Check $dest.log"
        }
        Select-String -Path "$dest.log" -SimpleMatch '[p7-incident-replay]' | ForEach-Object Line
        $previous = $dest
    }
} finally {
    $env:TERMITE_P7_INCIDENT = $oldStage
    $env:ANTCOLONIES_TESTS = $oldFilter
    Pop-Location
}
