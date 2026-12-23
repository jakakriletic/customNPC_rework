# posodobi delovno kopijo iz glavne mape in sestavi koncni JAR (brez testov)
R=/c/Users/jakak/Desktop/customNPC_rework; W=$R/.overnight/m17-gradnja; cd $W
{ cat $R/.overnight/m17-novi.txt; git -C $R diff --name-only -- dev/src; } | sort -u | grep -v "CustomNpcs.java\|resources" | while read f; do mkdir -p "$(dirname "$f")"; cp "$R/$f" "$f"; done
export NPCB_MOD_DIR=C:/Users/jakak/Desktop/barittone_for_npc_rework/barritone_converted_for_entities/mod; [ -d "$NPCB_MOD_DIR" ] || export NPCB_MOD_DIR=C:/Users/jakak/Desktop/barittone_for_npc_rework/mod; export JAVA_HOME="$R/.tools/jdk8"
(cd dev && ./gradlew.bat buildPatchedMod -x test -x testOriginal --offline --no-daemon --console=plain 2>&1 | grep -E "BUILD|error")
bash /tmp/paket.sh > /tmp/paket.txt; grep -E "PASS|^[0-9a-f]{64}|NOVI|ODSTR|SPREM" /tmp/paket.txt; cp dev/build/libs/koncni/*.jar $R/.overnight/m17-klient/mods/
