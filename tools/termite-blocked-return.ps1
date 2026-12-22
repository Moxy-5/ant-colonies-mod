param(
    [ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "return-$(Get-Date -Format yyyyMMdd-HHmmss)",
    [string]$Cut = 'build/forms-input/cut'
)
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $journey = Join-Path $PSScriptRoot 'termite-phase2.ps1'
    & $journey trap "$Name-trap" $Cut
    $blocked = "build/journey/$Name-trap/1/checkpoint"
    & $journey closed "$Name-closed" $blocked
    & $journey divert "$Name-divert" $blocked
    & $journey settled "$Name-settled" "build/journey/$Name-divert/1/checkpoint"
    Select-String -Path "build/journey/$Name-*.log" -SimpleMatch '[phase3]' | ForEach-Object Line
} finally {
    Pop-Location
}
