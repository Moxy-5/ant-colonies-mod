param(
    [ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name = "crew-$(Get-Date -Format yyyyMMdd-HHmmss)",
    [string]$InputWorld = 'build/journey/private1-interrupt/1/checkpoint'
)
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $journey = Join-Path $PSScriptRoot 'termite-phase2.ps1'
    $from = $InputWorld
    foreach ($step in 'contact','confirm','deliver','recruit','pair','harvested') {
        & $journey $step "$Name-$step" $from
        $from = "build/journey/$Name-$step/1/checkpoint"
    }
    & $journey vanished "$Name-vanished" "build/journey/$Name-contact/1/checkpoint"
    Select-String -Path "build/journey/$Name-*.log" -SimpleMatch '[recruit]' | ForEach-Object Line
} finally {
    Pop-Location
}
