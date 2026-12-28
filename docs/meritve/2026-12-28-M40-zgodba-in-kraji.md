# M40: zgodba kraljestva, kraji, možje, ladje, hoja (28. 12. 2026)

Testni server (kopija glavnega otoka), general Norman, um `claude-sonnet-5-6`.

- **Zgodba:** `customnpcs/realm/story.json`. Na »Williams has offered a truce, I have accepted it« je sam prepisal temo *The war now*;
  novico je dobil tudi drugi, ki je med tem spal (prej je govoril po starem pogovoru, zato ob zbujanju dobi vso zgodbo, če se je spremenila).
- **Kraji:** »go to the castle, into the great hall« s trga pod mostom: prišel na 748 96 299, pod streho, v 32 s.
- **Hoja:** okrog 4 bloke/s (prej šprint 5,6). Prvi poskus z `SpeedMode.OWN` je obstal na polni stopnici (723 88 273),
  zato ostane igralčevo gibanje, ugasnjen je samo šprint; če obstane za sekundo, sme teči.
- **Ladja:** »board the ship« z 10 možmi: šel je v pristanišče na 708 64 321, ne na zračne ladje nad mestom.
- **Možje:** brez priklica (`"calls": false`); najbližji so vojaki iste frakcije z orožjem v roki. Najeti spremljevalci (z lastnikom) ostanejo.

## M40.1: uradna pot do gradu

Lastnik: v grad po stopnišču, ne čez hrib. Pot je najdena v shranjenem svetu, blok po bloku: tržnica 669 77 292, stopnišče, vrata zahodnega
mostu, zahodna trdnjava, obzidje, okrogli stolp, visoka cesta, grajska vrata, dvorišče, notranje stopnice, dvorana (okrog 330 blokov).

- **Gor na sveži kopiji otoka:** vse točke po vrsti, dvorana po okrog 2 minutah. **Dol:** ista pot nazaj; tek ustavljen 8 blokov pred tržnico.
- **Zasuti del:** med 667 78 292 in 663 82 293 je stopnišče zasuto s skalo. Tam si je sam izkopal 4 kamne (665 79–81 290, 666 80 290).
- **Odprto stopnišče** (4 stopnice v širini 2, na kopiji): gor do mostu in nazaj na tržnico brez kopanja, noben blok ni spremenjen.
- Pravi klient ni pogledan. Hoja za gospodarjem in pohodi vojsk cest ne uporabljajo.

## M40.2: sužnji se ga bojijo

Živi dnevnik 28. 12. ob 23:49:43: vaščanka skliče četo proti Normanu, sekundo pozneje ga napade Lara. Preizkus na kopiji iste vasi (30 sužnjev),
gospodar Normana trikrat udari:

| | četa proti njemu | mrtvi sužnji | sužnji v 7 blokih |
|---|---|---|---|
| Norman brez gospodarja (pravilo ne velja, kot prej) | takoj | 2 | 10, 4, 7, 3 |
| Norman z gospodarjem | nikoli | 0 | 8, 1, 3, 4 |

- Uporabljena je javna metoda ladijskega moda (`ignoreCombatTarget`), mod sam ni spremenjen. Beg je zanj umik, zato delo odloži in ga nato nadaljuje.
- V drugi različici ladijskega moda brez teh metod se pravilo ugasne in v dnevnik zapiše napako; sužnji se vedejo kot prej.
- **Sesutje strežnika (AdvanturaWeapons 1.1.0):** ponovljeno v 3 s, ko se suženj Vid z jekleno koso loti huska na 9 blokih. Z 1.1.1 v 20 s istega boja ni sesutja.
- Pravi klient ni pogledan. Sužnji drugih igralcev in vojaki, ki jih vodi, niso preizkušeni.
