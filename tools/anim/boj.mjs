// M19: the moves of an army in battle. Writes dev/src/patch/resources/assets/rwbattle/moves.animation.json (same format as
// the M16 clips). Run: node tools/anim/boj.mjs   The game also reads customnpcs/battle/moves.animation.json over it.
//
// Bones (degrees; the figure looks forward, its right hand holds the weapon):
//   root   whole body about the feet: x + forward, y + turns to its right, z + leans to its left; position [right, up, forward] in pixels
//   torso  above the waist (carries head and arms): x + forward, y + right shoulder back, z + leans left
//   head   added to where it looks
//   arm_r, arm_l   angles of the arm: x -90 straight forward, -180 up; y inwards is - for the right and + for the left arm;
//                  z outwards is + for the right and - for the left arm
//   leg_r, leg_l   added to the walk: x - forward, + back. The body sinks by itself when the legs part.
//   hand_r, hand_l the wrist: x 0 = blade across the arm (up when the arm is level), 80 = blade in line with the arm
// A key is [time, x, y, z, easing?]; the easing belongs to the way to this key.
// with: 'sword axe blunt point' says for which weapons a blow is made (Edge.java); without it, for every weapon of these arms.
import { writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const out = {};
const S = 'easeInOutSine', IN = 'easeInQuad', OUT = 'easeOutQuad', SNAP = 'easeInCubic', LAND = 'easeOutCubic';
// The keys below are written for a quick arm; men in armour are slower. A blow gets a long back-swing and a long way back,
// the swing itself stays sharp; everything else is stretched evenly.
const EVEN = { stance: 1.7, shoot: 1.1, ride: 1.15, block: 1.2, hurt: 1.35, down: 1.1, feint: 1.45, taunt: 1.3, cheer: 1.6 };
function slower(battle) {
  if (battle.kind !== 'attack' && battle.kind !== 'charge' && battle.kind !== 'shove') return t => t * EVEN[battle.kind];
  const a = Math.max(0, battle.hit - 0.13), b = battle.hit + 0.07, back = battle.kind === 'charge' ? 1.3 : 1.6;
  return t => Math.min(t, a) * back + Math.max(0, Math.min(t, b) - a) * 1.25 + Math.max(0, t - b) * 1.45;
}
// Men in armour are heavy and spare their strength (owner, 29. 12. 2026: less exaggerated, but beautiful). The older clips are written large;
// here every bone keeps only a part of its way from the pose the clip ends in: trunk, hips and legs about half, the arm nearly all, the blade everything.
// [root turn, root way, torso, head, arms, legs]; a clip with own: true is written in its true size and stays as it is.
const PART = { attack: [0.5, 0.5, 0.52, 0.4, 0.86, 0.6], charge: [0.5, 0.5, 0.52, 0.4, 0.86, 0.6], shove: [0.6, 0.6, 0.6, 0.5, 0.9, 0.6], ride: [1, 1, 0.65, 0.5, 0.88, 1],
  block: [0.55, 0.6, 0.6, 0.6, 0.88, 0.7], hurt: [0.5, 0.6, 0.5, 0.5, 0.5, 0.55], down: [1, 1, 0.7, 0.6, 0.55, 0.75], feint: [0.6, 0.6, 0.6, 0.6, 0.6, 0.7], taunt: [0.6, 0.6, 0.6, 0.6, 0.8, 0.8], cheer: [0.6, 0.6, 0.6, 0.6, 0.85, 1] };
const PLACE = { root: 0, torso: 2, head: 3, arm_r: 4, arm_l: 4, leg_r: 5, leg_l: 5 };
function calm(bone, ch, keys, battle) {
  const part = PART[battle.kind];
  if (battle.own || !part || !(bone in PLACE) || battle.arms === 'pike' || battle.kind === 'shoot') return keys;
  const g = part[PLACE[bone] + (ch === 'position' ? 1 : 0)], end = keys[keys.length - 1];
  return keys.map(([t, x, y, z, e]) => {
    const v = [x, y, z].map((n, i) => end[i + 1] + (n - end[i + 1]) * g * (ch === 'position' && i === 1 && battle.kind !== 'down' ? 0.7 : 1));
    if (bone.startsWith('arm')) v[0] = Math.max(v[0], -158); // an arm straight up looks like a puppet's
    return [t, ...v.map(n => Math.round(n * 10) / 10), e];
  });
}
// A blow begins in the feet: hips and legs are a little ahead, then the trunk, then the arm, and the blade comes last.
const LEAD = { root: -0.03, leg_r: -0.04, leg_l: -0.04, torso: -0.015, head: -0.03, arm_r: 0, arm_l: 0, hand_r: 0.015, hand_l: 0 };
function clip(name, length, battle, bones, loop) {
  const b = {}, at = slower(battle), r = t => Math.round(at(t) * 1000) / 1000, blow = battle.kind === 'attack' && battle.arms !== 'pike';
  length = r(length);
  if (battle.hit) battle = { ...battle, hit: r(battle.hit) };
  for (const [bone, tracks] of Object.entries(bones)) {
    const t = Array.isArray(tracks) ? { rotation: tracks } : tracks;
    b[bone] = {};
    for (const [ch, keys] of Object.entries(t)) {
      b[bone][ch] = {};
      const last = keys[keys.length - 1][0];
      for (const [time, x, y, z, e] of calm(bone, ch, keys, battle)) b[bone][ch][String(r(blow && time > 0 && time < last ? Math.max(0.01, time + LEAD[bone]) : time))] = { vector: [x, y, z], easing: e || S };
    }
  }
  if (battle.own) { battle = { ...battle }; delete battle.own; }
  out[name] = { animation_length: length, ...(loop ? { loop: true } : {}), battle, bones: b };
}
const attack = (name, length, hit, arms, o, bones) => clip(name, length, { kind: 'attack', arms, hit, weight: 1, step: 0.5, push: 0.12, ward: 1, heavy: false, sound: 'swing', ...o }, bones);

// ------------------------------------------------------------------ how they stand and run (loops)
// Standing on guard is breathing: one slow rise and fall, knees soft, shoulders down.
const stance = (name, length, bones) => clip(name, length, { kind: 'stance' }, bones, true);
const wave = (l, a, b) => [[0, ...a], [l / 2, ...b], [l, ...a]], still = (l, a) => [[0, ...a], [l, ...a]], breath = l => [[0, 0, 0, 0], [l / 2, 0, -0.35, 0], [l, 0, 0, 0]];
const guard = (name, l, yaw, torso, bones, legs = 15) => stance('guard.' + name, l, {
  root: { rotation: still(l, [0, yaw, 0]), position: breath(l) }, torso: wave(l, torso, [torso[0] + 1.5, torso[1] + 1, 0]), ...bones,
  leg_l: still(l, [-legs, 0, -3]), leg_r: still(l, [legs, 0, 4]) });
guard('blade', 1.8, 16, [7, 5, 0], {
  arm_r: wave(1.8, [-50, -8, 9], [-53, -9, 8]), hand_r: wave(1.8, [8, 0, 0], [5, 0, 0]), arm_l: wave(1.8, [-32, 20, -13], [-30, 19, -13]) });
guard('shield', 1.9, 24, [8, 6, 0], {
  head: still(1.9, [2, -10, 0]), arm_l: wave(1.9, [-70, 24, -3], [-72, 25, -3]), hand_l: still(1.9, [0, 0, 0]),
  arm_r: wave(1.9, [-34, 0, 14], [-37, -1, 13]), hand_r: still(1.9, [-4, 0, 0]) }, 16);
guard('heavy', 2.1, 20, [8, 12, 0], {
  arm_r: wave(2.1, [-60, -26, 5], [-63, -26, 5]), hand_r: still(2.1, [-6, 0, -8]), arm_l: wave(2.1, [-64, 44, 0], [-67, 44, 0]) }, 16);
guard('spear', 1.9, 30, [8, 2, 0], {
  head: still(1.9, [0, -16, 0]), arm_r: wave(1.9, [-32, -28, 10], [-30, -28, 10]), hand_r: wave(1.9, [30, 0, 0], [28, 0, 0]), arm_l: wave(1.9, [-64, 10, 0], [-66, 10, 0]) }, 17);
guard('fists', 1.4, 22, [9, 4, 0], {
  arm_r: wave(1.4, [-88, -20, 4], [-91, -21, 4]), arm_l: wave(1.4, [-78, 26, -4], [-76, 26, -4]) }, 13);
stance('guard.bow', 2.0, {
  root: still(2, [0, 26, 0]), torso: wave(2, [2, 0, 0], [3, 1, 0]), head: still(2, [0, -20, 0]),
  arm_r: wave(2, [-36, -28, 6], [-38, -28, 6]), arm_l: wave(2, [-40, 32, 0], [-38, 32, 0]), leg_l: still(2, [-9, 0, -3]), leg_r: still(2, [9, 0, 3]) });
// at a run: a little forward, the weapon low at his side or on the shoulder, the free arm swings
stance('run.blade', 0.6, {
  torso: wave(0.6, [13, 5, 0], [14, -4, 0]), head: still(0.6, [-8, 0, 0]),
  arm_r: wave(0.6, [-44, -2, 13], [-30, -2, 14]), hand_r: wave(0.6, [-14, 0, 0], [-18, 0, 0]), arm_l: wave(0.6, [20, 0, -9], [-32, 4, -9]) });
stance('run.shield', 0.6, {
  torso: wave(0.6, [14, 5, 0], [15, 1, 0]), head: still(0.6, [-8, 0, 0]), arm_l: wave(0.6, [-68, 26, -2], [-71, 24, -2]),
  arm_r: wave(0.6, [-42, 0, 14], [-28, 0, 15]), hand_r: wave(0.6, [-12, 0, 0], [-16, 0, 0]) });
stance('run.heavy', 0.7, {
  torso: wave(0.7, [13, 16, 0], [14, 12, 0]), head: still(0.7, [-8, -12, 0]),
  arm_r: wave(0.7, [-64, -12, 12], [-68, -14, 12]), hand_r: still(0.7, [-26, 0, 0]), arm_l: wave(0.7, [-62, 52, 0], [-66, 50, 0]) });
stance('run.spear', 0.6, {
  torso: wave(0.6, [13, 10, 0], [14, 6, 0]), head: still(0.6, [-8, -8, 0]), arm_r: wave(0.6, [-24, -18, 9], [-28, -18, 9]), hand_r: still(0.6, [22, 0, 0]),
  arm_l: wave(0.6, [-56, 18, 0], [-60, 18, 0]) });
stance('run.fists', 0.6, {
  torso: wave(0.6, [12, 6, 0], [12, -6, 0]), head: still(0.6, [-8, 0, 0]), arm_r: wave(0.6, [22, 0, 7], [-48, -6, 5]), arm_l: wave(0.6, [-48, 6, -5], [22, 0, -7]) });
stance('run.bow', 0.6, {
  torso: still(0.6, [10, 0, 0]), arm_r: wave(0.6, [-28, -18, 6], [-38, -18, 6]), arm_l: wave(0.6, [-38, 18, 0], [-28, 18, 0]) });
// on horseback
for (const a of ['blade', 'shield', 'heavy', 'fists', 'bow']) stance('ride.' + a, 0.7, {
  torso: [[0, 11, 5, 0], [0.35, 14, 4, 0], [0.7, 11, 5, 0]], head: [[0, -6, 0, 0], [0.7, -6, 0, 0]],
  arm_r: [[0, -62, -4, 18], [0.35, -56, -4, 19], [0.7, -62, -4, 18]], hand_r: [[0, -14, 0, 0], [0.7, -14, 0, 0]],
  arm_l: [[0, -58, 16, 0], [0.35, -48, 16, 0], [0.7, -58, 16, 0]] });
stance('ride.spear', 0.7, {
  torso: [[0, 20, 10, 0], [0.35, 26, 8, 0], [0.7, 20, 10, 0]], head: [[0, -10, -6, 0], [0.7, -10, -6, 0]],
  arm_r: [[0, -22, -10, 10], [0.35, -18, -10, 10], [0.7, -22, -10, 10]], hand_r: [[0, 14, 0, 0], [0.7, 14, 0, 0]],
  arm_l: [[0, -58, 16, 0], [0.35, -48, 16, 0], [0.7, -58, 16, 0]] });

// ------------------------------------------------------------------ one hand: blade, axe, mace
attack('slash', 0.75, 0.35, 'blade shield', { weight: 3, with: 'sword' }, {
  root: { rotation: [[0, 0, 26, 0], [0.22, 0, 38, 0, OUT], [0.38, 6, -24, 0, SNAP], [0.75, 0, 8, 0]], position: [[0, 0, 0, 0], [0.22, 0, 0, -1.5], [0.38, 0, 0, 5, SNAP], [0.55, 0, 0, 4], [0.75, 0, 0, 0]] },
  torso: [[0, 8, 24, 0], [0.22, 2, 44, -4, OUT], [0.38, 22, -40, 6, SNAP], [0.52, 20, -46, 4, LAND], [0.75, 12, 0, 0]], head: [[0, 0, -30, 0], [0.22, 0, -50, 0], [0.38, -8, 40, 0], [0.75, 0, 0, 0]],
  arm_r: [[0, -80, 30, 24], [0.22, -96, 52, 30, OUT], [0.38, -84, -40, 0, SNAP], [0.52, -62, -66, -6, LAND], [0.75, -56, -14, 8]],
  hand_r: [[0, 10, 0, 0], [0.22, 6, 0, 30], [0.34, 66, 0, 40, IN], [0.52, 74, 0, 30], [0.75, 14, 0, 0]],
  arm_l: [[0, -50, 20, -16], [0.22, -64, 34, -10], [0.38, -10, 0, -46, SNAP], [0.75, -44, 20, -20]],
  leg_r: [[0, 16, 0, 4], [0.22, 26, 0, 6], [0.38, -34, 0, 4, SNAP], [0.55, -32, 0, 4], [0.75, 6, 0, 4]], leg_l: [[0, -18, 0, -3], [0.22, -14, 0, -3], [0.38, 30, 0, -4, SNAP], [0.55, 28, 0, -4], [0.75, -8, 0, -3]] });
attack('back', 0.75, 0.35, 'blade shield', { weight: 2, with: 'sword' }, {
  root: { rotation: [[0, 0, 0, 0], [0.22, 2, -30, 0, OUT], [0.38, 4, 34, 0, SNAP], [0.75, 0, 16, 0]], position: [[0, 0, 0, 0], [0.38, 0, 0, 4, SNAP], [0.75, 0, 0, 0]] },
  torso: [[0, 12, -20, 0], [0.22, 14, -46, 4, OUT], [0.38, 12, 40, -6, SNAP], [0.52, 8, 48, -6, LAND], [0.75, 12, 6, 0]], head: [[0, 0, 20, 0], [0.22, 0, 50, 0], [0.38, 0, -44, 0], [0.75, 0, 0, 0]],
  arm_r: [[0, -76, -50, 0], [0.22, -92, -78, -4, OUT], [0.38, -84, 20, 26, SNAP], [0.52, -70, 46, 40, LAND], [0.75, -56, -8, 10]],
  hand_r: [[0, 20, 0, 0], [0.22, -12, 0, -30], [0.36, 66, 0, -40, IN], [0.52, 74, 0, -30], [0.75, 14, 0, 0]],
  arm_l: [[0, -40, 30, -20], [0.22, -70, 50, 0], [0.38, 12, 0, -50, SNAP], [0.75, -44, 20, -20]],
  leg_l: [[0, -20, 0, -3], [0.38, -34, 0, -4, SNAP], [0.75, -18, 0, -3]], leg_r: [[0, 18, 0, 4], [0.38, 32, 0, 6, SNAP], [0.75, 18, 0, 4]] });
attack('chop', 0.9, 0.45, 'blade shield', { weight: 1.5, with: 'sword axe blunt', heavy: true, push: 0.2, ward: 0.8, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 14, 0], [0.3, -10, 20, 0, OUT], [0.46, 14, -8, 0, SNAP], [0.9, 0, 12, 0]], position: [[0, 0, 0, 0], [0.3, 0, 1.5, -2, OUT], [0.46, 0, -1, 7, SNAP], [0.65, 0, -1, 6], [0.9, 0, 0, 0]] },
  torso: [[0, 4, 14, 0], [0.3, -20, 28, 0, OUT], [0.46, 42, -18, 0, SNAP], [0.62, 46, -20, 0, LAND], [0.9, 12, 4, 0]], head: [[0, 0, -10, 0], [0.3, 14, -20, 0], [0.46, -24, 12, 0], [0.9, 0, 0, 0]],
  arm_r: [[0, -130, 0, 10], [0.3, -196, 6, 14, OUT], [0.46, -62, -16, 0, SNAP], [0.62, -30, -22, -4, LAND], [0.9, -56, -8, 10]],
  hand_r: [[0, 0, 0, 0], [0.3, -34, 0, 0], [0.44, 40, 0, 0, IN], [0.62, 54, 0, 0], [0.9, 12, 0, 0]],
  arm_l: [[0, -60, 20, -14], [0.3, -110, 10, -20, OUT], [0.46, 20, 0, -30, SNAP], [0.9, -44, 20, -20]],
  leg_r: [[0, 14, 0, 4], [0.3, 22, 0, 4], [0.46, -40, 0, 4, SNAP], [0.65, -38, 0, 4], [0.9, 8, 0, 4]], leg_l: [[0, -14, 0, -3], [0.3, -8, 0, -3], [0.46, 36, 0, -4, SNAP], [0.65, 34, 0, -4], [0.9, -12, 0, -3]] });
