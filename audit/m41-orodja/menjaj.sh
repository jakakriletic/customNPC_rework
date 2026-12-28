# M41: prevede in zamenja telesa metod v odprtem poskusnem klientu (igra.js), brez ponovnega zagona; nova polja in metode zahtevajo hitro.sh in nov zagon
# bash menjaj.sh Razred [Razred ...]   (iz rework/staffs/client, npr. Metal 'Metal$Sun')
R=/c/Users/jakak/Desktop/customNPC_rework; W=$R/.overnight/m40-gradnja; T=$R/.overnight/m40-hitro
export JAVA_HOME="C:/Users/jakak/Desktop/customNPC_rework/.tools/jdk8" NPCB_MOD_DIR=C:/Users/jakak/Desktop/barittone_for_npc_rework/mod; unset NoDefaultCurrentDirectoryInExePath
cd $W/dev && ./gradlew.bat reobfJar --offline -q 2>&1 | grep -A3 "error:\|FAILURE\|wrong" | head -40
rm -rf $T/m; mkdir -p $T/m; cd $T/m && unzip -qo $W/dev/build/libs/customnpcs-patch-classes-0.0.0-baseline.jar 'noppes/npcs/rework/staffs/*' 'noppes/npcs/rework/staffs/client/*' 'noppes/npcs/rework/dragon/*' || exit 1
(sleep 2; for c in "$@"; do for f in noppes/npcs/rework/staffs/client/$c.class; do n=${f%.class}; echo "redefine ${n//\//.} $(cygpath -m $T/m/$f)"; sleep 0.3; done; done; sleep 1; echo quit) | timeout 60 $JAVA_HOME/bin/jdb -connect com.sun.jdi.SocketAttach:hostname=127.0.0.1,port=5140 2>&1 | grep -i "error\|unsupp\|exception\|not" | head
