# postavi.sh: waits until the owner's server runs, then places Gorgon in the castle courtyard, once
Z=/c/Users/jakak/Desktop/customNPC_rework/.overnight/m35-orodja/ziv.sh
until bash $Z "/soul list" 2>/dev/null | grep -q "Mad Knight"; do sleep 10; done
sleep 25
if bash $Z "/soul list" | grep -q "Gorgon (gorgon)"; then echo "ze stoji"; exit 0; fi
bash $Z "/soul new gorgon 745 106 268" "/soul lord Gorgon jakakriletic" "/rwrig apply Gorgon gorgon.rig.json"
sleep 5; bash $Z "/soul list" "/rwrig info Gorgon" | grep -i gorgon | cut -c1-300
