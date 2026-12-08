<# M12.3 controller-owned disk cache proof. Three clients on one isolated
   run directory: A cold, B warm restart (+ real resource reload) after one
   stored body is damaged, C with the cache directory replaced by a file.
   Functional only; no cost windows, frozen M12.1/M12.2 harnesses untouched. #>
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
. (Join-Path $root 'meritve-lib.ps1')
. (Join-Path $root 'nav-meritve-lib.ps1')
$stamp = Get-Date -Format 'yyyy-MM-dd-HHmmss'
$prefix = Join-Path $root "audit/m123-cache-$stamp"
$work = Join-Path $root "dev/run-m123-cache/$stamp"
$fixture = "$prefix-fixture"
$lock = $null; $client = $null; $http = $null; $exitCode = 1
$hashes = @{}; $owned = @{}
$oldJava = $env:JAVA_HOME; $oldPath = $env:PATH
$utf8 = New-Object Text.UTF8Encoding $false
$modes = @('fresh','nocache','expired','nostore','changed','corrupt','gone','flaky')
$modified = 'Tue, 01 Dec 2026 10:00:00 GMT'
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
function EntryName([string]$Url) {
    $sha = [Security.Cryptography.SHA256]::Create()
    try { return ((($sha.ComputeHash($utf8.GetBytes($Url))) | ForEach-Object { $_.ToString('x2') }) -join '') + '.skin' } finally { $sha.Dispose() }
}
function CacheFiles([string]$Dir) { return @(Get-ChildItem -LiteralPath $Dir -Force | Sort-Object Name | ForEach-Object { $_.Name }) }
# Exact origin conversation per phase/mode: status, If-None-Match, If-Modified-Since.
function Want([string]$Phase, [string]$Mode) {
    $ok = @(,@(200,'',''))
    if ($Phase -in @('A','C')) { return $ok }
    $table = @{
        'B' = @{ fresh=@(); nocache=@(,@(304,'"n1"','')); expired=@(,@(304,'',$modified)); nostore=$ok;
                 changed=@(,@(200,'"c1"','')); corrupt=$ok; gone=@(,@(404,'"g1"','')); flaky=@(@(503,'"s1"',''),@(503,'"s1"','')) }
        'B-reload' = @{ fresh=@(,@(304,'"f1"','')); nocache=@(,@(304,'"n1"','')); expired=@(,@(304,'',$modified)); nostore=$ok;
                 changed=@(,@(304,'"c2"','')); corrupt=@(,@(304,'"x1"','')); gone=@(,@(404,'','')); flaky=@(@(503,'"s1"',''),@(503,'"s1"','')) }
    }
    return $table[$Phase][$Mode]
}
try {
    $lock = Enter-ScenarijZaklep -Pot (Join-Path $root '.scenarij.lock') -Kdo 'm123-cache'
    Guard
    $environment = Get-Content -LiteralPath (Join-Path $root 'environment-lock.json') -Raw | ConvertFrom-Json
    foreach ($a in $environment.artifacts.PSObject.Properties) {
        $p = Join-Path $root $a.Name; Assert ((Hash $p) -ceq $a.Value) "locked artifact $($a.Name)"; $hashes[$p] = Hash $p
    }
    $protected = @($PSCommandPath,(Join-Path $root 'dev/tools/url-skin-cache-fixture.js'),(Join-Path $root 'dev/build.gradle'),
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
    $cacheDir = Join-Path $work 'customnpcs/cache/url-skins/v1'
    Assert (-not (Test-Path -LiteralPath (Join-Path $work 'customnpcs/cache'))) 'cold run starts without any cache'
    $node = (Get-Command node -ErrorAction Stop).Source; $hashes[$node] = Hash $node
    [IO.File]::WriteAllText((Join-Path $fixture 'phase'),'A',$utf8)
    $http = Start-Process -FilePath $node -ArgumentList @(('"' + (Join-Path $root 'dev/tools/url-skin-cache-fixture.js') + '"'),('"' + $fixture + '"')) -WindowStyle Hidden -PassThru -RedirectStandardOutput "$prefix-http.log" -RedirectStandardError "$prefix-http-error.log"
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
    $names = @{}; foreach ($m in $modes) { $names[$m] = EntryName "$base/cache/$m.png" }
    @{package='M12.3'; inputs=$hashes; work=$work; base=$base; fixture=$manifest; entries=$names;
        conditions='Functional disk cache proof, no cost windows. Same run directory for three real client JVMs: A cold, B warm restart after the stored corrupt body is damaged (then a real resource reload), C with v1 replaced by a regular file. Fixed loopback origin per phase; GPU pixels against the original CNPC parser. No optional mods.'} |
        ConvertTo-Json -Depth 10 | Set-Content -LiteralPath "$prefix.inputs.json" -Encoding UTF8
    $env:JAVA_HOME = Join-Path $root '.tools/jdk8'; $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
    $summary = @(); $afterB = @{}
    foreach ($run in @('A','B','C')) {
        Guard; Unchanged; NoOptionalMods
        if ($run -eq 'B') {
            $want = @($modes | Where-Object { $_ -ne 'nostore' } | ForEach-Object { $names[$_] } | Sort-Object)
            Assert (((CacheFiles $cacheDir) -join ',') -ceq ($want -join ',')) 'A stored exactly seven own entries (not no-store), no temp files'
            $victim = Join-Path $cacheDir $names['corrupt']
            $bytes = [IO.File]::ReadAllBytes($victim); $bytes[$bytes.Length - 1] = $bytes[$bytes.Length - 1] -bxor 0x5a
            [IO.File]::WriteAllBytes($victim, $bytes); $damaged = Hash $victim
            Write-Host "Damaged last body byte of $victim"
        }
        if ($run -eq 'C') {
            Rename-Item -LiteralPath $cacheDir -NewName 'v1-after-B'
            [IO.File]::WriteAllText($cacheDir,'not a directory',$utf8); $blocker = Hash $cacheDir
            foreach ($f in Get-ChildItem -LiteralPath (Join-Path $work 'customnpcs/cache/url-skins/v1-after-B') -File) { $afterB[$f.FullName] = Hash $f.FullName }
        }
        [IO.File]::WriteAllText((Join-Path $fixture 'phase'),$run,$utf8)
        $httpBefore = @(Get-Content -LiteralPath (Join-Path $fixture 'http.jsonl') -ErrorAction SilentlyContinue).Count
        $proofPath = "$prefix-$run.proof.json"; $job = "$prefix-$run.job"; $log = "$prefix-$run-client.log"
        [IO.File]::WriteAllLines($job,@('urlSkinCache=1','world=m123-cache',('run='+$run),
            ('base='+$base),('fixture='+$fixture.Replace('\','/')),('out='+$proofPath.Replace('\','/'))),$utf8)
        $psi = New-Object Diagnostics.ProcessStartInfo
        $psi.FileName = $env:ComSpec; $psi.WorkingDirectory = Join-Path $root 'dev'
        $psi.Arguments = ('/c gradlew.bat runClient --offline --no-daemon --console=plain "-PrwRunDir={0}" "-PrwHarness={1}" > "{2}" 2>&1' -f $work.Replace('\','/'),$job.Replace('\','/'),$log)
        $psi.UseShellExecute = $false; $psi.CreateNoWindow = $true
        $client = [Diagnostics.Process]::Start($psi)
        $until = (Get-Date).AddSeconds(900)
        while (-not $client.HasExited -and (Get-Date) -lt $until) { Guard; Start-Sleep -Seconds 1 }
        Assert $client.HasExited "$run client finished before hang guard"
        Assert ($client.ExitCode -eq 0) "$run clean client exit"
        $client = $null
        NoOptionalMods; Unchanged
        $text = [IO.File]::ReadAllText($log)
        Assert (-not ($text -match "NoSuchMethodError|NoSuchFieldError|AbstractMethodError|NoClassDefFoundError|VerifyError|RWHARNESS-NAPAKA|Couldn't render entity")) "$run no linkage/render/harness failure"
        $proof = Get-Content -LiteralPath $proofPath -Raw | ConvertFrom-Json
        Assert ($proof.success -eq $true -and $proof.error -ceq '' -and $text.Contains('M123 DONE success=true')) "$run proof success"
        $stages = switch ($run) { 'A' { @('cold') } 'B' { @('warm','reload') } 'C' { @('unusable') } }
        $expected = @('live-scene','no-gl-errors'); if ($run -eq 'B') { $expected += 'reload-revalidates' }
        foreach ($s in $stages) { $expected += @("$s-cache-configured","$s-counters","$s-released"); foreach ($m in $modes) { $expected += "$s-$m" } }
        Assert (@($proof.checks).Count -eq $expected.Count -and @($proof.checks.key | Select-Object -Unique).Count -eq $expected.Count) "$run exact independent check set"
        foreach ($key in $expected) { $c = @($proof.checks | Where-Object { $_.key -ceq $key }); Assert ($c.Count -eq 1 -and $c[0].ok -eq $true) "$run $key" }
        Assert ($proof.glErrors -eq 0) "$run GL clean"
        Assert (@($proof.images).Count -eq $stages.Count) "$run exact world screenshot count"
        foreach ($p in $proof.images) { Assert ((Test-Path -LiteralPath $p) -and (Get-Item -LiteralPath $p).Length -gt 0) "image exists $p" }
        $rows = @(Get-Content -LiteralPath (Join-Path $fixture 'http.jsonl') | Select-Object -Skip $httpBefore | ForEach-Object { $_ | ConvertFrom-Json })
        $starts = @($rows | Where-Object { $_.event -ceq 'start' }); $ends = @($rows | Where-Object { $_.event -ceq 'end' })
        Assert ($starts.Count -eq $ends.Count -and @($starts | Where-Object { $_.active -gt 4 }).Count -eq 0) "$run peer: all sockets ended, at most four concurrent requests"
        $phases = if ($run -eq 'B') { @('B','B-reload') } else { @($run) }
        Assert (@($rows | Where-Object { $_.event -ceq 'response' -and $_.phase -notin $phases }).Count -eq 0) "$run peer: no request outside its phases"
        foreach ($phase in $phases) {
            foreach ($m in $modes) {
                $got = @($rows | Where-Object { $_.event -ceq 'response' -and $_.phase -ceq $phase -and $_.url -ceq "/cache/$m.png" } | Sort-Object id)
                $w = @(Want $phase $m)
                $conv = ($got | ForEach-Object { "$($_.status)|$($_.inm)|$($_.ims)" }) -join ';'
                $wantText = ($w | ForEach-Object { "$($_[0])|$($_[1])|$($_[2])" }) -join ';'
                Assert ($conv -ceq $wantText) "$phase peer $m exact conversation [$wantText] got [$conv]"
            }
        }
        if ($run -eq 'B') {
            $want = @($modes | Where-Object { $_ -notin @('nostore','gone') } | ForEach-Object { $names[$_] } | Sort-Object)
            Assert (((CacheFiles $cacheDir) -join ',') -ceq ($want -join ',')) 'B: gone removed, nothing else, no temp files'
            $rewritten = Hash (Join-Path $cacheDir $names['corrupt'])
            Assert ($rewritten -cne $damaged) 'B: damaged entry replaced by a valid network copy'
        }
        if ($run -eq 'C') {
            Assert ((Test-Path -LiteralPath $cacheDir -PathType Leaf) -and (Hash $cacheDir) -ceq $blocker) 'C: blocking file untouched, no directory created'
            foreach ($p in $afterB.Keys) { Assert ((Hash $p) -ceq $afterB[$p]) "C: earlier entries untouched $p" }
        }
        $summary += @{run=$run; proof=$proofPath; log=$log; requests=$starts.Count; cache=$proof.cache}
    }
    @{success=$true; package='M12.3'; runs=$summary; inputs="$prefix.inputs.json"} |
        ConvertTo-Json -Depth 8 | Set-Content -LiteralPath "$prefix.json" -Encoding UTF8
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
