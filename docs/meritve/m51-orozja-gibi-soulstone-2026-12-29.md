# M51: orožje v roki, umirjeni gibi, tiha zmaga, soulstone z novimi skini (29. 12. 2026)

**Soulstone.** Klonske skripte izberejo skin enkrat in si to zapišejo (`videz`, `elza_variant`, `wallcity_variant`); kamen je nosil tudi ta zapis.
`FreshLook` ga pri izpustu pobriše iz kopije, skripta izbere znova, oprema ostane iz kamna. `novaperf` skripte množice zažene z zamikom, zato se oprema
vrne šele, ko skripta res izbere (največ 10 s). Nova klonska skripta naj uporabi zapis `videz`.
Preizkus na kopiji strežnika, 12 NPC-jev iz enega kamna: oprema ista 12/12 pri vseh šestih klonih; suženj, Winter Soldier, Wall City vitez in Svinjak dobijo različne skine (prej 6/6 enakih), jezdeci 12/12 na konjih.
Klon z enim samim skinom ostane enak.

**Orožje.** `Edge` (meč, sekira, topo, konica) poleg `Arms` (kako drži); posnetek pove, za katera je (`with`). Sekira in buzdovan hitreje zlomita ščit.
Test pokriva imena iz vanille, Varied Commodities, Spartan, Epic Knights in LOTR.

**Gibi.** 78 posnetkov (prej 69), generator `tools/anim/boj.mjs`: manjši odkloni, brez vrtenja, najprej noga in nazadnje rezilo; `Baked` jih zgladi.
Pogledano v pravem odjemalcu z modi: meči, sekire in helebarde, sulice in buzdovani, konjenica (`.overnight/duse-gibi/boj.js`).

**Zvok.** Posamični vzkliki zmage odstranjeni; rog 0,22 (prej 1,2), množica 0,14 (prej 1), največ enkrat na 2 minuti. Glasnost ni bila poslušana, samo nastavljena.

**Obseg.** Velja za vojske; navadni NPC-ji zunaj vojske se borijo kot prej.

**Command Staff na strežniku.** Vsaka izbira s krogom je na namenskem strežniku vrgla `NoSuchMethodError` (konstruktor samo za odjemalca), v singleplayerju je delala.
Popravljeno in preizkušeno na strežniku s povezanim igralcem: izbira 4, meni, sledenje, pohod 3/3, povrnitev. Pregled vseh razredov za druge klice samo za odjemalca
je pokazal še izvirni `PacketHandlerServer` 547–548 (urejanje ponudbe vaščana z NPC palico); ni spremenjeno.
