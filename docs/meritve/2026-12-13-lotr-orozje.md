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
