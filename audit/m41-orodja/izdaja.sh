# M41: bash izdaja.sh <mapa streznika v .overnight> <mapa klienta v .overnight> : koncni.mjs s paketom na namenskem strezniku (vrata 25937); odgovori v <klient>/qa/guns.txt, slike gun-p-*.png
cd "$(dirname "$0")/../../.."; T=m40-gradnja/audit; S=$1; K=$2
node $T/m41-orodja/koncni.mjs > $K/qa/koncni.txt; rm -f $S/tek.log $K/screenshots/gun-p-*
(node $T/m27-orodja/paket.js streznik $S 12 > $S/node.log 2>&1 &)
for i in $(seq 150); do grep -q 'Done (' $S/tek.log 2>/dev/null && break; sleep 1; done; grep 'Done (' $S/tek.log | cut -c1-120
node $T/m41-orodja/igra.js $K $K/qa/koncni.txt 420 25937; echo stop > $S/ukazi; grep -v '^shot' $K/qa/guns.txt
