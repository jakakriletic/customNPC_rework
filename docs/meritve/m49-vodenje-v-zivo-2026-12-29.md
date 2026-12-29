# M49: vodenje NPC-jev v živo (29. 12. 2026)

Ukaz `/rwlive`, gostitelj `rework/live`, logika `tools/live/director.js`, ročaj `tools/live/zivo.sh`.
Preizkus na kopiji sveta: `hunt vikings/not=tower,gate <igralec>` → 25 borcev po 1,3 s, pri igralcu po 40 s, sledijo ob begu,
po smrti domov v štiri skupine; ponovni zagon strežnika med potjo domov: nadaljujejo. Menjava `director.js` med tekom deluje;
pokvarjena različica pusti staro (test `LiveScriptTest`). Brez ukazov skripta spi.

## Ozemlje Skarnvika (29. 12., na živem strežniku)

Lastnik je pri stolpu priklical 17 »Sužnji drhal«; nihče se ni zganil, ker so stražarji za sovražnike šteli le vojake vojsk, pametne NPC-je in sovražne frakcije.
Zdaj je na njihovi zemlji (`LAND` v `viking_life.js`, x -715..-300, z 120..440) sovražnik vsak tujec, ki ga kdo vidi: dobi oznako `vik_foe`, prosti borci gredo nadenj z `/rwlive defend`.
Živo: 21 mož je na ukaz pobilo vseh 17 (en padel); nato so 3 priklicane tujce opazili sami in poslali 20 mož brez ukaza.
