// node koncni.mjs [kratko] > keys.txt : preizkus paketa na namenskem strezniku: vseh 60 urokov zapored proti sovraznim NPC-jem (frakcija Aggressive), nato kratka pot carovnika v prezivetju (bash izdaja.sh)
const o = ['wait 80', 'cmd gamemode 1', 'cmd gamerule sendCommandFeedback false', 'cmd gamerule doMobSpawning false', 'cmd gamerule doDaylightCycle false', 'cmd gamerule keepInventory true', 'cmd difficulty 2', 'cmd time set 4500', 'cmd weather clear', 'orbit off', 'gui on', 'view 0'];
const charge = { wooden: [5, 10, 13, 16, 18, 30], stone: [6, 10, 17, 14, 20, 30], bronze: [4, 8, 10, 14, 14, 28], iron: [5, 10, 30, 14, 16, 28], golden: [6, 10, 15, 14, 18, 28], diamond: [5, 9, 26, 15, 20, 30], emerald: [5, 6, 10, 15, 16, 30], frost: [5, 8, 14, 16, 20, 30], mithril: [7, 9, 18, 15, 18, 30], demonic: [7, 10, 16, 14, 18, 30] };
const short = process.argv.includes('kratko'); // samo skupinski uroki (4 do 6), drugi sovrazni NPC ob strani mora biti ranjen
let n = short ? 20 : 0;
for (const k in charge) {
  const x = 12000 + n++ * 48;
  o.push('say ' + k, `cmd tp @p ${x} 4 0 0 4`, 'wait 30', 'cmd kill @e[type=!player]', `cmd fill ${x - 14} 4 -10 ${x + 14} 20 30 air`, 'cmd clear @p', 'wait 2', 'slot 0', `cmd replaceitem entity @p slot.hotbar.0 variedcommodities:${k}_staff`);
  for (const [dx, dz] of [[0, 9], [2.5, 11]]) o.push(`cmd summon customnpcs:customnpc ${x + dx} 4 ${dz} {FactionID:2,NoAI:1,Attributes:[{Name:"generic.maxHealth",Base:900}],MaxHealth:900,Health:900f}`);
  o.push(`cmd summon husk ${x - 2.5} 4 10.5 {NoAI:1,Rotation:[180f],Attributes:[{Name:"generic.maxHealth",Base:900}],Health:900f}`, 'wait 14', 'near');
  charge[k].forEach((c, i) => { if (short && i < 3) return; o.push('wizard pick ' + (i + 1), 'aim', 'wait 1', 'use on', 'wait ' + (c + 2), 'use off', 'wait ' + [12, 14, 16, 18, 26, 46][i], ...(i === 5 ? [`shot p-${k}6`, 'wait ' + (short ? 70 : 20)] : []), 'near'); if (i === 1 && k === 'emerald') o.push(`cmd tp @p ${x} 4 0 0 4`, 'wait 8'); });
}
if (short) o.push('say konec', 'wait 5', 'quit');
else { const x = 12000 + n++ * 48;
o.push('say carovnik', `cmd tp @p ${x} 4 0 0 4`, 'wait 25', 'cmd kill @e[type=!player]', 'cmd clear @p', 'slot 0', 'cmd replaceitem entity @p slot.hotbar.0 variedcommodities:bronze_staff', 'cmd replaceitem entity @p slot.hotbar.1 customnpcs:heart_of_wizard', 'cmd replaceitem entity @p slot.hotbar.2 customnpcs:elixir_of_wizardry 16', 'cmd replaceitem entity @p slot.hotbar.3 variedcommodities:mana 20', 'wait 5', 'cmd gamemode 0', 'wait 10', 'wizard',
  'say brez srca', 'use on', 'wait 6', 'use off', 'wait 12', 'wizard', 'say srce', 'slot 1', 'wait 5', 'use on', 'wait 44', 'use off', 'wait 30', 'wizard', 'slot 0', 'wait 4', 'use on', 'wait 6', 'use off', 'wait 14', 'wizard', 'say mana', 'slot 3', 'wait 3', 'use on', 'wait 2', 'use off', 'wait 5', 'wizard',
  'say napitek', 'slot 2', 'wait 4', 'use on', 'wait 40', 'use off', 'wait 20', 'wizard', 'slot 0', 'wait 4', 'wizard right', 'wait 4', 'shot p-vrstica', 'inventory own', 'wait 8', 'mouse -34 -45', 'wait 2', 'shot p-inventar', 'wizard heart', 'mouse 30 -70', 'wait 4', 'shot p-knjiga', 'wizard take', 'wait 12', 'wizard', 'close', 'mouse off', 'wait 5',
  'say srce nazaj', 'cmd clear @p customnpcs:elixir_of_wizardry', 'cmd clear @p customnpcs:heart_of_wizard', 'cmd replaceitem entity @p slot.hotbar.1 customnpcs:heart_of_wizard 1 0 {RwWizard:{Level:5,Xp:2500,Mana:120f}}', 'slot 1', 'wait 6', 'use on', 'wait 44', 'use off', 'wait 20', 'wizard', 'cmd gamemode 1', 'wait 5', 'say konec', 'wait 5', 'quit'); }
console.log(o.join('\n'));
