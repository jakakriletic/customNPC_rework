# QA ugotovitve: zemljevid in vojske (10. 12. 2026)

Preigrano v QA okolju (`docs/QA-OKOLJE.md`) kot igralec: zemljevid Xaero v načinu Armies, vojske
`rdeci`, `modri`, `rezerva` v gozdnatem hribovju. Most zemljevida `xaerofleetcommand` 0.1.14.

## Popravljeno

| # | Ugotovitev | Popravek |
| --- | --- | --- |
| 1 | Odprt zemljevid je ustavil enoigralsko igro: vojske so med ukazovanjem stale. | Coremod v mostu doda `GuiMap.doesGuiPauseGame=false`; taktična pavza je gumb **Pause [P]**. Ukaz med pavzo se izvede ob nadaljevanju. |
| 2 | Vse vojske iste barve, brez imen, brez seznama; odločanje »katera je katera« le s klikanjem. | Seznam vojsk (kartice: barva, ime, moži, stanje, formacija, drža), zastavice z imeni in števili, barva po imenu (`modri` modra, `rdeci` rdeča; slovenske in angleške besede barv), razcep `ime-2` ohrani barvo. |
| 3 | Cilj pohoda neviden, ukaz brez povratne informacije, surovi odgovori `RWARMY key=value` čez zaslon. | Črtkana animirana črta s temno podlago do cilja, utripajoč krog cilja, predogled ob kurzorju; kratka obvestila v besedah (»rdeci: marching to -89, 375«); statusne vrstice (`info`, `member`, `list`) se ne prikazujejo. |
| 4 | Vojsko je bilo mogoče ustvariti le z ukazom (in samo operater z NPC palico). | Na zemljevidu **+ New army** (ime, Enter), **Recruit** (vsi NPC-ji v 16 blokih), **Disband** (dvojni klik). V GUI-ju palice gumb **Create** (palica ali NPC palica zadošča). |
| 5 | NPC iz `/summon` se je po dodelitvi teleportiral v izhodišče sveta (0,0). | Svež NPC z domom v izhodišču dobi za dom mesto nastanka (`ArmyMarches.join`). |
| 6 | Pohod v formaciji čez gozdnat hrib takoj »Blocked«. | Vmesna točka stoji na tleh, ne na interpolirani višini; delna pot, ki opazno približa cilju, postane odsek; vmesni odsek je dosežen, ko je večina čete vodoravno ob mestu. |
| 7 | Formacija, ki v gozdu razpade, je obstala kot »Blocked«. | Kot enota v Total War: formacija razpade in isti ukaz nadaljuje kot free-for-all (`RWARMY loosen`); prispela 11/12. Kartica pokaže »Free for all«. |
| 8 | Kartica je v načinu free-for-all kazala »Legion«. | Prikaz uporablja način pohoda. |
| 9 | Zavihki zemljevida so prekrivali koordinate, plošča je segala čez ikone Xaero, namig čez rob. | Razporeditev popravljena. |
| 10 | Coremod je izklopil pavzo zemljevida v vseh instancah (tudi RLCraft): igralca bi med brskanjem napadli. | Pavze ni le v načinu Armies; World map in drugi načini pavzirajo kot prej (izmerjeno: +1 tik v 5 s proti +102). |
| 11 | Ni hitrega teka kot v Total War. | Drugi desni klik v 600 ms na isto mesto = tek (vsaj x2), obvestilo »Running«; namig v plošči. |
| 12 | GUI palice: vrstice `n=12 [command] d0 ...`, surovi `RWARMY ...`, lažni »No reply«, prazna vojska skrita, šiv sredi gumbov. | »modri 12 men at -233, 369«, odgovori v besedah (»rdeci: marching to -89, 375«), navodilo namesto »No reply«, nova vojska vidna, gumbi 396 px. |
| 13 | Plošča je bila do dna zaslona večinoma prazen temen pravokotnik; dvojni klik na kartico je centriral vojsko pod ploščo; zadnja vrstica namiga pretemna. | Plošča je visoka toliko, kolikor je vojsk; centriranje (dvojni klik, Space) postavi vojsko na sredino prostega dela; svetlejši namig. Klik na zastavico in namig ob njej preverjena. |
| 14 | Drža je zahtevala dva koraka (Passive, nato »Set stance«); gumb »Centre« ni obstajal. | Engage/Passive takoj spremeni pohodujoče izbrane vojske (preverjeno: kartica »Marching - Free for all · Passive«); na mestu »Set stance« je »Centre« (Space). |
| 15 | Pri oddaljenem pogledu so se imena bližnjih vojsk prekrivala v neberljivo kopico. | Imena se zložijo navpično s črto do zastavice (preverjeno pri 1,2x; test `nearbyNamePlatesStack`). |
| 16 | Pri oddaljenem pogledu (0,35x) so se zastavice bližnjih vojsk prekrivale; številk mož ni bilo mogoče prebrati. | Zastavice stojijo ena ob drugi; prava lega je pika s tanko črto do zastavice, klik zadene premaknjeno zastavico (preverjeno pri 0,35x; test `nearbyFlagsSideBySide`). |
| 17 | Kartica med pohodom ni povedala, koliko je še do cilja. | Kot v Total War: »66 m ~1:22« (preostanek in čas do prihoda po dosedanjem tempu) in vrstica napredka v barvi vojske na dnu kartice (preverjeno; test `distanceAndTimeToArrival`). |
| 18 | Strežnik je ukaz vojski, ki je prišel <500 ms za prejšnjim, tiho zavrgel, odjemalec pa je čakal le 400 ms: tek (drugi desni klik) in hitri ukazi več vojskam zapored so se izgubili brez sporočila (rezerva je obstala). | Strežniška meja 100 ms, odjemalec 120 ms; trije zaporedni ukazi trem vojskam se izvedejo (preverjeno z `!order`). |
| 19 | GUI palice: »Mode: freeforall« (žična beseda), privzeta drža »passive«, čeprav zemljevid privzeto napada, nejasen gumb »Aim / right-click«, ni namiga, da se vojske vodi na zemljevidu. | »Mode: Free for all«, »Stance: Engage« (kot zemljevid), »March: aim + click«, namig »On the world map (Armies tab) you command armies by clicking.«; odgovori »(free for all)«. Odprt zavihek je pritisnjen (onemogočen). |
| 20 | Zavihek Permissions: surovo »grants count=0« in »grant X by Y view=.. command=..«, naslov »checked: 0«, na seznamu igralcev je tudi igralec sam. | »Ana has no rights to your armies yet.« / »from Bor: view all armies, command rdeci, modri«; naslov »Rights of Ana (View: sees the army, Command: gives orders)«; število označenih na gumbu »Select armies (2)«; sebe ni na seznamu, sicer »No other players found …« (preverjeno; test `grantsReadAsWords`). |
| 21 | Boj se na zemljevidu ni videl: med bojem kartica »Marching«, brez izgub; uničena vojska je bila »Not loaded - last seen / far away« z zastavico »?«. Umirajoča telesa (20 tikov) je posnetek štel kot živo vojsko. | Kot v Total War: »Fighting (5 men)« v rdeči, prekrižana meča nad zastavico, moč »4/12 men« (padli zadnjih 5 min), med bojem brez ETA; ko pade zadnji naloženi član: »destroyed / All men fell«, temna prečrtana zastavica, brez drže (shranjeno s svetom, počisti se, ko se član spet pokaže). Posnetek šteje le žive člane. Scenarij `boj` (preverjeno; testa `fallenMembersAndDestroyedArmy`, `snapshotOfOlderServerHasNoBattleNumbers`). |
| 22 | Ko je glavnina na cilju, zadnji člani pa še prihajajo (free-for-all, ~20 s; en član tudi »blocked« do odpovedi), je kartica kazala »Marching 0 m ~0:00«, kot da je obstala. Ni zatik pohoda: `/rwarmy status` kaže arrived=5 moving=1. | Ko je glavnina manj kot 4 bloke od cilja, kartica napiše »Arriving - last men« brez metrov in časa (preverjeno z rezervo, 6 mož). Sporočilo Xaero spodaj desno (»waypoint feature requires … Minimap«) je le namig gumba waypointov pod pravim kurzorjem, ne napaka moda. |
| 23 | Lastnik (12. 12.): v »Free« vojaki dobesedno sledijo eni liniji (skupna pot, odmaknjena na pasove), se čakajo in hodijo po isti poti; želi, da vsak dobi svoj vektor do cilja. | `ArmyFreeMarch.OWN_WAY` (privzeto): vsak član sam išče pot v kosih ≤24 blokov naravnost proti **svojemu** mestu na cilju (poti se stekajo), brez skupne poti in brez čakanja na prvi kos. Obtičan član izmenično: sled tovariša, ki je prišel mimo, iskanje vstran, 4 koraki nazaj po svoji sledi; blizu svojega mesta (≤10 b) po 2 poskusih ostane, kjer stoji. Cilj kosa/mesta ni več krošnja (listje ni tla). QA bojišče, 12 mož, 90 b skozi gozd in čez hrib: tja 12/12 v 2:39, nazaj 12/12 v 2:46, nihče blocked; stara skupna pot ista proga: po 2:45 5/12, 3 blocked. Iskanj ~240 na pohod (12 mož). Stara pot ostane za `OWN_WAY=false`. |
| 24 | Bitka 2 × 200 (scenarij `bitka`): konjenica na konjih ni dobila ukaza (»move needs living ground members«); jezdeci so bili iz pohodov izločeni. | Jezdec na osedlanem konju, ki ga vodi, gre v pohod (`ArmyMarches.rides`); vojska z jezdeci gre samodejno free-for-all, oblika na cilju ostane. Bitka 2: rdeča konjenica 30 mož je napadla z boka in se bojevala. |
| 25 | V bitki so rdeče sekire (38) in lokostrelci (50) na cilju stali, medtem ko je boj tekel 20–30 blokov stran (CNPC vidi le svoj aggro, lokostrelci 24 < domet 28). | `ArmyEngage`: vojska na cilju z držo Engage vsako sekundo vsakemu prostemu članu da najbližjega sovražnega NPC do 32 blokov; Passive ne. Test `ArmyEngageTest`; v bitki 3 učinek ni bil jasno viden (sovražnik je bil že večinoma padel). |
| 26 | Zemljevid med bitko: 8 vojsk blizu skupaj, imena se zložijo v nečitljiv kup čez zastavice. | Ime se dvigne največ 2 vrsti; če prostora ni, ga ni (ime ostane na kartici in v namigu). Test `nearbyNamePlatesStack`. Delno: imena se še lahko prekrijejo z zastavicami drugih vojsk. |
| 27 | Bitka 3: konjenica je večinoma obtičala (rdeči 21/30, modri 27/30 blocked): 30 konj je bilo prizvanih na en blok, jahač je pot iskal za človeka (0,6) namesto za konja (1,4), sedi blok nad tlemi in zato nikoli ni bil »na tleh« ali na višini cilja (nikoli prispel, brez sledi). | Član na konju se v pohodu Free meri po konju: višina nog, stik s tlemi in pot, ki jo poišče navigator konja (njegova velikost in doseg). Scenarij konje postavi v mrežo 6 × 5. Bitka 4: razporeditev rdeča konjenica 30/30 prispela; v napadu rdeča 0 in modra 2 blocked, obe sta se bojevali. |
| 28 | Bitka 4: trupla modre pehote so ležala na kupu na pobočju in se po 20 s vračala (CNPC privzeto: SpawnCycle 0, RespawnTime 20, telo leži do oživitve na domu), zato bitka ni zares končala (zemljevid 44/80). | Scenarij `bitka` vojakom nastavi SpawnCycle 3: padli pade z vanilla animacijo in izgine. Bitka 5: modra pehota uničena in se ne vrne, zemljevid 17/80. CNPC privzetek za igralčeve NPC-je ostane. |

