# M18: hitrejši tick strežnika z enakim obnašanjem

**Sprejeto 24. 12. 2026, privzeto vklopljeno.** Zahteva lastnika: več rezerve za TPS, NPC-ji se obnašajo povsem enako.

## Kaj je narejeno

Tick velike bitke gre skoraj ves za ponavljanje istih vprašanj igri. Odgovori so zdaj pri roki, izračuni in vrstni red pa ostanejo originalni.

- **Hoja po poti** (`RwPathFollowCache=1`, `WalkWindow`): kaj blok pomeni za pot, se ugotovi enkrat in velja za vse NPC-je do prve spremembe
  katerega koli bloka, največ 10 tickov. Prej je vsak NPC iste bloke prebral znova.
- **Gneča** (`RwCrowdIndex=1`): škatle bitij v polnem delu chunka so zapisane skupaj; podrobno se pogledajo samo tista, ki se res dotikajo.
- **Podatki bitij** (`RwEntityTable=1`): sinhronizirane vrednosti po številki namesto iskanja v tabeli pod ključavnico, zapomnjeni atributi, brez iskanja ekipe, ko ekip ni.
- **Bloki okrog bitja** (`RwBlockReads=1`): pravkar iskani chunki ostanejo pri roki; škatle blokov pri premiku iščejo chunk enkrat na stolpec.
- `RwDataShadow=1` si zdaj zapomni tudi zdravje.

Posegi v igro (lasten coremod, `rework/core`): `EntityDataManager`, `ClassInheritanceMultiMap`, `Entity`, `Chunk`, `World`, `ChunkProviderServer`,
`BlockStateContainer`. Če se kateri ne ujema, ostane razred originalen, v dnevniku piše `NOT patched`, ostalo dela naprej.

MorePlayerModels odpre vsa polja razreda `Entity`, zato bi škatlo lahko pisal še kdo drug. Nalagalnik pregleda vsak razred ob nalaganju: če jo kateri
res piše neposredno, se iskanje v gneči vrne na original. Vsako 1024. iskanje se poleg tega primerja z originalom; ob razliki ostane original do ponovnega zagona.

## Hitrost (Ryzen 5 5600X, razvojni strežnik, raven svet, brez igralca)

| prizor | prej | zdaj | |
|---|---:|---:|---:|
| **boj, 1000 NPC-jev**, izmenično v istem zagonu (6 + 6 oken po 6 s, mediana) | 13,75 ms | **7,90 ms** | −43 % |
| **mirujoči, 500 NPC-jev**, izmenično (4 + 4 okna) | 2,10 ms | **1,92 ms** | −8 % |

»Prej« ima izklopljena nova stikala, zdravje v `RwDataShadow` pa ostane, zato je razlika prej premajhna kot prevelika. Ločena zagona ponoči na
skoraj enaki kodi (brez deljenja blokov med NPC-ji): povprečje 13,74 → 7,72 ms, p95 16,5 → 10,2, p99 23,1 → 16,8 ms, 13,5 → 7,5 µs na NPC.
Deljenje blokov je branja zmanjšalo približno za trikrat, na tick pa ga od šuma ne ločim.
Podnevi so drugi programi isto kodo upočasnili s 7,7 na 9,5 ms, zato je za primerjavo uporabljena izmenična meritev (`perf-run.ps1 -M18AB "3/0,1/1"`).

## Enakost

Preverba v živem boju (500 NPC-jev, 20 s): original in novo tečeta skupaj, velja original. Po tej in hitrostni meritvi je bil dodan samo nadzor
odprte škatle (zgoraj); končno kodo preveri spodnji zagon končnega JAR-a.

| del | primerjav | razlik |
|---|---:|---:|
| pot naravnost do točke | 157.544 | 0 |
| bitja v bližini (isti seznam v istem vrstnem redu) | 423.136 | 0 |
| chunki in škatle blokov | 206.720.958 | 0 |
| sinhronizirani podatki in ekipa | 24.777.652 | 0 |
| zdravje in ostali podatki NPC-ja | 12.083.240 | 0 |

Končni JAR z vsemi lastnikovimi modi (kopija strežnika novadvantura, nov raven svet, 600 NPC-jev v boju): vsi posegi vklopljeni, 139 milijonov primerjav,
0 razlik; tick 9,6 in 16,3 → 6,1 in 9,0 ms (samo 2 + 2 okni, okvirno). Kopija klienta Giga Advantura z bojem 400 NPC-jev: brez razlik, čist izhod.

Enotsko: 54.000 naključnih poti proti pravemu `PathNavigateGround` (vrata, sneg, lava, ograje, bloki drugih modov, spreminjajoči se bloki, dva svetova; tudi isti
chunki ostanejo naloženi), 6000 iskanj škatel čez rob sveta, mejo in manjkajoče chunke, posegi v pravih razredih igre z razvojnimi in produkcijskimi imeni.
V igri vsak 1024. odgovor o poti preveri še original; ob razliki se hoja do ponovnega zagona vrne na prejšnji način (3).

## Meje

- Pridobi strežnikov del NPC-jev. V pravem svetu tick vzamejo še drugi modi, bitja in chunki, zato bo skupna razlika tam manjša. Z igralci in v lastnikovih svetovih ni merjeno.
- Mod, ki bloke piše mimo `BlockStateContainer`, NPC pri hoji naravnost opazi do pol sekunde pozneje.
- Naprej je profil raven: noben posamezen kos ne presega petine ticka. Naslednji večji skok bi spremenil obnašanje (`RwPathFollowSoft`, privzeto 0).

## Testi, namestitev in ponovitev

Enotski: 1025 + 51 brez M4.11.1 (nameščena koda), 1038 + 51 v glavni mapi, 0 padlih. `verify-package` PASS: 1716 izvornih vnosov, 99 pričakovanih sprememb.
Celoten JAR proti prej nameščenemu: 16 novih in 11 spremenjenih razredov, vsi M18, nič odstranjenega.

`perf-run.ps1 -Variants boj -Counts 500 -RwPath 2 -RwFast 2 -RwData 2` (enakost), `-RwPath 1 -RwFast 1 -M18AB "3/0,1/1"` (hitrost). V igri: `/rwfast [0|1|2|table N|crowd N|blocks N|reset]`, `/rwpath`.
