# Changelog — CustomNPCs Rework 1.12.2

## v2 development

- M27: characters with a mind. A general who thinks with Claude: tell him by voice or chat to build a wall or a church, and he has it drawn as a preview, recruits slaves,
  puts down chests and leads the work to the end; he calls soldiers, marches armies and mans towers. `/soul`, own characters as files (`RwSoul`, `RwVoice`).
  [How it works, checks and limits](meritve/2026-12-26-M27-um.md).
- M26: slaves, a new NPC role. A crew digs its own mine, fells trees and builds whole towns block by block from a pale preview that only the owner sees, with scaffolds it
  takes down again. Slave whistle, slave chest, scaffold and `/slave` (`RwSlaves`). [How it works, checks and limits](meritve/2026-12-26-M26-suznji.md).
- Jaka's Builder Wand (`RwBuilderWand`): 360 buildings with a preview in the world, placed at once or left to the slaves.
- M23: a war of kingdoms costs less. A battle of 1,760 NPCs: 35.8 → 27.9 ms a tick, the hitch at every save 157 → 109 ms, 30 % less garbage, with the same results
  (searches for foes by class, boxes of full blocks, saved blocks, snapshots for smart NPCs). New: `/rwquiet` lets chosen citizens whom nobody sees compute five times more rarely
  (`RwQuietDistance`). [Measurements, search threads and limits](meritve/2026-12-26-M23-spopad-kraljestev.md).
- M22.3: ships. With MovingWorld and Davinci's Vessels a general whose target lies across the sea takes his whole army there by ship: everybody finds a place on
  deck, the horses too, the ships sail side by side, run up a beach near the target and all go over the side into battle; the empty ships wait and bring the survivors home
  (`general ships on|off|auto`, `general home`, "z ladjami", "domov"). The grappling hook now grips a sailing ship and pulls you up on her deck. Without the ship mods nothing changes.
  [How it works, checks and limits](meritve/2026-12-26-M22.3-ladje.md).
- M24: guns in the bundled Varied Commodities, for players and NPCs: twenty modern ones and nine of the Pixel Gun mod, with aiming, scopes, reloading,
  recoil and sounds of their own, and the enchantment High Caliber. [How it works, checks and limits](meritve/2026-12-26-M24-orozje.md).

- M22.2: a general for a smart team. `/smart <team> general [name]` (or "you are the general", or the button in the editor): he takes the army he is given or
  recruits one, looks at the defenders and the ground, sends foot to the front, cavalry to the flank and assassins to the rear, waits for all and gives the signal with a
  horn; he retreats and tries again from another side, and a deputy takes over when he falls. [How it works, checks and limits](meritve/2026-12-25-M22.2-general.md).

- M22.0 and M22.1: smart NPCs on ships and on horseback. They stand, walk, climb and fight on a sailing deck; cavalry (`/smart <team> cavalry`, or a
  wild horse they tame themselves) rides long ways, charges, shoots from the saddle and dismounts before a house. `RwSmartMax` is now 24.
  [How it works, measurements and limits](meritve/2026-12-25-M22.1-ladja-in-konjenica.md).

- M22.4: a grappling hook in the bundled Varied Commodities, for players and smart NPCs: reel up walls and over the edge, swing on a rope that
  bends round corners, abseil, pull a foe over or a rider off his horse, leap to a heavy one. Assassins climb a wall and go down the rope inside.
  [How it works, checks and limits](meritve/2026-12-25-M22.4-kavelj.md).

- M21: smart NPCs (`RwSmart`, a new role in the editor; needs NPC Baritone on the server). An NPC who plays like a player: gathers, crafts,
  mines, eats, builds, fights with sprint jumps, critical blows, shield and bow, has a character and friends, and works towards a goal: beat
  Minecraft, assassinate somebody, raid a place with recruited men, settle, gather, follow, guard. Each can lead a company of his own that follows him.
  Orders by editor, `/smart` or plain words; optional free talk through the Claude program of the server's owner (`RwSmartClaude`, off).
  [How it works, measurements and limits](meritve/2026-12-25-M21-pametni-NPC.md).

- M20: ladders, sieges and battles on hard ground (`RwClimb`, `RwSiege`, on by default). Every NPC climbs ladders hand over hand,
  weapon on his back, on ordinary paths, on marches and in battle: up, down, from the side, through wooden hatches, one behind the
  other. An army NPC whose weapon is a ladder carries a siege ladder: when a wall cuts his army off from its goal or its enemies he
  runs there and raises it, and the others storm the wall over it. Defenders strike climbers off and push ladders over; they are
  raised again. No blocks are placed. Battles now work in forests, villages, castles and at bridges: each side shares one map of
  distances to its enemies, so men go round trees and houses, through doors, over bridges and up stairs without a path search each.
  [How it works, measurements and limits](meritve/2026-12-25-M20-lestve-in-obleganje.md).

