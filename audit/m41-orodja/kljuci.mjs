// node kljuci.mjs <pogled> <dan|noc> <palica,palica,...> [predpona] > keys.txt : za vsako palico tarce, drzanje, izpust in slike po tikih (GunHarness)
// pogled: 0 iz oci, 1 od zadaj, ali "stopinje/nagib/oddaljenost" (kamera kroz igralca)
const [view, time, list, pre = ''] = process.argv.slice(2);
const S = { wooden: [13, [3, 6, 9, 16, 40]], stone: [19, [2, 5, 3, 3, 4]], bronze: [12, [1, 2, 3, 6]], iron: [46, [2, 3, 4, 8, 14]], golden: [17, [4, 7, 10, 16, 40]], diamond: [30, [2]], emerald: [12, [3, 7, 5, 3]], frost: [16, [2, 3, 4, 10, 45]], mithril: [20, [4, 10, 20, 50]], demonic: [18, [2, 4, 5, 6, 12]], elemental: [30, [2, 10]] };
const orbit = view.includes('/') ? view.split('/').join(' ') : null;
const o = ['cmd gamerule doMobSpawning false', 'cmd gamerule doDaylightCycle false', 'cmd gamerule sendCommandFeedback false', 'cmd gamerule doMobLoot false', 'cmd time set ' + (time === 'noc' ? 16500 : 4500), 'cmd weather clear', 'gui ' + (orbit ? 'off' : 'on'), 'orbit ' + (orbit || 'off')];
let n = 0;
for (const k of list.split(',')) {
  const [hold, after] = S[k], x = 1000 + n++ * 48;
  o.push('say ' + k, `cmd tp @p ${x} 4 0 0 4`, 'wait 25', 'view ' + (orbit ? 1 : view), 'slot 0', `cmd replaceitem entity @p slot.hotbar.0 variedcommodities:${k}_staff`, 'cmd kill @e[type=!player]', `cmd fill ${x - 14} 4 -10 ${x + 14} 20 30 air`, 'wait 3');
  for (const [dx, dz, w] of [[0, 9, 'husk'], [2.5, 11, 'husk'], [-2.5, 10.5, 'vindication_illager']]) o.push(`cmd summon ${w} ${x + dx} 4 ${dz} {NoAI:1,Rotation:[180f],HandItems:[{},{}]}`);
  o.push('wait 12', 'look 0 4', 'wait 2', 'aim', 'wait 2', 'use on', `wait ${Math.round(hold * 0.55)}`, `shot ${pre}${k}-a`, `wait ${Math.round(hold * 0.45)}`, `shot ${pre}${k}-b`, 'staff', 'use off');
  after.forEach((w, i) => o.push('wait ' + w, `shot ${pre}${k}-${'cdefgh'[i]}`));
  o.push('staff', 'near', 'wait 20');
}
console.log(o.join('\n'));
