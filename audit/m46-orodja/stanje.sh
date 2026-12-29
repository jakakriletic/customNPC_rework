n=$(wc -l < tek.log); echo "slave info
slave plans
forge tps" > ukazi; sleep 3; tail -n +$n tek.log | grep -v davincis | grep "crew \|stock\|mine at\|site \|lots \|Overall" | sed 's/.*DedicatedServer\]: //' | cut -c1-${1:-230}
grep -a "RWSLAVE done" tek.log | wc -l; grep -ac "RWSLAVE rescue" tek.log; grep -a "Can't keep up" tek.log | tail -1 | cut -c1-160