- Fixed: the game crashed in the main menu up to half a minute after a world with NPCs farther than `RwImpostorStart` (56 blocks) was left.
  Fixed: a missing model of one LOTR weapon while resources load made the game switch off all resource packs; that weapon is now skipped
  and named in the log. [Cause and check](meritve/2026-12-25-popravek-meni-lotr.md).

- M19: battles of armies (`RwBattle`, on by default, only for NPCs in an army with `RwArmies=1`). When two armies meet they
  charge, clash and fight man against man with 69 data-driven moves: cuts, thrusts, wards, shield blows, kicks, falls and getting up
  again. Rear ranks keep their distance and step into gaps, flanks go round, archers loose volleys over the others, riders gallop
  through, throw men down and hunt archers. Pikemen (any weapon called "pike") form blocks with levelled pikes. Banners, horns, war
  cries, flying armour, arrows that stay in the ground, bodies of men and horses. Everybody has his own pace and gets tired.
  Strength, delay, range, armour and scripts of the NPC stay as set. Also fixed: far NPCs shown as Steves after their name or
  look changed, the frame drops while looks of a large army were made, NPCs in Epic Knights helmets that took nearly all FPS and
  memory (`RwArmorModels`), and spectators who were not told of changed NPCs. New command `/rwbattle`.
  [How it works, measurements and limits](meritve/2026-12-24-M19-bitka-vojsk.md).

- M11.12: every soldier of an army walks a way of his own. The army no longer follows one route or waits for anybody: the
  server works out the distance to the goal for the whole area once, and every member reads his own direction from it, spreads
  over several ways, steers around the others and takes his place in the formation. In a real forest 60 of 60 arrive in 50 s
  (before: 37 in 90 s), over 602 blocks of natural terrain 60 of 60 (before: none). New: attack move with `engage`, march
  through points, direction and width of the front (`/rwarmy route`), climbing out of pits, riders. The Xaero bridge v0.1.17
  draws the front with a right drag, previews every place, and shows every soldier as a dot.
  [Measurements and limits](meritve/2026-12-24-M11.12-lastni-vektorji.md).

- M18: a faster server tick with the same NPC behaviour, on by default. Path following shares what blocks are
  between NPCs until a block changes (`RwPathFollowCache`), the search for neighbours in a crowd tests boxes
  stored side by side (`RwCrowdIndex`), synched entity values are read by number (`RwEntityTable`), and chunks
  and block boxes around an entity are looked up once (`RwBlockReads`). A 1000-NPC fight went from 13.75 to 7.90 ms
  per tick, 500 idle NPCs from 2.10 to 1.92 ms, old and new alternating in one run; 244 million live comparisons
  with the original found no difference. New command `/rwfast`. [Measurements and limits](meritve/2026-12-24-M18-hitrejsi-tick.md).

- M17: all NPCs of a frame are now drawn together (`RwNpcScene`, client, on by default). The original
  model, armour, item and name code still runs, but its GL calls are collected and sent in a few draw
  calls. 200 NPCs of the owner's army in the owner's mod pack went from 101 to 253 FPS, 200 with iron
  gear from 99 to 422 FPS, 500 from 47.5 to 224.5 FPS; the picture stays the same within edge-pixel noise.
  Unsupported cases keep the original renderer, and 0 restores it completely.
  [Measurements and limits](meritve/2026-12-22-M17-skupni-izris-NPC.md).

- The Behemoth is remade in the style of the other two Siegius NPCs: a plain blocky model with calm
  textures, new animations with both hands on the log, and a second attack, `log_slam`, against enemies
  all round him. [Pictures and verification](meritve/2026-12-12-behemoth.md).

- The Siegius Mysterious Man and Mace Rider are remade: new models, textures and animations,
  a glowing magic ball with a burst and splash damage, a staff whirl, and a boar charge.
  Rig packs gain the bone key `render` (`glow`, `add`, `flare`, `fade`) and the idle clip key `spin`.
  [Pictures and verification](meritve/2026-12-13-siegius.md).

- M4.11.0 research is complete: flat-ground diagonals require changes to both
  neighbours and search costs. M4.11 remains unimplemented; runtime behaviour and
  defaults are unchanged. [Implementation contract](raziskave/M4.11.0-kopenske-diagonale.md).

- M4.13 adds opt-in `RwPathFollowSoft` (`/rwpath mehko`): walking NPCs advance along their
  path as in 1.21.1 without reading blocks and no longer cut corners; doors and danger points
  are never skipped. In a 500-NPC fight path following fell from 33.6 % to 0.9 % of the tick
  (one run). More NPCs get through a door; on open ground arrival is slower. Default stays 0.
  [Measurements and limits](meritve/2026-12-08-M4.13-mehko-sledenje.md).

- M4.14c fixes distant squad anchor requests by asking the real navigator for bounded
  legs while keeping the final goal. All six controller tests pass, including the door
  regression and one cost pair for 50/200 members; constants and defaults stay unchanged.
  [Measurements and limits](meritve/2026-12-08-M4.14c-cena-formacij.md).

