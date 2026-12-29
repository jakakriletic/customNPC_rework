# M46 — Sužnji gradijo samo iz surovin; mestece kot načrt (29. 12. 2026)

Zahteva lastnika: iz pristanišča (M45) naj bo schematic za nadaljnje delo, sužnji pa naj, kot v ladijskem modu, ne izdelujejo materiala: prinesejo surovino, ob postavljanju se spremeni v pravo kocko.

## Kako je narejeno

- `Price`: les plača les (deblo = 4 kocke), kamen vse zidano (kamen = 2 kocki), zemlja in pesek tla (1 = 2). Vrata, steklo, luči, železne palice, postelje, blago, skrinje in rastline so zastonj. Rude ne terja nobena kocka. Polna kocka kovine ali draguljev stane devet kamnov.
- `Store`: kamen in zemlja se nadomeščata ena za ena, kjer ni dreves, plača les kamen (tri za eno).
- Suženj drži v roki surovino; ob postavljanju se razleti nekaj drobcev surovine in ostane kocka z načrta.
- `Plan`: načrt hrani barvo postelje in zastave, rožo v loncu in glavo (skrinj in napisov ne). `.plan` z `Drawn`, naložen do 48 kock od svojega kraja, se postavi natanko tja.
- Kar je pod vodo, doseže suženj že od začetka dlje; prej je moral vsako tako kocko najprej zgrešiti.

## Preizkus

Namenski strežnik z vsemi modi lastnikovega serverja in njegovim ozemljem, kakršno je bilo pred mestecem; 14-kratna hitrost. Začelo je 10 sužnjev s praznima skrinjama, po dobri tretjini 30.

| | |
|---|---|
| deli načrta | 137 od 137 |
| kocke | 34.525, drugače 25: 22 rož in trave, 2 gobi, 1 skrinja, ki je stala na mestu drevesa |
| postelje prave barve | 26 od 26 |
| odri, ki so ostali | 0 |
| čas | 27 min, v pravi igri približno 6 ur |
| zunaj mesteca | grad nedotaknjen; drugi rudnik je zadel rov ladijske kolonije (3 kocke, nekaj bakel) |

Prej (stara cena, 20 sužnjev) so vsi čakali na kamen, čeprav je bilo v skrinjah 600 zemlje; mestece bi terjalo 25.000 kamnov, zdaj 12.500.
1235 testov, 0 padlih. Slika je iz mojega izrisa sveta, ne iz igre: ![mestece](m46-suznji-koncano.png)

## Meje

- V pravi igri (odjemalec) drobcev in surovine v roki še nisem gledal.
- Sužnji podrejo naravna drevesa do 72 kock okrog skrinj in si sami izberejo rudnik; kraj rudnika pokažeš s piščalko.

Orodja: `audit/m46-orodja` (`nacrt.py` naredi načrt iz generatorja M45, `shematika.py` izreže `.schematic` iz sveta, `pozeni.js` in `stanje.sh` vodita preizkus).
