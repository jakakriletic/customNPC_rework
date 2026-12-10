# QA ugotovitve: zemljevid in vojske (10. 12. 2026)

Preigrano v QA okolju (`docs/QA-OKOLJE.md`) kot igralec: zemljevid Xaero v načinu Armies, vojske
`rdeci`, `modri`, `rezerva` v gozdnatem hribovju. Most zemljevida `xaerofleetcommand` 0.1.14.

## Popravljeno

| # | Ugotovitev | Popravek |
| --- | --- | --- |
| 1 | Odprt zemljevid je ustavil enoigralsko igro: vojske so med ukazovanjem stale. | Coremod v mostu doda `GuiMap.doesGuiPauseGame=false`; taktična pavza je gumb **Pause [P]**. Ukaz med pavzo se izvede ob nadaljevanju. |
| 2 | Vse vojske iste barve, brez imen, brez seznama; odločanje »katera je katera« le s klikanjem. | Seznam vojsk (kartice: barva, ime, moži, stanje, formacija, drža), zastavice z imeni in števili, barva po imenu (`modri` modra, `rdeci` rdeča; slovenske in angleške besede barv), razcep `ime-2` ohrani barvo. |
| 3 | Cilj pohoda neviden, ukaz brez povratne informacije, surovi odgovori `RWARMY key=value` čez zaslon. | Črtkana animirana črta s temno podlago do cilja, utripajoč krog cilja, predogled ob kurzorju; kratka obvestila v besedah (»rdeci: marching to -89, 375«); statusne vrstice (`info`, `member`, `list`) se ne prikazujejo. |
| 4 | Vojsko je bilo mogoče ustvariti le z ukazom (in samo operater z NPC palico). | Na zemljevidu **+ New army** (ime, Enter), **Recruit** (vsi NPC-ji v 16 blokih), **Disband** (dvojni klik). V GUI-ju palice gumb **Create** (palica ali NPC palica zadošča). |
| 5 | NPC iz `/summon` se je po dodelitvi teleportiral v izhodišče sveta (0,0). | Svež NPC z domom v izhodišču dobi za dom mesto nastanka (`ArmyMarches.join`). |
| 6 | Pohod v formaciji čez gozdnat hrib takoj »Blocked«. | Vmesna točka stoji na tleh, ne na interpolirani višini; delna pot, ki opazno približa cilju, postane odsek; vmesni odsek je dosežen, ko je večina čete vodoravno ob mestu. |
| 7 | Formacija, ki v gozdu razpade, je obstala kot »Blocked«. | Kot enota v Total War: formacija razpade in isti ukaz nadaljuje kot free-for-all (`RWARMY loosen`); prispela 11/12. Kartica pokaže »Free for all«. |
| 8 | Kartica je v načinu free-for-all kazala »Legion«. | Prikaz uporablja način pohoda. |
| 9 | Zavihki zemljevida so prekrivali koordinate, plošča je segala čez ikone Xaero, namig čez rob. | Razporeditev popravljena. |

## Odprto (ni popravljeno)

- Pohod v gostem gozdu je počasen: formacija ~17 blokov/min, free-for-all ~110 blokov v ~6 min
  (veliko iskanj poti). Na odprtem terenu je hitrost normalna.
- Novi igralec vojsk ne vidi: `RwArmies` in `RwCommandStaff` sta privzeto 0 (Q92).
- GUI palice: vrstice vojsk so tehnične (`n=12 [command] d0 -232,368`), odgovor strežnika je surov
  `RWARMY ...`, nova prazna vojska se v seznamu »Nearby« ne pokaže, ob odprtju zapiše »No reply«.
- Shift-klik in Ctrl-vlečenje na zemljevidu nista preizkušena z agentom (orodje ne drži tipke ob kliku
  LWJGL); koda je enaka kot pri izbiri zastavic.
- Neraziskana območja zemljevida so črna (lastnost Xaero; v QA svetu je raziskan le del).
- Scenarija `army-march-run.ps1` (pričakuje BLOCKED za zakopan cilj) in drugi kontrolerjevi testi
  pohoda niso bili ponovljeni po spremembah 6–7; teste enot vojsk in formacij (180) uspešno.
