# 10 — Obseg v1.0 in pravila hitrejšega razvoja (Q92)

**Odločitev lastnika, 29. 10. 2026.** Ta dokument ima prednost pred vrstnim redom in obsegom
v `03-FAZE.md`. Paketi, ki niso na seznamu v1.0, se **ne izvajajo** do izdaje v1.0. Ne
brišemo jih, ostanejo v `03-FAZE.md` kot plan za v2.

**Razlog:** pri dosedanjem tempu M4 (~25 ur na paket) je ostalih ~70 paketov pomenilo
500–1500 ur dela. Cilj je zaključen, izdan rework v ~100 urah dela upravljalnika.

## Obseg v1.0 (vrstni red)

| # | Paket | Opomba |
|---|---|---|
| 1 | ~~M4.2~~ | `FlightMode` + NBT zaključen 29. 10. (D-086); unit/build/package in M4.16 180/180 zeleni |
| 2 | ~~M4.3~~ | `HoverMoveHelper` zaključen 29. 10. (D-087); privzeto 180/180 = original, H0–H4 z restartom zeleni, cena enkrat kot podatek |
| 3 | M4.15a (obravnavan z omejitvami) → ~~M4.15b~~ → ~~M4.15c~~ | GUI/pogodba in klient/restart zaključeni (D-089, Q122); 70/70 ×2 + 68/68, 30 PNG pregledanih |
| 4 | ~~M3.8b~~ | GUI za `RwHitboxMode` zaključen 29. 10. (Q126), 216/216, clone/restart in 18 PNG potrjeni; naslednji M6, najprej raziskava M6.0 (D-029) |
| 5 | ~~M6.1~~, ~~M6.2~~, ~~M6.3~~, ~~M6.4~~, ~~M6.5~~, ~~M6.6~~, ~~M6.7~~, ~~M6.8~~, ~~M6.9~~, ~~M6.10~~ → ~~M6.12~~ | Java scripting; M6.0 raziskava (D-090) ter M6.1–M6.10 in M6.12 zaključeni; [M6.12 izbira jezika](meritve/2026-10-29-M6.12-izbira-jezika.md) (Q187): GUI JS↔Java, clone/restart, brez compilerja jasna napaka, 101 trditev PASS na `48c60f8e…`; modpack classpath ročni (Q184) |
| 6 | ~~M6.11~~ | samo najmanjši nabor (player, world); ostalo v v2. Zaključen 29. 10. (Q191): [player/world](meritve/2026-10-29-M6.11-player-world.md) m611 12/12 PASS na `e3e30ca1…`; naslednji ostanek M7 |
| 7 | ~~M7.0~~ → ~~M7.V~~ → ~~M7.9~~ → ~~M7.5~~ | [raziskava M7.0](raziskave/M7.0-animacije-integracija.md) zaključena 29. 10. (D-095, Q192–Q197): uskladitev verzije CNPC (M7.V, 01Oct19, [zaključen](meritve/2026-10-29-M7.V-entities-zagon.md) Q199), script API `Animators.of(npc)` ([zaključen](meritve/2026-10-29-M7.9-animator-api.md) Q202), hooki start/end/event ([zaključen](meritve/2026-10-29-M7.5-animacijski-hooki.md) Q206); M7 v1 zaključen, naslednji M10; M7.8 reload in `blendTo` v2 |
| 8 | ~~M10.0~~ → ~~M10.1a~~ → ~~M10.1b~~ → ~~M10.1c~~ → ~~M10.1d~~ → ~~M10.5~~ → ~~M10.4~~ → ~~M10.2~~ → ~~M10.6~~ → ~~M10.7~~ | D-096/Q92: soak 4 h; M10.3 blokiran (Q1). M10.1a/b zaprta brez sprejema (Q220/Q223); [M10.1c](meritve/2026-10-29-M10.1c-matrika.md) primerjalno sprejet, O/K 13/13 + 9/9, IN3/IA3/IS3/IL5/IL6 delni (Q225). [M10.1d](meritve/2026-10-30-M10.1d-klient.md) zaprt brez sprejema po 2 poskusih, vse 4 celice v2 FAIL, nadaljnja validacija v2 (Q233); release ni sprejet. [M10.5](meritve/2026-10-30-M10.5-rollback.md) sprejet na poskusu 2, 58/58 in obnova 42/42 datotek (Q236). [M10.4](meritve/2026-10-30-M10.4-soak.md) zaprt brez sprejema po 2 poskusih, soak 2 h 25 min do izgube NPC zaradi diag meje chunkov, polni soak v2 (Q240). [M10.2](meritve/2026-10-30-M10.2-baseline.md) sprejet, 9/9 celic brez alarma p95 proti 5. 10. (Q242). [M10.6](meritve/2026-10-30-M10.6-dokumentacija.md) uporabniška dokumentacija [`UPORABNIKI.md`](UPORABNIKI.md) zaključena (Q244). [M10.7](meritve/2026-10-30-M10.7-changelog.md) [`CHANGELOG.md`](CHANGELOG.md) zaključen (Q246). Obseg v1 brez izvedljivih paketov; release ni sprejet |

