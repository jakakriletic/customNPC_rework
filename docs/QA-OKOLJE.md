# QA okolje za preigravanje (zemljevid in vojske)

Ločeno od nočnega kontrolerja in meritev: dev odjemalec, v katerem se mod uporablja tako kot igralec
(enoigralski svet, creative, cheats), z zemljevidom Xaero in mostom za vojske. Namen: najti estetske in
funkcionalne napake uporabniškega vmesnika, ne meriti zmogljivosti.

## Zagon

```powershell
./qa-igra.ps1 -BuildMap -Scenarij bojisce
```

- `-BuildMap` zgradi modul zemljevida iz `../advantura_estetika_mod/xaero-winter-storm` (Java 21, Gradle 8,
  s `tools/gradle8-brez-ciscenja.gradle`, da Gradle 8 ne pobriše Gradle 4.9 odvisnosti CNPC v skupnem
  `~/.gradle`). Brez stikala uporabi zadnji zgrajeni jar.
- `-Scenarij bojisce` izvede `tools/qa/bojisce.txt`: odpre (ali ustvari) svet `QA Bojisce`, postavi vojske
  `rdeci` (12), `modri` (12), `rezerva` (6) in odpre zemljevid v načinu Armies.
- `-Scenarij boj` je bojisce, nato `modri` v frakciji Aggressive, oba z »Attack other factions«, ki gresta drug
  proti drugemu; skripta pred zagonom zapise `factions.dat` (Friendly in Aggressive sovrazni, `tools/qa/sovrazni-frakciji.mjs`).
- `-Online` le enkrat, če v predpomnilniku manjka odvisnost.

Odjemalec teče v `dev/run-qa` (ni v gitu) z `RwArmies=1, RwCommandStaff=1`, igralec `QA_Poveljnik`.
V `dev/run-qa/mods` skripta položi: deobfuskiran Xaero World Map 1.37.8 (SRG jar v dev okolju pade),
objavljeni (SRG) jar `xaerofleetcommand` (njegov `-dev` jar ima druge MCP preslikave) in QA konzolo.

## QA konzola (samo QA jar, nikoli pri igralcih)

Konzola bere `dev/run-qa/qa/ukazi.txt` (datoteko po branju izbriše) in en ukaz na tik zapiše v
`dev/run-qa/qa/izhod.txt` skupaj z vsem klepetom. Tako agent zanesljivo daje ukaze tudi takrat, ko tipkanje
v okno LWJGL ne deluje.

| Ukaz | Pomen |
| --- | --- |
| `/ukaz ...` | pošlje ukaz v klepet (npr. `/rwarmy list`) |
| `!wait N` | počaka N tikov |
| `!load Svet` | odpre svet (manjkajočega ustvari: creative, cheats, seme QA sveta) |
| `!map`, `!mode 3`, `!close` | odpre zemljevid, način Armies, zapre zaslon |
| `!centre x z` | premakne pogled zemljevida |
| `!dump` | izpiše oznake vojsk, kot jih vidi zemljevid |
| `!select ime\|all\|none` | izbere vojsko (kot klik na kartico) |
| `!order x z` | ukaz pohoda izbranim, kot desni klik na zemljevidu v točki x z |
| `!rmb x z [x2 z2]` | pravi desni klik na zemljevidu; z drugo točko poteg fronte (pritisk v prvi, spust v drugi) |
| `!line x z x2 z2`, `!next x z` | ukaz s potegnjeno fronto; še ena točka poti za sedanjim pohodom |
| `!aim x z`, `!aim off` | drži desni gumb od x z do kurzorja (predogled postroja) brez ukaza |
| `!zoom f` | povečava zemljevida (piksli na blok), npr. `0.35` |
| `!button Napis` | pritisne prvi viden gumb odprtega zaslona, katerega napis se začne z besedilom (npr. GUI palice po `!use`) |
| `!type besedilo` | vpiše besedilo v prvo besedilno polje odprtega zaslona |
| `!mouse x y` | premakne kurzor (piksli okna od zgoraj levo), npr. stran od zastavic pred posnetkom; namig Xaero »waypoint feature requires … Minimap« spodaj desno pomeni, da je pravi kurzor nad gumbom waypointov |
| `!shot ime` | posnetek zaslona v `dev/run-qa/screenshots/ime.png` |
| `!echo besedilo`, `!quit` | zapis v izhod, čist izhod iz igre |
| `/ukaz` daljši od 255 znakov | izvede se neposredno na strežniku (klepet bi ga odrezal), npr. NBT oprema |
| `!ground x z` | igralca postavi na tla v x z (krošnja ni tla); scenarij nato `/summon … ~ ~ ~` |
| `!mount r` | vsak CNPC NPC v r, ki ne jaha, zajaha najbližjega prostega konja |
| `!hud 0\|1`, `!render n` | skrije/pokaže HUD; razdalja izrisa v kosih |
| `!cam x y z yaw pitch tiki` | gladka vožnja kamere (spectator) tja; z `!look` gleda v točko |
| `!look x y z` / `!look army a,b` / `!look off` | kamera gleda v točko ali v središče vojsk (zahteva položaje vsako sekundo) |
| `!orbit cx cy cz r višina od° do° tiki` | krog okoli točke, pogled v središče |
| `!track vojske nazaj višina vstran tiki` | kamera sledi vojskam (vejica = več vojsk) od zadaj |
| `!camstop` | kamera obstane |
| `!rec ime [fps]` / `!rec stop` | snema sličice igre v ffmpeg: `dev/run-qa/qa/video/ime.mp4` (okno ni nujno spredaj) |

Scenarij `bitka` (`node tools/qa/bitka.mjs [cx cz razmik]` zapiše `tools/qa/bitka.txt`): 2 × 200 vitezov, na stran
pehota z mečem in ščitom (80), sekire (40), lokostrelci (50), konjenica na oklepnih konjih (30), vsaka četa svoja vojska; padli se ne vračajo (SpawnCycle 3);
rdeči Friendly, modri Aggressive (sovražni frakciji zapiše `qa-igra.ps1`). Zagon: `qa-igra.ps1 -Scenarij bitka`.

Klike na zemljevidu (izbira, desni klik za pohod, gumbi) agent izvaja z računalniškim nadzorom celotnega
zaslona; okno Minecrafta je treba povečati (dvoklik na naslovno vrstico).

Po spremembi mostu `tools/qa/sinhroniziraj-most.ps1` prenese vir v `../ladja_mod/milestones/xaero-fleet-command`,
osveži posnetek `integrations/xaero-fleet-command` (sha256 v `inputs.json`) in jar v instance z mostom.

## Ugotovitve in popravki (10. 12. 2026)

Glej `docs/QA-UGOTOVITVE.md`.
