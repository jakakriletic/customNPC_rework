# usage: scena.sh name warmup measure extra...
NAME=$1; W=$2; M=$3; shift 3
powershell.exe -NoProfile -ExecutionPolicy Bypass -File ./k-run.ps1 -Variant idle -N 200 -Oprema 1 -Warmup $W -Measure $M -Lod 32 -Far 2 -ImpostorStart 56 -Pokrivalo 1 -Napisi 1 -RenderBox 1 -Instancing 1 -JsonPath "C:/Users/jakak/Desktop/customNPC_rework/audit/$NAME.json" "$@" > audit/$NAME.log 2>&1; echo "exit $?"
grep -E "PADLO|K2[0-9]|scena|p50|Izjema|throw" audit/$NAME.log | cut -c1-1000
grep -nE "RWSCENE|rework-core.*(NI uspel|sidro)|Exception|ERROR" dev/run/logs/latest.log | sort | uniq -c | head -30 | cut -c1-260