attack('thrust', 0.7, 0.35, 'blade shield', { weight: 2, with: 'sword point', step: 0.8, sound: 'thrust' }, {
  root: { rotation: [[0, 0, 30, 0], [0.22, 0, 46, 0, OUT], [0.36, 8, -6, 0, SNAP], [0.7, 0, 16, 0]], position: [[0, 0, 0, 0], [0.22, 0, 0, -3, OUT], [0.36, 0, 0, 9, SNAP], [0.48, 0, 0, 8], [0.7, 0, 0, 0]] },
  torso: [[0, 10, 20, 0], [0.22, 6, 36, 0, OUT], [0.36, 24, -34, 0, SNAP], [0.48, 24, -34, 0], [0.7, 12, 4, 0]], head: [[0, 0, -30, 0], [0.22, 0, -50, 0], [0.36, -14, 34, 0], [0.7, 0, 0, 0]],
  arm_r: [[0, -36, 0, 14], [0.22, 14, 6, 16, OUT], [0.36, -88, -4, 0, SNAP], [0.48, -86, -4, 0], [0.7, -56, -8, 10]],
  hand_r: [[0, 50, 0, 0], [0.22, 0, 0, 0], [0.36, 84, 0, 0, SNAP], [0.48, 84, 0, 0], [0.7, 14, 0, 0]],
  arm_l: [[0, -60, 20, -10], [0.22, -84, 10, -6], [0.36, 24, 0, -36, SNAP], [0.7, -44, 20, -20]],
  leg_r: [[0, 18, 0, 4], [0.22, 24, 0, 4], [0.36, -44, 0, 2, SNAP], [0.5, -42, 0, 2], [0.7, 10, 0, 4]], leg_l: [[0, -18, 0, -3], [0.36, 40, 0, -3, SNAP], [0.5, 38, 0, -3], [0.7, -14, 0, -3]] });
attack('rising', 0.75, 0.35, 'blade', { weight: 1.2, with: 'sword' }, {
  root: { rotation: [[0, 0, 30, 0], [0.2, 10, 40, 0, OUT], [0.37, -8, -20, 0, SNAP], [0.75, 0, 12, 0]], position: [[0, 0, 0, 0], [0.2, 0, -2, 0, OUT], [0.37, 0, 1, 5, SNAP], [0.75, 0, 0, 0]] },
  torso: [[0, 20, 24, 0], [0.2, 32, 44, -8, OUT], [0.37, -8, -34, 6, SNAP], [0.52, -14, -40, 6, LAND], [0.75, 12, 4, 0]], head: [[0, -10, -24, 0], [0.2, -20, -44, 0], [0.37, 6, 34, 0], [0.75, 0, 0, 0]],
  arm_r: [[0, -20, 10, 20], [0.2, 20, 20, 26, OUT], [0.37, -112, -30, 4, SNAP], [0.52, -156, -40, 0, LAND], [0.75, -60, -10, 10]],
  hand_r: [[0, 20, 0, 0], [0.2, 30, 0, 0], [0.37, 72, 0, 0], [0.52, 40, 0, 0], [0.75, 12, 0, 0]],
  arm_l: [[0, -50, 20, -16], [0.37, 24, 0, -40, SNAP], [0.75, -44, 20, -20]],
  leg_r: [[0, 18, 0, 4], [0.37, -26, 0, 4, SNAP], [0.75, 14, 0, 4]], leg_l: [[0, -22, 0, -3], [0.37, 24, 0, -4, SNAP], [0.75, -18, 0, -3]] });
// a wide cut with a full step; it was a whole turn on the spot once, nobody shows an enemy his back
attack('spin', 1.0, 0.55, 'blade', { own: true, weight: 0.6, with: 'sword', heavy: true, push: 0.24, ward: 0.7, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 16, 0], [0.34, 0, 34, 0, OUT], [0.58, 3, -14, 0, SNAP], [0.74, 2, -18, 0, LAND], [1, 0, 16, 0]], position: [[0, 0, 0, 0], [0.34, 0, -0.4, -1, OUT], [0.58, 0, -0.8, 4, SNAP], [0.74, 0, -0.8, 4], [1, 0, 0, 0]] },
  torso: [[0, 7, 5, 0], [0.34, 5, 28, -3, OUT], [0.58, 14, -22, 4, SNAP], [0.74, 15, -28, 3, LAND], [1, 7, 5, 0]],
  arm_r: [[0, -50, -8, 9], [0.34, -88, 40, 26, OUT], [0.58, -82, -30, 4, SNAP], [0.74, -66, -54, 0, LAND], [1, -50, -8, 9]], hand_r: [[0, 8, 0, 0], [0.34, 30, 0, 34], [0.56, 72, 0, 34, IN], [0.74, 78, 0, 24], [1, 8, 0, 0]],
  arm_l: [[0, -32, 20, -13], [0.34, -46, 26, -10], [0.58, -14, 8, -24], [0.74, -14, 8, -24], [1, -32, 20, -13]],
  leg_r: [[0, 15, 0, 4], [0.34, 18, 0, 4], [0.58, -20, 0, 4], [0.74, -20, 0, 4], [1, 15, 0, 4]], leg_l: [[0, -15, 0, -3], [0.34, -12, 0, -3], [0.58, 20, 0, -3], [0.74, 20, 0, -3], [1, -15, 0, -3]] });

