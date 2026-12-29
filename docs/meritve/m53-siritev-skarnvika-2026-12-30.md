# M53: Skarnvik se širi (30. 12. 2026, živi strežnik)

Lastnik: vodja sužnjev naj sam nadgrajuje vas (zid, hiše, tabori). Torsten gradi po seznamu `works` v `vikings.json`; dodanih je 26 del, 9400 blokov
(![načrt](m53-siritev-nacrt.png)): zid z dvema vratoma in 4 stolpi okrog kmetije, polj, rudnika in nove vzhodne četrti, 6 hiš, dolga hiša sužnjev, vojašnica,
tabora Ravnsborg (-607 193) in Bjornsgard (-363 221), runski kamni; nazadnje podre staro palisado. Sužnjev je 20 (10 novih), v skrinje je bilo dano 42 skladov hlodov, ker ob vasi skoraj ni dreves.
Ko je stavba končana, pridejo njeni ljudje (`PLAN.growth`, `grow` v `viking_life.js`): skupaj 20 borcev in 10 vaščanov, vsaka stavba enkrat.
Izdelava: `tools/clones/vikings/sirjenje` (`nacrt.py` riše po živi zemlji, `make_growth.py` doda v recept in načrt ljudi). Vpis na živi strežnik: stanje vasi na `stage` 5, `/rwvillage load`, `/noppes script reload`.

**Popravljena obramba:** ob 23:39 je Jarl razglasil vojno z 0 možmi, ker so bili vsi že na lovu; zastavica `W.great` je nato blokirala samodejno obrambo in napada 37 sužnjev ob 00:14 ni prijavila.
Vojna brez mož zdaj ugasne, tujci na domači zemlji so naloga obrambe, ob vasi (`HEART`) pa opazijo vsakogar pod milim nebom.

## Pogrebi in žalovanje
Kdor od vaščanov ali borcev pade, se zapiše (`vik dead` v podatkih sveta). Podnevi, ko ni boja in stoji pokopališče (-534 72 348, pred južnimi vrati), gre do 14 ljudi na pogreb (`/rwlive gather`):
Groa začne, Egil pove o vsakem nekaj besed, na grob pridejo kamen, tabla z imenom in roža, na koncu rog. Dan po pogrebu govorijo o mrtvih. Napad pogreb prekine, obramba vzame tudi pogrebce. Do 5 mrtvih naenkrat, 24 grobov.
Prvih deset padlih (zadnji napadi 29. in 30. 12.) je vpisanih v `PLAN.fallen`. Voditelji (Sigurd in drugi) in sužnji niso zajeti.
