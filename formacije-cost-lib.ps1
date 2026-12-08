# M4.14c report validation. Missing/duplicate data must fail, never look like zero cost.
function Get-FormationCostProcesses([object[]]$Snapshot, [hashtable]$Known, [int]$RootId) {
    # Classify ancestry and Java from ONE CIM snapshot. Two queries race when
    # gradlew starts a JVM between the tree query and the Java query.
    # Retain observed descendants after the wrapper exits, but never trust a
    # reused PID: the creation time must still match the observed process.
    $owned = @{}
    foreach ($process in $Snapshot) {
        $processId = [int]$process.ProcessId
        # System/idle processes can have no creation time; they cannot become
        # owned. A Java process with missing identity remains foreign below.
        if ($null -eq $process.CreationDate) { continue }
        if ($Known.ContainsKey($processId) -and $Known[$processId] -eq $process.CreationDate) {
            $owned[$processId] = $process.CreationDate
        }
    }
    if ($RootId -gt 0 -and -not $owned.ContainsKey($RootId)) { throw 'Launcher identity missing/changed' }
    do {
        $added = $false
        foreach ($process in $Snapshot) {
            $processId = [int]$process.ProcessId
            $parentId = [int]$process.ParentProcessId
            if ($null -ne $process.CreationDate -and -not $owned.ContainsKey($processId) -and $owned.ContainsKey($parentId) -and
                $process.CreationDate -ge $owned[$parentId]) {
                $owned[$processId] = $process.CreationDate
                $added = $true
            }
        }
    } while ($added)
    $foreign = @(); $ownJava = @()
    foreach ($process in $Snapshot) {
        if ($process.Name -notin @('java.exe','javaw.exe')) { continue }
        if ($owned.ContainsKey([int]$process.ProcessId)) { $ownJava += $process; continue }
        # Reject every foreign JVM, even if its command line cannot be read.
        $foreign += $process
    }
    return [pscustomobject]@{owned=$owned; foreign=$foreign; ownJava=$ownJava}
}

function Test-FormationCostStartup([string]$Log, [string]$World) {
    # RWPRIVZETO is emitted only through LogWriter (FINE/CustomNPCs). Do not
    # use the command-output deduplication filter for startup diagnostics.
    if ($Log -notmatch ('Preparing level "'+[regex]::Escape($World)+'"') -or
        $Log -notmatch 'RWPRIVZETO 1 ') { throw 'Wrong isolated world/defaults' }
    return $true
}
function Get-FormationCostProperties([string]$Text) {
    # This fixture uses plain key=value entries. Reject unsupported encodings
    # rather than silently ignoring a semantic change during cleanup.
    $keys = New-Object 'Collections.Generic.HashSet[string]' ([StringComparer]::Ordinal)
    $entries = @()
    foreach ($line in ($Text -split "`n")) {
        $entry = $line.TrimEnd([char]"`r").TrimStart()
        if (-not $entry -or $entry.StartsWith('#') -or $entry.StartsWith('!')) { continue }
        if ($entry -notmatch '^([^=:\s\\]+)=' -or $entry.EndsWith('\')) { throw 'Unsupported server.properties entry' }
        if (-not $keys.Add($matches[1])) { throw 'Duplicate server.properties key' }
        $entries += $entry
    }
    if (-not $entries.Count) { throw 'Missing server.properties entries' }
    return ($entries | Sort-Object -CaseSensitive) -join "`n"
}
function Restore-FormationCostProperties([string]$Path, [byte[]]$Original, [string]$EvidencePath) {
    $observed = [IO.File]::ReadAllBytes($Path)
    [IO.File]::WriteAllBytes($EvidencePath, $observed)
    $encoding = [Text.Encoding]::GetEncoding(28591)
    if ((Get-FormationCostProperties $encoding.GetString($Original)) -cne
        (Get-FormationCostProperties $encoding.GetString($observed))) {
        throw 'server.properties settings changed; retained current file and original backup'
    }
    # DedicatedServer saves a new date comment on startup. Only after verifying
    # every setting and waiting for JVM exit may we restore the exact bytes.
    [IO.File]::WriteAllBytes($Path, $Original)
}

function Read-FormationCostProbe([string]$Log, [string]$Phase, [int]$N) {
    $clean = ($Log -split "`n" | Where-Object { $_ -notmatch '\[FINE/CustomNPCs\]' }) -join "`n"
    $summary = [regex]::Matches($clean, "M414C-P phase=$Phase n=(\d+) other=(\d+) targets=(\d+) hurt=(\d+) flying=(\d+)")
    if ($summary.Count -ne 1 -or [int]$summary[0].Groups[1].Value -ne $N) { throw "Invalid $Phase probe summary" }
    foreach ($i in 2..5) { if ([int]$summary[0].Groups[$i].Value -ne 0) { throw "Unexpected entities/combat/navigation in $Phase" } }
    $members = @{}
    foreach ($m in [regex]::Matches($clean, "M414C-M phase=$Phase uuid=([0-9a-f-]{36}) x=(-?\d+\.\d+) z=(-?\d+\.\d+) age=(\d+)")) {
        $id = $m.Groups[1].Value
        if ($members.ContainsKey($id)) { throw "Duplicate $Phase UUID $id" }
        $members[$id] = [pscustomobject]@{
            x = [double]::Parse($m.Groups[2].Value, [Globalization.CultureInfo]::InvariantCulture)
            z = [double]::Parse($m.Groups[3].Value, [Globalization.CultureInfo]::InvariantCulture)
            age = [int]$m.Groups[4].Value
        }
    }
    if ($members.Count -ne $N) { throw "Incomplete $Phase members" }
    return $members
}
function Get-FormationCostDistribution($Dump, [string]$Name) {
    $rows = @($Dump.distributions | Where-Object { $_.name -eq $Name })
    if ($rows.Count -ne 1 -or $rows[0].count -le 0) { throw "Missing distribution $Name" }
    return $rows[0]
}
function Test-FormationCostDump($Dump, [int]$N, [int]$Seconds) {
    if ($null -eq $Dump -or $Dump.ticks -lt (18 * $Seconds) -or $Dump.elapsedMillis -lt (1000 * $Seconds)) { throw 'Incomplete measurement window' }
    $per = Get-FormationCostDistribution $Dump 'npc.per.tick'
    $gap = Get-FormationCostDistribution $Dump 'npc.tick.gap'
    $loaded = Get-FormationCostDistribution $Dump 'world.npc.loaded'
    $killed = Get-FormationCostDistribution $Dump 'world.npc.killed'
    $forced = Get-FormationCostDistribution $Dump 'world.chunks.forced'
    # Warmed collector + reset: exactly one complete sample per measured tick.
    # Never excuse a zero/partial first sample or silently drop a missing tick.
    if ($per.count -ne $Dump.ticks -or $per.sum -ne ([long]$N * $Dump.ticks) -or
        $gap.count -ne $Dump.ticks -or $gap.sum -ne $Dump.ticks -or $gap.min -ne 1) { throw 'Incomplete per-tick diagnostic samples' }
    if ($per.min -ne $N -or $per.max -ne $N -or $gap.max -ne 1 -or $loaded.min -ne $N -or $loaded.max -ne $N -or $killed.max -ne 0) { throw 'Not every expected live member ticked throughout the window' }
    if ($forced.min -le 0 -or $forced.max -ge 2000) { throw 'Forced-chunk condition failed' }
    return $true
}
