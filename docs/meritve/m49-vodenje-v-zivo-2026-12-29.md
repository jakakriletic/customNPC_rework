# M49: vodenje NPC-jev v živo (29. 12. 2026)

Ukaz `/rwlive`, gostitelj `rework/live`, logika `tools/live/director.js`, ročaj `tools/live/zivo.sh`.
Preizkus na kopiji sveta: `hunt vikings/not=tower,gate <igralec>` → 25 borcev po 1,3 s, pri igralcu po 40 s, sledijo ob begu,
po smrti domov v štiri skupine; ponovni zagon strežnika med potjo domov: nadaljujejo. Menjava `director.js` med tekom deluje;
pokvarjena različica pusti staro (test `LiveScriptTest`). Brez ukazov skripta spi.