## Popravki omejitev v1.0 (Q248, odločitev lastnika 30. 10. 2026)

Obseg v1.0 je izčrpan (M10.7), izdaja pa ni sprejeta zaradi omejitev v `docs/UPORABNIKI.md` §6.
Pred izdajo se odpravijo omejitve, ki jih lahko odpravimo brez lastnika, po tem vrstnem redu.
Pravila spodaj (Q90, Q92) veljajo naprej; po popravku kode se zahtevana serija sme ponoviti
(nova koda), uspešne serije na nespremenjeni kodi pa ne. Vsak zaključen popravek posodobi §6.

| # | Paket | Cilj |
|---|---|---|
| ~~P1~~ | soak (M10.4) — zaključen z omejitvijo (heap +44 % v 4 h odprt) | popravi diag nalagalnik chunkov (sprošča chunke, brez NPE ob stop, Q241) in zanos bojnih parov (Q240); 4 h soak zelen |
| ~~P2~~ | klientska matrika (M10.1) — zelena 4. 11. v vseh štirih celicah (Q436, po Q407; login sync, dedicated mail/relogin in mešana O/K para) | determinističen scenarij (barva oči ipd.), prijava, dialog/quest kliki, mail, mešani O/K pari; matrika zelena |
| ~~P3~~ | `RwPathResume` / `RwFlyLineOfSight` — sprejet pod stikali (vogal in labirint 6/6 z obema, Q256; samo nadaljevanje vogala ne reši) | vogal in labirint (Q82) |
| ~~P4~~ | formacije — sprejet po merilih Q257 (G/O 8/8 mest, FA5 G 1 ≤ 1, zaostanek ≤ 1,1; izvirni skupni cilj/premer NOTE, F1–F12 odprti) | izpolni merila D-079 |
| ~~P5~~ | Java scripting — sprejet (Java v 5 handlerjih JS = Java, `RwJavaClasspath=auto` na pakiranem Forge; pravi modpack ni preverjen, Q1) | Java tudi v player/forge/block/door/item GUI; samodejni `RwJavaClasspath` |
| ~~P6~~ | `RwFlightMode` — GUI Original/Hover sprejet (137/137, clone/restart; omejitev PNG Q271) | GUI za izbiro načina |
| ~~P7~~ | animacije — sprejet v treh delih; [P7.0 raziskava](raziskave/P7.0-animacije-razsiritev.md) (D-098); razdeljen (Q277): ~~P7a~~ točen dnevnik + walk/idle/death sprejet ([zapis](meritve/2026-11-01-P7a-dnevnik-animacij.md)); ~~P7b~~ `blendTo` s klientskim prehodom sprejet ([zapis](meritve/2026-11-01-P7b-blendto.md), Q286); ~~P7c~~ `/npcanim reload` s potrditvijo klientov sprejet ([zapis](meritve/2026-11-01-P7c-reload.md), Q291); P8 sprejet | walk/idle/death hooki, dogodki ustavljenega koraka, `blendTo`, `/npcanim reload` |
| ~~P8~~ | Baritone — cena izmerjena kot podatek (Q292–Q294, [zapis](meritve/2026-11-03-P8-baritone-cena.md)); U1 pri 2000 izpolnjen na široki mreži, živi heap +157/+449 MB, možno zadrževanje nastavitev v knjižnici | odprte cenovne meje M4.15a |

Ne v tem sklopu: M10.3/IO4 (pravi modpack, blokiran na Q1). Po P1–P8 upravljalnik ne začne v2
paketov, ampak počaka na odločitev lastnika o izdaji.

## Odločitev o izdaji in začetek v2 (Q295, odločitev lastnika 3. 11. 2026)

**v1.0 je sprejet z vsemi omejitvami v `UPORABNIKI.md` §6** (P1–P8 zaključeni; M10.3/Q1 ostane
odprt, ne blokira). Razvoj gre naprej v v2. **Prvi v v2 je M11 (vojske in poveljevanje prek
zemljevida)**, ker je lastniku najpomembnejši; ostali v2 paketi pridejo za njim.

- Vhodni pogoj M11 iz `03-FAZE.md` (M4.14d, M4.14c, M4.10, M5) **se ne čaka**: velja trenutno stanje
  z omejitvami (formacije po Q257, M4.14d odložen). Kjer M11 potrebuje manjkajoč del, ga upravljalnik
  vzame v obseg M11 ali zapiše omejitev.
- Začni z M11.0: preveri [raziskavo](raziskave/M11.0-vojske-prek-zemljevida.md) proti trenutni kodi
  in razdeli M11.1–M11.10 na pakete; odprta Q14 in ostala vprašanja M11 odloči upravljalnik sam
  (DIRECT OWNER INSTRUCTION) in jih zapiše.
- Pravila Q90 in Q92 (stikalo privzeto 0, kratki zapisi) veljajo naprej; omejitev 2 poskusov in
  Q250 (≤ 30 min na test) je 4. 11. odpravila Q407 (glej pravila spodaj). Vsak M11 paket posodobi `UPORABNIKI.md` in `CHANGELOG.md`.
