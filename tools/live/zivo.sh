#!/bin/bash
# zivo.sh [-k] [-f seconds] "order" ...   orders to the NPCs of the running server (/rwlive), with the answers.
#   -k  the test copy instead of the owner's server      -f n  then report what happens for n seconds (stops when no order is left)
#   -i  put the present director.js on the server first (taken at once, no restart)
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; H=$(cd "$(dirname "${BASH_SOURCE[0]}")"; pwd); K=0; F=0; I=0
while getopts kif: x; do case $x in k) K=1;; i) I=1;; f) F=$OPTARG;; esac; done; shift $((OPTIND-1))
[ $K = 1 ] && W=$O/vik-streznik/svet || W=/c/Users/jakak/Desktop/Servers/novadvantura/world
[ $I = 1 ] && { mkdir -p $W/customnpcs/live; cp $H/director.js $W/customnpcs/live/director.js; }
sendall() {
 if [ $K = 1 ]; then
  local L=$O/vik-streznik/tek.log A=$(stat -c %s $O/vik-streznik/tek.log); printf 'rwlive %s\n' "$@" > $O/vik-streznik/ukazi.new; mv $O/vik-streznik/ukazi.new $O/vik-streznik/ukazi; sleep 1.2
  tail -c +$((A+1)) $L | grep -a "DedicatedServer\|MinecraftServer\]" | sed -E 's/^\[[^]]*\] \[[^]]*\] ?(\[[^]]*\])?: //' | grep -vaE "^RWLIVE"
 else
  local c=(); for x in "$@"; do c+=("/rwlive $x"); done; bash $O/scit47/mc.sh run "${c[@]}" | grep -v "commands reported success\|^/rwlive.*-> " | sed 's/^    //'
 fi
}
[ $# -gt 0 ] && sendall "$@"
N=0; E=$((SECONDS+F)); [ $F -gt 0 ] && N=$(sendall "log 0" | grep -aoE "^[0-9]+ \(" | tail -1 | tr -dc 0-9); N=${N:-0}
while [ $SECONDS -lt $E ]; do sleep 4; R=$(sendall "log $N"); echo "$R" | grep -v "nothing new"; M=$(echo "$R" | grep -aoE "^[0-9]+ \(" | tail -1 | tr -dc 0-9); N=${M:-$N}; sendall orders | grep -q "no orders" && { echo "no orders left"; break; }; done
[ $F -gt 0 ] && sendall orders; true
