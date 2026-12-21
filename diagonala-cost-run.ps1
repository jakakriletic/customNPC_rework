# M4.11: one boj-500 pair with soft following on, 120s warmup + 300s measurement.
# No cost gate: RwPathDiagonal remains 0. Only the controller invokes this harness.
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$stamp = Get-Date -Format 'yyyy-MM-dd-HHmmss'
$psExe = (Get-Process -Id $PID).Path
$paths = @{}; $codes = @{}
foreach ($arm in @(0,1)) {
    & (Join-Path $root 'testworld.ps1')
    if ($LASTEXITCODE -ne 0) { throw 'Fresh perf world setup failed.' }
    $paths[$arm] = Join-Path $root ("audit/m411-cost-diagonala{0}-{1}.json" -f $arm,$stamp)
    # Child processes release the scenario lock between arms (Q628).
    & $psExe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'perf-run.ps1') -Variants boj -Counts 500 -WarmupSeconds 120 -Seconds 300 -RwPath 1 -RwPathCas -RwPathIskanje -RwMehko 1 -RwDiagonala $arm -JsonPath $paths[$arm]
    $codes[$arm] = $LASTEXITCODE
}
$values = @{}
foreach ($arm in @(0,1)) {
    if (-not (Test-Path -LiteralPath $paths[$arm])) { throw "Missing cost evidence $arm" }
    $record = Get-Content -LiteralPath $paths[$arm] -Raw -Encoding UTF8 | ConvertFrom-Json
    if ($codes[$arm] -ne 0 -or -not $record.uspeh) { throw "Failed cost arm $arm" }
    $values[$arm] = $record.velicine
}
foreach ($key in @('mspt.povp','mspt.p50','mspt.p95','alok.MBnaS','rwpath.sledenje.delez','rwpath.iskanje.usNaKlic','rwdiagonala.iskanj')) {
    Write-Host ("{0}: diag0={1} diag1={2}" -f $key,$values[0].$key,$values[1].$key)
}
@{success=$true; package='M4.11.1'; arms=$paths; condition='boj-500, mehko1, S14b=1, 120s warmup/300s, one pair, cost is data'} |
    ConvertTo-Json -Depth 4 | Set-Content -Encoding UTF8 -LiteralPath (Join-Path $root "audit/m411-cost-$stamp.json")
exit 0
