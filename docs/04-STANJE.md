# 04 — Stanje projekta (živ dnevnik)

**To je edini dokument, ki ga nova seja prebere na začetku in ga vsaka seja na koncu posodobi.**
Če seja tega ne naredi, je naslednja seja slepa.

Od 2026-10-19 je datoteka **namerno kratka** (cilj ≤ ~25 KB), da jo nova seja prebere poceni.
Vse starejše je dobesedno v arhivu; po potrebi ga išči z `grep` (glej "Kje je kaj" na koncu in
`05-SEJA-PROTOKOL.md` §1 in §3). Tu ostanejo samo: stanje, milestoni, **zadnja 2 vnosa dnevnika**,
odprta vprašanja in odprti pojavi.

---

## Harryjev prevoz: javi zastoj, nalaga sam, vzame imenovana nosača (30. 12. 2026)

`Freight` po 20 s zastoja pri nalaganju, vkrcanju ali predaji gospodarju enkrat pove, kdo ali kaj ga drži. Pri skrinji delajo tisti, ki so tam, tudi Harry sam; po 20 s gre naprej brez nosačev, ki je niso dosegli. Orodje `freight` ima nov parameter `names`. Izdaja: 1259 testov uspešnih; preizkus v igri še ni narejen. JAR `47c4edb0…` nameščen 30. 12. ob 16:21 na klientu in strežniku, prejšnji v `.overnight/m56-kopija-20261230-162121`.

## Trenutno stanje

**30. 12. — Vsak registrski vnos na vsakem odjemalcu.** Jakoba je strežnik zavračal s »Fatally missing registry entries«, ker so bili vnosi vezani na nastavitve. Zdaj gredo vsi skozi `rework/core/Entries.here` (na odjemalcu vedno, na strežniku samo z nastavitvijo): zvoki `rwrig`, štiri bitja, recept generalske palice, bloki, piščalka in recepti sužnjev, gradbena palica. Izklopljena funkcija ostane izklopljena. `EntriesTest` primerja odjemalca z vsem ugasnjenim s strežnikom z vsem prižganim. Preneseno v AdvanturaMC kot CustomNPCs 1.0.10. JAR brez M4.11.1, 1250 testov, 0 padlih, SHA-256 `15f07aa87dd7…`; vsebuje tudi `da6ccdc0992e…` in ga nadomesti. **Nameščeno 30. 12. ob 14:23** na klientu in strežniku, prejšnji v `.overnight/m55-kopija-20261230-142331`.

**30. 12. — Vikingi: konec prepirov in rudarska koča v njihovem slogu.** Udarec med ljudmi iste frakcije okoli lika z dušo šteje samo, če eden drugega res napada (`RoleSmart.stray`); nov rudnik vasi s knjigo `vikings` dobi vikinško kočo (`Style.norse`). JAR brez M4.11.1, 1247 testov, 0 padlih, SHA-256 `da6ccdc0992e…`; vsebuje vse iz `c41663293f37…` in ga nadomesti. Zajet v `15f07aa87dd7…` (zgoraj).

**30. 12. — M54: Kaldbek, cesta s stolpi in karavanami, Bjarngrim z dolgim mečem.** Druga vikinška vas pod Sigurdom, trgovina s pravim blagom, prvak Skarnvika; samo skripte in podatki, v živo. [Zapis](meritve/m54-kaldbek-2026-12-30.md).

**30. 12. — Liki sledijo samo na ukaz.** »Pridi sem« je bil doslej za lika isto kot »sledi mi«; zdaj je `move come` (pride do tal pod igralcem in tam ostane), `follow` pa se odpre samo, če igralčeve zadnje besede to res pravijo ali je kliknil »Sledi mi« (`Tools.escort`). Izjema: po vkrcanju se na ladji še vedno drži gospodarja. Gorgon: zapestje ravno, krača se obrača v pesti (že v živo). JAR brez M4.11.1, Popravljeno tudi drsenje sede: kdor je začel jesti, ko ni trdno stal na tleh, je ostal v pozi sedenja in tako hodil (`Leisure.posed`; kdor se premakne, najprej vstane). SHA-256 `c41663293f37…`, vsebuje tudi popravek `CorpseModelPatch`; **nameščeno 30. 12. ob 01:45** na klientu in strežniku, prejšnji v `.overnight/m50-kopija-20261230-014500`.

**29. 12. — M52: Vitez Gorgon, nori vitez, ki vodi samo vojake.** [Zapis](meritve/m52-gorgon-2026-12-29.md). Novo polje lika `"labour": false`. JAR brez M4.11.1, vsebuje M50 in M51, SHA-256 `b4caf886e86e…`, 1245 testov, 0 padlih. **Nameščeno 29. 12. ob 23:10** na klientu in strežniku; prejšnji JAR v `.overnight/m50-kopija-20261229-231006`. Gorgon stoji na dvorišču gradu (745 106 268) od 23:13. Ta JAR je pomotoma povozil popravek `CorpseModelPatch` (e8fb943), nameščen dve minuti prej; **združen JAR `9e456676872a…` (1246 testov, 0 padlih, razlika samo ta razred)** je zajet v poznejših JAR-ih.

**29. 12. — M51: orožje v roki, umirjeni gibi, tiha zmaga, soulstone z novimi skini.** [Zapis](meritve/m51-orozja-gibi-soulstone-2026-12-29.md). JAR brez M4.11.1, vsebuje M50 (`91f3b0ed…`), SHA-256 `df8d7c2cfe47…`, polna gradnja uspešna. Popravljen še Command Staff: izbira s krogom se je na namenskem strežniku sesula (`AxisAlignedBB(Vec3d, Vec3d)` obstaja samo v odjemalcu). **Nameščeno 29. 12. ob 22:59** na klientu in strežniku; prejšnja JAR-a v `.overnight/duse-kopija-20261229-225926`. V AdvanturaMC je to 1.0.7. **Dopolnjeno ob 23:08:** Jakobov popravek sesutja ob zagonu (`CorpseModelPatch`, VerifyError v ModelBiped), polna gradnja uspešna, zagon in padli v klientu pregledani; nameščeno na obeh, SHA-256 `8f3e608763a4…`, prejšnja JAR-a v `.overnight/duse-kopija-20261229-230817`.

**30. 12. — Sužnji na 45 % (želja lastnika: raje več počasnih kot malo hitrih).** `RwSlavePace=45` v obeh `CustomNpcs.cfg` in v živo; JAR nespremenjen.

**29. 12. — Sužnji 30 % počasnejši (želja lastnika).** `RwSlavePace=70` v obeh `CustomNpcs.cfg` in v živo (`/rwlive pace 70`, brez ponovnega zagona). Hoja je pod 100 prej padala s korenom (pri 70 le za 16 %), zdaj sorazmerno (`Walker.legs`). Preizkusna kopija živega naselja: sredinski korak pri 70 je 0,74 koraka pri 100 (majhen vzorec). Nastavitev velja; popravek hoje je v JAR-ju M50, nameščen 29. 12. ob 22:59.

**29. 12. — M50: Norman vodi naselje pod gradom.** En nadzornik (`sole`) za skladišče, rudnik, polja, peč in mesto; lakota in peka kot možnost; odri samo tam, kjer so potrebni; popravljena zastoj sužnjev v vodi in štirikratna počasnost brez igralca v bližini (`novaperf`). [Zapis](meritve/m50-norman-naselje-2026-12-29.md). JAR brez M4.11.1, SHA-256 `d0bd8c5701f7…`, polna gradnja uspešna. **Nameščeno 29. 12. ob 22:59:** `91f3b0edd476…` (prerisano mesto ohrani stene, predogled izgine ob naročilu, počasnejša hoja sužnjev). **Nameščeno 29. 12. ob 19:06** na klientu in strežniku; JAR-a pred M50 v `.overnight/m50-kopija-20261229-181452`, svet pred gradnjo v `.overnight/m50-svet-cist`. Na kopiji je mesto dokončano; gradnja na živem strežniku teče; v odjemalcu še ni pogledano.

**29. 12. — Sužnji orjak ima svoje napade.** Klon v zavihku 12 udari s kijem ob tla (krog okoli njega odleti), zamahne v krogu in ranjen zarjovi (pod 60 % in pod 30 % zdravja), v vojski in brez nje; stati so isti. Model `orjak` je v mapi `customnpcs/rigs` na strežniku in klientu (vir `rig_src/orjak`, `tools/rig/models/build_orjak.py`, skripta `rig_src/examples/rigs/orjak`), JAR se ni spremenil. Izmerjeno: nasprotniki brez ščita odletijo do 5,7 bloka od njega, dvignjen ščit udarec ustavi. Prejšnji klon: `.overnight/orjak-namestitev-20261229`.

**29. 12. — M48: številke ±116 nad Vikingi (Damage Indicators).** Nadomestna entiteta modela je v odjemalcu dobila številko drugega NPC-ja; zdaj ima svojo. [Zapis](meritve/m48-indikator-stevilke-2026-12-29.md). JAR brez M4.11.1, SHA-256 `157891008c…`, od M47 se razlikuje samo v `EntityCustomNpc.class`; 1239 testov, 0 padlih. **Nameščeno 29. 12. ob 17:06** na klientu in strežniku; prejšnja JAR-a v `.overnight/m48-kopija-20261229-170607`. Ob 17:06 ga je nasledil JAR M47 `e9b1bc06…`, ki popravek vsebuje. V odjemalcu še ni pogledano.

**29. 12. — M49: vodenje NPC-jev v živo.** `/rwlive` in `tools/live`: ukaz poljubnim NPC-jem tekočega sveta (lov, pohod, napad, domov), odgovor takoj, nove sposobnosti brez ponovnega zagona. Zapis: `docs/meritve/m49-vodenje-v-zivo-2026-12-29.md`.

**29. 12. — M47: tabor Wolfgard in straža na stolpih.** General Halvdan z 8 možmi in 4 stražarji; opazijo igralca v survivalu in vojske, zatrobijo in odidejo nadenj, ob vojni gredo s Sigurdom. Popravljeno še: ženske držijo roke normalno po strelu lokostrelke. Zapis: `docs/meritve/m47-vikingi-2026-12-29.md`.

**29. 12. — M47 sprejet: Skarnvik, vikinška vas, ki se vodi sama.** Jarl Sigurd in štirje poveljniki (Astrid, Torsten, Gunnar, Ylva) vodijo 32 ljudi in 10 sužnjev: živina, polja, rudnik, gozd, gradnje; vas drži svoje chunke. Vikingi so lastnikovi nasprotniki in ne ubogajo nikogar; v survivalu napadejo, v creativu ga ne zaznajo. Nov modul `rework/village` (`RwVillage`, `/rwvillage`), `Estate` in `Husbandry` pri sužnjih. [Zapis](meritve/m47-vikingi-2026-12-29.md), orodja `audit/m47-orodja`, podatki `tools/clones/vikings`.
JAR brez M4.11.1, SHA-256 `8714c8d4…`, vsebuje M46; 1239 testov, 0 padlih. **Nameščeno 29. 12. ob 13:43** na klientu in strežniku; prejšnja JAR-a in `factions.dat` v `.overnight/vik-kopija-20261229-134303`. Vas se ustanovi ob prvem zagonu strežnika.

