# stej.sh <n> <s>: living members every s seconds
for i in $(seq $1); do bash audit/m31-orodja/do.sh $2 - "loaded=|RWDRAGON|Overall|Mrazgaur|Zmaj" "rwarmy list" "zmaj info" "forge tps" | sed -E 's/RWARMY army ([A-Za-z]+) .*loaded=/\1 /; s/^>>>.*//' | grep . | tr '\n' '|' | cut -c1-520; echo; done