- ~~M11.0~~ preverjen in razrezan 3. 11. (Q296–Q302, [§5](raziskave/M11.0-vojske-prek-zemljevida.md)); ~~M11.1~~ register vojsk sprejet (Q303–Q308, [zapis](meritve/2026-11-03-M11.1-register.md)); ~~M11.1b~~ dovoljenja sprejeta (Q309–Q316, [zapis](meritve/2026-11-03-M11.1b-dovoljenja.md)); ~~M11.2~~ grozdi in posnetek sprejeti (Q317–Q323, [zapis](meritve/2026-11-03-M11.2-grozdi-posnetek.md)); ~~M11.3~~ čete in trajen ukaz sprejeti na poskusu 2 (Q324–Q329, [zapis](meritve/2026-11-03-M11.3-cete.md)); ~~M11.4~~ roj/drža in vrnitev sprejeti na poskusu 1 (Q335, [zapis](meritve/2026-11-03-M11.4-roj-drza.md)); ~~M11.8a~~ palica/GUI sprejet na poskusu 1 (Q340, [zapis](meritve/2026-11-03-M11.8a-palica.md)); ~~M11.5~~ dolg pohod sprejet po ponovnem odprtju Q407 (Q418, devet testov PASS na `299d947a…`, 32 prek 200 z restartom in oba ticket resume ARRIVED; [zapis](meritve/2026-11-03-M11.5-dolg-pohod.md)); ~~M11.6~~ potujoči chunk ticket sprejet pod stikalom po 2 poskusih (Q355, [zapis](meritve/2026-11-03-M11.6-ticket.md)); ~~M11.8b~~ dovoljenja GUI sprejeta na poskusu 1 (Q360, [zapis](meritve/2026-11-03-M11.8b-dovoljenja-gui.md)); ~~M11.7a~~ pogodba mostu v1 sprejeta na poskusu 1 (Q361–Q363, [zapis](meritve/2026-11-03-M11.7a-pogodba.md)); ~~M11.7b~~ Xaero most sprejet na poskusu 1, v3 83/83 + build/package in 6/6 namestitev (Q369, [zapis](meritve/2026-11-03-M11.7b-xaero-most.md)); ~~M11.9~~ robni primeri sprejeti na poskusu 1 (Q373, [zapis](meritve/2026-11-03-M11.9-robni-primeri.md)); ~~M11.10~~ cena izmerjena na poskusu 2 (Q378, [zapis](meritve/2026-11-03-M11.10-cena.md)). **M11 zaključen z omejitvami** (M11.5 čez `NpcNavRange` sprejet Q418, celoten izhod 200 skozi teren/nenaložen svet in živi Xaero še nepokrita); v2 M13 (Q379): ~~M13.1~~ lastna polja povezanih NPC-jev sprejeta na poskusu 2 pod stikalom (Q387, [zapis](meritve/2026-11-04-M13.1-povezani.md)), ~~M13.2~~ kategorije, razveljavitev in proračun sprejeti na poskusu 1 pod stikalom (Q389, [zapis](meritve/2026-11-04-M13.2-kategorije.md)), ~~M13.2b~~ polja in razveljavitev v GUI-ju sprejeti na poskusu 1 pod stikalom (Q399, [zapis](meritve/2026-11-04-M13.2b-gui.md)), ~~M13.3~~ seznam palice sprejet pod stikalom (Q411, [zapis](meritve/2026-11-04-M13.3-palica.md)); **naslednji M13.4 po Q407**, M11.5 zaključen Q418. M12 na koncu, M15 po odločitvi lastnika.
- **Q346 (odločitev lastnika 3. 11., zemljevid Xaero je ključen):** M11.7a/b **nista izbirna** —
  vojske se morajo videti in premikati na Xaero zemljevidu prek `xaerofleetcommand`
  (`../ladja_mod/milestones/xaero-fleet-command`, paket `si.ladja.xaerofleet`); M11 brez tega ni
  zaključen. Nadomesti Q302 (GitHub vidnost ni ovira, lastnik 3. 11.).
  - **Izvor:** najnovejša različica je `../advantura_estetika_mod/xaero-winter-storm`
    (v0.1.8-winter = v0.1.7 + zavihek Winter storm, ni v gitu); `ladja_mod/milestones/xaero-fleet-command`
    je še v0.1.7. M11.7b gradi na **v0.1.8-winter** (nič od nevihte se ne izgubi; najprej preveri,
    da v0.1.7 v `ladja_mod` nima ničesar, česar winter nima) in izda novo verzijo (npr. v0.1.9).
  - **Sinhronizacija:** isti končni izvor se prepiše v **obe** mapi (`xaero-winter-storm` in
    `ladja_mod/milestones/xaero-fleet-command`), da sta enaki; jar tudi v `dist/` in v
    `finisher verzije/v<ver>/` po obstoječem vzorcu. Pred prvo spremembo kopija obeh map v
    `.overnight/backup-xaero-<datum>/`. V `ladja_mod` brez git operacij na lastnikovi veji
    (`piratke-cloveskost` ima njegove necommitane spremembe); `mod/pirate-mca` se ne dotika.
  - **Namestitev povsod**, kjer je zdaj nameščen `xaerofleetcommand` (stanje 3. 11.): `curseforge/.../Instances/Giga Advantura/mods` (v0.1.8-winter),
    `Instances/RLCraft/mods`, `Desktop/Servers/novadvantura/mods`, `Servers/piratka server/mods`,
    `Servers/RLCRAFT - Vegova edition/mods`, `ladja_mod/_packlab-multiplayer-20261031/mods` (v0.1.7).
    Ob namestitvi ponovno poišči vse `xaerofleetcommand*.jar` v `mods/` mapah (CurseForge, Desktop,
    `.minecraft`). Star jar se **premakne** (ne izbriše) v `.overnight/backup-xaero-<datum>/<namestitev>/`,
    v `mods/` ostane samo nov. Ne zamenjuj, dokler teče Minecraft/strežnik te namestitve (počakaj ali
    zapiši). Arhivov (`finisher verzije`, `baseline`, `_to_delete`, `_production-jars-disabled-in-dev`)
    se ne spreminja. Namestitve v0.1.7 s tem dobijo tudi Winter storm — zapiši v zapis meritve.
  - Most je fail-closed: brez CNPC rework (ali pri `RwArmies=0`) mapa dela kot doslej. Ročna
    preverba zemljevida v klientu ostane lastniku; zapis meritve navede seznam zamenjanih jarjev.

