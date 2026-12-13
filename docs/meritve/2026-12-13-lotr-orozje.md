# LOTR orožje v Rework JAR — 13. 12. 2026

**Paket.** `integrations/lotr-gear` (začel Codex, dokončano tukaj): `generate.py` iz lokalnega
`LOTRMod+v36.15.jar` (SHA-256 `4f296e74…`) prebere 261 orožij in streliva (imena, material,
trajnost, škodo, čas napenjanja) ter izvozi ikone, velike teksture za roko in faze lokov. Java
(`Gear`, `Blade`, `Launcher`, `Shot`, `Effects`, `GearClient`) jih registrira kot
`customnpcs:lotr/<ime>` v customnpcs event busu, zato morajo biti v istem JAR-ju kot Rework.
`bundle-lotr.ps1` doda reobfuscirane razrede in vire v že združen Rework + Varied JAR in zavrne
vsak prekrivajoč vnos. Repo ne vsebuje datotek LOTR moda (`build/` je izključen).

**Popravek.** `GearClient.Dual` je hkrati razširjal `ItemOverrideList` in implementiral
`IBakedModel`; oba imata `getOverrides()` z drugim tipom, zato se ni prevedlo. Seznam preglasitev
je zdaj ločeno polje.

**Preverjanje.**
- `reobfJar`: vse preglasitve imajo SRG imena (npr. `func_77653_i`, `func_188617_f`).
- Odsevni klici v `Effects` obstajajo v Reworku: `EntityNPCInterface.getOwner()`, `getFaction()`,
  `Faction.isFriendlyToPlayer(EntityPlayer)`; ID entitete 3715 ni zaseden.
- `varied-bundle-run.ps1` (nov `-ExtraItems`) na Forge 14.23.5.2855 iz novadvantura: **PASS**, en
  JAR, oba moda, 8 predmetov (anduril, elven_bow, iron_crossbow, crossbow_bolt, command_sword,
  rhun_fire_pot + VC in Command Staff). [Dnevnik](../../audit/varied-bundle-2026-12-13-152858.log)
- Statično: za vseh 261 predmetov obstaja vseh 487 modelov in tekstur, ki jih `GearClient.bake`
  zahteva (manjkajoč model bi ob nalaganju sesul klienta).
- **Ni preverjeno:** klient v igri (videz, faze loka, sij, doseg, Sword of Command na najetih NPC-jih).

**Namestitev.** `CustomNPCs-Rework-1.12.2-with-VariedCommodities-21Nov19.jar` (`2371eabf…`) =
`e4f66b88…` (eb8ea3c + Varied 21Nov19) + LOTR orožje, nameščen v Giga Advantura in novadvantura
pri ustavljenih instancah, v vsakem natanko en CustomNPCs JAR, brez ločenega LOTR JAR-ja.
Prejšnji v `.overnight/lotr-gear-deploy-20261213-152944/`.

**Debelina v roki (15:36, po F2 lastnika).** Velike teksture (32/48 px) so bile povečane enako v vseh
smereh, zato so bila kopja 2x in pike 3x predebela. LOTR (`LOTRRenderLargeItem`) poveča samo širino in
višino (`glScalef(s,s,1)`). Modeli za roko imajo zdaj globino navadnega predmeta (0,68 prva oseba /
0,85 tretja), loki/samostreli/pihalnike nespremenjeni. Nameščen `d853d8df…` v oba cilja, prejšnji v
`.overnight/lotr-thickness-deploy-20261213-153622/`. V igri še ni preverjeno.

**Loki, doseg, mithril (15:44, po F2 lastnika).** (1) Loki so bili v prvi osebi zrcalni (rotacija leve roke v
desni) in z lastno pozo; zdaj točno vanilla `bow.json` (kot `LOTRRenderBow`/`LOTRRenderCrossbow`), velik lok
2x samo po širini in višini. Pihalnik dobi vanilla handheld pozo. Ostali modeli nespremenjeni (diff).
(2) Faktor loka je LOTR hitrost puščice (`getLaunchSpeedFactor` = `arrowDamageFactor`), ne škoda: zdaj
`draw·3·factor` (do 1,25x dlje pri vilinskih lokih); samostreli še faktor škode. (3) Mithrilovo orožje
(animirane teksture) je bilo pink-črno, ker `.mcmeta` ni bil kopiran; zdaj 11 `.mcmeta`. Statično 487/487,
nobena nekvadratna tekstura brez `.mcmeta`. Nameščen `73b3653f…`, prejšnji v
`.overnight/lotr-bows-deploy-20261213-154409/`. V igri še ni preverjeno.

