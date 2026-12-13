param(
    # The finished Rework jar (after bundle-varied.ps1), still without LOTR gear.
    [Parameter(Mandatory = $true)][string]$ReworkJar,
    # Output jar; must differ from the input.
    [Parameter(Mandatory = $true)][string]$Output,
    # Reobfuscated gear jar from `gradlew reobfJar` in this folder.
    [string]$GearJar = ''
)
# Adds the LOTR gear classes and the locally imported item assets to one CustomNPCs Rework jar.
# The gear classes subscribe to the customnpcs event bus, so they must live in the customnpcs jar.
# Forge rescans the combined jar (bundle-varied.ps1 already dropped the scan caches).

$ErrorActionPreference = 'Stop'
if (!$GearJar) { $GearJar = Join-Path $PSScriptRoot 'build/libs/rework-lotr-gear.jar' }
Add-Type -AssemblyName System.IO.Compression.FileSystem
$rework = (Resolve-Path -LiteralPath $ReworkJar).ProviderPath
$gearPath = (Resolve-Path -LiteralPath $GearJar).ProviderPath
$Output = [IO.Path]::GetFullPath($Output)
if ($Output -eq $rework -or $Output -eq $gearPath) { throw 'The output must be distinct from the input jars.' }
$forgeCache = @('META-INF/fml_cache_annotation.json', 'META-INF/fml_cache_class_versions.json')
$temporary = "$Output.$([guid]::NewGuid().ToString('N')).tmp"
$npc = $null; $gear = $null; $bundle = $null

function Copy-Entry($Zip, $Entry, $Target) {
    $dest = $Target.CreateEntry($Entry.FullName)
    $inputStream = $Zip.GetEntry($Entry.FullName).Open()
    try {
        $outputStream = $dest.Open()
        try { $inputStream.CopyTo($outputStream) } finally { $outputStream.Dispose() }
    } finally { $inputStream.Dispose() }
}

try {
    $npc = [IO.Compression.ZipFile]::OpenRead($rework)
    $gear = [IO.Compression.ZipFile]::OpenRead($gearPath)
    if (!$npc.GetEntry('noppes/npcs/rework/core/RwCoreMod.class')) { throw 'Not a CustomNPCs Rework jar.' }
    if ($npc.GetEntry('noppes/npcs/rework/lotr/Gear.class')) { throw 'The Rework jar already contains LOTR gear.' }
    if (!$gear.GetEntry('noppes/npcs/rework/lotr/Gear.class') -or !$gear.GetEntry('assets/customnpcs/lotr/catalog.tsv')) {
        throw 'Gear jar is incomplete; run gradlew reobfJar with -PlotrJar first.'
    }
    $bundle = [IO.Compression.ZipFile]::Open($temporary, [IO.Compression.ZipArchiveMode]::Create)
    $names = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
    foreach ($entry in $npc.Entries) {
        if ($entry.FullName.EndsWith('/') -or $entry.FullName -cin $forgeCache) { continue }
        if (!$names.Add($entry.FullName)) { throw "Duplicate rework entry $($entry.FullName)" }
        Copy-Entry $npc $entry $bundle
    }
    $copied = 0
    foreach ($entry in $gear.Entries) {
        if ($entry.FullName.EndsWith('/') -or $entry.FullName -ceq 'META-INF/MANIFEST.MF' -or $entry.FullName -cin $forgeCache) { continue }
        if (!$names.Add($entry.FullName)) { throw "Overlapping jar entry $($entry.FullName)" }
        Copy-Entry $gear $entry $bundle
        $copied++
    }
    $bundle.Dispose(); $bundle = $null
    if ([IO.File]::Exists($Output)) { [IO.File]::Delete($Output) }
    [IO.File]::Move($temporary, $Output)
    Write-Output "Bundled $copied LOTR gear entries into $Output"
} finally {
    if ($null -ne $bundle) { $bundle.Dispose() }
    if ($null -ne $gear) { $gear.Dispose() }
    if ($null -ne $npc) { $npc.Dispose() }
    if ([IO.File]::Exists($temporary)) { [IO.File]::Delete($temporary) }
}