// ------------------------------------------------------------------ an axe in one hand: its head is heavy, so it is lifted without haste, falls by its own weight
// and pulls the man after it before he can fetch it back
attack('axe_hew', 0.95, 0.48, 'blade shield', { own: true, weight: 3, with: 'axe', push: 0.18, ward: 0.85, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 16, 0], [0.32, -2, 26, 0, OUT], [0.5, 5, 0, 0, SNAP], [0.66, 5, -4, 0, LAND], [0.95, 0, 16, 0]], position: [[0, 0, 0, 0], [0.32, 0, 0.3, -1, OUT], [0.5, 0, -1, 3.5, SNAP], [0.68, 0, -1.2, 3.2], [0.95, 0, 0, 0]] },
  torso: [[0, 7, 5, 0], [0.32, -3, 24, -3, OUT], [0.5, 20, -14, 4, SNAP], [0.66, 25, -19, 4, LAND], [0.95, 7, 5, 0]],
  arm_r: [[0, -50, -8, 9], [0.18, -96, 6, 16], [0.34, -146, 14, 18, OUT], [0.5, -66, -24, 2, SNAP], [0.67, -28, -34, -2, LAND], [0.95, -50, -8, 9]],
  hand_r: [[0, 8, 0, 0], [0.34, -36, 0, 4], [0.49, 42, 0, 8, IN], [0.67, 58, 0, 6], [0.95, 8, 0, 0]],
  arm_l: [[0, -32, 20, -13], [0.34, -54, 18, -14], [0.5, -20, 10, -20], [0.67, -16, 10, -20], [0.95, -32, 20, -13]],
  leg_r: [[0, 15, 0, 4], [0.32, 18, 0, 4], [0.5, -18, 0, 4], [0.68, -19, 0, 4], [0.95, 15, 0, 4]], leg_l: [[0, -15, 0, -3], [0.32, -12, 0, -3], [0.5, 20, 0, -3], [0.68, 21, 0, -3], [0.95, -15, 0, -3]] });
attack('axe_side', 0.95, 0.46, 'blade shield', { own: true, weight: 2, with: 'axe', push: 0.2, ward: 0.85, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 16, 0], [0.3, 0, 32, 0, OUT], [0.48, 3, -8, 0, SNAP], [0.64, 2, -14, 0, LAND], [0.95, 0, 16, 0]], position: [[0, 0, 0, 0], [0.3, 0, -0.4, -1, OUT], [0.48, 0, -0.8, 3, SNAP], [0.95, 0, 0, 0]] },
  torso: [[0, 7, 5, 0], [0.3, 6, 30, -3, OUT], [0.48, 16, -18, 4, SNAP], [0.64, 17, -27, 4, LAND], [0.95, 7, 5, 0]],
  arm_r: [[0, -50, -8, 9], [0.32, -74, 36, 28, OUT], [0.48, -74, -20, 5, SNAP], [0.64, -56, -46, 0, LAND], [0.95, -50, -8, 9]],
  hand_r: [[0, 8, 0, 0], [0.32, 26, 0, 40], [0.48, 70, 0, 38, IN], [0.64, 78, 0, 26], [0.95, 8, 0, 0]],
  arm_l: [[0, -32, 20, -13], [0.32, -46, 28, -8], [0.48, -16, 8, -22], [0.95, -32, 20, -13]],
  leg_r: [[0, 15, 0, 4], [0.3, 19, 0, 5], [0.48, -16, 0, 5], [0.66, -16, 0, 5], [0.95, 15, 0, 4]], leg_l: [[0, -15, 0, -3], [0.3, -13, 0, -4], [0.48, 18, 0, -4], [0.66, 18, 0, -4], [0.95, -15, 0, -3]] });

// ------------------------------------------------------------------ club, mace, hammer in one hand: short way, all the weight in it
attack('mace_swing', 0.8, 0.4, 'blade shield', { own: true, weight: 3, with: 'blunt', push: 0.24, ward: 0.8, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 16, 0], [0.26, -1, 24, 0, OUT], [0.42, 4, 2, 0, SNAP], [0.54, 4, 0, 0, LAND], [0.8, 0, 16, 0]], position: [[0, 0, 0, 0], [0.26, 0, 0, -1, OUT], [0.42, 0, -0.8, 3, SNAP], [0.56, 0, -0.8, 2.6], [0.8, 0, 0, 0]] },
  torso: [[0, 7, 5, 0], [0.26, 0, 20, -2, OUT], [0.42, 17, -12, 3, SNAP], [0.54, 19, -15, 3, LAND], [0.8, 7, 5, 0]],
  arm_r: [[0, -50, -8, 9], [0.27, -124, 16, 20, OUT], [0.42, -72, -16, 4, SNAP], [0.54, -52, -24, 1, LAND], [0.8, -50, -8, 9]],
  hand_r: [[0, 8, 0, 0], [0.27, -26, 0, 6], [0.41, 36, 0, 10, IN], [0.54, 44, 0, 8], [0.8, 8, 0, 0]],
  arm_l: [[0, -32, 20, -13], [0.27, -46, 20, -13], [0.42, -20, 12, -18], [0.8, -32, 20, -13]],
  leg_r: [[0, 15, 0, 4], [0.26, 17, 0, 4], [0.42, -13, 0, 4], [0.56, -13, 0, 4], [0.8, 15, 0, 4]], leg_l: [[0, -15, 0, -3], [0.42, 15, 0, -3], [0.56, 15, 0, -3], [0.8, -15, 0, -3]] });
attack('mace_back', 0.85, 0.42, 'blade shield', { own: true, weight: 1.5, with: 'blunt', push: 0.24, ward: 0.8, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 10, 0], [0.27, 0, -8, 0, OUT], [0.44, 2, 26, 0, SNAP], [0.85, 0, 16, 0]], position: [[0, 0, 0, 0], [0.44, 0, -0.6, 2.4, SNAP], [0.85, 0, 0, 0]] },
  torso: [[0, 7, 0, 0], [0.27, 8, -24, 2, OUT], [0.44, 12, 18, -3, SNAP], [0.58, 10, 25, -3, LAND], [0.85, 7, 5, 0]],
  arm_r: [[0, -58, -24, 4], [0.27, -92, -62, -2, OUT], [0.44, -78, 8, 20, SNAP], [0.58, -62, 28, 28, LAND], [0.85, -50, -8, 9]],
  hand_r: [[0, 8, 0, 0], [0.27, -10, 0, -26], [0.43, 56, 0, -34, IN], [0.58, 62, 0, -24], [0.85, 8, 0, 0]],
  arm_l: [[0, -32, 20, -13], [0.27, -48, 34, -4], [0.44, -14, 8, -24], [0.85, -32, 20, -13]],
  leg_l: [[0, -15, 0, -3], [0.44, -22, 0, -3], [0.85, -15, 0, -3]], leg_r: [[0, 15, 0, 4], [0.44, 21, 0, 4], [0.85, 15, 0, 4]] });

// ------------------------------------------------------------------ rapier, dagger: from the wrist, a short step, back at once
attack('flick', 0.6, 0.28, 'blade shield', { own: true, weight: 3, with: 'point', step: 0.6, sound: 'thrust' }, {
  root: { rotation: [[0, 0, 24, 0], [0.16, 0, 28, 0, OUT], [0.29, 3, 8, 0, SNAP], [0.6, 0, 16, 0]], position: [[0, 0, 0, 0], [0.16, 0, 0, -0.8, OUT], [0.29, 0, -0.8, 4, SNAP], [0.38, 0, -0.8, 3.6], [0.6, 0, 0, 0]] },
  torso: [[0, 6, 10, 0], [0.16, 4, 16, 0, OUT], [0.29, 12, -16, 0, SNAP], [0.38, 12, -16, 0], [0.6, 7, 5, 0]],
  arm_r: [[0, -56, -4, 10], [0.16, -48, 6, 14, OUT], [0.29, -96, -6, 2, SNAP], [0.38, -94, -6, 2], [0.6, -50, -8, 9]], hand_r: [[0, 30, 0, 0], [0.16, 44, 0, 0], [0.29, 84, 0, 0, SNAP], [0.38, 84, 0, 0], [0.6, 8, 0, 0]],
  arm_l: [[0, -32, 20, -13], [0.29, -8, 4, -24], [0.38, -8, 4, -24], [0.6, -32, 20, -13]],
  leg_l: [[0, -15, 0, -3], [0.29, -25, 0, -3], [0.38, -24, 0, -3], [0.6, -15, 0, -3]], leg_r: [[0, 15, 0, 4], [0.29, 24, 0, 4], [0.38, 23, 0, 4], [0.6, 15, 0, 4]] });
attack('bash', 0.7, 0.3, 'shield', { weight: 1.6, push: 0.34, ward: 0.5, heavy: true, sound: 'bash' }, {
  root: { rotation: [[0, 0, 24, 0], [0.16, -6, 6, 0, OUT], [0.31, 16, 44, 0, SNAP], [0.7, 0, 24, 0]], position: [[0, 0, 0, 0], [0.16, 0, 0, -3, OUT], [0.31, 0, 0, 10, SNAP], [0.45, 0, 0, 8], [0.7, 0, 0, 0]] },
  torso: [[0, 14, 0, 0], [0.16, 6, -20, 0, OUT], [0.31, 28, 34, 0, SNAP], [0.45, 26, 32, 0], [0.7, 14, 6, 0]], head: [[0, 0, -10, 0], [0.31, -14, -50, 0, SNAP], [0.7, 4, -10, 0]],
  arm_l: [[0, -70, 24, -4], [0.16, -48, 44, -4, OUT], [0.31, -96, -4, 0, SNAP], [0.45, -94, -4, 0], [0.7, -72, 22, -4]],
  arm_r: [[0, -36, 4, 18], [0.31, 34, 8, 24, SNAP], [0.7, -34, 4, 20]],
  leg_l: [[0, -20, 0, -3], [0.31, -44, 0, -3, SNAP], [0.5, -40, 0, -3], [0.7, -22, 0, -3]], leg_r: [[0, 20, 0, 5], [0.31, 42, 0, 5, SNAP], [0.5, 38, 0, 5], [0.7, 20, 0, 6]] });
attack('kick', 0.75, 0.32, 'blade shield heavy fists', { weight: 0.7, push: 0.4, ward: 0.6, heavy: true, sound: 'kick' }, {
  root: { rotation: [[0, 0, 14, 0], [0.18, 4, 10, 0], [0.32, -20, 0, 0, SNAP], [0.46, -18, 0, 0], [0.75, 0, 16, 0]], position: [[0, 0, 0, 0], [0.32, 0, 0, 4, SNAP], [0.75, 0, 0, 0]] },
  torso: [[0, 14, 6, 0], [0.18, 20, 0, 0], [0.32, -8, 14, 0, SNAP], [0.75, 12, 6, 0]],
  arm_r: [[0, -50, 0, 20], [0.32, -20, 20, 50, SNAP], [0.75, -56, -8, 10]], arm_l: [[0, -50, 20, -20], [0.32, -60, 0, -50, SNAP], [0.75, -46, 24, -22]],
  leg_r: [[0, 20, 0, 4], [0.18, -30, 0, 4], [0.32, -98, 0, 2, SNAP], [0.44, -94, 0, 2], [0.75, 14, 0, 4]], leg_l: [[0, -10, 0, -3], [0.32, 12, 0, -3], [0.75, -14, 0, -3]] });