## Nadaljevanje v2 po M12 (Q610, odločitev lastnika 8. 12. 2026)

Lastnik 8. 12.: »pejt na V2«. M11–M16 so zaključeni, zato upravljalnik dela preostale v2
pakete po tem vrstnem redu (vsak po svojem vhodnem pogoju v `03-FAZE.md`; če odločitvena točka
pravi, da se paket ne izvede, to zapiše in gre na naslednjega):

1. **Gibanje za vojske:** M4.14d (člani sledijo skupni poti enote), M4.14c (cena formacij na
   tick pri 50/200), M4.13 (mehkejše sledenje poti; vhod D-038 za M4.11), M4.11
   (varni diagonalni sosedi in usklajen iskalnik; M4.11.0 raziskava zaključena,
   naslednji M4.11.1 po D-112).
2. **M5.10** odločilni poskus za boj (`pathFollow`).
3. **Letenje:** M4.8 (vrata/voda za leteče), M4.5 (odločitvena točka D-038), M4.6 (inercija), M4.7 (nagib telesa).
4. **M9 chatbot** (M9.1–M9.10): najprej raziskava. Sprejem z lokalnim/lažnim OpenAI-kompatibilnim
   strežnikom; pravi ključ ponudnika je zunanja odvisnost (lastnik), brez ključa v repozitoriju.
5. **Podatki:** M1.4 (stare/pokvarjene datoteke), M1.7 (verzioniranje `SaveFormat` + migracija), M1.8 (`auditClones`).
6. **Opcijski:** M3.10 (jahač kot poveljnik), M7.11 (urejevalnik animacij v igri, na M16).
7. **Klientske optimizacije** K1, K6–K9 iz `09-PERFORMANCE-RAZISKAVA.md`.

Pravila Q90, Q92 (nova stikala privzeto 0, kratki zapisi) in Q407 veljajo naprej. Vsak paket
posodobi `UPORABNIKI.md` (§6) in `CHANGELOG.md`.

## Prestavljeno v v2 (po izdaji v1.0)

M3.10, M4.5, M4.6, M4.7, M4.8, M4.11, M4.13, M4.14c, M4.14d, M5.10, M7.11, M9 (chatbot),
M11 (poveljevanje prek zemljevida), M12 (skini prek URL), M13 (več NPC-jev hkrati),
M14 (instanciran izris), M15 (bitja iz mape, zahteva lastnika 3. 11.; vrstni red po M11 določi
lastnik). Odprti Q-ji teh paketov (npr. Q82 vogal → M4.5, Q84) ne blokirajo v1.0.

## Pravila hitrejšega razvoja

1. **Brez ponavljanja uspešnih serij (Q90).** Glej `05-SEJA-PROTOKOL.md` §2 Meritve.
2. **Funkcija pod stikalom, privzeto izklopljena (0), nima cenovne meje.** Za sprejem
   zadostujejo unit, build, package, dokaz enakosti originalu pri stikalu 0 in en funkcionalni
   test, ki pokaže, da funkcija pri 1 deluje. Cena pri 1 se izmeri **enkrat** (ena ponovitev)
   in zapiše kot podatek, ne kot pogoj. Cenovna meja (+10 % p95) velja šele za paket, ki
   stikalo privzeto vklopi (D-032), in takrat s tremi ponovitvami.
3. **Brez omejitve poskusov (Q407, nadomesti »največ 2 poskusa«).** Paket se dela, dokler funkcija
   ne deluje: napako se diagnosticira, popravi in ponovno testira, kolikorkrat je treba. Odloži se
   samo ob resnični zunanji nemožnosti (manjkajoča strojna oprema, podatki, poverilnice).
