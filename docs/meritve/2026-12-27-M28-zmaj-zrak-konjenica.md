# M28 — ledeni zmaj, vojaki v zraku, konjenica, človeški sužnji (27. 12. 2026)

Pregled celotnega reworka: kaj je počasno, kaj se zatika, kaj je pokvarjeno, in nove vrste vojakov.
Uporaba: [UPORABNIKI.md](../UPORABNIKI.md). Orodja: `audit/m28-orodja`, `audit/m26-orodja/naselje.js` (`CLOVEK=1`).

## Kaj je novo

| Del | Kje | Kratko |
|---|---|---|
| Ledeni zmaj Mrazgaur | `rework/dragon` | lastno letenje (`Wings`), um (`DragonMind`), mraz in led (`Frost`), govor (`DragonTalk`) |
| Vojaki v zraku | `rework/air` | wingsuit, krila, jezdec na wyvernu; urejevalnik: AI → Movement → Air |
| Konjenica | `rework/mount` | konj nima več svoje volje; vajeti (`Reins`), iskanje poti za širino konja, straža nad zatiki (`RideWatch`) |
| Sužnji | `rework/slave/Life` | način »human« (dan, malica, pogovori, ogenj, postelja) ali »robot« |

Zmaj kot vodja: dokler ga ne vodi človek, prešteje obe vojski. Je močnejši → drži vrsto, udari prvi, potem juriš.
Je v manjšini → vojsko umakne za 36 blokov, medtem sam udarja iz zraka, potem juriš.

## Preizkusi

| Preizkus | Izid |
|---|---|
| Konjenica skozi vas: delež časa na mestu | 3,9–7,7 % (prej 21–59 %) |
| Konjenica po divjini / v pohodu | 4,9–8,3 % / 7,6–10 % (en tek 15 %), vseh 20 pride na konju |
| Šest pametnih NPC-jev, 190 blokov na konju | vsi prišli |
| Bitka ~700 NPC-jev z letalci in zmajem | 7,3 ms na tick |
| Zaselek, 20 sužnjev, robot | 27/27 stavb, 0 narobe, 0 odrov, ~16 min igre |
| Isti zaselek, 20 sužnjev, človek | 27/27 stavb, 0 narobe, ~42 min igre z eno nočjo |
| Zmaj + 24 vojakov proti 45 vitezom | vaba, udar, juriš; ob koncu opazovanja 21 proti 31 živih |
| Končni JAR v kopiji lastnikovega strežnika in klienta z vsemi modi | bitka 130 NPC-jev, vse vrste letalcev, konjenica, zmaj: 5,6 ms na tick, 160–1000 fps, brez izjem |

Testi enot in testi proti originalu so zeleni; paket: 1716 vnosov originala, spremenjenih samo pričakovanih 101.

## Najdene in odpravljene napake

- Truplo in strel iz puške sta imela isto omrežno številko (99): sesutje klienta. Strel je 96, zmaj 95.
- Bojujoča se NPC-ja sta drug drugega in svoj svet za vedno držala v pomnilniku (`FightWatch`); `Hooks` ob zaprtju sveta ni počistil svojih.
- Konj pod jezdecem je še vedno iskal svoje poti in bežal po svoje.
- Pametni NPC-ji: tarča v zraku, podvojena imena, osem jih je stalo na istem bloku.
- Vrsta posnetkov se je premešala, če je skripta sprožila novega v `animationEnd` (`RigPlayer`).
- Suženj, ki mu je sogovornik izginil, je obstal za vedno.
- `RigData.library` in iskanje teksture sta ob vsakem klicu na novo sestavljala nize.
- Zmaj: dih je na vodi izginil v globino (zdaj zamrzne gladino); števila sovražnikov, ki jih je videl s tal, iz zraka ni popravil, zato vabe ni bilo.

## Meje

- Zmaj vojsko vodi le, če je v njej (`/zmaj army <ime>`) in ima ta vsaj 6 mož. V pohod, ki ga je ukazal človek, se ne vmeša.
- Konjenica se na gozdnatem previsu še ustavi za 3–5 s, preden se sama reši.
- Wyverni potrebujejo `RwAnimCore=1` (pri lastniku je vklopljen).
- Mod DamageIndicators sesuje klient, če je vmesnik (F1) skrit že ob vstopu v svet. To ni naša napaka in je nismo popravljali.
