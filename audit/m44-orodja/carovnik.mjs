// node carovnik.mjs > keys.txt : pot carovnika v prezivetju: brez srca, srce, mana, puscice, zaklenjeni uroki, napitek, inventar, knjiga, vzame srce ven, ustvarjalni nacin
const o = ['cmd gamerule doMobSpawning false', 'cmd gamerule doDaylightCycle false', 'cmd gamerule sendCommandFeedback false', 'cmd time set 4500', 'cmd weather clear', 'orbit off', 'gui on', 'view 0', 'cmd gamemode 1', 'cmd tp @p 700 4 0 0 4', 'wait 25', 'cmd clear @p', 'cmd kill @e[type=!player]', 'slot 0',
  'cmd replaceitem entity @p slot.hotbar.0 variedcommodities:bronze_staff', 'cmd replaceitem entity @p slot.hotbar.1 customnpcs:heart_of_wizard', 'cmd replaceitem entity @p slot.hotbar.2 customnpcs:elixir_of_wizardry 16', 'cmd replaceitem entity @p slot.hotbar.3 variedcommodities:mana 20', 'cmd replaceitem entity @p slot.hotbar.4 customnpcs:heart_of_wizard 1 0 {RwWizard:{Level:5,Xp:2500,Mana:120f}}',
  'wizard', 'wait 5', 'shot w-ustvarjalni', 'tip', 'cmd gamemode 0', 'wait 10',
  'say brez srca', 'use on', 'wait 6', 'shot w-brezsrca', 'use off', 'wait 15', 'wizard',
  'say srce', 'slot 1', 'wait 5', 'tip', 'use on', 'wait 26', 'shot w-je', 'wait 18', 'use off', 'wait 8', 'shot w-novo-a', 'wait 14', 'shot w-novo-b', 'wizard', 'wait 60', 'slot 0', 'wait 4', 'shot w-prvi', 'wizard right', 'wait 3', 'wizard',
  'say carovnija porabi mano'];
for (let i = 0; i < 3; i++) o.push('use on', 'wait 6', 'use off', 'wait 14', 'wizard');
o.push('shot w-poraba', 'say mana', 'slot 3', 'wait 3', 'use on', 'wait 2', 'use off', 'wait 5', 'wizard', 'say drugo srce se ne poje', 'slot 4', 'wait 4', 'tip', 'use on', 'wait 6', 'shot w-drugo', 'wait 45', 'use off', 'wizard',
  'say napitek', 'slot 2', 'wait 4', 'tip');
for (let i = 0; i < 2; i++) o.push('use on', 'wait 40', 'use off', 'wait 12', ...(i ? ['shot w-raste'] : []), 'wizard', 'wait 30');
o.push('slot 0', 'wait 60', 'wizard right', 'wait 4', 'shot w-desno1', 'wizard right', 'wait 4', 'shot w-desno2', 'wizard right', 'wait 4', 'shot w-desno3', 'wizard left', 'wait 4', 'wizard', 'say premalo mane', 'wizard pick 3', 'wait 4');
for (let i = 0; i < 3; i++) o.push('use on', 'wait 13', 'use off', 'wait 30', 'wizard');
o.push('shot w-premalo', 'say inventar', 'inventory own', 'wait 8', 'mouse 90 -60', 'wait 2', 'shot w-inv', 'mouse -34 -45', 'wait 2', 'shot w-inv-srce', 'wizard heart', 'mouse 200 100', 'wait 4', 'shot w-knjiga', 'mouse 30 -70', 'wait 2', 'shot w-knjiga-urok', 'mouse 100 0', 'wait 2', 'shot w-knjiga-zaklenjen', 'mouse -80 -52', 'wait 2', 'shot w-knjiga-srce', 'wizard take', 'wait 12', 'shot w-ven', 'wizard', 'close', 'wait 5', 'mouse off', 'shot w-ven-svet',
  'say peto srce', 'slot 4', 'wait 4', 'use on', 'wait 44', 'use off', 'wait 30', 'wizard', 'wait 60', 'slot 0', 'wizard pick 5', 'wait 6', 'shot w-peti', 'say smrt', 'cmd kill @p', 'wait 40', 'wizard', 'say ustvarjalni', 'cmd gamemode 1', 'wait 10', 'inventory', 'wait 5', 'shot w-inv-ustvarjalni', 'inventory off', 'wait 5', 'say konec');
if (!process.argv.includes('brez')) o.push('quit');
console.log(o.join('\n'));