4. **Kratka dokumentacija.** Na paket: en zapis v `docs/meritve/` (rezultat, številke, odločitev)
   in en kratek vnos v `04-STANJE.md` (dnevnik + vrstici »Zadnja posodobitev« in »Naslednji
   paketi«). D-zapis v `01-ARHITEKTURA.md` samo za novo arhitekturno odločitev, največ 10 vrstic.
   `04-REGISTRI.md`, `03-FAZE.md` in README samo ob zaključku paketa, ena vrstica. Brez vmesnih
   »nadaljevanje seje« razdelkov, ki ponavljajo stanje.

5. **Testi po potrebi (Q407, nadomesti časovni proračun Q250).** Ni proračuna testov na paket in
   ne meje 30 min. Testira se toliko, kolikor je potrebno, da se pokaže, da funkcija deluje, in
   tam, kjer je to potrebno; nepotrebnih testov in ponovitev ni (Q90 velja). Upravljalnik ima samo
   še tehnično mejo proti zataknjenemu testu (`timeoutSeconds` ≤ 14400). Cilj je implementirana,
   delujoča funkcija, ne dolg seznam meritev.

**Q407 (odločitev lastnika 4. 11. 2026):** lastnik je umaknil umetne omejitve načrta (2 poskusa,
proračun testov, odlaganje v v2 namesto popravka). Upravljalnik rešuje probleme in popravlja
zadeve, dokler funkcija ne deluje. **Prvi naslednji paket po M13.3 je M11.5 (dolg pohod čez
`NpcNavRange`)**, ki je bil odložen samo zaradi pravila 2 poskusov (~~sprejet Q418~~); nato M13 naprej
(~~M13.4~~ sprejet Q429; ~~M13.5~~ izhodni dokaz 100 NPC-jev sprejet Q433), nato
odpravljanje omejitev iz `UPORABNIKI.md` §6, ki so ostale zaradi pravila 2 poskusov (~~M10.1d~~ sprejet Q436; ~~M10.4~~ soak heap sprejet Q452 s stikalom `RwCombatEntryCap`; naslednja razvrstitev ostalih omejitev §6, Q453).

**Q445 (odločitev lastnika 4. 11. 2026): M11.11 `freeforall` je naslednji paket**, pred nadaljevanjem
M10.4 in ostalih popravkov §6: vojska se premakne tako, da vsak član takoj sam gre od svoje pozicije
do cilja, brez čet in čakanja (podrobnosti v `03-FAZE.md` M11.11), tudi v Xaero. **Sprejet 11. 11.** po
hibridu Q446 (skupna pot brez čakanja); naprej M10.4 in ostali popravki §6.

**Q444 (odločitev lastnika 4. 11. 2026): vgrajeno animacijsko jedro (M16).** Po odpravi omejitev §6
(M10.4 in ostale) je naslednji **M16** (`03-FAZE.md`), pred M12, M14 in M15. Rework dobi lastno
animacijsko jedro po vzoru `ladja_mod` (semantične kontrole v stopinjah, utripi z easingom, dogodki,
prevajalnik poz/YAML → JSON), tako da je nova animacija za AI samo podatkovna datoteka, brez Jave in
rebuilda. `customnpcentities` ni več pogoj; obstoječi API `Animators`/hooki ostanejo združljivi. M15
(bitja iz mape) gradi na M16.

**16. 11. (Q471–Q472):** M16.5 in [M16.6b berljivi kloni](meritve/2026-11-16-M16.6-berljivi-kloni.md) sprejeti pod privzeto izklopljenimi stikali. Sledi raziskava M14.0, ker je M15 že izveden na M16 (12.–14. 11.), M12 ostane zadnji. Raziskava najprej preveri trenutno kodo in prejšnje K10 meritve po D-029.

**M14.0 zaključeno (Q473–Q475/D-106):** [raziskava](raziskave/M14.0-izris-bliznjih-npc.md); naslednji M14.1a (nevtralen prenos in baseline), nato omejen VBO in instancing z varnim povratkom od prvega kandidata. Končni vklop po sliki, združljivosti in trenutnem A/B; M12 ostaja zadnji.

**M14.1a zaključeno (Q479):** [baseline](meritve/2026-11-16-M14.1a-baseline.md),
unit/build/package in GPU dokaz PASS na `07b888c3…`, 93 primerjav in 6 pregledanih PNG.
Naslednji M14.1b, omejen VBO po merilih raziskave; uspešnih serij ne ponavljamo (Q90).

**M14.1b zavrnjeno (Q483):** [per-part VBO](meritve/2026-11-16-M14.1b-vbo.md) bitno enak, a idle-500 p95 10,02 → 18,71 ms; kandidat odstranjen. Naslednji M14.2 instancing.