// ------------------------------------------------------------------ both hands: hammers, great axes, great swords
attack('heavy_chop', 1.2, 0.6, 'heavy', { weight: 2, heavy: true, push: 0.3, ward: 0.65, step: 0.7, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 16, 0], [0.4, -14, 22, 0, OUT], [0.62, 18, -4, 0, SNAP], [0.85, 16, -4, 0], [1.2, 0, 18, 0]], position: [[0, 0, 0, 0], [0.4, 0, 2.5, -3, OUT], [0.62, 0, -2, 8, SNAP], [0.85, 0, -2, 7], [1.2, 0, 0, 0]] },
  torso: [[0, 6, 14, 0], [0.4, -30, 18, 0, OUT], [0.62, 56, -10, 0, SNAP], [0.8, 60, -10, 0, LAND], [1.2, 14, 14, 0]], head: [[0, 0, 0, 0], [0.4, 22, -10, 0], [0.62, -34, 6, 0], [1.2, 0, 0, 0]],
  arm_r: [[0, -110, -18, 6], [0.4, -204, -16, 4, OUT], [0.62, -66, -26, 0, SNAP], [0.8, -40, -26, 0, LAND], [1.2, -62, -26, 6]],
  hand_r: [[0, 0, 0, 0], [0.4, -46, 0, 0], [0.6, 40, 0, 0, IN], [0.8, 56, 0, 0], [1.2, -6, 0, 0]],
  arm_l: [[0, -112, 30, 0], [0.4, -200, 24, 0, OUT], [0.62, -70, 40, 0, SNAP], [0.8, -46, 40, 0, LAND], [1.2, -66, 44, 0]],
  leg_r: [[0, 18, 0, 5], [0.4, 26, 0, 5], [0.62, -40, 0, 5, SNAP], [0.85, -38, 0, 5], [1.2, 14, 0, 5]], leg_l: [[0, -18, 0, -4], [0.4, -10, 0, -4], [0.62, 36, 0, -5, SNAP], [0.85, 34, 0, -5], [1.2, -18, 0, -4]] });
attack('heavy_sweep', 1.15, 0.55, 'heavy', { weight: 2, heavy: true, push: 0.32, ward: 0.7, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 34, 0], [0.36, 0, 62, 0, OUT], [0.58, 4, -44, 0, SNAP], [0.8, 2, -56, 0, LAND], [1.15, 0, 14, 0]], position: [[0, 0, 0, 0], [0.36, 0, 0, -2, OUT], [0.58, 0, -1, 6, SNAP], [1.15, 0, 0, 0]] },
  torso: [[0, 12, 34, 0], [0.36, 6, 54, -6, OUT], [0.58, 24, -44, 8, SNAP], [0.78, 22, -52, 8, LAND], [1.15, 14, 12, 0]], head: [[0, 0, -40, 0], [0.36, 0, -70, 0], [0.58, -8, 60, 0], [0.8, -8, 70, 0], [1.15, 0, 0, 0]],
  arm_r: [[0, -76, -8, 10], [0.36, -88, 14, 16, OUT], [0.58, -82, -44, 0, SNAP], [0.78, -74, -58, 0, LAND], [1.15, -62, -26, 6]],
  hand_r: [[0, 20, 0, 20], [0.36, 40, 0, 40], [0.58, 78, 0, 30], [0.78, 80, 0, 20], [1.15, -6, 0, -10]],
  arm_l: [[0, -78, 50, 0], [0.36, -86, 70, 0, OUT], [0.58, -80, 26, 0, SNAP], [0.78, -70, 10, -4, LAND], [1.15, -66, 44, 0]],
  leg_r: [[0, 20, 0, 5], [0.36, 26, 0, 8], [0.58, -30, 0, 8, SNAP], [0.8, -30, 0, 8], [1.15, 16, 0, 5]], leg_l: [[0, -18, 0, -4], [0.36, -18, 0, -8], [0.58, 28, 0, -8, SNAP], [0.8, 28, 0, -8], [1.15, -18, 0, -4]] });
attack('heavy_upper', 1.1, 0.5, 'heavy', { weight: 0.8, heavy: true, push: 0.34, ward: 0.75, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 6, 30, 0], [0.3, 14, 48, 0, OUT], [0.53, -12, -18, 0, SNAP], [0.75, -12, -26, 0, LAND], [1.1, 0, 16, 0]], position: [[0, 0, 0, 0], [0.3, 0, -2, 0, OUT], [0.53, 0, 2, 5, SNAP], [1.1, 0, 0, 0]] },
  torso: [[0, 26, 24, 0], [0.3, 44, 44, -8, OUT], [0.53, -14, -30, 8, SNAP], [0.75, -22, -36, 8, LAND], [1.1, 14, 14, 0]], head: [[0, -10, -30, 0], [0.3, -26, -50, 0], [0.53, 10, 30, 0], [1.1, 0, 0, 0]],
  arm_r: [[0, -36, -10, 10], [0.3, -10, -4, 14, OUT], [0.53, -120, -24, 0, SNAP], [0.75, -168, -24, 0, LAND], [1.1, -62, -26, 6]], hand_r: [[0, 40, 0, 0], [0.3, 50, 0, 0], [0.53, 74, 0, 0], [0.75, 30, 0, 0], [1.1, -6, 0, 0]],
  arm_l: [[0, -40, 48, 0], [0.3, -18, 60, 0, OUT], [0.53, -120, 34, 0, SNAP], [0.75, -164, 30, 0, LAND], [1.1, -66, 44, 0]],
  leg_r: [[0, 20, 0, 5], [0.53, -26, 0, 6, SNAP], [1.1, 16, 0, 5]], leg_l: [[0, -22, 0, -4], [0.53, 24, 0, -6, SNAP], [1.1, -18, 0, -4]] });

// a sword for two hands: over the shoulder and through, and the long thrust
attack('great_cut', 1.05, 0.52, 'heavy', { own: true, weight: 3, with: 'sword', heavy: true, push: 0.26, ward: 0.75, step: 0.6, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 20, 0], [0.34, -2, 30, 0, OUT], [0.54, 5, -2, 0, SNAP], [0.72, 5, -7, 0, LAND], [1.05, 0, 20, 0]], position: [[0, 0, 0, 0], [0.34, 0, 0.3, -1.2, OUT], [0.54, 0, -1, 4, SNAP], [0.72, 0, -1.2, 3.8], [1.05, 0, 0, 0]] },
  torso: [[0, 8, 12, 0], [0.34, -3, 26, -4, OUT], [0.54, 21, -12, 4, SNAP], [0.72, 26, -20, 4, LAND], [1.05, 8, 12, 0]],
  arm_r: [[0, -60, -26, 5], [0.35, -142, -6, 12, OUT], [0.54, -70, -34, 0, SNAP], [0.72, -36, -44, -2, LAND], [1.05, -60, -26, 5]], hand_r: [[0, -6, 0, -8], [0.35, -34, 0, 6], [0.53, 46, 0, 10, IN], [0.72, 62, 0, 8], [1.05, -6, 0, -8]],
  arm_l: [[0, -64, 44, 0], [0.35, -136, 40, 0, OUT], [0.54, -72, 34, 0, SNAP], [0.72, -42, 24, 0, LAND], [1.05, -64, 44, 0]],
  leg_r: [[0, 16, 0, 4], [0.34, 19, 0, 4], [0.54, -20, 0, 4], [0.74, -21, 0, 4], [1.05, 16, 0, 4]], leg_l: [[0, -16, 0, -3], [0.34, -13, 0, -3], [0.54, 21, 0, -3], [0.74, 22, 0, -3], [1.05, -16, 0, -3]] });
attack('great_thrust', 0.95, 0.46, 'heavy', { own: true, weight: 1.2, with: 'sword point', push: 0.2, step: 0.8, sound: 'thrust' }, {
  root: { rotation: [[0, 0, 24, 0], [0.3, 0, 36, 0, OUT], [0.47, 4, 12, 0, SNAP], [0.6, 4, 12, 0], [0.95, 0, 20, 0]], position: [[0, 0, 0, 0], [0.3, 0, -0.4, -1.6, OUT], [0.47, 0, -1.2, 5, SNAP], [0.6, 0, -1.2, 4.6], [0.95, 0, 0, 0]] },
  torso: [[0, 8, 14, 0], [0.3, 5, 24, 0, OUT], [0.47, 17, -10, 0, SNAP], [0.6, 17, -10, 0], [0.95, 8, 12, 0]],
  arm_r: [[0, -56, -24, 6], [0.3, -30, -18, 12, OUT], [0.47, -84, -26, 0, SNAP], [0.6, -82, -26, 0], [0.95, -60, -26, 5]], hand_r: [[0, 20, 0, 0], [0.3, 46, 0, 0], [0.47, 80, 0, 0, SNAP], [0.6, 80, 0, 0], [0.95, -6, 0, -8]],
  arm_l: [[0, -60, 46, 0], [0.3, -44, 56, 0, OUT], [0.47, -84, 34, 0, SNAP], [0.6, -82, 34, 0], [0.95, -64, 44, 0]],
  leg_l: [[0, -16, 0, -3], [0.47, -27, 0, -3], [0.6, -26, 0, -3], [0.95, -16, 0, -3]], leg_r: [[0, 16, 0, 4], [0.47, 26, 0, 4], [0.6, 25, 0, 4], [0.95, 16, 0, 4]] });

// ------------------------------------------------------------------ pikes: hand_r is the pike itself, x degrees above level,
// y to his right, z pixels thrust forward (in a blow: added to how he holds it). The hands are put on it here.
const TURN = 45, D = Math.PI / 180;
function hands(torso, at, pitch, right = -1, left = 1) {
  const [tx, ty, tz] = torso.map(v => v * D), sx = Math.sin(tx), cx = Math.cos(tx), sy = Math.sin(ty), cy = Math.cos(ty), sz = Math.sin(tz), cz = Math.cos(tz);
  const m = [cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, -sy, cy * sx, cy * cx];
  const mul = v => [0, 3, 6].map(r => m[r] * v[0] + m[r + 1] * v[1] + m[r + 2] * v[2]), inv = v => [0, 1, 2].map(c => m[c] * v[0] + m[3 + c] * v[1] + m[6 + c] * v[2]);
  // from [to his right, up, forward] of where he looks into the model of the body that is turned by TURN
  const c = Math.cos(TURN * D), s = Math.sin(TURN * D), model = ([r, u, f]) => [-(r * c - f * s), 24 - u, -(r * s + f * c)];
  const o = model(at), e = model([at[0], at[1] + Math.sin(pitch * D), at[2] + Math.cos(pitch * D)]), d = e.map((v, i) => v - o[i]);
  return [[-5, right], [5, left]].map(([side, root]) => {
    const p = mul([side, -10, 0]); p[1] += 12;
    const w = o.map((v, i) => v - p[i]), b = w.reduce((a, v, i) => a + v * d[i], 0), q = w.reduce((a, v) => a + v * v, 0) - 9.5 * 9.5, t = -b + root * Math.sqrt(Math.max(0, b * b - q));
    let a = w.map((v, i) => v + d[i] * t); const l = Math.hypot(...a); a = inv(a.map(v => v / l));
    return [-Math.acos(Math.max(-1, Math.min(1, a[1]))) / D, Math.atan2(-a[0], -a[2]) / D, 0].map(v => Math.round(v * 10) / 10);
  });
}
function holds(name, length, torso, at, pitch, o = {}) {
  const [r1, l1] = hands(torso, at, pitch, o.right, o.left), [r2, l2] = hands([torso[0] + 3, torso[1], torso[2]], [at[0], at[1] - 0.5, at[2] + 0.6], pitch, o.right, o.left), h = length / 2;
  stance(name, length, {
    root: { rotation: [[0, 0, TURN, 0], [length, 0, TURN, 0]], position: [[0, 0, 0, 0], [h, 0, -0.5, 0], [length, 0, 0, 0]] },
    torso: [[0, ...torso], [h, torso[0] + 3, torso[1], torso[2]], [length, ...torso]],
    arm_r: [[0, ...r1], [h, ...r2], [length, ...r1]], arm_l: [[0, ...l1], [h, ...l2], [length, ...l1]],
    hand_r: [[0, pitch, 0, 0], [h, pitch - 1, 0.8, 0], [length, pitch, 0, 0]],
    leg_l: [[0, -20, -20, -2], [length, -20, -20, -2]], leg_r: [[0, 20, 20, 4], [length, 20, 20, 4]] });
}
holds('first.pike', 1.7, [10, 0, 0], [4, 13.6, 0], 3);
holds('guard.pike', 1.5, [10, 0, 0], [4, 14.5, 0], 6);
holds('second.pike', 1.6, [7, 0, 0], [6.5, 17.5, 0], 2);
holds('third.pike', 1.8, [4, 0, 0], [7.5, 25.5, 0], -5);
holds('rear.pike', 2.0, [2, 0, 0], [5, 15, 3], 54);
stance('run.pike', 0.9, {
  torso: [[0, 6, 0, 0], [0.9, 6, 0, 0]], arm_r: [[0, -36, -8, 6], [0.45, -40, -8, 6], [0.9, -36, -8, 6]], hand_r: [[0, 84, 0, 0], [0.45, 80, 0, 0], [0.9, 84, 0, 0]] });
