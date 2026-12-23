# k.sh ime varianta N ogrevanje merjenje [dodatna stikala k-run]
R=/c/Users/jakak/Desktop/customNPC_rework; NAME=$1; V=$2; N=$3; W=$4; M=$5; shift 5
powershell.exe -NoProfile -ExecutionPolicy Bypass -File $(cygpath -w $R/k-run.ps1) -Variant $V -N $N -Warmup $W -Measure $M -Lod 32 -Far 2 -ImpostorStart 56 -Pokrivalo 1 -Napisi 1 -RenderBox 1 -JsonPath "C:/Users/jakak/Desktop/customNPC_rework/audit/$NAME.json" "$@" > $R/audit/$NAME.log 2>&1
echo "== $NAME"; grep -E "PADLO|p50|K5:" $R/audit/$NAME.log | cut -c1-330
