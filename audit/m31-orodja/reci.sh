# reci.sh 'line' ... : each line said by the player (or a raw command when it starts with /), then waits for the answer
X=$(cd "$(dirname "$0")" && pwd)
for l in "$@"; do case "$l" in /*) bash $X/do.sh ${W:-5} "${U:--}" "RWTEST|RWSOUL" "${l#/}" ;; *) bash $X/do.sh 22 "RWSOUL [a-z]+ (->|<- .not for)" "RWSOUL" "rwdiag player jakakriletic say $l";; esac; done | grep -vE "reads|looks$|stands$|says:" | cut -c1-600
