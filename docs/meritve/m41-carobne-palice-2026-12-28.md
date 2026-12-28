# M41 — Čarobne palice (28. 12. 2026)

Zahteva lastnika: elementarnim palicam v Varied Commodities pobriši efekte; lesena, kamnita, železna, zlata, diamantna, mithril, frost in ostale naj dobijo vsaka
svojo magijo, ki je lepa, sodi v Minecraft, je uporabna in ni premočna.

## Uroki

Drži desni gumb do konca zamaha, nato spusti (diamantna dela, dokler držiš). En urok stane eno mano, diamantni eno na dve sekundi. Zamah in premor sta v tikih.

| Palica | Urok | Zamah / premor | Učinek |
|---|---|---|---|
| lesena | Briar Path | 11 / 34 | korenine po tleh, 6 škode, držijo 45 tikov |
| kamnita | Uprooted Earth | 17 / 38 | skala iz tal, na katerih stojiš; 11, okoli do 7 (2,8 bloka), val blokov |
| bronasta | Forked Lightning | 10 / 26 | skače po sovražnikih: 9, 6,5, 5, 4; v vodi dlje |
| železna | Five Blades | 9 / 34 | pet mečev odbija puščice, nato poletijo, vsak 4 |
| zlata | Little Sun | 15 / 110 | sonce 80 tikov, vsakih 10 tikov 1,7, nemrtvim 2,4 |
| diamantna | Prism | 8 / 18 | žarek 1,9 na 4 tike, mavrica do trem drugim po 1,1 |
| smaragdna | Mirror Step | 6 / 52 | skok do 14 blokov; lovci tečejo k zrcalni podobi, ta poči: 8 (3 bloki) |
| frost | Winter Bloom | 14 / 46 | ledeno kopje 8, okoli 4,5; zamrzne sovražnike in vodo |
| mithril | Ithildin | 18 / 220 | krog lunine pisave ustavlja izstrelke in zdravi; ponoči traja dlje |
| demonska | Reaping | 16 / 42 | kosa iz sence, 9 vsakemu; do štiri duše vrnejo po 1,5 življenja |

Uroki tečejo na strežniku (`rework/staffs/Casts.java`), klient jih samo riše (`staffs/client`). Nobenih novih bitij in predmetov. Prvotni VC je nespremenjen,
`ItemStaff` se popravi ob nalaganju (`core/StaffPatch.java`).

**Elementarne palice.** Magije jim ni dajal VC, ampak lastnikov mod `advanturamagic`. Njegova datoteka ostane cela, le njegovo vprašanje »je to elementarna palica« dobi odgovor ne.

## Preverjeno

Kopija lastnikovega klienta z vsemi modi; orodja `audit/m41-orodja`. Tarče so huski z 20 življenja.

| Kaj | Izid |
|---|---|
| elementarna palica, 25 tikov držanja | nič: brez delcev, vse tri tarče 20/20 |
| lesena / kamnita / bronasta | 5,9 dvema / 10,8 / 8,9 in 6,4 |
| železna, vseh pet mečev / diamantna | 19,7 / 14,6 v enem držanju |
| frost / demonska | 7,9 in 4,4 / 8,9 vsakemu |
| smaragdna, trije huski lovijo igralca | tečejo k podobi, dva dobita 7,9 |
| brez mane / z mano | »No mana left«, nihče ranjen / porabi eno |
| trije lokostrelci proti mečem in proti krogu | igralec ostane pri polnih srcih |
| bronasta v vodi | 11, 8, 6 |
| videz podnevi in ponoči, prva in tretja oseba | pregledano na slikah in popravljeno |

**Paket** (SHA-256 `d3daba80…`, brez M4.11.1): 1223 testov, 0 padlih; `verify-package.ps1` PASS; od JAR-a M40 (`81620c98…`) se razlikuje v 82 novih in 5 spremenjenih vnosih, vsi so od palic
(eden je poskusni igralec `GunHarness`). Razredi strežnika ne kličejo ničesar, kar ima samo klient. Na namenskem strežniku z modi lastnika in v klientu, ki se je nanj povezal, dela vseh deset
palic z istimi številkami, tudi kamnita na stopnicah; elementarna ne naredi nič; v dnevnikih ni nobene napake palic (`izdaja.sh`).

## Meje

- NPC-ji s palicami ne čarajo; palico lahko držijo.
- V boju z več pravimi igralci in proti pravim bossom ni preizkušeno.
- Moči so izbrane po škodi na navadnih tarčah; ena številka na urok v `Casts.java`.
