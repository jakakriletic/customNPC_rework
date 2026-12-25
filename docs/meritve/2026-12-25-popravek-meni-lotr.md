# Popravek: sesutje v glavnem meniju in manjkajoč LOTR model (25. 12. 2026)

Povod: sesutje lastnikovega klienta 24. 12. ob 21:36 (`crash-2026-12-24_21.36.49-client.txt`).

## Vzroka

1. **Sesutje v meniju.** `FarRender` si zapomni svet, za katerega ima videze daljnih NPC-jev, in vsakih 1024 sličic vpraša ta svet, ali NPC-ji še obstajajo.
   Po izhodu iz sveta igralca ni več, `WorldClient.getEntityByID` pa ga potrebuje: `NullPointerException`. Zgodi se, če je klient prej narisal sledenega NPC-ja
   onkraj `RwImpostorStart` (56 blokov) in ostane v meniju do 1024 sličic. Zdaj se stari svet in videzi pozabijo že v prvi sličici po izhodu.
2. **LOTR modeli.** Če je pri nalaganju virov manjkal en model, je `GearClient` vrgel izjemo; igra na to izklopi vse resource packe. Zdaj se tak
   predmet preskoči in zapiše v dnevnik (`LOTR models missing`), drugi delajo naprej. Zakaj je 24. 12. model manjkal, ni dokazano; verjetno je strežnik,
   s katerega je klient odhajal, imel starejši JAR brez teh predmetov.

## Preverjeno

Kopija lastnikovega klienta z vsemi modi, zapakirana JAR-a, isti potek (`audit/meni-orodja/meni.js`, deset NPC-jev na 58–60 blokih):

| | nameščeni JAR (M20, `0280af0b…`) | popravljeni JAR (`a4f68f0e…`) |
|---|---|---|
| izhod v meni, 40 s | sesutje po 9 s, ista izjema kot 24. 12. | teče, stari svet pozabljen |
| nalaganje virov brez enega LOTR modela | izjema `LOTR model missing`, igra izklopi vse resource packe | resource pack ostane, preskočen samo `ice_scimitar_uruk` |
| naslednje običajno nalaganje | – | vsi LOTR modeli spet celi |

Enote: 1121 uspešnih, 0 neuspešnih. JAR se od nameščenega razlikuje samo v razredih `FarRender` in `GearClient` (z notranjimi).

## Meje

- Preizkus je tekel brez VintageFix, kot ob sesutju. Z njim (lastnikov paket ga ima od 25. 12.) se LOTR napaka ne sproži, ker modele nalaga drugače; sesutje v meniju
  od njega ni odvisno, v tej kombinaciji pa ni bilo posebej ponovljeno.
- Manjkajoč model je bil odvzet umetno, ne z obiskom starejšega strežnika.
- Strežnika ni bilo treba poganjati: oba razreda sta samo klientska.
