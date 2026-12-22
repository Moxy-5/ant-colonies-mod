param(
    [Parameter(Mandatory)][ValidateSet('soloFarLoss','soloFarLost','soloUnload','soloFar','soloCut','soloHome','soloStore','soloLoss','soloLost','contact','confirm','vanished','deliver','recruit','pair','harvested','trap','closed','divert','settled','forms','restoreForms','bodies','discover','interrupt','report','reported','beds','raid','retreat','expire','far','resume','unload','walk','detour','cliff','land','cling','grip','hide','breach','fill','sealed','nest','field','verify')] [string]$Step,
    [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name,
    [Parameter(Mandatory)][string]$From
)
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$folder = "build/journey/$Name"
if ((Test-Path $folder) -or (Test-Path "$folder.log")) { throw 'Use a fresh output name' }
$manifest = Join-Path $From 'trip.txt'
if (!(Test-Path $manifest)) { $manifest = Join-Path (Split-Path $From) 'trip.txt' }
if (!(Test-Path "$From/level.dat") -or !(Test-Path $manifest)) { throw 'Missing checkpoint or trip.txt' }
New-Item -ItemType Directory "$folder/1" | Out-Null
Copy-Item -LiteralPath $From -Destination "$folder/1/world" -Recurse
Copy-Item -LiteralPath $manifest -Destination "$folder/1/trip.txt"
Copy-Item -LiteralPath "$From/level.dat" -Destination "$folder/1/clock.dat"
$previousStep = $env:TERMITE_JOURNEY
$previousFilter = $env:ANTCOLONIES_TESTS
try {
    $env:TERMITE_JOURNEY = $Step
    $env:ANTCOLONIES_TESTS = '=stressTermiteJourney'
    .\gradlew.bat --offline --console=plain -PtestShards=1 "-PtestShardsFolder=$folder" runGameTestShard1 *> "$folder.log"
} finally {
    $env:TERMITE_JOURNEY = $previousStep
    $env:ANTCOLONIES_TESTS = $previousFilter
}
if ($LASTEXITCODE -or !(Select-String -Path "$folder.log" -SimpleMatch 'All 1 required tests passed' -Quiet)) {
    throw "Check $folder.log"
}
Select-String -Path "$folder.log" -SimpleMatch '[phase2]' | ForEach-Object Line
