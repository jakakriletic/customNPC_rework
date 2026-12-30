# Ultra Smart NPC in preklop na Astro

Claude je prva izbira. Če zavrne zahtevo zaradi omejitve uporabe, vsi liki sistema `/soul` in njihov arhitekt začasno uporabljajo `gpt-6.3-astra`. Običajni Smart NPC-ji ostanejo na svoji nastavitvi. Opozorila, napake prijave, predolg pogovor in omejitev moda `RwSoulPerHour` sami po sebi ne sprožijo preklopa.

Ko Claude sporoči čas sprostitve, ga mod znova poskusi ob prvem pogovoru po tem času. Pri daljši omejitvi poskusi po enem dnevu. Brez znanega časa poskusi po 15 minutah. Po ponovnem zagonu strežnika je prvi na vrsti Claude.

Če lik še ni govoril ali klical orodja, Astra prevzame isto vprašanje. Če je že kaj izrekel ali poskusil narediti, dobiš obvestilo. Preveri rezultat in mu naroči samo preostanek. Pri naslednjem pogovoru lik uporablja Astro. Aktivno sejo Astre prepoznaš po oznaki `[Astra]` v `/soul list`.

## Prijava in podatki

Na računalniku, kjer teče strežnik, mora biti za njegov uporabniški račun prijavljen Codex z dostopom do Astre. Preveri z `codex login status`. Mod poišče lokalni Codex v sistemu Windows ali na poti PATH. Po potrebi lahko uporabiš zagonsko nastavitev JVM `-Drework.soul.codex=pot-do-programa`.

Med preklopom se porablja kvota Codexa. OpenAI prejme opis lika, zgodbo, spomin, do 16 zadnjih zapisov pogovora in dejanj, trenutno zahtevo in rezultate uporabljenih igralnih orodij. Codex dobi za vsak korak začasno sejo z istimi pravicami lika v igri. Prijava in identifikator Claude seje ostaneta ločena. Ko je znova na vrsti Claude, dobi tudi zadnje zapise za nadaljevanje pogovora.
