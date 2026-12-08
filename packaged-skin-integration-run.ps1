<# M12.6 packaged acceptance. Frozen url-skin-integration-run.ps1 assertions retained; new SRG transport and environment/file sidecar. Controller only. #>
param([ValidateSet('lifecycle','late')][string]$Case = 'lifecycle', [ValidateSet('forge','optifine','bsl')][string]$Renderer = 'forge', [switch]$TextureReloadSetup)
$ErrorActionPreference = 'Stop'
if ($TextureReloadSetup -and $Case -ne 'lifecycle') { throw 'TextureReloadSetup is only a lifecycle cancellation precondition.' }
if ($Renderer -eq 'bsl' -and $Case -eq 'late') { throw 'BSL uses the required original-render fallback at RwFarShaders=0; late L2/L3 runs only on Forge/OptiFine without shaders.' }
$root = $PSScriptRoot
. (Join-Path $root 'meritve-lib.ps1')
. (Join-Path $root 'nav-meritve-lib.ps1')
. (Join-Path $root 'packaged-skin-lib.ps1')
$stamp = Get-Date -Format 'yyyy-MM-dd-HHmmss'
$prefix = Join-Path $root "audit/m126-integration-$Renderer-$Case-$stamp"
$work = Join-Path $root "dev/run-m126-integration-$Renderer-$Case/$stamp"
$fixture = "$prefix-fixture"
$proofPath = "$prefix.proof.json"; $job = "$prefix.job"; $log = "$prefix-client.log"
$lock = $null; $client = $null; $http = $null; $exitCode = 1
$hashes = @{}; $owned = @{}
$oldJava = $env:JAVA_HOME; $oldPath = $env:PATH
$utf8 = New-Object Text.UTF8Encoding $false
function Assert([bool]$Ok, [string]$Text) { if (-not $Ok) { throw $Text }; Write-Host "OK $Text" }
function Hash([string]$Path) { if (-not (Test-Path -LiteralPath $Path)) { return 'absent' }; return (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash }
function Unchanged { foreach ($p in $hashes.Keys) { if ((Hash $p) -cne $hashes[$p]) { throw "Changed protected input: $p" } } }
function NoOptionalMods { Assert-PackagedSkinMods }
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
    $lock = Enter-ScenarijZaklep -Pot (Join-Path $root '.scenarij.lock') -Kdo "m122-integration-$Case"
    Guard
    $environment = Get-Content -LiteralPath (Join-Path $root 'environment-lock.json') -Raw | ConvertFrom-Json
    foreach ($a in $environment.artifacts.PSObject.Properties) {
        $p = Join-Path $root $a.Name; Assert ((Hash $p) -ceq $a.Value) "locked artifact $($a.Name)"; $hashes[$p] = Hash $p
    }
    $protected = @($PSCommandPath,(Join-Path $root 'dev/tools/url-skin-integration-fixture.js'),(Join-Path $root 'dev/build.gradle'),
        (Join-Path $root 'environment-lock.json'),(Join-Path $root 'dev/run/options.txt'),
        (Join-Path $root 'meritve-lib.ps1'),(Join-Path $root 'nav-meritve-lib.ps1'))
    $protected += @(Get-ChildItem -LiteralPath (Join-Path $root 'dev/src') -Recurse -File | Select-Object -ExpandProperty FullName)
    $protected += @(Get-ChildItem -LiteralPath (Join-Path $root 'dev/run/config') -Recurse -File | Select-Object -ExpandProperty FullName)
    foreach ($p in $protected) { $hashes[$p] = Hash $p }
    Assert (-not (Test-Path -LiteralPath $work)) 'fresh isolated world/cache directory'
    New-Item -ItemType Directory -Path $work,$fixture -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $root 'dev/run/config') -Destination $work -Recurse
    $optionsSource = Join-Path $root 'dev/run/options.txt'
    if (Test-Path -LiteralPath $optionsSource) { Copy-Item -LiteralPath $optionsSource -Destination (Join-Path $work 'options.txt') }
    Initialize-PackagedSkin
    NoOptionalMods
    $node = (Get-Command node -ErrorAction Stop).Source; $hashes[$node] = Hash $node
    $http = Start-Process -FilePath $node -ArgumentList @(('"' + (Join-Path $root 'dev/tools/url-skin-integration-fixture.js') + '"'),('"' + $fixture + '"')) -WindowStyle Hidden -PassThru -RedirectStandardOutput "$prefix-http.log" -RedirectStandardError "$prefix-http-error.log"
    $until = (Get-Date).AddSeconds(30)
    while (-not (Test-Path -LiteralPath (Join-Path $fixture 'ready.json')) -and -not $http.HasExited -and (Get-Date) -lt $until) { Start-Sleep -Milliseconds 200 }
    Assert (-not $http.HasExited -and (Test-Path -LiteralPath (Join-Path $fixture 'ready.json'))) 'loopback fixture ready'
    $ready = Get-Content -LiteralPath (Join-Path $fixture 'ready.json') -Raw | ConvertFrom-Json
    $base = "http://127.0.0.1:$($ready.port)"
    $manifest = Get-Content -LiteralPath (Join-Path $fixture 'manifest.json') -Raw | ConvertFrom-Json
    foreach ($a in $manifest.PSObject.Properties) {
        $p = Join-Path $fixture ($a.Name + '.png')
        Assert ((Hash $p) -ieq $a.Value.sha256 -and (Get-Item -LiteralPath $p).Length -eq $a.Value.bytes) "fixture hash/size $($a.Name)"; $hashes[$p] = Hash $p
    }
    [IO.File]::WriteAllLines($job,@('urlSkinIntegration=1','world=m122-integration',('case='+$Case),
        ('base='+$base),('fixture='+$fixture.Replace('\','/')),('out='+$proofPath.Replace('\','/'))),$utf8)
    if ($TextureReloadSetup) { [IO.File]::AppendAllText($job, "reloadCancelSetup=texture-manager`n", $utf8) }
    @{package='M12.6'; renderer=$Renderer; case=$Case; textureReloadSetup=[bool]$TextureReloadSetup; inputs=$hashes; work=$work; base=$base; fixture=$manifest;
        conditions='Functional integration, no cost windows. Actual resource reload/delete/disconnect/reconnect; M16 frozen FBO reference and Steve negative control. Late case: 108 real FIFO requests ahead of target, unchanged 30s bake wait and HTTP limits; L3 synthetic decoded client-store input, real production baking/drawing. Packaged Forge; renderer recorded separately; exact optional mod set verified.'} |
        ConvertTo-Json -Depth 10 | Set-Content -LiteralPath "$prefix.inputs.json" -Encoding UTF8
    $env:JAVA_HOME = Join-Path $root '.tools/jdk8'; $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
    $client = Start-PackagedSkin $job $log
    $until = (Get-Date).AddSeconds(1200)
    while (-not $client.HasExited -and (Get-Date) -lt $until) { Guard; Start-Sleep -Seconds 1 }
    Assert $client.HasExited 'client finished before hang guard'
    Assert ($client.ExitCode -eq 0) 'clean client exit'
    NoOptionalMods; Unchanged
    [M61ProcessLog]::Finish($client)
    $text = [IO.File]::ReadAllText($log)
    Assert-PackagedSkinResult $proofPath $text
    Assert (-not ($text -match "NoSuchMethodError|NoSuchFieldError|AbstractMethodError|NoClassDefFoundError|VerifyError|RWHARNESS-NAPAKA|Couldn't render entity")) 'no linkage/render/harness failure'
    $proof = Get-Content -LiteralPath $proofPath -Raw | ConvertFrom-Json
    Assert ($proof.success -eq $true -and $proof.error -ceq '' -and $text.Contains('M122I DONE success=true')) 'integration proof success'
    $expected = @('live-scene','no-gl-errors')
    if ($Case -eq 'lifecycle') {
        $expected += @('dedup-rig','initial-gpu','initial-release','rig-world','reload-new-ticket','reload-keeps-good','reload-pending-image',
            'failed-reload-keeps-good','reload-actually-inflight','cancel-reload','new-generation-pixels','cancelled-released',
            'ready-has-image','ready-cancel','actually-queued','queued-cancel','cancel-drain','manager-delete-immediate','manager-delete-cancels','delete-no-late-upload','delete-no-revival',
            'disconnect-event','disconnect-cancel','disconnect-no-work','disconnect-retains-good','reuse-owner','reuse-rig','reconnect-upload',
            'disconnect-ticket-terminal','lifecycle-empty')
        foreach ($key in @('initial','replacement','reconnect')) { $expected += @("rig-key-$key","rig-image-$key") }
        Assert ($proof.disconnects -eq 1 -and $proof.worldRigFrames -gt 5) 'real disconnect and M16 world frames'
        $imageCount = 12
    } else {
        $expected += @('late-prerequisites','real-over-30s','l2-l3-fallback-baked','l2-steve-fallback','l3-steve-fallback',
            'l2-l3-fallback-drawn','late-gpu','late-both-replaced','unrelated-preserved','l2-reference','l3-reference','late-release')
        Assert ($proof.targetAgeMs -gt 33000 -and $proof.lateFallbackFrames -eq 1 -and $proof.lateFinalFrames -ge 10) 'real late fallback and rebaked world frames'
        $imageCount = 6
    }
    Assert (@($proof.checks).Count -eq $expected.Count -and @($proof.checks.key | Select-Object -Unique).Count -eq $expected.Count) 'exact independent check set'
    foreach ($key in $expected) { $c = @($proof.checks | Where-Object { $_.key -ceq $key }); Assert ($c.Count -eq 1 -and $c[0].ok -eq $true) $key }
    Assert ($proof.glErrors -eq 0 -and $proof.active -eq 0 -and $proof.reservedBytes -eq 0) 'GL clean, no active jobs or reserved rasters'
    Assert (@($proof.images).Count -eq $imageCount) 'exact screenshot/reference artifact count'
    foreach ($p in $proof.images) { Assert ((Test-Path -LiteralPath $p) -and (Get-Item -LiteralPath $p).Length -gt 0) "image exists $p" }
    $rows = @(Get-Content -LiteralPath (Join-Path $fixture 'http.jsonl') | ForEach-Object { $_ | ConvertFrom-Json })
    $starts = @($rows | Where-Object { $_.event -ceq 'start' }); $ends = @($rows | Where-Object { $_.event -ceq 'end' })
    Assert ($starts.Count -eq $ends.Count -and @($starts | Where-Object { $_.active -gt 4 }).Count -eq 0) 'peer: all sockets ended, at most four concurrent requests'
    if ($Case -eq 'lifecycle') {
        Assert (@($starts | Where-Object { $_.url -like '*/normal/queued.png' }).Count -eq 0) 'peer: queued cancellation never started HTTP'
        Assert (@($starts | Where-Object { $_.url -like '*/reload/main.png' }).Count -eq 5) 'peer: initial, failed, cancelled, replacement and reconnect generations'
        foreach ($name in @('delete','disconnect')) {
            $s = @($starts | Where-Object { $_.url -like "*/hold/$name.png" }); $e = @($ends | Where-Object { $_.url -like "*/hold/$name.png" })
            Assert ($s.Count -eq 1 -and $e.Count -eq 1 -and ($e[0].time - $s[0].time) -lt 5000) "peer: $name closed before read timeout, no fixture cleanup"
        }
    } else {
        Assert ($starts.Count -eq 109 -and @($starts.url | Select-Object -Unique).Count -eq 109) 'peer: exact 108 FIFO predecessors plus target, no retries'
    }
    @{success=$true; package='M12.6'; renderer=$Renderer; case=$Case; proof=$proofPath; log=$log; inputs="$prefix.inputs.json"; requests=$starts.Count; imageCount=$imageCount} |
        ConvertTo-Json -Depth 6 | Set-Content -LiteralPath "$prefix.json" -Encoding UTF8
    $exitCode = 0
} catch { Write-Host "FAIL $_" }
finally {
    if ($null -ne $client) {
        if (-not $client.HasExited) { $exitCode = 1 }
        try { Stop-JavaPrototypeProcess $client } catch { Write-Host "FAIL $_"; $exitCode = 1 }
    }
    if ($null -ne $http -and -not $http.HasExited) {
        [IO.File]::WriteAllText((Join-Path $fixture 'stop'),'stop',$utf8)
        if (-not $http.WaitForExit(10000)) { Stop-Process -Id $http.Id -Force; $exitCode = 1 }
    }
    try { Unchanged } catch { Write-Host "FAIL $_"; $exitCode = 1 }
    if ($null -ne $lock) { $lock.Dispose() }
    $env:JAVA_HOME = $oldJava; $env:PATH = $oldPath
}
exit $exitCode
