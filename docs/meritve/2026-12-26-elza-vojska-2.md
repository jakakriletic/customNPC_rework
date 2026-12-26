# Elzina vojska, druga predelava klonov (26. 12. 2026)

**Naročilo (lastnik):** kloni v zavihku 11 na klientu naj bodo boljši in pripravljeni za vojsko; vojske še ne nastaviti in nič postaviti;
pike iz LOTR. Samo podatki (`tools/clones/make_elza_army.py`), JAR nespremenjen.

## Popravljeno

- **Pikinir** je imel svoj model in skripto, ki prekliče navaden udarec. V bitki vojsk gre škoda skozi ta udarec, zato bi se izgubila. Zdaj ima navadno telo,
  `ice_pike_uruk` in nobene skripte za udarec; ko ima vojsko, sam stopi v blok pik.
- **Ice Golem** je imel odpornosti obrnjene (množi se z `2 − vrednost`): puščice 1,5×, odmet 1,8×. Zdaj puščice 0,4×, odmeta ni.
- **Ice Archmage** je streljal eksplozije: upočasnile so tudi svoje in ob `mobGriefing` razbijale bloke. Zdaj trije ledeni izstrelki brez eksplozije.

## Vloge

| Enota | HP | Udarec / strel | Posebnost |
|---|---:|---:|---|
| Pikeman | 140 | 10 | doseg 4, težko ga odrineš |
| Soldier, Spearman | 130 | 9 | ščit: puščice 0,65× |
| Berserker | 190 | 12 | ledena bojna sekira; pod 40 % zdravja enkrat pobesni (+4 moči, hitrejši) |
| Archer / Crossbowman | 90 / 110 | 12 / 16 | od blizu (3 bloki) z orožjem |
| Rider | 180 | 12 | konj 150 HP, oklep 10; umre z jezdecem |
| Dwarf Warrior / Hammerer / Crossbowman | 180 / 240 / 120 | 10 / 13 / 16 | skoraj jih ne odrineš |
| Ice Magician / Archmage | 100 / 200 | 12 / 3 × 10 | upočasnita; Archmage ob strelu pozdravi tri najbolj ranjene svoje v 12 blokih za 8 HP |
| Ice Troll, Ice Golem | 350 | 20 | nihče ju ne odrine; nad 250 HP, ker imajo lastnikovi troli in velikani 350–400 |

Hitrost 3, frakcija 2, telo obleži, konj umre z jezdecem: kot prej. `RwArmy` v klonih ni.

## Preverjeno (`audit/elza-orodja/boj.js`, kopija strežnika z nameščenim JAR-om `a497c8fb…`)

- Vsaka od 14 enot 30 s proti svoji tarči, brez vojske in z njo: vse delajo škodo, zdravje ob rojstvu je polno pri vseh, kjer ga je preizkus prebral (5 od 14; drugim ga generator zapiše enako),
  v dnevniku ni napak skript. Trol in golem sta bila tu še pri 14 in 13 moči in sta zaostajala za vojakom, zato sta zdaj pri 20.
- Nova vojska proti stari, 140 na stran (po 10 vsake enote): po 192 s **99 živih proti 0**; blok pik se sestavi; tick celega strežnika povprečno 5,8 ms.

## Meje

- V klientu ni ogledano, ker je lastnik igral. Preizkusi so bili na ravnem.
- V bitki vojsk mod nariše svojo piko z jeklenim vrhom, ne ledene teksture (meja M19).
- Isti kloni so od 26. 12. tudi na strežniku novadvantura (`world/customnpcs/clones/11`). Že postavljeni NPC-ji se ne spremenijo.