**29. 12. — M46 sprejet: sužnji gradijo samo iz surovin.** Les, kamen in zemlja plačajo vse, okrasje je zastonj, rude ne rabi nobena kocka. Pristanišče M45 je načrt za sužnje (`Pristanisce pod gradom.plan`) in `.schematic`; na preizkusnem strežniku so ga sužnji zgradili v celoti, 25 od 34.525 kock drugače, same rože: [zapis](meritve/m46-suznji-iz-surovin-2026-12-29.md).
JAR brez M4.11.1, SHA-256 `7b10bbaa…`, vsebuje M40.2; 1235 testov, 0 padlih. **Nameščeno 29. 12.** na klientu in strežniku; prejšnja JAR-a v `.overnight/m46-kopija-20261229-125159`.
Postavljeno mestece je na željo lastnika podrto (AI Builder posel 98 razveljavljen, 33 od 34.525 kock drugače kot prej, večinoma pesek); zgradijo ga sužnji iz načrta.

**29. 12. — M40.2: gospodarjevi sužnji se Normana bojijo.** Sužnji Davinci's Vessels so ga napadli, ko ga je gospodar udaril ali ko je imel za tarčo igralca ali sužnja; pobil je dva. Zdaj ga ne vzamejo za tarčo (`soul/Awe.java`), zbežijo pred njim, on pa ne udari ničesar, kar je gospodarjevo: [zapis](meritve/2026-12-28-M40-zgodba-in-kraji.md).
JAR brez M4.11.1, SHA-256 `687b81d5…`, vsebuje M44; 1233 testov, 0 padlih. **Nameščeno 29. 12.** na klientu in strežniku; prejšnja JAR-a v `.overnight/m402-kopija-20261229-000919`. Sesutje strežnika 28. 12. ob 23:49 je iz AdvanturaWeapons 1.1.0 (kosa v rokah sužnja, igralec brez povezave), popravek 1.1.1 je od 29. 12. ob 00:16 na klientu in strežniku (prej: `.overnight/orozje111-kopija-20261229-001653`) in v Jakobovem gitu.

**28. 12. — M44 sprejet: šest urokov v vsaki palici, Heart of Wizard, mana in stopnje.** Deset palic po šest urokov (60), od iveri do Svetovnega drevesa, Padajoče gore, Žadastega zmaja in Rogatega; škoda, učinek in mana rastejo z mestom uroka. V preživetju palica spi, dokler ne poješ Heart of Wizard; ta utripa na liku v inventarju, klik odpre knjigo, tam ga vzameš ven (stopnja ostane v njem). Stopnje 1–7 odklepajo uroke, izkušnje daje čaranje. Ustvarjalni način srca ne rabi; Elixir of Wizardry (samo ustvarjalni) dvigne stopnjo. Puščici levo in desno menjata urok, gor odpre knjigo. [Zapis](meritve/m44-uroki-in-srce-2026-12-28.md), orodja `audit/m44-orodja`.
JAR brez M4.11.1, SHA-256 `6ed4e5f9…`, vsebuje M40.1, M42 in M43. Nameščeno na oba cilja 28. 12. 2026 ob 23:33 z lastnikovo potrditvijo; prejšnji JAR (M43, `f6c7b387…`) je v `.overnight/m44-namestitev-20261228-233352`.

**28. 12. — M43 sprejet: vsak klik na mapi prime, brez lažne zmage pod letalci, truplo pade z višine.** Most 0.1.20 (samo odjemalec, protokol isti): v pravi igri pri 120 FPS desni klik 9/30 → 30/30, vlečenje 1/20 → 20/20, pravokotnik 3/20 → 20/20. Čuden zvok z lastnikovih posnetkov je bil krik množice ob zmagi, ki so jo vojaki razglasili, čeprav so sovražniki leteli nad njimi. [Zapis](meritve/m43-klik-zmaga-padec-2026-12-28.md).
JAR brez M4.11.1, SHA-256 `f6c7b387…`, vsebuje M40.1 in M42. **Nameščeno 28. 12. ob 23:33** na klientu in strežniku, z mostom 0.1.20 (`faf6faad…`); prejšnja JAR-a v `.overnight/m43-namestitev-20261228-233342`.

**28. 12. — M42 sprejet: Teptač in Mysterious Man.** Teptač ima ploščato macolo (drugo na njem je staro), nič več vrtenja, 19 od 25 udarcev gre ob tla; Mysterious Man strelja (tudi po tri krogle), vrti se največ enkrat na 12 s. Lastnik je nov videz telesa zavrnil: [zapis](meritve/m42-teptac-2026-12-28.md).
JAR brez M4.11.1, vsebuje M40.1 in M41. SHA-256 `85a11e33…`. Nameščeno na oba cilja (za M40.1) ob 23:33; prejšnje v `.overnight/m42-namestitev-20261228-233332`.

**28. 12. — M40.1: uradna pot do gradu.** Datoteka zgodbe ima `roads` (točke ceste); lik poslan drugam gre po cesti, kadar bi bilo čez teren bolj strmo, gor in dol. Prva je »Castle road«: tržnica, stopnišče, zahodni most, obzidje, visoka cesta, dvorana. Celotna gradnja brez padlega testa, preizkus na sveži kopiji otoka: [zapis](meritve/2026-12-28-M40-zgodba-in-kraji.md).
JAR brez M4.11.1, SHA-256 `45e19de1…`, vsebuje M41. **Nameščeno 28. 12. ob 23:33** na klientu in strežniku, cesta vpisana v strežnikovo zgodbo; prejšnja JAR-a in zgodba v `.overnight/m35-kopija-20261228-233325`. Zasuto stopnišče pri tržnici je lastnik dovolil odpreti: 33 blokov, prejšnji v `.overnight/stopnisce-prej`.

**28. 12. — M41 sprejet: čarobne palice.** Deset palic iz Varied Commodities ima vsaka svoj urok (korenine, skala, strela, pet mečev, sonce, mavrični žarek, zrcalni skok, ledeni cvet, lunin krog, kosa iz sence); en urok je ena mana. Elementarne palice so brez magije: dajal jim jo je mod Advantura Magic, ki je zdaj zanje ugasnjen, njegova datoteka je cela. 1223 testov, 0 padlih, paket preizkušen na namenskem strežniku in v kopiji klienta: [zapis](meritve/m41-carobne-palice-2026-12-28.md).
JAR brez M4.11.1, SHA-256 `d3daba80…`, vsebuje M40. Nameščeno na oba cilja 28. 12. 2026 ob 21:42 z lastnikovo potrditvijo; prejšnji JAR (M40, `81620c98…`) je v `.overnight/m41-namestitev-20261228-214254`.

**28. 12. — M40 sprejet: zgodba kraljestva, kraji, možje, ladje, hoja.** Skupna datoteka `customnpcs/realm/story.json`, ki jo lik dopolnjuje, ko mu gospodar pove novico (`soul/Realm.java`, orodji `story` in `place`); kraje pozna po imenu z natančno višino. Norman ne prikliče vojakov (`"calls": false`), vzame imenovane ali najbližje; »ladja« je tista na vodi; liki hodijo, šprint samo v boju ali za gospodarjem, ki teče. 1166 testov, preizkus v živo na kopiji otoka: [zapis](meritve/2026-12-28-M40-zgodba-in-kraji.md).
JAR brez M4.11.1, SHA-256 `81620c98…`. **Nameščeno 28. 12. ob 21:42** na klientu in strežniku skupaj z Normanovim opisom in zgodbo (od zdaj je resnica strežnikov `story.json`); prejšnja JAR-a v `.overnight/m35-kopija-20261228-214240`. Ob 21:43 dodana še AdvanturaCorpses 1.1.0 in AdvanturaWeapons 1.1.0.

**28. 12. — M39 sprejet: pametni lik dela z lastnimi rokami.** Novo orodje `work` (`smart/Chores.java`): seznam opravil v enem stavku (naberi, izdelaj, skrinje, koplji, gradi, sej, žanji, lovi, molzi, strizi, jahaj, spi, uporabi), poročilo za vsako; `look` pokaže skrinje, postelje, vodo, drevesa, posevke. Popravljeno: podarjeno je lik pobral nazaj; imena kot `oak_log`; prekinjeno opravilo ni več »narejeno«; po `quiet` molči; `/zmaj` cilja Mrazgaurja. Izpit z igralci brez zaslona (`audit/m39-orodja/vse.sh`, `del=2`): 1. del 15/16, edini »padec« je vprašanje brez samodejne presoje (odgovor pravilen); 2. del: vseh 8 nalog uspešnih, a ne vse v istem teku. 1215 testov, 0 padlih. V clientu s sliko ni preverjeno (ležanje v postelji, sedlo).
JAR brez M4.11.1, SHA-256 `67e3122a…`, vsebuje M38. **Nameščeno 28. 12. ob 13:55** na klientu in strežniku; prejšnja JAR-a v `.overnight/m35-kopija-20261228-135515`.

**28. 12. — M38 sprejet: miniguna ob boku, laserji kot v Pixel Gun 3D.** Automatic Peacemaker in Laser Minigun se držita za ročaja nizko ob boku (tudi NPC-ji in M134 v tretji osebi). Žarki Prototype, Anti-Hero in Laser Miniguna gredo skozi vse bloke (za prvim 65 % škode), visijo pol sekunde v polni svetlosti in izginejo. Novi zvoki.
JAR brez M4.11.1, SHA-256 `34af9838…`, vsebuje M36. **Nameščeno 28. 12. ob 13:23** na klientu in strežniku; prejšnja JAR-a v `.overnight/m37-namestitev-20261228-132326`. [Preizkusi in meje](meritve/m38-miniguni-in-laserji-2026-12-28.md).

**28. 12. — M36 sprejet: nove vojske, ščiti, rimski scutum.** Zavihki 3–8 predelani po vojskah (173 klonov v 5–8, 10, 12, 13, 19). Ščit visi v miru ob boku, pred sovražnikom se dvigne in ustavlja strele in udarce, pod puščicami gre nad glavo, težko orožje ga odbije (`RwShields`, privzeto 1).
Jezdec in konj gresta skupaj v soulstone, wingsuit lokostrelci streljajo med letom. JAR brez M4.11.1, SHA-256 `6199dc41…`, vsebuje M35. **Nameščeno 28. 12.** na klientu in strežniku, kloni na klientu; prejšnje stanje v `.overnight/m33-namestitev-*`. Popravek `/zmaj` (e0ddf74) pride z naslednjo izdajo. [Preizkusi in meje](meritve/m36-vojske-in-sciti-2026-12-28.md).

