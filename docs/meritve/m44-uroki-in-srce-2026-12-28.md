# M44 — Šest urokov v vsaki palici, Heart of Wizard, mana in stopnje (28. 12. 2026)

Zahteva lastnika: vsaka palica naj ima po šest urokov od osnovnega do naprednega, po škodi, učinku in mani naj rastejo; mana naj obstaja samo, če poješ
Heart of Wizard, ta naj se vidi na liku v inventarju, s klikom naj se da pogledati in vzeti ven; z uporabo magije rasteš v stopnji in odklepaš uroke;
ustvarjalni način srca ne rabi; ustvarjalni napitek dvigne stopnjo; med uroki se menja s puščico levo in desno.

## Kako je narejeno

- `Spell` ima 60 urokov (tabela v `UPORABNIKI.md` se izpiše iz njega: `audit/m44-orodja/tabela.mjs`). Urok na mestu n rabi stopnjo n.
- Strežnik vodi vsak urok (`Act` in datoteke `*Spells`), odjemalec ga samo riše (`client/*Show`). Bloki so narisani, nobeden se zares ne premakne; edini pravi je led na vodi, ki se stopi.
- `Wizard`: stopnja, izkušnje in mana so shranjene pri igralcu, ob smrti ostanejo; ko srce vzameš ven, gredo z njim v predmet (`Heart`).

| Stopnja | 1 | 2 | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|---|---|
| največ mane | 60 | 80 | 105 | 135 | 170 | 215 | 300 |
| mane na sekundo | 2 | 2,5 | 3,2 | 4 | 5 | 6,5 | 9 |
| izkušenj do naslednje | 120 | 400 | 1200 | 3000 | 7000 | 15000 | — |

| Mesto uroka | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|
| mana | 5 | 12 | 22 | 36 | 60 | 100 |
| zamah (tikov) | 4–7 | 6–10 | 8–18 | 14–16 | 14–20 | 28–30 |
| premor (sekund) | 0,5–0,9 | 2–19 | 2–14 | 13–19 | 12–22 | 45 |

Premori urokov, ki zdravijo ali varujejo, so na svojem mestu najdaljši. V ustvarjalnem načinu je premor največ 1,5 s.

## Preverjeno v kopiji lastnikovega klienta z vsemi modi

| Kaj | Izid |
|---|---|
| vseh 60 urokov, podnevi iz oči; izbrani še ponoči in od zunaj | vsi se vidijo in delajo; slike pregledane |
| šesti uroki proti huskom z 200 življenja | Gora 28, Meč velikana 26, Luna 24, Absolutna ničla 22, Briljant do 28, drevo 14 in drži |
| stopnice, robovi, zid (9 urokov) | razpoka, led, plaz, zobje in obzidje sledijo tlom |
| streha pet blokov nad glavo (8 urokov) | Luna, diamant, drevo in oblak se znižajo pod njo; škoda enaka |
| ukročen volk in vaščan sredi Gore | nepoškodovana, huski okoli njiju zadeti |
| prijazen NPC, v katerega meriš naravnost | pozlati se ali zmrzne, rane nima (CustomNPCs ga varuje pred igralci) |
| Zimska pot čez vodo | po ledu tečeš, voda se potem vrne |
| pot čarovnika v preživetju | brez srca palica spi; srce, mana, izkušnje, odklepanje, zaklenjeni uroki, premalo mane, knjiga, srce ven in nazaj, smrt, napitek |

## Paket

Gradnja z vsemi testi: 1233, brez padca; `verify-package` PASS; razlika proti paketu M43 so samo razredi in slike palic ter testno orodje `GunHarness`.
SHA-256 `6ed4e5f9134a70f12fac4acb415b60f393747bf3e8dbffc76a58fc18b0ca6fd2`. Na namenskem strežniku z vsemi modi: vseh 60 urokov brez napake v dnevniku in cela pot srca.
Po popravku za ustvarjalni način še uroki 4 do 6 vseh desetih palic proti dvema sovražnima NPC-jema: ranjena sta oba, ne le tisti, v katerega meriš.

Popravljeno med preizkusom: v ustvarjalnem načinu so skupinski uroki spregledali sovražne NPC-je (CustomNPCs tam nobenega nima za sovražnika); po smrti se palica v rokah ni več risala (napaka že v M41); Bastion je zakril pogled; Gora in Luna sta padali izven kadra; Briljant je zgrešil;
sled krempljev Rogatega je bila oglata; ustvarjalni način je imel predolge premore.

Orodje: `hitro.sh` je mešal stare in nove razrede iz `net/minecraft`, zato se je testni klient sesul ob prvem NPC-ju. Popravljeno; paketi se gradijo v celoti in tega niso imeli.