attack('pike', 0.85, 0.4, 'pike', { weight: 4, step: 0, push: 0.2, sound: 'thrust' }, {
  root: { rotation: [[0, 0, TURN, 0], [0.85, 0, TURN, 0]], position: [[0, 0, 0, 0], [0.24, 0, -0.6, -3, IN], [0.4, 0, -1.6, 6, LAND], [0.52, 0, -1.4, 5.4], [0.85, 0, 0, 0]] },
  torso: [[0, 10, 0, 0], [0.24, 0, 0, 0], [0.4, 22, 0, 0, LAND], [0.52, 20, 0, 0], [0.85, 10, 0, 0]],
  hand_r: [[0, 0, 0, 0], [0.24, 1, 0, -8, IN], [0.4, -2, 0, 11, LAND], [0.52, -2, 0, 9], [0.85, 0, 0, 0]],
  leg_l: [[0, -20, -20, -2], [0.24, -10, -20, -2], [0.4, -44, -20, -2, LAND], [0.55, -42, -20, -2], [0.85, -20, -20, -2]], leg_r: [[0, 20, 20, 4], [0.4, 36, 20, 4, LAND], [0.55, 34, 20, 4], [0.85, 20, 20, 4]] });
attack('pike_low', 0.8, 0.38, 'pike', { weight: 2, step: 0, push: 0.16, sound: 'thrust' }, {
  root: { rotation: [[0, 0, TURN, 0], [0.8, 0, TURN, 0]], position: [[0, 0, 0, 0], [0.22, 0, -0.4, -2, IN], [0.38, 0, -1.2, 4, LAND], [0.8, 0, 0, 0]] },
  torso: [[0, 10, 0, 0], [0.22, 4, 0, 0], [0.38, 18, 0, 0, LAND], [0.8, 10, 0, 0]],
  hand_r: [[0, 0, 0, 0], [0.22, 5, 1, -6, IN], [0.38, -5, 0, 9, LAND], [0.5, -4, 0, 8], [0.8, 0, 0, 0]],
  leg_l: [[0, -20, -20, -2], [0.38, -34, -20, -2, LAND], [0.8, -20, -20, -2]], leg_r: [[0, 20, 20, 4], [0.38, 28, 20, 4, LAND], [0.8, 20, 20, 4]] });
clip('pike_shove', 0.75, { kind: 'shove', arms: 'pike', hit: 0.36, weight: 1, step: 0.2, push: 0.5, ward: 0.6, heavy: true, sound: 'bash' }, {
  root: { rotation: [[0, 0, TURN, 0], [0.36, 0, TURN - 30, 0], [0.75, 0, TURN, 0]], position: [[0, 0, 0, 0], [0.2, 0, 0, -2, IN], [0.36, 0, -1, 6, LAND], [0.75, 0, 0, 0]] },
  torso: [[0, 10, 0, 0], [0.2, -4, 0, 0], [0.36, 20, 0, 0, LAND], [0.75, 10, 0, 0]],
  hand_r: [[0, 0, 0, 0], [0.2, 52, 0, -4, IN], [0.36, 38, -14, 4, LAND], [0.75, 0, 0, 0]] });

// ------------------------------------------------------------------ spears and halberds
attack('spear', 0.8, 0.35, 'spear', { weight: 3, step: 0.8, sound: 'thrust' }, {
  root: { rotation: [[0, 0, 36, 0], [0.2, 0, 50, 0, OUT], [0.36, 10, 24, 0, SNAP], [0.5, 10, 24, 0], [0.8, 0, 30, 0]], position: [[0, 0, 0, 0], [0.2, 0, 0, -4, OUT], [0.36, 0, 0, 9, SNAP], [0.5, 0, 0, 8], [0.8, 0, 0, 0]] },
  torso: [[0, 12, 10, 0], [0.2, 8, 28, 0, OUT], [0.36, 26, -30, 0, SNAP], [0.5, 26, -30, 0], [0.8, 12, 0, 0]], head: [[0, 0, -30, 0], [0.2, 0, -60, 0], [0.36, -14, 6, 0], [0.8, 0, -16, 0]],
  arm_r: [[0, -26, -20, 12], [0.2, 16, -14, 14, OUT], [0.36, -76, -30, 0, SNAP], [0.5, -74, -30, 0], [0.8, -34, -30, 12]], hand_r: [[0, 24, 0, 0], [0.2, -12, 0, 0], [0.36, 70, 0, 0, SNAP], [0.5, 70, 0, 0], [0.8, 30, 0, 0]],
  arm_l: [[0, -66, 10, 0], [0.2, -80, 24, 0], [0.36, -78, 10, 0, SNAP], [0.8, -68, 8, 0]],
  leg_l: [[0, -24, 0, -3], [0.36, -42, 0, -3, SNAP], [0.5, -40, 0, -3], [0.8, -24, 0, -3]], leg_r: [[0, 22, 0, 5], [0.36, 40, 0, 5, SNAP], [0.5, 38, 0, 5], [0.8, 22, 0, 5]] });
attack('spear_over', 0.85, 0.4, 'spear', { weight: 2, with: 'point', step: 0.6, sound: 'thrust' }, {
  root: { rotation: [[0, 0, 26, 0], [0.24, -6, 34, 0, OUT], [0.41, 12, 4, 0, SNAP], [0.85, 0, 28, 0]], position: [[0, 0, 0, 0], [0.24, 0, 1, -2, OUT], [0.41, 0, 0, 7, SNAP], [0.85, 0, 0, 0]] },
  torso: [[0, 8, 14, 0], [0.24, -10, 36, 0, OUT], [0.41, 32, -28, 0, SNAP], [0.55, 32, -28, 0], [0.85, 12, 0, 0]], head: [[0, 0, -20, 0], [0.24, 8, -44, 0], [0.41, -18, 20, 0], [0.85, 0, -16, 0]],
  arm_r: [[0, -130, 0, 14], [0.24, -164, 14, 20, OUT], [0.41, -112, -8, 0, SNAP], [0.55, -100, -8, 0], [0.85, -34, -30, 12]], hand_r: [[0, 60, 0, 0], [0.24, 78, 0, 0], [0.41, 104, 0, 0, SNAP], [0.55, 100, 0, 0], [0.85, 30, 0, 0]],
  arm_l: [[0, -70, 10, -6], [0.24, -96, 6, -6], [0.41, -20, 0, -26, SNAP], [0.85, -68, 8, 0]],
  leg_l: [[0, -20, 0, -3], [0.41, -36, 0, -3, SNAP], [0.85, -24, 0, -3]], leg_r: [[0, 18, 0, 5], [0.41, 34, 0, 5, SNAP], [0.85, 22, 0, 5]] });
attack('spear_low', 0.85, 0.4, 'spear', { own: true, weight: 1.6, with: 'point', step: 0.6, sound: 'thrust' }, {
  root: { rotation: [[0, 0, 30, 0], [0.24, 0, 38, 0, OUT], [0.41, 6, 24, 0, SNAP], [0.54, 6, 24, 0], [0.85, 0, 30, 0]], position: [[0, 0, 0, 0], [0.24, 0, -0.5, -1.4, OUT], [0.41, 0, -1.6, 4.5, SNAP], [0.54, 0, -1.6, 4], [0.85, 0, 0, 0]] },
  torso: [[0, 8, 2, 0], [0.24, 8, 14, 0, OUT], [0.41, 22, -14, 0, SNAP], [0.54, 22, -14, 0], [0.85, 8, 2, 0]],
  arm_r: [[0, -32, -28, 10], [0.24, 2, -18, 12, OUT], [0.41, -56, -30, 2, SNAP], [0.54, -55, -30, 2], [0.85, -32, -28, 10]], hand_r: [[0, 30, 0, 0], [0.24, 4, 0, 0], [0.41, 62, 0, 0, SNAP], [0.54, 62, 0, 0], [0.85, 30, 0, 0]],
  arm_l: [[0, -64, 10, 0], [0.24, -66, 20, 0], [0.41, -60, 10, 0], [0.85, -64, 10, 0]],
  leg_l: [[0, -17, 0, -3], [0.41, -28, 0, -3], [0.54, -27, 0, -3], [0.85, -17, 0, -3]], leg_r: [[0, 17, 0, 4], [0.41, 27, 0, 4], [0.54, 26, 0, 4], [0.85, 17, 0, 4]] });
// halberd, glaive: the long shaft is let fall like an axe
attack('halberd_hew', 1.1, 0.56, 'spear', { own: true, weight: 4, with: 'axe', heavy: true, push: 0.28, ward: 0.7, step: 0.6, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 30, 0], [0.38, -2, 34, 0, OUT], [0.58, 6, 14, 0, SNAP], [0.76, 6, 12, 0, LAND], [1.1, 0, 30, 0]], position: [[0, 0, 0, 0], [0.38, 0, 0.3, -1.2, OUT], [0.58, 0, -1.2, 4, SNAP], [0.78, 0, -1.4, 3.6], [1.1, 0, 0, 0]] },
  torso: [[0, 8, 2, 0], [0.38, -4, 14, 0, OUT], [0.58, 21, -10, 0, SNAP], [0.76, 26, -12, 0, LAND], [1.1, 8, 2, 0]],
  arm_r: [[0, -32, -28, 10], [0.2, -78, -20, 10], [0.39, -132, -14, 10, OUT], [0.58, -66, -28, 0, SNAP], [0.76, -40, -30, 0, LAND], [1.1, -32, -28, 10]], hand_r: [[0, 30, 0, 0], [0.39, -8, 0, 0], [0.57, 44, 0, 0, IN], [0.76, 58, 0, 0], [1.1, 30, 0, 0]],
  arm_l: [[0, -64, 10, 0], [0.39, -122, 26, 0, OUT], [0.58, -72, 24, 0, SNAP], [0.76, -50, 24, 0, LAND], [1.1, -64, 10, 0]],
  leg_r: [[0, 17, 0, 4], [0.38, 20, 0, 4], [0.58, -19, 0, 4], [0.78, -20, 0, 4], [1.1, 17, 0, 4]], leg_l: [[0, -17, 0, -3], [0.38, -14, 0, -3], [0.58, 21, 0, -3], [0.78, 22, 0, -3], [1.1, -17, 0, -3]] });
attack('spear_sweep', 1.05, 0.5, 'spear', { weight: 1.5, with: 'axe', heavy: true, push: 0.26, ward: 0.8, sound: 'swing_heavy' }, {
  root: { rotation: [[0, 0, 40, 0], [0.32, 0, 66, 0, OUT], [0.53, 4, -30, 0, SNAP], [0.72, 2, -40, 0, LAND], [1.05, 0, 28, 0]] },
  torso: [[0, 12, 20, 0], [0.32, 8, 44, -4, OUT], [0.53, 22, -40, 6, SNAP], [0.72, 20, -46, 6, LAND], [1.05, 12, 0, 0]], head: [[0, 0, -30, 0], [0.32, 0, -70, 0], [0.53, -6, 50, 0], [1.05, 0, -16, 0]],
  arm_r: [[0, -60, -10, 12], [0.32, -76, 10, 18, OUT], [0.53, -74, -44, 0, SNAP], [0.72, -66, -54, 0, LAND], [1.05, -34, -30, 12]], hand_r: [[0, 40, 0, 0], [0.32, 60, 0, 30], [0.53, 80, 0, 30], [0.72, 80, 0, 20], [1.05, 30, 0, 0]],
  arm_l: [[0, -70, 40, 0], [0.32, -80, 64, 0, OUT], [0.53, -76, 20, 0, SNAP], [1.05, -68, 8, 0]],
  leg_r: [[0, 20, 0, 6], [0.53, -26, 0, 8, SNAP], [1.05, 20, 0, 5]], leg_l: [[0, -22, 0, -5], [0.53, 24, 0, -8, SNAP], [1.05, -24, 0, -3]] });

