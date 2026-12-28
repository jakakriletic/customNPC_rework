# M34 — razredi vojakov, pike po vojskah, vlečenje na mapi (28. 12. 2026)

**Zakaj.** Lastnik: ob nastavitvi vojske so se vojaki sami razdelili na pikemane, mečevalce in zastavonoše; hoče sam določiti, koliko jih je katerih, brez spreminjanja orožja. Pike naj ostanejo, dodaj različice. Na mapi vojske ni mogel odvleči in spustiti.

**Zgradba.** `battle/Duty` (NBT `RwDuty`, `RwPikeLook`; brez njiju samodejno kot prej), `army/GuiDuty` (gumb v *Army...*), `/rwarmy class`, plošča `K` v General Staffu, paket `DutyRequest` s pravicami urejanja oziroma ukazovanja. `battle/PikeStyle` + `client/Pikes` rišeta 9 pik, `client/PikeSprite` iz slike predmeta naredi dolgo piko; videz je samo na klientu. Xaero most 0.1.19: `ArmyMapLayer`.

**Vzrok na mapi.** Leva tipka je samo izbirala, ukaz je dajala samo desna; to ni bila pokvarjena koda, ampak je vlečenja manjkalo. V General Staffu je spuščena četa čakala še na kljukico; zdaj gre takoj.

| Preizkus | Izid |
|---|---|
| Vsi testi pri izdajni gradnji (nov `DutyTest`), testi Xaero mosta | uspešni |
| Zaslon *Class*, izbira pike, 9 pik iz bližine, General Staff `K` in vlečenje: razvojni klient | v redu, 40 mož pride v črto na cilj |
| Končni JAR v kopiji klienta z vsemi modi: vlečenje na mapi (za vojaka), kolesce, spust, drugi spust, klik brez vleke | v redu, 40 mož 815,789 → 850,770 |
| Spartan pika (`spartanweaponry:pike_diamond`) za 12 mož | v redu |
| Končni JAR na samostojnem strežniku z vsemi modi, ukazi | zažene se, brez manjkajočih razredov |

**Meje.** Slog po imenu išče cele besede (Elza, winter, William, Viljem, Sani …); drugačno ime dobi navadno piko, dokler je ne izbereš. Možje na *Automatic* lahko še vedno kdaj nosijo zastavo ali lestev. Lokostrelec potrebuje izstrelek v NPC-ju. Strošek risanja novih pik v bitki 500 proti 500 ni posebej izmerjen. Vlečenje na mapi je preizkušeno skozi pravi vhod za miško, a z umetnimi dogodki, ne z roko.
