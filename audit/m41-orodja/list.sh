# bash list.sh <mapa klienta> <izhod.png> <vzorec> [stolpcev] [sirina]: zlozi slike v eno
cd /c/Users/jakak/Desktop/customNPC_rework/.overnight/$1/${MAPA:-screenshots}; c=${4:-4}; w=${5:-640}; l=$(ls gun-$3.png); n=$(echo "$l" | wc -l); i=(); f=""; k=0; for p in $l; do i+=(-i $p); f+="[$k:v]scale=$w:-1,drawtext=text='${p%.png}':fontcolor=white:fontsize=18:box=1:boxcolor=black@0.5:x=4:y=4[v$k];"; k=$((k+1)); done
g=""; x=""; h=$((w*9/16)); for ((j=0;j<k;j++)); do g+="[v$j]"; x+="$((j%c*w))_$((j/c*h))|"; done
[ $k = 1 ] && ffmpeg -y -v error "${i[@]}" -vf scale=$w:-1 "$2" || ffmpeg -y -v error "${i[@]}" -filter_complex "$f${g}xstack=inputs=$k:layout=${x%|}:fill=black" -frames:v 1 "$2"
