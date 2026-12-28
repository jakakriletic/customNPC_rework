# M38 — Miniguna in laserji kot v Pixel Gun 3D (28. 12. 2026)

Zahteva lastnika: Automatic Peacemaker in Laser Minigun naj se držita kot miniguna; laserji naj visijo v zraku pol sekunde in izginejo brez bledenja, gredo naj skozi bloke; zvok in strel po igri.

## Kaj je po novem

| Del | Prej | Zdaj |
|---|---|---|
| Drža obeh minigunov (`pixel.mjs`, `poses.json`) | kot puška, zadnji del pri obrazu | nizko ob boku, desna roka na zadnjem ročaju, leva spredaj |
| Tretja oseba, igralci in NPC-ji (`GunThird.HIP`, `GunModel`) | iztegnjeni roki | minigun visi ob boku, cev sledi pogledu; velja tudi za M134 |
| Žarki `prototype`, `antihero_rifle`, `laser_minigun` | 7 do 9 tikov, bledijo | 10 tikov v polni svetlosti, nato jih ni; oster rob, svetlo jedro |
| Bloki (`"through"` v `guns.json`) | ena stena, tanjša od 1,7 bloka | vsi bloki v dosegu; za prvim 65 % škode; bloki ostanejo celi |
| Zvok (`zvok.mjs`) | predelani nadomestki | novi strel in vrtenje Peacemakerja, brnenje laserja, Prototype, Anti-Hero, Laser Cannon; Dragon Breath brni kot motorna žaga |

Vir za vedenje je wiki igre: [Laser Minigun](https://pg3d.wiki.gg/wiki/Laser_Minigun) (vijoličen kot Prototype, skozi stene, brez zagona, 75 strelov v 15 s),
[Automatic Peacemaker](https://pg3d.wiki.gg/wiki/Automatic_Peacemaker) (navadni naboji, zagon cevi), [Dragon Breath](https://pg3d.wiki.gg/wiki/Dragon_Breath) (zvok žage).
Laser Cannon ostane leteč izstrelek, ker v igri ni pravi žarek.

## Preverjeno

Kopija klienta lastnika z vsemi modi in namenski strežnik; orodja `audit/m38-orodja`.

| Kaj | Izid |
|---|---|
| Tarča na 20 blokih, merjenje, brez stene / skozi 3 bloke kamna | Laser Minigun 57 / 40, Prototype 43 / 28, Anti-Hero 49 / 32, Peacemaker 21 / 0 |
| Žarek po 1, 4, 5 in 6 tikih čakanja / po 7 in več | enako svetel / ga ni |
| Pogled od strani | žarek gre skozi steno in skozi tarčo |
| NPC-ji z minigunoma, 8 primerkov s končnim JAR | streljajo in zadenejo, žarek izhaja iz cevi; 7 pravilno ob boku, eden s cevjo poševno navzgor (glej meje) |
| Enotni testi v izdajnem drevesu | 1162, 0 neuspešnih |

## Meje

- En NPC z Laser Minigunom je v enem zagonu ves čas držal cev približno 25° navzgor; v dveh ponovitvah istega prizora se ni ponovilo, vzrok ni znan.
- Zvoki so narejeni po opisih, ne posneti iz igre, in jih ni nihče primerjal na uho.
- Pol sekunde je po besedah lastnika; wiki trajanja žarka ne navaja.
- S strelom z boka daljnostrelki (Prototype, Anti-Hero) na 20 blokih pogosto zgrešita, kot prej.
