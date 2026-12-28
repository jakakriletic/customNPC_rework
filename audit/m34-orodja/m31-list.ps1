param([string]$pre="slaves-",[string]$dir,[string]$out,[int]$cols,[int]$w,[string]$names)
Add-Type -AssemblyName System.Drawing
$n=$names -split ',';$h=[int]($w*9/16);$r=[math]::Ceiling($n.Count/$cols)
$b=New-Object Drawing.Bitmap ($cols*$w),($r*$h);$g=[Drawing.Graphics]::FromImage($b);$g.InterpolationMode='HighQualityBicubic';$f=New-Object Drawing.Font 'Arial',14
for($i=0;$i -lt $n.Count;$i++){$p="$dir\$pre$($n[$i]).png";$im=[Drawing.Image]::FromFile($p);$x=($i%$cols)*$w;$y=[math]::Floor($i/$cols)*$h;$g.DrawImage($im,$x,$y,$w,$h);$g.DrawString($n[$i],$f,[Drawing.Brushes]::Red,$x+4,$y+4);$im.Dispose()}
$b.Save($out)
