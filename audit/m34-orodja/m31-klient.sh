#!/bin/bash
# m31-klient.sh <script name> [seconds]: dev client of m31-gradnja plays O/<name>.txt in a fresh snow world
unset NoDefaultCurrentDirectoryInExePath
O=C:/Users/jakak/Desktop/customNPC_rework/.overnight
export JAVA_HOME=C:/Users/jakak/Desktop/customNPC_rework/.tools/jdk8 NPCB_MOD_DIR=C:/Users/jakak/Desktop/barittone_for_npc_rework/mod
cd $O/m31-gradnja; rm -rf dev/run/saves/zmaj; cp -r ../m28/${W:-ravno}/world dev/run/saves/zmaj; node audit/m28-orodja/svet-za-klienta.js dev/run/saves/zmaj; rm -f dev/run/screenshots/slaves-*.png
cd dev; timeout ${2:-170} ./gradlew runClient --offline --console=plain -PrwSlavesScript="$O/$1.txt" -PrwSet=RwArmies=1,RwAnimCore=1 -PrwProps=rework.slaves.world=zmaj > $O/m31-klient.log 2>&1
grep BUILD $O/m31-klient.log; grep -v "^shot\|Killed" $O/$1.txt.out | cut -c1-230 | tail -30; ls run/screenshots; grep -n "Exception\|at noppes" run/logs/latest.log | grep -v Realms | head -12
