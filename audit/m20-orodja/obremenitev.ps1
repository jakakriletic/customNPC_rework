# Kdo zaseda procesor: povprecje 5 s, v jedrih.
$a=@{};Get-Process|%{if($_.CPU){$a[$_.Id]=$_.CPU}};Start-Sleep 5
Get-Process|%{if($_.CPU -and $a.ContainsKey($_.Id)){[pscustomobject]@{Id=$_.Id;Ime=$_.ProcessName;Jeder=[math]::Round(($_.CPU-$a[$_.Id])/5,2);MB=[int]($_.WorkingSet64/1MB)}}}|Sort-Object Jeder -Descending|Select-Object -First 9|Format-Table -AutoSize
