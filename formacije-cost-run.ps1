# M4.14c: one idle / single-squad pair at N=50 or 200. Controller owns launches.
# No production instrumentation, builds, config changes or changes to dev/run/world.
param([Parameter(Mandatory=$true)][ValidateSet(50,200)][int]$N)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$run = Join-Path $root 'dev/run'
$seed = Join-Path $root 'dev/testworld'
$stamp = Get-Date -Format 'yyyy-MM-dd-HHmmss'
$prefix = Join-Path $root "audit/m414c-$N-$stamp"
$base = "m414c-$N-$stamp-base"
$srv = $null; $lock = $null
$propertiesBytes = $null
$propertiesPath = Join-Path $run 'server.properties'
$checks = @(); $failures = @(); $arms = @{}
$warmupSeconds = 60; $seconds = 180
. (Join-Path $root 'meritve-lib.ps1')
. (Join-Path $root 'formacije-cost-lib.ps1')
New-Item -ItemType Directory -Force -Path (Split-Path $prefix) | Out-Null
$protected = @('dev/run/config/CustomNpcs.cfg','dev/run/server.properties','environment-lock.json',
    'dev/testworld/customnpcs/clones/1/PERF_Idle.json','dev/testworld/customnpcs/clones/1/PERF_Kontrola.json')
$hashes = @{}
foreach ($p in $protected) { $hashes[$p] = (Get-FileHash -LiteralPath (Join-Path $root $p) -Algorithm SHA256).Hash }

