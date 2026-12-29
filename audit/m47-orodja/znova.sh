# znova.sh [sveze] : builds, packs, stops the test server and gives it the new JAR (sveze = also the land anew); then start it again
O=/c/Users/jakak/Desktop/customNPC_rework/.overnight; cd $O; X=$O/vik-gradnja/audit/m47-orodja
printf 'stop\n' > vik-streznik/ukazi
bash vik-hitro.sh || exit 1; grep -q "BUILD SUCCESSFUL" vik-hitro.log || exit 1
bash vik-paket.sh > vik-paket.log 2>&1
for i in $(seq 40); do rm -f vik-streznik/mods/CustomNPCs-Rework*.jar 2>/dev/null && [ ! -e vik-streznik/mods/CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar ] && break; sleep 1; done
SP=${SP:-/c/Users/jakak/AppData/Local/Temp/claude/s/481215359458/scratchpad} bash $X/sveze.sh ${1:-jar} | tail -1; sha256sum vik-streznik/mods/CustomNPCs-Rework*.jar | cut -c1-12
