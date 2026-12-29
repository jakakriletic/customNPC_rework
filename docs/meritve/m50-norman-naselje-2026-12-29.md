# M50 — Norman vodi naselje: gradnja, rudnik, skladišče, polja, lakota (29. 12. 2026)

**Naročilo:** na živem strežniku začeti gradnjo mesta pod gradom; odri samo tam, kjer so potrebni; stalen rudnik; Normanovo skladišče; polja, lakota in kruh kot možnost; Norman naj sužnje priganja, da deluje živo.

**Narejeno**
- `sole` v receptu naselja: en sam nadzornik (obstoječi Norman) vodi vse. Postavi skrinje, odpre rudnik, razdeli delo, pregleda končane stavbe, nahrani lačne, graja lenuhe, hvali pridne. Recept: `tools/village/pristanisce.json` (iz `recept_pristanisce.py`).
- Odri: namesto obroča okoli stavbe stebri z desko na vsako stran, samo ob mestih, kjer je še kaj za položiti. Nepotrebni padejo, ko se začne naslednje nadstropje.
- `hunger` in `bakes`: brez hrane so počasnejši; kmetje iz pšenice pečejo kruh, talijo železo. Vklop/izklop: `/rwvillage <id> hunger on|off`, celo naselje `on|off`.

**Najdena in popravljena napaka:** kdor se je hotel spočiti in je stal v vodi, je za vedno obstal (`Worker.down` ga je imel za prispelega, `Life.may` v vodi ne pusti počitka). Na kopiji jih je tako obstalo 11 od 24 (energija 0, hrana 0), Hiša 1 je stala na 30 %. S popravkom so na istem svetu vsi oživeli; Hiša 1 99 % po treh minutah pri 14×.

**Preverjeno** na kopiji žive zemlje pri 14× hitrosti
- Mesto 46 % po približno 20 minutah; končane stavbe brez preostalih odrov.
- Hrana: zaloga z 128 pade na 37 in se nato drži pri 54–63 (24 ljudi, 184 polj).
- Kolonija ladijskih sužnjev: pod zemljo sta rudnika ločena (med njima 16 blokov brez kopanja). Spremembe v koloniji delajo njeni sužnji sami (dnevnik `davincisvessels`); mesto sega v njeno zemljo samo na robu z ≤ 1000, kot je načrtovano. Preizkusa brez Normana za primerjavo ni bilo.
- Živi strežnik: 20 TPS, 7–10 ms na tick z naloženo vasjo in brez igralcev.

**Omejitve:** v odjemalcu ni bilo pogledano. Na živem strežniku mesto raste v običajnem času: iz hitrosti na kopiji približno 10 ur delovanja strežnika. V jašku rudnika sužnje občasno prestavi reševanje (78-krat v 12 minutah pri 14×).
