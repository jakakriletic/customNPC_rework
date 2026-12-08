# M12.6 transport only. Called by the new acceptance scripts while holding their
# scenario lock. No build, Gradle invocation or owner-install mutation here.
Add-Type -AssemblyName System.IO.Compression.FileSystem
. (Join-Path $PSScriptRoot 'dev/testworld/java-compiler-lib.ps1')

function Initialize-PackagedSkin {
    $script:m126Install = Join-Path $env:USERPROFILE 'curseforge/minecraft/Install'
    $instances = Join-Path (Split-Path $script:m126Install -Parent) 'Instances'
    $script:m126Jar = Join-Path $root 'dev/build/libs/CustomNPCs_1.12.2-01Oct19-workspace.jar'
    $script:m126Optifine = Join-Path $instances 'RLCraft Dregora/mods/OptiFine_1.12.2_HD_U_G5.jar'
    $script:m126Bsl = Join-Path $instances 'Giga Advantura/shaderpacks/BSL_v7.1.04.zip'
    Assert (Test-JavaPrototypeJar $script:m126Jar 'noppes/npcs/rework/diag/PackagedSkinProbe.class') 'packaged M12.6 probe present'
    $newest = @(Get-ChildItem -LiteralPath (Join-Path $root 'dev/src/patch') -Recurse -File | Sort-Object LastWriteTimeUtc -Descending)[0]
    Assert ((Get-Item -LiteralPath $script:m126Jar).LastWriteTimeUtc -gt $newest.LastWriteTimeUtc) 'controller-built packaged jar newer than sources'
    $hashes[$script:m126Jar] = Hash $script:m126Jar
    $hashes[(Join-Path $root 'packaged-skin-lib.ps1')] = Hash (Join-Path $root 'packaged-skin-lib.ps1')
    $hashes[(Join-Path $root 'dev/testworld/java-compiler-lib.ps1')] = Hash (Join-Path $root 'dev/testworld/java-compiler-lib.ps1')
    New-Item -ItemType Directory -Path (Join-Path $work 'mods') -Force | Out-Null
    Copy-Item -LiteralPath $script:m126Jar -Destination (Join-Path $work 'mods')
    if ($Renderer -ne 'forge') {
        Assert ((Hash $script:m126Optifine) -ceq '3B0006797771FEB97F2D0D2908AE7C9A78CEFB2E730AF1C2E85D08A839BA271E') 'pinned owner OptiFine G5'
        $hashes[$script:m126Optifine] = Hash $script:m126Optifine
        Copy-Item -LiteralPath $script:m126Optifine -Destination (Join-Path $work 'mods')
    }
    $shader = 'OFF'
    if ($Renderer -eq 'bsl') {
        Assert ((Hash $script:m126Bsl) -ceq '03C6E5CC83A7843124F9C7C1FC8D3083B1DF17DB6B0C1AAF22581F45E0719B83') 'pinned owner BSL v7.1.04'
        $hashes[$script:m126Bsl] = Hash $script:m126Bsl
        New-Item -ItemType Directory -Path (Join-Path $work 'shaderpacks') -Force | Out-Null
        Copy-Item -LiteralPath $script:m126Bsl -Destination (Join-Path $work 'shaderpacks')
        $shader = 'BSL_v7.1.04.zip'
    }
    [IO.File]::WriteAllLines((Join-Path $work 'optionsof.txt'), @('ofShowCapes:false'), $utf8)
    [IO.File]::WriteAllLines((Join-Path $work 'optionsshaders.txt'), @("shaderPack=$shader"), $utf8)
    [IO.File]::AppendAllText((Join-Path $work 'options.txt'), "`nsnooperEnabled:false`n", $utf8)
    $script:m126ForgeId = 'forge-14.23.5.2860'
    $script:m126Base = Get-Content -LiteralPath (Join-Path $script:m126Install 'versions/1.12.2/1.12.2.json') -Raw | ConvertFrom-Json
    $script:m126Forge = Get-Content -LiteralPath (Join-Path $script:m126Install "versions/$script:m126ForgeId/$script:m126ForgeId.json") -Raw | ConvertFrom-Json
    $libraries = [ordered]@{}
    foreach ($entry in @($script:m126Forge.libraries) + @($script:m126Base.libraries)) {
        $group, $artifact, $version = $entry.name.Split(':'); $key = "$group/$artifact"
        if ($libraries.Contains($key) -or ($entry.rules.Count -eq 1 -and $entry.rules[0].os.name -eq 'osx')) { continue }
        $relative = $entry.downloads.artifact.path
        if (!$relative) { continue }
        $libraries[$key] = (Resolve-Path -LiteralPath (Join-Path $script:m126Install "libraries/$relative")).ProviderPath
    }
    $script:m126Classpath = @($libraries.Values) + (Join-Path $script:m126Install 'versions/1.12.2/1.12.2.jar')
    foreach ($p in $script:m126Classpath) { $hashes[$p] = Hash $p }
    foreach ($p in @('versions/1.12.2/1.12.2.json',"versions/$script:m126ForgeId/$script:m126ForgeId.json")) {
        $full = Join-Path $script:m126Install $p; $hashes[$full] = Hash $full
    }
    $script:m126Natives = (Resolve-Path -LiteralPath (Join-Path $script:m126Install "natives/$script:m126ForgeId")).ProviderPath
    foreach ($f in Get-ChildItem -LiteralPath $script:m126Natives -File -Recurse) { $hashes[$f.FullName] = Hash $f.FullName }
    $script:m126Assets = (Resolve-Path -LiteralPath (Join-Path $script:m126Install 'assets')).ProviderPath
}
function Assert-PackagedSkinMods {
    $want = @((Split-Path $script:m126Jar -Leaf)); if ($Renderer -ne 'forge') { $want += Split-Path $script:m126Optifine -Leaf }
    $actual = @(Get-ChildItem -LiteralPath (Join-Path $work 'mods') -File -Recurse | Select-Object -ExpandProperty Name)
    Assert ((($actual | Sort-Object) -join '|') -ceq (($want | Sort-Object) -join '|')) 'exact isolated packaged mods'
    Assert ((Hash (Join-Path $work ('mods/' + (Split-Path $script:m126Jar -Leaf)))) -ceq $hashes[$script:m126Jar]) 'installed CNPC jar matches controller build'
    if ($Renderer -ne 'forge') { Assert ((Hash (Join-Path $work ('mods/' + (Split-Path $script:m126Optifine -Leaf)))) -ceq $hashes[$script:m126Optifine]) 'installed OptiFine hash' }
    if ($Renderer -eq 'bsl') { Assert ((Hash (Join-Path $work 'shaderpacks/BSL_v7.1.04.zip')) -ceq $hashes[$script:m126Bsl]) 'installed BSL hash' }
}
function Start-PackagedSkin([string]$JobPath, [string]$LogPath) {
    [IO.File]::AppendAllText($JobPath, "`npackagedSkin=$Renderer`n", $utf8)
    $hashes[$JobPath] = Hash $JobPath
    Assert-PackagedSkinMods
    $isolated = @{}
    foreach ($f in Get-ChildItem -LiteralPath (Join-Path $work 'config') -Recurse -File) { $isolated[$f.FullName] = Hash $f.FullName }
    foreach ($p in @('options.txt','optionsof.txt','optionsshaders.txt')) { $full = Join-Path $work $p; $isolated[$full] = Hash $full }
    @{package='M12.6'; renderer=$Renderer; work=$work; job=$JobPath; jobHash=$hashes[$JobPath];
        protectedInputs=$hashes; isolatedInputs=$isolated; forge=$script:m126ForgeId;
        conditions='Functional packaged SRG acceptance. Original scenario assertions and fixture unchanged. No cost claim. At BSL and RwFarShaders=0 production retains original NPC rendering.'} |
        ConvertTo-Json -Depth 10 | Set-Content -LiteralPath ($JobPath + '.transport.inputs.json') -Encoding UTF8
    return Start-JavaPrototypeProcess (Join-Path $root '.tools/jdk8/bin/java.exe') @('-Xmx3G', "-Djava.library.path=$script:m126Natives",
        "-Drwharness=$($JobPath.Replace('\','/'))", '-cp', ($script:m126Classpath -join ';'), $script:m126Forge.mainClass,
        '--username', 'SkinPackTester', '--version', $script:m126ForgeId, '--gameDir', $work, '--assetsDir', $script:m126Assets,
        '--assetIndex', $script:m126Base.assetIndex.id, '--uuid', '00000000000000000000000000000000', '--accessToken', 'offline',
        '--userType', 'legacy', '--tweakClass', 'net.minecraftforge.fml.common.launcher.FMLTweaker', '--versionType', 'Forge') $work $LogPath
}
function Assert-PackagedSkinResult([string]$ProofPath, [string]$LogText) {
    Assert ($LogText.Contains('RWCORE coremod nalozen, runtimeDeobf=1')) 'actual packaged SRG runtime'
    Assert (-not ($LogText -match 'OpenGL error|IncompatibleClassChangeError|ClassCastException')) 'no packaged GL/linkage failure'
    $envProof = Get-Content -LiteralPath ($ProofPath + '.environment.json') -Raw | ConvertFrom-Json
    Assert ($envProof.success -eq $true -and $envProof.error -ceq '' -and $envProof.mode -ceq $Renderer) 'runtime renderer environment verified'
    Assert ($envProof.fileModes -ceq '0/1/0' -and $envProof.filePixelsEqual -eq $true -and $envProof.fileWidth -gt 0 -and $envProof.fileHeight -gt 0) 'file skin full GPU pixels equal packaged source at 0/1/0'
}
