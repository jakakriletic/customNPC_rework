# kje.sh : where the men of the camp are now (from the last report) and Halvdan
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; cd $O; grep -aE "^(Bodvar|Sigmund|Hrafn|Vidar|Kari|Thora|Starkad|Ivar|Arne|Dagny|Floki|Toke) " vik-streznik/tek.log | tail -12 | cut -c1-90 | paste -sd'|' | sed 's/|/  |  /g'