**28. 12. — M35 sprejet: okno pametnega lika.** Desni klik: celoten pogovor, pravi inventar (dano orodje zna uporabljati), takojšnji ukazi, spomin; mirnejša narava privzeto; lastna oprema se ne obrablja več, starim likom se enkrat vrne.
JAR brez M4.11.1, SHA-256 `bd0cd011…`, vsebuje M34. [Preizkusi in meje](meritve/m35-okno-lika-2026-12-28.md).

**28. 12. — M34 sprejet: razred vojaka določi lastnik, pike po vojskah, vlečenje vojske na mapi.** NPC wand → AI → Army... → **Class** (samodejno, mečevalec, ščit, dvoročno, sulica, pika, lok, zastava, lestev); isto `/rwarmy class` in tipka `K` v General Staffu.
Razred nikoli ne spremeni orožja ali opreme. Devet pik, ki jih vojska dobi po imenu (Elza ledene, Viljem železne, Sani lesene …), in vsako dolgo orožje iz modov kot pika. Na Xaero mapi (0.1.19) in v General Staffu zastavico primeš z levim gumbom in spustiš na cilju, kolesce obrača.
JAR brez M4.11.1, 1200 testov, SHA-256 `fee0c2dc…`; vsebuje tudi M31 in popravek mikrofona. **Nameščeno 28. 12. ob 03:03** na klientu in strežniku, z mostom 0.1.19 (`fc06d237…`); prejšnja JAR-a v `.overnight/razredi-kopija-20261228-030347`. [Zgradba, preizkusi in meje](meritve/m34-razredi-in-pike-2026-12-28.md).

**28. 12. — M31 sprejet: Norman vkrca vojake na ladjo, liki živijo svoj dan.** Na besedo spravi moške na krov ladje, ki jo krmari igralec, in jih izkrca (`smart/Ferry`, orodje `ship`); med vožnjo ostanejo na svojih mestih, tudi po ponovnem zagonu.
Liki se pogovarjajo med sabo, vojaki odgovarjajo s svojimi usti, vsak ima svoje navade, jedo, spijo in pozdravijo gospodarja, ko se vrne. Preizkušeno s kopijo pravega sveta in testnim igralcem brez zaslona (`/rwdiag player`, samo z `-Drework.diag.player=true`). SHA-256 `9c40f96c…` (s popravkom mikrofona po ponovnem priklopu slušalk). Namestitev čaka, da se ugasneta igra in strežnik. [Preizkusi in meje](meritve/m31-ziv-lik-in-ladja-2026-12-28.md).

**27. 12. — M30 sprejet: Norman in Črna armada.** `/soul stage` postavi tabor s 26 možmi, `/soul stage foes 15` upornike, `/soul stage clear` vse pospravi. Norman se v prostem času sprehaja, na besedo zbere četo,
jo postroji, napade in pripelje nazaj; odgovarja v angleščini s čustvi (Chatterbox Turbo, `customnpcs/voice/feelings`). 1190 testov, preizkušeno v pravi igri. SHA-256 `5c942421…`. 28. 12. popravljeno: pametni NPC se po zagonu ne podvoji več (obnova »iz zadnjega shranjevanja« samo še po sesutju), ob zamenjavi jezika značaj začne nov pogovor. [Zgradba, preizkusi in meje](meritve/m30-norman-2026-12-27.md).

**27. 12. — M29 sprejet: General Staff, vojsko vodiš iz zraka.** Desni klik s palico: orel vzleti, ti gledaš od zgoraj in z miško izbiraš čete, rišeš bojno vrsto (bela pika za vsakega moža),
izbereš eno od 11 formacij, napadeš, zadržiš ali umakneš. Meritev: [m29](meritve/m29-general-staff-2026-12-27.md). Nameščeno na klienta in strežnik 27. 12. (`efc26cf0…`), kopija starega v `.overnight/m29-namestitev-2026-12-27`.

**27. 12. — M28 sprejet: ledeni zmaj, vojaki v zraku, nova konjenica, človeški sužnji, pregled vsega.** Mrazgaur (`/zmaj new` ali klon **Ice Dragon Mrazgaur**) leti, bruha led, grabi ljudi in vodi svojo vojsko z zvijačo;
wingsuit, krila in jezdeci na wyvernih (5 novih klonov v zavihku 11). Konjenica stoji 4–8 % časa namesto 21–59 %. Sužnji so »human« ali »robot«. Med pregledom odpravljenih več napak, med njimi sesutje klienta ob strelu in uhajanje pomnilnika v boju.
JAR brez M4.11.1, SHA-256 `6541c4c6…`. **Nameščeno 27. 12. 2026 ob 18:45** na klientu in strežniku (oba SHA-256 `6541c4c6…`, 6 novih klonov v zavihku 11; prejšnja `6927a316…` in kloni v `.overnight/m28-namestitev-2026-12-27`).
[Zgradba, preizkusi, napake in meje](meritve/2026-12-27-M28-zmaj-zrak-konjenica.md).

**26. 12. — M27 sprejet: značaji z umom, general na besedo.** Vloga »Služi (značaj z AI)« ali `/soul new gregor`; vsak značaj je stalna seja Claude na lastnikovi naročnini, samo z orodji igre.
Na stavek (klepet ali tipka Y) naroči načrt, ki takoj stoji kot bled predogled, vpokliče sužnje, postavi skrinje, vodi delo do konca, zbira vojsko iz klonov, napada in postavlja straže. Stikalo `RwSoul` (1), `RwVoice` (2).
Govor teče na strežniku (`customnpcs/voice`): whisper.cpp na grafični kartici, približno 0,1 s na stavek, in Piper; preizkušen v igri z umetnim glasom, s človeškim še ne.
**27. 12.:** odprt mikrofon brez tipke (`RwVoiceOpen`, kratek pritisk na Y; pri lastniku vklopljen), pogovor se začne z imenom, značaj sam presodi, kdaj stavek ni zanj, na govor odgovori samo z glasom. JAR brez M4.11.1, SHA-256 `6927a316…`, na obeh ciljih; prejšnja (`b60f09b2…`) v `.overnight/m27-namestitev-2026-12-27c`.
[Zgradba, preizkusi in meje](meritve/2026-12-26-M27-um.md).

**26. 12. — M26 sprejet: vloga Slave, posadka, ki zgradi mesto.** 20 sužnjev si samih postavi rudnik s kočo, nabere material in po bledem predogledu zgradi celo vas, pristanišče ali utrdbo;
odre pospravijo. Preverjena vsaka celica: vas 0 od 13.180, pristanišče 0 od 16.642, utrdba 0 od 18.317, shranjena vas na drugem terenu 0 od 13.781 narobe. Piščalka, skrinja, oder, `/slave`, stikalo `RwSlaves` (1). Vrnjena je tudi palica gradbenika (`RwBuilderWand`), ki je prej ni bilo v gitu,
zato je izpadla iz zadnjih namestitev; stavbo lahko pusti sužnjem. Nameščeno na oba cilja, SHA-256 `9a3faa26…`; prejšnja JAR-a sta v `.overnight/m26-namestitev-2026-12-26`.
[Zgradba, preizkusi in meje](meritve/2026-12-26-M26-suznji.md), ponovljivo z `audit/m26-orodja`.

**26. 12. — Elzina vojska, druga predelava klonov (samo podatki, JAR enak).** 14 klonov v zavihku 11 klienta in strežnika: vloge, odpornosti, LOTR ledena pika brez
svojega modela, pripravljeni za `RwArmy` (nastavljen ni). Stari so v `.overnight/elza-kloni-2026-12-26` (`klient-11`, `streznik-11`). Nova proti stari 140 na 140: 99 : 0.
[Vloge, preizkus, meje](meritve/2026-12-26-elza-vojska-2.md).

**26. 12. — M23 sprejet: spopad kraljestev je cenejši.** Bitka 1.760 NPC-jev 35,8 → 27,9 ms na tick, zatik ob shranjevanju 157 → 109 ms, 30 % manj smeti, 71 milijonov primerjav brez neujemanja.
Iskanje poti pametnih na 8 nitih (nastavitev `npcbaritone.cfg`): ob ukazu 200 pametnim ni več zavrnjenih iskanj. Novo `/rwquiet`: izbrani meščani, ki jih nihče ne vidi, računajo petkrat redkeje.
Nameščeno 26. 12. na oba cilja, SHA-256 `907557cfb6d2b4be93afc58d3aef42463402c3f86e3c7df8c5a6d609fc4aeb78` (brez M4.11.1), prejšnja JAR-a v `.overnight/m23-namestitev-2026-12-26`; `npcbaritone.cfg` na obeh: 8 niti, vrsta 256. Testi 1147, 0 neuspešnih.
[Meritve in meje](meritve/2026-12-26-M23-spopad-kraljestev.md), ponovljivo z `audit/m23-orodja`. **Naslednje: M22.5**, nato M25 (AI-kraljestvo, prej potrdi lastnik).

**26. 12. — M22.3 sprejet: general pelje vojsko z ladjami v napad.** Vkrcanje (tudi konji), plovba ena ob drugi, izkrcanje na obalo in takoj boj; prazne ladje počakajo, `general home` pripelje preživele nazaj.
20 elitnih in 40 mož z dvema ladjama: 60 od 60 izkrcanih, zmaga 31 : 0, nihče čez krov, tick povprečno okoli 5 ms. Naš kavelj prime tudi plujočo ladjo. Testi 1096 v izdajnem drevesu, 0 neuspešnih.
**Popravek M24:** puške in ladijski mod sta vsak tick znova ovijala miško, klient se je po približno 7 minutah sesul (`StackOverflowError`); zdaj se ovijeta enkrat, preverjeno v klientu z vsemi modi.
Nameščeno 26. 12. na oba cilja (M22.3 in puške), SHA-256 `a497c8fbc3f8dfebd6e773d1a2dd85f97fc8b74f0f05ea75c394973f1b398b19` (brez M4.11.1), prejšnja JAR-a v `.overnight/m22-3-deploy-2026-12-26`.
[Zgradba, preizkusi in meje](meritve/2026-12-26-M22.3-ladje.md), ponovljivo z `audit/m22-orodja/ladje.js`.

**26. 12. — M24 sprejet: puške v Varied Commodities, za igralce in NPC-je.** 20 modernih in 9 iz moda Pixel Gun, enchant High Caliber I–V, merjenje, polnjenje, lastni zvoki.
Držo v prvi osebi presoja lastnik po slikah iz igre: blizu telesa, neraztegnjeno, brez nagiba; roka ima pravo dolžino. Preverjeno v kopiji njegovega klienta in na strežniku z vsemi modi.
Testi 1091 v izdajnem drevesu, 0 neuspešnih. Nameščeno 26. 12. na oba cilja, SHA-256 `9b0af39b6c867e4ff906139236bc3828307d57b9e6c7c6e9b53d09e95ad28267`
(brez M4.11.1 in brez nedokončanega M22.3), prejšnja JAR-a v `.overnight/m23-deploy-2026-12-26`. [Zgradba, preizkusi in meje](meritve/2026-12-26-M24-orozje.md).
Pri izdaji: `integrations/lotr-gear/build/libs/rework-lotr-gear.jar` je star (14. 12.) in brez popravka `ec686ef`; popravljeni je v `.overnight/m23-oprema`.

