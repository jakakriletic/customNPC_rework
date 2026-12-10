# Po spremembi mostu zemljevida (../advantura_estetika_mod/xaero-winter-storm):
#  1. kopira src, build.gradle in ARMY-MAP.md v ../ladja_mod/milestones/xaero-fleet-command (brez gita),
#  2. osvezi posnetek integrations/xaero-fleet-command (datoteke sourceCopy) in sha256 v inputs.json,
#  3. kopira zgrajeni jar v mods/ instanc, ki ze imajo xaerofleetcommand.
# Novo datoteko v src mostu najprej dodaj kot vnos v inputs.json.
$ErrorActionPreference = 'Stop'
$root = Resolve-Path (Join-Path $PSScriptRoot '../..')
$most = Resolve-Path (Join-Path $root '../advantura_estetika_mod/xaero-winter-storm')
$ladja = Join-Path $root '../ladja_mod/milestones/xaero-fleet-command'
$snap = Join-Path $root 'integrations/xaero-fleet-command'
$inputsPath = Join-Path $snap 'inputs.json'

if (Test-Path -LiteralPath $ladja) {
    foreach ($d in 'src/main', 'src/test', 'src/qa') {
        $from = Join-Path $most $d
        if (Test-Path -LiteralPath $from) { Copy-Item -LiteralPath $from -Destination (Join-Path $ladja 'src') -Recurse -Force }
    }
    foreach ($f in 'build.gradle', 'ARMY-MAP.md') { Copy-Item -LiteralPath (Join-Path $most $f) -Destination (Join-Path $ladja $f) -Force }
    Write-Output "ladja_mod: sinhronizirano"
}

$raw = [IO.File]::ReadAllText($inputsPath)
$inputs = $raw | ConvertFrom-Json
$changed = 0
foreach ($e in $inputs.files) {
    $src = Join-Path $most $e.path
    if (-not (Test-Path -LiteralPath $src)) { Write-Output "MANJKA v mostu: $($e.path)"; continue }
    $sha = (Get-FileHash -LiteralPath $src -Algorithm SHA256).Hash
    if ($e.sourceCopy) {
        $dst = Join-Path $snap $e.path
        New-Item -ItemType Directory -Force (Split-Path $dst) | Out-Null
        Copy-Item -LiteralPath $src -Destination $dst -Force
    }
    if ($e.sha256 -ne $sha) {
        # Text replacement keeps the file's own layout (ConvertTo-Json would reformat all of it).
        $raw = $raw.Replace("`"path`": `"$($e.path)`",", "`"path`": `"$($e.path)`",#").Replace("#`r`n            `"sha256`": `"$($e.sha256)`"", "`r`n            `"sha256`": `"$sha`"").Replace("#`n            `"sha256`": `"$($e.sha256)`"", "`n            `"sha256`": `"$sha`"")
        $changed++; Write-Output "spremenjeno: $($e.path)"
    }
}
if ($raw.Contains('",#')) { throw 'inputs.json: nepricakovana oblika vnosa' }
[IO.File]::WriteAllText($inputsPath, $raw, (New-Object Text.UTF8Encoding $false))
Write-Output "inputs.json: $changed sprememb"

$jar = Join-Path $most "build/libs/$($inputs.artifact)"
foreach ($inst in 'CNPC Rework Vojske', 'Giga Advantura', 'RLCraft') {
    $mods = Join-Path $env:USERPROFILE "curseforge/minecraft/Instances/$inst/mods"
    if (-not (Test-Path -LiteralPath $mods)) { continue }
    if (-not (Get-ChildItem -LiteralPath $mods -Filter 'xaerofleetcommand*.jar')) { continue }
    Copy-Item -LiteralPath $jar -Destination (Join-Path $mods $inputs.artifact) -Force
    Write-Output "jar -> $inst"
}
