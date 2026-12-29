# do.sh <seconds> <until-regex|-> <filter> 'cmd' ...   sends commands to the test server and shows the filtered log
K=${O:-/c/Users/jakak/Desktop/customNPC_rework/.overnight}/vik-streznik; S=$1; U=$2; F=$3; shift 3
A=$(stat -c %s $K/tek.log)
if [ $# -gt 0 ]; then printf '%s\n' "$@" > $K/ukazi.new; mv $K/ukazi.new $K/ukazi; fi
for i in $(seq $((S*2))); do sleep 0.5; [ "$U" != - ] && tail -c +$((A+1)) $K/tek.log | grep -qE "$U" && { sleep 1; break; }; done
tail -c +$((A+1)) $K/tek.log | grep -E "$F" | sed -E 's/^\[([0-9:]+)\] \[[^]]*\] (\[[^]]*\]: |\[[^]]*\]: )?/\1 /; s/\[noppes[^]]*\]: //; s/\[CustomNPCs\]: //' | grep -vE "skin|reads: .Server|spike|tektopia|davincisvessels|movingworld|FINE.*(CommandRwDiag|CommandRwArmy)" | sed -E "s#^\[([0-9:]+)\]\[[^]]*\]\[[^]]*\] #\1 #" | grep -vE "Norman razmi" | cut -c1-460