**25. 12. — M22.2 sprejet: general vodi 19 elitnih in 40 navadnih NPC-jev v napad.** `/smart <ekipa> general [ime]`: zbor, pohod v tabor, ogled branilcev in terena, pehota spredaj,
konjenica z boka, asasini od zadaj, znak z rogom, umik in nov poskus, namestnik ob smrti generala; `general army <vojska>` da pod poveljstvo obstoječo vojsko. 51 branilcev premaganih z 2 izgubama.
Testi 1085 v izdajnem drevesu, 0 neuspešnih. Nameščeno 26. 12. na oba cilja, SHA-256 `2a9a93f4c397dbd287f4f9249537aa60424d87289c9a1d1202a0f88b5669277d`
(brez M4.11.1), prejšnja JAR-a v `.overnight/m22-2-deploy-2026-12-26`. Ukazi z besedami so preverjeni z enotskimi testi, ne pa še v klepetu v igri.
[Zgradba, preizkusi in meje](meritve/2026-12-25-M22.2-general.md), ponovljivo z `audit/m22-orodja/general.js`.

**25. 12. — M22.0 in M22.1 sprejeta: 20 pametnih hkrati, NPC-ji na ladji in konjenica.** Na plujoči ladji stojijo na centimeter, hodijo, plezajo in se borijo (prej so zdrsnili proti krmi).
`/smart <ekipa> cavalry`: konj po klicu, pot za konja čez hribe, gozd in reko, naskok, streljanje s sedla, razjahanje pred hišo; divjega konja si ukrotijo sami.
Testi 1081 v izdajnem drevesu, 0 neuspešnih. Nameščeno 25. 12. na oba cilja, SHA-256 `43d1be7d848becb26873267abe1d5873a20ad48105da08e73454ee654379ac51`
(brez M4.11.1), prejšnja JAR-a v `.overnight/m22-1-deploy-2026-12-25`.
[Zgradba, meritev in meje](meritve/2026-12-25-M22.1-ladja-in-konjenica.md), ponovljivo z `audit/m22-orodja/preizkus.js`.

**25. 12. — M22.4 in M22.4b sprejeta: lasten grappling hook v Varied Commodities, za igralce in pametne NPC-je.** Vrv se ovija okrog vogalov: navijanje na zid in čez rob,
nihanje z zagonom, spust, vlek nasprotnika (tudi s konja), skok k težkemu. Štirje asasini gredo čez 12 blokov visok zid in po vrvi na dvorišče do tarče. Preverjeno v kopiji klienta
lastnika in na strežniku z vsemi modi; dva prava igralca na povezavi še ne. Testi 1080 + 51. Deset pametnih je v `n22` ubilo zmaja z eno samo različico kode (`keepInventory`).
Nameščeno 25. 12. na oba cilja, SHA-256 `a18dab402ffa82cea57aea206e27832588302904075d953e12eeacfdfc547219` (brez M4.11.1), prejšnja JAR-a v `.overnight/m22-deploy-2026-12-25`.
[Zgradba, preizkusi in meje](meritve/2026-12-25-M22.4-kavelj.md).

**25. 12. — M21 pametni NPC-ji sprejeti (`RwSmart`, nova vloga "Pametni NPC"; rabi NPC Baritone na strežniku).** Igrajo kot igralec: kopljejo, kujejo, gradijo, se borijo in
tečejo po igralčevih številkah, imajo značaj, cilj (premagaj Minecraft, atentat, napad z nabrano vojsko, naselbina), prijatelje in lastno četo; po želji govorijo prek Clauda.
Deset iz nič je v dveh svetovih ubilo zmaja (`keepInventory`, koda enkrat zamenjana med igro); brez `keepInventory` še ne. Testi 1078 v izdajnem drevesu, 0 neuspešnih.
Nameščeno 25. 12. na oba cilja, SHA-256 `fc75434f52a7a97019c4c22a502d7fd81b586d5825e3515a063b4fe0bcd0f868` (brez M4.11.1, s popravkom menija in LOTR), prejšnja JAR-a v `.overnight/m21-deploy-2026-12-25`.
[Zgradba, meritev in meje](meritve/2026-12-25-M21-pametni-NPC.md). Nadaljevanje M22: načrt v `03-FAZE.md`.

**25. 12. — M20 lestve, obleganje in težek teren sprejeti (`RwClimb=1`, `RwSiege=12`).** Vsi NPC-ji plezajo po lestvah brez padcev; enote z lestvami jih prislonijo na zid in vojska
naskoči; bitka gre skozi gozd, vas in čez most po skupnem polju razdalj. Kopija klienta lastnika, 300 proti 150: 72–77 FPS, 750 mož 45–49 FPS, strežnik drži 20 TPS. Testi 1083 + 51.
Nameščeno 25. 12. na oba cilja, SHA-256 `0280af0bbbe2fbb59050bf9a81c30d18443b619c937944c28c1914cde5bd11af` (brez M4.11.1), prejšnja JAR-a v `.overnight/m20-deploy-2026-12-25`.
Strežniška izdaja PirateMCA (`davincisvessels-…-server.jar`) tekstur ne nalaga znova; oba cilja jo že imata. [Zgradba, meritev in meje](meritve/2026-12-25-M20-lestve-in-obleganje.md).

**25. 12. — Popravek: sesutje v glavnem meniju in manjkajoč LOTR model.** Napaki iz dnevnika lastnikovega klienta ponovljeni v zapakiranem klientu in odpravljeni.
Nameščeno na oba cilja, SHA-256 `a4f68f0e4bed2cad11a62865018e01e447a1a596d8f44edbc8979cb5163572e7` (M20 s popravkom, brez M21 in M4.11.1), prejšnja JAR-a v
`.overnight/meni-lotr-deploy-2026-12-25`. Testi 1121. [Vzrok in preizkus](meritve/2026-12-25-popravek-meni-lotr.md).

**24. 12. — M19 bitka vojsk sprejeta (`RwBattle`, privzeto 1, samo za NPC-je v vojski).** Vojski se zaletita in borita kot srednjeveški: 69 gibov, dvoboji,
zaledje, boki, salve lokostrelcev, konjenica, ki podira pešce, bloki pikinirjev s spuščenimi pikami, prapori, rogovi, leteči kosi, padli možje in konji. Lastnik je
med delom izbral počasnejše zamahe, različen tempo in več prostora. 500 proti 500: 56–84 FPS (izvirni boj 107–118), tick 13–20 ms, jedro do 2,6 ms. Testi 1072 + 51.
V kopiji klienta lastnika z vsemi modi in opremo Epic Knights 38–53 FPS (pred `RwArmorModels` 4). Nameščeno 25. 12. na oba cilja, SHA-256
`e37009061cb64768f31d3c627edd6109a44e3e2bfa9fe35fa1dbb0c5c2f73df3` (brez M4.11.1), prejšnja JAR-a v `.overnight/m19-deploy-2026-12-25`. [Zgradba, meritev in meje](meritve/2026-12-24-M19-bitka-vojsk.md).

**24. 12. — M11.12 vsak vojak po svoji poti in nov zemljevid vojsk sprejet.** Vojska ne čaka in ne hodi v koloni: skupno polje razdalj do cilja, vsak član
ima svojo smer in svoje mesto, vojska se razdeli na več poti. Pravi gozd: 37/60 v 90 s → 60/60 v 50 s; 602 bloka: 0/60 → 60/60. Napadalni pohod, točke poti,
smer in širina fronte, konjenica. Zemljevid v0.1.17: poteg fronte s predogledom vsakega mesta, pike vojakov, obvestila. Preverjeno v pravem klientu v bitki
2 × 200 in v kopiji lastnikovega paketa z vsemi modi; nameščeno na oba cilja (`690aa575…63a5`, brez M4.11.1), most v0.1.17 v vseh mapah. [Meritev in meje](meritve/2026-12-24-M11.12-lastni-vektorji.md).

**24. 12. — M18 hitrejši tick strežnika sprejet (privzeto vklopljen).** Hoja po poti, gneča, podatki bitij in bloki okrog njih odgovorijo enako
kot original, le brez ponavljanja. Boj 1000 NPC-jev 13,75 → 7,90 ms, 500 mirujočih 2,10 → 1,92 ms (izmenično v istem zagonu). Živa preverba: 244 milijonov
primerjav, 0 razlik. Nova stikala `RwEntityTable`, `RwCrowdIndex`, `RwBlockReads`; ukaz `/rwfast`. Končni JAR preverjen v kopiji lastnikovega strežnika in klienta z vsemi modi (0 razlik), nameščen v obe mapi. [Meritev in meje](meritve/2026-12-24-M18-hitrejsi-tick.md).

**23. 12. — M17 skupni izris vseh NPC-jev sprejet (`RwNpcScene`, privzeto 1).** Originalna koda teče naprej, njeni klici GL
se zajamejo in cela vojska se nariše v nekaj klicih. V lastnikovem paketu modov 200 NPC-jev 100,7 → 253,4 FPS, z železno opremo
99 → 422, 500 NPC-jev 47,5 → 224,5; slika v šumu originala, tudi rigi, preobrazbe, sence, boj in začarana oprema. Kar zajem ne
zna, se nariše po starem. Testi 1011 + 51; nameščeno na oba cilja (`03799510…7713`, brez M4.11.1). [Meritev in meje](meritve/2026-12-22-M17-skupni-izris-NPC.md).

**22. 12. — Behemoth na novo.** Blokovski model v velikosti človeka, 2-krat povečan, mirne teksture z barvami
Mace Riderja, žareče oči in obroča. Vsi gibi na novo z obema rokama na hlodu; nov napad `log_slam` (krog 5,2 bloka)
proti obkolitvi. Preverjeno v pravem klientu (5/5, slike), testi 1011 + 51, na strežniku s produkcijskim JAR;
nameščeno na oba cilja (`f623e03a…4737`, brez M4.11.1). [Meritev](meritve/2026-12-12-behemoth.md).

**22. 12. — Siegius v4.** Mysterious Man in Mace Rider na novo po izvirnih risbah: modela, teksture, vse
animacije. Žareč kristal in oči, sledi zamahov, svetleča krogla z eksplozijo (pol škode sosedom, zid jo ustavi),
sunek s palico od blizu, nalet merjasca s 5–9 blokov, mlatilo se vrti brez preskoka. Novo v formatu rigov:
`render` in `spin`. Preverjeno v pravem klientu (10/10, slike) in na strežniku; nameščeno (`e73c56bd…`, brez nesprejetega M4.11.1). [Meritev](meritve/2026-12-13-siegius.md).

