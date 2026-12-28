// node uroki.mjs <pogled> <dan|noc> <palica[:stopnja[,stopnja]] ...> > keys.txt : uroki M44, vsak na svojem kraju proti tarcam; slike gun-<predpona><palica><stopnja>-a.. (GunHarness)
// pogled: 0 iz oci, 1 od zadaj, ali "stopinje/nagib/oddaljenost"; predpona=x, dalec=blokov do tarc, brez (konca z quit), teren (stopnice)
const [view, time, ...what] = process.argv.slice(2);
const opt = k => (what.find(w => w.startsWith(k + '=')) || '').split('=')[1], pre = opt('predpona') || '', far = +(opt('dalec') || 9);
// drzanje, nato cakanja med slikami po izpustu
const T = {
  wooden: [[5, [2, 3, 4]], [10, [5, 6, 20]], [13, [8, 20, 30]], [16, [12, 14, 60]], [18, [12, 4, 5, 9]], [30, [10, 12, 20, 60]]],
  stone: [[6, [3, 4, 6]], [10, [4, 5, 6]], [17, [6, 4, 4]], [14, [6, 20, 120, 6, 6]], [20, [6, 12, 20, 8]], [30, [14, 8, 8, 4, 8]]],
  bronze: [[4, [1, 1, 2]], [8, [1, 3, 4]], [10, [1, 2, 4]], [14, [4, 6, 12, 20]], [14, [1, 2, 5]], [28, [20, 20, 25, 30, 40, 15]]],
  iron: [[5, [3, 5, 5]], [10, [6, 10, 10]], [40, [3, 4, 8]], [14, [4, 20, 30, 12]], [16, [5, 12, 40]], [28, [10, 10, 5, 4, 8, 30]]],
  golden: [[6, [1, 2, 3]], [10, [6, 20]], [15, [12, 25, 30]], [14, [4, 20, 36, 4]], [18, [6, 8, 10, 12]], [28, [12, 14, 20, 40]]],
  diamond: [[5, [2, 2, 3]], [9, [8, 20]], [30, [2]], [15, [6, 12, 30, 12]], [20, [12, 14, 6, 20]], [30, [14, 14, 6, 4, 4, 8]]],
  emerald: [[5, [2, 3, 4]], [6, [3, 6, 5]], [10, [3, 5, 12]], [15, [8, 14, 24]], [16, [6, 10, 16]], [30, [14, 14, 8, 10, 14, 20]]],
  frost: [[5, [2, 2, 3]], [8, [6, 20, 20]], [14, [3, 3, 6]], [16, [4, 6, 8, 12]], [20, [3, 7, 6, 8, 20]], [30, [6, 12, 34, 28, 3, 5, 8]]],
  mithril: [[7, [1, 2, 3]], [9, [6, 20]], [18, [10, 30]], [15, [8, 8, 8, 12]], [18, [5, 6, 6, 8]], [30, [20, 14, 14, 10, 6, 6, 10]]],
  demonic: [[7, [4, 6, 6]], [10, [6, 14, 20]], [16, [4, 6, 5]], [14, [6, 20, 30]], [18, [8, 8, 8, 4, 6]], [30, [14, 12, 6, 6, 10, 6, 6, 8]]],
};
const orbit = view.includes('/') ? view.split('/').join(' ') : null;
const o = ['cmd gamerule doMobSpawning false', 'cmd gamerule doDaylightCycle false', 'cmd gamerule sendCommandFeedback false', 'cmd gamerule doMobLoot false', 'cmd time set ' + (time === 'noc' ? 16500 : 4500), 'cmd weather clear', 'cmd gamemode 1', 'gui ' + (orbit ? 'off' : 'on'), 'orbit ' + (orbit || 'off')];
let n = Math.floor(Math.random() * 60);
for (const w of what) {
  if (w.includes('=') || !T[w.split(':')[0]]) continue;
  const [k, tiers] = w.split(':');
  for (const t of (tiers || '1,2,3,4,5,6').split(',').map(Number)) {
    const [hold, after] = T[k][t - 1], x = 1000 + n++ * 64, name = `${pre}${k}${t}`;
    o.push('say ' + name, `cmd tp @p ${x} 4 0 0 4`, 'wait 25', 'view ' + (orbit ? 1 : view), 'slot 0', `cmd replaceitem entity @p slot.hotbar.0 variedcommodities:${k}_staff`, 'cmd kill @e[type=!player]', `cmd fill ${x - 14} 4 -10 ${x + 14} 20 30 air`, 'wait 3');
    if (what.includes('teren')) o.push(`cmd fill ${x - 5} 4 5 ${x + 1} 4 16 grass`, `cmd fill ${x - 3} 5 7 ${x + 3} 5 14 stone`, `cmd fill ${x + 2} 4 1 ${x + 5} 4 6 stonebrick`);
    for (const [dx, dz, m] of [[0, 0, 'husk'], [2.5, 2, 'husk'], [-2.5, 1.5, 'vindication_illager'], [-1, 3.4, 'husk']]) o.push(`cmd summon ${m} ${x + dx} ${what.includes('teren') ? 6 : 4} ${far + dz} {NoAI:1,Rotation:[180f],HandItems:[{},{}],Attributes:[{Name:"generic.maxHealth",Base:200}],Health:200f}`);
    o.push('wait 12', 'wizard pick ' + t, 'look 0 4', 'wait 2', 'aim', 'wait 2', 'use on', `wait ${Math.round(hold * 0.8)}`, `shot ${name}-a`, `wait ${Math.max(1, Math.round(hold * 0.35))}`, 'use off');
    after.forEach((q, i) => o.push('wait ' + q, `shot ${name}-${'bcdefghij'[i]}`));
    o.push('staff', 'near', 'wait 14');
  }
}
o.push('say konec'); if (!what.includes('brez')) o.push('quit');
console.log(o.join('\n'));
