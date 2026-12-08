# M4.13 (S15): cost of soft path following in the boj-500 fight (M2.4 fixture and conditions), one
# repetition per arm (Q92: RwPathFollowSoft stays 0, cost is data). Each arm gets a fresh world and
# measures pathFollow time with '/rwpath cas 1' (RwPath 1 = default S14b), so the share of the tick
# spent following paths is comparable between arms (M5.10/M5.11 method). The switch is set at run
# time with '/rwpath mehko N'; dev/run/config is not changed.
#     .\mehko-cost-run.ps1
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$audit = Join-Path $root 'audit'
New-Item -ItemType Directory -Force -Path $audit | Out-Null
$stamp = Get-Date -Format 'yyyy-MM-dd-HHmmss'
$codes = @{}
$paths = @{}
$psExe = (Get-Process -Id $PID).Path
if ([string]::IsNullOrWhiteSpace($psExe)) { $psExe = 'powershell.exe' }
foreach ($arm in @(0, 1)) {
    Write-Host ''
    Write-Host ("===== M4.13 cena: RwPathFollowSoft={0} (boj-500) =====" -f $arm)
    & (Join-Path $root 'testworld.ps1')
    if ($LASTEXITCODE -ne 0) { throw 'Fresh perf world setup failed.' }
    $paths[$arm] = Join-Path $audit ("m413-cost-boj500-mehko{0}-{1}.json" -f $arm, $stamp)
    # perf-run holds .scenarij.lock until its process ends (M2.6b), so each arm runs in its own
    # child process of the same PowerShell host (as ponovitve-run.ps1 does); otherwise the second
    # arm's testworld.ps1 sees the first arm's lock and stops.
    & $psExe -NoProfile -ExecutionPolicy Bypass -File (Join-Path $root 'perf-run.ps1') -Variants boj -Counts 500 -RwPath 1 -RwPathCas -RwMehko $arm -JsonPath $paths[$arm]
    $codes[$arm] = $LASTEXITCODE
    Write-Host ("  izhodna koda {0}, zapis {1}" -f $codes[$arm], $paths[$arm])
}

Write-Host ''
Write-Host '===== M4.13 cena: primerjava (podatek, Q92) ====='
$keys = @('mspt.povp', 'mspt.p50', 'mspt.p95', 'alok.MBnaS', 'rwpath.sledenje.delez', 'rwpath.sledenjNaTick',
          'rwpath.kandidatovNaTick', 'rwmehko.sledenj', 'rwmehko.doseglo', 'rwmehko.preslo', 'rwmehko.brezRezanja')
$vals = @{}
foreach ($arm in @(0, 1)) {
    $vals[$arm] = $null
    if (Test-Path -LiteralPath $paths[$arm]) { $vals[$arm] = (Get-Content -LiteralPath $paths[$arm] -Raw -Encoding UTF8 | ConvertFrom-Json).velicine }
}
foreach ($k in $keys) {
    $a = if ($null -ne $vals[0]) { $vals[0].$k } else { $null }
    $b = if ($null -ne $vals[1]) { $vals[1].$k } else { $null }
    Write-Host ("  {0,-26} mehko0={1,-14} mehko1={2}" -f $k, $a, $b)
}
$ok = ($codes[0] -eq 0) -and ($codes[1] -eq 0) -and ($null -ne $vals[0]) -and ($null -ne $vals[1])
if ($ok) { Write-Host 'M4.13 cena USPESNO (obe veji izmerjeni).'; exit 0 }
Write-Host ("M4.13 cena NEUSPESNO: kodi {0}/{1}" -f $codes[0], $codes[1])
exit 1
