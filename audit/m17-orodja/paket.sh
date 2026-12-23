# Varied + LOTR oprema -> koncni JAR; primerjava z namescenim
R=/c/Users/jakak/Desktop/customNPC_rework; W=$R/.overnight/m17-gradnja; L=$W/dev/build/libs; V=/c/Users/jakak/Desktop/ladja_mod/_packlab-multiplayer-20261031/mods/VariedCommodities_1.12.221nov19.jar
P="powershell.exe -NoProfile -ExecutionPolicy Bypass -File"
$P $(cygpath -w $W/verify-package.ps1) 2>&1 | head -1
$P $(cygpath -w $W/bundle-varied.ps1) -VariedJar "$(cygpath -w $V)" -ReworkJar "$(cygpath -w $L/CustomNPCs_1.12.2-01Oct19-workspace.jar)" 2>&1 | tail -1 | cut -c1-120
mkdir -p $L/koncni; rm -f $L/koncni/*.jar; N=CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar
$P $(cygpath -w $R/integrations/lotr-gear/bundle-lotr.ps1) -ReworkJar "$(cygpath -w $L/$N)" -Output "$(cygpath -w $L/koncni/$N)" -GearJar "$(cygpath -w $R/integrations/lotr-gear/build/libs/rework-lotr-gear.jar)" 2>&1 | tail -1 | cut -c1-160
ls -la $L/koncni; sha256sum $L/koncni/$N | cut -d' ' -f1
node $R/audit/m17-orodja/jardiff.js "C:/Users/jakak/curseforge/minecraft/Instances/Giga Advantura/mods/$N" "$(cygpath -m $L/koncni/$N)"
