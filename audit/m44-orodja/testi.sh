# bash testi.sh <vzorec testov> : samo izbrani testi enot (npr. '*staffs*')
export JAVA_HOME="C:/Users/jakak/Desktop/customNPC_rework/.tools/jdk8" NPCB_MOD_DIR=C:/Users/jakak/Desktop/barittone_for_npc_rework/mod; unset NoDefaultCurrentDirectoryInExePath
cd /c/Users/jakak/Desktop/customNPC_rework/.overnight/m40-gradnja/dev && ./gradlew.bat test --tests "$1" --offline 2>&1 | grep -E "FAILED|error:|Test|tests completed|BUILD|at noppes" | head -40
