# 14. 12. 2026 — Elzina vojska: škratje, statsi, ledeni jezdec

**Naročilo (lastnik).** Tab 11 na novadvantura: škratom manjka ena roka in ena noga; statse uredi po klonih
Giga Advantura (hitrost 3, HP 80–250, povprečna škoda, ker se morajo dolgo tepsti); Winter Rider dobi ledeno
dolgo sekiro in ledenega skeleton konja z ledenim oklepom; ko jezdec umre, umre tudi konj (pravilo za vse
nadaljnje jezdece).

**Vzrok škratov.** LOTR `dwarf_male/0..2.png` so že 64×64, zato jih `skin64` ni pretvoril; LOTR model
škrata pa v spodnji polovici hrani brado, ne levih udov. Steve model je zato risal prazno levo roko in nogo
ter brado kot lise na prekrivni plasti desne noge in telesa. `generate.py` → `dwarf64`: spodnja polovica
počiščena, leva roka/noga kopirani z desne (kot pri starih 64×32 kožah).

**Statsi** (referenca: vojske v tabih 4 in 6 na klientu — npr. williams footman 80/6/40, pikeman 125–130,
svinjak 60–110, jug legionar 300; hitrost 3): vsi 3 hitrost; HP 80–250; melee 5–12, interval 35–50;
strelci 10–15. Pikeman 130/9, Soldier 100/8, Spearman 110/8, Berserker 180/12, Archer 80 (12), Crossbowman
90 (15), Rider 150/10, Dwarf Warrior 160/9, Hammerer 220/12, Dwarf Crossbowman 100 (15), Ice Magician 80
(10), Archmage 150 (14), Troll in Golem 250 (udarec riga = škoda klipa × melee, zato melee 12/11 ostane).

**Jezdec.** `ice_battleaxe_uruk`. Nova entiteta `customnpcs:mount` (id 93, `EntityRwMount` extends
`EntitySkeletonHorse`): tekstura po imenu (sinhronizirana), brez plena/sedla/XP ob smrti, ne izgine.
`RwCloneHorse {Type:"skeleton", Texture, Health, Armor, Speed}`; brez `Type` ostane star vanilla konj.
Tekstura `lotr/ice_skeleton_horse.png` = vanilla 1.12.2 skeleton (paleta GLACIER) + LOTR mithril konjski
oklep (paleta ICE), en 128×128 list, isti UV kot `ModelHorse`. Jezdec ima 100 HP konja in oklep 8.
**Pravilo:** `CloneMounts.riderGone` v `onDeath`, `setDead` in `delete` NPC-ja ubije konja z oznako
`rwCloneMount` (`onKillCommand`, animacija smrti). Star vanilla konj ob tem še vedno spusti sedlo in oklep.

**Gradnja.** Čist worktree na `275bc32` + samo ta sprememba (tuje nepotrjene M4.11 spremembe niso zraven):
994 + 51 testov PASS, `verify-package` PASS (1716 vnosov, 99 pričakovanih sprememb). LOTR gear z
`-PlotrJar` (15 tekstur vojske). `bundle-varied.ps1` pod Windows PowerShell 5.1 je pokvaril `mcmod.info`
(`ConvertFrom-Json` vrne polje kot en objekt) — popravljeno s `ForEach-Object`; `mcmod.info` je zdaj enak
kot v nameščenem JAR-u. Končni JAR `b2618944…` se od nameščenega `0e0a6f2c…` razlikuje samo v: 4 novih
razredih + `ice_skeleton_horse.png`, 3 teksturah škratov, `CustomNpcs`, `EntityNPCInterface(+$1)`,
`mcmod.info` (enaka vsebina) in NOTICE (konci vrstic).

**Kloni.** 14 klonov na strežniku je bilo enakih izhodu starega generatorja (brez ročnih sprememb);
kopija v `.overnight/elza-rider-deploy-20261214-170617/clones11`, novi zapisani v
`world/customnpcs/clones/11` (strežnik jih bere ob vsakem spawnu, statsi veljajo takoj).

**Namestitev.** Klient in strežnik sta med delom tekla, zato `deploy-when-stopped.ps1` v isti mapi počaka,
da sta oba ustavljena, nato zamenja JAR na obeh (kopija prejšnjih `0.previous`/`1.previous`, preveri SHA,
povrne delno posodobitev); izid v `deploy.log`. **V igri ni preverjeno** (konj, smrt konja, novi škratje).

**Frakcije (dopolnitev).** Kloni tab 11 niso imeli nastavitev frakcije, zato so dobili `FactionID` 0
(»Sever«) brez »Attack hostile factions« in »Defend faction«. Zdaj, kot vse vojske v tabih 4/6/9:
`AttackOtherFactions` 1, `DefendFaction` 1, `FactionID` 0 (Sever napada Aggressive, barbar, sluzoidi,
Nether, adis). Na strežnik zapisano; prejšnji kloni v `clones11-before-factions`. JAR se ne spremeni.

**Popravki istega dne (lastnik).** (1) Frakcija 2 »Aggressive« namesto 0 (sovražna vojska kot tab 9).
(2) Kloni so se spawnali z ~20 HP: brez `Attributes`/`Health` Minecraft prebere zdravje pred dvigom max HP
na vrednost CNPC (klientovi kloni imajo oboje). Generator zdaj zapiše `generic.maxHealth` in `Health`; na
živem strežniku preverjeno: Winter Soldier 100/100, `FactionID` 2, `AttackOtherFactions` 1 (`testfor`).
(3) Ice Golem ni več rig `ogre` (videti kot troll), temveč model vanilla Iron Golem (`NpcModelData
EntityClass`) z ledeno teksturo `lotr/ice_golem.png` (vanilla iron golem, paleta GLACIER), velikost 5,
250 HP / 12. (4) Roke škratov: JAR se še ni namestil (klient in strežnik nista bila hkrati ugasnjena 60 s).
Nov JAR `a3b883f8…` (jedro bajtno enako testirani gradnji, Q90 brez ponovnih testov; spremenjena samo
`ice_golem.png`), `verify-package` PASS; čakalna skripta zdaj zahteva le ~10 s, ko sta oba ugasnjena.

**Oklep na skinu (lastnik, zvečer).** Pehota (Pikeman, Soldier, Spearman) nima več armor itemov: ledeni
Uruk oklep (`uruk_2` hlače, `uruk_1` prsni oklep in škornji, `uruk_helmet`/`_berserker`) je narisan na 8
skinov `snow_orc_armored_0–7` (zadnja dva z berserker čelado), ker armor itemi pri velikih vojskah stanejo
risanje. Ravnotežje se ne spremeni: `EntityNPCInterface.applyArmorCalculations` armor itemov NPC-ja nikoli
ne upošteva (razen companion). Živi strežnik (brez igralca): vseh 14 klonov se spawna s polnim HP in
`FactionID` 2 (`testfor`); konja riderja brez igralca ni bilo mogoče preveriti, ker Forge brez igralcev po
300 tikih ustavi posodabljanje entitet (konj se doda v prvem tiku). JAR `9dc43f5b…` (od `a3b883f8` se
razlikuje le z 8 novimi teksturami; jedro nespremenjeno, Q90) nameščen na klient in strežnik 21:08.
