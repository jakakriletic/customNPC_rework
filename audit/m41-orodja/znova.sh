# bash znova.sh <mapa klienta> <keys.txt>: konca prejsnji poskusni klient (quit), vlozi zadnji poskusni JAR in ga zazene znova s temi ukazi
R=/c/Users/jakak/Desktop/customNPC_rework/.overnight; K=$R/$1; N=CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar
for i in 1 2 3 4 5 6 7 8 9 10 11 12; do powershell.exe -NoProfile -Command "(Get-CimInstance Win32_Process -Filter \"name='java.exe'\").CommandLine" | grep -q "gameDir.*$1 " || break; [ -f $K/qa/keys.txt ] || echo quit > $K/qa/keys.txt; sleep 3; done
rm -f $K/qa/keys.txt $K/qa/guns.txt; cp $R/m40-hitro/$N $K/mods/$N && cd $(dirname $0) && exec node igra.js $1 $2 2700