**Oklepi, ščiti, ledeni komplet, Elzina vojska (18:00–, naročilo lastnika).**
- *Oklepi:* `generate.py` prebere vseh 235 `LOTRItemArmor` (material, reža) iz bajtne kode; zaščita
  `round(protectionBase[reža]·prot·25)`, trajnost `round(uses·0,06)`, plasti `lotr/armor/<mat>_<1|2>.png`
  (64×32, enako kot 1.12). `Armor` = `ItemArmor` z materialom na LOTR material.
- *Ščiti (odločitev):* LOTR v36.15 nima ščitov kot predmetov, samo `assets/lotr/shield/*.png` (kozmetika na
  hrbtu). Iz 38 `alignment_*` je narejen pravi 1.12 ščit (`Shield`, `isShield`, blokira kot vanilla),
  `ShieldRenderer` nariše sprednjo/zadnjo sliko na ploščo vanilla ščita.
- *Ledeni komplet:* 11 orožij `ice_*` (rezilo, bodalo, kopje, pika, sekire, kladivo, lok, samostrel),
  5 oklepov (material ICE_URUK: Uruk ×1,1 trajnost, +0,05 zaščite), Shield of the Frozen Hand. Barva:
  lastnik je zavrnil čisto modro ("kot plastelin") → raztegnjen kontrast vsake slike, preslikava na
  skoraj črno → globoko jekleno modro → bledo ledene odseve. Zadetek: Slowness II 3 s + Mining Fatigue 2 s.
- *Rig `pikeman`:* telo `steve` (koža NPC-ja) + pika 3,7 bloka (`build_steve.py`), klipi v
  `rig_src/pikeman` (`compile.py pikeman`): idle/walk pokonci, pike_lower, pike_level, pike_thrust (zadetek
  3,6 bloka naprej, višina 1,0), pike_raise, hurt, death; predogled brez težav (death ima ista opozorila
  kot človeški klip). Test `RigCoreTest.pikemanHasItsPikeGearAndPikeClips`.
- *Trupla:* tab 5/9 kloni imajo SpawnCycle 3 (808a99b: padli ne oživijo), zato izginejo po 1 s. Nov
  `RwBodySeconds` (privzeto 0 = original): telo leži N s (killedtime), nato `delete()`; nikoli `reset()`.
  **Zamenjano isti dan** s stikalom Respawn → Dead body (`RwDeadBody`), glej
  [2026-12-13-trupla.md](2026-12-13-trupla.md); `RwBodySeconds` ne obstaja več.
- *Tab 11:* `make_elza_army.py` → 14 berljivih klonov, vsi SpawnCycle 3 + RwBodySeconds 300; HP/škoda/hitrost
  po tabu 9 (Frostvojak 30/5, straže 45–50/7–8, Ice Zombie 100/10, boss 150). Snežni orki ob prvem spawnu
  izberejo eno od 6 kož (LOTR uruk/orc v sivo-ledeni paleti), 30 % berserkersko čelado. Škratje z LOTR
  škratskimi kožami (64×64), magi z ledeno vilinsko kožo in VC `spell_ice` (počasnost), troll/golem na rigih
  `troll`/`ogre` z ledeno teksturo, napadi iz rig klipov.
- *Preverjanje in namestitev:* čist worktree, 980 + 51 testov PASS, `verify-package` PASS, Varied 21Nov19 +
  LOTR gear (271 orožij, 240 oklepov, 39 ščitov, 14 tekstur vojske); glede na prejšnji JAR samo dodani vnosi
  (774) in 16 spremenjenih (LOTR razredi, `catalog.tsv`, `EntityNPCInterface`, `RigModels`). Vseh 14 klonov
  prebere `ReadableCloneFiles.parse` (začasni test). Nameščeno v Giga Advantura in novadvantura
  (`4d29eedc…`), prejšnji v `.overnight/elza-army-deploy-20261213-183822/`; kloni zapisani v
  `world/customnpcs/clones/11` (tab prej ni obstajal). **V igri ni preverjeno.**
