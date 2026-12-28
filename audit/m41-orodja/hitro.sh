# M41: hiter poskusni JAR: prevede in nove razrede ter slike vlozi v kopijo namescenega JAR-a (samo za poskuse, nikoli za izdajo)
# bash hitro.sh <mapa klienta v .overnight> [druga mapa ...]
R=/c/Users/jakak/Desktop/customNPC_rework; W=$R/.overnight/m40-gradnja; N=CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar; T=$R/.overnight/m40-hitro
export JAVA_HOME="C:/Users/jakak/Desktop/customNPC_rework/.tools/jdk8" NPCB_MOD_DIR=C:/Users/jakak/Desktop/barittone_for_npc_rework/mod; unset NoDefaultCurrentDirectoryInExePath
cd $W/dev && ./gradlew.bat reobfJar --offline -q 2>&1 | grep -A3 "error:\|FAILURE\|wrong" | head -60
rm -rf $T/x; mkdir -p $T/x; cd $T/x && unzip -qo $W/dev/build/libs/customnpcs-patch-classes-0.0.0-baseline.jar -x 'META-INF/*' || exit 1
[ -f $T/osnova.jar ] || cp "/c/Users/jakak/curseforge/minecraft/Instances/Giga Advantura/mods/$N" $T/osnova.jar
cp $T/osnova.jar $T/$N && $JAVA_HOME/bin/jar uf "$(cygpath -m $T/$N)" noppes $(ls -d net assets 2>/dev/null)
for k in "$@"; do cp $T/$N $R/.overnight/$k/mods/$N && echo "$k: $(sha256sum $T/$N | cut -c1-12)"; done