// ------------------------------------------------------------------ bare hands
attack('punch', 0.5, 0.22, 'fists', { weight: 2, sound: 'punch' }, {
  root: { rotation: [[0, 0, 24, 0], [0.12, 0, 34, 0], [0.23, 6, -20, 0, SNAP], [0.5, 0, 20, 0]], position: [[0, 0, 0, 0], [0.23, 0, 0, 5, SNAP], [0.5, 0, 0, 0]] },
  torso: [[0, 14, 14, 0], [0.12, 12, 30, 0], [0.23, 20, -38, 0, SNAP], [0.5, 14, 4, 0]], head: [[0, 0, -20, 0], [0.12, 0, -30, 0], [0.23, -6, 40, 0], [0.5, 0, 0, 0]],
  arm_r: [[0, -90, 0, 10], [0.12, -60, 30, 20], [0.23, -94, -8, 0, SNAP], [0.32, -92, -8, 0], [0.5, -96, -20, 4]], arm_l: [[0, -90, 26, -4], [0.23, -110, 40, -6], [0.5, -84, 26, -4]],
  leg_r: [[0, 18, 0, 5], [0.23, -14, 0, 5, SNAP], [0.5, 16, 0, 5]], leg_l: [[0, -18, 0, -3], [0.23, 20, 0, -3, SNAP], [0.5, -18, 0, -3]] });
attack('jab', 0.45, 0.2, 'fists', { weight: 2, sound: 'punch' }, {
  root: { rotation: [[0, 0, 14, 0], [0.21, 6, 40, 0, SNAP], [0.45, 0, 22, 0]], position: [[0, 0, 0, 0], [0.21, 0, 0, 5, SNAP], [0.45, 0, 0, 0]] },
  torso: [[0, 14, -8, 0], [0.21, 18, 32, 0, SNAP], [0.45, 14, 4, 0]], head: [[0, 0, 0, 0], [0.21, -4, -50, 0], [0.45, 0, 0, 0]],
  arm_l: [[0, -70, 30, -8], [0.21, -92, 4, 0, SNAP], [0.3, -90, 4, 0], [0.45, -84, 26, -4]], arm_r: [[0, -100, -24, 4], [0.45, -96, -20, 4]],
  leg_l: [[0, -18, 0, -3], [0.21, -32, 0, -3, SNAP], [0.45, -18, 0, -3]], leg_r: [[0, 18, 0, 5], [0.21, 28, 0, 5, SNAP], [0.45, 18, 0, 5]] });

// ------------------------------------------------------------------ first contact, out of the run
const charge = (name, length, hit, arms, o, bones) => clip(name, length, { kind: 'charge', arms, hit, weight: 1, step: 1, push: 0.34, ward: 0.6, heavy: true, sound: 'swing_heavy', ...o }, bones);
charge('leap', 0.95, 0.45, 'blade shield fists', { weight: 1.4 }, {
  root: { rotation: [[0, 6, 10, 0], [0.24, -14, 16, 0, OUT], [0.46, 18, -8, 0, SNAP], [0.95, 0, 14, 0]], position: [[0, 0, 0, 0], [0.12, 0, 3, 1], [0.26, 0, 11, 4, OUT], [0.46, 0, -1, 10, IN], [0.65, 0, -2, 7], [0.95, 0, 0, 0]] },
  torso: [[0, 20, 10, 0], [0.26, -24, 26, 0, OUT], [0.46, 48, -18, 0, SNAP], [0.62, 50, -18, 0], [0.95, 12, 4, 0]], head: [[0, -10, 0, 0], [0.26, 14, -16, 0], [0.46, -28, 10, 0], [0.95, 0, 0, 0]],
  arm_r: [[0, -150, 0, 12], [0.26, -204, 6, 14, OUT], [0.46, -58, -14, 0, SNAP], [0.62, -28, -20, 0, LAND], [0.95, -56, -8, 10]], hand_r: [[0, 0, 0, 0], [0.26, -40, 0, 0], [0.45, 44, 0, 0, IN], [0.62, 56, 0, 0], [0.95, 12, 0, 0]],
  arm_l: [[0, -40, 10, -20], [0.26, -120, 0, -40, OUT], [0.46, 24, 0, -30, SNAP], [0.95, -44, 20, -20]],
  leg_r: [[0, 20, 0, 4], [0.26, 40, 0, 6], [0.46, -40, 0, 4, SNAP], [0.7, -36, 0, 4], [0.95, 8, 0, 4]], leg_l: [[0, -30, 0, -3], [0.26, -60, 0, -4], [0.46, 34, 0, -4, SNAP], [0.7, 32, 0, -4], [0.95, -14, 0, -3]] });
charge('leap_heavy', 1.15, 0.5, 'heavy', { weight: 1, push: 0.42 }, {
  root: { rotation: [[0, 6, 10, 0], [0.28, -16, 14, 0, OUT], [0.51, 22, -4, 0, SNAP], [0.8, 20, -4, 0], [1.15, 0, 18, 0]], position: [[0, 0, 0, 0], [0.12, 0, 3, 1], [0.3, 0, 12, 4, OUT], [0.51, 0, -2, 11, IN], [0.8, 0, -2, 8], [1.15, 0, 0, 0]] },
  torso: [[0, 14, 14, 0], [0.3, -32, 16, 0, OUT], [0.51, 60, -8, 0, SNAP], [0.7, 64, -8, 0, LAND], [1.15, 14, 14, 0]], head: [[0, 0, 0, 0], [0.3, 22, -6, 0], [0.51, -36, 4, 0], [1.15, 0, 0, 0]],
  arm_r: [[0, -120, -18, 6], [0.3, -206, -14, 4, OUT], [0.51, -64, -26, 0, SNAP], [0.7, -38, -26, 0, LAND], [1.15, -62, -26, 6]], hand_r: [[0, -10, 0, 0], [0.3, -50, 0, 0], [0.5, 40, 0, 0, IN], [0.7, 58, 0, 0], [1.15, -6, 0, 0]],
  arm_l: [[0, -120, 30, 0], [0.3, -202, 22, 0, OUT], [0.51, -68, 40, 0, SNAP], [0.7, -44, 40, 0, LAND], [1.15, -66, 44, 0]],
  leg_r: [[0, 20, 0, 4], [0.3, 40, 0, 6], [0.51, -42, 0, 5, SNAP], [0.8, -40, 0, 5], [1.15, 12, 0, 5]], leg_l: [[0, -30, 0, -3], [0.3, -60, 0, -4], [0.51, 38, 0, -5, SNAP], [0.8, 36, 0, -5], [1.15, -16, 0, -4]] });
charge('ram', 0.85, 0.35, 'shield', { weight: 2, push: 0.5, ward: 0.4, sound: 'bash' }, {
  root: { rotation: [[0, 8, 30, 0], [0.18, 14, 44, 0], [0.36, 22, 50, 0, SNAP], [0.55, 18, 46, 0], [0.85, 0, 24, 0]], position: [[0, 0, 0, 0], [0.18, 0, -1, 0], [0.36, 0, -1, 12, SNAP], [0.55, 0, -1, 9], [0.85, 0, 0, 0]] },
  torso: [[0, 28, 10, 0], [0.18, 30, 14, 0], [0.36, 34, 30, 0, SNAP], [0.55, 30, 26, 0], [0.85, 14, 6, 0]], head: [[0, -16, -30, 0], [0.36, -22, -60, 0], [0.85, 4, -10, 0]],
  arm_l: [[0, -78, 30, 0], [0.18, -70, 44, 0], [0.36, -92, 10, 0, SNAP], [0.55, -90, 12, 0], [0.85, -72, 22, -4]], arm_r: [[0, -110, 0, 20], [0.36, 40, 8, 26, SNAP], [0.85, -34, 4, 20]],
  leg_l: [[0, -20, 0, -3], [0.36, -46, 0, -3, SNAP], [0.55, -42, 0, -3], [0.85, -22, 0, -3]], leg_r: [[0, 20, 0, 5], [0.36, 46, 0, 5, SNAP], [0.55, 42, 0, 5], [0.85, 20, 0, 6]] });
charge('spear_ram', 0.9, 0.35, 'spear', { weight: 1, push: 0.42, ward: 0.7, sound: 'thrust' }, {
  root: { rotation: [[0, 8, 34, 0], [0.18, 6, 44, 0, OUT], [0.36, 18, 26, 0, SNAP], [0.6, 16, 26, 0], [0.9, 0, 30, 0]], position: [[0, 0, 0, 0], [0.18, 0, 0, -2, OUT], [0.36, 0, -1, 13, SNAP], [0.6, 0, -1, 10], [0.9, 0, 0, 0]] },
  torso: [[0, 26, 10, 0], [0.18, 20, 26, 0, OUT], [0.36, 34, -26, 0, SNAP], [0.6, 32, -26, 0], [0.9, 12, 0, 0]], head: [[0, -14, -30, 0], [0.36, -22, 4, 0], [0.9, 0, -16, 0]],
  arm_r: [[0, -20, -20, 10], [0.18, 14, -14, 12, OUT], [0.36, -72, -30, 0, SNAP], [0.6, -70, -30, 0], [0.9, -34, -30, 12]], hand_r: [[0, 20, 0, 0], [0.18, -10, 0, 0], [0.36, 62, 0, 0, SNAP], [0.6, 62, 0, 0], [0.9, 30, 0, 0]],
  arm_l: [[0, -62, 20, 0], [0.36, -74, 12, 0], [0.9, -68, 8, 0]],
  leg_l: [[0, -24, 0, -3], [0.36, -46, 0, -3, SNAP], [0.6, -42, 0, -3], [0.9, -24, 0, -3]], leg_r: [[0, 22, 0, 5], [0.36, 44, 0, 5, SNAP], [0.6, 40, 0, 5], [0.9, 22, 0, 5]] });

// ------------------------------------------------------------------ from the saddle
const ride = (name, length, hit, arms, o, bones) => clip(name, length, { kind: 'ride', arms, hit, weight: 1, step: 0, push: 0.45, ward: 0.6, heavy: true, sound: 'swing_heavy', ...o }, bones);
ride('ride_cut', 0.7, 0.3, 'blade shield heavy fists bow', {}, {
  torso: [[0, 10, 24, -4], [0.16, 0, 36, -8, OUT], [0.31, 34, -14, -20, SNAP], [0.45, 30, -24, -16], [0.7, 14, 6, 0]], head: [[0, 0, -10, 0], [0.31, -10, 20, 10], [0.7, 0, 0, 0]],
  arm_r: [[0, -150, 10, 24], [0.16, -186, 16, 30, OUT], [0.31, -58, 0, 24, SNAP], [0.45, 10, -10, 26, LAND], [0.7, -146, 0, 24]], hand_r: [[0, 0, 0, 0], [0.16, -30, 0, 0], [0.31, 64, 0, 0], [0.45, 60, 0, 0], [0.7, 14, 0, 0]] });
