# test JAR without the unit tests, into the test server
X=$(cd "$(dirname "$0")" && pwd); O=${O:-/c/Users/jakak/Desktop/customNPC_rework/.overnight}
cd $O/m27-gradnja; git ls-files -mo --exclude-standard -- dev | while read f; do cmp -s "$f" "$O/m27-izdaja/$f" || cp "$f" "$O/m27-izdaja/$f"; done
sed 's/buildPatchedMod/buildPatchedMod -x test/' $X/polna27.sh > $X/polnahitra.sh; bash $X/polnahitra.sh > $X/hitra.log 2>&1; grep -E "error:|BUILD" $X/hitra.log
bash $X/paket27.sh 2>&1 | grep -E "^[0-9a-f]{64}$|FAIL|rror"
cp $O/m27-izdaja/dev/build/libs/koncni/*21Nov19.jar $O/m27-streznik/nov-jar/ && echo copied
