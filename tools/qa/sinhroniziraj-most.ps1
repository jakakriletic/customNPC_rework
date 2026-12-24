# Po spremembi mostu zemljevida (../advantura_estetika_mod/xaero-winter-storm):
#  1. kopira src, build.gradle in ARMY-MAP.md v ../ladja_mod/milestones/xaero-fleet-command (brez gita),
#  2. osvezi posnetek integrations/xaero-fleet-command (datoteke sourceCopy) in sha256 v inputs.json,
#  3. zgrajeni jar da v vsako mapo mods/ (instance in strezniki, razen varnostnih kopij), ki ze ima xaerofleetcommand;
#     stari jar premakne v .overnight/xaero-deploy-<cas>. Ne dela, dokler tece kaksna java.
# Parameter -SamoVir: brez tocke 3. Dela tudi iz delovne kopije gita v podmapi.
# Novo datoteko v src mostu najprej dodaj kot vnos v inputs.json.
param([switch]$SamoVir)
$ErrorActionPreference = 'Stop'
$root = Resolve-Path (Join-Path $PSScriptRoot '../..')
$above = "$root"
while ($above -and -not (Test-Path -LiteralPath (Join-Path $above 'advantura_estetika_mod/xaero-winter-storm'))) { $above = Split-Path -Parent $above }
if (-not $above) { throw 'Ni mape advantura_estetika_mod/xaero-winter-storm' }
$most = Join-Path $above 'advantura_estetika_mod/xaero-winter-storm'
$ladja = Join-Path $above 'ladja_mod/milestones/xaero-fleet-command'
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

if ($SamoVir) { return }

$jar = Join-Path $most "build/libs/$($inputs.artifact)"
$want = (Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash
if (Get-Process java, javaw -ErrorAction SilentlyContinue) { throw 'Tece java: najprej ustavi igro in streznik.' }
$backup = Join-Path $above "customNPC_rework/.overnight/xaero-deploy-$(Get-Date -Format yyyyMMdd-HHmmss)"
$folders = @(Get-ChildItem -Directory (Join-Path $env:USERPROFILE 'curseforge/minecraft/Instances'), (Join-Path $above 'Servers') -ErrorAction SilentlyContinue)
foreach ($folder in $folders) {
    $mods = Join-Path $folder.FullName 'mods'
    if ($folder.Name -match 'backup' -or -not (Test-Path -LiteralPath $mods)) { continue }
    $old = @(Get-ChildItem -LiteralPath $mods -Filter 'xaerofleetcommand*.jar')
    if (-not $old) { continue }
    $keep = Join-Path $backup $folder.Name
    New-Item -ItemType Directory -Force $keep | Out-Null
    foreach ($o in $old) { Move-Item -LiteralPath $o.FullName -Destination $keep }
    $new = Join-Path $mods $inputs.artifact
    Copy-Item -LiteralPath $jar -Destination $new
    if ((Get-FileHash -LiteralPath $new -Algorithm SHA256).Hash -ne $want) { throw "Napacna kopija: $new" }
    Write-Output "jar -> $($folder.Name)"
}
Write-Output "SHA-256 $want, stari v $backup"
