param(
    [ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "solo-$(Get-Date -Format yyyyMMdd-HHmmss)",
    [string]$InputWorld = 'build/journey/private1-interrupt/1/checkpoint'
)
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $journey = Join-Path $PSScriptRoot 'termite-phase2.ps1'
    & $journey soloCut "$Name-soloCut" $InputWorld
    $cut = "build/journey/$Name-soloCut/1/checkpoint"
    & $journey soloLoss "$Name-soloLoss" $cut
    & $journey soloLost "$Name-soloLost" "build/journey/$Name-soloLoss/1/checkpoint"
    & $journey soloHome "$Name-soloHome" $cut
    & $journey soloStore "$Name-soloStore" "build/journey/$Name-soloHome/1/checkpoint"
    Select-String -Path "build/journey/$Name-*.log" -SimpleMatch '[solo]' | ForEach-Object Line
} finally {
    Pop-Location
}
