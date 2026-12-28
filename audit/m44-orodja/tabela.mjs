// node tabela.mjs : tabela vseh 60 urokov za docs/UPORABNIKI.md neposredno iz Spell.java
import fs from 'fs';
const s = fs.readFileSync('dev/src/patch/java/noppes/npcs/rework/staffs/Spell.java', 'utf8');
const all = [...s.matchAll(/^    [A-Z]+\((\d+), (\d+), (\d+), ([\d.]+)F?, "([^"]+)", ((?:"[^"]*"(?:, )?)+)\)/gm)].map(m => ({ mana: +m[1], rest: +m[3], name: m[5], words: [...m[6].matchAll(/"([^"]*)"/g)].map(x => x[1]).join(' ') }));
if (all.length !== 60) throw new Error('urokov: ' + all.length);
const staffs = ['Wooden', 'Stone', 'Bronze', 'Iron', 'Golden', 'Diamond', 'Emerald', 'Frost', 'Mithril', 'Demonic'];
console.log('| Staff | 1 | 2 | 3 | 4 | 5 | 6 |\n|---|---|---|---|---|---|---|');
staffs.forEach((k, i) => console.log(`| **${k}** | ` + all.slice(i * 6, i * 6 + 6).map(x => `**${x.name}.** ${x.words}`).join(' | ') + ' |'));
