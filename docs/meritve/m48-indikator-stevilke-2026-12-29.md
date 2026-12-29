# M48 — številke +116/−116 nad Vikingi (29. 12. 2026)

**Pojav:** na strežniku so nad huskarlom in žensko v Skarnviku brez konca skakale številke 116 (posnetek lastnika). Nihče ni bil ranjen.

**Vzrok:** klon z drugim modelom (`EntityNpcAlex` pri `Viking Woman`) ima v odjemalcu nadomestno entiteto, ki dobi številko iz odjemalčevega lastnega števca. Na strežniku se ta lahko ujame s številko drugega NPC-ja. DamageIndicators 3.5.1 si zdravje zapomni po številki entitete (`DIEventBus.healths`) in ob vsakem ticku primerja: 150 (huskarl) proti 34 (ženska) da ±116.

**Popravek:** `EntityCustomNpc.onUpdate` da nadomestni entiteti v odjemalcu številko `Integer.MAX_VALUE − številka NPC-ja`: vedno svoja in pozitivna.

**Preverjeno:** končni JAR se od prejšnjega razlikuje samo v `EntityCustomNpc.class`; testi so v zapisu stanja. Vzrok je dokazan iz kode obeh modov in iz vrednosti obeh klonov; v odjemalcu popravek še ni bil pogledan.
