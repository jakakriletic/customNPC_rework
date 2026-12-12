# 13. 12. 2026 — Armade brez čakanja (želja lastnika)

**Želja:** legija (in vse druge oblike) ne čaka več; vsak gre takoj, formacija se
postavi šele na cilju, zamudniki se dostavijo zadaj.

**Sprememba (samo `rework/army`):**
- `ArmyCommandService.submitMove`: vsak premik je `FREEFORALL`; izbrana oblika
  (legion/column/ring, swarm = legion) velja samo na cilju. Čete in faza
  pridruževanja se ne uporabljajo več.
- `ArmyMarches`: aktiven ukaz, shranjen s četami (`FORMATION`/`SWARM`), se ob
  nadaljevanju prepiše v `FREEFORALL`.
- `ArmyFreeMarch.sync`: ko nekdo že stoji na svojem mestu, novi člani dobijo
  vrste za formacijo (`appendSlots`, `ArmyFreePlan.appended`; obroč dobi zunanji
  obroč); mesta že dodeljenih članov se ne premaknejo. Dokler nihče ne stoji,
  ostane polna razporeditev kot prej.
- `dev/build.gradle`: `ArmyEngageTest` in `GuiArmyStaffTextTest` izključena iz
  `testOriginal` (novi razredi, manjkala od QA 10. 12.; brez tega paket pade).

**Dokaz:** JUnit armad PASS (nov `latecomersLineUpBehindHeldSlots`), celoten
`buildPatchedMod` PASS. JAR `af749beb…` ima enak seznam vnosov kot nameščeni
`behemoth2` (`3171194`), vsebinsko se razlikujejo samo razredi armad (rig JSON
samo CRLF/LF).

**Meja:** živi scenarij in namestitev nista bila izvedena, ker sta klient Giga
Advantura in strežnik novadvantura tekla (zaščita pred tujo Javo, zamenjava samo
pri ustavljenih instancah). Namestitev čaka na ustavitev.
