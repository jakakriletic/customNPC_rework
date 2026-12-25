# QA igralno okolje: dev odjemalec (enoigralski, cheats) s CNPC rework + Xaero World Map +
# xaerofleetcommand v lastni mapi dev/run-qa. Za rocno/agentno preigravanje UI (zemljevid, vojske).
# Ni meritev in ni del nocnega kontrolerja. Navodila: docs/QA-OKOLJE.md
#   -BuildMap   najprej zgradi modul zemljevida (../advantura_estetika_mod/xaero-winter-storm)
#   -Online     brez --offline (enkrat, ce v ~/.gradle manjka odvisnost)
#   -Scenarij   ime datoteke v tools/qa (npr. bojisce): odpre svet "QA Bojisce" (ustvari ga, ce ga ni) in izvede ukaze
#   -Stikala    dodatna stikala, npr. RwAnimCore=1,RwHitbox=1 (pregled vseh novosti: glej docs/QA-ZAPISNIK.md)
param([switch]$BuildMap, [switch]$Online, [string]$Scenarij, [string]$Stikala)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$run = Join-Path $root 'dev/run-qa'
$mods = Join-Path $run 'mods'
# Tudi iz delovne kopije git v podmapi: isci mapo zemljevida navzgor.
$above = $root
while ($above -and -not (Test-Path -LiteralPath (Join-Path $above 'advantura_estetika_mod/xaero-winter-storm'))) { $above = Split-Path -Parent $above }
if (-not $above) { throw 'Ni mape advantura_estetika_mod/xaero-winter-storm' }
$xaeroProject = Join-Path $above 'advantura_estetika_mod/xaero-winter-storm'
New-Item -ItemType Directory -Force $mods, (Join-Path $run 'qa') | Out-Null
Remove-Item Env:NoDefaultCurrentDirectoryInExePath -ErrorAction SilentlyContinue

if ($BuildMap) {
    $oldJava = $env:JAVA_HOME
    $env:JAVA_HOME = 'C:/Program Files/Eclipse Adoptium/jre-21.0.11.10-hotspot'
    Push-Location -LiteralPath $xaeroProject
    try {
        $init = Join-Path $root 'tools/gradle8-brez-ciscenja.gradle'
        & cmd /c "gradlew.bat test build winterQaJar --no-daemon --console=plain --init-script `"$init`""
        if ($LASTEXITCODE -ne 0) { throw "Gradnja zemljevida ni uspela ($LASTEXITCODE)" }
    } finally { Pop-Location; $env:JAVA_HOME = $oldJava }
}

# Xaero WM mora biti deobfuskiran (MCP): njegov coremod dev okolje ne preslika iz SRG
# (NoSuchMethodError Minecraft.func_71410_x). ForgeGradle ga ustvari ob deobfCompile v predpomnilniku.
$wm = Join-Path $env:USERPROFILE '.gradle/caches/minecraft/deobfedDeps/deobf/XaerosWorldMap_1.37.8_Forge_1.12/XaerosWorldMap_1.37.8_Forge_1.12-.jar'
if (-not (Test-Path -LiteralPath $wm)) { throw "Ni deobfuskiranega Xaero WM: $wm" }
# Most do vojsk: objavljeni (SRG) jar najnovejse razlicice; -dev jar ima MCP stable_39, CNPC pa snapshot_20171003.
$fleet = Get-ChildItem -LiteralPath (Join-Path $xaeroProject 'build/libs') -Filter 'xaerofleetcommand-1.12.2-v*.jar' |
    Where-Object { $_.Name -notmatch '-(dev|sources)\.jar$' } |
    Sort-Object { [version](($_.BaseName -replace '^.*-v','') -replace '[^0-9.].*$','') } | Select-Object -Last 1
if (-not $fleet) { throw 'xaerofleetcommand jar ni zgrajen (-BuildMap)' }
$qa = Join-Path $xaeroProject 'build/qa/winter-qa-dev.jar'
if (-not (Test-Path -LiteralPath $qa)) { throw 'QA konzola ni zgrajena (-BuildMap)' }
Get-ChildItem -LiteralPath $mods -Filter '*.jar' | Remove-Item
Copy-Item -LiteralPath $wm -Destination (Join-Path $mods 'XaerosWorldMap_1.37.8_Forge_1.12-deobf.jar')
Copy-Item -LiteralPath $fleet.FullName -Destination $mods
Copy-Item -LiteralPath $qa -Destination (Join-Path $mods 'army-qa-console-dev.jar')
Write-Host "QA mods: Xaero WM 1.37.8 (deobf), $($fleet.Name), QA konzola"

$options = Join-Path $run 'options.txt'
if (-not (Test-Path $options)) {
    [IO.File]::WriteAllLines($options, @('pauseOnLostFocus:false','guiScale:2','renderDistance:8','fancyGraphics:true',
        'tutorialStep:none','lang:en_us','skipMultiplayerWarning:true'))
}

if ($Scenarij) {
    $file = Join-Path $root "tools/qa/$Scenarij.txt"
    if (-not (Test-Path -LiteralPath $file)) { throw "Ni scenarija $file" }
    $izhod = Join-Path $run 'qa/izhod.txt'
    if (Test-Path $izhod) { Remove-Item $izhod }
    if ($Scenarij -in 'boj', 'bitka', 'spopad') {
        # Privzete frakcije CNPC se ne napadajo: Friendly in Aggressive postaneta sovrazni (svet mora obstajati).
        $svet = if ($Scenarij -eq 'spopad') { 'QA Bitka' } else { 'QA Bojisce' }
        $npcs = Join-Path $run "saves/$svet/customnpcs"
        if (Test-Path -LiteralPath $npcs) { & node (Join-Path $root 'tools/qa/sovrazni-frakciji.mjs') (Join-Path $npcs 'factions.dat') $(if ($Scenarij -eq 'spopad') { 'barve' }) }
    }
    [IO.File]::WriteAllLines((Join-Path $run 'qa/ukazi.txt'), [string[]](@("!load $(if ($Scenarij -eq 'spopad') { 'QA Bitka' } elseif ($Scenarij -eq 'pametni') { 'QA Pametni' } else { 'QA Bojisce' })", '!wait 100') + [IO.File]::ReadAllLines($file)))
}

$gradleArgs = @('runClient', '--no-daemon', '-PrwRunDir=run-qa', '-PrwUsername=QA_Poveljnik',
    ('-PrwSet=RwArmies=1,RwCommandStaff=1' + $(if ($Stikala) { ",$Stikala" } else { '' })))
if ($Scenarij -eq 'pametni') { $gradleArgs += '-PnpcBaritoneDev' }
if (-not $Online) { $gradleArgs += '--offline' }
& (Join-Path $root 'dev.ps1') @gradleArgs
