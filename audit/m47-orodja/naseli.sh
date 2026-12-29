# naseli.sh <cast.txt> : the commands that bring the people of the village into the world (% = space; a clone appears one block above)
while IFS='|' read -r c p n; do IFS=, read -r x y z <<< "$p"; echo "noppes clone spawn ${c// /%} 14 $x,$((y-1)),$z ${n// /%}"; done < $1
