# Frostholt

Vikinška naselbina na snežni ravnini severno od Kaldbeka. Trg je pri
X −1032, Z −602. Varno mesto na poti severno od vodnjaka je −1032 71 −606.
Devet domov, dvorana, vojašnica, skladišče, dve njivi in ograda.
18 vaščanov in 18 vojakov si deli urnike iz viking_life.js. Birger vodi vas,
Svala skrbi za oskrbo in Ketil za stražo. Vas uporablja štiri sužnje.
Navadni sekiraš ima 66 HP in 7 škode, lokostrelec 48 HP in 6 škode s puščico.

## Izdelava iz kopije pred gradnjo

Enkratni recept je vezan na ta teren in stanje drugih vikinških naselij.
Skripta samo izdela datoteke. Zagon zahteva Python 3, NumPy in sosednje
module iz kaldbek ter pot.py. V ločeni delovni mapi pripravi naslednje vire.

- backup/region/r.-3.-2.mca in backup/region/r.-2.-2.mca iz sveta pred gradnjo
- backup/viking_plan.js in backup/viking_life.js iz world/customnpcs/scripts/ecmascript
- backup/vikings.json iz customnpcs/realm

Iz te mape poženi python POT_DO/build.py KOREN_STREŽNIKA. S strežnika se berejo
kloni iz world/customnpcs/clones/14 in recept villages/kaldbek.json. Generator
preveri teren, mrežo poti, 26 postelj, 8 sedežev in 36 mest priklica. Pred
uporabo preveri obe datoteki JS v out z node --check in primerjaj izvorne
datoteke na strežniku s kopijo. Skupni načrt ohrani stare indekse in razširi
mrežo, urnike, patrulje in pokopališča.

Ob prvi namestitvi gredo out/clones v world/customnpcs/clones/14,
out/characters v customnpcs/characters, vikings.json v customnpcs/realm
in obe skripti v world/customnpcs/scripts/ecmascript. Po /soul reload in
/noppes script reload se doda out/frostholt.json v world/customnpcs/villages
ter požene /rwvillage load. Strežnik gradi po 40 blokov na vsakih pet tickov.
Sledi /rwvillage frostholt in preveri CustomNPCs-latest.log. Obstoječi
frostholt.state.json beleži napredek. Brisanje tega stanja bi ponovilo gradnjo
in priklic prebivalcev. Recepta na že naseljeno območje ne nameščaj znova.

## Preverjanje na strežniku

V prvi gradnji se je med polaganjem zemlje in sajenjem 146 od 160 mest
spremenilo v prst. Po končani postavitvi blokov so naslednji ukazi obnovili
samo prst in prazna mesta na obeh njivah. Uporabni so ob ponovitvi gradnje
na izvorni kopiji, če poročilo pokaže enako težavo.

    /fill -1029 70 -572 -1021 70 -564 minecraft:farmland 7 replace minecraft:dirt
    /fill -1029 71 -572 -1021 71 -564 minecraft:wheat 7 replace minecraft:air
    /fill -1019 70 -572 -1011 70 -564 minecraft:farmland 7 replace minecraft:dirt
    /fill -1019 71 -572 -1011 71 -564 minecraft:carrots 7 replace minecraft:air

Ob ustanovitvi je strežnik potrdil vseh 160 posevkov, 4 skrinje, 10 živali,
tri vodje in sužnje na delih HERD, FARM, FARM, WOOD. Preverjanje entitet
v polmeru 58 blokov je vrnilo 43 NPC-jev, med njimi osem sekirašev s 66 HP.

## Nasad in počasni razvoj

Nasad 12 smrek vzhodno od gozda je v pravokotniku X −953 do −932,
Z −636 do −620. Woods preišče kvadrat s polmerom 72. Središče iskanja
−1004 −608 je izbrano tako, da celoten kvadrat pokrije land. V njem je
sečnja dovoljena samo na wood. Dejanski središči vasi in patrulj ostaneta
isti. Pri že ustanovljeni vasi se ohrani stanje, zamenjajo se samo polja
land, groves, wood in margin (0 po ustanovitvi, 1 pri prvi gradnji zaradi
preverjanja naloženosti). Nasad se postavi posebej. Po /rwvillage load
je potreben /rwvillage frostholt grove -1004 -608 za ponovni pregled.

Urnik shift.js je vključen v viking_life.js samo za town fh. En delavec
skrbi za živino, eden za polja, dva čakata pri skladišču brez gradbenih
naročil. En rezervist dobi izmeno za les v dolžini 2400 tickov največ
enkrat na 96000 tickov. Vodje predajo delo osebno podnevi, zato lahko
dejanska menjava zamuja. Za preizkus uporabi node shift.test.js.