**M14.2a sprejet (18. 11., Q495):** [en izris na NPC](meritve/2026-11-18-M14.2-en-izris.md), vseh pet testov PASS na `7ef49d0c…`, K22 200/200 in idle-500 p95 −21,36 % v enem paru. `RwNpcInstancing=0`; naslednji M14.3 (živa združljivost), nato M14.4 po 3+3 in ogledu lastnika. M16.7c po M14, M12 zadnji.

**M14.3a sprejet (18. 11., Q499):** [native GL meja in viri](meritve/2026-11-18-M14.3a-GL-meja.md), vseh pet testov PASS na `c9704453…`, 28/28 preverb in idle-500 p95 −18,63 % v enem paru. `RwNpcInstancing=0`; sledi M14.3b širša živa matrika po M14.0 §5.3/5.5, vključno z živim OptiFine/shader dokazom. M14.4 ostaja odprt do širše združljivosti, 3+3 in ogleda lastnika; M16.7c po M14, M12 zadnji.

**M14.3b1 sprejet (18. 11., Q503):** [celoten zamrznjen living renderer](meritve/2026-11-18-M14.3b-celoten-izris.md), vseh pet testov PASS na `928e7110…`, 54/54 preverb in 25 slikovnih vrstic; en idle-500 par p95 −20,50 %. Sledi M14.3b2 M16/GUI/peka, nato preostale žive meje Q500. Širša M14.3b/M14.4 ostajata odprta, `RwNpcInstancing=0`; Q90/Q92/Q407 ostajajo.

**M14.3b2 in M14.3b3 sprejeta (18. 11., Q506, Q510):** [M16/GUI/peka](meritve/2026-11-18-M14.3b2-konteksti.md) 36/36 na `f03e496c…`; [živi prehod L1/L2](meritve/2026-11-18-M14.3b3-prehod-L2.md) 35/35 na `6ef1a126…`, brez dvojnega ali manjkajočega izrisa. Napaka programa je sprejeta spodaj; preostala matrika Q500 in M14.4 ostajata odprti, `RwNpcInstancing=0`.

**M14.3b4 sprejet (18. 11., Q512):** [napaka programa](meritve/2026-11-18-M14.3b4-napaka-programa.md), vsi štirje testi PASS na `34a102f6…`, 20/20 preverb in 6 bitno enakih A/B/A2 vrstic. Vbrizgane napake compile/link/draw, originalni fallback brez ponavljanja gradnje ter obnova po reloadu. Sledi dejanska hoja/boj, nato preostala matrika Q500; M14.4 odprt, `RwNpcInstancing=0`. Uspešnih testov ne ponavljaj (Q90).

**M14.3b5 sprejet (18. 11., Q524/D-107):** [dejanska hoja/boj](meritve/2026-11-18-M14.3b5-hoja-boj.md), vseh 11 testov PASS na `bb8346fa…`: 146 globinskih regresij, 212 živih slik, 825 sond in 3377 sličic brez napak. En idle-500 par p95 10,1121 → 7,9463 ms (−21,42 %); stikalo 0. Naslednji M14.3b6 URL v prenosu, nato MPM/neznani renderer in OptiFine/shader. M14.4, M16.7c po M14 in M12 zadnji ostajajo po prejšnjem vrstnem redu; uspešnih serij ne ponavljaj (Q90).

**M14.3b6 sprejet (18. 11., Q528):** [URL med prenosom/uspehom/404](meritve/2026-11-18-M14.3b6-url.md), vseh pet testov PASS na `2c433b7c…`, 14/14 preverb in 24 pregledanih PNG. Minimalni guard ohrani bitni originalni izris URL skinov, običajna pot se obnovi. En idle-500 par p95 −16,82 %, stikalo 0. Naslednji M14.3b7 MPM/neznani renderer, nato OptiFine/shader; M14.4 po širši matriki, 3+3 in ogledu lastnika. M16.7c po M14, M12 zadnji; Q90/Q92/Q407 ostajajo.

**M14.3b8 sprejet (18. 11., Q533–Q538):** [OptiFine in shader](meritve/2026-11-18-M14.3b8-optifine.md), vseh pet testov PASS na `7b561e9b…`. Pravi Forge klient z zapakiranim jar-om in lastnikovim OptiFine G5, brez shaderja in z BSL v7.1.04: batch program se ne zgradi, A/B/A2 bitno originalni, živi svet riše samo original, 0 GL napak. Produkcija nespremenjena, stikalo 0. Matrika M14.3b je zaključena; naslednji M14.4 po širši matriki, 3+3 in ogledu lastnika. M16.7c po M14, M12 zadnji; Q90/Q92/Q407 ostajajo.

**M14.3b7 sprejet (18. 11., Q529–Q532):** [MPM dodatki in neznani renderer](meritve/2026-11-18-M14.3b7-mpm-renderer.md), vseh pet testov PASS na `e6c8610f…`, 34/34 preverb in 14 vrstic. NPC z MPM deli gre na celoten originalni izris; tuj renderer/model, Classic in 64×32 ostanejo bitno originalni, pravi MPM jar izoliran. En idle-500 par p95 −17,51 %, stikalo 0. Naslednji OptiFine/shader (Q500), nato M14.4 po širši matriki, 3+3 in ogledu lastnika. M16.7c po M14, M12 zadnji; Q90/Q92/Q407 ostajajo.

