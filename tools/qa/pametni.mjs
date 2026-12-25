// QA pametni NPC (M21): zapise tools/qa/pametni.txt - dvoboj dveh, dvoboj z leve in desne, ceta za gospodarjem, ekipa pri delu, vmesnik.
// Uporaba: node tools/qa/pametni.mjs [dvoboj,ceta,delo]   nato qa-igra.ps1 -Scenarij pametni
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
const what = (process.argv[2] || 'dvoboj,ceta,delo').split(',');
const out = [], L = s => out.push(s), X = 1200, Z = 1200, Y = 100;
const IRON = ['iron_sword', 'iron_helmet', 'iron_chestplate', 'iron_leggings', 'iron_boots', 'shield', 'cooked_beef 16'];
L('/gamemode spectator'); L('!hud 0'); L('!render 10'); L('/time set 3000'); L('/weather clear 100000');
for (const r of ['doDaylightCycle false', 'doMobSpawning false', 'commandBlockOutput false', 'sendCommandFeedback false', 'logAdminCommands false']) L(`/gamerule ${r}`);
for (const t of ['rdeci', 'modri', 'gospod', 'delavci']) L(`/smart remove ${t}`);
if (what.includes('dvoboj')) {
  L(`/tp @p ${X} ${Y + 6} ${Z - 14} 0 25`); L('!wait 60');
  L('/kill @e[type=customnpcs:customnpc,r=200]'); L('/kill @e[type=item,r=200]');
  L(`/fill ${X - 24} ${Y - 1} ${Z - 24} ${X + 24} ${Y - 1} ${Z + 24} grass`);
  L(`/fill ${X - 24} ${Y} ${Z - 24} ${X + 24} ${Y + 6} ${Z + 24} air`);
  L(`/smart new rdeci 1 ${X - 12} ${Y} ${Z}`); L(`/smart new modri 1 ${X + 12} ${Y} ${Z}`); L('!wait 60');
  for (const i of IRON) { L(`/smart give rdeci ${i}`); L(`/smart give modri ${i}`); }
  L('!wait 20');
  L(`!cam ${X} ${Y + 5} ${Z - 11} 0 25 1`); L(`!look ${X} ${Y + 1} ${Z}`); L('!wait 20');
  L('!rec pametni-dvoboj 30');
  L('/smart rdeci fight modri'); L('/smart modri fight rdeci');
  for (let i = 0; i < 6; i++) { L('!wait 60'); L(`!shot dvoboj-${i}`); }
  L('!rec stop'); L('/smart info rdeci'); L('/smart info modri'); L('!look off');
  L('/smart remove rdeci'); L('/smart remove modri');
}
if (what.includes('ceta')) {
  L(`/tp @p ${X} ${Y + 8} ${Z - 16} 0 25`); L('!wait 40');
  L(`/fill ${X - 24} ${Y - 1} ${Z - 24} ${X + 24} ${Y - 1} ${Z + 24} grass`);
  L('/kill @e[type=customnpcs:customnpc,r=200]');
  L(`/smart new gospod 1 ${X - 18} ${Y} ${Z}`); L('!wait 60');
  for (const i of IRON) L(`/smart give gospod ${i}`);
  for (let i = 0; i < 6; i++) L(`/summon customnpcs:customnpc ${X - 14 + i * 2} ${Y} ${Z + 5 - i % 3 * 4} {Name:"Moz${i}",Faction:0}`);
  L('/smart gospod recruit 6');
  L(`!cam ${X - 8} ${Y + 7} ${Z - 14} 0 30 1`);
  for (let i = 0; i < 3; i++) { L('!wait 120'); L(`!shot ceta-zbira-${i}`); }
  L(`/smart gospod go ${X + 18} ${Y} ${Z}`); L(`!cam ${X + 6} ${Y + 7} ${Z - 14} 0 30 60`);
  L('!rec pametni-ceta 30');
  for (let i = 0; i < 4; i++) { L('!wait 40'); L(`!shot ceta-pot-${i}`); }
  L('!rec stop'); L('/smart info gospod');
}
if (what.includes('delo')) {
  L('!ground 700 700'); L('!wait 60'); L('/smart new delavci 4'); L('!wait 40'); L('/smart delavci beat'); L('/gamerule doMobSpawning true');
  for (let i = 0; i < 10; i++) { L('!wait 110'); L('/smart tp delavci'); L('!wait 2'); L(i % 2 ? '/tp @p ~-3 ~2 ~-3 -45 35' : '/tp @p ~4 ~3 ~2 116 35'); L('!wait 8'); L(`!shot delo-${i}`); }
  L('/smart info delavci');
}
if (what.includes('gui')) {
  L(`/tp @p ${X} ${Y} ${Z - 3} 0 12`); L('!wait 60');
  L(`/fill ${X - 24} ${Y - 1} ${Z - 24} ${X + 24} ${Y - 1} ${Z + 24} grass`); L('/kill @e[type=customnpcs:customnpc,r=200]');
  L('/gamemode creative'); L('/clear @p'); L('/give @p customnpcs:npcwand'); L(`/smart new gospod 1 ${X} ${Y} ${Z}`); L('!wait 50'); L('/smart gospod stop'); L('!wait 10');
  L(`/tp @e[type=customnpcs:customnpc,c=1] ${X} ${Y} ${Z}`); L(`/tp @p ${X} ${Y} ${Z - 2.5} 0 12`); L('!wait 6'); L('!use'); L('!wait 20'); L('!shot gui-0');
  L('!mouse 624 144'); L('!wait 5'); L('!click 312 72'); L('!wait 20'); L('!shot gui-1'); L('!button Edit'); L('!wait 20'); L('!shot gui-2'); L('!screen'); L('!close');
}
if (what.includes('pogovor')) { // potrebuje RwSmartClaude=2; besede gredo programu Claude
  L(`/tp @p ${X} ${Y} ${Z - 3} 0 12`); L('!wait 60');
  L(`/fill ${X - 24} ${Y - 1} ${Z - 24} ${X + 24} ${Y - 1} ${Z + 24} grass`); L('/kill @e[type=customnpcs:customnpc,r=200]');
  L(`/smart new druzba 2 ${X} ${Y} ${Z}`); L('!wait 60'); L('/smart druzba guard'); L('!wait 60'); L(`/tp @p ${X} ${Y} ${Z - 3} 0 12`); L(`/tp @e[type=customnpcs:customnpc,c=1] ${X} ${Y} ${Z}`); L('!wait 3');
  L('/gamemode creative'); L('!hud 1'); L('/smart say kdo si in kaj znas?'); for (let i = 0; i < 6; i++) { L('!wait 35'); L(`!shot pogovor-${i}`); }
  L('/smart say greste z mano, prosim? rabim druzbo'); for (let i = 6; i < 12; i++) { L('!wait 35'); L(`!shot pogovor-${i}`); } L('/smart info druzba'); L('!wait 5');
}
L('!echo KONEC'); L('!quit');
writeFileSync(join(dirname(fileURLToPath(import.meta.url)), 'pametni.txt'), out.join('\n') + '\n');
console.log(out.length + ' ukazov');
