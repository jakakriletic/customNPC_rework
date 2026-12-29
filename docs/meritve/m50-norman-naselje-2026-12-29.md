# M50 — Norman vodi naselje: gradnja, rudnik, skladišče, polja, lakota (29. 12. 2026)

**Naročilo:** na živem strežniku začeti gradnjo mesta pod gradom; odri samo tam, kjer so potrebni; stalen rudnik; Normanovo skladišče; polja, lakota in kruh kot možnost; Norman naj sužnje priganja, da deluje živo.

**Narejeno**
- `sole` v receptu naselja: en sam nadzornik (obstoječi Norman) vodi vse. Postavi skrinje, odpre rudnik, razdeli delo, pregleda končane stavbe, nahrani lačne, graja lenuhe, hvali pridne. Recept: `tools/village/pristanisce.json` (iz `recept_pristanisce.py`).
- Odri: namesto obroča okoli stavbe stebri z desko na vsako stran, samo ob mestih, kjer je še kaj za položiti. Nepotrebni padejo, ko se začne naslednje nadstropje.
- `hunger` in `bakes`: brez hrane so počasnejši; kmetje iz pšenice pečejo kruh, talijo železo. Vklop/izklop: `/rwvillage <id> hunger on|off`, celo naselje `on|off`.

**Najdena in popravljena napaka:** kdor se je hotel spočiti in je stal v vodi, je za vedno obstal (`Worker.down` ga je imel za prispelega, `Life.may` v vodi ne pusti počitka). Na kopiji jih je tako obstalo 11 od 24 (energija 0, hrana 0), Hiša 1 je stala na 30 %. S popravkom so na istem svetu vsi oživeli; Hiša 1 99 % po treh minutah pri 14×.

**Sužnji brez igralca v bližini so bili štirikrat prepočasni.** `novaperf` (`idleNpcEvery=4`) redči tike NPC-jem, ki nimajo gibanja; sužnje premika naša koda, zato jih je imel za mirujoče. Izmerjeno: 0,7 bloka/s na živem strežniku, po popravku (`RoleSlave.stir`) 2,6 bloka/s. Zaradi krajših rokov tudi niso prišli do kruha. `novaperf` ni spremenjen.

**Lačni zdaj prekinejo delo**, če je v skrinjah hrana; poraba pri vklopljeni lakoti je 0,05/s namesto 0,075/s. Po popravkih ima najbolj lačen od 24 hrano 29–31, prej jih je bilo do 8 pod 7.

**Norman je obtičal v pristaniškem bazenu:** hodil je gledat čolne in rabil bazen kot bližnjico, ven pa zaradi navpičnih zidov ni mogel. Zdaj gleda s suhega, voditelji naselij se vodi izogibajo (profil `avoid_water`), po 15 s v vodi (40 s, če je kdo blizu) pa se prestavi na najbližje suho mesto. Po popravku je na istem svetu hodil po kopnem; opazovano dobro minuto pri 4×.

**Nasedla ladja mu je zaprla pot:** njenega trupa v blokih sveta ni, zato je vsaj 7 minut rinil vanj na -71 68 958 in medtem ni delil dela. Če se med opravilom 25 s ne premakne, se zdaj prestavi na cilj; če je kdo blizu, pa samo na najbližje suho mesto brez ladje. Na kopiji ladij ni; po namestitvi v živo spet hodi in ukazuje, prestavitev se je v pol ure sprožila dvakrat in obakrat je nadaljeval. V živo od 19:09 do 19:41 s 24 na 55 %, 20 TPS, hrana 79–90.

**Brezdelni v svojem poklicu** dobijo od Normana drugo delo, za polja pa vzame tudi drvarje in graditelje, ne samo prostih. Oboje videno na kopiji.

**Preverjeno** na kopiji žive zemlje (4- do 14-kratna hitrost)
- **Celo mesto dokončano:** 137 delov, 34.525 blokov, 24 sužnjev, približno 45 minut z vmesnimi popravki in ponovnimi zagoni. Po koncu v vsej okolici 0 odrov.
- Hrana: zaloga pade z 128 na 37 in se nato drži med 54 in 90 (24 ljudi, 184 polj).
- Kolonija ladijskih sužnjev: rudnika sta pod zemljo ločena (med njima 16 blokov brez kopanja). Spremembe v koloniji delajo njeni sužnji sami (dnevnik `davincisvessels`); mesto sega v njeno zemljo samo na robu z ≤ 1000, kot je načrtovano. Primerjave brez Normana ni bilo.
- Živi strežnik: 20 TPS, 7–15 ms na tick z naloženo vasjo in brez igralcev. Norman (Claude) na vprašanje pravilno pove, kaj gradi, koliko je narejeno in da manjka kamna.

**Omejitve:** v odjemalcu ni bilo pogledano. Ponoči sužnji spijo. V jašku rudnika jih občasno prestavi reševanje.

## Prerisano mesto (29. 12. zvečer)

Lastnik je Normanu v igri naročil belo terakoto namesto svetlo belih blokov. Arhitekt je mesto prerisal, sužnji menjajo (ob 21:43 stoji 3150 od 4731 blokov bele terakote).
- **Napaka:** risba je izpustila bloke, ki že stojijo, kot je treba, priprava zemljišča pa jih je nato označila za podiranje (156 blokov Hiše 12, 38 drugje). Načrt je bil popravljen v živo, Hiša 12 je ostala cela. Popravek v `Board.parts`; ista risba na kopiji: prej 32 blokov sten v zrak, zdaj 0.
- **Predogled** je po naročilu gradnje ostal viden še 8 minut. Zdaj izgine ob naročilu; s piščalko v roki se še vidi. V odjemalcu še ni preverjeno.
