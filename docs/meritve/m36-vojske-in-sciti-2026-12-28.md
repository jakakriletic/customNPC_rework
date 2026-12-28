# M36 — nove vojske, ščiti, jezdec in konj kot eno, krilati lokostrelci (28. 12. 2026)

**Kaj:**
- Zavihki 3–8 predelani po vojskah (173 klonov, `tools/clones/make_vojske.py`): 5–8 na mestu, 10 cesarstvo, 12 Albert, Rim in sužnji, 13 Wall City, 19 Peklenska garda. Zavihki 1, 2, 9 nedotaknjeni.
- Ščiti (`rework/shield`): v miru ob boku, pred sovražnikom dvignjen, pod puščicami nad glavo (kdor stoji za drugim ščitom); ustavi strele in udarce od spredaj, ščitni zid pomaga, težko orožje ga po dveh ali treh udarcih odbije za 2,5 s. Stikalo `RwShields` (privzeto 1).
- Trije ukrivljeni rimski ščiti `customnpcs:scutum_legion`, `scutum_praetorian`, `scutum_centurion` (`tools/shield/make_scutum.py`); druge vojske nosijo LOTR ščite po vojski.
- Ščit se riše glede na telo, ne na zapestje (`ShieldPose.draw`); prej je v bitki ležal povprek.
- Jezdec in konj gresta skupaj v soulstone; Teptač; plašči niso več črni; praporji na hrbtu; wingsuit lokostrelci streljajo med letom.

**Okolje:** `.overnight/m33-streznik` in `.overnight/m33-klient` (kopiji z vsemi modi Giga Advantura).

| Preizkus | Izid |
|---|---|
| JUnit na združeni kodi z M35 (pred popravkom položaja ščita, ki je samo v risanju) | 1161 + 51, 0 napak |
| Paket proti nameščenemu M35 | 0 odstranjenih vnosov |
| 16 legionarjev proti 14 lokostrelcem | prvi ščit spredaj, zadnji nad glavo; puščice v tleh okoli njih |
| Bitke cesarstvo–pekel, Rim–Williams, sužnji–Janis, Albert–Williams | vse se spopadejo, brez napak skript |
| Portreti vseh zavihkov | pregledani na slikah |

**Meje:** verjetnosti zapor so preizkušene z enotskim testom, ne izmerjene v dolgi bitki; pametni NPC-ji uporabljajo svoj način s ščitom; ščiti drugih modov (Epic Knights …) se dvignejo z roko, ne glede na telo. Ščitov Wall City (zavihek 13) nisem menjal.