function Check([string]$Name, [bool]$Ok) {
    $script:checks += [pscustomobject]@{name=$Name; ok=$Ok}
    Write-Host ("{0} {1}" -f $(if ($Ok) {'OK'} else {'FAIL'}), $Name)
    if (-not $Ok) { $script:failures += $Name }
}
function Read-Log([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path)) { return '' }
    $fs = [IO.File]::Open($Path,'Open','Read','ReadWrite')
    $reader = New-Object IO.StreamReader($fs)
    try { return $reader.ReadToEnd() } finally { $reader.Dispose() }
}
function Clean-Log([string]$Path) {
    return ((Read-Log $Path) -split "`n" | Where-Object { $_ -notmatch '\[FINE/CustomNPCs\]' }) -join "`n"
}
function Guard {
    if ($null -eq $script:srv) { return }
    if ($script:srv.Proc.HasExited) { throw 'Server exited unexpectedly' }
    $null = Observe-Processes $script:srv.Proc.Id
    $crash = Get-ServerSesutje (Read-Log $script:srv.Log)
    if ($crash) { throw $crash }
}
function Observe-Processes([int]$RootId=0) {
    $snapshot = @(Get-CimInstance Win32_Process -ErrorAction Stop |
        Select-Object ProcessId,ParentProcessId,CreationDate,Name,CommandLine)
    $state = Get-FormationCostProcesses $snapshot $script:owned $RootId
    $script:owned = $state.owned
    if ($state.foreign.Count) {
        $state.foreign | ConvertTo-Json -Depth 3 | Set-Content -Encoding UTF8 "$prefix-foreign-processes.json"
        throw "Concurrent Java/measurement (see $prefix-foreign-processes.json)"
    }
    return $state
}
function Wait-Count([string]$Marker, [int]$Count=1, [int]$Timeout=60) {
    $deadline = (Get-Date).AddSeconds($Timeout)
    do {
        Guard
        if ([regex]::Matches((Clean-Log $script:srv.Log), [regex]::Escape($Marker)).Count -ge $Count) { return }
        Start-Sleep -Milliseconds 500
    } while ((Get-Date) -lt $deadline)
    throw "Missing marker $Marker ($Count)"
}
function Send([string]$Command) {
    $script:srv.Proc.StandardInput.WriteLine($Command)
    $script:srv.Proc.StandardInput.Flush()
    Start-Sleep -Milliseconds 300
}
function Ack([string]$Command, [string]$Marker) {
    $before = [regex]::Matches((Clean-Log $script:srv.Log), [regex]::Escape($Marker)).Count
    Send $Command
    Wait-Count $Marker ($before + 1)
}
function Wait-Guarded([int]$Duration) {
    $deadline = (Get-Date).AddSeconds($Duration)
    while ((Get-Date) -lt $deadline) { Guard; Start-Sleep -Seconds 2 }
}
function Start-Server([string]$World, [string]$Tag) {
    $psi = New-Object Diagnostics.ProcessStartInfo
    $psi.FileName = $env:ComSpec
    $psi.Arguments = '/c gradlew.bat runServer --offline --no-daemon --console=plain "-PrwWorld={0}" -PrwPrivzeto=1 > "{1}" 2>&1' -f $World,"$prefix-$Tag.log"
    $psi.WorkingDirectory = Join-Path $root 'dev'
    $psi.UseShellExecute = $false; $psi.RedirectStandardInput = $true; $psi.CreateNoWindow = $true
    $script:srv = [pscustomobject]@{Proc=[Diagnostics.Process]::Start($psi); Log="$prefix-$Tag.log"}
    $script:owned = @{}
    $launcher = Get-CimInstance Win32_Process -Filter "ProcessId=$($script:srv.Proc.Id)" -ErrorAction Stop
    if ($null -eq $launcher.CreationDate) { throw 'Cannot establish launcher identity' }
    $script:owned[$script:srv.Proc.Id] = $launcher.CreationDate
    Wait-Count 'Done (' 1 900
    $null = Test-FormationCostStartup (Read-Log $script:srv.Log) $World
    $ready = $false
    for ($i=0; $i -lt 6 -and -not $ready; $i++) {
        $before = [regex]::Matches((Clean-Log $script:srv.Log),'players online').Count
        Send 'list'
        try { Wait-Count 'players online' ($before+1) 5; $ready=$true } catch { if ($i -eq 5) { throw } }
    }
}
function Stop-Server {
    $proc = $script:srv.Proc
    try {
        $null = Observe-Processes $(if ($proc.HasExited) {0} else {$proc.Id})
        Send 'stop'
        if (-not $proc.WaitForExit(180000)) { throw 'Server stop timed out' }
        if ($proc.ExitCode -ne 0) { throw "Server exit $($proc.ExitCode)" }
    } finally {
        if (-not $proc.HasExited) { & taskkill.exe /PID $proc.Id /T /F 2>&1 | Out-Null }
    }
    # Single-use Gradle daemon can outlive its wrapper; no next launch before it exits.
    $deadline = (Get-Date).AddSeconds(120)
    do {
        $state = Observe-Processes
        $left = @($state.ownJava)
        if (-not $left.Count) { break }
        Start-Sleep -Seconds 1
    } while ((Get-Date) -lt $deadline)
    if ($left.Count) { throw 'Owned JVM did not exit' }
    $logPath = $script:srv.Log
    $script:srv = $null
    if (@(Get-TujiJava).Count) { throw 'Foreign Java running; not restoring shared server.properties' }
    Restore-FormationCostProperties $propertiesPath $propertiesBytes "$logPath.properties"
    Check 'server.properties settings unchanged before byte restoration' $true
}
function Install-Probes([string]$Clones) {
    $template = [IO.File]::ReadAllText((Join-Path $seed 'customnpcs/clones/1/PERF_Kontrola.json'))
    $source = [IO.File]::ReadAllText((Join-Path $seed 'formacije-cost-probe.js'))
    $pattern = '"Script"\s*:\s*"(?:\\.|[^"\\])*"'
    if ([regex]::Matches($template,$pattern).Count -ne 1) { throw 'Expected one controller tab' }
    foreach ($phase in @('setup','before','after')) {
        $js = $source.Replace('__PHASE__',$phase).Replace('__N__',"$N")
        $js = [regex]::Replace($js,'//[^\n]*','')
        $js = [regex]::Replace($js,'\s+',' ').Trim()
        $encoded = $js.Replace('\','\\').Replace('"','\"')
        $clone = [regex]::Replace($template,$pattern,[Text.RegularExpressions.MatchEvaluator]{param($m) '"Script": "'+$encoded+'"'})
        [IO.File]::WriteAllText((Join-Path $Clones "M414C_$phase.json"),$clone,(New-Object Text.UTF8Encoding $false))
    }
}
function Probe([string]$Phase) {
    Send "noppes clone spawn M414C_$Phase 1 60,4,0"
    Wait-Count "M414C-P phase=$Phase "
    Wait-Guarded 2
    return Read-FormationCostProbe (Read-Log $script:srv.Log) $Phase $N
}
function Read-Squad {
    $offset = (Clean-Log $script:srv.Log).Length
    Send 'rwsquad status'
    Wait-Guarded 1
    $new = (Clean-Log $script:srv.Log).Substring($offset)
    $matches = [regex]::Matches($new,'RWSQUAD enota=\d+ ime=PERF_Idle [^\r\n]+')
    if ($matches.Count -ne 1) { throw 'Missing/duplicate single-squad status' }
    $values = @{}
    foreach ($pair in [regex]::Matches($matches[0].Value,'(\w+)=([^\s]+)')) { $values[$pair.Groups[1].Value]=$pair.Groups[2].Value }
    if ($values.clanov -ne "$N/$N" -or $values.faza -ne 'MARCHING' -or $values.cilj_nedosegljiv -ne 'false' -or $values.brez_poti -ne 'false') { throw "Not an active complete marching squad: $($matches[0].Value)" }
    return $values
}
function Measure-Arm([string]$Mode) {
    $world = "m414c-$N-$stamp-$Mode"
    $dest = Join-Path $run $world
    if (Test-Path -LiteralPath $dest) { throw 'World already exists' }
    Copy-Item -LiteralPath (Join-Path $run $base) -Destination $dest -Recurse
    $clones = Join-Path $dest 'customnpcs/clones/1'
    New-Item -ItemType Directory -Force -Path $clones | Out-Null
    Copy-Item -LiteralPath (Join-Path $seed 'customnpcs/clones/1/PERF_Idle.json') -Destination $clones
    Install-Probes $clones
    Start-Server $world $Mode
    Send ("noppes clone grid PERF_Idle 1 25 {0} 48,4,-12" -f ($N/25))
    Wait-Guarded 4
    Ack 'rwdiag chunks on 1' 'RWDIAG-CHUNKS stanje=on'
    $setup = Probe 'setup'
    Check "$Mode : setup $N unique members" ($setup.Count -eq $N)
    Ack 'rwdiag chunks on 1' 'RWDIAG-CHUNKS stanje=on'
    if ($Mode -eq 'march') {
        Ack 'rwsquad legija PERF_Idle 60 4 512 10 0 1 128 drzi' 'RWSQUAD start '
    }
    # Console commands execute after world updates, before ServerTick.END.
    # Register during warmup so the first measured END has a matching START;
    # registering at the window boundary otherwise emits an artificial zero.
    Ack 'rwdiag on' 'RWDIAG vklopljen'
    Wait-Guarded $warmupSeconds
    $before = Probe 'before'
    $startStatus = if ($Mode -eq 'march') { Read-Squad } else { $null }
    if ($Mode -eq 'idle') { Ack 'rwsquad status' 'RWSQUAD ni aktivnih enot' }
    Ack 'rwdiag reset' 'RWDIAG stevci pocisceni'
    $deadline = (Get-Date).AddSeconds($seconds)
    $statuses = @()
    do {
        Wait-Guarded 15
        if ($Mode -eq 'march') { $statuses += Read-Squad } else { Ack 'rwsquad status' 'RWSQUAD ni aktivnih enot' }
    } while ((Get-Date) -lt $deadline)
    Ack "rwdiag dump m414c-$N-$Mode" 'RWDIAG-DUMP '
    Ack 'rwdiag off' 'RWDIAG izklopljen'
    $m = [regex]::Matches((Clean-Log $script:srv.Log),'RWDIAG-DUMP (\S+\.txt)')
    $dumpPath = $m[$m.Count-1].Groups[1].Value -replace '\.txt$','.json'
    if (-not [IO.Path]::IsPathRooted($dumpPath)) { $dumpPath = Join-Path $run $dumpPath }
    $dump = Get-Content -LiteralPath $dumpPath -Raw | ConvertFrom-Json
    Copy-Item -LiteralPath $dumpPath -Destination "$prefix-$Mode-dump.json"
    Check "$Mode : complete timed load and chunk conditions" (Test-FormationCostDump $dump $N $seconds)
    $after = Probe 'after'
    $movement = @()
    foreach ($id in $before.Keys) {
        if (-not $after.ContainsKey($id)) { throw 'Member changed during measurement' }
        $dx=$after[$id].x-$before[$id].x; $dz=$after[$id].z-$before[$id].z
        $movement += [pscustomobject]@{uuid=$id; distance=[math]::Sqrt($dx*$dx+$dz*$dz); forward=$dz; ticks=$after[$id].age-$before[$id].age}
    }
    if ($Mode -eq 'march') {
        Check 'march : every member advanced at least 0.33 block/s' (@($movement | Where-Object { $_.forward -lt (0.33*$seconds) }).Count -eq 0)
        Check 'march : sampled one active squad throughout' ($statuses.Count -ge 10 -and @($statuses | Where-Object { $_.enota -ne $startStatus.enota }).Count -eq 0)
    } else {
        Check 'idle : every member stayed at home within 0.25 block' (@($movement | Where-Object { $_.distance -gt 0.25 }).Count -eq 0)
    }
    $tick = Get-FormationCostDistribution $dump 'server.tick.ns'
    $nosave = Get-FormationCostDistribution $dump 'server.tick.ns.nosave'
    $elapsed = $dump.elapsedMillis/1000.0
    $metrics = @{ 'mspt.mean'=$tick.sum/$tick.count/1e6; 'mspt.p50'=$tick.p50/1e6; 'mspt.p95'=$tick.p95/1e6; 'mspt.p99'=$tick.p99/1e6; 'mspt.max'=$tick.max/1e6; 'mspt.nosave.p99'=$nosave.p99/1e6; 'ticks'=$dump.ticks }
    $alloc = @($dump.counters | Where-Object { $_.name -eq 'jvm.alloc.server' })
    $supported = @($dump.counters | Where-Object { $_.name -eq 'jvm.alloc.podprto' })
    if ($supported.Count -ne 1 -or $supported[0].count -ne 1 -or $alloc.Count -ne 1) { throw 'Allocation measurement unsupported/missing' }
    $metrics['allocation.MBperSecond']=$alloc[0].count/1048576.0/$elapsed
    $gc = @($dump.counters | Where-Object { $_.name -eq 'jvm.gc' })
    $metrics['gc.msPerSecond']= if ($gc.Count) { $gc[0].nanos/1e6/$elapsed } else {0}
    $lastStatus = if ($statuses.Count) {$statuses[-1]} else {$null}
    if ($Mode -eq 'march') {
        foreach ($key in @('iskanj','obnov','obtical','iskanj_rok','iskanj_premik','iskanj_izgub','iskanj_postav','iskanj_dalec')) {
            $metrics["squad.$key.delta"] = [int]$lastStatus[$key] - [int]$startStatus[$key]
        }
        $metrics['squad.samples'] = $statuses.Count
    }
    $script:arms[$Mode] = @{ metrics=$metrics; start=$startStatus; end=$lastStatus; statuses=$statuses; movement=$movement; before=$before; after=$after; dump="$prefix-$Mode-dump.json" }
    Ack 'rwsquad stop' 'RWSQUAD stop vse='
    Ack 'rwsquad status' 'RWSQUAD ni aktivnih enot'
    Ack 'rwdiag chunks off' 'RWDIAG-CHUNKS stanje=off'
    $logPath = $script:srv.Log
    Stop-Server
    $custom = Read-Log (Join-Path $run 'logs/CustomNPCs-latest.log')
    [IO.File]::WriteAllText("$prefix-$Mode-custom.log",$custom)
    Check "$Mode : no script/server errors" (((Read-Log $logPath)+$custom) -notmatch 'script errored|ScriptException|Exception in server tick loop|ConcurrentModificationException|OutOfMemoryError')
}

try {
    $lock = Enter-ScenarijZaklep -Pot (Join-Path $root '.scenarij.lock') -Kdo "formacije-cost-$N"
    if (@(Get-TujiJava).Count) { throw 'Foreign Java running before measurement' }
    $env:JAVA_HOME = Join-Path $root '.tools/jdk8'
    $env:PATH = "$env:JAVA_HOME/bin;$env:PATH"
    if ((Read-Log (Join-Path $run 'eula.txt')) -notmatch 'eula\s*=\s*true') { throw 'EULA missing' }
    $props = Read-Log (Join-Path $run 'server.properties')
    if ($props -notmatch '(?m)^level-type=FLAT' -or $props -notmatch '(?m)^level-seed=customnpc-rework') { throw 'Expected existing flat test configuration' }
    $propertiesBytes = [IO.File]::ReadAllBytes($propertiesPath)
    [IO.File]::WriteAllBytes("$prefix-server.properties.before", $propertiesBytes)
    if (Test-Path -LiteralPath (Join-Path $run $base)) { throw 'Base already exists' }
    Start-Server $base 'base'
    Ack 'setworldspawn 0 4 0' 'Set the world spawn point'
    Ack 'gamerule doMobSpawning false' 'doMobSpawning'
    Ack 'gamerule doDaylightCycle false' 'doDaylightCycle'
    Ack 'time set 6000' 'Set the time to'
    Ack 'save-all flush' 'Saved the world'
    Stop-Server
    Measure-Arm 'idle'
    Measure-Arm 'march'
    Check 'both paired arms recorded' ($arms.Count -eq 2)
} catch { Check "harness: $_" $false }
finally {
    if ($null -ne $srv) { try { Stop-Server } catch { Check "cleanup: $_" $false } }
    foreach ($p in $protected) { Check "SHA256 unchanged: $p" ((Get-FileHash -LiteralPath (Join-Path $root $p) -Algorithm SHA256).Hash -eq $hashes[$p]) }
    if ($null -ne $lock) { $lock.Dispose() }
    [ordered]@{package='M4.14c'; N=$N; stamp=$stamp; warmupSeconds=$warmupSeconds; seconds=$seconds;
        conditions='single legion width=10 speed=1 yaw=0 goal=60.5/4/512.5; default constants; forced chunks radius=1; idle then march; one pair, data only';
        hashes=$hashes; checks=$checks; failures=$failures; arms=$arms} | ConvertTo-Json -Depth 12 | Set-Content -Encoding UTF8 "$prefix.json"
    Write-Host "Report: $prefix.json"
}
if ($failures.Count) { exit 1 }
exit 0
