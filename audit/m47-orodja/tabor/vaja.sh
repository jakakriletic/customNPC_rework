# vaja.sh <time> : fresh copy as the live server is now (old JAR, old scripts); then naseli-tabor.sh kopija settles it as it will on the live one
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; cd $O
printf 'stop\n' > vik-streznik/ukazi; for i in $(seq 60); do netstat -ano | grep -q "25897.*LISTENING" || break; sleep .5; done; sleep 2
STAR=1 bash tabor/nov-svet.sh; rm -f vik-streznik/tek.log
(nohup "/c/Program Files/nodejs/node.exe" m32-gradnja/audit/m27-orodja/paket.js streznik vik-streznik 180 -Drework.diag.player=true > tabor/streznik.log 2>&1 &)
for i in $(seq 200); do grep -q "Done (" vik-streznik/tek.log 2>/dev/null && break; sleep .5; done
bash tabor/ukaz.sh kopija "gamerule doMobSpawning false" "time set $1"; sleep 12; LOGP=400 bash tabor/naseli-tabor.sh kopija