**14. 12. — Elzina vojska: škratje z rokami in nogami, statsi, ledeni jezdec.** LOTR kože škratov (64×64 z
brado spodaj) dobijo levo roko/nogo, brada ne leži več na prekrivni plasti. Tab 11: hitrost 3, HP 80–250,
melee 5–12, strelci 10–15 (po vojskah tabov 4/6). Winter Rider: Ice Uruk Battleaxe na novem
`customnpcs:mount` (ledeni skeleton konj z ledenim oklepom, `RwCloneHorse Type "skeleton"`). Pravilo: konj
klona umre z jezdecem. 994 + 51 PASS, `verify-package` PASS, kloni zapisani na strežnik; JAR `b2618944…`
čaka na ustavitev klienta in strežnika (samodejna namestitev). [Meritev](meritve/2026-12-14-elza-rider.md).
V igri ni preverjeno.

**13. 12. — Siegius v3.** Mysterious Man: senčen obraz s svetlečimi očmi, palica počez, ukrivljen ščit spredaj,
aura (delci), napad izstreli letečo modro kroglo (`MagicOrb`). Mace Rider: resen obraz, mlatilo ves čas kroži
nad glavo. [Meritev](meritve/2026-12-13-siegius.md).

**13. 12. — Siegius modeli v2 in `/noppes slay body`.** Mysterious Man je navaden Steve z 64×64 kožo in 3D
brado, klobukom, oklepom, plaščem in stolpnim ščitom; Mace Rider manjši barbar na novem merjascu, mlatilo v
miru visi. Ločljivost Minecrafta (1 teksel/piksel). `CmdSlay` patch: tip `body` odstrani trupla.
[Meritev](meritve/2026-12-13-siegius.md). Trupla v igri potrjena (lastnik).

**13. 12. — Mrtva trupla: Stats → Respawn → Dead body.** Lastnik je zavrnil `RwBodySeconds` (odstranjen).
Padli NPC z vklopljenim `RwDeadBody` pusti lahko entiteto `customnpcs:corpse` (brez AI, trkov, hitboxa;
strežnik samo preveri starost) z videzom NPC-ja; klient nariše nadomestnega NPC-ja, ki pade in obleži na
hrbtu, obrazu ali boku z naključnimi udi (poseg jedra v `ModelBiped.setRotationAngles`, oklep gre zraven;
rig = zadnja slika klipa death). `RwCorpseSeconds` 600, `RwCorpseMax` 300. Tab 11 kloni preklopljeni na
`RwDeadBody`. [Meritev](meritve/2026-12-13-trupla.md). 992 + 51 PASS, nameščeno (`ece2bf86…`). V igri ni preverjeno.

**13. 12. — LOTR oklepi, ščiti, ledeni komplet, pikinerji, Elzina vojska (tab 11).** LOTR gear: vseh
235 oklepov (zaščita/trajnost po LOTR) + 38 ščitov frakcij (LOTR ščiti so samo kozmetika na hrbtu,
zato novi `ItemShield` s TEISR) + ledeni komplet (Ice Uruk orožje, oklep, ščit; modro-črna barva po
lastniku, ne čisto modra; zmrzal upočasni). Nov vgrajen rig `pikeman` (pika pokonci → spusti → vbod).
Trupla: isti dan zamenjano z Respawn → Dead body (spodaj). `tools/clones/make_elza_army.py`
napiše 14 klonov za tab 11 (statistike po tabu 9, naključna koža ob spawnu). Podrobno:
[meritev](meritve/2026-12-13-lotr-orozje.md). 980 + 51 testov PASS, nameščeno (`4d29eedc…`), kloni v
novadvantura tab 11. V igri ni preverjeno.

**13. 12. — Special NPC models v urejevalniku modela.** Model → Entity ima gumb "Special NPC
models": seznam creature modelov in vgrajenih rigov (`RigModels.ids`) z lepimi imeni, predogled takoj,
shrani se prek `RwRigGuiModel` ob izhodu (ista pot kot Display → Rig model). LOTR: vseh 259 orožij in
streliv iz v36.15 + 2 ancient = 261 v katalogu (preverjeno po imenih). Nameščeno (`4c13da6d…`), razlika
do prejšnjega samo `GuiCreationEntities`; prejšnji v `.overnight/special-models-deploy-20261213-180052/`.
V igri ni preverjeno.

**13. 12. — Zavihki klonov 1–39 z opombami.** Kloner, izbirnik za spawner in mounter: levo
stolpec strani 1-9/10-19/20-29/30-39, pod številko zavihka lastnikova opomba (polje "Tab N note",
shranjeno samo v klientu `customnpcs/clone-tab-notes.json`, ločeno lokalno/po strežniku); shranjevanje
klona izbere zavihek 1–39 z `<`/`>`. `CloneWorkspace` sprejme 1–39. Zgrajeno v čistem worktreeju,
979 + 51 testov PASS, `verify-package` PASS, z Varied 21Nov19 in LOTR gear; glede na prejšnji JAR
se razlikuje samo 5 razredov + 3 novi. Nameščeno v Giga Advantura in novadvantura (`e4436719…`),
prejšnji v `.overnight/clonetabs-deploy-20261213-174139/`. V igri ni preverjeno.

**13. 12. — Behemoth popravljen.** Manjši (4,7 bloka, hitbox 2,3 × 4,7), `log_swing` z istim
časom zdaj konča v globokem počepu s hlodom ravno na tleh (preverjeno v generatorju: ±2 px),
novo lubje in koža, zvoki iz Siegiusa (`behemoth.whop` ob udarcu, `behemoth.die` ob smrti).
Gear LOD: `RwGearLodMode` privzeto 1 (oklep ostane; klient Start 32, Mode 1). 1028 testov PASS,
`verify-package` PASS. Nameščeno (`5aa5ec37…`), paket v obeh `customnpcs/creatures/behemoth`
zamenjan ročno; v igri ni preverjeno.
[Zapis](meritve/2026-12-12-behemoth.md).

**13. 12. — LOTR orožje v Rework JAR.** 261 orožij in streliva iz lokalnega LOTR 36.15 kot
`customnpcs:lotr/*` (`integrations/lotr-gear`, `bundle-lotr.ps1`), z metanjem, samostreli,
lokom, sijem vilinskih rezil in Sword of Command za najete NPC-je. Strežniški test PASS, vsi
modeli prisotni; klient v igri ni preverjen. Nameščeno (`2371eabf…`).
[Zapis](meritve/2026-12-13-lotr-orozje.md).

**13. 12. — M14.5 oboroženi NPC-ji: L1 za opremo.** Na idle-200 z železnim oklepom, mečem
in ščitom (`k-run -Oprema`) oprema stane 6,2 od 11,1 ms. Slikovno enaka kandidata (glavni
model v en klic, display list za predmete) sta bila brez koristi in zavrnjena. Po odločitvi
lastnika novo stikalo `RwGearLodStart`/`RwGearLodMode` (privzeto 0, spremeni videz): pri
16 blokih p50 5,14 ms (način 2) oz. 8,74 ms (način 1) namesto 11,96 ms. [Zapis](meritve/2026-12-13-M14.5-oborozeni-npc.md).

**13. 12. — Armade brez čakanja (želja lastnika).** Vse oblike gredo takoj kot
`freeforall`, oblika samo na cilju; zamudniki dobijo vrste zadaj, stoječi se ne
premaknejo. JUnit/build PASS, JAR `af749beb…` nameščen v Giga Advantura in
novadvantura. [Zapis](meritve/2026-12-13-armade-brez-cakanja.md).

**12. 12. — Behemoth iz Siegiusa.** Ločen vgrajen creature paket, 3D model po
pregledanem originalnem SWF in petih risbah zamaha, stalno pripet hlod in pečen
oprijem leve roke. 500 HP/50 damage, en območni udarec in camera shake.
Nova testa nalaganja ter Nashorn boja PASS; izvorni Logbreaker ohranjen.
Build/paket in dedicated zadetek PASS; končni JAR `3afcc320…` nameščen v Giga
Advantura in novadvantura z začetno migracijo 829 klonov in zunanjimi backupi.
[Dokaz in meje](meritve/2026-12-12-behemoth.md).

**8. 12. — M4.11.1 v delu (Q635), brez novih rezultatov.**
**21. 12.:** unit (1007 + 51), build in package PASS, commit na zahtevo lastnika; živi sprejem še manjka.
Stanje 8. 12.: izvedba diagonal pod stikalom 0 in JUnit pripravljena; naslednji so
controller unit/build/package, nato živi sprejem po pogodbi M4.11.0.
Paket ni sprejet, commit/push po dokazih. [Zapis](meritve/2026-12-08-M4.11.1-kopenske-diagonale.md).

**8. 12. — M4.11.0 raziskava zaključena (Q631–Q634/D-112).**
Lokalna bajtkoda potrdi: vanilla na ravnem `WALKABLE` brez kazni ne ponudi
diagonal; cena je v `PathFinder`. Popravljena pogodba: varni sosedi in metrika
skupaj, sonda/AI isti iskalnik, prioritete/domet/proračun ohranjeni.
Samo dokumentacija na nespremenjenem `d2511f2…`, brez novih testov ali meritev.
Naslednji **M4.11.1 izvedba in sprejem**; celoten M4.11 ostaja odprt.
[Raziskava in merila](raziskave/M4.11.0-kopenske-diagonale.md).

**8. 12. — M4.13 sprejet (Q622–Q630): mehkejše sledenje poti (S15).**
`RwPathFollowSoft` (privzeto 0, `/rwpath mehko`): kopenski NPC napreduje po 1.21.1
brez branja blokov, vrata/nevarnost se ne preskočijo. Unit (1019 JUnit), build,
package, M2.7 3+3 in boj-500 par PASS. Sledenje 33,6 % → 0,9 % ticka, MSPT p50/p95
6,03/7,60 → 4,19/5,77 ms (ena ponovitev, podatek). Na progi G pride skozi vrata 6/8
namesto 1/8; na odprti progi O prihod faze B +40/+60 tickov. Pogoj D-038 izpolnjen →
naslednji **M4.11** (Q630). [Dokaz](meritve/2026-12-08-M4.13-mehko-sledenje.md).

**8. 12. — M4.14c sprejet (Q613–Q621): cena formacij 50/200.**
Omejene prave etape odpravijo blokirajoče oddaljeno sidrno iskanje;
vseh šest controller testov PASS na `847e41de…` (1008 JUnit, build/package,
P4 regresija in oba para). March p95 1,3107/3,4079 ms; vsak član napreduje,
pri 200 tudi čakanje in 90 obtičanj. Cena celotnega pohoda je podatek,
konstante/privzetki enaki. Nato M4.13 pred M4.11 (Q622).
[Dokaz in meje](meritve/2026-12-08-M4.14c-cena-formacij.md).

