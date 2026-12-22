# Siegius Mysterious Man and Mace Rider (-What behemoth: the Behemoth) in a real integrated dev client, isolated run directory
# (.overnight/siegius/run-<time>), window beside the screen and silent. Pictures and proof go to -Out.
# Functional check with pictures, not a timing run.
param([string]$Out = (Join-Path $PSScriptRoot '.overnight/siegius'), [int]$Seconds = 420, [ValidateSet('pair','behemoth')][string]$What = 'pair',
      [string]$BaseConfig = (Join-Path $PSScriptRoot 'dev/run/config'), [string]$Jdk = (Join-Path $PSScriptRoot '.tools/jdk8'))
$ErrorActionPreference = 'Stop'
$work = Join-Path $PSScriptRoot ('.overnight/siegius/run-' + (Get-Date -Format 'yyyy-MM-dd-HHmmss'))
New-Item -ItemType Directory -Force -Path $work, $Out | Out-Null
Copy-Item -LiteralPath $BaseConfig -Destination (Join-Path $work 'config') -Recurse
$cfg = Join-Path $work 'config/CustomNpcs.cfg'
$text = [IO.File]::ReadAllText($cfg) -replace '(?m)^RwAnimCore=\d+', 'RwAnimCore=1'
[IO.File]::WriteAllText($cfg, $text, (New-Object Text.UTF8Encoding $false))
Set-Content -LiteralPath (Join-Path $work 'options.txt') -Encoding ascii -Value @('soundCategory_master:0.0', 'pauseOnLostFocus:false',
    'fov:0.0', 'maxFps:60', 'enableVsync:false', 'guiScale:2', 'renderDistance:8', 'tutorialStep:none', 'particles:0')
$job = Join-Path $work 'siegius.job'
$proof = Join-Path $Out 'proof.json'
[IO.File]::WriteAllLines($job, @('siegius=1', ('what=' + $What), ('out=' + $proof.Replace('\', '/'))))
Remove-Item -LiteralPath $proof -ErrorAction SilentlyContinue
$log = Join-Path $work 'client.log'
$env:JAVA_HOME = $Jdk
Remove-Item Env:NoDefaultCurrentDirectoryInExePath -ErrorAction SilentlyContinue
$psi = New-Object Diagnostics.ProcessStartInfo
$psi.FileName = $env:ComSpec
$psi.WorkingDirectory = Join-Path $PSScriptRoot 'dev'
$psi.Arguments = '/c gradlew.bat runClient --offline --no-daemon --console=plain -I "{3}" "-PrwRunDir={0}" "-PrwHarness={1}" > "{2}" 2>&1' -f $work.Replace('\', '/'), $job.Replace('\', '/'), $log, (Join-Path $PSScriptRoot 'tools/rig/beside.gradle')
$psi.UseShellExecute = $false
$psi.CreateNoWindow = $true
$client = [Diagnostics.Process]::Start($psi)
if (-not $client.WaitForExit($Seconds * 1000)) { & taskkill.exe /PID $client.Id /T /F | Out-Null; Write-Host 'FAIL timeout' }
Select-String -LiteralPath $log -Pattern 'SIEGIUS (CHECK|DONE)|error:|BUILD|RWRIG|NoSuch|GL error|Ticking' -CaseSensitive | Select-Object -First 60 | ForEach-Object Line
if ((Test-Path -LiteralPath $proof) -and (Get-Content -LiteralPath $proof -Raw | ConvertFrom-Json).success) { Write-Host "OK $proof"; exit 0 }
Write-Host "FAIL see $log"
exit 1
