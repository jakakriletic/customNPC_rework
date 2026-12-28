cd /c/Users/jakak/Desktop/customNPC_rework/.overnight; rm -f razredi-streznik/tek.log
node m31-gradnja/audit/m27-orodja/paket.js streznik razredi-streznik 4 > razredi-streznik/node.log 2>&1 &
for i in $(seq 300); do grep -q 'Done (' razredi-streznik/tek.log 2>/dev/null && break; sleep .5; done
cmdf() { printf '%s\n' "$@" > razredi-streznik/u.new; mv razredi-streznik/u.new razredi-streznik/ukazi; }
cmdf "rwarmy create zima faction:2" "rwarmy class zima" "rwarmy class zima nekaj" "rwarmy class zima pikeman 5" "rwarmy class nivoj pikeman 5"; sleep 2; cmdf stop; wait
grep -E "Done|RWARMY|ERROR|NoClassDef|ClassNotFound|Exception" razredi-streznik/tek.log | cut -c1-220 | tail -30