- M4.14d confirms that squad members follow the squad's shared path: on the walled door
  course an 8-member legion needs one path search, has no stuck members and finishes in
  100 ticks (limit 246). No code change; the behavior comes from P4.
  [Coverage and limits](meritve/2026-12-08-M4.14d-potrditev.md).

- M12.6 completes M12: URL skins, the disk cache and profile skins pass the final
  matrix on the packaged Forge client without OptiFine, with OptiFine HD U G5 and with
  BSL v7.1.04 (15 cells). Only test harnesses changed; switches stay 0.
  [Coverage and limits](meritve/2026-12-08-M12.6-zapakiran-sprejem.md).

- M12.5 adds opt-in `RwSkinProfileCache` for NPCs with a player-profile skin: profile
  textures are keyed by id, name and payload, so a changed profile shows its new skin at
  once, and a profile without a skin is retried within 15 s while in view. Vanilla
  behavior is unchanged at 0. [Coverage and limits](meritve/2026-12-08-M12.5-profilni-cache.md).

- M12.4 verifies existing opt-in URL skin CPU/GPU ownership across four real
  reload/delete/disconnect/reconnect cycles: 345 checks, 68 bounded uploads and
  collection of observed CPU images and raster arrays. No production behavior or
  default changes. [Coverage and limits](meritve/2026-12-08-M12.4-upload-zivljenjski-cikel.md).

- M12.3 adds a disk cache for opt-in URL skins (`RwSkinPipeline=1`, limit
  `RwSkinDiskCacheMiB=256`): restart loads fresh skins from disk, HTTP freshness/ETag/304
  and `no-store` are honoured, server errors show the cached skin, damaged entries are
  repaired and an unusable folder falls back to memory. F3+T revalidates. No speed-up is
  claimed. [Coverage and limits](meritve/2026-12-08-M12.3-diskovni-cache.md).

- M12.2 adds opt-in bounded NPC URL skin loading (`RwSkinPipeline=0`): four workers,
  timeout/retry and pre-decode image limits, bounded GPU uploads, cancellation and
  late L2/L3 fallback repair. Reload keeps the last good skin; M16 player rigs use
  the same URL texture. One 500-URL pair gave loading p95 +2.69%, with slower final
  loading through four workers. Disk caching is covered by M12.3; the final compatibility
  matrix remains open. [Coverage and limits](meritve/2026-11-21-M12.2-omejen-loader.md).

- M16.7c2 loads clone editing folders at startup and through `/rwcreature reload`.
  Spawn/deploy preserve every script tab, language, enabled state and rig. Existing NPCs
  keep their clone data; invalid reloads keep the previous revision. Ordinary M15 packs
  retain their behavior. [Coverage and limits](meritve/2026-11-19-M16.7c2-ziva-mapa.md).

- M16.7c1 adds administrator-only `/rwcreature unpack clone`, `unpack npc` and `pack`.
  Clone editing folders preserve typed settings, every script tab and exact animation text;
  conflicting edits or existing destinations are refused. Pack creates a standalone clone
  in the configured readable or legacy format. Direct loading/spawning is provided by
  M16.7c2 above. [Disk coverage and limits](meritve/2026-11-19-M16.7c1-disk-ukazi.md).

- The mod jar ships the Logbreaker pack and installs it into `customnpcs/creatures/logbreaker`
  at server start when that folder is missing.
- Logbreaker is now a hunched masked giant in dark iron and striped wraps. He carries a round
  sawn log resting on his shoulder with his arm wrapped over it, and lifts it to slam it
  down with both hands.
- Added the Logbreaker creature pack with an original Gallic warrior, a shoulder-carried log,
  and a ground slam. The `camera_shake` rig event adds a short local camera shake at impact.

- Nearby model batching is enabled by default (`RwNpcInstancing=1`). OptiFine and other
  unsupported cases use the original renderer.
- Simplified character details start beyond 32 blocks (`RwLodStart=32`), with flat headwear
  and no extra eye layer, labels or chat bubbles at L1. L2/L3 impostors use the existing thresholds.
- An NPC's combat tracker keeps its latest 64 hits by default (`RwCombatEntryCap=64`).
  Older hits no longer count for the best attacker and death message.
- Existing configs keep explicit values. Each new default can be overridden with 0.

- M14.3b8 proves in a real packaged Forge client with the owner's OptiFine 1.12.2 HD U G5,
  without a shader pack and with BSL v7.1.04, that `RwNpcInstancing=1` never builds the batch
  program: frozen A/B/A2 images stay bitwise original and the living world draws only the
  original renderer, with no GL errors. Production code is unchanged; `RwNpcInstancing` stays 0.
  [Coverage and limits](meritve/2026-11-18-M14.3b8-optifine.md).
