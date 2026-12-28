# M31 — vkrcanje na ladjo in živi liki (28. 12. 2026)

**Kaj:** `smart/Ferry` in orodje `ship` (vkrcanje/izkrcanje na ladji, ki jo krmari igralec), `soul/Gossip` (liki se slišijo in si odgovarjajo, `man_says` = vojak spregovori), `smart/Leisure` (klepet, ogled zidov, hrana, počitek, spanje, streha v dežju, `pastimes` v značaju), pozdrav ob vrnitvi, `smart/Tester` (igralec brez zaslona).

**Okolje:** `.overnight/m27-streznik`: vsi modi pravega serverja, kopija pravega sveta s pravo ladjo in armado Garda, pravi Claude. Skripte: `audit/m31-orodja` (`zazeni.sh`, `liki.sh`, `reci.sh "Norman, …"`, `do.sh`). Na pravem serverju ni bilo nič preizkušano.

| Preizkus | Izid |
|---|---|
| JUnit, polna gradnja | 1190 uspešnih, 0 napak |
| »Gather all our troops and put them on this ship« | 41/41 na krovu v 74 s, 0 izgubljenih (dvakrat) |
| Vožnja ~90 blokov, zaustavitev in zagon serverja | vsi ostanejo na krovu |
| »Samo težka pehota, brez strelcev, počakaj, da sem pripravljen« | počaka na besedo; 21 mož, strelci ostanejo |
| »Deset mož na kopno« / »vsi dol« | 10 dol, ostali na krovu / 20 v 9 s, ladja prazna |
| Ladja 77 blokov v zraku | takoj zavrne in prosi, naj se spusti |
| Pogovor: udarec, žalitev, opravičilo, spomin na sestro Ano | odgovori v značaju, pravilno se spomni |
| »Vprašaj Marijo, kaj misli o tvoji armadi« | gre do nje, vpraša, prenese odgovor |
| Normanu mirujoče stanje, 50–78 s | prej 0 korakov in 100 % na mestu, zdaj 22–107 korakov in 40–82 % |
| Boj s končnim JAR-om: 6 huskov ob četi in Gardi | vseh 6 pobitih v 9 s, brez sesutja |
| Tihi trenutek | Gregor in Marija se sama pogovarjata 8 stavkov, nato pogovor zamre |

**Odpravljeno med preizkusom:** mož, izkrcan v ograjo pomola, ni več našel poti (zdaj izbere drugo mesto, zataknjen pa se izmota sam); vsi liki so govorili v isti sekundi; hrana je ostala v roki; na letečo ladjo so plezali 60 blokov visoko; lesen pomol je veljal za drevo; »deset mož« je izkrcalo vse.
 Mikrofon po ponovnem priklopu slušalk ni več oddajal (`client/Mic`: mrtva ali obvisela linija se odpre znova; `MicTest`, 5 primerov z lažno linijo, s pravim priklopom ni preizkušeno).

**Meje:** hoja, sedenje in mahanje so merjeni na serverju, v oknu igre jih še nisem gledal (lastnik je igral); glas likov je bil v testu izklopljen; pogovor med likoma različnih jezikov ostane dvojezičen; testni igralec se povezuje brez pravega omrežnega odjemalca.