**M14.4a sprejet (18. 11., Q539–Q541):** [3+3 meritev](meritve/2026-11-18-M14.4a-3plus3.md),
vseh osem controller testov PASS na `6fd26ee4…`. Idle-500 p95 9,9147 → 8,0180 ms
(−19,13 %), razpona ločena; druge celice brez regresije p95. Stikalo je bilo ob
sprejemu meritev še 0. Uspešnih serij ne ponavljaj (Q90).

**M16.7c0 zaključeno (18. 11., Q542–Q544/D-108):** [pogodba](raziskave/M16.7c0-pogodba-mape-klona.md),
ker običajni M15 spawn prepiše skriptne kartice/jezik in rig. Samo raziskava, brez sprememb
merjenih vhodov ali novih testov. Naslednji M16.7c1 (diskovni adapter/ukazi), nato c2
(startup/reload/spawn, nujna regresija); celoten M16.7c še ni izveden.
M12 zadnji, M10.3 blokiran Q1. Q90/Q92/Q407 ostajajo.

**M14.4b sprejet (18. 11., Q545/D-109):** lastnik je naročil privzeti vklop optimizacij.
`RwNpcInstancing=1`, `RwLodStart=32`, `RwCombatEntryCap=64`.
M5.Z in skupna klientska preverba PASS. [Regresija in meje](meritve/2026-11-18-M14.4b-privzeti-rezimi.md).

**M16.7c1 sprejet (19. 11., Q546–Q550/D-108):** [diskovni adapter in ukazi](meritve/2026-11-19-M16.7c1-disk-ukazi.md).
Unit 910+51, build/package PASS na `471bc049…`; dedicated v4 na `be9add35…` potrdi
178 preverb z obema karticama Java/JS pri 0/1 in po restartu. Produkcija/JUnit med
odtisoma nespremenjena, Q90 brez ponavljanja. Naslednji **M16.7c2**: marker mape v
startup/reload/spawn/deploy, klient in nujna M15 regresija po pogodbi §4.
Celoten M16.7c še odprt; M12 zadnji, M10.3 blokiran Q1. Privzetki enaki.

**M16.7c2 sprejet (19. 11., Q554/D-108):** [živa urejevalna mapa](meritve/2026-11-19-M16.7c2-ziva-mapa.md).
Živi v2 na `5615bb49…` 222/222, dva klienta/restart in pet pregledanih PNG;
unit 917+51, build/package pokrivajo bajtno nespremenjene vhode (Q90).
Celoten M16.7c zaključen, privzetki enaki. Naslednji **M12.0 raziskava URL skinov**,
M10.3 blokiran Q1; Q90/Q92/Q407 ostajajo.

**M12.0 zaključeno (19. 11., Q555–Q558/D-110):**
[raziskava URL skinov](raziskave/M12.0-url-skini.md), samo dokumentacija na
nespremenjenem `5615bb49…`; brez novih testov ali meritev. Naslednji **M12.1
harness/baseline originala**, nato omejen loader z velikostnimi varovali od začetka,
cache, življenjski cikel, profil in končni zapakirani sprejem M12.6. Stikali
`RwSkinPipeline`/`RwSkinProfileCache` sta predlog, privzeto 0; sedanji privzetki
ostanejo. Celoten M12 odprt; M10.3 blokiran Q1, Q90/Q92/Q407 veljajo.

**M12.1 sprejet (21. 11., Q559–Q567):** [baseline originalne URL poti](meritve/2026-11-19-M12.1-url-baseline.md),
pet celotnih cold/warm parov (štiri v4 obremenitve in faults-v5), 3168 preverb,
10 world in 112 funkcionalnih PNG pregledanih. Build/package PASS; odtisa ostaneta
ločena z dokazom nespremenjenih poti po Q90. Original 500 niti/500 URL-jev,
brez timeouta/velikostnih varoval. Naslednji **M12.2**, omejen loader z varovali
pred decode po zamrznjenih začetnih mejah Q567. Celoten M12 odprt, privzetki enaki;
M10.3 blokiran Q1. Q90/Q92/Q407 veljajo.

**M12.2 sprejet (8. 12., Q568–Q582):**
[omejen URL loader](meritve/2026-11-21-M12.2-omejen-loader.md), končnih pet
controller testov PASS na `b3504e35…`: build/package, lifecycle-v3 38/38,
late-l2-l3-v1 14/14 in unique500-pair-v2 1009+1512. 4 delavci, HTTP/decode/upload
varovala, odpust rasterjev, reload/delete/disconnect, M16 in pozna L2/L3 obnova.
Aktualni loading p95 +2,69 % v enem paru kot podatek po Q92; brez trditve
pohitritve, `RwSkinPipeline=0`.

