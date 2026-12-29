cd /c/Users/jakak/Desktop/customNPC_rework/.overnight/m46-streznik; rm -f potek.txt
while true; do echo "== $(date +%H:%M:%S)" >> potek.txt; bash stanje.sh 260 >> potek.txt 2>/dev/null; grep -aq "RWSLAVE.*\|Finished: \|Kon.ano: " tek.log; [ -f nehaj ] && break; grep -aq "BUILD\|DONE" potek.txt && tail -30 potek.txt | grep -q "gradom DONE" && break; sleep 40; done
