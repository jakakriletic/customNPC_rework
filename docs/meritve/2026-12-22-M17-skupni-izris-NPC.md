# M17: skupni izris vseh NPC-jev (`RwNpcScene`)

**Sprejeto 23. 12. 2026, privzeto vklopljeno (1).** Zahteva lastnika: izris v osnovi veliko hitrejši, slika enaka.

## Kaj je narejeno

Oborožen NPC je prej pomenil okoli sto ločenih klicev OpenGL, zato je čakal procesor, ne grafična kartica.
Zdaj originalna koda NPC-ja (animacije, plasti, oklep, predmeti) teče nespremenjena, njeni klici GL pa se
prestrežejo in zapišejo na procesorju. Na koncu prehoda entitet gre vsa vojska na kartico v nekaj klicih
`glMultiDrawArraysIndirect`. Česar zajem ne zna, se nariše po starem na svojem mestu in vrstnem redu.

- `rework/render/scene/`: zajem (`SceneGl`), matrike, mreže, svežnji, senčilnik, predmeti, sijaj, napisi, sence, tuje plasti, vodenje sličice (`NpcScene`).
- `rework/core/SceneTapPatch` (prestrezanje) in `RenderCallsPatch` (luč na NPC, pot teksture oklepa); vstop v `RenderEntitiesPatch`.
- `RenderNPCInterface`: izris po enotah. Preverba slike `rework/diag/SceneCheck`.

## Hitrost (RTX 3080, ista končna koda, stikalo 0 in 1, en zagon na vrstico)

| prizor | prej | zdaj | prej p50 | zdaj p50 | 1 % najslabših, prej → zdaj |
|---|---:|---:|---:|---:|---:|
| **lastnikov paket modov**, 200 NPC-jev iz taba 11 (LOTR oprema) | 100,7 FPS | **253,4 FPS** | 9,55 ms | 3,72 ms | 52 → 112 FPS |
| 200 z železnim oklepom, mečem in ščitom | 99,4 FPS | **422,0 FPS** | 9,91 ms | 2,29 ms | 69 → 206 FPS |
| 200 brez opreme | 197,0 FPS | **632,9 FPS** | 4,98 ms | 1,52 ms | 138 → 289 FPS |
| boj 200 | 252,1 FPS | **689,7 FPS** | 3,84 ms | 1,40 ms | 121 → 413 FPS |
| 500 z železnim oklepom, mečem in ščitom¹ | 47,5 FPS | **224,5 FPS** | 20,38 ms | 4,25 ms | |
| 200 z začaranim oklepom in mečem¹ | 67,9 FPS | **351 FPS** | 14,58 ms | 2,82 ms | |

¹ Krajša meritev istega dne pred zadnjimi dopolnitvami za Armourer's Workshop, ki te poti ne spremenijo.
Prva vrstica je produkcijski klient z Rework JAR in lastnikovimi modi, ostale razvojni klient. Merjeno je v ravnem
testnem svetu, kjer rišejo skoraj samo NPC-ji; v pravem svetu del sličice vzamejo teren, voda in drugi modi, zato je tam pridobitek v FPS manjši.

## Slika

Preverba nariše isto sličico po starem, po novem in spet po starem ter primerja vse piksle in globine: brez imen,
z imeni, z nazivi, ranjene, oblačke in 24 NPC-jev posamez. Merilo je original sam proti sebi ob premiku za 0,01–0,02 mm.

| prizor | različnih pikslov | original sam s sabo | posamez |
|---|---:|---:|---|
| lastnikov paket: pikinerji, jezdeci, mag, čarovnik, golem, trol, vojak, škrat; po ponovnem nalaganju virov | 73 od 51.997 | 103–167 | 24/24 |
| 200 z železno opremo | 13 od 41.046 | 27–44 | 24/24 |
| 200 konjev (preobrazba) | 150 | 74–152 | 24/24 |
| 200 vitezov (rig) | v šumu | | 24/24 |
| 200 okostnjakov | 1 | | OK |
| 50 od blizu s sencami | 12 | 21–42 | OK |
| boj 200 | 0 | | OK |
| 50 mešanih, začaran oklep | 10 | 20 | 24/24 |

Prvi dve vrstici sta s končno kodo, ostale z istega dne pred zadnjo dopolnitvijo (Armourer's Workshop), ki teh prizorov ne spremeni.

![Lastnikova ledena vojska: zgoraj po starem, spodaj po novem](../images/m17-vojska-prej-zdaj.png)

Merila, prilagojena med delom: šum se meri na vsakega NPC-ja posebej; pri napisih, sijaju in rdečem prelivu ranjenih se
nevidna alfa slikovnega pomnilnika ne šteje (oziroma sme odstopati za 2/255); pri sijaju je dovoljena razlika 8/255.

## Napake, najdene in odpravljene

- Konji so dobili človeške oči: klic plasti je obšel `RenderCustomNpc`, ki pri preobrazbi riše plasti bitja.
- Začarani predmeti so se risali po starem; zdaj se zajame tudi matrika teksture sijaja.
- Armourer's Workshop vsem bitjem zamenja plast predmeta v roki; brez njegovega skina riše enako kot original, zato se zajame.

## Meje

- Po starem (pravilno, a počasneje) se rišejo oblački govora, elitra, puščice v telesu, skini Armourer's Workshopa in neznane plasti ali modeli
  drugih modov. V dnevnik se vsak razlog zapiše enkrat: `RWSCENE drawn the original way: …`.
- Potrebuje OpenGL 3.3 z base instance. Z OptiFine ali paketom senčil se ne vklopi; takrat velja `RwNpcInstancing`.
- Vidne razlike: naziv pod imenom ostane viden pred NPC-ji za njim (original ga zbriše), mežik teče v korakih po 1/16, sijaj je lahko do stopnje
  ali treh od 255 svetlejši, nekaj robnih pikslov.
- Preverjeno na eni kartici (NVIDIA RTX 3080) in v lokalni igri. AMD in Intel nista preverjena. Meritev s postavljenim svetom, modi za teren in senčili ni bilo.
- Zdaj je pri velikih bitkah na vrsti procesorjevo delo na NPC (animacije), ne več izris.

## Testi, namestitev in ponovitev

Nameščeno 23. 12. v Giga Advantura in novadvantura, SHA-256 `03799510bec11bd43ab1d50dff65305db93bbffc62aee936ab818b5a51877713` (brez M4.11.1); prejšnji
JAR je v `.overnight/m17-deploy-20261223-214331`. Od izmerjenega se razlikuje samo v opisu stikala. Namenski strežnik z istimi modi se v ločeni kopiji
zažene in ustavi brez napak; igre z lastnikovim svetom nisem zaganjal.

Enotski: 1011 + 51 brez M4.11.1 (nameščena koda), 1024 + 51 v glavni mapi, 0 padlih. `verify-package` PASS: 1716 izvornih vnosov, 99 pričakovanih sprememb.
Celoten JAR proti prejšnjemu nameščenemu: 32 novih in 20 spremenjenih razredov, vsi M17, nič odstranjenega.

`k-run.ps1 -Scena 0|1 -PreveriSceno [-ScenaReload] [-Oprema 1..5] [-Morf …]` (merili K23, K24); produkcijski klient in pomožna orodja so v `audit/m17-orodja/`.