ride('ride_cross', 0.75, 0.32, 'blade shield heavy fists bow', { weight: 0.8 }, {
  torso: [[0, 10, -10, 0], [0.16, 6, -34, 6, OUT], [0.33, 30, 30, 18, SNAP], [0.5, 26, 34, 14], [0.75, 14, 6, 0]], head: [[0, 0, 10, 0], [0.33, -10, -20, -10], [0.75, 0, 0, 0]],
  arm_r: [[0, -130, -30, 0], [0.16, -160, -50, -6, OUT], [0.33, -64, -40, 0, SNAP], [0.5, -50, 20, 30, LAND], [0.75, -146, 0, 24]], hand_r: [[0, 0, 0, 0], [0.16, -30, 0, 0], [0.33, 66, 0, 0], [0.5, 66, 0, 0], [0.75, 14, 0, 0]] });
ride('ride_lance', 0.8, 0.3, 'spear', { push: 0.6 }, {
  torso: [[0, 20, 10, 0], [0.14, 14, 22, 0, OUT], [0.31, 38, -20, -6, SNAP], [0.5, 34, -18, -4], [0.8, 20, 10, 0]], head: [[0, -10, -6, 0], [0.31, -20, 14, 0], [0.8, -10, -6, 0]],
  arm_r: [[0, -22, -10, 10], [0.14, 6, -6, 12, OUT], [0.31, -66, -10, 6, SNAP], [0.5, -60, -10, 6], [0.8, -22, -10, 10]], hand_r: [[0, 14, 0, 0], [0.31, 62, 0, 0, SNAP], [0.5, 58, 0, 0], [0.8, 14, 0, 0]] });

// ------------------------------------------------------------------ bow: nock, draw, lift, loose
clip('shoot', 1.25, { kind: 'shoot', arms: 'bow', hit: 0.95, weight: 1, sound: 'draw' }, {
  root: { rotation: [[0, 0, 40, 0], [0.4, -4, 62, 0], [0.95, -8, 64, 0], [1.25, 0, 30, 0]] },
  torso: [[0, 10, 0, 0], [0.35, 4, 6, 0], [0.75, -12, 10, 0], [0.95, -16, 10, 0], [1.0, -10, 14, 0, OUT], [1.25, 2, 0, 0]], head: [[0, 14, -20, 0], [0.4, 6, -56, 0], [0.95, 0, -60, 0], [1.25, 0, -24, 0]],
  arm_l: [[0, -50, 30, 0], [0.4, -86, -40, 0], [0.75, -98, -54, 0], [0.95, -100, -54, 0], [1.0, -96, -58, 0, OUT], [1.25, -46, 30, 0]],
  arm_r: [[0, -60, -40, 0], [0.4, -88, -72, 0], [0.75, -96, -20, 6], [0.95, -98, -10, 8], [1.02, -92, 24, 14, OUT], [1.25, -42, -30, 6]],
  leg_l: [[0, -14, 0, -4], [0.6, -20, 0, -8], [1.25, -12, 0, -4]], leg_r: [[0, 14, 0, 4], [0.6, 18, 0, 8], [1.25, 12, 0, 4]] });

// ------------------------------------------------------------------ warding off
const block = (name, length, arms, weight, bones) => clip(name, length, { kind: 'block', arms, weight, sound: 'block' }, bones);
block('block_shield', 0.5, 'shield', 1, {
  root: { rotation: [[0, 0, 30, 0], [0.12, 8, 40, 0, OUT], [0.2, -10, 36, 0, SNAP], [0.5, 0, 24, 0]], position: [[0, 0, 0, 0], [0.12, 0, -2, 1, OUT], [0.2, 0, -2, -4, SNAP], [0.5, 0, 0, 0]] },
  torso: [[0, 20, 10, 0], [0.12, 28, 16, 0], [0.2, 16, 20, 0, SNAP], [0.5, 14, 6, 0]], head: [[0, 14, -20, 0], [0.12, 22, -34, 0], [0.5, 4, -10, 0]],
  arm_l: [[0, -96, 30, 0], [0.12, -112, 34, 0, OUT], [0.2, -90, 44, 0, SNAP], [0.5, -72, 22, -4]], arm_r: [[0, -20, 6, 24], [0.5, -34, 4, 20]],
  leg_l: [[0, -26, 0, -3], [0.2, -30, 0, -3], [0.5, -22, 0, -3]], leg_r: [[0, 28, 0, 6], [0.2, 34, 0, 6], [0.5, 20, 0, 6]] });
block('block_high', 0.5, 'shield', 0.7, {
  root: { rotation: [[0, 0, 20, 0], [0.14, 4, 28, 0], [0.5, 0, 24, 0]], position: [[0, 0, 0, 0], [0.14, 0, -4, 0, OUT], [0.24, 0, -5, -1], [0.5, 0, 0, 0]] },
  torso: [[0, 8, 6, 0], [0.14, 4, 8, 0], [0.24, 14, 8, 0, SNAP], [0.5, 14, 6, 0]], head: [[0, 4, -16, 0], [0.5, 4, -10, 0]],
  arm_l: [[0, -120, 20, 0], [0.14, -152, 26, 0, OUT], [0.24, -138, 30, 0, SNAP], [0.5, -72, 22, -4]], arm_r: [[0, -20, 6, 24], [0.5, -34, 4, 20]],
  leg_l: [[0, -30, 0, -4], [0.2, -36, 0, -4], [0.5, -22, 0, -3]], leg_r: [[0, 30, 0, 6], [0.2, 36, 0, 6], [0.5, 20, 0, 6]] });
block('parry_high', 0.5, 'blade heavy spear', 1, {
  root: { rotation: [[0, 0, 16, 0], [0.14, -8, 20, 0], [0.5, 0, 16, 0]], position: [[0, 0, 0, 0], [0.14, 0, -2, -1, OUT], [0.24, 0, -3, -4, SNAP], [0.5, 0, 0, 0]] },
  torso: [[0, 4, 10, 0], [0.14, -8, 10, 0, OUT], [0.24, -2, 14, 0, SNAP], [0.5, 12, 6, 0]],
  arm_r: [[0, -110, -30, 0], [0.14, -138, -44, 0, OUT], [0.24, -124, -44, 0, SNAP], [0.5, -58, -8, 10]], hand_r: [[0, 10, 0, 40], [0.14, 10, 0, 84], [0.24, 10, 0, 76], [0.5, 12, 0, 0]],
  arm_l: [[0, -100, 30, 0], [0.14, -134, 34, 0, OUT], [0.24, -120, 34, 0, SNAP], [0.5, -46, 24, -20]],
  leg_l: [[0, -24, 0, -3], [0.24, -28, 0, -3], [0.5, -20, 0, -3]], leg_r: [[0, 26, 0, 5], [0.24, 32, 0, 5], [0.5, 20, 0, 5]] });
block('pike_parry', 0.5, 'pike', 1, {
  root: { rotation: [[0, 0, TURN, 0], [0.5, 0, TURN, 0]], position: [[0, 0, 0, 0], [0.12, 0, -0.6, -2, OUT], [0.5, 0, 0, 0]] },
  hand_r: [[0, 0, 0, 0], [0.12, 16, 12, 0, OUT], [0.28, 13, 10, 0], [0.5, 0, 0, 0]] });
block('parry_side', 0.45, 'blade heavy spear fists bow', 1, {
  root: { rotation: [[0, 0, 0, 0], [0.12, 0, -26, 6, OUT], [0.2, -4, -30, 8, SNAP], [0.45, 0, 16, 0]], position: [[0, 0, 0, 0], [0.2, 2, -1, -3, SNAP], [0.45, 0, 0, 0]] },
  torso: [[0, 10, -10, 0], [0.12, 8, -28, 4, OUT], [0.2, 4, -32, 6, SNAP], [0.45, 12, 6, 0]],
  arm_r: [[0, -80, -40, 0], [0.12, -92, -62, 0, OUT], [0.2, -88, -70, 0, SNAP], [0.45, -58, -8, 10]], hand_r: [[0, 0, 0, 0], [0.12, -6, 0, -10], [0.45, 12, 0, 0]],
  arm_l: [[0, -60, 30, -10], [0.12, -84, 44, -6], [0.45, -46, 24, -20]], leg_r: [[0, 16, 0, 5], [0.45, 20, 0, 5]], leg_l: [[0, -20, 0, -6], [0.45, -20, 0, -3]] });
block('dodge', 0.45, 'blade fists bow', 0.6, {
  root: { rotation: [[0, 0, 10, 0], [0.16, -22, 10, -12, OUT], [0.45, 0, 16, 0]], position: [[0, 0, 0, 0], [0.16, -3, -2, -6, OUT], [0.45, 0, 0, 0]] },
  torso: [[0, 8, 0, 0], [0.16, -18, 10, -10, OUT], [0.45, 12, 6, 0]], arm_r: [[0, -50, 0, 20], [0.16, -40, 10, 50, OUT], [0.45, -58, -8, 10]], arm_l: [[0, -50, 20, -20], [0.16, -60, 0, -50, OUT], [0.45, -46, 24, -22]],
  leg_r: [[0, 20, 0, 5], [0.16, 34, 0, 8], [0.45, 20, 0, 5]], leg_l: [[0, -20, 0, -3], [0.16, -30, 0, -3], [0.45, -20, 0, -3]] });

// ------------------------------------------------------------------ hit
const hurt = (name, length, weight, heavy, bones) => clip(name, length, { kind: 'hurt', arms: 'all', weight, heavy, sound: 'hit' }, bones);
hurt('hurt_front', 0.4, 2, false, {
  root: { rotation: [[0, -4, 10, 0], [0.08, -14, 6, 0, OUT], [0.4, 0, 16, 0]], position: [[0, 0, 0, 0], [0.1, 0, 0, -4, OUT], [0.4, 0, 0, 0]] },
  torso: [[0, -6, 0, 0], [0.08, -26, 0, 0, OUT], [0.2, 10, 4, 0], [0.4, 12, 6, 0]], head: [[0, -10, 0, 0], [0.08, -26, 6, 0, OUT], [0.2, 20, 0, 0], [0.4, 0, 0, 0]],
  arm_r: [[0, -50, 6, 24], [0.08, -30, 20, 46, OUT], [0.4, -56, -8, 10]], arm_l: [[0, -50, 10, -24], [0.08, -34, 0, -50, OUT], [0.4, -46, 24, -20]] });
hurt('hurt_left', 0.4, 1.4, false, {
  root: { rotation: [[0, 0, 0, 0], [0.09, -4, -24, -10, OUT], [0.4, 0, 16, 0]], position: [[0, 0, 0, 0], [0.1, 3, 0, -2, OUT], [0.4, 0, 0, 0]] },
  torso: [[0, 0, 0, 0], [0.09, 8, -36, -16, OUT], [0.4, 12, 6, 0]], head: [[0, 0, 0, 0], [0.09, 0, -30, -16, OUT], [0.4, 0, 0, 0]],
  arm_r: [[0, -50, 0, 20], [0.09, -20, 20, 50, OUT], [0.4, -56, -8, 10]], arm_l: [[0, -40, 10, -20], [0.09, -70, 40, 0, OUT], [0.4, -46, 24, -20]] });
hurt('hurt_right', 0.4, 1.4, false, {
  root: { rotation: [[0, 0, 0, 0], [0.09, -4, 40, 10, OUT], [0.4, 0, 16, 0]], position: [[0, 0, 0, 0], [0.1, -3, 0, -2, OUT], [0.4, 0, 0, 0]] },
  torso: [[0, 0, 0, 0], [0.09, 8, 36, 16, OUT], [0.4, 12, 6, 0]], head: [[0, 0, 0, 0], [0.09, 0, 30, 16, OUT], [0.4, 0, 0, 0]],
  arm_r: [[0, -40, 0, 20], [0.09, -70, -30, 0, OUT], [0.4, -56, -8, 10]], arm_l: [[0, -50, 10, -24], [0.09, -20, 0, -56, OUT], [0.4, -46, 24, -20]] });