**M12.3 sprejet (8. 12., Q583–Q590):**
[diskovni cache](meritve/2026-12-08-M12.3-diskovni-cache.md), sedem controller
testov PASS na `4caa34c2…`: 998 JUnit, build/package, cache 139/139 (hladen,
topel restart + F3+T, neuporabna mapa), faults 164/164, lifecycle 73/73 in
500-URL par (p95 +2,67 %, podatek). `RwSkinDiskCacheMiB=256` velja samo pri
`RwSkinPipeline=1`. Sledi M12.4, nato M12.5/M12.6; celoten M12 odprt,
M10.3 blokiran Q1. Q90/Q92/Q407 veljajo; uspešnih nespremenjenih vhodov ne
ponavljamo.

**M12.4 sprejet (8. 12., Q591–Q594):**
[GPU/CPU življenjski cikel](meritve/2026-12-08-M12.4-upload-zivljenjski-cikel.md),
build/package/živi v2 PASS na `8b453af8…`: 345/345, štirje pravi cikli,
68 uploadov (največ 2/32 MiB na sličico), 64 zbranih image/raster referenc,
72 zadržanih ticketov, osem pregledanih PNG. Produkcijska varovala že v
M12.2/M12.3; nobenega novega privzetka ali cenovne trditve. Naslednji **M12.5
profilni cache**, nato M12.6 zapakiran Forge/OptiFine/BSL; celoten M12 odprt.
Uspešnih serij na nespremenjenih vhodih ne ponavljamo (Q90).

**M12.5 sprejet (8. 12., Q595–Q600):**
[profilni cache](meritve/2026-12-08-M12.5-profilni-cache.md) pod
`RwSkinProfileCache=0`: ključ id+ime+payload, ponovni poskus praznega rezultata
≤15 s tudi v pogledu. Unit 1003, build/package in živi v2 PASS na `c1331475…`:
30/30, vanilla kontrola, ponovni poskus po 15,003 s, štiri pregledane PNG; miss
51,8 µs kot podatek. Naslednji **M12.6** zapakiran Forge/OptiFine/BSL (končni
sprejem M12); M10.3 blokiran Q1.

**M12.6 sprejet, M12 zaključen (8. 12., Q601–Q609):**
[zapakiran sprejem](meritve/2026-12-08-M12.6-zapakiran-sprejem.md) na pravem Forge
klientu z zapakiranim jarom, brez/z OptiFine G5 in z BSL v7.1.04: 15 celic PASS,
zadnja `m126-bsl-profile-v3` na `c6372669…`. Neuspehi samo v harnessu; produkcija
in privzetki (`RwSkinPipeline=0`, `RwSkinProfileCache=0`) enaki. Odobren načrt nima
več izvedljivega paketa; M10.3 blokiran Q1, odloženi paketi samo na zahtevo lastnika.

**M4.14d sprejet (8. 12., Q611–Q612):** [potrditev](meritve/2026-12-08-M4.14d-potrditev.md)
na `c6372669…`: sledenje skupni poti iz P4 izpolni merila (FA5 G 1 ≤ 1, G DONE 100 ≤ 246,
obtičanja G 0) brez nove produkcijske spremembe.

**M4.14c sprejet (8. 12., Q621):** [cena 50/200](meritve/2026-12-08-M4.14c-cena-formacij.md),
vseh šest testov PASS na `847e41de…`. Sidrno iskanje uporablja omejene prave etape;
en idle/march par na velikost, march p95 1,3107/3,4079 ms. Cena celotnega pohoda je
podatek, ne optimizacijski gate; konstante §6 in privzetki isti.

**M4.13 sprejet (8. 12., Q622–Q630)** pred M4.11, ker je M4.11 pogojen z njim (D-038, Q622):
[mehko sledenje](meritve/2026-12-08-M4.13-mehko-sledenje.md) `RwPathFollowSoft` (privzeto 0),
sledenje 33,6 → 0,9 % ticka boja-500. Brez rezanja vogalov je prihod na odprti progi počasnejši,
zato je pogoj M4.11 izpolnjen (Q630). Naslednji **M4.11**, nato ostali paketi v zgornjem
vrstnem redu (Q610).

**M4.11.0 raziskava zaključena (8. 12., Q631–Q634/D-112):**
[popravljena premisa in pogodba](raziskave/M4.11.0-kopenske-diagonale.md).
Vanilla na ravnem `WALKABLE` brez kazni ne ponudi diagonal; metrika je v
`PathFinder`. M4.11 zato ostaja odprt: naslednji M4.11.1 izvede varne sosede,
√2/skladno hevristiko in enako izbiro iskalnika v AI ter sondi M2.7.
Malusi/domet/privzetki enaki, novo stikalo bo 0. Samo dokumentacija,
produkcijski/testni vhodi isti, novih zagonov ni. Nato M5.10 (Q610).

## Ocena

~29 paketov (okoli 12 S, 15 M, 2 L). Ob pravilih zgoraj: S ~1,5 h, M ~3–4 h, L ~8 h dela
upravljalnika, z dodatkom ~30 % za popravke: **okoli 90–120 ur**, to je ~5–7 dni neprekinjenega
dela ali ~1,5–2 tedna samo nočnega dela. Ocena je projekcija iz tempa M5 (21.–22. 10.), ne meritev.
