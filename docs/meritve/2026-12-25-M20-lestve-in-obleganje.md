# M20: lestve, obleganje in težek teren

**Sprejeto 25. 12. 2026, privzeto vklopljeno (`RwClimb=1`, `RwSiege=12`).** Zahteva lastnika: bitke naj bodo hitre in dobre tudi na težkem terenu, NPC-ji
naj zares dobro plezajo po lestvah, v vojskah pa naj bodo enote, ki lestve postavijo, da drugi po njih naskočijo zid.

![Naskok: 300 proti 150, 12 lestev](img/m20-obleganje.jpg)

![Gozd in vas](img/m20-teren.jpg)

## Kaj dela

- **Plezanje (vsi NPC-ji).** Gor, dol, s strani in skozi leseno loputo, z roko nad roko in orožjem na hrbtu. Na lestvi jih je več hkrati, drug za drugim.
  Isti krmilnik (`rework/climb`) dela na navadni poti, pri sledenju, na pohodu in v bitki.
- **Enota z lestvijo.** NPC v vojski, ki ima za orožje lestev. Ko zid zapre pot do cilja ali sovražnika, vojska sama izbere mesta (zid 3–12 blokov, vrzeli med
  zobci, vsaj 4 bloke narazen), nosilec lestev prisloni v dveh sekundah in se potem bori. Če pade, jo pobere naslednji.
- **Branilci** se zberejo ob lestvah, zbijajo plezalce in lestve prevračajo; napadalci jih dvignejo znova. Blokov v svetu nihče ne spremeni.
- **Težek teren.** Vsaka stran ima eno skupno polje razdalj do sovražnikov: okrog dreves in hiš, skozi vrata, čez most, po stopnicah in lestvah.
  Na odprtem polju se ne računa nič.

## Preverjeno

- Testi 1083 + 51 zeleni; novi so za teren, izbiro mest za lestve, vrstni red na lestvi in primerjavo podatkov predmetov.
- Plezanje, 7 mož na stolpih, stenah in loputah: padcev 0, na lahkem strežniku in v pravem klientu (prve različice 7–17).
- Pravi klient z vsemi modi lastnika in opremo Epic Knights: oblega 300 proti 150 (film 57 s z zvokom), gozd 100 proti 100, vas 80 proti 80, most 80 proti 80.
- Končni JAR na kopiji lastnikovega strežnika z vsemi modi: 80 proti 30 na gradu brez vrat, 8 lestev, nato 160 proti 90; bitka 0,5–1,8 ms na tick, dnevnik brez napak.

## Hitrost (Ryzen 5 5600X, RTX 3080, kopija klienta lastnika z vgrajenim strežnikom, 300 proti 150, 12 lestev)

| pogled | FPS prej | FPS zdaj | tick prej | tick zdaj |
|---|---:|---:|---:|---:|
| pregled naskoka | 37,0 | **71,8** | 21,4 ms | **12,4 ms** |
| pod obzidjem | 23,1 | **76,9** | 32,9 ms | **8,6 ms** |

500 proti 250 (750 mož): 32,5 / 33,5 → **49,0 / 45,5 FPS**, tick 26,9 / 21,8 → **18,5 / 16,5 ms** (prva izmed teh meritev je že imela večino pohitritev). Gozd 75–153 in vas 62–145 FPS.

Zraven so na istem računalniku tekli tuji strežniki in preizkusi, z različno obremenitvijo ob vsakem zagonu, zato je del razlike lahko tudi od tega; posameznih pohitritev nisem meril ločeno. Jedro bitke porabi 1,5–2,0 ms pri 450 in 2,8–4,3 ms pri 750 možeh na tick.

Kaj je prineslo razliko:

- Armourer's Workshop je ob vsakem izrisanem NPC-ju iskal razred, ki ga ni. Pri različici 0.51.0 se ta prazen klic odklopi, NPC-ji brez njegove opreme pa plast preskočijo.
- Primerjava podatkov modov na predmetih ne piše več NBT-ja (`ItemCaps`, pod `RwEntityTable`; 197.141 primerjav z originalom, 0 razlik).
- Možje, ki jih vodi skupno polje, ne iščejo še vsak svoje poti (iskanje poti 14 → 6 % ticka).
- Leteči kosi in kaplje, ki so daleč ali obrnjeni stran, se ne rišejo.

Zavrnjeno: krajši seznam kosov sveta pri iskanju bitij za izris. Izid je bil enak, prihranka pa ni bilo (8,4 proti 8,4 ms procesorja na sličico).

## Kaj je pokazal preizkus s 750 možmi

- Branilci so prevrnili skoraj vse lestve hkrati (3 od 12 so stale) in vojska je samo stala pod zidom. Zdaj leži največ četrtina, lestev z možmi pa je težja.
- Kdor je šel po poti čez pravkar prevrnjeno lestev, je zlezel v zid in tam obtičal. Zdaj počaka na novo pot.
- Naslednji se prime prej in čez ramena drugih: 160 proti 90, isti čas, 51 → 116 vzponov. Zadaj v množici se možje ne rinejo več.

## Popravljeno zraven

- Puščice, zapičene v podrt blok, so obvisele v zraku.

## Meje

- NPC-ji plezajo po lestvah in leseni loputi nad njimi, po trti ne. Jezdeci ne plezajo.
- Lestve se prislonijo na zidove, visoke 3–12 blokov, s trdnimi tlemi ob vznožju. Jarek z vodo ob zidu ni preizkušen.
- Kogar branilci zbijejo z lestve, pade in dobi škodo kot vsak drug.
- Preverjeno na umetnih svetovih v kopijah klienta in strežnika, ne v lastnikovem svetu in ne z več igralci hkrati.

## Ponovitev

`node tools/qa/obleganje.mjs 300 150 12 meri` (ali `film`), `node tools/qa/teren.mjs gozd 100 slike`, `node tools/qa/plezanje.mjs`; datoteko skopiraj v
`<klient>/qa/ukazi.txt`. Strežnik: `node audit/m20-orodja/streznik.js`, samo plezanje: `node audit/m20-orodja/plezalci.js 45`.
