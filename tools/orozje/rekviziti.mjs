// M24: majhni predmeti: naboji (tudi kot predmeti v torbi), tulci, raketa v letu, celica energije.
import { Gun } from './lib.mjs';
export const guns = [];
const add = (id, f) => { const g = new Gun(id); g.prop = true; f(g); guns.push(g); };
add('casing', g => { g.tube('body', 'brass', -1.2, 1.2, 0, 0.5, { n: 6 }); g.tube('body', 'bore', 1.2, 1.25, 0, 0.35, { n: 6 }); });
add('shell', g => { g.tube('body', 'red', -1.4, 2.6, 0, 0.95, { n: 8 }); g.tube('body', 'brass', -2.6, -1.4, 0, 1.0, { n: 8 }); });
add('round', g => { g.tube('body', 'brass', -4, 1.4, 0, 1, { n: 8 }); g.cone('body', 'brass', 1.4, 2.2, 0, 1, 0.72, { n: 8 }); g.cone('body', 'copper', 2.2, 5.4, 0, 0.72, 0.15, { n: 8 }); });
add('grenade', g => { g.tube('body', 'brass', -4, 0.6, 0, 1.7, { n: 10 }); g.tube('body', 'olive', 0.6, 2.4, 0, 1.6, { n: 10 }); g.cone('body', 'orange', 2.4, 4.6, 0, 1.6, 0.6, { n: 10 }); });
add('rocket', g => {
  g.tube('body', 'steel', -14, 0, 0, 1.2); g.cone('body', 'olive', -2, 3, 0, 1.3, 3.5, { n: 10 }); g.tube('body', 'olive', 3, 7.5, 0, 3.5, { n: 10 }); g.tube('body', 'brass', 4.6, 5.4, 0, 3.6, { n: 10 }); g.cone('body', 'olive', 7.5, 15, 0, 3.5, 1.1, { n: 10 }); g.cone('body', 'steel', 15, 17.4, 0, 1.1, 0.5);
  for (const rl of [0, 90]) g.box('body', 'gun', -14, -9.6, -3.6, 3.6, 0.4, { rl });
});
add('cell', g => { g.bar('body', 'gun', -3.4, -2, -2.4, 2.4, 4.8, 0.6); g.bar('body', 'gun', 2, 3.4, -2.4, 2.4, 4.8, 0.6); g.bar('body', 'glass', -2, 2, -2, 2, 4, 0.5); g.both(2.2, x => g.box('body', 'silver', -2, 2, -0.5, 0.5, 0.5, { x })); });
