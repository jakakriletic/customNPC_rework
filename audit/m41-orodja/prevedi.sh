# bash prevedi.sh [naloga] [vrstic]: samo prevede in izpise napake
export JAVA_HOME="C:/Users/jakak/Desktop/customNPC_rework/.tools/jdk8" NPCB_MOD_DIR=C:/Users/jakak/Desktop/barittone_for_npc_rework/mod; unset NoDefaultCurrentDirectoryInExePath
cd /c/Users/jakak/Desktop/customNPC_rework/.overnight/m40-gradnja/dev && ./gradlew.bat ${1:-compileJava} --offline -q --daemon 2>&1 | grep -A2 -E "error:|errors|FAILURE|wrong" | sed -E 's/.*rework.staffs.//' | grep -v '^--' | head -${2:-160}
