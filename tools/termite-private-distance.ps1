param(
    [ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "distance-$(Get-Date -Format yyyyMMdd-HHmmss)",
    [string]$InputWorld = 'build/journey/soloC-soloCut/1/checkpoint'
)
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $journey = Join-Path $PSScriptRoot 'termite-phase2.ps1'
    foreach ($step in 'soloUnload','soloFar') {
        & $journey $step "$Name-$step" $InputWorld
        & $journey soloStore "$Name-$step-store" "build/journey/$Name-$step/1/checkpoint"
    }
    Select-String -Path "build/journey/$Name-*.log" -Pattern '\[distance\]|\[solo\]' | ForEach-Object Line
} finally {
    Pop-Location
}
