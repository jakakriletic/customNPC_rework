# M21 — Pametni NPC (25. 12. 2026)

Zahteva lastnika: vloga za NPC-ja, ki je praktično igralec. Dobi cilj (atentat, napad z nabrano vojsko, premagaj Minecraft), ima prijatelje, značaj in
svojo četo, koplje, kuje, gradi bazo, se bori in teče kot igralec, po želji govori prek Clauda. Odločitev D-117.

## Zgradba (`noppes.npcs.rework.smart`)

| Del | Naloga |
|---|---|
| `RoleSmart`, `client/GuiSmart` | vloga 8 v urejevalniku: cilj, značaj, prijatelji, četa, spretnost, Claude, START |
| `Mind` | en tick glave: čuti, četa, refleksi (lava, ogenj, boj, hrana, zaklon), šele nato načrt; nadzor, da nihče ne obtiči |
| `Act`, `Acts`, `GetItem`, `Goals`, `Beat`, `Assassin`, `Raid` | sklad dejanj, ki se odzivajo na svet; vsako si samo naroči, kar mu manjka (meč → palica → deska → drevo) |
| `Know`, `Pack`, `Hunger`, `Atlas` | recepti in viri iz registrov igre, 36 mest, lakota, najdeni bloki |
| `Hands`, `Ghost`, `Rules` | kopanje, postavljanje, udarec in strel s številkami igralca prek skritega `FakePlayer`; kaj sme podreti |
| `Body`, `Legs` | hoja s knjižnico NPC Baritone; v boju "tipke" igralca (naprej, vstran, sprint, skok) |
| `Fight`, `Burrow` | izbira grožnje, dvoboj, ščit, lok, zid pred strelci, vkop tri bloke globoko |
| `Team(s)`, `Tickets`, `Company`, `Vassal` | skupen cilj in spomin, naloženi chunki, lastna četa navadnih NPC-jev |
| `Talk`, `Claude` | govor po značaju, ukazi z besedami; pogovor in svèt ekipe prek programa `claude` (brez orodij, brez datotek) |
| `CommandSmart` | `/smart` |

## Preverjeno

Orodji: `audit/m21-orodja/igra.js` (pravi strežnik, preživetveni svet, do 10-krat hitreje), `tools/qa/pametni.mjs` (pravi klient, slike in video).

| Kaj | Izid |
|---|---|
| Zmaj: 4 NPC-ji z dano opremo pri odprtem portalu | vseh 10 kristalov uničenih, zmaj mrtev, vsi štirje nazaj domov |
| Nether: 5 z dano železno opremo | portal, trdnjava, 9 palic blazov |
| Atentat: 4 proti NPC-ju z opremo | skrivališče, opazovanje, priložnost, skupen udar, tarča mrtva, umik |
| Napad: nabrani 3 možje, pohod | "Cilj je izginil. Zmaga; ostalo nas je 6" |
| Četa: 6 vojakov | v boj in na pot za gospodarjem; po ponovnem zagonu strežnika ostane |
| Okostnjaki ponoči, goloroki | pred `Burrow` mrtev v vseh poskusih, z njim 0 smrti v 3 |
| Blazi: ista ekipa z enako železno opremo, pred in po (zazida se, ko gori ali je blizu blaz) | smrti zaradi ognja in blazov 4 → 0 in 0; palic 7 → 12 in 11 pri najbolj obloženem |
| Izbruh lave v jašku | zamaši vrelca s kamni, preživi v 2 od 2 |
| Sesutje strežnika: vsa telesa izbrisana iz sveta | 3 od 3 se po minuti vrnejo s stvarmi |
| Zapakiran JAR z vsemi modi strežnika (`audit/m21-orodja/streznik.js`) | ekipa dela, dvoboj, ponovni zagon; 1,4 ms na tick, brez napak |
| Zapakiran JAR v kopiji klienta lastnika | dvoboj in četa kot v razvojnem |
| Dvoboj v klientu | sprint, skok, kritični udarci, ščit, kroženje, odmik med hlajenjem |
| Claude v klientu | svèt ekipe in odgovor v značaju; "greste z mano, prosim?" → ekipa sledi |
| Brez moda NPC Baritone | strežnik teče, NPC pove, da nima nog |
| Cena | 0,4–2,6 ms na tick za 4–10 pametnih; brez njih nič |

