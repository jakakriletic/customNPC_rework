<# M12.5 controller-owned functional proof of the player-profile skin cache
   (RwSkinProfileCache 0 = vanilla control, 1 = new path) in one dev client.
   No network: skins are pre-registered in the client; miss timing is data only. #>
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
. (Join-Path $root 'meritve-lib.ps1')
. (Join-Path $root 'nav-meritve-lib.ps1')
$stamp = Get-Date -Format 'yyyy-MM-dd-HHmmss'
$prefix = Join-Path $root "audit/m125-profile-$stamp"
$work = Join-Path $root "dev/run-m125-profile/$stamp"
$proofPath = "$prefix.proof.json"; $job = "$prefix.job"; $log = "$prefix-client.log"
$lock = $null; $client = $null; $exitCode = 1
$hashes = @{}; $owned = @{}
$oldJava = $env:JAVA_HOME; $oldPath = $env:PATH
$utf8 = New-Object Text.UTF8Encoding $false
function Assert([bool]$Ok, [string]$Text) { if (-not $Ok) { throw $Text }; Write-Host "OK $Text" }
function Hash([string]$Path) { if (-not (Test-Path -LiteralPath $Path)) { return 'absent' }; return (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash }
function Unchanged { foreach ($p in $hashes.Keys) { if ((Hash $p) -cne $hashes[$p]) { throw "Changed protected input: $p" } } }
function Guard {
    $snapshot = @(Get-CimInstance Win32_Process)
    $roots = @($owned.Keys); if ($null -ne $client) { $roots += $client.Id }
    $tree = @{}; foreach ($id in $roots) { $tree[[int]$id] = $true }
    $grew = $true
    while ($grew) {
        $grew = $false
        foreach ($p in $snapshot) {
            if ($tree.ContainsKey([int]$p.ParentProcessId) -and -not $tree.ContainsKey([int]$p.ProcessId)) { $tree[[int]$p.ProcessId] = $true; $grew = $true }
        }
    }
    foreach ($p in $snapshot) { if ($p.Name -in @('java.exe','javaw.exe') -and $tree.ContainsKey([int]$p.ProcessId)) { $owned[[int]$p.ProcessId] = $true } }
    $foreign = @(Get-NavForeignJava -Roots (@($roots) + @($owned.Keys)))
    if ($foreign.Count) { throw ('Foreign Java workload: ' + ($foreign -join '; ')) }
}
try {
    $lock = Enter-ScenarijZaklep -Pot (Join-Path $root '.scenarij.lock') -Kdo 'm125-profile'
    Guard
    $environment = Get-Content -LiteralPath (Join-Path $root 'environment-lock.json') -Raw | ConvertFrom-Json
    foreach ($a in $environment.artifacts.PSObject.Properties) {
        $p = Join-Path $root $a.Name; Assert ((Hash $p) -ceq $a.Value) "locked artifact $($a.Name)"; $hashes[$p] = Hash $p
    }
    $protected = @($PSCommandPath,(Join-Path $root 'dev/build.gradle'),(Join-Path $root 'environment-lock.json'),(Join-Path $root 'dev/run/options.txt'),
        (Join-Path $root 'meritve-lib.ps1'),(Join-Path $root 'nav-meritve-lib.ps1'))
    $protected += @(Get-ChildItem -LiteralPath (Join-Path $root 'dev/src') -Recurse -File | Select-Object -ExpandProperty FullName)
    $protected += @(Get-ChildItem -LiteralPath (Join-Path $root 'dev/run/config') -Recurse -File | Select-Object -ExpandProperty FullName)
    foreach ($p in $protected) { $hashes[$p] = Hash $p }
    Assert (-not (Test-Path -LiteralPath $work)) 'fresh isolated world directory'
    New-Item -ItemType Directory -Path $work -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $root 'dev/run/config') -Destination $work -Recurse
    $optionsSource = Join-Path $root 'dev/run/options.txt'
    if (Test-Path -LiteralPath $optionsSource) { Copy-Item -LiteralPath $optionsSource -Destination (Join-Path $work 'options.txt') }
    [IO.File]::WriteAllLines($job,@('profileSkin=1','world=m125-profile',('out='+$proofPath.Replace('\','/'))),$utf8)
    @{package='M12.5'; inputs=$hashes; work=$work;
        conditions='Functional proof, no cost window. One dev client: RwSkinProfileCache 0 (vanilla control) then 1, three real client NPCs each, real renderer, real client update path display.readToNBT and real vanilla session decode of unsigned textures payloads on textures.minecraft.net; skin images pre-registered at skins/<hash>, no network. 20 s window per mode with the NPCs in view every frame. Synchronous miss timing (50 fresh profiles) is data only.'} |
        ConvertTo-Json -Depth 10 | Set-Content -LiteralPath "$prefix.inputs.json" -Encoding UTF8
    $env:JAVA_HOME = Join-Path $root '.tools/jdk8'; $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
    $psi = New-Object Diagnostics.ProcessStartInfo
    $psi.FileName = $env:ComSpec; $psi.WorkingDirectory = Join-Path $root 'dev'
    $psi.Arguments = ('/c gradlew.bat runClient --offline --no-daemon --console=plain "-PrwRunDir={0}" "-PrwHarness={1}" > "{2}" 2>&1' -f $work.Replace('\','/'),$job.Replace('\','/'),$log)
    $psi.UseShellExecute = $false; $psi.CreateNoWindow = $true
    $client = [Diagnostics.Process]::Start($psi)
    $until = (Get-Date).AddSeconds(1200)
    while (-not $client.HasExited -and (Get-Date) -lt $until) { Guard; Start-Sleep -Seconds 1 }
    Assert $client.HasExited 'client finished before hang guard'
    Assert ($client.ExitCode -eq 0) 'clean client exit'
    Unchanged
    $text = [IO.File]::ReadAllText($log)
    Assert (-not ($text -match "NoSuchMethodError|NoSuchFieldError|AbstractMethodError|NoClassDefFoundError|VerifyError|RWHARNESS-NAPAKA|Couldn't render entity")) 'no linkage/render/harness failure'
    Assert (-not ($text -match 'Textures payload has been tampered|Could not decode textures payload')) 'vanilla decode accepted every payload'
    $proof = Get-Content -LiteralPath $proofPath -Raw | ConvertFrom-Json
    Assert ($proof.success -eq $true -and $proof.error -ceq '' -and $text.Contains('M125 DONE success=true')) 'proof success'
    $expected = @()
    foreach ($m in 0,1) {
        $expected += @("$m-spawned","$m-start-a","$m-start-b","$m-start-c")
        foreach ($l in 'start','end') { for ($i = 0; $i -lt 3; $i++) { $expected += "$m-$l-pixels-$i" } }
    }
    $expected += @('0-vanilla-stale-empty','0-vanilla-stale-changed','0-removed','1-start-loads','1-fresh-empty','1-fresh-changed','1-retry-loads','1-retry-time','1-bounded','1-miss-measured')
    Assert (@($proof.checks).Count -eq $expected.Count -and @($proof.checks.key | Select-Object -Unique).Count -eq $expected.Count) 'exact independent check set'
    foreach ($key in $expected) { $c = @($proof.checks | Where-Object { $_.key -ceq $key }); Assert ($c.Count -eq 1 -and $c[0].ok -eq $true) $key }
    Assert ($proof.glErrors -eq 0) 'GL clean'
    Assert (@($proof.images).Count -eq 4) 'exact world screenshot count'
    foreach ($p in $proof.images) { Assert ((Test-Path -LiteralPath $p) -and (Get-Item -LiteralPath $p).Length -gt 0) "image exists $p" }
    $loads = @($proof.loads[1])
    Assert ($loads.Count -eq 6) 'six decodes in the 20 s window of mode 1'
    Assert ($proof.miss.samples -eq 50) 'miss timing recorded'
    Write-Host ("DATA miss vanilla median {0} us max {1} us; cache median {2} us max {3} us" -f $proof.miss.vanillaMedianMicros,$proof.miss.vanillaMaxMicros,$proof.miss.cacheMedianMicros,$proof.miss.cacheMaxMicros)
    @{success=$true; package='M12.5'; proof=$proofPath; log=$log; inputs="$prefix.inputs.json"; miss=$proof.miss} |
        ConvertTo-Json -Depth 6 | Set-Content -LiteralPath "$prefix.json" -Encoding UTF8
    $exitCode = 0
} catch { Write-Host "FAIL $_" }
finally {
    if ($null -ne $client -and -not $client.HasExited) { & taskkill.exe /PID $client.Id /T /F 2>&1 | Out-Null; $exitCode = 1 }
    try { Unchanged } catch { Write-Host "FAIL $_"; $exitCode = 1 }
    if ($null -ne $lock) { $lock.Dispose() }
    $env:JAVA_HOME = $oldJava; $env:PATH = $oldPath
}
exit $exitCode