**8. 12. — M4.14d sprejet (Q611–Q612): člani sledijo skupni poti enote.**
Produkcija nespremenjena; sledenje iz P4 (Q258–Q262) na `c6372669…` izpolni
merila poskusov 1/2: FA5 G 1 ≤ 1, G DONE 100–102 ≤ 246 (poskus 2: 288),
obtičanja G 0. `m414d-formacije-v1` padel samo na SHA configa zaradi enkratne
migracije novih privzetih ključev (Q611); v2 na isti kodi PASS. FA1/2 in premer
FA4 ostanejo NOTE (Q257). Naslednji **M4.14c**. [Dokaz](meritve/2026-12-08-M4.14d-potrditev.md).

**8. 12. — M12.6 zapakiran sprejem zaključen (Q601–Q609); celoten M12 zaključen.**
Pravi Forge 14.23.5.2860 z zapakiranim jarom, brez in z lastnikovim OptiFine G5
ter z BSL v7.1.04: 15 celic (URL faults 0/1, lifecycle/M16, pozna L2/L3, cache
z restartom/reloadom, profil 0/1) PASS, zadnja `m126-bsl-profile-v3` (62 OK) na
`c6372669…`; okoljski sidecarji in vse zahtevane PNG pregledani. Vsi neuspehi
(Q603, Q605–Q608) so bili v harnessu; produkcija in privzetki
(`RwSkinPipeline=0`, `RwSkinProfileCache=0`) enaki. Pri BSL ostane originalni
L2/L3 fallback (Q602). Odobren načrt nima več izvedljivega paketa; M10.3
blokiran Q1. [Dokaz in meje](meritve/2026-12-08-M12.6-zapakiran-sprejem.md).

**8. 12. — M12.4 GPU/CPU življenjski cikel sprejet (Q591–Q594).**
Controller build/package/živi v2 PASS na `8b453af8…`: 345/345, štirje pravi
reload/delete/disconnect/reconnect cikli, 68 GPU uploadov (max 2/32 MiB na
sličico), vseh 64 opazovanih CPU image/raster referenc zbranih ob zadržanih
ticketih in živi legacy parser kontroli; 0 GL napak. Vseh osem PNG pregledanih,
637 zaščitenih vhodov enakih. Produkcija/privzetki enaki, `RwSkinPipeline=0`.
Naslednji **M12.5 profilni cache**, nato M12.6 zapakiran Forge/OptiFine/BSL;
celoten M12 odprt, M10.3 blokiran Q1. [Dokaz in meje](meritve/2026-12-08-M12.4-upload-zivljenjski-cikel.md).

**8. 12. — M12.3 diskovni cache sprejet (Q583–Q590), `RwSkinPipeline=0`.**
`SkinDiskCache` na delavcih loaderja: SHA-256 URL datoteke, atomski zapis,
RFC 9111 svežina, ETag/304, no-store, stale ob 5xx, popravilo poškodb,
LRU 256 MiB (`RwSkinDiskCacheMiB`), F3+T revalidira. Vseh sedem testov PASS
na `4caa34c2…`: 998 JUnit, build/package, cache 139/139 (hladen, topel
restart + F3+T, neuporabna mapa), faults 164/164, lifecycle 73/73,
500-URL par 5065 preverb. Cena p95 +2,67 % kot podatek, brez trditve
pohitritve. Naslednji **M12.4** (CPU kopije/ponavljajoč cikel); celoten
M12 odprt, M10.3 blokiran Q1. [Zapis](meritve/2026-12-08-M12.3-diskovni-cache.md).

**8. 12. — M12.2 sprejet (Q568–Q582), `RwSkinPipeline=0`.**
Vseh pet končnih controller testov PASS na `b3504e35…`: build/package,
lifecycle-v3 (38/38), late-l2-l3-v1 (14/14) in unique500-pair-v2
(1009+1512). Omejen loader, HTTP konec, reload/delete/disconnect, M16
in pozna L2/L3 peka potrjeni; vseh osem novih PNG pregledanih.
Aktualni en par loading p95 9,1397 → 9,3860 ms (+2,69 %), samo podatek,
brez trditve pohitritve. Q90/Q92/Q407: brez nepotrebnih ponovitev, pri privzeto 0 cena ni
gate; controller edini zaganja. 369 Java (287 rework), 132 testnih datotek,
933+51 JUnit; package 737 razredov, 90 pričakovanih sprememb.
[Dokaz in meje](meritve/2026-11-21-M12.2-omejen-loader.md).

**21. 11. — M12.1 baseline sprejet (Q559–Q567).**
Build/package in štiri obremenitve v4 PASS na `fa0b81e4…`; faults-v5
cold/warm PASS na trenutnem `3614002d…`, 47/47 obakrat. Skupaj 3168 preverb,
10 world in 112 funkcionalnih PNG pregledanih. Original 500 niti/500 URL-jev,
brez timeouta/velikostnih varoval. Odtisa ostaneta ločena z dokazom istih
obremenitvenih/prevajalnih vhodov (Q90). Naslednji M12.2 po zamrznjenih mejah;
novi loader in celoten M12 še odprta, privzetki enaki. Controller edini zaganja,
nepovezano delo ohranjeno.
[Zamrznjena pogodba in meje](meritve/2026-11-19-M12.1-url-baseline.md).

**19. 11. — M12.0 raziskava zaključena (Q555–Q558/D-110).** Preverjen preostali
osnutek proti kodi/bajtkodi in primarnim virom; pogodba omejenega loaderja/cache-a,
reload/delete in pozne peke. Samo dokumentacija na nespremenjenem `5615bb49…`, brez
novih testov ali meritev. Naslednji M12.1 harness/baseline originalne URL poti;
izvedba M12 še odprta. [Raziskava in merila](raziskave/M12.0-url-skini.md).

**19. 11. — M16.7c2 sprejet (Q551–Q554/D-108).** Marker v startup/reload,
kopija združenega NBT pri spawn/deploy; kartice/jezik/rig ohranjeni, M15 nespremenjen.
Živi v2 na `5615bb49…` 222/222, dva klienta/restart, pet PNG pregledanih.
Unit 917+51, build/package na `b6d0c4ea…`; bajtna rekonstrukcija potrdi, da se je
spremenila samo sonda JS, zato brez ponovitve uspešnih vhodov (Q90).
Celoten M16.7c zaključen; naslednji M12.0 raziskava URL skinov.
[Dokaz in meje](meritve/2026-11-19-M16.7c2-ziva-mapa.md).

**19. 11. — M16.7c1 sprejet (Q550).** Diskovni adapter in ukazi unpack/pack:
korpus 89, 14 novih unit testov, unit/build/package PASS; dedicated v4 na
`be9add35…` opravi 178 preverb z obema karticama Java/JS pri 0/1 in po restartu.
Sledi c2 živa vključitev; celoten M16.7c še odprt.
[Dokaz in ločeni odtisi](meritve/2026-11-19-M16.7c1-disk-ukazi.md).

**19. 11. — Logbreaker po lastnikovi referenci.** Model prerisan v sključenega velikana
v železni maski z rešetko, s temnimi naramniki, povoji s sivo-modrimi pasovi, bledimi
pestmi in pravim okroglim hlodom (odrezana konca z letnicami, grče, veja). Hlod je
kost `log` na trupu: leži na desni rami, spredaj nižje, zadaj za glavo višje, desna roka
je ovita čezenj (komolec pod njim, pest na vrhu). Za `log_slam` ga z obema rokama dvigne;
kost `prop_log` v pesti se pokaže točno na mestu hloda na rami (preskok 0,04 bloka), zato
menjava ni vidna. Leva pest je v vsaki fazi na hlodu (iskalnik `reach` v `build_logbreaker.py`).
Kosti lahko imajo zdaj tudi osnovno rotacijo (`geobuild`, 5. element). Preverjeno v predogledu rig rendererja in z
validacijo UV. V živem klientu še ni bilo preverjeno.

