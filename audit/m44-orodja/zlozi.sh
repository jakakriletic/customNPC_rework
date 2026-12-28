# bash zlozi.sh <izhod.png> <stolpcev> <sirina> <slika brez gun- in .png> ... : slike testnega klienta na en list
cd /c/Users/jakak/Desktop/customNPC_rework/.overnight/${KLIENT:-m40-klient}/screenshots; out=$1; c=$2; w=$3; shift 3; i=(); f=""; g=""; x=""; h=$((w*9/16)); k=0
for p in "$@"; do [ -f gun-$p.png ] || continue; i+=(-i gun-$p.png); f+="[$k:v]${REZ:+crop=$REZ,}scale=$w:$h:flags=${FLAGS:-bicubic},drawtext=text='$p':fontcolor=white:fontsize=16:box=1:boxcolor=black@0.5:x=4:y=4[v$k];"; g+="[v$k]"; x+="$((k%c*w))_$((k/c*h))|"; k=$((k+1)); done
[ $k = 0 ] && { echo "ni slik"; exit; }; [ $k = 1 ] && { ffmpeg -y -v error "${i[@]}" -vf scale=$w:-1 $out; exit; }
ffmpeg -y -v error "${i[@]}" -filter_complex "$f${g}xstack=inputs=$k:layout=${x%|}:fill=black" -frames:v 1 $out
