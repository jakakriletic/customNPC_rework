# M44: bash izdaja.sh <mapa streznika v .overnight> <mapa klienta v .overnight> <vrata> [kratko] : koncni.mjs s paketom na namenskem strezniku; odgovori v <klient>/qa/guns.txt, slike gun-p-*.png
cd "$(dirname "$0")/../../.."; T=m40-gradnja/audit; S=$1; K=$2
node $T/m44-orodja/koncni.mjs $4 > $K/qa/koncni.txt; rm -f $S/tek.log $K/screenshots/gun-p-*
(node $T/m27-orodja/paket.js streznik $S 12 > $S/node.log 2>&1 &)
(for i in $(seq 150); do grep -q 'Done (' $S/tek.log 2>/dev/null && break; sleep 1; done; echo 'op QA_Strelec' > $S/ukazi) &
node $T/m41-orodja/igra.js $K $K/qa/koncni.txt 560 $3; echo stop > $S/ukazi; grep -v '^shot' $K/qa/guns.txt