- M14.3b7 sends NPCs with CNPC MorePlayerModels parts (legs, wings, tail, ears, breasts)
  to the complete original renderer, and proves that subclassed renderers/models, Classic
  and 64×32 models stay bitwise original. With the real MorePlayerModels jar (network
  isolated) an ordinary NPC next to a winged player stays batched. 34/34 checks; one
  idle-500 pair measured p95 9.93 → 8.19 ms. `RwNpcInstancing` stays 0.
  [Coverage and limits](meritve/2026-11-18-M14.3b7-mpm-renderer.md).
- M14.3b6 keeps URL skins on the complete original render path while downloading,
  after success and after failure. Real loopback PNG/404 checks passed (14/14), with
  bitwise URL images, known skin references and ordinary batch recovery. One idle-500
  pair measured p95 9.8663 → 8.2063 ms. `RwNpcInstancing` stays 0; wider compatibility
  and default enablement remain open. [Coverage and limits](meritve/2026-11-18-M14.3b6-url.md).
- M14.3b5 fixes a reproduced depth mismatch during walking with an explicit fused clip
  transform (GL 3.2 + ARB_gpu_shader5 required, otherwise the original renderer).
  Live patrol/combat passed 212 images, 825 interpolation probes and 3,377 world frames;
  depth regression and required shader regressions passed. One idle-500 pair measured
  p95 10.1121 → 7.9463 ms. `RwNpcInstancing` stays 0; URL/MPM/OptiFine/shader proof and
  default enablement remain open. [Coverage and limits](meritve/2026-11-18-M14.3b5-hoja-boj.md).
- M14.3b2 verifies the existing M16 renderer, CNPC GUI preview method and baker render stage:
  36 checks across 16 frozen image cases passed. Production rendering is unchanged;
  full atlas/L2 transitions and wider compatibility remain open, `RwNpcInstancing` stays 0.
  [Coverage and limits](meritve/2026-11-18-M14.3b2-konteksti.md).
- M14.3b1 keeps NPCs with overlay textures, equipment or a mount on the complete original
  render path. The whole-renderer proof passed 54 checks across 25 frozen fixtures, including
  events, layers and visible names; one idle-500 pair measured p95 10.094 → 8.025 ms.
  `RwNpcInstancing` stays 0; live compatibility and default enablement remain open.
  [Coverage and limits](meritve/2026-11-18-M14.3b-celoten-izris.md).
- M14.3a preserves foreign GL program/VAO bindings between NPC draws in the same frame and
  releases batch meshes and shaders on resource reload and world unload, even with the switch off.
  Native checks passed (28/28); one current idle-500 pair measured p95 10.077 → 8.200 ms.
  `RwNpcInstancing` stays 0; wider compatibility remains open.
  [Coverage and limits](meritve/2026-11-18-M14.3a-GL-meja.md).
- M14.2a adds optional single-draw rendering for the twelve main parts of an ordinary CNPC
  player model (`RwNpcInstancing=0` by default). All 200 image comparisons passed; one idle-500
  pair measured frame p95 10.268 → 8.075 ms. Compatibility and default enablement remain open.
  [Coverage and limits](meritve/2026-11-18-M14.2-en-izris.md).
- M16.7b: `clone.json` in a creature folder accepts the readable clone format as well as legacy.
  Accepted on a dev dedicated server (29 checks); an unknown readable version refuses the
  reload. [Note](meritve/2026-11-18-M16.7b-mapa-bitja.md).
- Readable clone JSON is now the default (`RwReadableClones=1`, Q484). Existing configs keep
  their written value; set 0 to write legacy files for the original mod.
- M14.1a prepares nearby-model rendering with a neutral `ModelScaleRenderer` source transfer,
  four characterization tests and 93 identical GPU part comparisons on one dev client.
  [Coverage and limits](meritve/2026-11-16-M14.1a-baseline.md).
- M16.6 adds readable clone JSON through `RwReadableClones=1`, with descriptive sections,
  script lines, four frozen defaults and typed extra data. Both formats load at 0 and 1.
  The first explicit overwrite of legacy preserves `.json.v0.bak`. The original mod requires
  that backup or a legacy export for rollback. Default 0 writes legacy.
  [Coverage and limits](meritve/2026-11-16-M16.6-berljivi-kloni.md).
- M16.5: measured 200 idle rigged NPCs with `RwAnimCore` off and on; frame p95 7.017/5.822 ms
  on one integrated dev client. The rig replaces the normal model and layers; this is cost data
  for that configuration. `RwAnimCore` stays 0 by default. See [limits](meritve/2026-11-16-M16.5-cena-rig.md).
- With `RwLinkedGroups=1`, removing a Linked NPC group deletes `<group>.json` and `<group>.json_prev`, so the
  group no longer comes back after a restart (Q393, Q459).
- `ArmyApi.members` and army orders no longer include a member in its death ticks or waiting to
  respawn (Q458).
