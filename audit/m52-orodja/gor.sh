# gor.sh <n>: last n lines about Gorgon from the test server
grep -aE "GORGON|Gorgon:|RWSMART Gorgon|RWSOUL gorgon|RWRIG apply" ${O:-/c/Users/jakak/Desktop/customNPC_rework/.overnight}/m27-streznik/tek.log | grep -vE "FINE|skin" | sed -E 's/^\[([0-9:]+)\].*(GORGON|Gorgon:|RWSMART|RWSOUL|RWRIG)/\1 \2/' | tail -$1 | cut -c1-420
