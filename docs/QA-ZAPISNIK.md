# QA zapisnik — pregled vseh novosti reworka (od 12. 12. 2026)

Lastnik 12. 12.: preizkusi vse nove implementacije reworka v igri in samo zapiši, kaj je treba popraviti;
popravki pridejo na koncu, vsi skupaj. Tu je seznam, nič od tega še ni popravljeno.

Zagon: `qa-igra.ps1 -Scenarij pregled -Stikala <stikala>` (svet »QA Bojisce«, igralec QA_Poveljnik, op).
Stikala pregleda: `RwAnimCore=1,RwHitbox=1,RwMountSteering=1,RwAttackPriority=1,RwPathResume=1,
RwFlyLineOfSight=1,RwLinkedGroups=1,RwLinkedOwnFields=1,RwSkinPipeline=1,RwSkinProfileCache=1`
(poleg privzetih `RwArmies=1,RwCommandStaff=1`).

Resnost: **A** pokvarjeno / ne dela, **B** dela narobe ali zmede igralca, **C** kozmetika, besedilo.
Znane omejitve iz `UPORABNIKI.md` §6 se tu ne ponavljajo, razen če so hujše, kot piše.

## Ugotovitve

| # | Področje | Resnost | Kaj je narobe | Kako ponoviti | Dokaz |
|---|---|---|---|---|---|
| 1 | Modeli (M16) | B | Nad medvedom (`cave_bear`) in Logbreakerjem ni napisa z imenom, pri trolu je ime visoko v modelu; pajek, volk, vitez ga imajo. | `/rwrig set Medved cave_bear` ob NPC-ju z imenom, pogled od blizu | `screenshots/rig-modeli.png`, `logbreaker-udarec.png` |
| 2 | Display → Rig model (M16) | B | Izbirnik modela nima ozadja: seznam leži čez polja zaslona Display, naslov »Rig model: knight« se prekriva s poljem Name, spodnji gumbi (Edit, Texture) se vidijo skozi. | Wand na NPC → Display → Rig model... | `screenshots/gui-rig.png` |
| 3 | Display → Hitbox | C | Ob gumbu Hitbox vedno piše »only with RwHitbox=1«, tudi ko je RwHitbox=1 vklopljen. | Wand na NPC z RwHitbox=1 | `screenshots/gui-npc.png` |
| 4 | Mape bitij (M16.7c) | C | Po `/rwcreature unpack` in `pack` nova mapa ni v `/rwcreature list`, dokler ni `reload`/`deploy`; ukaz ne pove, da je treba naložiti. | unpack clone → pack → list | izhod 18:34:43 |
| 5 | Command Staff | B | Med Shift + držanjem levega klika se zlat krog ne izriše (napis »Release left click to select NPCs« se pokaže, izbira po spustu deluje: »5 NPCs selected«). Igralec ne vidi, kaj bo izbral. | Command Staff, pogled na tla ob NPC-jih, Shift + drži levi klik 3 s | zaslonski posnetek med držanjem 20:25 |

## Preizkušeno brez napak

- Modeli s kostmi: vseh 11 modelov v `/rwrig models`, `/rwrig set` na 5 NPC-jih, `/rwrig play` napadov (smash, leap_slam, pounce, leap, rear_roar), legionar s ščitom in Stevovo kožo (`shield_advance`).
- Logbreaker: `/rwcreature deploy logbreaker`, `log_slam`.
- Berljivi kloni: `/noppes clone add` zapiše berljiv JSON in `CLONE-FORMAT.md`; `/rwcreature unpack clone`, `pack`, `deploy` iz mape.
- Command Staff: namig v kotu, izbira 5 NPC-jev z zlatim obrisom (tudi jezdec), Shift + desni klik odpre ukaze, Follow (prišli 25 blokov za igralcem), premik z desnim klikom na tla.

## Ni preizkušeno (zakaj)
