param(
    [Parameter(Mandatory)][ValidateSet('seed','reload','verify')] [string]$Step,
    [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9_-]+$')] [string]$Name,
    [Parameter(Mandatory)][string]$From
)
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$folder = "build/phase1/$Name"
if ((Test-Path $folder) -or (Test-Path "$folder.log")) { throw 'Use a fresh output name' }
if (!(Test-Path -LiteralPath "$From/level.dat")) { throw 'Missing checkpoint' }
New-Item -ItemType Directory "$folder/1" | Out-Null
Copy-Item -LiteralPath $From -Destination "$folder/1/world" -Recurse
$env:TERMITE_SAVE_TEST = $Step
$env:ANTCOLONIES_TESTS = '=stressTermiteSaveCompatibility'
.\gradlew.bat --offline --console=plain -PtestShards=1 "-PtestShardsFolder=$folder" runGameTestShard1 *> "$folder.log"
if ($LASTEXITCODE -or !(Select-String -Path "$folder.log" -SimpleMatch 'All 1 required tests passed' -Quiet)) {
    throw "Check $folder.log"
}
Select-String -Path "$folder.log" -SimpleMatch '[phase1]' | ForEach-Object Line
