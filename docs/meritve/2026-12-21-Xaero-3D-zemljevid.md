# Xaero: 3D pogled zemljevida (xaerofleetcommand v0.1.16)

Zahteva lastnika 21. 12. 2026: Xaerov zemljevid naj bo videti kot [Diorama](https://github.com/SunkenInTime/diorama).
Izvor: `../advantura_estetika_mod/xaero-winter-storm` (paket `si.ladja.xaerofleet.diorama`, opis `MODEL-MAP.md`),
prepisan v `ladja_mod/milestones/xaero-fleet-command`. Senčenje je preneseno iz Diorame (MIT, licenca v jarju), izris je
nov za 1.12.2. Samo klient; mreža ostane `0.6.2-armies`. Gumb **3D** ali tipka **V** preklopi na navaden zemljevid.

- `gradlew build`: vsi testi uspešni; kavlji preverjeni na Xaero World Map 1.34.1 in 1.37.8.
- Razvojni klient: kopija karte novadvantura (69 regij, 0,25x) narisana v pribl. 30 s, nato z diska; 54–60 FPS;
  zapis chunka 0,5 ms, najdaljši 19,5 ms. Waypointi, puščica, nevihte, sprememba blokov in kazalec na vrhu stolpa pravilni.
  Na steni je z lahko za en blok preveč. Nether pokaže običajni Xaerov zemljevid.
- Namenski Forge strežnik (prazen svet, samo ta jar): zagon in ustavitev brez napak.
- Ni preverjeno: pravi modpack, večigralski strežnik v živo, zastave vojsk in ladje v 3D pogledu na pravih podatkih.

Jar SHA-256 `aad5ac36…edb40`. Zamenjano: CNPC Rework Vojske, RLCraft, RLCRAFT - Vegova edition, piratka server,
_packlab-multiplayer-20261031, novadvantura (14:07:57, med ponovnim zagonom). Giga Advantura je tekla: `namesti.ps1 -Wait`
jo zamenja, ko se zapre. Stari jarji in skripta: `.overnight/backup-xaero-20261221/`. Varnostna kopija strežnika novadvantura ostane pri v0.1.13.