**18. 11. — Logbreaker.** Ločen paket človeškega galskega bojevnika s hlodom na rami
in napadom `log_slam`. Ob udarcu `camera_shake` strese kamero z upadom do 16 blokov.
947 enotskih testov, build, paket in dedicated smoke PASS. Tarča je padla s 60 na 39,92 HP.
Meja učinka pokrita enotsko, kamera ni bila preverjena v živem klientu.
[Namestitev in ukazi](UPORABNIKI.md#creature-folders-m15-rwanimcore1).

**18. 11. — M14.4b sprejet (Q545/D-109).** Lastnik je naročil vklop optimizacij:
`RwNpcInstancing=1`, `RwLodStart=32`, `RwCombatEntryCap=64`. Izrecne vrednosti v obstoječih
configih veljajo še naprej. M5.Z obe matriki 5/5 in sled PASS. Klient: bližnji K22
500/500, oddaljeni 437 L2 + 63 modelov, brez GL napak. [Regresija in meje](meritve/2026-11-18-M14.4b-privzeti-rezimi.md).

**18. 11. — M16.7c0 pogodba zaključena (Q542–Q544, D-108).** M15 spawn izgubi
kartice/jezik in rig klona; določeni ločen marker mape, tipni adapter, točni izvlečki,
konflikti in no-clobber zapis. Samo raziskava, produkcija/testni vhodi in odtis
`6fd26ee4…` nespremenjeni; nobenega novega testa ali meritve. Naslednji c1 disk/ukazi,
nato c2 živa vključitev; funkcija M16.7c še ni izvedena.
[Pogodba in merila](raziskave/M16.7c0-pogodba-mape-klona.md).

**18. 11. — M14.4a sprejet (Q539–Q541).** Vseh osem controller testov (24 tekov)
PASS na trenutnem `6fd26ee4…`. Idle-500 p95 9,9147 → 8,0180 ms (−19,13 %),
razpona ločena; druge celice brez regresije p95. Produkcija nespremenjena,
takrat `RwNpcInstancing=0`. Uspešnih testov ne ponavljaj (Q90).
[Dokaz in meje](meritve/2026-11-18-M14.4a-3plus3.md).
**18. 11. — M14.3b7 sprejet (Q529–Q532).** Vseh pet controller testov PASS na
`e6c8610f…`: CNPC MPM deli, tuj renderer/model, Classic/64×32 bitno na originalnem
izrisu; pravi MPM jar izoliran, NPC ob igralcu s krili ostane batch. 34/34 preverb,
PNG pregledani. En idle-500 par p95 −17,51 %. Sledi OptiFine/shader; `RwNpcInstancing=0`.
[Dokaz in meje](meritve/2026-11-18-M14.3b7-mpm-renderer.md).
**18. 11. — M14.3b6 sprejet (Q526–Q528).** Vseh pet controller testov PASS na
`2c433b7c…`: URL guard `skinType=2`, 14/14 preverb, štiri bitne URL rezerve in
dve običajni batch obnovi, 24 pregledanih PNG. En idle-500 par p95 −16,82 %.
Sledi MPM/neznani renderer, nato OptiFine/shader; `RwNpcInstancing=0`.
[Dokaz in meje](meritve/2026-11-18-M14.3b6-url.md).
**18. 11. — M14.3b5 sprejet (Q524/D-107).** Vseh 11 zahtevanih controller testov
PASS na `bb8346fa…`: stara formula ponovi globinsko napako, popravljena prestane
146 regresijskih slik, 212 živih slik in 825 sond (max globina 0, RGB max2/255),
3377 svetovnih sličic brez napačne poti ali GL napak. 895+51 JUnit, build/package
in shader regresije PASS; en idle-500 par p95 10,1121 → 7,9463 ms (−21,42 %).
Pregledanih 16 živih PNG, 3 K22 in kontaktni listi scene/kontekstov; brez novega
zagona. Produkcija/testi nespremenjeni; poznejši Forge časovni komentar v
`splash.properties` je razložen v zapisu. `RwNpcInstancing=0`; naslednji URL v prenosu.
[Pogodba in rezultati](meritve/2026-11-18-M14.3b5-hoja-boj.md).

**18. 11. — M14.3b4 sprejet (Q511–Q512).** `m143b-fault-v1`, unit, build in package PASS
na `34a102f6…`: 20/20 preverb, 6 bitno enakih A/B/A2 vrstic ob napakah compile/link/draw,
brez ponavljanja gradnje, originalni izris in obnova po reloadu. Vseh 605 zaščitenih vhodov
je še enakih. Vbrizgane napake na enem GPU, brez nove cene; `RwNpcInstancing=0`.
Sledi dejanska hoja/boj in preostala matrika Q500; širša M14.3/vklop ostajata odprta.
[Dokaz in meje](meritve/2026-11-18-M14.3b4-napaka-programa.md).

**18. 11. — M14.3b3 sprejet (Q507–Q510).** `m143b-l2-v3`, unit, build in package PASS
na `6ef1a126…`: živi prehod L1/L2 pri `RwNpcInstancing` 0/1/0 brez dvojnega ali
manjkajočega NPC-ja (620/620 sličic, 35/35 preverb), globinska vidnost in šest PNG
potrjeni. Produkcija nespremenjena. Sledi napaka programa in preostala matrika Q500;
širša M14.3/vklop odprta. [Dokaz in meje](meritve/2026-11-18-M14.3b3-prehod-L2.md).

**18. 11. — M14.3b2 sprejet (Q504–Q506).** Vsi štirje controller testi PASS na
`f03e496c…`: 36/36 preverb, 16 A/B/A2 vrstic M16/GUI/izrisa peke, posebne poti
bitno enake in običajni RGB max 1/255 znotraj Q475. Pregledanih 49 PNG;
604 zaščiteni vhodi ostajajo enaki tudi po unit/build/package. Produkcija
nespremenjena; brez nove cene ali ponavljanja uspešnih testov Q90.
Sledi M14.3b3 živi prehod L2, nato preostala matrika; širša M14.3/vklop odprta,
`RwNpcInstancing=0`. [Dokaz in meje](meritve/2026-11-18-M14.3b2-konteksti.md).

**18. 11. — M14.3b1 sprejet (Q503).** Vseh pet zahtevanih controller testov PASS
na `928e7110…`: 54/54 preverb, 25 slikovnih vrstic celotnega living rendererja,
vidno ime in bitne special rezerve. En idle-500 par p95 10,0943 → 8,0247 ms
(−20,50 %), brez rezerv/GL napak; 532 cenovnih vhodov še enakih.
Sledi M14.3b2 (M16, GUI/peka), nato ostale meje Q500; širša M14.3b/vklop
ostajata odprta, `RwNpcInstancing=0`. Uspešnih testov ne ponavljaj (Q90).
[Dokaz in meje](meritve/2026-11-18-M14.3b-celoten-izris.md).

**18. 11. — M14.3a sprejet (Q499).** Popravljene tuje vezave VAO/programa znotraj
sličice in sprostitev mrež/programa ob reloadu/izhodu tudi pri stikalu 0.
Vseh pet controller testov PASS na `c9704453…`: 895 JUnit, 28/28 native preverb,
10/10 bitno enakih slikovnih vrstic; idle-500 p95 10,0773 → 8,1998 ms (−18,63 %)
v enem paru, brez fallbackov/GL napak. Sledi širša živa matrika M14.3b;
native GL ni OptiFine/shader dokaz. `RwNpcInstancing=0`, M14.4 ostaja odprt.
Uspešnih testov ne ponavljaj. [Zapis](meritve/2026-11-18-M14.3a-GL-meja.md).

**18. 11. — M14.2a sprejet pod stikalom 0 (Q495).** Vseh pet controller testov PASS
na `7ef49d0c…`: K22 200/200, RGB max1/255, 3 PNG pregledani; idle-500 par
p95 10,2679 → 8,0747 ms (−21,36 %), brez rezerv/GL napak. Native GL matrike
in en izris na NPC ostanejo; sledi M14.3 združljivost, `RwNpcInstancing=0`.
Celoten M14 in privzeti vklop še nista sprejeta; uspešnih serij ne ponavljamo (Q90).
[Zapis](meritve/2026-11-18-M14.2-en-izris.md).

**18. 11. — M16.7b sprejet (Q485, Q486).** `clone.json` v mapi bitja sprejme berljivi format.
`unit`, `build`, `package` in `m167-creature-readable-v2` (29 preverb) PASS na `cb6e5e27…`.
Naslednji M14.2 instancing pod `RwNpcInstancing=0`; M16.7c po M14.
[Zapis](meritve/2026-11-18-M16.7b-mapa-bitja.md).

**16. 11. — M14.1b zavrnjen (Q480–Q483).** Na `37b6b476…` PASS `unit`, `build`, `package`,
ponovni dokaz delov (bitno enako) in `m141b-vbo-cost-pair-v2`. Idle-500 p95 10,02 → 18,71 ms,
p50 8,70 → 16,91 ms pri enakem GC; cena je sama oddaja 11 VBO izrisov/NPC namesto `glCallList`.
Po M14.0 §5 kandidat odstranjen (koda v `5d598d5`), produkcija vrnjena na M14.1a. Naslednji M14.2 instancing.
[Zapis](meritve/2026-11-16-M14.1b-vbo.md).

**16. 11. — M14.1a sprejet (Q476–Q479).** `unit`, `build`, `package` in
`m141a-baseline-v1` PASS na `07b888c3…`. GPU baseline potrdi vseh 93 primerjav
posameznih delov modela z bitno enakima RGBA/depth in preverjenimi GL stanji;
vseh šest PNG pregledanih. Sledi M14.1b, omejen VBO.
[Dokaz in meje](meritve/2026-11-16-M14.1a-baseline.md).

**16. 11. — M14.0 raziskava zaključena (Q473–Q475, D-106).** Pregled trenutnega izrisa,
K10/K13/K14/K3 in M16 dokazov; načrt omejenega VBO pred instanciranjem, fallback od začetka.
Samo dokumentacija, produkcija/testni vhodi na `72ad0c90…`, brez novih zagonov.
Naslednji M14.1a: nevtralen prenos in baseline. [Raziskava](raziskave/M14.0-izris-bliznjih-npc.md).

**16. 11. — Odstranjena skupina Linked NPC se ne vrne (Q459).** Pri `RwLinkedGroups=1` `removeData` izbriše datoteko skupine in `.json_prev`; `q459-remove-v1` PASS. Naslednje: M16 (Q444). [Zapis](meritve/2026-11-16-Q459-linked-remove.md).

**16. 11. — `ArmyApi.members` brez umirajočih (Q458).** Filter `isEntityAlive()` namesto `!isDead`; `q458-edges-v1` PASS. Naslednje: Linked `removeData` (Q393), nato M16 (Q444). [Zapis](meritve/2026-11-16-Q458-armyapi-members.md).

**16. 11. — Q84 zid odpravljen (Q457).** Pri `RwFlyLineOfSight=1` + `RwPathResume=1` proga zid 6/6 v vseh fazah (komolec po `WAIT`); stikali ostaneta 0. Naslednje: `ArmyApi.members` (Q454). [Zapis](meritve/2026-11-16-Q84-zid-komolec.md).

**16. 11. — M10.4 heap sprejet (Q452).** Rast heapa v soaku je vanilla `CombatTracker` v neskončnem
boju; `RwCombatEntryCap` (privzeto 0) jo pri 64 ustavi. Naslednje: ostale omejitve §6 (Q453), nato M16.
[Zapis](meritve/2026-11-04-M10.4-heap.md).

**14. 11. — Odrivanje konjenice.** Prekrivajoči se konji z NPC-jezdeci se razmaknejo
tudi v mirovanju. [Zapis](meritve/2026-11-14-command-staff-varied.md).

**14. 11. — Premikanje konjenice s palico.** Pri ukazu za premik se pot in napredovanje
računata pri tleh pod konjem. Štirje konjeniki prečkajo stopnico in se ustavijo na ločenih
mestih. [Zapis](meritve/2026-11-14-command-staff-varied.md).

**14. 11. — Izbor Command Staff in Konjenik.** Krog med držanjem sledi terenu ali NPC-ju
pod merkom. Konjenik iz klona pride v sedlu, palica ga izbere in pošlje do cilja.
[Zapis](meritve/2026-11-14-command-staff-varied.md).

**14. 11. — Command Staff in Varied Commodities.** Ločena palica izbira talne NPC-je s krogom,
ureja njihove ukaze in jih pošlje na ločene položaje. Združeni JAR je izdelan za izdaji 21Nov19
in 31Mar23. [Zapis](meritve/2026-11-14-command-staff-varied.md).

**14. 11. — Army GUI in M15.** Global → Armies registrira vojsko brez ukaza.
M15 uporablja vgrajeno animacijsko jedro M16: mape bitij na strežniku, prenos modela,
teksture in klipov klientom ter izbira modela v Display. [Zapis](meritve/2026-11-14-armies-m15.md).

| | |
|---|---|
| Zadnja posodobitev | **2026-12-08** (seja 268) — M4.11.1 izvedba v delu, pripravljeni prvi controller testi. Nobenega novega rezultata, paket ni sprejet. [Zapis](meritve/2026-12-08-M4.11.1-kopenske-diagonale.md). |
| Trenutni milestone | **v2 gibanje za vojske (Q610).** M4.11.1 v delu po D-112; najprej unit/build/package, nato živa varnost, M2.7 3+3 in cena. M4.14d/c ter M4.13 sprejeti. |
| Naslednji paketi | **Q610:** **M4.11.1** izvedba/sprejem po pogodbi M4.11.0, nato M5.10, letenje (M4.8, M4.5, M4.6, M4.7), M9, M1.4/M1.7/M1.8, M3.10, M7.11, K1/K6–K9. M10.3 blokiran Q1. Q90/Q92/Q407 ostajajo; uspešnih nespremenjenih testov ne ponavljamo, pri novem stikalu 0 cena samo podatek, kratka dokumentacija. Obseg `10-OBSEG-V1.md`. |
| Baritone (M7, izven vrstnega reda) | **V4 sprejet 28. 9.** (M7.10c): z `crowdYield` 8/8 na obeh grlih (vanilla 1/8, 6/8) in odprtem, razpon 0; izbirno ozadje, privzeto izklopljeno (`RwNavBackend=0`). [meritev](meritve/2026-09-28-M7.10-cakanje-v-gneci.md) |
| Prevedljivih razredov | **376** datotek `.java` v `src/patch`, od tega **294** rework (prešteto brez gradnje). Build/package M4.13 PASS na `4985085…`, 1716 originalnih vnosov in 90 pričakovanih sprememb. |
| Testi | **968** patched + **51** original = **1019**; obstoječi controller unit PASS na `4985085…` (M4.13), **135** testnih datotek. M4.11.0 ne spreminja testov in ne zahteva ponovitve. |
| Odprti pojavi | nobenega blokirnega; Q84 odpravljen 16. 11. (Q457); P1 (ovržen 21. 9., ostane R-P1b) in P2 — glej razdelek spodaj |
| Blokade | Q1 je **trajna blokada do M10** (uporabnik nima dostopa do modpacka/sveta); Q8, Q10 in Q12 odprta; Q14 odločen (Q296); Q6/Q31 razrešeni v D-086. Specifična R9 forenzika odložena, ne blokirana |
| Omejitev orodij | Windows (DESKTOP-SN494C0), PowerShell, Gradle in JDK 8; **v avtonomni izmeni teste, build in Minecraft zaganja samo upravljalnik** (DIRECT OWNER INSTRUCTION). Seja ureja datoteke in zahteva test ID-je. Python ni nameščen (node je) |

Polna različica te tabele pred skrajšanjem (vključno s povzetki ~20 starejših sej v celici
"Zadnja posodobitev" in vrsticami Zagoni 23. 9., Ogrevanje, Šumni pas, Formacije):
[`arhiv/04-STANJE-tabele.md`](arhiv/04-STANJE-tabele.md) §1.

---

## Napredek po milestonih

| Milestone | Stanje | Opomba |
|---|---|---|
| M0 Temelj | **zaključeno** | M0.1–M0.7 narejeno (+ M0.2r obnova okolja); M0.8 zabeležen kot blokada z opisanim vplivom |
| M1 Integriteta podatkov | **zaključeno** | M1.1–M1.3, M1.5, M1.6 in M1.9 narejeni; M1.4/M1.7/M1.8 zavestno odloženi |
| M2 Diagnostika | **zaključeno 5. 10.** (razen M2.4r render, prestavljen v M5-K) | M2.1–M2.7 preverjeni v svetu; baseline M2.6 zelen 5. 10. — [baseline](meritve/baseline-2026-10-05.md) |
| M3 Jedro entitete | **zaključeno do M3.9, M3.8b GUI potrjen** | [M3.8b](meritve/2026-10-29-M3.8b-gui.md) 216/216, clone/restart in 18 PNG potrjeni; fizično gibanje igralca med dvema SOLID ostane nepokrito, celoten M3 izhodni kriterij ni potrjen. Q15 → D-028 |
| M4 Gibanje | **v2: M4.14d/c in M4.13 sprejeti; M4.11.0 zaključen** | [Raziskava diagonal](raziskave/M4.11.0-kopenske-diagonale.md): naslednji M4.11.1, varni sosedi in metrika skupaj pod stikalom 0. F1–F12 in celoten M4 izhod odprti. |
| M5 Performance | **zaključeno 22. 10. (D-055)** | M5-S: kapaciteta M5.8; M5-K: sprejem M5-K.2; M5-V: sprejem M5-V.8 in privzeti vklop V.8b; M5.Z: obe matriki in sled zeleni. [Regresija](meritve/2026-10-22-M5.Z-regresija.md); nepokrita release preverjanja ostanejo M10 |
| M6 Scripting | **v1 zaključen (M6.0–M6.12)** | [Player/world](meritve/2026-10-29-M6.11-player-world.md) m611 12/12, `IPlayer`/`IWorld` v API (Q191); [izbira jezika](meritve/2026-10-29-M6.12-izbira-jezika.md) 101 trditev (Q187); P5: Java v vseh skriptnih GUI-jih, `RwJavaClasspath=auto` (Q265); item/block/quest/dialog/faction API v2 |
| M7 Animacije | **jedro narejeno v ločenem modu** `customNPC_entities_mod` (v0.7.0, D-024) | [M7.0 raziskava](raziskave/M7.0-animacije-integracija.md) (D-095); [M7.V zagon](meritve/2026-10-29-M7.V-entities-zagon.md) 37/37 klipov (Q199); [M7.9 `Animators`](meritve/2026-10-29-M7.9-animator-api.md) (Q202); [M7.5 hooki](meritve/2026-10-29-M7.5-animacijski-hooki.md) (Q206); prvotni v1 zaključen; P7.0 raziskava (D-098); [P7a strežniški hooki](meritve/2026-11-01-P7a-dnevnik-animacij.md) sprejeti (Q281); [P7b `blendTo`](meritve/2026-11-01-P7b-blendto.md) sprejet (Q286); [P7c reload](meritve/2026-11-01-P7c-reload.md) sprejet (Q291) |
| ~~M8 CustomNPC+~~ | **izločeno** (D-023, 3. 10.) | [pregled in plan](08-PREGLED-IN-PLAN.md) |
| M9 Chatbot | ni začeto | analiza narejena, glej R8 |
| M10 Release | **M10.1c primerjalno, M10.5 rollback in M10.2 baseline sprejeti** (Q225/Q236/Q242) | [M10.2](meritve/2026-10-30-M10.2-baseline.md) 9/9 brez alarma p95; [M10.5](meritve/2026-10-30-M10.5-rollback.md) 58/58, obnova 42 datotek; IN3/IA3/IS3/IL5/IL6 delni, M10.1a/b brez sprejema, M10.1d kot [P2 zelen](meritve/2026-10-30-P2-klientska-matrika.md) (Q436); celoten release odprt. M10.4 soak v2 (Q240). [M10.6](meritve/2026-10-30-M10.6-dokumentacija.md) dokumentacija zaključena (Q244). [M10.7](meritve/2026-10-30-M10.7-changelog.md) changelog zaključen (Q246). Obseg v1 izčrpan; M10.3/IO4 blokirana (Q1) |
| M11 Poveljevanje prek zemljevida | **M11.11 sprejet** (`freeforall`) | 199/199 razmetanih skozi progo z grlom po restartu, zaprti član edini blokiran ([zapis](meritve/2026-11-11-M11.11-freeforall.md)); Xaero v0.1.10 nameščen. M11.5 sprejet po Q407. Celoten izhod M11 (200 skozi nenaložen svet in živa mapa) ostaja nepokrit. |
| M13 Povezani NPC-ji | **M13.0–M13.5 zaključeni pod stikali** (v2, Q433) | Lastna polja (`RwLinkedOwnFields`), kategorije/undo/proračun, GUI, seznam palice, kloner (`RwLinkedGroups`); obe stikali privzeto 0. [M13.5](meritve/2026-11-04-M13.5-sto.md): 100 z eno izbiro in sprememba do vseh. Izhod pokrit z ločenimi scenariji, ne z enim skupnim. |
| M16 Vgrajeno animacijsko jedro | **M16.7c zaključen** (Q554/D-108) | C1 disk/ukazi sprejet; [c2 živa mapa](meritve/2026-11-19-M16.7c2-ziva-mapa.md) 222/222, dva klienta/restart, pet PNG. Unit 917+51, build/package PASS; privzetki nespremenjeni. |
| M14 Izris bližnjih NPC-jev | **M14.4b sprejet** (Q545) | `RwNpcInstancing=1`. [3+3 dokaz](meritve/2026-11-18-M14.4a-3plus3.md): idle-500 p95 −19,13 %, ločena razpona, brez regresije p95 drugje. [Zaključna regresija](meritve/2026-11-18-M14.4b-privzeti-rezimi.md). |
| M12 URL skini | **M12.5 sprejet** (Q600/D-110) | [Profilni cache](meritve/2026-12-08-M12.5-profilni-cache.md) 30/30, payload ključ, ponovni poskus 15,003 s; prej loader, diskovni cache in GPU/CPU cikli. Stikala 0; naslednji M12.6, celoten M12 odprt. |

Polna tabela s podrobnimi opombami in tabeli **M1 po paketih** / **M2 po paketih**:
[`arhiv/04-STANJE-tabele.md`](arhiv/04-STANJE-tabele.md) §2–§3.

---

## Dnevnik sej

*V tej datoteki ostaneta samo zadnja 2 vnosa (novejši zgoraj). Starejši:
[`arhiv/04-STANJE-dnevnik.md`](arhiv/04-STANJE-dnevnik.md) (vnosi 266 → 1, novejši zgoraj).*

### 2026-12-08 (268) — M4.11.1: izvedba pripravljena za prve teste

**Paket:** M4.11.1 (Q635) · **Stanje:** v delu, ni sprejeto.
`RwPathDiagonal=0`: varni ravni sosedi in octile/√2 metrika, skupna
izbira iskalnika v AI/sondi, oba overload-a, invalidacija poti/cache-a
ob preklopu. JUnit nad pravim procesorjem in metrika pripravljena;
M2.7 parameter in en boj-500 cenovni par pripravljena. Nobenega novega
rezultata; controller najprej unit/build/package. Nato živa varnost 0/1/0,
M2.7 3+3 z mehko 1 in cena. Merila/privzetki enaki, nepovezano ohranjeno.
Commit/push po sprejemu. [Zapis](meritve/2026-12-08-M4.11.1-kopenske-diagonale.md).

### 2026-12-08 (267) — M4.11.0: raziskava kopenskih diagonal

**Paket:** M4.11.0 (Q631–Q634/D-112) · **Stanje:** raziskava zaključena.
Lokalni Forge viri in `javap` potrdijo, da vanilla na ravnem `WALKABLE`
brez kazni ne ponudi diagonal; metrika je v `PathFinder`. Sam popravek
cene 2 → √2 ne bi zadoščal. Pogodba določi varne sosede, skladno hevristiko,
pregled/ohranitev prioritet, skupno izbiro iskalnika v AI/sondi in merila
M2.7 z `mehko 1`. Pred/po isti SHA manifest 1697 merilnih vhodov; produkcija,
harnessi in okolje nespremenjeni, brez novih testov/meritev. Nepovezano ohranjeno.
Naslednji **M4.11.1 izvedba in sprejem**; celoten M4.11 še ni sprejet.
[Raziskava in merila](raziskave/M4.11.0-kopenske-diagonale.md).
