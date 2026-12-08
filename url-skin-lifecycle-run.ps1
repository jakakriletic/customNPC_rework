<# M12.4 controller-owned maximum-size burst and repeated lifecycle proof. New isolated
   fixture and worlds; no timing/cost claims and no changes to frozen load tests. #>
$Case = 'cycles'
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
. (Join-Path $root 'meritve-lib.ps1')
. (Join-Path $root 'nav-meritve-lib.ps1')
$stamp = Get-Date -Format 'yyyy-MM-dd-HHmmss'
$prefix = Join-Path $root "audit/m124-lifecycle-$Case-$stamp"
$work = Join-Path $root "dev/run-m124-lifecycle-$Case/$stamp"
$fixture = "$prefix-fixture"
$proofPath = "$prefix.proof.json"; $job = "$prefix.job"; $log = "$prefix-client.log"
$lock = $null; $client = $null; $http = $null; $exitCode = 1
$hashes = @{}; $owned = @{}
$oldJava = $env:JAVA_HOME; $oldPath = $env:PATH
$utf8 = New-Object Text.UTF8Encoding $false
function Assert([bool]$Ok, [string]$Text) { if (-not $Ok) { throw $Text }; Write-Host "OK $Text" }
function Hash([string]$Path) { if (-not (Test-Path -LiteralPath $Path)) { return 'absent' }; return (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash }
function Unchanged { foreach ($p in $hashes.Keys) { if ((Hash $p) -cne $hashes[$p]) { throw "Changed protected input: $p" } } }
function NoOptionalMods {
    $modsPath = Join-Path $work 'mods'
    if (Test-Path -LiteralPath $modsPath) { Assert (@(Get-ChildItem -LiteralPath $modsPath -Recurse -File -Force).Count -eq 0) 'no optional mod files' }
}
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
    $lock = Enter-ScenarijZaklep -Pot (Join-Path $root '.scenarij.lock') -Kdo "m124-lifecycle-$Case"
    Guard
    $environment = Get-Content -LiteralPath (Join-Path $root 'environment-lock.json') -Raw | ConvertFrom-Json
    foreach ($a in $environment.artifacts.PSObject.Properties) {
        $p = Join-Path $root $a.Name; Assert ((Hash $p) -ceq $a.Value) "locked artifact $($a.Name)"; $hashes[$p] = Hash $p
    }
    $protected = @($PSCommandPath,(Join-Path $root 'dev/tools/url-skin-lifecycle-fixture.js'),(Join-Path $root 'dev/build.gradle'),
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
    NoOptionalMods
    $node = (Get-Command node -ErrorAction Stop).Source; $hashes[$node] = Hash $node
    $http = Start-Process -FilePath $node -ArgumentList @(('"' + (Join-Path $root 'dev/tools/url-skin-lifecycle-fixture.js') + '"'),('"' + $fixture + '"')) -WindowStyle Hidden -PassThru -RedirectStandardOutput "$prefix-http.log" -RedirectStandardError "$prefix-http-error.log"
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
    [IO.File]::WriteAllLines($job,@('urlSkinLifecycle=1','world=m124-lifecycle',('case='+$Case),
        ('base='+$base),('fixture='+$fixture.Replace('\','/')),('out='+$proofPath.Replace('\','/'))),$utf8)
    @{package='M12.4'; case=$Case; inputs=$hashes; work=$work; base=$base; fixture=$manifest;
        conditions='Functional proof only, no cost window. Four full real resource reload/delete/disconnect/reconnect cycles; each initial burst stages two 2048-square and six 64-square decoded images before attaching real renderer owners. CPU raster/image weak references, strong terminal tickets and legacy parser retention control; GPU ARGB oracle and real per-frame upload deltas. Explicit GC/readback allowed only in this untimed harness. Frozen production limits unchanged; no optional mods.'} |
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
    NoOptionalMods; Unchanged
    $text = [IO.File]::ReadAllText($log)
    Assert (-not ($text -match "NoSuchMethodError|NoSuchFieldError|AbstractMethodError|NoClassDefFoundError|VerifyError|RWHARNESS-NAPAKA|Couldn't render entity")) 'no linkage/render/harness failure'
    $proof = Get-Content -LiteralPath $proofPath -Raw | ConvertFrom-Json
    Assert ($proof.success -eq $true -and $proof.error -ceq '' -and $text.Contains('M124 DONE success=true')) 'integration proof success'
    $expected = @('0-legacy-parser-control','4-rejoined','4-budget','4-final-empty','4-limits')
    for ($cycle = 0; $cycle -lt 4; $cycle++) {
        $expected += @("$cycle-ready-burst", "$cycle-cpu-collected", "$cycle-delete-empty", "$cycle-recreated", "$cycle-disconnect", "$cycle-disconnect-empty", "$cycle-cancel-image", "$cycle-held-deleted")
        foreach ($label in @('initial','reload')) {
            $expected += "$cycle-$label-empty"
            for ($i = 0; $i -lt 8; $i++) { $expected += "$cycle-$label-gpu-$i" }
        }
        foreach ($label in @('dedup','reload','delete')) {
            for ($i = 0; $i -lt 8; $i++) { $expected += "$cycle-$label-$i" }
        }
        for ($i = 0; $i -lt (8 + 18 * $cycle); $i++) { $expected += "$cycle-released-$i" }
    }
    Assert (@($proof.checks).Count -eq $expected.Count -and @($proof.checks.key | Select-Object -Unique).Count -eq $expected.Count) 'exact independent check set'
    foreach ($key in $expected) { $c = @($proof.checks | Where-Object { $_.key -ceq $key }); Assert ($c.Count -eq 1 -and $c[0].ok -eq $true) $key }
    Assert ($proof.cycles -eq 4 -and $proof.disconnects -eq 4 -and $proof.retainedTickets -eq 72 -and $proof.weakRasterReferences -eq 64) 'four complete real cycles, strong terminal owners/tickets and weak images/arrays'
    Assert ($proof.glErrors -eq 0 -and $proof.active -eq 0 -and $proof.reservedBytes -eq 0) 'GL clean, no active jobs or reserved rasters'
    Assert ($proof.maxFrameUploads -eq 2 -and $proof.maxFrameBytes -ge 16777216 -and $proof.maxFrameBytes -le 33554432) 'actual maximum-size uploads respect frozen frame budget'
    # 8 initial + 8 reload + 1 recreated upload in each cycle. No observer
    # may miss the last frame because an owner was deleted later in that frame.
    $uploadTotal = ($proof.frames | Measure-Object -Property count -Sum).Sum
    Assert ($uploadTotal -eq 68) 'exact 68 GPU uploads observed before ticket replacement or deletion'
    foreach ($f in $proof.frames) { Assert ($f.count -gt 0 -and $f.count -le 2 -and $f.bytes -gt 0 -and $f.bytes -le 33554432) 'per-frame count/byte invariant' }
    $imageCount = 8
    Assert (@($proof.images).Count -eq $imageCount) 'exact world screenshot count'
    foreach ($p in $proof.images) { Assert ((Test-Path -LiteralPath $p) -and (Get-Item -LiteralPath $p).Length -gt 0) "image exists $p" }
    $rows = @(Get-Content -LiteralPath (Join-Path $fixture 'http.jsonl') | ForEach-Object { $_ | ConvertFrom-Json })
    $starts = @($rows | Where-Object { $_.event -ceq 'start' }); $ends = @($rows | Where-Object { $_.event -ceq 'end' })
    Assert ($starts.Count -eq 72 -and $ends.Count -eq 72 -and @($starts | Where-Object { $_.active -gt 4 }).Count -eq 0) 'peer: exact 72 requests ended, at most four concurrent requests'
    for ($i = 0; $i -lt 8; $i++) {
        $mode = if ($i -lt 2) { 'max' } else { 'small' }
        $path = "/cycles/$mode/$i.png"
        $s = @($starts | Where-Object { $_.url -ceq $path })
        $sent = @($rows | Where-Object { $_.event -ceq 'sent' -and $_.url -ceq $path })
        $count = if ($i -eq 2) { 12 } else { 8 }
        Assert ($s.Count -eq $count -and $sent.Count -eq $count) "peer exact initial/reload/recreate generations $i"
        $period = if ($i -eq 2) { 3 } else { 2 }
        foreach ($r in $sent) {
            $suffix = if ((($r.count - 1) % $period) -eq 1) { '-alternate' } else { '' }
            Assert ($r.key -ceq ($mode + $suffix)) 'peer independent generation pixels'
        }
    }
    for ($i = 0; $i -lt 4; $i++) {
        $path = "/cycles/hold/$i.png"
        $s = @($starts | Where-Object { $_.url -ceq $path }); $e = @($ends | Where-Object { $_.url -ceq $path })
        Assert ($s.Count -eq 1 -and $e.Count -eq 1 -and ($e[0].time - $s[0].time) -lt 5000) "peer disconnect cancels held body before timeout $i"
    }
    @{success=$true; package='M12.4'; case=$Case; proof=$proofPath; log=$log; inputs="$prefix.inputs.json"; requests=$starts.Count; imageCount=$imageCount} |
        ConvertTo-Json -Depth 6 | Set-Content -LiteralPath "$prefix.json" -Encoding UTF8
    $exitCode = 0
} catch { Write-Host "FAIL $_" }
finally {
    if ($null -ne $client -and -not $client.HasExited) { & taskkill.exe /PID $client.Id /T /F 2>&1 | Out-Null; $exitCode = 1 }
    if ($null -ne $http -and -not $http.HasExited) {
        [IO.File]::WriteAllText((Join-Path $fixture 'stop'),'stop',$utf8)
        if (-not $http.WaitForExit(10000)) { Stop-Process -Id $http.Id -Force; $exitCode = 1 }
    }
    try { Unchanged } catch { Write-Host "FAIL $_"; $exitCode = 1 }
    if ($null -ne $lock) { $lock.Dispose() }
    $env:JAVA_HOME = $oldJava; $env:PATH = $oldPath
}
exit $exitCode
