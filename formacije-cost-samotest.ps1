# Controller-only parser contract: incomplete evidence must not pass M4.14c.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'formacije-cost-lib.ps1')
$count = 0
function Expect-Rejected([scriptblock]$Action, [string]$Name) {
    $rejected=$false
    try { & $Action | Out-Null } catch { $rejected=$true }
    if (-not $rejected) { throw "Accepted invalid evidence: $Name" }
    $script:count++
}
foreach ($file in @('formacije-cost-run.ps1','formacije-cost-lib.ps1','formacije-cost-samotest.ps1')) {
    $tokens=$null; $errors=$null
    $null=[Management.Automation.Language.Parser]::ParseFile((Join-Path $PSScriptRoot $file),[ref]$tokens,[ref]$errors)
    if ($errors.Count) { throw ($errors | Out-String) }
    $count++
}
# Deterministic reproduction: a new JVM is absent from the previous snapshot
# but present with its ancestry in the next. Sibling/unknown JVMs must fail.
$rootProcess=[pscustomobject]@{ProcessId=100;ParentProcessId=1;CreationDate=10;Name='cmd.exe';CommandLine='gradlew.bat'}
$child=[pscustomobject]@{ProcessId=101;ParentProcessId=100;CreationDate=11;Name='cmd.exe';CommandLine='gradlew.bat'}
$jvm=[pscustomobject]@{ProcessId=102;ParentProcessId=101;CreationDate=12;Name='java.exe';CommandLine='GradleWrapperMain'}
$daemon=[pscustomobject]@{ProcessId=103;ParentProcessId=102;CreationDate=13;Name='java.exe';CommandLine='GradleDaemon'}
$foreign=[pscustomobject]@{ProcessId=104;ParentProcessId=1;CreationDate=14;Name='javaw.exe';CommandLine=$null}
$previous=Get-FormationCostProcesses @($rootProcess) @{100=10} 100
$current=Get-FormationCostProcesses @($daemon,$jvm,$child,$rootProcess) $previous.owned 100
if ($current.foreign.Count -ne 0 -or $current.ownJava.Count -ne 2 -or $current.owned.Count -ne 4) { throw 'New descendant JVM rejected' }; $count++
$separate=Get-FormationCostProcesses @($daemon,$jvm,$child,$rootProcess,$foreign) $current.owned 100
if ($separate.foreign.Count -ne 1 -or $separate.foreign[0].ProcessId -ne 104) { throw 'Foreign JVM accepted' }; $count++
$detached=Get-FormationCostProcesses @($daemon) $current.owned 0
if ($detached.ownJava.Count -ne 1 -or $detached.foreign.Count -ne 0) { throw 'Lost observed detached JVM' }; $count++
$reused=[pscustomobject]@{ProcessId=103;ParentProcessId=1;CreationDate=20;Name='java.exe';CommandLine='GradleDaemon'}
$reuseState=Get-FormationCostProcesses @($reused) $current.owned 0
if ($reuseState.foreign.Count -ne 1 -or $reuseState.ownJava.Count -ne 0) { throw 'Reused PID accepted as owned' }; $count++
Expect-Rejected { Get-FormationCostProcesses @($rootProcess) @{100=9} 100 } 'reused launcher PID'
Expect-Rejected { Get-FormationCostProcesses @($jvm) @{100=10} 100 } 'missing launcher'
$system=[pscustomobject]@{ProcessId=0;ParentProcessId=0;CreationDate=$null;Name='System Idle Process';CommandLine=$null}
$unidentified=[pscustomobject]@{ProcessId=105;ParentProcessId=100;CreationDate=$null;Name='java.exe';CommandLine=$null}
$unknownState=Get-FormationCostProcesses @($system,$rootProcess,$unidentified) @{100=10} 100
if ($unknownState.foreign.Count -ne 1 -or $unknownState.foreign[0].ProcessId -ne 105) { throw 'Unidentified JVM accepted' }; $count++
$startup='[Server thread/INFO] Preparing level "m414c-fixture"' + "`n" + '[FINE/CustomNPCs] RWPRIVZETO 1 stikal=43'
if (-not (Test-FormationCostStartup $startup 'm414c-fixture')) { throw 'Valid startup rejected' }; $count++
Expect-Rejected { Test-FormationCostStartup $startup 'other-world' } 'wrong world'
Expect-Rejected { Test-FormationCostStartup ($startup.Replace('RWPRIVZETO 1 ', 'RWPRIVZETO 0 ')) 'm414c-fixture' } 'config instead of defaults'
Expect-Rejected { Test-FormationCostStartup ($startup.Split("`n")[0]) 'm414c-fixture' } 'missing defaults marker'
$temp = Join-Path ([IO.Path]::GetTempPath()) ('m414c-harness-' + [guid]::NewGuid())
New-Item -ItemType Directory -Path $temp | Out-Null
try {
    $path=Join-Path $temp 'server.properties'
    $evidence=Join-Path $temp 'observed.properties'
    $original=[Text.Encoding]::ASCII.GetBytes("#old date`r`nlevel-type=FLAT`r`nlevel-seed=customnpc-rework`r`n")
    $saved="#new date`nlevel-seed=customnpc-rework`nlevel-type=FLAT`n"
    [IO.File]::WriteAllText($path,$saved)
    Restore-FormationCostProperties $path $original $evidence
    if ([Convert]::ToBase64String([IO.File]::ReadAllBytes($path)) -cne [Convert]::ToBase64String($original) -or
        [IO.File]::ReadAllText($evidence) -cne $saved) { throw 'Byte restoration/evidence failed' }; $count++
    # Group concatenation: comma binds before +, otherwise the unchanged
    # $saved and the extra line become two separate negative fixtures.
    foreach ($bad in @($saved.Replace('FLAT','DEFAULT'),$saved.Replace('FLAT','FLAT '),$saved.Replace('level-type=FLAT', 'other=FLAT'),($saved+"extra=1`n"))) {
        [IO.File]::WriteAllText($path,$bad)
        Expect-Rejected { Restore-FormationCostProperties $path $original $evidence } 'changed property settings'
        if ([IO.File]::ReadAllText($path) -cne $bad) { throw 'Overwrote changed settings' }; $count++
    }
    Expect-Rejected { Get-FormationCostProperties "a=1`na=2" } 'duplicate properties'
    Expect-Rejected { Get-FormationCostProperties "a=1\`n#continuation" } 'continued properties'
} finally {
    # Remove only the two known files created by this self-test, no recursive cleanup.
    foreach ($file in @($path,$evidence)) { if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file } }
    Remove-Item -LiteralPath $temp
}
$id='00000000-0000-0000-0000-000000000001'
$log="M414C-M phase=before uuid=$id x=-1.2500 z=0.5000 age=123`nM414C-P phase=before n=1 other=0 targets=0 hurt=0 flying=0"
$probe=Read-FormationCostProbe $log 'before' 1
if ($probe.Count -ne 1 -or $probe[$id].x -ne -1.25 -or $probe[$id].age -ne 123) { throw 'Valid probe lost values' }; $count++
$null=Read-FormationCostProbe ($log+"`n[FINE/CustomNPCs] "+$log.Replace("`n","`n[FINE/CustomNPCs] ")) 'before' 1
$count++
Expect-Rejected { Read-FormationCostProbe ($log+"`n"+$log) 'before' 1 } 'duplicate summary/UUID'
Expect-Rejected { Read-FormationCostProbe ($log -replace 'x=-1.2500','x=NaN') 'before' 1 } 'non-finite coordinate'
Expect-Rejected { Read-FormationCostProbe ($log -replace 'other=0','other=1') 'before' 1 } 'other entity'
Expect-Rejected { Read-FormationCostProbe ($log -replace 'targets=0','targets=1') 'before' 1 } 'combat'
Expect-Rejected { Read-FormationCostProbe $log 'after' 1 } 'missing phase'
Expect-Rejected { Read-FormationCostProbe $log 'before' 50 } 'wrong count'
$valid=@{ticks=3600; elapsedMillis=180000; distributions=@(
    @{name='npc.per.tick';count=3600;min=50;max=50;sum=180000}, @{name='npc.tick.gap';count=3600;min=1;max=1;sum=3600},
    @{name='world.npc.loaded';count=3600;min=50;max=50}, @{name='world.npc.killed';count=3600;min=0;max=0},
    @{name='world.chunks.forced';count=3600;min=20;max=40})}
