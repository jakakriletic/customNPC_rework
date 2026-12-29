# ukaz.sh <kopija|zivo> 'command' ... ; K, W = server and world folder, LOG = its log
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; M=$1; shift
if [ $M = zivo ]; then L=(); for c in "$@"; do L+=("/$c"); done; MSYS_NO_PATHCONV=1 bash $O/scit47/mc.sh run "${L[@]}"; else printf '%s\n' "$@" > $O/vik-streznik/ukazi.new; mv $O/vik-streznik/ukazi.new $O/vik-streznik/ukazi; sleep 1; fi
