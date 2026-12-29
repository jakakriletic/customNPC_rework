# Vodenje NPC-jev v živo (M49)

`/rwlive` + `director.js` = AI ali operater vodi poljubne NPC-je tekočega sveta. Vsa logika je v
`<svet>/customnpcs/live/director.js`; sprememba datoteke velja takoj, brez ponovnega zagona. Ukazi se hranijo v `orders.json`.

```
tools/live/zivo.sh look                                         kdo je kje, igralci, tekoči ukazi
tools/live/zivo.sh -f 60 "hunt vikings/not=tower,gate jakakriletic"   lovijo, 60 s poročila
tools/live/zivo.sh "raid JarlSigurd vikings x y z wallcity"     načrtovan napad z generalom (zbor traja nekaj minut)
tools/live/zivo.sh "recall all"                                 vsi domov
tools/live/zivo.sh help                                         vse ostalo
```

`-i` najprej prenese trenutni `director.js` na strežnik, `-k` govori s preizkusno kopijo.

Pravila: moški dobijo začasno vojsko `Live<n>`, po koncu dobi vsak svojo prejšnjo; domov gre vsak tja, kjer je stal.
Igralca v creativu ali spectatorju spremljajo, škoditi mu ne morejo. Nenaloženega ozemlja ukaz ne vidi.
Nova sposobnost = nova vrstica v `DO` v `director.js`; preveri z `node --check`, pošlji z `-i`.
