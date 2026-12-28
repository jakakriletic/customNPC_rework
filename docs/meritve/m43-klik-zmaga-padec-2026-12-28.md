# M43 — klik na mapi, lažna zmaga, padec z višine (28. 12. 2026)

Povod: lastnikovi posnetki 22:18, 22:26:18 in 22:26:56.

| Težava | Vzrok | Popravek |
|---|---|---|
| Ukaz na mapi »prime« šele po več klikih | `ArmyMapLayer.drawAim` je ukaz zavrgel, ko je bila tipka spuščena, dogodek spusta pa pride šele z naslednjim tikom; enako vlečenje in pravokotnik | most 0.1.20, `LostRelease`: zavrže se samo spust, ki ne pride (2 tika) |
| Čuden zvok med letalci | v posnetkih je `rwbattle:cheer2` (ujemanje 78 in 86 σ, naslednji 24–28 σ), v prvem še `cheer1` in rog zmage: letalcev nad 3,2 bloka vojaki niso šteli, zato so »zmagali« in slavili vsake 3,5 s | `Battle.clear`: slavje in rog šele, ko v 96 blokih (rog: nikjer) ni živega sovražnika, tudi v zraku; množica se zasliši samo z rogom, enkrat |
| Truplo letalca se pojavi na tleh | `Corpses.ground` ga je takoj postavil na tla | `corpse/Fall`: strežnik izračuna pot (hitrost leta, težnost, stena), odjemalec jo odigra; shrani se že na končnem mestu |

## Preizkus v pravem odjemalcu (robot pod LWJGL, 9 mož, ~120 FPS)

| | 0.1.19 | 0.1.20 |
|---|---|---|
| desni klik | 9 / 30 | 30 / 30 |
| vlečenje zastavice | 1 / 20 | 20 / 20 |
| Ctrl + pravokotnik | 3 / 20 | 20 / 20 |

Bitka 20 pešcev proti 10 wingsuit lokostrelcem: v 50 s boja nobenega vzklika množice, rog zmage in vzklik enkrat ob smrti zadnjega letalca.
Orodja: `!clicks`, `!drags`, `!boxes` v QA konzoli mostu (`MouseRobot`).
