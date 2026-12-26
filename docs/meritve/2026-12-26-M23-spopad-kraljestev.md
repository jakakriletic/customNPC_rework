# M23 — Spopad kraljestev: meritev, pospešitve, več niti (26. 12. 2026)

Računalnik: Ryzen 5 5600X (6 jeder / 12 niti), zraven je tekla lastnikova igra. Prizor `audit/m23-orodja/vojna.js`: mesto z meščani in stražo, okoli njega 5 generalov, vsak s pametnimi in navadno vojsko, vsi navalijo na mesto.
**Velika bitka** = 800 meščanov, 300 stražarjev, 5 × (20 pametnih + 100 mož), skupaj okoli 1.760 NPC-jev. Vsaka številka je ena meritev po 24 s, razen kjer piše drugače.

## Pred in po (velika bitka, `save-all` vsaki 2 s)

| | nameščeno `a497c8fb…` | novo (8 niti za poti) |
|---|---|---|
| tick povprečno / p95, brez shranjevanja | 35,8 / 52,4 ms | **27,9 / 38,8 ms** |
| tick s shranjevanjem, mediana | 157 ms | **109 ms** |
| smeti na tick | 18,3 MB | **12,8 MB** |

Samopreverjanje v bitki (`/rwfast crowd 2`, `blocks 2`): 71 milijonov primerjav z izvirnikom, 0 neujemanj.
Manjša bitka (760 NPC-jev) stane v mediani okoli 13,6 ms. 20 navideznih igralcev doda okoli 1,5 ms in 108 KB/s vsakemu: omrežje ni ozko grlo.

## Kaj je hitrejše (enak izid, vklopljeno za vse)

- `Chunk.getEntitiesOfTypeWithinAABB` (iskanje sovražnikov in prijateljev) uporablja isti indeks kot gneča (`Crowd.typed`), z istim vrstnim redom.
- `Cubes`: poln blok da trkalno škatlo samo, če se je NPC res dotika.
- `BlockWriter`: pri shranjevanju se številka bloka poišče enkrat na vrsto bloka v odseku, ne 4096-krat. Bajti v shrambi so enaki.
- `WorkView`: dragi posnetek "kje kdo stoji in kaj nosi" za pametne NPC-je se naredi samo, ko ga pot potrebuje, in ga ekipa deli do 10 tickov. Pred kopanjem knjižnica stanje še enkrat preveri v živo.

## Več jeder

Iskanje poti pametnih NPC-jev že teče na drugih nitih. `audit/m23-orodja/niti.js`, 200 pametnih, izmenično v isti bitki, mediana 4 oken:

| niti : vrsta | ustaljen boj, tick | sunek (vsi dobijo nov cilj): zavrnjenih | čakanje na pot p50 / p95 | tick |
|---|---|---|---|---|
| 2 : 64 (doslej) | 27,0 ms | **254** | 1,9 / 3,0 s | 31,8 ms (dve tretjini jih stoji) |
| 4 : 256 | 22,6 ms | 0 | 2,9 / 4,3 s | 36,4 ms |
| 6 : 256 | 23,9 ms | 0 | 1,5 / 2,6 s | 37,9 ms |
| **8 : 256** | 24,1 ms | 0 | **1,0 / 2,2 s** | 37,0 ms |

Več niti ne skrajša ticka, vojska pa se ob ukazu hitreje premakne in nihče ne ostane brez poti. Nastavitev je v `config/npcbaritone.cfg` (`threads`, `queueLimit`).

Drugega velikega kosa za selitev ni: profil je raven, premikanje, udarci in bloki morajo ostati na glavni niti, preseliti bi se dalo še kakih 10–15 %. M23.1 je zato izpolnjen z nitmi za poti in z odstranjenim odvečnim delom.
Smetar: privzeti (Parallel) je v povprečju hitrejši od G1, a je v eni meritvi naredil postanek čez 0,5 s; nastavitve živega strežnika (G1, 10 GB) ostanejo.

## M23.2 — mirni meščani (`/rwquiet`, samo izbrani)

Izbrani NPC, ki v 64 blokih nima igralca in v okolici ni boja, računa vsak peti tick; njegova ura (`ticksExisted`) medtem stoji, zato vse, kar dela na n tickov, še vedno pride po vrsti.
Takoj se zbudi ob udarcu, tarči, poti, ognju ali vodi, ob igralcu v največ petih tickih. Nikoli ne velja za pametne, vojake vojsk, spremljevalce, jezdece ter NPC-je s skriptami, časovniki ali prizori.

- Mirno mesto (okoli 1.150 NPC-jev, od tega 800 izbranih): 9,9 → **7,3 ms**.
- `audit/m23-orodja/mirni.js`: sam 714 od 802 mirnih; igralec v mestu 730 → 74, odide → 731; udarec zbudi ranjene; izbira posamično in preklic delujeta.
- Meja: med bitko v mestu je vse mesto budno, zato takrat ne prihrani nič. Kdor hodi, računa polno.

## Opaženo, ni popravljeno

- Napad na točko v zraku (cilj 9 blokov nad tlemi) pametne NPC-je pusti brez poti.
- Pametni v različnih ekipah dobijo ista imena.