## Odprto (ni popravljeno)

- Med QA se je v igri dvakrat sam odprl inventar (vzrok neznan); pred snemanjem `!close`.
- Bitka je kratka (~60 s) in neuravnotežena: modra pehota na pobočju pade v celoti, rdeča jih ohrani 20–56.

- Vojske nimajo lastnih sovražnikov: Engage se bojuje le po sovražnosti frakcij CNPC (privzete frakcije se med
  seboj ne napadajo; NPC potrebuje tudi »Attack other factions«). Vojski istega lastnika se ne bojujeta.

- Pohod v gostem gozdu je počasen: formacija ~17 blokov/min, free-for-all ~110 blokov v ~6 min.
  Vodja poti pride hitro (~90 s), počasni so člani, ki se zataknejo v rečni strugi (y=62) in se po
  minutah rešijo; to je v uglašeni kodi M11.11, sprememba zahteva meritve kontrolerja.
- Dvojni desni klik ni preizkušen z agentom (orodje klikne z ~1 s zamikom); odločitev je pokrita s testom.
- Novi igralec vojsk ne vidi: `RwArmies` in `RwCommandStaff` sta privzeto 0 (Q92).
- Shift-klik in Ctrl-vlečenje na zemljevidu nista preizkušena z agentom (orodje ne drži tipke ob kliku
  LWJGL); koda je enaka kot pri izbiri zastavic.
- Neraziskana območja zemljevida so črna (lastnost Xaero; v QA svetu je raziskan le del).
- Scenarija `army-march-run.ps1` (pričakuje BLOCKED za zakopan cilj) in drugi kontrolerjevi testi
  pohoda niso bili ponovljeni po spremembah 6–7; teste enot vojsk in formacij (180) uspešno.
- Most v0.1.14 je nameščen v instance »CNPC Rework Vojske«, »Giga Advantura«, »RLCraft« (v0.1.13 v `.overnight/backup-2026-12-10-qa-most`). CNPC popravki (dom, pohod, GUI palice) so le v dev gradnji, ne v jarju instanc.
