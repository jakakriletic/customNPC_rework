# M29 — General Staff: vojsko vodiš iz zraka (27. 12. 2026)

Zahteva lastnika po videu Civitas Roma. Uporaba: [UPORABNIKI.md](../UPORABNIKI.md) »General Staff«. Koda `rework/general`, slike dela `audit/m29-orodja/slike.js`.

## Kako deluje

- Klient: `GuiGeneral` (zaslon in kamera `Eye`), telo ostane na tleh in klient sam pošilja njegov položaj. `View` računa miško v tla in nazaj, `War` ve, kdo je izbran.
- Kanal `rwgeneral`: slika do 176 blokov vsakih 10 tickov, ukazi največ 12/s. Strežnik preveri palico in pravice vojske; ukazi gredo skozi `ArmyCommandService`.
- Dokler je general v zraku, mu strežnik pošilja NPC-je do 160 blokov (sicer 64), potem se vrne na staro.
- Del čete postane nova četa (`Garda-2`); prazne se pobrišejo. Stran čete določi večina njenih mož.

## Preizkusi

| Preizkus | Izid |
|---|---|
| Enotni testi (`GeneralTest` 7) + vsi stari, `testOriginal`, `verify-package` | vse opravljeno |
| 11 formacij, 60 mož (meč + lok), ravnina | vsi na mestih po načrtu, loki zadaj |
| Napad, juriš, zadrži, umik, združi, razveljavi, menjava strani, obrat načrta | deluje (posnetki v pravem klientu) |
| Končni JAR v kopiji lastnikovega strežnika in klienta, vas, 82 proti 92 z zmajem in wyverni | 6,3 ms na tick, 135–165 fps iz zraka, brez izjem iz našega moda |

## Napake, najdene med preizkusom

Četa z enim tujcem je menjala stran · združitev je javila »is no more« · »razveljavi« je veljal samo za premik · »zadrži« sredi boja je ustavil obrambo.

## Meje

Vidi se največ 144 blokov od telesa in ne dlje od razdalje izrisa. Telo je med vodenjem ranljivo.