if (-not (Test-FormationCostDump $valid 50 180)) { throw 'Valid dump rejected' }; $count++
Expect-Rejected { Test-FormationCostDump $valid 200 180 } 'wrong expected load'
Expect-Rejected { Test-FormationCostDump $valid 50 300 } 'short window'
foreach ($field in @('npc.per.tick','npc.tick.gap','world.npc.loaded','world.npc.killed','world.chunks.forced')) {
    $broken=@{ticks=3600;elapsedMillis=180000;distributions=@($valid.distributions | Where-Object { $_.name -ne $field })}
    Expect-Rejected { Test-FormationCostDump $broken 50 180 } "missing $field"
}
foreach ($fault in @('partialStart','missingTick','wrongSum','missingGap','skippedTick','dead','unloaded','unforced','saturated')) {
    $broken=$valid | ConvertTo-Json -Depth 6 | ConvertFrom-Json
    switch ($fault) {
        'partialStart' {$broken.distributions[0].min=0; $broken.distributions[0].count=3601}
        'missingTick' {$broken.distributions[0].count=3599}
        'wrongSum' {$broken.distributions[0].sum=179950}
        'missingGap' {$broken.distributions[1].count=3599}
        'skippedTick' {$broken.distributions[1].max=2}
        'dead' {$broken.distributions[3].max=1}
        'unloaded' {$broken.distributions[2].min=49}
        'unforced' {$broken.distributions[4].min=0}
        'saturated' {$broken.distributions[4].max=2000}
    }
    Expect-Rejected { Test-FormationCostDump $broken 50 180 } $fault
}
Write-Host "M414C HARNESS PASS checks=$count"
exit 0
