# fresh copy of the world is running: player joins, four characters around him
X=$(cd "$(dirname "$0")" && pwd); bash $X/cakaj.sh
bash $X/do.sh 4 - "RWTEST|has come|no such" "gamerule doMobSpawning false" "gamerule doDaylightCycle false" "time set 3000" "rwdiag player jakakriletic join 740 240 creative" "soul new gregor 700 76 265" "soul new marija 698 76 258" "soul new senca 688 76 258"
bash $X/do.sh 2 - "RWTEST" "soul lord Gregor jakakriletic" "soul lord Marija jakakriletic" "soul lord Senca jakakriletic" "rwdiag player jakakriletic run 697 262"