hurt('stagger', 0.6, 5, true, {
  root: { rotation: [[0, -8, 6, 0], [0.12, -24, 0, -4, OUT], [0.3, -14, 4, 4], [0.6, 0, 16, 0]], position: [[0, 0, 0, 0], [0.14, 0, -1, -6, OUT], [0.3, 0, -2, -5], [0.6, 0, 0, 0]] },
  torso: [[0, -10, 0, 0], [0.12, -34, 10, -6, OUT], [0.3, 26, 0, 4], [0.6, 12, 6, 0]], head: [[0, -10, 0, 0], [0.12, -30, 0, 0, OUT], [0.3, 26, 0, 0], [0.6, 0, 0, 0]],
  arm_r: [[0, -60, 6, 30], [0.12, -80, 30, 70, OUT], [0.3, -20, 0, 30], [0.6, -56, -8, 10]], arm_l: [[0, -60, 6, -30], [0.12, -90, -20, -70, OUT], [0.3, -30, 0, -30], [0.6, -46, 24, -20]],
  leg_r: [[0, 10, 0, 5], [0.12, 44, 0, 6, OUT], [0.3, 20, 0, 8], [0.6, 20, 0, 5]], leg_l: [[0, -20, 0, -5], [0.12, -34, 0, -6, OUT], [0.3, 24, 0, -8], [0.6, -20, 0, -3]] });
clip('down_back', 2.0, { kind: 'down', arms: 'all', weight: 1, sound: 'fall' }, {
  root: { rotation: [[0, -10, 0, 0], [0.28, -84, 6, 0, IN], [0.36, -78, 6, 0, OUT], [0.44, -86, 6, 0], [1.15, -84, 8, 0], [1.5, -34, 20, 0], [2.0, 0, 16, 0]], position: [[0, 0, 1, 0], [0.12, 0, 4, -4], [0.28, 0, 2, -8, IN], [1.15, 0, 2, -8], [1.5, 0, 0, -5], [2.0, 0, 0, 0]] },
  torso: [[0, -20, 0, 0], [0.28, 6, 0, 0], [0.9, 4, 0, 0], [1.2, 34, 0, 0], [1.5, 44, 10, 0], [2.0, 12, 6, 0]], head: [[0, -20, 0, 0], [0.28, 20, 0, 0], [0.5, -6, 20, 0], [0.9, -4, -20, 0], [1.3, 20, 0, 0], [2.0, 0, 0, 0]],
  arm_r: [[0, -100, 20, 60, OUT], [0.28, -150, 0, 60], [0.4, -20, 0, 80], [1.0, -30, 0, 60], [1.4, 30, 0, 30], [2.0, -56, -8, 10]], arm_l: [[0, -100, -20, -60, OUT], [0.28, -160, 0, -50], [0.4, -20, 0, -80], [1.0, -90, 20, -10], [1.4, 34, 0, -30], [2.0, -46, 24, -20]],
  leg_r: [[0, -20, 0, 6], [0.2, -60, 0, 10], [0.4, -6, 0, 12], [1.0, -14, 0, 8], [1.4, -76, 0, 6], [1.7, -30, 0, 6], [2.0, 20, 0, 5]], leg_l: [[0, -40, 0, -6], [0.2, -70, 0, -10], [0.4, -20, 0, -12], [1.0, -30, 0, -8], [1.4, -50, 0, -6], [1.7, 20, 0, -5], [2.0, -20, 0, -3]] });
clip('down_front', 1.9, { kind: 'down', arms: 'all', weight: 0.7, sound: 'fall' }, {
  root: { rotation: [[0, 0, 0, 0], [0.12, -10, 0, 0], [0.42, 84, -8, 0, IN], [0.5, 78, -8, 0], [0.58, 84, -8, 0], [1.1, 82, -6, 0], [1.45, 40, 6, 0], [1.9, 0, 16, 0]], position: [[0, 0, 0, 0], [0.42, 0, 2, 0, IN], [1.1, 0, 2, 0], [1.9, 0, 0, 0]] },
  torso: [[0, -10, 0, 0], [0.12, 20, 0, 0], [0.42, -8, 0, 0], [1.0, -10, 6, 0], [1.3, -30, 0, 0], [1.55, 20, 0, 0], [1.9, 12, 6, 0]], head: [[0, 0, 0, 0], [0.42, -20, 30, 0], [1.0, -10, -30, 0], [1.4, -30, 0, 0], [1.9, 0, 0, 0]],
  arm_r: [[0, -60, 0, 30], [0.42, -150, 0, 24], [0.6, -120, 0, 40], [1.1, -100, 0, 30], [1.4, -70, 0, 10], [1.9, -56, -8, 10]], arm_l: [[0, -60, 0, -30], [0.42, -160, 0, -20], [0.6, -110, 0, -50], [1.1, -100, 0, -30], [1.4, -70, 0, -10], [1.9, -46, 24, -20]],
  leg_r: [[0, 20, 0, 5], [0.3, 40, 0, 6], [0.5, 4, 0, 8], [1.2, -10, 0, 8], [1.5, -80, 0, 5], [1.9, 20, 0, 5]], leg_l: [[0, -20, 0, -5], [0.3, 30, 0, -6], [0.5, 10, 0, -10], [1.2, 6, 0, -8], [1.5, 10, 0, -5], [1.9, -20, 0, -3]] });

// ------------------------------------------------------------------ between the blows
clip('feint', 0.55, { kind: 'feint', arms: 'blade shield heavy spear fists', weight: 1 }, {
  root: { rotation: [[0, 0, 20, 0], [0.16, 6, 4, 0, OUT], [0.3, -4, 20, 0], [0.55, 0, 18, 0]], position: [[0, 0, 0, 0], [0.16, 0, 0, 4, OUT], [0.3, 0, 0, -2], [0.55, 0, 0, 0]] },
  torso: [[0, 12, 14, 0], [0.16, 22, -8, 0, OUT], [0.3, 4, 12, 0], [0.55, 12, 6, 0]] });
clip('shake', 0.7, { kind: 'feint', arms: 'blade heavy', weight: 0.7 }, {
  torso: [[0, 10, 6, 0], [0.35, 4, 16, -4], [0.7, 12, 6, 0]], arm_r: [[0, -60, 0, 14], [0.2, -40, 14, 34], [0.35, -60, 10, 24], [0.5, -44, 14, 34], [0.7, -58, -8, 10]], hand_r: [[0, 10, 0, 0], [0.2, 40, 0, 40], [0.35, -10, 0, -30], [0.5, 40, 0, 40], [0.7, 12, 0, 0]] });
clip('taunt', 1.3, { kind: 'taunt', arms: 'blade heavy spear fists shield', weight: 1, sound: 'shout' }, {
  root: { rotation: [[0, 0, 10, 0], [0.4, -8, 0, 0], [0.9, -8, 0, 0], [1.3, 0, 16, 0]], position: [[0, 0, 0, 0], [0.4, 0, 0, 1], [1.3, 0, 0, 0]] },
  torso: [[0, 10, 0, 0], [0.35, -16, 8, 0, OUT], [0.6, -10, -4, 0], [0.85, -16, 8, 0], [1.3, 12, 6, 0]], head: [[0, 0, 0, 0], [0.35, -14, 0, 0], [0.9, -10, 0, 0], [1.3, 0, 0, 0]],
  arm_r: [[0, -80, 0, 14], [0.35, -174, 0, 16, OUT], [0.6, -150, 0, 20], [0.85, -174, 0, 16], [1.3, -58, -8, 10]], hand_r: [[0, 20, 0, 0], [0.35, 60, 0, 0], [0.85, 60, 0, 0], [1.3, 12, 0, 0]],
  arm_l: [[0, -40, 0, -24], [0.35, -30, 0, -60, OUT], [0.85, -30, 0, -60], [1.3, -46, 24, -22]] });
clip('beat_shield', 1.4, { kind: 'taunt', arms: 'shield', weight: 2.5, sound: 'beat' }, {
  root: { rotation: [[0, 0, 24, 0], [1.4, 0, 24, 0]], position: [[0, 0, 0, 0], [0.3, 0, -1, 0], [0.45, 0, 0, 0], [0.7, 0, -1, 0], [0.85, 0, 0, 0], [1.1, 0, -1, 0], [1.4, 0, 0, 0]] },
  torso: [[0, 12, 10, 0], [0.3, 18, -14, 0, SNAP], [0.5, 10, 14, 0], [0.7, 18, -14, 0, SNAP], [0.9, 10, 14, 0], [1.1, 18, -14, 0, SNAP], [1.4, 14, 6, 0]],
  arm_l: [[0, -84, 34, 0], [1.1, -84, 34, 0], [1.4, -72, 22, -4]],
  arm_r: [[0, -60, 10, 24], [0.3, -74, -46, 0, SNAP], [0.5, -64, 14, 26], [0.7, -74, -46, 0, SNAP], [0.9, -64, 14, 26], [1.1, -74, -46, 0, SNAP], [1.4, -34, 4, 20]], hand_r: [[0, 10, 0, 0], [0.3, 30, 0, 30], [0.5, 0, 0, 0], [0.7, 30, 0, 30], [0.9, 0, 0, 0], [1.1, 30, 0, 30], [1.4, -8, 0, 0]] });
// ------------------------------------------------------------------ the field is ours
clip('cheer', 1.6, { own: true, kind: 'cheer', arms: 'all', weight: 1, sound: 'cheer' }, {
  torso: [[0, 2, 0, 0], [0.4, -5, 5, 0], [1.1, -4, 3, 0], [1.6, 2, 0, 0]], head: [[0, 0, 0, 0], [0.4, -10, 0, 0], [1.1, -8, 0, 0], [1.6, 0, 0, 0]],
  arm_r: [[0, -20, 0, 6], [0.4, -148, 0, 12], [0.75, -138, 0, 14], [1.1, -148, 0, 12], [1.6, -20, 0, 6]], hand_r: [[0, 10, 0, 0], [0.4, 46, 0, 0], [1.1, 46, 0, 0], [1.6, 10, 0, 0]],
  arm_l: [[0, -4, 0, -6], [0.4, -10, 4, -12], [1.1, -10, 4, -12], [1.6, -4, 0, -6]] });
clip('pump', 1.4, { own: true, kind: 'cheer', arms: 'all', weight: 1, sound: 'cheer' }, {
  torso: [[0, 2, 0, 0], [0.35, -3, 6, 0], [0.65, 3, 2, 0], [0.95, -3, 6, 0], [1.4, 2, 0, 0]], head: [[0, 0, 0, 0], [0.35, -6, 0, 0], [1.4, 0, 0, 0]],
  arm_r: [[0, -20, 0, 6], [0.35, -128, -4, 12], [0.65, -98, -4, 14], [0.95, -128, -4, 12], [1.4, -20, 0, 6]], hand_r: [[0, 10, 0, 0], [0.35, 26, 0, 0], [0.95, 26, 0, 0], [1.4, 10, 0, 0]],
  arm_l: [[0, -4, 0, -6], [0.35, -8, 0, -10], [1.4, -4, 0, -6]] });

const file = process.argv[2] || join(dirname(fileURLToPath(import.meta.url)), '../../dev/src/patch/resources/assets/rwbattle/moves.animation.json');
const lines = [];
for (const [name, c] of Object.entries(out)) {
  const { bones, ...head } = c;
  lines.push(`  ${JSON.stringify(name)}: ${JSON.stringify(head).slice(0, -1)}, "bones": {\n` + Object.entries(bones).map(([b, t]) => `    ${JSON.stringify(b)}: ${JSON.stringify(t)}`).join(',\n') + '\n  }}');
}
writeFileSync(file, '{"format_version": "1.8.0", "animations": {\n' + lines.join(',\n') + '\n}}\n');
console.log(Object.keys(out).length + ' gibov -> ' + file);
