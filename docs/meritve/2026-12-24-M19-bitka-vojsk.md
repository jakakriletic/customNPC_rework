# M19: bitka vojsk

**Sprejeto 24. 12. 2026, privzeto vklopljeno (`RwBattle=1`), velja samo za NPC-je v vojski (`RwArmies=1`).** Zahteva lastnika: vojski naj se
zaletita in bijeta kot v srednjeveški igri, živo, z zvokom, brez gneče in brez ravne črte. [Merila](../raziskave/M19.0-bitka-vojsk.md).

![Prej in zdaj: 500 proti 500](img/m19-prej-zdaj.jpg)

![Zapakirani mod z opremo Epic Knights](img/m19-paket.jpg)

## Kaj dela mož v bitki

- **Pešec** gre v boj s hojo, trotom in tekom šele na koncu. Vsak ima svoj tempo (0,85–1,14) in se utrudi. Bije se s svojim nasprotnikom:
  zamahi, sunki, blokade, udarec s ščitom, brca, padec in vstajanje. Na enega gredo največ trije. Kdor nima prostora, čaka za prvimi in stopi v vrzel.
- **Pikinir** (orožje z imenom `pike`/`sarissa`) stoji v bloku 2–4 vrst po 8–40 mož; pike spusti, ko je sovražnik bliže od 13 blokov. Meči obstanejo
  pred konicami ali gredo naokrog, konji se ustrašijo. Izpraznjeno mesto prve vrste zapolni mož za njim.
- **Lokostrelec** strelja v salvah čez glave, raje na lokostrelce, in se umika.
- **Jezdec** gre v galopu skozi, podira pešce, se vrne in lovi lokostrelce. Zamah začne toliko prej, kolikor prejaha do zadetka.
- Moč, zamik, doseg, oklep, zdravje, zvoki in skripte ostanejo iz nastavitev NPC-ja; škoda gre skozi originalni napad in originalne puščice.
- Za oko in uho: prapori v barvi frakcije, rogovi, bojni krik, trušč od daleč, leteči kosi oklepa, puščice v tleh, padli možje in konji (`rwCloneMount`).

## Zgradba

`rework/battle` je čista Java brez razredov igre (`Battle`, `Swarm`, `Block`, `Blocks`, `Moves` …), `Battles` jo priklopi na NPC-je, `BattleNet` pošlje
en bajt na moža ob spremembi. Klient (`battle/client`) iz bajta predvaja gib; pike, prapori, puščice in kosi se rišejo v skupnih klicih in niso bitja.
Gibi so v `assets/rwbattle/moves.animation.json` (nastanejo z `tools/anim/boj.mjs`), zvoki iz `tools/zvok/boj.mjs`.

## Preverjeno

- Pravi klient, 500 proti 500 (na stran 96 pikinirjev v treh blokih, 60 jezdecev, 120 lokostrelcev, 224 pešcev): posnetek 81 s z zvokom in slike iz vseh pogledov.
- Razmik do najbližjega (mediana): 1,56 bloka ob trku, 1,9–2,4 v boju; najbližjih 5 % ostane nad 0,96 (merilo ≥ 0,8).
- Testi 1072 + 51 zeleni, od tega 12 za jedro bitke: kdo se bori in kdo čaka, prostor, največ trije na enega, bloki pik, meči pred konicami, isto seme → ista bitka, čas.
- Isti prizor z `RwBattle=0` teče po originalnem boju.
- **Končni JAR z vsemi modi lastnika** (kopiji strežnika in klienta, orodja `audit/m19-orodja`): strežnik 60 proti 60 z jeklenimi pikami in meči Epic
  Knights 0,2–0,6 ms na tick, brez sumljivih vrstic v dnevniku. V klientu, 500 proti 500, klient pozna vseh 192 pik in 47 praporov. Ta preizkus je
  pokazal tri napake, ki jih razvojni klient ne more; vse so popravljene:
  - v JAR-u ni bilo `assets/rwbattle` (gibi in zvoki): pakiranje jih zdaj vključi in odpove, če manjka katerikoli vir;
  - Epic Knights za vsako čelado v vsaki sliki naredi nov model in njegovih seznamov OpenGL ne pobriše: 4 FPS, dokler ni zmanjkalo pomnilnika.
    NPC-ji si zdaj delijo en model na čelado (`RwArmorModels=1`), `BattlePose` pa premaknjenih modelov ne drži več v pomnilniku;
  - igralec v načinu spectator ni dobil sprememb videza NPC-jev (iskanje prejemnikov v izvirnem modu gledalce izpusti), zato ni videl pik in praporov.

## Hitrost (Ryzen 5 5600X, RTX 3080, razvojni klient z vgrajenim strežnikom, 500 proti 500)

Isti prizor in pogledi po 10 s, brez snemanja; v istem času je tekel še tuj testni strežnik s klientom.

| pogled | FPS izvirni boj | FPS bitka | tick izvirni | tick bitka |
|---|---:|---:|---:|---:|
| pregled ob trku | 106,8 | **71,1** | 26,2 ms | **20,0 ms** |
| sredi gneče | 117,5 | **56,1** | 10,5 ms | **17,1 ms** |
| iz zraka | 117,8 | **84,4** | 8,1 ms | **13,1 ms** |

Jedro samo porabi do 2,6 ms na tick. Razlika v FPS je cena živih udov: prej je bila večina mož v daljavi mirna sličica, zdaj se do 128 blokov
vsi gibljejo (`RwBattleModels`; nižja vrednost vrne FPS). Bitka tudi drži več mož hkrati v boju, zato je tick po trku višji.

V kopiji klienta lastnika (vsi modi, oprema Epic Knights, končni JAR pred popravkom za gledalce, zato brez dolgih pik; obremenjen računalnik):

| pogled | FPS izvirni boj | FPS bitka | tick izvirni | tick bitka |
|---|---:|---:|---:|---:|
| pregled ob trku | 29,4 | **45,8** | 73,8 ms | **20,8 ms** |
| sredi gneče | 31,3 | **38,5** | 23,9 ms | **17,8 ms** |
| iz zraka | 69,5 | **53,3** | 16,3 ms | **19,2 ms** |

## Popravljeno zraven

- NPC-ji v daljavi so po spremembi imena ali videza postali Steve-i: skriti podatki so se ob vsaki osvežitvi prebrali na novo. Zdaj videz ostane, dokler se ne spremeni.
- Padec na 1 FPS pri 500 proti 500: polovica je bila napaka QA kamere, druga polovica izdelava daljnih sličic; te imajo zdaj omejen čas na sliko.

## Meje

- Preverjeno na ravnem. Jedro upošteva višino in ne stopi v prepad ali zid, gozd, zidove in ozke prehode je uredil [M20](2026-12-25-M20-lestve-in-obleganje.md).
- Leteči in plavajoči NPC-ji, spremljevalci in NPC-ji z odzivom, ki ni boj, se borijo po starem.
- Pika se riše po materialu iz imena predmeta; lastna tekstura predmeta se v bitki ne vidi.
- Bitke z več kot 1000 možmi niso izmerjene v klientu; simulator prenese 500 proti 500 v 0,7 ms na tick.
- Padlih je največ `RwCorpseMax` (300); pri večji bitki najstarejši izginejo.

## Ponovitev

`node tools/qa/spopad.mjs 500 70 dolgo 1 96`, nato `./qa-igra.ps1 -Scenarij spopad -Stikala 'RwAnimCore=1,RwBattle=1'`; zvok doda
`node tools/zvok/zmesaj.mjs dev/run-qa/qa/video spopad dev/src/patch/resources`. Meritev: način `meri` namesto `dolgo`.