### Deset iz nič do zmaja

Svež preživetveni svet, deset NPC-jev brez vsega, čas do 10-krat pospešen, brez ukazov med igro.

| Igra | Pravilo | Izid |
|---|---|---|
| `k18` (seme `puscava`) | `keepInventory` | **zmaj mrtev**, vseh devet, ki so bili v Endu, skozi portal domov; približno 6 ur igre |
| `k17` (seme `rework21`) | `keepInventory` | **zmaj mrtev**, vseh deset domov; približno 7 ur igre |
| `k18` ponovljen od vstopa v End | `keepInventory` | **zmaj mrtev** drugič, od 9 kristalov do konca v 5 minutah pri 10-kratni hitrosti, svet zapiše `DragonKilled: 1` |
| `n22` (seme `puscava`) | `keepInventory` | **zmaj mrtev** z eno samo različico kode od začetka do konca; svet zapiše `DragonKilled: 1`; 710 000 tickov (9,9 ure igre), 57 smrti |
| `n21` (seme `rework21`) | brez | do trdnjave s 16 očesi; nosilca je ubil creeper, očesa izgubljena |

Dokaz za `k17` in `k18` je v shranjenem svetu: odprt izhodni portal in zmajevo jajce na vodnjaku. V obeh igrah je bila koda **enkrat zamenjana** (pri vstopu v End, ko
so obstali brez puščic pri devetih kristalih); `n22` je prva neprekinjena igra z eno samo različico. Brez `keepInventory` zmaj še ni padel.

Enote: 1094 + 51, vse uspešne.

## Popravljeno po poti (vredno vedeti)

- Brez puščic se povzpnejo na stolp, postavijo kamen pred noge in kristal udarijo čez njega. Ob dolgem padcu si pod noge zlijejo vodo.
- End se izklopi, preden igra zapiše, da je zmaj mrtev; zapišemo ga sami, sicer bi igralec tam našel novega.
- Ob ponovnem nalaganju dimenzije je svet nov objekt; vstopnice za chunke na stari svet ne veljajo več (Nether je zamrznil).
- Kopanje pod vodo je bilo štirikrat počasnejše kot pri igralcu (dvojna kazen). Iz zalitega rova iščejo pot do zraka; pasti 6 od 6, prej utopljeni 4 od 6.
- Pravilo "ne stopi čez rob" je ustavilo tudi gradnjo mostu; na načrtovani poti velja šele, ko pod nogami ni nobene opore.
- V Netherju ne kopljejo pod morjem lave: od tam ni poti navzgor. Ista ekipa je prej tam obstala, nato v minuti in pol pri gnezdu.
- Palice, bisere in očesa padlega pobere najbližji soigralec.
- Med `/smart <ekipa> stop` se chunki sprostijo: brez igralca v bližini NPC zamrzne.

- Kdor v vodi plava in koplje, koplje 25-krat počasneje; zato pri steni stoji na dnu (`handleJumpWater`).
- Palice blaze da samo igralec: udarec se zapiše skritemu igralcu.
- Obrabljen krampelj ne šteje za krampelj; zamašek pred lavo se ne izkoplje znova.
- Program `claude` lahko pred odgovor izpiše svojo vrstico; opozorila gredo v svojo datoteko.
- Igra shranjuje chunke ob različnih časih; ob sesutju se je NPC, ki se je vmes preselil, izgubil. Zato ekipa hrani celoten zapis vsakega člana.
- Gledalec (spectator) v CustomNPCs od nekdaj ne sliši NPC-jev.

## Meje

- Ekipa ve za približno lego trdnjave in smer tarče; rudo zazna šest blokov daleč; brez igralca v bližini sama oživi pošasti in kletko blazov.
- Mrtev član se vrne po 10 s pri bazi; stvari ostanejo, kjer je padel.
- Kdor obtiči (8 neuspehov na istem mestu), se znajde na površju.
- Ne trguje, ne čara, ne uporablja napojev in ne pozna strojev iz drugih modov; recepte modov z navadno mizo pozna.
- Slabo opremljeni še vedno umirajo (creeper, okostnjaki, lava); vsak začne znova z lesenim krampljem.
- Obnašanje na javnem strežniku z drugimi modi za zaščito zemlje: spoštuje preklican `BreakEvent`, drugače po `RwSmartGrief`.