- With `RwFlyLineOfSight=1` and `RwPathResume=1`, flying NPCs no longer stall at the edge of a wall:
  the wall test course passes 6/6 instead of 5/6 (Q84, Q457).
- Optional single-JAR build with Varied Commodities, with its original Forge mod and registry IDs.
- Command Staff selects ground NPCs in a growing circle, applies six behaviour modes and sends
  the selection to separate formation slots (`RwCommandStaff=1`).

- M10.4 introduced `RwCombatEntryCap=N` to keep only the newest N combat-tracker hits per NPC, so NPCs
  in endless combat no longer grow the heap (M10.4). Older hits stop counting for the death message.
- NPC wand → **Global → Armies** lets operators create and list armies in game.
- With `RwAnimCore=1`, **Display → Rig model...** selects a built-in or server creature model.
- Server creature folders support custom models, textures, animation events, clone settings and scripts.
  `/rwcreature deploy` synchronizes assets to clients and places a complete pack.

## v1.0 candidate (2026-10-30)

Base: **CustomNPCs 1.12.2 (01Oct19)**, Forge 14.23.5.2847, Java 8. Settings, installation and
rollback: [UPORABNIKI.md](UPORABNIKI.md). Source of every entry: the register
[04-REGISTRI.md](04-REGISTRI.md#sprejete-spremembe-obnašanja) and the `@ConfigProp` text in
`CustomNpcs.java`. 0 is always the original behaviour.

This is a release **candidate**: the 4 h soak (M10.4) left an open heap question and a real
modpack test (M10.3, Q1) was not run. The client matrix passed later on a dev pair (Q436). See [UPORABNIKI.md §6](UPORABNIKI.md#6-known-limitations-of-this-release).

### Behaviour changes ON by default

You notice these without changing any setting. Set the key to 0 to get the original.

| Change | Key (default) | Side |
|---|---|---|
| An NPC with no path to its target waits 20 ticks before searching again; it can react up to 20 ticks later (M5.6, D-037) | `RwPathNegCache` (1) | server |
| NPCs beyond the tracker range are sent as light placeholders (`rwfar` channel) and drawn as impostors: no limb animation, eyes or name; half-visible NPCs are half-transparent impostors (M5-V, D-051) | `RwFarView` (2), `RwFarRange` (384) | both |
| Tracked NPCs farther than 56 blocks are drawn as impostors; NPCs out of vanilla render range stay visible as impostors up to the fog (M5-V.6) | `RwImpostorStart` (56), `RwImpostorAtlas` (2048) | client |
| With an active OptiFine shader pack the original renderer is used (no impostors) unless enabled (M5-V.7) | `RwFarShaders` (0) | client |
| The render box covers the whole model, so NPCs at the screen edge or partly behind cover are drawn; NPCs without a hitbox and lying/dead NPCs have the render range of a standing NPC with a hitbox (M5-K K12, D-052) | `RwRenderBox` (1) | client |
| 3D headwear skips fully transparent quads; single edge pixels may differ (M5-K K14b, D-049) | `RwHeadwearSkip` (1) | client |
| Client coremod inserts a call into `RenderGlobal.renderEntities`; with `RwFarView=0` it only returns (M5-V.5) | `RwFarView` | client |

### Same result, faster — ON by default

Proven identical in tests (D-032): `RwTargetPrefilter` (2), `RwPathFollowCache`, `RwPathSearchMemo`,
`RwMoveBoxes`, `RwDataShadow`, `RwCollideSkip`, `RwBlinkRecipients`, `RwLabelCache` (all 1).
Measured against the 5 Oct baseline: 8 of 9 cells faster, idle-500 p95 MSPT −92.9 %
([M10.2](meritve/2026-10-30-M10.2-baseline.md), dev server).

### Fixes — always on, no setting

- NBT JSON: long arrays read as longs; empty `[B;]`/`[I;]`/`[L;]` keep their type; byte/int/long
  lists stay lists; strings keep leading spaces and line breaks; a string ending in `\`, `NaN`,
  `Infinity` and an empty key are read instead of throwing; empty key is written; nesting is
  limited to 512 with a clear error instead of `StackOverflowError` (R9).
- Saving: clone, player, dialog, quest, linked NPC, trader market, world controller, client
  preset and schematic files are written, validated and atomically replaced; the old file stays
  on error. `SaveFile` flushes. The player save queue is bound to the world session (B1, B2).
- Scripts: a nested event restores the previous `Current` (and `CurrentType` in JS) (M6.6);
  reload restores a JS tab after an error and a previously missing hook (M6.5).
- Client: CustomNPCs packets are handed to the client thread before the player is looked up, so
  the login sync (dialogs, quests, factions, player data) is no longer dropped when it arrives
  before the join packet is processed (P2, Q251).

### New opt-in features — OFF by default

| Feature | Key / where | Notes |
|---|---|---|
| NPC mount ridden by an NPC steers itself; rider `tpTo` moves the mount; full hitbox after dismount (M3.3–M3.5) | `RwMountSteering` 0/1/2, `/rwmount` | |
| Melee attack starts before a wander/move path ends (M3.6) | `RwAttackPriority`, `/rwattack` | |
| Per-NPC hitbox modes solid/smart with shield weight; NPC carrier with NPC crew pushed with total mass (M3.8, D-028); mode in the NPC GUI (M3.8b) | `RwHitbox`, NBT `RwHitboxMode`, `RwHitboxShieldWeight` (200), `RwHitboxShieldItems` | |
| Path continuation to goals beyond the navigation range (M4.10, D-084) | `RwPathResume`, `/rwpath nadaljuj` | flying: stalled resume retries once with a 1024-node search (P3); corner/maze pass only together with `RwFlyLineOfSight`; walking keeps the 200-node limit |
| Flying NPC line-of-sight check while following a path (M4.17, D-085) | `RwFlyLineOfSight`, `/rwpath vidno` | attempt-1 cost +32 % in flying combat (Q83) |
| Hover flight: direct 3D movement, holds position, stops without sliding (M4.3, D-087) | NBT `RwFlightMode`=1; AI → Movement → `Fly: Hover` when Navigation = Flying (P6) | Original remains default; saved Momentum shown disabled and preserved |
| Baritone navigation backend per NPC, GUI AI → Movement → Backend (M4.15b/c, D-089) | `RwNavBackend` + NBT `RwNavBackend`, `/rwnav` | needs `npcbaritone` library; P8 cost at 2000 NPCs measured once ([note](meritve/2026-11-03-P8-baritone-cena.md)): lower MSPT, live heap +157/+449 MB, possible per-NPC settings retention in the library |
| Formations with home and facing at the end (M4.14) | `/rwsquad`, `FormationApi` | P4: members go in column through narrow doors and follow the shared path without extra searches; acceptance per Q257 (slots, lag), one scene |
| Client LOD: NPCs beyond N blocks without eyes, name, chat bubbles and 3D headwear (M5-K K5) | `RwLodStart` (0) | changes the look of distant NPCs |
| **Java NPC scripts** (`ScriptLanguage=Java`) with the same hooks as JS, `IPlayer`/`IWorld` access, API docs and IDE template (M6.1–M6.11, D-090) | `RwJavaClasspath` (empty = off, `auto` = from the server, P5) | trusted authors only, no sandbox; needs JDK 8; NPC, player, forge, block, door and item scripts (P5); not projectile |
| Animation API `Animators.of(npc)`: `play`, `queue`, `stop`, `getClip`, `getTick`, `getClips` (M7.9) | always present; does nothing without `customnpcentities` 0.7.0 | |
| Animation hooks `animationStart`, `animationEvent`, `animationEnd` in JS and Java (M7.5, D-095); exact order of every action step and walk/idle/death layers with `event.source` (P7a); `IAnimator.blendTo(clip, ticks)` with a client pose transition (P7b); `/npcanim reload [entityId]` from `config/customnpcs/animations/` with confirmation by every client (P7c) | `RwAnimHooks` (0; 1 = actions + `blendTo` + `/npcanim`, 2 = + walk/idle/death), read at startup | needs `customnpcentities` 0.7.0; layers are script calls only; `blendTo` tested on an integrated client only; reload stops running actions of changed NPCs, dev pairs only, not kept across restart |
| Armies: register saved with the world, army name `RwArmy` on the NPC, `/rwarmy create/assign/unassign/list/info/remove`, script `ArmyApi` (M11.1, v2) | `RwArmies` (0), read at startup | owner is a player UUID or a faction; no map yet; counts loaded NPCs only ([note](meritve/2026-11-03-M11.1-register.md)) |
| Army permissions: `/rwarmy grant/revoke/grants/players`, *view* and *command* for selected or all armies, checked on the server at every command (M11.1b, v2) | `RwArmies` (0), read at startup | `/rwarmy` is now open to non-ops, each action is checked; `command` covers `assign`/`unassign`, `move`/`stop` and `stance`; Permissions GUI added in M11.8b; full permission matrix uses stand-ins ([note](meritve/2026-11-03-M11.1b-dovoljenja.md)) |
| Army clusters and snapshot: `/rwarmy clusters`, channel `rwarmy` answering requests only with the armies a player may see, last known position in the register (M11.2, v2) | `RwArmies` (0), `RwArmyClusterRadius` (48), `RwArmyClusterMin` (8), read at startup | no client GUI draws it yet; cost not measured; tested with one dev client on a dev dedicated server ([note](meritve/2026-11-03-M11.2-grozdi-posnetek.md)) |
| Army companies and saved moves: `/rwarmy move/stop/status`, `ArmyApi.move/stop/status`, one route with company offsets and join for stragglers; active intent resumes after restart (M11.3, v2) | `RwArmies` (0), `RwArmyCompany` (8, 1–24) | 32 ground NPCs in 4 companies of 8, flat legion, dev dedicated only; no long routes, production chunk tickets or combat yet; cost pending M11.10 ([note](meritve/2026-11-03-M11.3-cete.md)) |
| Army swarm and stance: `move … swarm … passive|engage`, `/rwarmy stance`, `ArmyApi.engagement`; saved mode/stance, scattered offsets without forming rows, passive rejects targets during active march/join, engage yields to combat and retains the member's destination (M11.4, v2) | `RwArmies` (0) | one swarm of 8 after restart, real melee kill and return to legion, current rights, stop and equality at 0; flat dev dedicated only; target selected by harness; multiple swarm companies and other combat modes untested; cost M11.10 ([note](meritve/2026-11-03-M11.4-roj-drza.md)) |
| Army Command Staff and AI → Army...: edit existing memberships, confirmed assignment within 16 blocks, Nearby/All lists, server ray target, modes/stance, stop/return with current rights (M11.8a, v2) | `RwArmies` (0); `customnpcs:army_staff` always registered, inactive at 0 | GUI 97 and snapshot regression 90 checks, restart and switch 0, five PNGs reviewed; one real dev client + dev dedicated, 3 NPCs on flat ground; tutorial partly covers Refresh, status limited to two lines; integrated/packaged pairs, larger groups and cost untested ([note](meritve/2026-11-03-M11.8a-palica.md)) |
| Army travelling chunk tickets: armies with an active move hold the chunks of their members plus one ring (at most 49), queued by name, hold the area of the saved last position after a restart, released at arrival/block/stop/server stop, leftovers released at world load (M11.6, v2) | `RwArmies` (0), `RwArmyMaxMarches` (2, 0–16), read at startup | dev dedicated only; M11.5 now proves unload and restart resume ARRIVED after clearing a stale anchor path; long routes of 200 through unloaded chunks remain untested ([original note](meritve/2026-11-03-M11.6-ticket.md), [fix](meritve/2026-11-03-M11.5-dolg-pohod.md)) |
| Army long marches: bounded real paths per leg, stable companies/offsets/direction, saved final goal; finish the last walkable metre with the same move helper and clear stale paths before a new anchor search (M11.5, v2) | `RwArmies` (0) | nine controller tests PASS on one fingerprint: 32 walk over 200 blocks with restart, short/swarm/terrain/ticket regressions, 200-member short final leg ARRIVED; one paired cost repetition p95 6.685 → 10.748 ms, allocation 48.2 → 74.1 MB/s. No widened arrival radius; ordinary squads unchanged. Long difficult routes and live map untested ([note](meritve/2026-11-03-M11.5-dolg-pohod.md)) |
| Army Command Staff Permissions tab: online/cached players, army checkboxes, view/command none/selected/all, server grants and live authority (M11.8b, v2) | `RwArmies` (0) | GUI 101 and staff regression 97 checks, restart/deop/0, five PNGs reviewed; one real dev client + dev dedicated, offline grantee; multiple armies processed sequentially, prior confirmed changes remain on denial/timeout; three reply lines with wheel scroll, 2000-character cap, tutorial partly covers top row; integrated/packaged pairs, concurrent grantors and cost untested ([note](meritve/2026-11-03-M11.8b-dovoljenja-gui.md)) |
| Army edge cases checked without production changes: water, gap, throat, closed-in member, deaths and departure during a march, holding at the goal, world reload mid-return (M11.9, v2) | `RwArmies` (0) | one company of 8 per army on a short route, dev dedicated with forced chunks; one closed-in member blocks the whole army; `ArmyApi.members` can return a dying member for up to 20 ticks ([note](meritve/2026-11-03-M11.9-robni-primeri.md)) |
| Army move without waiting: `freeforall` (`freeforall:column|ring`) in `/rwarmy move`, `ArmyApi.move`, the staff and the Xaero map (**Free for all**, default there; adapter v0.1.13, wire 0.6.2-armies; a map target may be at any distance, its chunk is loaded or generated; a click selects one flag and moving part of an army splits it off, also `/rwarmy moveflag`). One shared route, each member walks it at its own pace, a stuck member searches its own way, a blocked one never stops the others; the shape is taken at the goal (M11.11, v2) | `RwArmies` (0) | 199 scattered members over an obstacle course after a restart, one walled-in member blocked alone; 100 to a target 600 blocks away in never generated terrain with tickets only; dev dedicated only; march p95 15.2 ms vs idle 7.1 with 200 ([note](meritve/2026-11-11-M11.11-freeforall.md)) |
| Army march cost measured, no behaviour change: one army of 200 marching costs server MSPT p95 10.75 ms and 72.7 MB/s against 6.42 ms and 50.4 MB/s idle; travelling tickets add no visible cost; a real client commands 200 through the staff (M11.10, v2) | `RwArmies` (0) | historical measurement before M11.5, one repetition, dev dedicated on flat ground; the short-leg BLOCKED limitation is fixed and rechecked in M11.5 above; live Xaero map is a manual check ([note](meritve/2026-11-03-M11.10-cena.md)) |
| Linked NPCs keep their own home, orientation, moving path and place on that path when group data is applied, also after a world reload (M13.1, v2) | `RwLinkedOwnFields` (0) | two members with paths, dev dedicated, no player or GUI; members without a path not tested; already overwritten values are not restored; cost not measured. [Note](meritve/2026-11-04-M13.1-povezani.md) |
| Linked NPC groups: transfer categories per group with scripts as a new category, undo of the last change (`<group>.json_prev`), transfers per tick limited, `/rwlinked` (M13.2, v2) | `RwLinkedGroups` (0), `RwLinkedBudget` (50) | three members and 200 for the budget, dev dedicated, no player or GUI; `advanced`/`transform` only by key lists; with `RwLinkedOwnFields=0` linking still moves the home of a member with a path; chunk-load transfers not limited; MSPT not measured. [Note](meritve/2026-11-04-M13.2-kategorije.md) |
| Linked NPC groups in the GUI: category boxes, Apply and undo in *Global → Linked NPCs*, channel `rwlinked`, rights checked by the server on every request (M13.2b, v2) | `RwLinkedGroups` (0), both sides | one real dev client and dedicated server, two members; with a server at 0 the screen stays the original; packaged and integrated pairs not run |
| Wand list: multiple selection, name filter and same-name radius; link to an existing group, copy selected categories once, delete and reset the selection; rows show group and loaded count. Denied group replies clear stale boxes/count (M13.3, v2) | `RwLinkedGroups` (0), both sides | unit/build/package and 96 + 120 controller checks passed on one fingerprint; 14 screenshots reviewed. Six NPCs, dev dedicated pair; physical modifier keys, 100+ selections and packet cost not measured. [Note](meritve/2026-11-04-M13.3-palica.md) |
| Mob cloner: **Linked** option places a clone linked to the group named after it (new group from the clone, an existing group is not overwritten); after editing a linked NPC chat reports updated/pending loaded members (M13.4, v2) | `RwLinkedGroups` (0), both sides | one real dev client and dedicated server, three members, one in a truly unloaded chunk and after a restart; deop and 0/mixed pair checked; 127 controller checks, 9 screenshots reviewed. [Note](meritve/2026-11-04-M13.4-kloner.md) |
| Wand list footer keeps the group count with three digit selections; 100 placed NPCs linked with one selection and edited through the group (M13.5, v2) | `RwLinkedGroups` (0), both sides | one real dev client and dedicated server, 62 controller checks, 5 screenshots reviewed; all 100 loaded, MSPT and packets not measured |
| Diagnostics and measurements (M2.1) | `/rwdiag`, `-Drwdiag=on` | `/rwdiag chunks` never releases chunks and logs an NPE on stop (Q241) |
| Xaero army adapter v0.1.9: Armies tab, flags, whole-army selection, formation/swarm/stance/stop, current server rights and safe loaded surface targets; preserves fleet/Winter storm (M11.7b, v2) | `RwArmies` (0), same adapter on both ends | 83 unit/regression tests + build/reobf package passed; source synced and six installations updated with backups. Live map, production reflection, ground resolution and networked rights still untested; 256 markers/16 armies; price M11.10 ([note](meritve/2026-11-03-M11.7b-xaero-most.md), [controls](../integrations/xaero-fleet-command/ARMY-MAP.md)) |
| Army bridge API v1: frozen static UUID methods, current server authority, immutable map markers and reflection getters (M11.7a, v2) | `RwArmies` (0); version discovery always available | reflection unit contract (+10), build and package passed; no map adapter installed by this package, live bridge and production reflection boundary still untested ([contract](api/ARMY-BRIDGE-V1.md), [note](meritve/2026-11-03-M11.7a-pogodba.md)) |

Diagnostic commands: `/rwtarget`, `/rwhitbox`, `/rwfar`, `/rwimpostor`, `/rwcollide`, `/rwdata`,
`/rwmove`, `/rwblink`, `/rwcore`. Runtime changes made by commands are not saved to the config.

### Compatibility

- File formats unchanged; extra NBT keys `Rw…`. No migration.
- Rollback to the original jar works ([M10.5](meritve/2026-10-30-M10.5-rollback.md), 58/58); the
  original drops `Rw…` keys on its next save and keeps Java scripts as text without running them.
- Same jar on server and every client; mixed original/rework pairs are not validated.

**Later fix (Q435):** a dedicated server at `RwArmies=0` no longer registers `customnpcs:army_staff`, so an
original client can join it. A world saved at 1 still starts at 0 without a question, but staves leave inventories.
An original client cannot join a dedicated server at 1.

### Moved to v2

4 h soak, Momentum flight mode,
Java API for items/blocks/quests/dialogs/factions.
