# CustomNPCs Rework 1.12.2 — user guide (v1.0 candidate)

This is the one user-facing document for server owners and modpack makers (M10.6). It covers
installation, the new settings, migration and rollback, and known limitations. Every number and
claim links to the measurement that supports it; anything not measured is said to be unproven.

## 1. What it is

A patched build of **CustomNPCs 1.12.2 (01Oct19)**. It keeps the original file formats, GUIs and
script API and adds, behind settings:

- data-loss fixes in NBT/JSON saving (always on, no setting);
- server and client performance work (on by default only where the result is proven identical or
  the owner accepted the change);
- optional NPC features: steering of NPC mounts, attack priority, hitbox modes, Hover flight,
  path continuation, Baritone navigation, formations (`/rwsquad`), far NPC rendering;
- NPC scripts in **Java** (besides JS), and an animation API/hooks for the optional mod
  `customnpcentities` 0.7.0.

## 2. Installation

- Minecraft 1.12.2, Forge 14.23.5.2847 (the tested version), Java 8.
- Replace `CustomNPCs_1.12.2-(01Oct19).jar` in `mods/` with the rework jar. Do not keep both.
- Put the **same jar on the server and on every client** where you can. Mixed pairs passed the client
  matrix with default settings: an original client on a rework server, and a rework client on an
  original server (see §6). Those tests predate the builder wand. An original client cannot join
  a dedicated server with `RwArmies=1`, `RwBuilderWand=1` or `RwSlaves=1`.
- **Back up the whole world folder and `config/` before the first start** (see §5).
- On first start, missing `Rw…` keys are added to `config/CustomNpcs.cfg` with the defaults below.
  Keys already present keep their value.
- Armies: for the snapshot set `RwArmies=1` on the server and on clients. A client with 1 on a server with
  0 gets no answer and stays connected; a client with 0 on a server with 1 was not tested.

For Xaero army commands install `xaerofleetcommand-1.12.2-v0.1.20.jar` on both client and server;
the client also needs Xaero's World Map. Enable `RwArmies` and formations on the server.
Open the **Armies** map tab, click a flag to select only that group (double click: every flag of its
army) and right-click a destination at any distance in the current
dimension (an unloaded chunk is loaded or generated for the click; water or lava moves the target to the nearest
safe ground within 8 blocks). Free for all (default), Formation/Swarm, stance and Stop use current server rights. The tab is hidden
without a compatible provider or visible positions. See [controls](../integrations/xaero-fleet-command/ARMY-MAP.md).
This adapter also includes Winter storm. Build validation passed; live map validation is pending.

## 3. Global settings (`config/CustomNpcs.cfg`)

The config file holds a full English description of every key. Short form, 0 is always the
original behaviour:

### On by default — same result, faster

| Key | Default | Side | What it does |
|---|---|---|---|
| `RwTargetPrefilter` | 2 | server | target search rejects certainly non-hostile candidates before the line-of-sight check |
| `RwPathFollowCache` | 1 | server | path following shares block evaluations between all NPCs until a block changes (3 = the way before M18) |
| `RwCrowdIndex` | 1 | server | search for entities near an entity tests the boxes of a crowded chunk section first |
| `RwEntityTable` | 1 | server | synched entity values by number, remembered attributes, no team lookup without teams, item data of mods compared without writing NBT |
| `RwBlockReads` | 1 | server | chunks just asked for stay at hand; block boxes look up the chunk once per column |
| `RwPathSearchMemo` | 1 | server | path search reuses block evaluations |
| `RwMoveBoxes` | 1 | server | skips an empty entity collision query |
| `RwDataShadow` | 1 | server | NPC data-manager reads (since M18 also health) from plain fields |
| `RwCollideSkip` | 1 | server | skips collide query without a script or listener |
| `RwBlinkRecipients` | 1 | server | eye-blink packet recipients from the player list |
| `RwLabelCache` | 1 | client | NPC name/title from a display list |

Except for `RwTargetPrefilter`, value 2 on these keys is a verify mode for tests only (double cost).

### On by default — changes behaviour or look

| Key | Default | Side | Change |
|---|---|---|---|
| `RwSmart` | 1 | both | the NPC role "Smart NPC" (see [Smart NPCs](#smart-npcs-m21-rwsmart)); no cost without such an NPC |
| `RwSlaves` | 1 | both | the NPC role "Slave", the slave whistle, slave chest and scaffold, and `/slave` (see [Slaves](#slaves-m26-rwslaves)); one item and two blocks, so match client and server; no cost without slaves |
| `RwSlavePace` | 100 | server | how fast slaves walk and work, in percent (25 to 400); live without a restart: `/rwlive pace 70` |
| `RwSlaveLoad` | 1 | server | building sites, mine and paths of a working crew stay loaded when no player is near |
| `RwPathNegCache` | 1 | server | an NPC with no path to its target waits 20 ticks before searching again (reacts up to 20 ticks later) |
| `RwHeadwearSkip` | 1 | client | 3D headwear skips fully transparent quads; single edge pixels may differ |
| `RwRenderBox` | 1 | client | culling box covers the whole model; NPCs without a hitbox are visible as far as NPCs with one |
| `RwNpcScene` | 1 | client | draws all NPCs of a frame together (models, armour, items, eyes, names) in a few calls. Unsupported cases use the original renderer; 0 = every NPC on its own |
| `RwNpcInstancing` | 1 | client | used where `RwNpcScene` is off or not available: draws the twelve main parts of an ordinary NPC model in one call. Unsupported cases use the original renderer |
| `RwLodStart` | 32 | client | beyond this many blocks, L1 omits the extra eyes, name and chat bubbles and uses flat headwear (0 disables L1) |
| `RwFarView` | 2 | both | NPCs beyond the tracker range are sent as light placeholders and drawn as impostors (no limb animation, eyes or name) |
| `RwFarRange` | 384 | server | max placeholder distance, also limited by (view distance − 1) × 16 |
| `RwImpostorStart` | 56 | client | tracked NPCs farther than this are drawn as impostors (`RwFarView=2`) |
| `RwImpostorAtlas` | 2048 | client | impostor atlas size (≈21 MB VRAM) |
| `RwFarShaders` | 0 | client | with an OptiFine shader pack, impostors are off and NPCs use their models |
| `RwCombatEntryCap` | 64 | server | keeps the newest 64 hits per NPC to bound combat history memory (0 removes the cap) |

| `RwBattle` | 1 | both | with `RwArmies=1`, members of an army fight like a medieval army (see "Battles of armies"). NPCs without an army are not touched; 0 = original fighting |
| `RwClimb` | 1 | server | NPCs climb ladders hand over hand, on paths, marches and in battle (see "Ladders and sieges"). 0 = original: they only slide up a ladder they happen to push against |
| `RwSiege` | 12 | server | with `RwArmies=1`, army NPCs whose weapon is a ladder raise siege ladders; the most one side raises at a time. 0 = none |
| `RwBattleBodies` | 1 | server | men and clone horses that fall in such a battle leave a body (`RwCorpseMax`, `RwCorpseSeconds`) |
| `RwBattleBanners` | 24 | server | one man in this many carries a banner in the colour and with the arms of his faction; 0 = none |
| `RwShields` | 1 | server | NPCs raise and use the shield in their left hand (all fights, not only armies); 0 = only for looks |
| `RwBattleArrows` | 1500 | both | arrows that stay visible in the ground for two minutes, drawn together and no entities; 0 = as in the original |
| `RwBattleModels` | 128 | client | men in a battle move their limbs up to this distance, beyond it they are impostors |
| `RwBattleDebris` | 900 | client | most pieces of armour, weapons, sparks and dust at once; 0 = none |
| `RwBattleSound` | 100 | client | loudness of battle sounds in percent; 0 = none |
| `RwBattleBlood` | 1 | client | small dark red drops where a blade cuts; 0 = none |
| `RwArmorModels` | 1 | client | NPCs share one model per Epic Knights helmet; that mod builds a new one for every NPC in every frame. 0 = original |

Existing `CustomNpcs.cfg` values override these defaults. To apply the new defaults in an
existing installation, set `RwNpcScene=1`, `RwNpcInstancing=1` and `RwLodStart=32` on the client and
`RwCombatEntryCap=64` on the server, then restart the affected game instances.

### Off by default — opt-in features

| Key | Default | What 1 does |
|---|---|---|
| `RwSkinPipeline` | 0 | client-only bounded HTTP/HTTPS NPC URL skins: four workers, timeout/retry and image-size limits, at most two GPU uploads per frame. Restart the client when changing modes; existing texture objects retain their loader. Also keeps a disk cache in `customnpcs/cache/url-skins/v1` (see `RwSkinDiskCacheMiB`) |
| `RwSkinProfileCache` | 0 | client-only: NPCs with skin type Player cache profile textures by id, name and textures payload; a changed profile shows its new skin at once and a profile without a skin is retried at most 15 s later even while in view. Skin images still use the vanilla downloader |
| `RwSkinDiskCacheMiB` | 256 | only with `RwSkinPipeline=1`: disk limit for cached URL skins (least recently used are removed first); 0 = no disk cache |
| `RwMountSteering` | 0 | NPC mount with NPC rider steers itself (2 = always) |
| `RwAttackPriority` | 0 | melee attack starts before finishing a wander/move path |
| `RwHitbox` | 0 | honours per-NPC `RwHitboxMode`; also `RwHitboxShieldWeight` (200), `RwHitboxShieldItems` |
| `RwPathResume` | 0 | walking/flying NPCs continue partial paths to goals beyond the navigation range |
| `RwFlyLineOfSight` | 0 | flying NPCs follow paths around corners instead of flying at walls |
| `RwNavBackend` | 0 | permits NPCs with per-NPC `RwNavBackend=1` to use Baritone (needs the `npcbaritone` library) |
| `RwAnimHooks` | 0 | `animationStart/animationEvent/animationEnd` script hooks for every action step (needs `customnpcentities`; read at startup); 2 = also walk/idle/death (`event.source`); >=1 also enables `blendTo` and `/npcanim` (set on server and clients) |
| `RwAnimCore` | 0 | built-in animation core: NPCs with `RwRig` drawn as models with bones, clips, data attacks, `/rwrig` (server and clients; see "Animated NPCs") |
| `RwReadableClones` | 1 | writes readable clone JSON at 1, legacy at 0, on the side storing the clone. Both formats can be read at either value. Independent of `RwAnimCore` |
| `RwArmies` | 0 | armies: `/rwarmy`, `ArmyApi` and the channel `rwarmy`, register and move orders saved in `data/rwarmies.dat` (read at startup; 0 keeps `RwArmy` names on NPCs); also `RwArmyClusterRadius` (48, 1–512), `RwArmyClusterMin` (8, 1–1024), `RwArmyCompany` (8, 1–24; only 8 tested in-world), `RwArmyMaxMarches` (2, 0–16: armies with an active move that hold travelling chunk tickets; 0 = no tickets) |
| `RwLinkedOwnFields` | 0 | Linked NPCs: each member keeps its own home, orientation, moving path and place on that path when group data is applied; 0 = original (see §6). Does not repair values already overwritten |
| `RwLinkedGroups` | 0 | Linked NPCs: per-group transfer categories (scripts off by default), undo of the last change, `/rwlinked`, the boxes in *Global → Linked NPCs* and multiple selection in the wand list (read at startup); 0 = original (see §6) |
| `RwLinkedBudget` | 50 | with `RwLinkedGroups=1`: group transfers per server tick; a member over the budget waits 20 ticks. Transfers when a chunk loads are not limited. 0 = no limit |
| `RwSmartClaude` | 0 | smart NPCs speak through the Claude program logged in on the computer of the server: 1 = those with the switch in the editor, 2 = all; what players say to them is sent to Anthropic (see [Smart NPCs](#smart-npcs-m21-rwsmart)) |
| `RwQuietDistance` | 64 | server: no player so near = citizens chosen with `/rwquiet` compute more rarely; 0 = never |
| `RwSmartGrief` | 0 | smart NPCs may also break what looks built by people |
| `RwJavaClasspath` | empty | enables Java scripts (see §4); `auto` = classpath built from the running server |

### Per-NPC settings (saved in the NPC)

A new NPC (since 12. 11. 2026) has no extra eye layer (the eyes of its skin) and does not respawn
(Stats -> Respawn: No); saved and cloned NPCs keep their own values.

| NBT key | Where to set | Values |
|---|---|---|
| `RwHitboxMode` | NPC GUI (hitbox) | 0 vanilla, 1 solid, 2 smart; needs `RwHitbox=1` |
| `RwNavBackend` | AI → Movement → Backend | 0 vanilla, 1 Baritone; needs the global permission |
| `RwRig` | `/rwrig set/apply`, `RigApi`, clone JSON | compound: `Model`, `Texture`, `Scale`, `Clips`, `Idle`/`Walk`/`Hurt`/`Death`; drawn and played with `RwAnimCore=1`, kept with 0 |
| `RwArmy` | AI → Army..., command staff, `/rwarmy assign`, `ArmyApi.assign` | army name (string); none = no key; needs `RwArmies=1` to change |
| `RwFlightMode` | AI → Movement, first row (`Fly: Orig` / `Fly: Hover`), visible when Navigation = Flying | 0 original, 1 Hover (holds position, stops without sliding); saved Momentum (2) is shown disabled |

Choose Flying in Navigation to show the flight button, select Original or Hover, then close
Movement and the AI editor to save. Switching back to Ground hides the button but preserves
the stored flight mode; Hover applies only while flying. A new NPC defaults to Original.

### Commands (op)

`/rwdiag` (measurements, off by default), `/rwmount`, `/rwattack`, `/rwtarget`, `/rwpath`,
`/rwnav`, `/rwhitbox`, `/rwsquad` (formations), `/rwfar`, `/rwimpostor`, and diagnostics
`/rwcollide`, `/rwdata`, `/rwmove`, `/rwblink`, `/rwfast`, `/rwcore`. Runtime changes made by a command
are not written to the config.

`/rwquiet faction <id> on|off`, `/rwquiet npc <selector> on|off` (M23.2): chosen citizens compute only every fifth tick while no player is within
`RwQuietDistance` (64) blocks and nobody fights near; a blow wakes them at once, a player within five ticks. Of a faction only those who do not attack other factions.
Smart NPCs, soldiers of armies, followers, riders and NPCs with scripts, timers or scenes never slow down, nor does anybody who walks. `/rwquiet` alone tells how many are slow now.

`/smart` gives orders to smart NPCs (see [Smart NPCs](#smart-npcs-m21-rwsmart)).

With `RwAnimHooks>=1`: `/npcanim reload [entityId]` loads animations from
`config/customnpcs/animations/<entityId>.animation.json` (no file = the clips from the mod jar) and
`/npcanim status` shows the current revision. Every player online must accept the files first;
otherwise nothing changes. Running actions and `Animators` queues of the changed NPCs are stopped.
The reload lasts until the server stops.

With `RwLinkedGroups=1`: `/rwlinked list`, `/rwlinked info <group>`, `/rwlinked undo <group>` and
`/rwlinked categories <group> default|none|all|<names>|+name|-name ...`, with the names `appearance`, `name`, `stats`,
`ai`, `inventory`, `advanced`, `scripts`, `transform`. `undo` swaps the group with `<group>.json_prev`, so a second
`undo` brings the change back. In the NPC menu, *Global → Linked NPCs* has the same boxes, **Apply** and **Undo last change**
(server and client both need the switch; a box changes nothing until you press Apply).

With the switch on both sides, right-click the NPC wand in the air to open its list. Click a row to select it,
Ctrl-click to add or remove a row, and Shift-click to select a range. Type in the top field to filter by name;
rows hidden by the filter leave the selection. **Same name** selects matching visible NPCs within the radius of
the player (default 32 blocks, 0 = any distance); the primary row itself stays selected even outside that radius.
The last selected row is primary: **Edit** and **Tp to** use it. **Copy from** copies selected categories from it
to the other selected NPCs once, without making a link, and keeps each target's home, orientation and path.
**Link to group** uses an existing group and its categories. **Delete** (after confirmation) and **Reset** act on
the selection. Rows show the group and its loaded member count. **Reset All** and **Freeze NPCs** keep their original scope.
The server checks operator level 2, the wand in the main hand and the original action permission on every batch;
copying scripts also requires the scripter permission. Without the switch or batch rights, the list stays original.

With the switch on both sides, the mob cloner (*Clones* and *Server* tabs) has a **Linked: Yes/No** button
(`Clone = group`): with Yes, **Spawn** places the clone linked to the group named after the clone. A new group starts
from the clone; an existing group is used as it is and is not overwritten. **MobSpawner** is disabled while Yes is set.
The server checks operator level 2, the Linked NPCs and mob spawner permissions, the cloner in hand, a safe group name
and a nearby loaded target before placing. After you close the menu of a linked NPC whose group changed, chat reports
how many loaded members were updated and how many are pending; unloaded members update when their chunk loads
(their number is not known).

With `RwArmies=1`: `/rwarmy create <army> [player|uuid:<uuid>|faction:<id>]` (from the console the
owner is required), `assign <army> <npc name|selector> [range]` (name: loaded NPCs within 100 blocks,
at most 220), `unassign <npc name|selector> [range]`, `list`, `info <army>`, `remove <army>`. Army names
are 1–32 letters, digits, `_` or `-` and ignore case. Scripts: `Java.type("noppes.npcs.rework.army.ArmyApi")`
with `create`, `remove`, `assign`, `unassign`, `armyOf`, `list`, `exists`, `owner`, `members`, `canView`,
`canCommand`, `visibleArmies`, `grant`, `revoke`, `move`, `stop`, `status`. Scripts act with operator rights.

Army permissions: an op creates armies. The owner (own armies) or an op (all armies) gives a player a right:
`/rwarmy grant <player> view|command <army|all>`, `/rwarmy revoke <player> view|command|all [army|all]`,
`/rwarmy grants [player]`, `/rwarmy players [prefix]` (online and already seen players). `command` includes
`view` and allows `assign`, `unassign`, `move` and `stop`. `all` also covers later armies: the owner's own, or every army
when an op grants it. Only the owner or an op removes an army. Rights are checked on every command, so a
revoke or deop applies to the next one. An army you may not see answers as `unknown army`.

`/rwarmy clusters [army]` shows the clusters of the armies you may see: members within
`RwArmyClusterRadius` blocks horizontally form one cluster. The largest is the main one, a smaller one with at least
`RwArmyClusterMin` members is a group, the rest are stragglers. An army with no loaded members stays listed with
its last known position.

`/rwarmy move <army> <x> <y> <z> [legion|column|ring|swarm|freeforall[:shape]] [speed] [passive|engage]` moves loaded ground members in
the sender's dimension (relative `~` coordinates work; speed 3, range 0.5–6).
**Nobody waits and nobody walks in a file** (since 24. 12. 2026, M11.12): every shape walks as described below
and takes its shape (legion, column, ring; swarm = legion) only at the goal. Members that join the order after
the formation has begun to stand get new rows behind it (a ring: an outer ring); those already standing do
not move. An order saved earlier with companies resumes this way.
The move resumes after a restart when members load. `/rwarmy moveflag <army> <flagX> <flagZ> <x> <y> <z> [shape] [speed] [passive|engage]` moves only the cluster
(map flag) nearest flagX/flagZ (default shape `freeforall`): when it is not the whole army its members are split off
into a new army `<army>-2` (then `-3`, ...) with the same owner and selected grants, and only that army moves; the
rest keeps its order. The map does the same when you select single flags. `/rwarmy stop <army>` cancels it;
`/rwarmy status <army>` needs `view` and reports WAITING/JOINING/MOVING/ARRIVED/BLOCKED/CANCELLED.
`/rwarmy route <army> <x> <y> <z> <yaw|auto> <front|0> [append] [shape] [speed] [passive|engage]` also sets the
direction the formation faces at the goal and the width of its front in blocks (0 = automatic); with `append` it adds the
point behind the present march (up to 16), and the army walks through the points without stopping. A new move turns an army that is on the march without stopping it. BLOCKED means that nobody could get
there; issue a new move to retry. Formations must be enabled
(do not set `-Drwformation=off`). Scripts: `ArmyApi.move(army, dimension, x, y, z, shape, speed)`
returns a boolean, as does `stop(army)`; `status(army)` returns text.

How an army walks (M11.12): the server works out once, for the whole army, how far every place around it is from the goal,
and keeps extending that as terrain loads. Every member reads its own way from it:

- on open ground each member walks its own straight line to its own place in the formation, so the army keeps its width
  and turns into the formation on the way, without crossing;
- where the ground does not allow that, members spread over several ways side by side (around a hill on both sides, through
  a forest between different trees, over the whole width of a gap) and return to their own line behind it;
- members steer around each other instead of pushing, slow down at tight corners and edges, and the last ones hurry a
  little. All walk at the ordered speed whatever their own walking speed is; speed 1 is a walking player, 3 a fast run;
- who falls into a pit climbs out, who is locked in is counted as blocked and does not keep the army on the march;
- there is no distance limit; the army loads its own chunks (`RwArmyMaxMarches`) and goes on after a restart;
- riders walk with their horses, which need wider passages.

With `engage` the march is an attack move: members go for enemies within 22 blocks, spread over them instead of all
taking the nearest, and march on when it is over. Who cannot get to his enemy (a cliff or a wall in between) leaves him
after 4 seconds and marches on. With `passive` they ignore enemies until they arrive. The army is ARRIVED when every
loaded member stands in its place or is blocked; `status` shows arrived/moving/blocked/fighting counts. A member that
joins or leaves does not restart the others. `freeforall[:column|ring]` is the same as the plain shape.

`passive` rejects attack and revenge targets during an active march or join. `engage` lets a member
fight, then go on to its place; the army has not arrived while somebody fights.
Omitting the stance keeps the previous stance (initially `engage`). `/rwarmy stance <army> passive|engage`
changes it for an existing order and rebuilds active companies. Both `move` and `stance` need current
`command` rights. Passive ends at arrival, BLOCKED or stop; it does not change factions or invulnerability.
Mode and stance survive restart. Scripts can add `stance` after `speed` in `ArmyApi.move(...)`, or call
`ArmyApi.engagement(army, stance)`; these trusted script calls act with operator rights.

### Battles of armies (M19, `RwBattle`)

Put NPCs into an army (`RwArmy`, see the army commands above) and give their factions a reason to fight.
As soon as members of an army meet an enemy, the battle takes over how they move and strike. Their own
strength, attack delay, range, armour, health, sounds and scripts stay as you set them in the NPC.

What a man does follows from what he holds:

| In his hands | How he fights |
|---|---|
| sword, or sword and shield | cuts and thrusts, wards off blows, strikes with the shield, kicks |
| axe, hammer, mace, club | slow heavy blows that throw men to the ground |
| spear, halberd, lance, trident | thrusts from farther away |
| **pike** | stands in a block, see below |
| bow (a projectile is set) | volleys over the heads of the others, steps back when somebody comes near |
| any of them on a horse | gallops through, throws men on foot down, comes again, hunts archers |

- The front fights man against man, those behind keep their distance and step into gaps, flanks go round.
  Everybody has his own pace, walks before he runs, and gets tired.
- **Pikemen:** any weapon with `pike` or `sarissa` in its item id or its display name (an iron sword renamed
  to "Pike" works too). Eight or more of one army near each other form a block of two to four ranks, carry
  their pikes upright, level them when an enemy comes within 13 blocks and push forward. Swords stop before the points
  or go round, horses shy. The mod draws the pike itself, 5 blocks long. A block with fewer than five men breaks up.
- **You choose who is what (M34).** NPC wand → **AI** → **Army...** (where the army is set) → **Class**: Automatic (by his weapon, as before),
  Swordsman, Shield bearer, Two-handed, Spearman, Pikeman, Archer, Standard bearer, Ladder bearer. The class says only how he fights; what he
  holds and wears is never changed. An archer still needs a projectile, and a class is saved with the NPC and his clone.
  Men left on Automatic may still carry a banner or a ladder now and then; a man with a chosen class does only that.
- For many at once: `/rwarmy class <army>` counts them, `/rwarmy class <army> pikeman 24` makes 24 of the automatic ones pikemen, `... all` everybody.
  In the General Staff choose men and press `K`: left click a class = all chosen, right click = ten more of the automatic ones.
- Spearmen in the `jakavas` army carry `magistuarmory:steel_pike` upright at rest and on the march.
  They keep their shields and lower the spear within two blocks of melee reach. They raise it again
  when their target is gone or more than 3.5 blocks beyond reach.
- **Pikes of every army:** plain, frost, iron, wooden, royal, black, bronze, bone, hooked. The army picks its own by a word in its name, else in the
  name, title or faction of the man (Elza, winter, frost: frost; William, Wallcity: iron; Sani, peasant: wooden; king: royal; Norman, black: black).
  Any other for one man in the same screen, for an army with `/rwarmy class <army> pikeman all rwpike:iron`; there also every long
  weapon of your mods as a pike.
- Left as they are: NPCs with *Enemy response* other than *Fight*, flying and swimming ones, companions, men on a passive march,
  and men who carry out an order of the command staff.
- Men of an army fight by the weapon in hand: swords cut from all sides, axes hew and break shields sooner, clubs and maces crush, spears and
  rapiers thrust. A clip says which it is for with `with` (`sword axe blunt point`; none = all). NPCs outside an army fight as before.
- Victory is quiet: a low horn and a soft cheer, at most once in two minutes.
- The moves are data: `assets/rwbattle/moves.animation.json`. Your own go into
  `customnpcs/battle/moves.animation.json`; `/rwbattle reload` reads them again.
- `/rwbattle` shows the running battles: how many men do what, time per tick, and how close they stand.

### Ladders and sieges (M20, `RwClimb`, `RwSiege`)

**Every NPC climbs ladders** (`RwClimb`, on by default): hand over hand, weapon and shield on his back, one behind the other with
room between them. It works on paths, when he follows you, chases an enemy, marches with an army or fights in a battle; up and down,
from the side, through a wooden trapdoor, which he opens and which falls shut behind the last one. Vines are left alone.

**Ladder units.** Give an army NPC a ladder as his weapon (the ladder block, or any item renamed so that its name contains
"Ladder", "Lestev" or "Lojtra"). He carries a siege ladder on his shoulder. When a wall lies between his army and its goal or its
enemies, or the way round is long:

- the army picks places along the wall by itself: walls 3 to 12 blocks high, at gaps between the merlons, at least 4 blocks apart;
- the bearers run there and raise their ladders in two seconds, then draw a sword and fight;
- everybody else climbs, spread over all ladders; those who find no room wait at the foot, out of the way;
- if a bearer falls, the next man picks his ladder up;
- the defenders gather where a ladder leans against their wall, strike climbers off it and push it over now and then (the more men on it, the harder; at most a quarter of an army's ladders lie at a time). It lies on
  the ground for a few seconds and is raised again. Players can climb the ladders too. After a minute without use they are gone.

`RwSiege` is the largest number of ladders one side raises at the same time (12; 0 = no siege ladders). `/rwbattle` shows them.

**Battles on hard ground.** The line to the enemy is rarely open in a forest, a village or a castle. Each side then shares one
map of distances to its enemies: men go round trees and houses, through gates (they open wooden doors), over bridges, up stairs and
ladders. Between walls they stand closer; a block of pikes gets narrower and deeper at a bridge and breaks up in a forest; riders
go only where a horse fits. An army that was not sent anywhere (no order, or `passive`) keeps its wall and does not climb down to the enemy.
A heavy blow at the edge of a wall throws a man down.

### Smart NPCs (M21, `RwSmart`)

A new role in the NPC editor, **Advanced → role "Smart NPC"**: an NPC that plays the game like a player. He digs, crafts, smelts, eats,
fights, builds, sleeps out the night in a hole and speaks; he has 36 slots, hunger, armour that wears out and a character of his own
(brave, careful, joker, greedy, stern, sneaky). He never gets anything for nothing: every sword has been a stone and a tree before.
**Needs the mod NPC Baritone on the server** (his legs); without it he stands and says so.

Give him a goal in the editor (**Edit** next to the role: goal, character, friends, his own company, fighting skill, START), with a command
or in words. Friends who start together are a team with one goal, one chest and one memory.

| Goal | Command | What they do |
|---|---|---|
| live | `/smart <team> free` | look after themselves |
| beat Minecraft | `/smart <team> beat` | tools, iron, bows, portal, fortress, blazes, pearls, stronghold, dragon |
| assassinate | `/smart <team> kill <player or NPC>` | arm themselves, dig a hideout, watch the target in turns, learn his habits, wait for a chance (alone, hurt, asleep, badly armed) and strike together; then they get away |
| raid | `/smart <team> raid <name or x y z> [men]` | recruit free NPCs in the neighbourhood, gather, march and attack from more than one side |
| settle | `/smart <team> settle` | a base with chest, table and furnace |
| gather | `/smart <team> gather diamond 5` | get it by whatever way there is and bring it |
| fight, follow, guard, go, recruit, stop | `/smart <team> fight <name>` … | as it says |

`/smart new <team> [count]` puts a team in the world; `/smart make <team>` turns the NPC you look at into one; `/smart info <team>` tells what each
of them does and why; `/smart list`, `give`, `tp`, `remove`. Orders need operator rights or the player who gave the team its goal.

**Companies.** Every smart NPC can have his own men: "own company" in the editor, `/smart <team> company <n>`, or say to him "recruit 6". He goes to
ordinary NPCs without a role, job, owner or army, talks them into it (one in eight refuses), arms them with what he can spare, and they follow him,
keep formation and fight whoever he fights. `company hold | follow | attack <name> | dismiss`. Companies survive a restart. They are separate from the armies
of the Command Staff.

**A general.** `/smart <team> general [name]`, "Klemen, you are the general" ("ti si general") or the button "General" in the editor. From then on `/smart <team> raid <name or x y z> [men]`
is a planned battle: he gathers everybody, leads them to a camp before the enemy, counts the defenders and looks at the ground, puts the foot in front, the cavalry on the flank,
the assassins behind and himself with two guards on a hill, waits until all are in place and lets the horn sound. If it goes badly he calls them back to the camp and tries from
another side, three times at most; if he falls, his deputy leads on. `general army <army>` puts an army of `/rwarmy` or the Command Staff under him, so that he need not recruit;
`general now` ("zdaj") gives the signal at once, `general retreat` ("umik") calls everybody to the camp until you say "now", `general off` ends it. `/smart info <team>` shows phase and units.
[How it works and limits](meritve/2026-12-25-M22.2-general.md).

**Ships.** With MovingWorld and Davinci's Vessels a general crosses the sea. If the only way to the target means swimming more than 40 blocks he takes the ships by himself;
`general ships on` ("z ladjami") always, `off` never, `auto` as before. He uses up to six ships with a helm within 160 blocks that are free or whose captain is an ally
(a pirate's or an enemy's ship he does not touch). A good swimmer brings a ship lying offshore to the beach; everybody gets a place on deck, the horses too; the ships sail one beside the other,
run up a beach near the target, all go over the side and the battle begins at once. The empty ships wait there; `general home` ("domov") brings the survivors and the horses back.
Without a ship he says so and looks again every minute. [How it works and limits](meritve/2026-12-26-M22.3-ladje.md).

**Cavalry.** `/smart <team> cavalry [on|off]` or the button "Horse" in the editor: each gets a horse of his own with saddle and armour by his skill. Without
the order a smart NPC who has a saddle catches and tames a wild horse himself. He whistles for it when the way is longer than 40 blocks or a fight begins, rides over
hills and through woods and rivers, and gets off before a house or a cave. In a fight he charges past the foe's shoulder, strikes at a gallop (a critical blow, and
the horse throws men on foot aside), rides out and turns; with a bow he circles and shoots from the saddle. A horse dies with its rider; one without a rider lives on.

**On ships** (Davinci's Vessels / MovingWorld). They stand firm on a sailing deck, walk over it, up its ladders and steps, fight on it, wait until she
is at rest when their goal is ashore and then go over the side. Who dies on board comes back on board.

**Fighting.** By the numbers of a player: sprint, sprint jump, blow out of the run, falling critical blows, strafing, stepping out of reach while the arm recovers, shield,
bow with lead and arc. Skill 1–3 changes his timing. He runs from a hissing creeper, builds a wall of blocks against archers and burrows when he is losing.

**Speech.** Say something to the one in front of you or use his name: "Klemen, follow me", "ubij Zombie", "naberi diamond 5", "četa, napadi Jaka". With
`RwSmartClaude` you can talk freely and he answers in character, and the team talks its plan over.

| Key | Default | Meaning |
|---|---|---|
| `RwSmart` | 1 | the role; 0 = they stand still |
| `RwSmartMax` | 24 | most smart NPCs with a task whose land stays loaded without a player, and most in one `/smart new` |
| `threads`, `queueLimit` in `npcbaritone.cfg` | 2, 64 | path searches on other cores; with more than about 50 smart NPCs use 8 and 256 (6 cores), or part of them stand still when all get an order at once ([measured](meritve/2026-12-26-M23-spopad-kraljestev.md)) |
| `RwSmartGrief` | 0 | 0 = they break only natural blocks and their own; 1 = anything |
| `RwSmartClaude` | 0 | 1 = NPCs with "talk with Claude" in the editor, 2 = all of them, speak through the Claude program on the computer of the server |
| `RwSmartClaudeCommand`, `…Talk`, `…Plan`, `…PerHour` | `claude`, Haiku, Sonnet, 60 | program, models for talk and council, most calls in an hour |
| `RwSmartLanguage` | `sl` | `sl` or `en` for what they say |

With `RwSmartClaude` above 0 the words a player says **to a smart NPC**, that player's name and a short description of the scene are sent to Anthropic under the account
the program is logged in with, and count against its limits. Tell your players. Claude gets no tools and no files; its answer can only be a sentence and one of the
goals above, and only for players who may give orders.

### Grappling hook (M22.4)

A weapon of the bundled **Varied Commodities** (creative tab Weapons, `customnpcs:grappling_hook`), for players and smart NPCs. Recipe: iron ingots in the two
upper corners, a tripwire hook in the middle, three strings below. 384 throws, mended with iron. A dedicated server has it only together with Varied Commodities.

| Hand | What it does |
|---|---|
| right click | throws the claw, up to 48 blocks; marks round the crosshair show that it will reach and hold |
| hold right click | reels in: up the wall and over the edge by itself |
| let go | swings; the rope bends round corners |
| sneak | lets rope out: abseil |
| jump | lets go and keeps the speed |
| hit an enemy | pulls him over, off his horse too (2 damage, slowed for a moment); a shield turned to you throws the claw off |
| sneak and hit, or hit something heavy (golem, boss) | takes you to him |
| hit an item | brings it |

There is no fall damage while the rope carries you; after you let go there is. The claw does not go through walls and lets go when its block is broken.

**Smart NPCs** use it by themselves when they have one (`/smart <team> give customnpcs:grappling_hook`; assassins make their own if they can): up a wall, a tower or
over a gap, over a wall into a yard and down the rope on the other side, off a roof, to stop a fall, and to pull a foe over who shoots, flees or stands above them.
[Checks and limits](meritve/2026-12-25-M22.4-kavelj.md).

What is not like a player: they know roughly where the nearest fortress and stronghold are and the direction of their target; they notice ore six blocks away in the rock;
where no player is near they bring their own monsters and blaze spawner to life; more endermen come to those who look for pearls; a team member who dies comes back after ten seconds
at the base (his things stay where he fell, unless `keepInventory`); who is stuck in one place for minutes is lifted to the surface.
A member lost in a crash of the server comes back after a minute as he was at the last save.

### Guns (M24)

Part of the bundled **Varied Commodities** (creative tab "Varied Commodities: Guns"); a dedicated server has them only together with it. All have recipes (see JEI).

- **Twenty modern guns:** Glock 17, Desert Eagle, R8; MP5, P90, Vector; AK-47, M4A1, SCAR-H, AUG; Remington 870, SPAS-12, AA-12; M249, M134; Dragunov, AWP, Barrett; RPG-7, MGL.
- **Nine of the Pixel Gun mod**, with their own look: Prototype, Laser Cannon, Anti-Hero Rifle, Freeze Ray Rifle, Predator, Automatic Peacemaker, Laser Minigun, Dragon Breath,
  Head Hunter Rifle. Once the old `PixelGun` JAR is taken out of `mods`, its items turn into these.
- **Damage:** fast guns 2 to 7, sniper rifles 13 to 25, rockets and grenades 50 in the middle; less far away, more in the head. Explosions break no blocks.
- **Lasers as in Pixel Gun:** the beams of the Prototype, the Anti-Hero Rifle and the Laser Minigun go through all blocks within range (65 % damage behind the first one, no block breaks),
  hang in the air for half a second and are then gone at once. The three miniguns are carried at the hip, by players and by NPCs.
- **Enchantment High Caliber I to V** (`customnpcs:high_caliber`): 15 % more damage a level.

| Key | What it does |
|---|---|
| left click | fires; hold it for an automatic gun |
| right click | aims, a sniper rifle through its scope |
| R | reloads (can be changed in the controls) |

Ammunition is bullets, shells, rockets, grenades and energy cells; in creative mode none is needed. **NPCs:** put a gun in the right hand of an NPC, he then shoots with it
by the ranged strength, accuracy, range and delays of his own stats, and needs no ammunition. [Checks and limits](meritve/2026-12-26-M24-orozje.md), [miniguns and lasers](meritve/m38-miniguni-in-laserji-2026-12-28.md).

### Staffs (M41, M44)

The staffs of the bundled **Varied Commodities**. Each of the ten has **six spells**, from the first everybody can to the one of a master. Hold the right button until the staff is ready, then let go
(Five Blades and Prism work while you hold). The **elemental staffs** (16 colours) are plain: no magic, whichever mod gave it to them.

| Key (staff in hand) | What it does |
|---|---|
| ← / → | the spell before / the next one |
| sneak + mouse wheel | the same |
| ↑ | opens the book of the staff: every spell, what it does, what it costs, from which level |

All three can be changed in the controls.

| Staff | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|
| **Wooden** | **Splinters.** Three thorns, one after the other. | **Briar Path.** Roots race along the ground and hold whom they reach. Crops beside them grow. | **Hornets' Nest.** A swarm finds your enemies by itself and leaves its poison in them. | **Mother Blossom.** A great flower heals you and yours. Its pollen makes enemies slow and weak. | **Oaken Fist.** A fist of oak breaks out of the ground and throws whoever stands there. | **World Tree.** An ancient tree rises. It binds every enemy beneath it and heals those in its shade. |
| **Stone** | **Skipping Stone.** Jumps over the ground from one to the next. | **Stone Fangs.** A row of teeth grows out of the ground. | **Uprooted Earth.** Tears a boulder out of the ground you stand on and hurls it. | **Bastion.** A wall stops enemies and arrows, then falls on those who stand before it. | **Fault Line.** The earth opens under your enemies, and closes again. | **Falling Mountain.** What was torn out of the ground long ago comes back. |
| **Bronze** | **Spark.** Short, quick, never misses. | **Thunderclap.** Throws back everyone around you, arrows as well. | **Forked Lightning.** Leaps from enemy to enemy, farther when they are wet. | **Storm Rod.** A bronze rod that strikes at whoever comes near, for ten seconds. | **Stormstride.** For a moment you are the lightning and go through everyone in your way. | **Thunderhead.** A storm of your own hangs over the field and looks for your enemies. |
| **Iron** | **Returning Blade.** Cuts on its way out and on its way back. | **Lodestone.** Pulls enemies together, and brings you what lies around. | **Five Blades.** Hold to forge up to five blades. While they wait each one stops an arrow. | **Shackles.** Chains hold up to six enemies and tear them together. | **Wheel of Swords.** Ten swords circle you. Nothing comes through, no arrow and no enemy. | **Sword of the Giant.** Somebody up there has dropped his sword. |
| **Golden** | **Sunburst.** Hot light right before you. The undead fear it. | **Halo.** Fire does not harm you, wounds close, and who strikes you burns. | **Little Sun.** A sun rises where you look and burns enemies beneath it, the undead most of all. | **Touch of Midas.** Turns enemies into gold. Gold does not bend, it breaks. | **Phoenix.** A bird of fire flies where you look and comes back to heal you. | **High Noon.** A pillar of sunlight follows your eyes. |
| **Diamond** | **Shard.** Goes through three of them. | **Facets.** Four diamonds circle you. Each takes one blow for you. | **Prism.** Hold for a ray that breaks into colours in the one it strikes. | **Crystal Garden.** Crystals break out of the ground and cut whoever walks among them. | **Starlight Lattice.** Five crystals and the light between them. Nobody gets out. | **The Brilliant.** The greatest of all diamonds. It breaks into splinters that know the way. |
| **Emerald** | **Lucky Coin.** Springs from one to the next. Sometimes you are lucky. | **Mirror Step.** Step up to 14 blocks. The image you leave behind breaks into splinters. | **Fair Trade.** You change places with an enemy. His friends do not notice at once. | **Jade Whirlwind.** Goes where you look and takes everyone along, up and round. | **Mirror Troupe.** Four images fight at your side. Your enemies do not know who you are. | **Jade Dragon.** It comes through the gate, bites whom it finds, and goes home. |
| **Frost** | **Icicles.** Five at once. The nearer the better. | **Winter Road.** Ice grows under your feet, over water too. You are fast, your enemies slip. | **Winter Bloom.** A lance of ice that blossoms where it strikes. Freezes enemies, and water to walk on. | **Avalanche.** Snow rolls over them and takes them along. | **Crown of Winter.** Ice closes round them from all sides. | **Absolute Zero.** Everything stands still. Then it breaks. |
| **Mithril** | **Silver Arrow.** Flies far and straight, and marks whom it hits. Stronger at night. | **Starlit Veil.** Nobody sees you until you strike. That first blow is half as strong again. | **Ithildin.** Moon letters that stop arrows and heal friends. Under the night sky they last longer. | **Starfall.** Fifteen stars, and they know where to. | **White Stag.** It runs through your enemies and heals the friends it meets. | **Fall of the Moon.** She comes so near that they rise to her, and lets them go. |
| **Demonic** | **Hex Skull.** Slow, but it follows. Its bite withers. | **Grasping Hands.** The dead below hold on to the living. | **Reaping.** A scythe of shadow goes through everyone. The souls it frees come to heal you. | **Soul Leash.** Binds up to four of them to you and drinks their life. | **The Maw.** A mouth opens under them, and shuts. The weak do not come out again. | **The Horned One.** He stands behind you and strikes where you look. |

- **Heart of Wizard.** In survival a staff sleeps until you have eaten one: 4 Mana (item of Varied Commodities), 2 diamonds, an ender eye, blaze powder and a golden apple. From then on it beats on your figure in the inventory; point at it to see
  level, mana and experience, click it for the book, and there **Take out the heart** gives it back as an item. Level and experience stay in the heart, also when you die or give it to somebody else.
- **Levels 1 to 7.** A spell of place 1 needs level 1, of place 6 level 6. Every spell cast teaches as much as it costs in mana, and once more when it strikes an enemy. To the next level: 120, 400, 1200, 3000, 7000, 15,000. Level 7, Archmage, strikes 15 % harder.
- **Mana** exists only with a heart. Spells cost 5, 12, 22, 36, 60 and 100 by their place; the most you hold grows with the level from 60 to 300, and it comes back by itself, 2 to 9 a second. Mana, the item, gives 40 at once with a right click. The enchantment Infinite halves the cost, Damage gives 20 % more a level.
- **Creative mode** needs no heart: all six spells, no mana, short rests.
- **Elixir of Wizardry** (creative tab only, no recipe): drink it and your heart is one level higher.
- **Who is spared:** you, your pets and horses, your team, your followers, your armies, friendly factions, and players you may not hurt. Aim straight at one of them and he is hit all the same, except NPCs of a faction friendly to you, whom no player can wound. No spell breaks blocks; the ice on water melts again.
- **Advantura Magic** (`advanturamagic`) gave the elemental staffs spells of its own. It may stay in `mods`, but does nothing any more; the setting is in this mod, its file is not changed.
- An NPC may hold a staff, but does not cast with it. [Checks and limits](meritve/m44-uroki-in-srce-2026-12-28.md), [the first ten](meritve/m41-carobne-palice-2026-12-28.md).

### Army Command Staff (M11.8a)

Set `RwArmies=1` on both sides. A dedicated server has the staff only with `RwArmies=1`, and an original
client cannot join such a server. Get `customnpcs:army_staff` from Creative Tools or
`/give <player> customnpcs:army_staff` (no recipe). Hold it in the main hand and right-click
an NPC to edit its army, or air/ground to open the army list. An op holding the NPC wand
can also use **Global → Armies → Create army** to register a new army, then **AI → Army...**
to select it from the list or enter its name and click **Set NPC army**. The operator who creates
the army owns it. An empty selection clears membership. The create command also accepts another
player or faction as owner.

**Nearby (256)** lists loaded clusters within 256 horizontal blocks in your dimension;
**All armies** includes visible empty/unloaded armies and their last position. Counts are
loaded members only. Select an army, choose legion/column/ring/swarm/freeforall and passive/engage,
then **Aim / right-click**: look at safe ground and right-click again. Sneak + right-click
cancels aiming. The server checks the ray through loaded chunks, up to 256 blocks; a miss
keeps the previous order. **Stop** cancels; **Return here** uses your current position.
Staff moves use speed 1. **Assign within 16** asks for confirmation and assigns loaded NPCs
in a 16-block sphere (up to 256; more changes nothing). Existing assignment permissions apply
to each NPC; an unassigned NPC still needs an op or script. Every action checks current rights.
With `RwArmies=0` the staff is inactive on a client and in single player. A dedicated server at 0 does not
have the item at all: a world saved at 1 starts without a question, but staves are dropped from inventories
and do not come back when you return to 1.

**Permissions (M11.8b):** owners and ops can choose an online or cached player (four per
page); enter a name prefix and use **Find players** to narrow the list (up to 50 matches).
Choose **Select armies** and check armies, or type one army name. **View/Command: selected**
adds that right; **all** includes future armies in your owner/op scope; **none** clears
that right in your scope. Command includes view. **Revoke army** removes explicit rights
for the checked/typed armies; an all-armies grant or another grantor's rights may remain.
**Show grants** shows server records; scroll the reply with the mouse wheel. Checkboxes
select the next action, rather than showing current grants. Changes are checked on the
server at every click. Multiple armies are processed in order; denial or timeout stops
the remaining changes and keeps those already confirmed. Closing the GUI stops the queue.

### General Staff (M29, `RwArmies=1`)

The standard with the golden eagle. **Right-click and the eagle flies up; you see the field from above and lead your army with the mouse.** Your body
stays where it is (others see it, and it can be hit). `X` or `Esc` brings you back. Creative tab Tools, `/give @p customnpcs:general_staff`, or craft it:
feather, gold block, feather / red wool, stick, red wool / stick below.

| You want | You do |
|---|---|
| Look round | `W A S D` or arrows, the edge of the screen (full screen), a click on the small map; wheel nearer and farther; `Q` `E` turn; middle button turns and tilts |
| Choose men | Left click on a standard, a card or a man; draw a box; double-click = all units of that kind; `Shift` adds; `Tab` next unit; `Ctrl+A` everybody |
| Keep a group | `Ctrl+1`…`9` keeps it, `1`…`9` calls it, twice = go there |
| Send them | Right-click a place: white dots show where every man will stand. ✓ or `Enter` sends them, ✗ or `Esc` does not, `R` turns the plan. A second right-click also sends them |
| Draw a line of battle | Hold the right button and draw from left to right: that is the width, and they look away from you |
| Carry a unit to its place (M34) | Hold its standard with the left button, drag, let go: it goes there at once. The wheel turns the front meanwhile. Works onto the small map too |
| Say who is what (M34) | `K`: classes and pikes of the chosen |
| Attack | Right-click an enemy or his standard |
| One place after another | `Shift` while you send them |
| March without a fight | `Ctrl` while you send them, or the boot (`V`) |
| Change the formation | A picture in the bar below: line, deep line, block, shield wall, open order, wedge, horns, square, ring, column of two, column of four |
| Charge / hold / fall back | `C` (after the enemy until none is left) / `H` / `B` |
| Units | `G` makes one unit of the chosen, `N` makes the chosen men a unit of their own, `U` takes NPCs without an army into a new one (op) |
| Undo | `Z`: back to where they stood |
| Orders without a plan | `P`: a right-click sends them at once |

- A unit is an army of `/rwarmy`: the same names, rights, saving and map. An order to a part of a unit makes a unit of that part (`Garda-2`).
- Several units together form one line of battle: foot soldiers in front, archers behind them, riders on the wings, dragons at the back. In a mixed unit too.
- Whoever may command several sides (an operator) picks his army with the flag next to the title.
- While you lead an army, a dragon in it takes your orders and does not lead it himself (for 5 minutes after your last order).
- The view reaches as far as your render distance, at most 144 blocks from your body.

### Command Staff (individual NPC orders)

Set `RwCommandStaff=1` on both sides. Find **Command Staff** in Creative Tools
(`customnpcs:command_staff`). It works with ground NPCs and NPCs riding horses. Operators with NPC editor permission,
NPC owners and players with command rights for an NPC's army can select those NPCs.

- **Shift + hold left click** makes a gold circle grow around the NPC or terrain you're looking at. Release left click
  to replace your selection with the NPCs in the circle. The circle reaches 24 blocks and
  selects up to 256 loaded NPCs. Selected NPCs have a gold outline.
- **Shift + right click** opens orders for the selection. **Follow** follows you. **Stay**
  ends follow and keeps the NPC in that area. **Wander** lets it roam when idle and **Stationary**
  stops wandering. **Attack** pursues hostile targets. **Guard** holds ground during combat
  and still attacks enemies in reach. **Restore NPC AI** returns control to the NPC's editor settings.
- **Right click toward the ground** sends the selection to separate places in a rectangular
  formation. The destination must be in loaded terrain within 256 blocks. Follow ends when
  the move is issued. NPCs already on an active army march continue their army orders.

An NPC's selected modes are saved with the world. Your selection and a move in progress are
session-only. The item can be used with `RwArmies=0` and with either distribution of the mod.

To add the **Konjenik** clone to tab 1 on your client, copy
[`Konjenik.json`](../examples/clones/1/Konjenik.json) into `customnpcs/clones/1`.
It spawns a rider with an iron sword on a saddled horse.

### Clone tabs 1–39 and tab notes

The cloner, the spawner clone selector and the mounter have **39 clone tabs**. A column at the
far left of the window picks the page **1-9, 10-19, 20-29, 30-39**; the tab column next to it
shows that page's tabs. Type a **note** for the selected tab in the "Tab N note" field on the
right (for example "William's knights"); it appears in small text under the tab number. When
saving a clone, pick the tab with `<` / `>` and its note is shown beside the number.

Notes are kept only on your client in `.minecraft/customnpcs/clone-tab-notes.json`: local tabs
under `local`, server tabs per server address (or per singleplayer world). Other players do not
see your notes. Clones in tabs 10–39 are ordinary clone folders (`customnpcs/clones/10` …), so
`/noppes clone` works with them; the original 05Jul20/01Oct19 mod shows only tabs 1–9.

### Dead bodies

Stats → Respawn → **Dead body: Yes** makes a fallen NPC leave its dead body on the ground (any respawn
setting; a respawning NPC comes back as usual, its body stays). The body looks like the NPC (skin or URL,
model parts, size, armour, held items; a rigged model in the last frame of its death clip) and falls over
into a random lying pose: on its back, face down or curled on its side, with spread arms and legs, head
turned. It is not an NPC: no AI, no collision, no hitbox, never hurt or pushed, so it costs nearly nothing
on the server; clients draw it up to 128 blocks away. In a readable clone the switch is
`"RwDeadBody": {"type": "byte", "value": 1}` under `_nbt.raw`. Who dies more than 1.6 blocks above the ground falls down first. Bodies are removed after `RwCorpseSeconds`
(default 600; 0 = never) and at most `RwCorpseMax` (default 300) stay loaded per world, the oldest go
first. `/noppes slay body [range]` removes the bodies around you (default range 120), `/kill @e[type=customnpcs:corpse]` all loaded ones. This replaces the script bodies of
"Črna armada" (a second NPC lying with the copied skin).

**Elza army (clone tab 11).** `py -3 tools/clones/make_elza_army.py <world>/customnpcs/clones/11`
writes 14 clones: Winter Pikeman (main infantry, `pikeman` rig: pike upright, lowered before the attack,
thrust), Winter Soldier, Spearman, Berserker, Archer, Crossbowman and Rider (snow orcs in the ice set),
Dwarf Warrior, Hammerer and Crossbowman, Ice Magician and Archmage (slowing ice spells), Ice Troll and Ice Golem.
Every snow orc picks one of six skins on its first spawn (some a berserker helmet), and all leave
a dead body. Stats follow the long-fighting armies of tabs 4 and 6: walking speed 3, health 80–250,
melee 5–12, ranged 10–15. All are in faction 2 (Aggressive), attack hostile factions, defend their faction and spawn at full health (clone stores `Attributes` maxHealth + `Health`). The Ice Golem is the iron golem model with an ice texture. Pikemen, soldiers and spearmen wear their ice Uruk armour painted on the skin (8 skins, two with the berserker helmet) instead of armour items, which cost render time in big armies; NPC armour items never reduced damage (only the Resistances stats do), so this changes no balance. The Rider swings an Ice Uruk Battleaxe from an ice skeleton horse in ice
armour. Needs the LOTR gear in the JAR.

**Clone riders.** A clone with `RwCloneHorse` under `_nbt.raw` spawns on a saddled horse. Without
`Type` it is a vanilla horse (`Variant`, iron armour, 28 health). With `"Type": "skeleton"` it is a
`customnpcs:mount`: a skeleton horse with its own `Texture` (128×128 horse sheet, default vanilla
skeleton), `Health` (float, default 60), `Armor` (double, default 8) and `Speed` (double, default 0.275);
it drops nothing when it dies. **A clone horse always dies with its rider** (also when the rider is
removed or despawned); a horse the rider mounted another way is not touched.
**New skins from a soulstone:** an NPC whose clone script picks a random skin picks again each time he is let out; what he wears and holds stays.
The script has to note its choice in the stored data as `videz` (`elza_variant` and `wallcity_variant` work too).

**Rider and horse are one for a soulstone:** use an empty soulstone on the rider or on his horse and both go
into the stone; let him out and he comes back in the saddle. The same holds when you save a rider with the cloner.

**The armies (clone tabs 5, 6, 7, 8, 10, 12, 13, 19).** `py -3 tools/clones/make_vojske.py <copy of the old clones> <out>`
writes them from a copy of the old clones and keeps their skins and Armourer's Workshop outfits.

| Tab | Army | Faction |
|---|---|---|
| 5 | Jakava and the other soldiers, reworked in place | several |
| 6 | Williams and Janis, with cavalry, standard bearers and leaders | 2 |
| 7 | the old mixed tab, only tidied (health, lost skins) | several |
| 8 | Egypt with cavalry, priest and Pharaoh; the bone army; the relics are untouched | 14, 2 |
| 10 | the empire: vojska, zlata and črna armada, two kinds of cavalry, Teptač | 0 |
| 12 | Albert's knights (18), the Romans of the South (17), the slave army (0) | |
| 13 | Wall City, moved here from tab 8 | |
| 19 | Peklenska garda: burning weapons, the General's ring of fire | 7 |

Skins that pointed to novask.in no longer load (the site refuses them), so those men got an installed skin.

**Gorgon** (creature and character `gorgon`) is a mad, always hungry knight with a maul who also seizes heads with his bare hand. He leads soldiers only; `"labour": false` in a character file takes slaves, plans and building out of his hands. Now and then he loses his temper and seizes a slave or villager near him: *calm* in his window ends that, *lively* makes it more frequent.
Place him with `/soul new gorgon x y z`, `/soul lord Gorgon <player>`, `/rwrig apply Gorgon gorgon.rig.json`.

**Teptač** (creature `teptac`, `RwAnimCore=1`) is a brute of a man in a closed helmet with a flat-faced maul. Most of his blows go into the ground:
one heavy slam, three slams in a row, and a jump on the spot when enemies are all round him; besides those a sweep, a boot, a trample, a leap onto the enemy and a roar at half health. Heavy blows send a shock wave along the ground.
Men placed before M42 keep their saved script (with the removed whirl), so place them anew from the clone.

**Shields (M36, server switch `RwShields`, default 1).** A raised NPC shield covers 240° centered on the direction the body faces.
The rear 120° stays open to melee attacks and projectiles, even under a shield roof. Army fighters check again at impact.
Smart NPCs choose when to block and use the same arc. Players keep their usual shield controls.

Other NPCs raise their left-hand shield when an enemy comes within 18 blocks or arrows fly and lower it after the fight.
Within the arc, a scutum or tower shield stops about 85 % of shots, a usual one 68 %, a buckler 50 %,
more with friends' shields beside him. Under a rain of arrows, men who stand behind another shield hold theirs over their heads. Axes, hammers and other heavy
weapons beat a shield aside after two or three blows; then he is open for about 2.5 seconds. Sometimes he pushes the attacker away with the boss.
Magic and unblockable damage go through; explosions are only weakened. A shield nailed in place by the puppet job is not moved.
The Romans carry new curved shields, which players can use too: `customnpcs:scutum_legion`, `scutum_praetorian`, `scutum_centurion` (Combat tab).

### Readable clone files (M16.6)

Readable clones are on by default (`RwReadableClones=1`, Q484). A config written by an older
build keeps its `RwReadableClones=0`: set 1 in the client config for local clones or the
server config for server clones and restart that process. Saving through the cloner or `/noppes clone add`
writes UTF-8 JSON with descriptive sections for appearance, stats, AI, inventory, scripts
and rig settings. Files keep the `.json` extension in the existing clone tab directory.
The first readable save creates `CLONE-FORMAT.md` beside them with the field catalogue,
types, units and defaults. An existing guide is preserved.

Use the example as a starting point, copy it to a clone tab, edit its descriptive fields,
then place it with the cloner or `/noppes clone spawn`. `scripts.tabs[].sourceLines` holds
one string per line, including a final empty string for a trailing newline. Script execution
is controlled by the usual NPC settings. Rig rendering uses `RwAnimCore=1`.
[Example knight](../examples/readable-clones/knight.json).

The versioned profile restores four omitted defaults, model size 5, empty title and minimum
and maximum experience 0. `_nbt.absent` preserves fields that were absent from the original
NBT. `_nbt.raw` preserves typed extra data, including item tags, roles and other mods' fields.
When editing a field listed in `_nbt.absent`, remove that absence entry as you add the value.
Conflicting aliases/raw data, unknown versions, invalid types and malformed JSON are rejected.
Readable documents have a 32 MiB UTF-8 limit and a JSON nesting limit of 512.

Both formats load at 0 and 1. Reading a legacy JSON file leaves its bytes intact. The first
explicit overwrite of legacy at 1 keeps its original bytes in `<name>.json.v0.bak`, and later
saves preserve that backup. The original mod requires legacy files. Before rollback, restore
the backup or set `RwReadableClones=0`, restart and explicitly save the loaded clone in legacy
format. Merely changing the switch leaves existing readable files in their current format.
[Measured coverage and limits](meritve/2026-11-16-M16.6-berljivi-kloni.md).

### Clone editing folders (M16.7c)

Administrators with command permission level 4 can unpack a saved server clone or a live
NPC into `customnpcs/creatures/<id>/`, edit it, and pack a new standalone clone:

```text
/rwcreature unpack clone 1 my_knight Original Knight
/rwcreature unpack npc <NPC-UUID> captured_knight
/rwcreature pack my_knight 1 Edited Knight
```

The clone tab is 1–39; clone names may contain spaces. Use a new lowercase folder ID
(letters, digits or underscores, at most 48 characters) and a new destination clone name.
Existing folders and clones are never overwritten. The live capture uses normal clone
cleanup on a copy and leaves the NPC unchanged.

Edit settings in `clone.json`, the first script tab in `script.java`, `script.js` or
`script.txt`, and later tabs in `scripts/tab-0002.<extension>`, etc. `animations.json`
contains the exact rig Clips text when present. Keep `clone-workspace.json` and every
file it lists; `WORKSPACE.md` explains the mapping and any strings kept inline.
Language, script enabled state, includes and other fields stay in the clone. Includes,
models and skins remain external dependencies. Changing an extension does not change
the language. Preserve tab structure; pack and unpack again before restructuring tabs.

Editing the same source differently in both `clone.json` and its extracted file refuses
the whole import. A missing source, malformed UTF-8 or an ambiguous `creature.json`
marker also refuses it. Pack follows `RwReadableClones=0/1` and verifies typed equality;
if the legacy format cannot preserve a value, it refuses instead of losing data.
To archive edits, pack and place the resulting clone with the existing cloner or clone command.
Editing folders also load at server startup and appear in `/rwcreature list`. For new
live copies, enable `RwAnimCore=1` on the server and clients, then use:

```text
/rwcreature reload
/rwcreature spawn my_knight
```

`/rwcreature deploy my_knight` reloads and then spawns in one command. Spawn/deploy accept
optional `x y z` coordinates and use the existing creature command permissions. They keep
the clone's script tabs, language, enabled state and rig. Existing NPCs keep their own
clone data; edit/reload affects new copies. A bad reload keeps the entire previous revision;
startup logs and skips a bad folder. Active rig dependencies and clips must be valid.
The folder ID is not a new model ID. Clients receive model assets and NPC rig data, while
scripts and the workspace stay on the server. Ordinary `creature.json` packs retain their
existing behavior. [Live evidence and limits](meritve/2026-11-19-M16.7c2-ziva-mapa.md).

### Animated NPCs: models with bones (M16, `RwAnimCore=1`)

Set `RwAnimCore=1` on the server **and** every client. Then any NPC can wear a model with bones
instead of the biped, with its own animations and attacks, without `customnpcentities` and without
rebuilding the jar:

| Model | Bones / clips |
|---|---|
| `steve`, `legionary` | the plain player body split at elbows and knees, drawn with the NPC's own CustomNPCs skin (64x64: file, URL or player); `legionary` also holds a gladius and a scutum. All human clips plus shield_advance (scutum raised, upper body only, the legs keep walking), shield_stab, shield_bash |
| `humanoid`, `knight`, `skeleton_warrior` | one human skeleton (elbows, knees, sword, shield); idle, walk, guard, slash, overhead, thrust, block, kick, spin, leap_slam, warcry, salute, wave, hurt, death |
| `pikeman` | the `steve` body with the NPC's skin and a 3.7-block ice pike: idle and walk hold it upright; pike_lower, pike_level (levelled, upper body only, the legs keep walking), pike_thrust (3.6-block reach), pike_raise, hurt, death |
| `troll`, `ogre` | giant with a club; idle, walk, smash, sweep, stomp, pound, backhand, throw, roar, hurt, death |
| `warg` | bite, maul, pounce, howl (+ idle, walk, hurt, death) |
| `giant_spider` | bite, spit, leap, brood, threat (+ idle, walk, hurt, death) |
| `cave_bear` | bite, swipe, maul, charge, rear_roar (+ idle, walk, hurt, death) |

`/rwrig models` lists them with their clips. More models: put `<id>.geo.json` (Bedrock/Blockbench
geometry), `<id>.png` and `<id>.animation.json` in `customnpcs/rigs/` (next to `clones/`) on the
server and the clients, then `/rwrig reload`.

**In game:** open an NPC with the wand and choose **Display → Rig model...**. Choose a built-in
rig or a server creature model, or **Original** to clear the rig. The selection saves with the
rest of the Display settings. The same list is in the model editor: **Model → Entity →
Special NPC models** lists the creature models (Behemoth ...) and the built-in rigs (Troll, Warg,
Giant Spider, Ogre, Cave Bear ...) with readable names; click one to see it in the preview, and
**Normal NPC model** clears it. The choice is saved when you leave the editor. The equivalent commands are `/rwrig set @near knight` (nearest NPC
within 16 blocks, or a name prefix), `/rwrig clear @near` and `/rwrig play @near leap_slam`.

**Everything is in the NPC (`RwRig` in its NBT)**, so the clone tab, `/noppes clone` and spawners
keep it:

```json
"RwRig": {"Model": "knight", "Scale": 1.25, "Clips": "{\"animations\":{...}}", "Idle": "guard"}
```

`Clips` holds the NPC's own clips (Bedrock `.animation.json` format: bones, rotation/position/scale
keyframes in seconds, `easing`, `loop`); they add to and replace the model's by name.

**Attacks are data.** A clip's `events` act on the server at their time: `hit` (area damage =
`damage` x the NPC's melee strength; `shape` circle|arc, `forward`/`side`/`radius`/`arc`/`dir` in
blocks and degrees, measured from the NPC and scaled with its size; `knockback`, `lift`, `effect`, `fire`; only enemies by faction), `sound`
(`minecraft:...` or a built-in `troll.roar`), `lunge` (`forward`, `up`), `heal` (`amount`),
and `camera_shake` (`strength` in degrees, `radius` in blocks, `duration` in seconds).
Two optional keys add light and endless motion. In `model.geo.json` a bone may have `"render"`:
`glow` (full bright in the dark), `add` (full bright, added to what is behind it: magic trails),
`flare` (as `add`, always turned to the camera: a halo) or `fade` (see-through: motion blur).
In `animations.json` the idle clip may have `"spin": {"bone": [x, y, z]}` in degrees per second;
the bone keeps turning through walking and attacks without a jump.
Camera shake fades over time and with distance from `forward`/`side` at the point of impact. Every
event also calls the script hook `animationEvent` (`event.type`, `event.data` = the event's JSON),
plus `animationStart` and `animationEnd`.

**How an AI makes an animated boss in 5 minutes (no Java, no rebuild):**

1. Write one *rig package* `customnpcs/rigs/<name>.rig.json` (example:
   `rig_src/examples/knight_boss.rig.json`, `rig_src/examples/legionary.rig.json`: raises the scutum when it
   engages, advances behind it, stabs or bashes in reach, raises it again): `model`, optional `name`, `scale`, `idle`/`walk`/
   `hurt`/`death`, `skinTexture`/`skinUrl`/`skinPlayer` (for `steve`/`legionary`), `clips` (own clips) and
   `script` (JS lines). A skin file goes to `customnpcs/assets/customnpcs/textures/entity/humanmale/`
   (CustomNPCs reads that folder as a resource pack): `"skinTexture": "customnpcs:textures/entity/humanmale/<file>.png"`. The script picks attacks, e.g.
   in `tick`: `Animators.of(e.npc).play('slash')` when the target is close; `meleeAttack`:
   `e.setCanceled(true)` so damage comes only from the clips' `hit` events.
2. In game: `/rwrig apply @near <name>.rig.json` (problems are listed in chat).
3. Save the NPC with the clone tool. The clone carries model, clips and script.

Scripts: `var Animators = Java.type('noppes.npcs.rework.anim.Animators')` (`play`, `queue`, `stop`,
`blendTo(clip, ticks)`, `getClip`, `getClips`) and `var Rig = Java.type('noppes.npcs.rework.rig.RigApi')`
(`setModel`, `setTexture`, `setScale`, `setClips`, `bind(role, clip)`, `applyPackage`, `models`).

New clips with preview pictures (Python 3 with numpy, pyyaml, Pillow): named poses in
`rig_src/<model>/poses.yaml`, a clip in `rig_src/<model>/<clip>.anim.yaml` (beats of poses, easing,
events), `py -3 tools/rig/anim/preview.py clip <model> <clip>` draws it with the hit areas,
`py -3 tools/rig/anim/compile.py <model>` writes the JSON. Copy a clip from the result into an
NPC's `Clips` (or a package), or rebuild to ship it built in.

### Creature folders (M15, `RwAnimCore=1`)

Put a directory such as `customnpcs/creatures/epic_troll/` on the **server** beside `rigs/`.
Use a lowercase directory ID with letters, digits or underscores.

| File | Contents |
|---|---|
| `creature.json` | For a variant, for example `{"base":"troll","name":"Epic Troll"}`. For an original model, omit `base` and use a new directory ID. Supports the `name`, `scale`, skin and idle/walk/hurt/death settings of a rig package. |
| `animations.json` | Bedrock clips under `animations`, including timed events. Reuse a built-in clip name to override it or give the new attack its own name for a script or `/rwrig play`. |
| `model.geo.json`, `texture.png` | Required for an original model. Use the rig renderer's per-face UV format and a PNG up to 1024×1024. |
| `clone.json` | Optional CustomNPCs server clone as a starting point for stats, AI, inventory and other NPC settings. Legacy or readable format (M16.7b), so a pack can hold readable settings beside `script.js` and `animations.json`. |
| `script.js` | Optional server-side script. Use the existing `Animators` API to pick attacks. A script supplied with a pack replaces the clone's script tabs on spawn. |

The server loads packs at startup. In a running world use **`/rwcreature deploy epic_troll [x y z]`**
after copying files to reload the directory and place the NPC in one command. Use
**`/rwcreature reload`** to refresh the files without placing an NPC. A bad file refuses the live
reload and leaves the current packs active. The server
sends the model, PNG and clips to clients with the switch enabled, including players who join later.
The NPC script stays on the server. `/rwcreature list` lists valid packs.

Use **`/rwcreature spawn epic_troll [x y z]`** to place a new NPC from the pack. Omit coordinates
to use your position. **Display → Rig model...** changes the model of an existing NPC. Spawn applies
the pack's NPC settings and script. Changes to the pack's model and clips take effect on reload,
including for existing NPCs. The files for any custom models used in the world must remain on the
server across restarts.

**Logbreaker, a masked Gallic giant with a log on his shoulder.** The mod jar ships this pack. When
the server starts and `customnpcs/creatures/logbreaker` does not exist, the mod creates it from the jar.
An existing folder is never overwritten, so you can edit the pack, or delete the folder to get the
shipped version back. [The source folder](../rig_src/examples/creatures/logbreaker) is the same pack.
Use the updated mod on the server and clients, enable `RwAnimCore=1` on both, and run
`/rwcreature deploy logbreaker`.
It uses normal faction rules. To preview the slam as an operator, run
`/rwrig play Logbreaker log_slam`. Nearby players feel the impact even when they take no damage.
The shake lasts about 0.65 seconds, fading to zero at 16 blocks from the end of the log.

**Behemoth (Siegius).** `/rwcreature spawn behemoth` (or `/rwcreature egg behemoth`) places the
Gallic giant: 4.7 blocks tall, iron mask with glowing eyes, red-brown beard, a painted tree trunk on
his shoulder. New NPCs start with 500 HP, 50 melee strength and slow walking; later stat edits are kept
and a reload does not heal him. He has two attacks, both with faction filtering and camera shake:
`log_swing` smashes the log down in front of him (arc of 6.9 blocks), and `log_slam` rams it into the
ground, which hurts (60 %) and throws back everyone within 5.2 blocks. His `script.js` chooses the slam
when at least two enemies (his target, whoever attacks him, players of a hostile faction) are within
5 blocks and one of them is beside or behind him, at most every 7 seconds. `RwAnimCore=1` is required; preview with `/rwrig play Behemoth log_slam`. NPCs placed before
22. 12. get the new look but keep their saved script and only swing. An older copy in
`customnpcs/creatures/behemoth` is not replaced by a new JAR: delete that folder (with the server
stopped) to get the new model.
[Reference and verification](meritve/2026-12-12-behemoth.md).

**Mysterious Man and Mace Rider (Siegius).** `/rwcreature spawn mysterious_man` and
`/rwcreature spawn mace_rider` (or `/rwcreature egg …`). The Mysterious Man casts a glowing blue
ball from his staff at up to 16 blocks: it follows its target, bursts on contact or on a wall and
deals half damage to enemies within 2.2 blocks. About two casts in five are three weaker balls in
a row. He whirls his staff only at an enemy within 2 blocks, and at most once in 12 seconds. The Mace Rider whirls his chain mace over his head all the time, strikes in
a line up close, and from 5 to 9 blocks away charges with the boar's tusks (at most every 6 seconds).
The choice of attack is in each pack's `script.js`. NPCs placed before 22. 12. get the new look but
keep their saved script, so spawn new ones for the new attacks. As with Behemoth, an older copy in
`customnpcs/creatures` is not replaced by a new JAR.
[Pictures and verification](meritve/2026-12-13-siegius.md).

### The ice dragon (M28, `RwAnimCore=1`)

**Mrazgaur**, leader of an army of ice: he flies like the Ender Dragon, but round hills and trees, breathes ice, and thinks before he fights.

- **Call him:** `/zmaj new` (op; also `/rwdragon`), or the clone **Ice Dragon Mrazgaur**. 1600 health, 26 damage in melee.
- **Breath:** frost that hurts and chills. Who is chilled walks slower and slower and at last stands frozen in a block of ice, which can be broken. Water freezes and thaws again by itself. He breathes along whole rows
  from the air, hovers in front of a group, or fights on the ground with claws, tail and stomp. He looks for the line with most enemies on it, comes from behind and out of the sun, and archers count double.
- **Cunning:** he carries single men off, plays dead, lures people after him and withdraws when it goes badly.
- **Leader:** put him in an army (`/zmaj army <name>`, or the staff). He sees the field from above and gives his men orders, unless a person leads them (`/zmaj lead on|off`).
- **He talks.** Say "dragon" or his name in the chat: *"zmaj, uniči vojsko"*, *"dragon, follow me"*. He understands guard, follow, attack, land, sleep, breathe (where you look), away, free, lead. He obeys only those with the right to command him.
  With `RwSmartClaude` 1 or 2 he answers in his own words; what is said to him then goes to Anthropic. Otherwise he uses lines of his own. Language: `RwSmartLanguage`.
- **Riding:** right-click with an empty hand when he lets you.
- `/zmaj`: `new`, `info`, `guard|attack|land|breathe [x y z]`, `follow`, `sleep`, `away`, `free`, `gone` (removes all dragons), `lead`, `say`, `army`, `faction`, `hp`, `clone <tab> <name>` (saves him as a clone).

### Soldiers of the air (M28)

Any NPC can fly into battle. Editor → *Movement* → **Air**, or `/rwair <none|wingsuit|winged|wyvern> [radius]` (op; without a radius the nearest NPC).

| Kind | What he does |
|---|---|
| Wingsuit | shoots up into the sky, spreads the suit, glides over the enemy and kicks with his whole weight; then he fights on foot and jumps again. An archer stays aloft and shoots his bow while he glides |
| Winged | feathered wings: stays in the air, circles and dives; archers shoot in flight |
| Wyvern | rides a small ice dragon (needs `RwAnimCore=1`). When the rider dies the wyvern dies too; when the wyvern is shot down he fights on on foot |

Whoever is killed in the air falls down from there with the speed he had, tumbling, and his dead body stays where it lands.
Men on the ground count him as an enemy: they do not cheer and no victory horn sounds while one is still flying.
They look for archers first, do not get hurt by landing, and travel with their army by air. Archers are what they have to fear. `/rwair info` counts them.
Movement type must be *Ground*: the old type *Flying* is something else and stays as it was.

### Riders (M28)

Every NPC on a horse now holds the reins himself: the horse looks for its own way with a view of its size, slows down before sharp turns, gallops where there is room and goes round what it cannot jump.
This holds for armies, battles and smart NPCs. In measurements riders stood still for 4–8 % of the time in villages, forests and on marches, before 21–59 %.
For looking into trouble: `/rwmount watch`, then `/rwmount report` lists where riders stood and why; `/rwmount put <clone> <tab> <n> <x> <z>` puts down a group.

### Slaves (M26, `RwSlaves`)

A crew that digs its own mine, fells trees and builds whole towns from a preview. The quick start:

1. Take the **slave whistle** (creative tab Tools, or `/slave whistle`) and put down one or two **slave chests**.
2. Right-click with the whistle, tab *Slaves*, **+20** (operators and creative). Any NPC can become a slave too: role *Slave* in the editor, then **Take over**.
   They look for a place 16 to 64 blocks away, build a miners' hut and a shaft with galleries and start to bring stone, ore and wood into the chests.
3. Tab *New settlement*: say what you want, e.g. "a harbour town with little houses, a lighthouse and a market", or choose kind, style and size.
   With `RwSmartClaude=2` Claude reads the text; otherwise its words are matched (Slovenian and English).
4. The town stands around you as a **pale preview**. Only you see it, and only with the whistle or the builder wand in your hand; nothing is in the world yet.
   *Another one* lays it out anew, *Bring here* and the arrows move it, ♥ keeps it as a file for later.
5. **Build it!** The slaves do streets, houses, lamps, gardens and trees one after another and take their scaffolds down again.

| In the hand | What it does |
|---|---|
| whistle, right click | the menu: plans, slaves and their orders, new settlement, kept plans |
| whistle, sneak and click the ground | the next mine goes there |
| whistle, right click on a slave without a master | he is yours |
| builder wand, *Za sužnje* on | the chosen building becomes a preview for the slaves instead of being placed |

- **Orders**, for one or for all: decides himself (default), builds, mines, fells trees, follows, stays, rests.
- **Two ways to live (M28):** *human* or *robot*, for all in the whistle's tab *Slaves*, for one in the editor, or `/slave human on|off [name]`. A robot only works, as fast as he can.
  A human one works too, but gets tired and hungry, sits down, strolls to a friend and talks, eats at noon, comes to the campfire at dusk, where somebody plays, sleeps in a bed of a house he has built, and runs from monsters.
  He has a character, moods and friends; food from your hand makes him happy, a blow makes him hurry for a while and like you less. Crews you already have stay robots, a new crew of a player is human.
- **Material (M46):** nothing is ever crafted. The slaves bring raw wood, stone and earth or sand into the chests, and under their hands it turns into the block of the drawing:
  any log makes four blocks of wood (planks, stairs, fences, also of mods), any stone makes two blocks of masonry (marble, tiles, concrete, quartz, bricks …). Doors, glass, lamps, iron bars, beds, cloth,
  chests and plants come with the house. Ore is never needed. Stone and earth stand in for one another, and where no tree grows, stone stands in for wood (three for one).
  A finished block that already lies in the chest is used first. *Free* switches paying off (operators and creative).
- **A plan for one place (M46):** a `.plan` drawn on the very ground where it is to stand (`Drawn`) is set exactly there when you open it within 48 blocks of it; farther away it is fitted to the ground like any other.
- **Kinds:** village, harbour (needs a shore with open water nearby, otherwise a village is laid out), fort with walls, hamlet. **Styles:** rural, coast, north, south, desert.
- **Your own drawings:** put `.schematic`, `.nbt`, `.plan` or `.json` into `<world>/customnpcs/slaves/files`; they appear in the tab *Kept*. The `.json` is either a wish
  (`{"kind":"HARBOUR","theme":"SOUTH","size":2,"houses":14,"lighthouse":true}`) or a drawing
  (`{"parts":[{"name":"Pier","boxes":[{"block":"minecraft:planks","meta":1,"from":[0,0,0],"to":[4,0,20]}]}]}`, y 0 is the first layer above the ground).
- `/slave` (op) does all of this from the console too: `new`, `chest`, `whistle`, `town`, `plans`, `build`, `pause`, `remove`, `move`, `order`, `mine`, `file`, `files`, `keep`, `free`,
  `recruit`, `info`, `check <plan>` (compares every block) and `picture <plan> [world]` (a PNG). `/slave as <player> …` acts for a player.

[Checks and limits](meritve/2026-12-26-M26-suznji.md).

### Villages that run themselves (M47, `RwVillage`)

**Vodenje v živo (`/rwlive`, M49).** Operater ali AI ukazuje poljubnim NPC-jem med igro: `look`, `hunt`, `go`, `follow`, `raid`, `recall`, `set`, `spawn`; `/rwlive help` pove vse. Deluje, ko je `director.js` iz `tools/live` v `<svet>/customnpcs/live/`; brez datoteke ukaz ne stori nič. Omejitev: vidi samo naloženo ozemlje.

A file in `<world>/customnpcs/villages` founds a village of people, leaders and slaves at the next start of the server, and from then on it needs nobody. The Vikings of **Skarnvik** are the first one. West of it lies their camp **Wolfgard** (General Halvdan and eight men), and two manned watch towers look over the land: whoever comes near in survival, or any army, is met with a horn and by the camp; a host that settles there gets a war with Jarl Sigurd. In creative they do not see you. North-west of it, along a road with four towers and two camps, lies the poorer and bigger sister village **Kaldbek** (Ormund, Gerda, Hroar; many but weak fighters), sworn to Sigurd; every day a caravan of each village carries real goods from chests to chests. At Sigurd's side stands **Bjarngrim**, the strongest of them, with a greatsword on his shoulder.

- **Founding** goes in small steps and only once: people, five leaders, stores, beasts, ten thralls, the mine, the first building. A stop in the middle loses nothing. It takes about 15 seconds.
- **The leaders manage it.** Every morning they hold council with the real numbers of the stores. The chief shares out the thralls: herds and fields first, then what the building sites lack, then the stores.
  A leader walks to a thrall and tells him his new work. They also set up more chests, open a new mine when the old one is worked out, plant and look for wood, buy a pair of beasts when a kind has died out, and begin the next building.
- **The thralls** feed, breed and slaughter (enough beasts are always kept), till, sow and reap, dig, fell, build, and live their day as other human slaves do. A mine is opened only where the land is level and touches no house.
- **The land stays loaded** as long as the village has its chief, also with nobody on the server.
- **Friend or enemy.** `"lord": "name"` in the file: the leaders have sworn to that player and obey him. Without it the village is free: nobody gives its leaders orders, not even an operator, and its `"faction"` decides how it takes players.
  The Vikings hate them: whoever is seen in survival or adventure mode is attacked, the horn calls up to 14 men, women and children run. Soldiers of somebody's army on their land are enemies too.
  **In creative and spectator mode they do not see or hear you at all.**
- A warrior who falls stays dead; a leader stands up again after 20 minutes.
- `/rwvillage` (op, works on any village): `list`, `report`, `detail`, `council`, `thralls <herd|farm|mine|wood|build> n … | auto`, `mine x z`, `grove x z`, `herd <beast> n`, `crop <field> <what>`, `load`.
- `RwVillage` (default 1): 0 = villages stand still. It needs `RwSlaves=1` and `RwSmart` of at least 1.

[Checks and limits](meritve/m47-vikingi-2026-12-29.md).

**One overseer for everything (M50).** With `"sole": true` in the file a single character does what the officers share elsewhere, and `"crew"` names the slaves he gets. **Norman** leads *The harbour below the castle* this way: he puts up his storehouse and its chests, opens the mine, shares out the work, looks over every finished house, feeds whoever starves, scolds idlers and praises good workers. Slaves near him do not dare to sit.
- **Hunger and bread:** `"hunger": true` – slaves get hungry, eat only what is in the chests and slow down when there is nothing; `"bakes": true` with `"hearth": [x, y, z]` – the field hands bake bread from wheat, cook meat and smelt ore at that furnace. On the way: `/rwvillage <id> hunger on|off`.
- `/rwvillage <id> on|off` starts and stops the whole settlement; `"awake": [x0, z0, x1, z1]` is the land that stays loaded.
- **Scaffolds** (all slaves): a small platform on a pole where somebody has to reach higher, no longer a ring round the house; it goes away when it is of no more use.

[Checks and limits](meritve/m50-norman-naselje-2026-12-29.md).

### Characters with a mind (M27, `RwSoul`)

People of the world who really think: each one is a Claude session of its own that remembers you, speaks, leads slaves and armies, and has whatever you describe drawn and built.

**You need** Claude Code installed and signed in on the computer of the server (the sessions run on that subscription) and `RwSmartClaude` 1 or 2.

1. `/soul new gregor` (op) puts the general beside you; you are his lord. `/soul list` shows the others: `marija`, a master builder, and `senca`, an assassin.
2. Talk to him in the chat (within 12 blocks, or by name), or hold **Y** and speak. As his lord you reach him from anywhere.
   *"Gregor, build a wooden wall around this village and put up watchtowers."*
3. He looks at the land, sends the order to his architect, calls slaves, puts down chests and shows you the preview, which appears pale in the world and gets better while it is drawn.
   *"Make the gate wider."* works before, during and after the building: the new version takes the place of the old one, what fits stays, the rest is taken down. *"Build it."* From then on he watches the work, moves people to where they are missing and reports.

| You say something about | He can |
|---|---|
| building | anything you can describe: walls, towers, churches, bridges, statues; also whole ready-made settlements; change, move, pause, remove |
| slaves | recruit, divide among building, mine and wood, put down chests, choose the mine, find a wood far away |
| soldiers | call any NPC clone saved on the server into an army, march, attack, hold, formation; guards on towers and walls, also on those you have built yourself; send them home |
| war | a whole campaign of his own with companions and ships (see Smart NPCs) |
| himself | follow, guard, walk the rounds, remember, remind you, trust another player |

- **Who may do what.** Everybody can talk to him. Orders he takes only from his lord and from those his lord tells him to trust; soldiers and war only from the lord. The mod checks that, not the character.
- **Your own characters:** a file in `customnpcs/characters`, e.g. `ana.json`, then `/soul reload`. Look at `gregor.json` there: name, title, skin, persona in plain words, model, voice.
  Any smart NPC gets a mind too: field *AI soul* in the editor of the role Smart NPC.
- **Speech.** Two free programs in `customnpcs/voice` of the server, both run on that computer, no sound leaves it: `whisper-server` with a `ggml-*.bin` model (understands Slovenian) and
  `piper` with `<voice>.onnx` (speaks). `/soul voice` says what was found. Without them people type and read. On a graphics card a sentence takes a tenth of a second, on the processor about 17 s; `whisper.log` there says which it uses (the CUDA 11.8 package of whisper.cpp lacks the cuBLAS libraries). The key can be changed in the controls.
  While somebody who listens is near, the key belongs to him, also when another mod uses the same one.
- **Just talk (open microphone).** Tap **Y** briefly: the microphone stays open, a small one beside the hotbar shows it (grey = open, yellow = a talk goes on, green = you are heard). Tap again to close it. Begin with his name, *"Gregor, how is the wall?"*, or click him; after that nobody needs the name again for about 45 seconds after the last word. *"Gregor, enough"* stops him in the middle of a sentence.
  A sentence with the name of another player, or without any talk going on, he never gets. Within a talk he judges himself whether it was for him, and is silent when it was not; after two such sentences he waits for his name again. The same holds for the chat.
  Holding Y still means: this is for him, whatever it is.
- **A headset that was pulled out and put in again** is found by the microphone by itself within half a second of speaking. The sound of the game itself comes back only after the game is started again. If he still says he heard nothing, the microphone is muted on the headset or in Windows.
- **Spoken to, he speaks; written to, he writes too.** To a voice he answers only with his voice; his words stand over his head but not in the chat. Without Piper they come in the chat.
- **What leaves the computer.** No sound. Sentences that are for him, that may be for him during a talk, and what was said within 16 blocks in the last 75 seconds before he was called (so that he knows what it is about) go to Claude as text. The rest is dropped and not written to the log. The microphone listens only while the game is in front and a character can hear you.
- **Norman and the Black Army (M30).** `/soul new norman` puts the commander alone beside you. `/soul stage [soldiers]` builds his camp near you with 26 men (knights, shield-bearers, halberdiers, crossbowmen, a standard-bearer) and gives you a book with what to say; `/soul stage foes 15` puts a camp of rebels about 80 blocks away, `/soul stage clear` takes all of it away and puts every block back.
  Left alone he strolls about, sits down, trains, inspects his men. *"Norman, get your men"*, *"line them up before me"*, *"attack the rebels, then bring them back"*, *"follow me"*, *"hold this place"*. He leads up to 40 men, forms up before the enemy and charges. His soldiers are clones in tab 13. He makes no men out of nowhere: he leads those who stand there already, also other soldiers when you name them (`"calls": false` in the file of a character; without it a character may call soldiers, up to `RwSoulSoldiers`).
- **The story of the realm (M40).** All characters share one story and one list of places in `customnpcs/realm/story.json` (`"story": {topic: text}`, `"places": {name: x y z about}`; another file per character with `"realm": "name"`). Tell it as you play: *"Norman, Williams has sent an envoy, we have a truce"*, *"this here is our armoury"*; he writes it down and every character knows it, also after a restart. By name he finds places under roofs and bridges: *"go to the castle"*, *"send them to the army camps"*. Only the lord and operators change the story. `/soul story` shows it, `/soul reload` reads the file again; `story.json.old` is one step back.
- **Made roads (M40.1).** `"roads": {name: [[x,y,z], ...]}` in the same file: the points of a road over stairs, bridges and through gates, about 10 to 40 blocks apart. Sent somewhere (`goto`, `guard`, `free`), a character takes the road by himself wherever climbing across country would be steeper, up and down, and joins it where he stands. If a point cannot be reached he finds his own way from there. Following his lord and the marches of armies do not use roads. Roads are written by hand; characters keep them, but cannot make one.
- **Your slaves are afraid of him (M40.2).** The slaves of Davinci's Vessels never attack a character who serves the same lord, nor the men he leads, not even when you strike him yourself. They run when he comes within about 7 blocks (11 while he fights), cry out, and go back to work after at most 6 seconds; for the next 45 seconds they only keep 3 blocks away. He never strikes slaves, dogs or horses of his lord. Slaves of other players fight as before.
- **At a walk (M40).** One with a soul walks as a player walks, about 4 blocks a second. He runs only in a fight, after a lord who sprints or is far ahead, or when his temper is *lively*.
- **Which men (M40).** Those you name; if you name none, he takes the nearest of your soldiers for a small errand and asks for a bigger one. Taken men leave the army they were in. Men hired as your own followers stay yours.
- **Aboard and ashore (M31).** You steer, he brings the men. *"Norman, gather all our troops and put them on this ship"*, *"only the heavy infantry, no archers; wait until I say I am ready"*, *"ten men ashore, the rest stay with the ship"*, *"everybody off"*. It is the ship you stand on, or the nearest within 160 blocks that lies on the water or the ground; airships only when you say so. If several lie close together he asks which. She has to lie on the ground or the water, not higher than 24 blocks up, and within about 90 blocks of swimming from land. The men stay at their posts while she sails and after a restart of the server. An army that is taken aboard loses the orders it had.
- **Characters live their own day (M31).** Free, each has habits of his own: chats with a soldier or another character, eats, studies walls, rests, inspects, practises, sleeps at night when nobody is near, seeks a roof in the rain. `"pastimes": {"chat": 20, "drill": 0}` in the file of a character says how often (look, stroll, view, fire, inspect, drill, whet, chat, study, eat, rest, sleep; 0 = never). They greet you when you come back after five minutes, talk with one another within 24 blocks when one calls the other by name (*"Norman, go and ask Marija what she thinks of your army"*), and their soldiers answer for themselves. Unasked they speak one at a time, about every `lively` minutes (0 = never); every such sentence is a thought of Claude and counts into the hourly limit.
- **His own hands (M39).** A character does himself what a player can do, one job after the other from one sentence: *"cut eight logs and bring them to me"*, *"make me a stone pickaxe"*, *"take the gold out of that chest"*, *"put your food away"*, *"dig a pit here, three by three, two deep"*, *"set four torches round me"*, *"reap the wheat and bake me bread"*, *"milk the cow"*, *"shear a sheep"*, *"ride that horse"*, *"go to bed"*. He sees chests, beds, doors, water, trees and crops around him, answers while he works, and when something does not work he tries another way or tells you why. Limits: 24 jobs in a row, 600 blocks for one box, 128 blocks away; larger buildings are for his architect and the slaves. Only his lord may have him tear down what players built. After a restart of the server he has forgotten a job that was under way.
- **The window of a character (M35).** Right-click Norman, Gregor, Marija or Senca (sneak + click = greeting only). *Talk*: everything that was ever said with him, kept on disk, with a line to write in; "deeds" also shows what he did. *Things*: his own 36 slots, armour and other hand above your inventory, like a chest; shift-click works. He fights with the best weapon by himself (framed in gold), `F` on a weapon makes him use that one, he puts on better armour, drinks healing potions when badly hurt, and on your word eats, drinks, throws, lights, plants, pulls levers or hands things over. *Orders*: signs he obeys at once without thinking (follow, come, stay, guard, off duty, gather, line up, …) and his nature: calm (now the default), usual, lively. *Memory*: what he remembers; you can delete a fact. Only his lord, operators and those the lord trusts see the last three; a stranger sees only his own talk. You must stand within 9 blocks to touch his things. The gear from his file never wears out; whoever lost some of it gets it back once. Gifts do wear out; then he tells you.
- **Language and feelings.** `"language": "en"` in the file of a character: he understands Slovenian and answers only in English. With the folder `customnpcs/voice/feelings` on the server (Chatterbox Turbo, MIT, about 1.3 GB, its own Python) he speaks with feeling: he laughs, sighs, whispers, shouts. Any `<voice>.wav` of 10–15 s in that folder is a new voice, used with `"voice": "<voice>"`. Without the folder Piper speaks. The voices there are made by a computer, not taken from a person.
- `/soul` (op): `new`, `stage`, `list`, `reload`, `lord <name> <player>`, `say <name> <words>`, `memory`, `log`, `forget`, `free`, `voice`, `picture <name> <plan> [world]`, `check <name> <plan>`.

| Key | Default | What it does |
|---|---|---|
| `RwSoul` | 1 | 0 = no characters |
| `RwSoulModel`, `RwSoulArchitect` | `claude-sonnet-5-6`, `claude-opus-5-6` | who thinks, who draws |
| `RwSoulPerHour` | 240 | thoughts an hour for all together |
| `RwSoulLive` | 3 | minds awake at once |
| `RwSoulSoldiers` | 150 | soldiers one character may have called at once |
| `RwVoice` | 2 | 2 = listens and speaks, 1 = only listens, 0 = no speech and no key |
| `RwVoiceOpen` | 0 | client: 1 = the microphone is open without a key; a tap on Y changes it |

[Checks and limits](meritve/2026-12-26-M27-um.md).

### Jaka's Builder Wand

Install the same Rework version on both sides. Find the wand under Creative → Tools or use
`/give @p customnpcs:jakas_builder_wand`. Building requires Creative and permission to use
`/fill`. The item is enabled by default. Set `RwBuilderWand=0` on both sides to disable it.

1. Hold the wand in your main hand and right-click. The catalogue contains 30 building types
   in 12 fantasy and medieval themes. Search using Slovenian or English words in any order
   (try `smreka stolp`, `oak cottage` or `carovniski`). **Tema** filters themes and **Vrsta**
   filters categories. Click **+** to mark a favourite and **\*** to show favourites for this session.
2. Select a row or use the arrow keys. Drag the miniature to inspect it. Check **Smart** for
   uneven ground. **Predogled** or Enter starts the in-world preview. Escape leaves the old
   selection active.
3. Aim at the centre of the foundation within 64 blocks. **Shift + right-click** locks or
   unlocks the position for inspection from other angles. **O** turns the building by 90°.
   **N** places it immediately. Rebind both keys under Controls → Jaka's Builder Wand.
   A red outline means the site is blocked. Switch items to hide the preview.

With Smart off, the floor goes one block above the target. Smart uses the median terrain level
under the footprint, limited to two blocks above or below the target. It can replace the surface,
cut up to three layers of natural terrain and extend foundations down six blocks. Check the
preview before building. Dirt, stone and other supported natural materials can also be player-placed.
The server checks loaded chunks, living entities, protected blocks and the Forge placement event.
The previews approximate block shapes with textured cubes. The wand has no undo command.

## 4. Java NPC scripts

- **Trusted script authors only.** Java runs with the full permissions of the server process;
  there is no sandbox. On servers with untrusted players set `OpsOnly=true` and trust every op,
  or restrict scripting and all other edit/import paths with your permission system. The original
  open default is not a security boundary.
- Needs a JDK 8 (`javac`) and `RwJavaClasspath`. `auto` (recommended) uses everything the server
  loaded (Forge, mods, libraries); on a packaged server it writes once
  `customnpcs-java/minecraft-<key>.jar` with the game classes under SRG names (~2 s at first start,
  reused after restart, rebuilt when mods change). A file or classpath set by hand still works.
  Empty = Java tabs stop with a clear error; JS is unaffected.
- NPC, player, forge, block, door and item script GUIs offer Java. A handler hook is a public method
  named after the hook with one event parameter; a wrong event type stops the tab with `hook.signature`.
  Projectile scripts stay JS only.
- API: [API.md](api/API.md), hooks and examples: [HOOKS.md](api/HOOKS.md), IDE template:
  [scripts/java/template](../scripts/java/template/README.md). v1 covers NPC, player and world;
  items, blocks, quests, dialogs and factions in Java are planned for v2.
- Animations: `Animators.of(npc)` (`play`, `blendTo`, `queue`, `stop`, `getClip`, `getTick`, `getClips`) works
  only with `customnpcentities` 0.7.0; without it `isAvailable()` is false and calls do nothing.
  After `/npcanim reload` a queued or running clip of a changed NPC is stopped; play it again.

## 5. Migration and rollback

**Varied Commodities in one JAR.** Build Rework and run
`./bundle-varied.ps1 -VariedJar 'C:/path/to/VariedCommodities.jar'`. The output in
`dev/build/libs/` includes both Forge mods with the original registry IDs. For worlds
using Varied Commodities, use the release already installed in that world. The bundler
accepts the original 21 Nov 2019 and 31 Mar 2023 releases. On client and server, install
the same combined JAR in place of the separate CustomNPCs and Varied Commodities JARs.
Varied Commodities by Noppes is included under
[CC BY-NC 3.0](https://www.curseforge.com/minecraft/mc-mods/varied-commodities/license).

**LOTR weapons in the same JAR (optional).** `integrations/lotr-gear` imports the 261 weapons
and ammunition of The Lord of the Rings Mod v36.15 (names, stats, inventory and large held
textures, bow pull frames) from your own local `LOTRMod+v36.15.jar` and adds them as
`customnpcs:lotr/<name>` items with their own creative tab, so no LOTR mod is needed. NPCs can
hold them like any item. Kept behaviours: spears and throwing axes are thrown and can be picked
up again, crossbows load and fire bolts, slings throw pebbles, blowguns fire darts, lances deal
more damage at a gallop, long polearms reach further, poisoned weapons poison, elven blades glow
near hostile mobs, and fire pots burn an area. The Sword of Command sends your hired NPCs at the
target you point at (sneak to recall them). Sauron's mace, the white staff and the Balrog whip have
an area attack that spares your hired NPCs and friendly factions. All 235 LOTR armour pieces are
wearable armour with the LOTR protection and durability. The 38 faction shields from the LOTR back
shields are real shields, held and blocking like the vanilla shield. An ice set (blue-black frost
steel, items `ice_*`) adds Ice Uruk weapons, armour and the Shield of the Frozen Hand; ice weapons
slow what they hit. LOTR-world features (factions,
alignment, Middle-earth) are not ported. The artwork and names belong to the LOTR mod authors
(credits in `META-INF/LOTR-credits.txt`); the repository contains no LOTR files, so build only
for your own client and server and do not publish the combined JAR. Build:
`gradlew reobfJar -PlotrJar=<LOTR jar> -Ppython=<python>` in that folder, then
`bundle-lotr.ps1 -ReworkJar <bundled Rework JAR> -Output <new JAR>`, and install the result on
client and server as above.

- **No migration is needed.** The rework reads original worlds as they are and writes the same
  formats plus a few extra NBT keys (`Rw…`).
- **Rollback to the original jar works** in the measured drill
  ([M10.5](meritve/2026-10-30-M10.5-rollback.md), 58/58): the original loaded all NPCs with the same
  UUIDs, gear, stored data, quests, dialogs and player progress. On its next save it **drops the
  `Rw…` keys** (flight, hitbox, backend modes) and **Java scripts are kept as text but do not run**.
- Restoring the backup from before the switch is byte-exact but **loses all later progress**.
- Recommended order: stop server → back up world and config → swap jar on server and clients → start.

## 6. Known limitations of this release

Not proven, so not claimed:

- **Nearby-model rendering (M14.1a)** has a neutral source transfer and a part-level baseline.
  All 93 comparisons have identical RGBA, depth and audited GL state across original/patch/original,
  with six reviewed PNGs on one RTX 3080 dev client. Full NPCs, layers, world lighting and shader/mod
  compatibility require the later M14 packages. A per-part VBO (M14.1b) was rejected: identical images, but idle-500 p95 10.0 → 18.7 ms ([evidence](meritve/2026-11-16-M14.1b-vbo.md)); instancing follows in M14.2.
  [Evidence and scope](meritve/2026-11-16-M14.1a-baseline.md).
- **Bounded URL skins (`RwSkinPipeline=0`, M12.2):** opt-in client path with four workers,
  FIFO 64/register 1024, 5 s connect/read and 15 s attempt/25 s active URL limits,
  one transient retry, 8 MiB body/2048 per side before decode, 64 MiB image reservations
  and at most two/32 MiB uploads per frame. Supported images match the original parser.
  Reload keeps the last good GPU skin; delete/disconnect cancel pending work, and late
  success repairs dependent L2/L3 fallbacks. One dev-client 500-URL pair gave loading
  p95 9.1397 → 9.3860 ms (+2.69%); final display 2.195 → 188.703 s with a 1.5 s response
  per URL. This bounds resources and can load more slowly. DNS and third-party ImageIO
  plugins are not proven interruptible; reservations are not a total heap/VRAM cap.
  Profile changes and packaged/OptiFine/BSL acceptance
  remain later M12 packages. [Evidence and limits](meritve/2026-11-21-M12.2-omejen-loader.md).
- **URL skin disk cache (M12.3, only with `RwSkinPipeline=1`):** fresh skins load from disk
  after a restart without a request; stale ones are revalidated (304 without a body).
  `no-store` is not cached, 404/410 removes the entry, and a 5xx/timeout shows the cached skin
  unless the server sent `no-cache`/`must-revalidate`. F3+T always revalidates. Damaged entries
  are replaced from the network; an unusable folder falls back to memory only. Responses without
  freshness headers (including a bare 304) are treated as fresh for 24 h, explicit freshness at
  most 7 days. Tested on one dev client and disk with a synthetic server (139 checks); one
  500-URL pair with a cold cache gave loading p95 +2.67%, so no speed-up is claimed.
  [Evidence and limits](meritve/2026-12-08-M12.3-diskovni-cache.md).
- **URL skin CPU/GPU lifecycle (M12.4, `RwSkinPipeline=1`):** four repeated real
  reload/delete/disconnect/reconnect cycles passed 345 checks on one RTX 3080 dev client.
  All 64 observed image/raster weak references cleared while owners and tickets stayed
  alive; the original parser retained its control raster. All 68 uploads stayed within
  two/32 MiB per frame, including 2048² skins. GPU pixels/alpha/dimensions matched;
  eight screenshots reviewed. This proves the existing bounds and ownership, not total
  heap/VRAM usage or a maximum render-thread time. Default stays 0; profile and packaged
  compatibility acceptance remain open. [Evidence](meritve/2026-12-08-M12.4-upload-zivljenjski-cikel.md).
- **Player-profile NPC skins (M12.5, `RwSkinProfileCache=0`):** with 0 (vanilla) an NPC kept
  in view keeps an empty or outdated profile skin indefinitely. With 1 a changed textures
  payload shows at once and an empty result is retried after 15 s (measured 15.003 s).
  Proven on one RTX 3080 dev client with locally registered skins (30 checks, four
  screenshots); real Mojang downloads and signed profiles are untested. A miss costs
  about 52 µs on the render thread (vanilla 57 µs).
  [Evidence and limits](meritve/2026-12-08-M12.5-profilni-cache.md).
- **URL/profile skins on the packaged client (M12.6):** `RwSkinPipeline`, the disk cache and
  `RwSkinProfileCache` passed on the real Forge 14.23.5.2860 client with the packaged jar,
  without OptiFine, with OptiFine HD U G5 and with OptiFine + BSL v7.1.04 (15 cells:
  faults, reload/delete/disconnect with the M16 rig, late L2/L3, cache restart/reload,
  profile). Limits: one RTX 3080, only these OptiFine/BSL versions, L3 checked with a
  synthetic client-side input, locally registered profiles. With a shader pack the far
  L2/L3 views stay on the original renderer (`RwFarShaders=0`). Both switches stay 0
  (no measured speed-up). [Evidence and limits](meritve/2026-12-08-M12.6-zapakiran-sprejem.md).
- **Clone editing folders (M16.7c)**: c1 passed 178 disk/command checks; c2 passed 222
  live checks on one dev dedicated server with two clients and a fresh restart client,
  Java/JS two-tab execution, reload/deploy, invalid input and ordinary M15 regression.
  Five screenshots reviewed; unit tests also cover 89 clones. Integrated/packaged c2
  coverage, crash transactions and bundled dependency export remain unproven.
  [Evidence and scope](meritve/2026-11-19-M16.7c2-ziva-mapa.md).
- **Readable clones (M16.6)** passed 126 checks across four starts of one dev client/dedicated
  pair with `RwReadableClones=0/1/1/0` and `RwAnimCore=1`. Local/server saves, clone tab placement,
  commands, exact backup, script execution and restart passed. Unit tests cover 89 legacy clones,
  Java text, NBT types and invalid input. Packaged/integrated pairs, concurrent writers and an
  interrupted disk replacement were unmeasured. Only four confirmed defaults are omitted.
  One conversion took 2.1295 ms to export and 0.9416 ms to import, producing 25,821 bytes against
  7,987 legacy bytes. Rollback requires a legacy export or backup. The switch stays 0 by default.
  [Evidence](meritve/2026-11-16-M16.6-berljivi-kloni.md).
- **Built-in animation core (`RwAnimCore`, M16.5):** one integrated dev-client run per switch value
  with 200 idle `knight` models gave frame p50/p95 6.445/7.017 ms at 0 and 5.307/5.822 ms at 1.
  At 1 the rig counter recorded 2,220,800 draws; at 0 the original renderer branch is used.
  This compares different models and rendering layers, so it does not establish a speedup for the
  same image. No walking/combat cost, allocation profile, screenshots or pixel equality comparison
  was collected. Dedicated reload and late join with two clients were tested separately in
  [M15](meritve/2026-11-14-armies-m15.md). No packaged pair or real modpack was tested.
  Rigs omit the normal armour, held-item and CNPC-part layers; `steve`/`legionary` skins need 64×64.
  The switch stays 0 by default. [Measurement and limits](meritve/2026-11-16-M16.5-cena-rig.md).
- **Client compatibility matrix passed in all four cells on a dev pair** (Q436): rework on both sides on
  an integrated and a dedicated server, an original client on a rework dedicated server, and a rework
  client on an original dedicated server. Login sync, dialog/quest clicks, trader, bank, skin download
  failure, resource reload, mail to an offline player and relogin all pass. This covers default settings
  only (`RwArmies=0`), one offline player and a few close NPCs, on a dev client and not a packaged
  client (Q22). Mixed pairs with features switched on were not run. An original client on a server at
  `RwArmies=1` was not run on the final code; Forge refused it for the staff entry in an earlier run,
  so expect a refusal. An original client on a dedicated server can miss the CustomNPCs login sync (an
  original bug, fixed only in the rework client; the harness asked for one extra sync there). Mail
  cannot be sent to a player who first joined after the server started until the next restart
  (original behaviour). Server-side original vs rework comparison passed only on a partial matrix
  (M10.1c, Q225).
- **Long-run stability:** a 4 h soak with 200 NPCs ran without a server fault (49/49 samples, p95
  MSPT 3.28 → 3.47 ms), but the heap after full GC grew 168 → 242 MB (+44 %). A later run with
  a locked world (M10.4, Q449) found the cause: the vanilla combat tracker of an NPC in endless
  combat (regenerating health, arenas) keeps every hit, about 24 MB/h with 80 fighters, the same
  as the original. The default `RwCombatEntryCap=64` keeps only the newest 64 hits per NPC.
  With that cap the heap stayed flat (0.15 MB/h, Q452), but older hits no longer count for the
  best attacker and death message. That run was stopped at 1.67 h of 2 h, on a dev server without
  a player, with N=64 only. `/rwdiag chunks` is a diagnostic tool only.
- **No real modpack test** (M10.3 blocked, Q1). OptiFine, shaders and Entity Culling are handled
  by fallbacks but were not checked in a full modpack; the client coremod in a packaged client was
  not tested.
- **All NPCs drawn together (M17, `RwNpcScene=1` by default).** In the owner's mod pack 200 NPCs with LOTR
  gear went from 101 to 253 FPS, in the dev client 200 with iron gear from 99 to 422 FPS (one RTX 3080, flat
  test world; the gain in a real world is smaller, because terrain and other mods take their share).
  Drawn the original way, so slower but correct: speech bubbles, elytra, stuck arrows, Armourer's Workshop
  skins and unknown layers or models of other mods; the client log names each reason once
  (`RWSCENE drawn the original way`). It needs OpenGL 3.3 with base instance and does not run with
  OptiFine or shader packs. Known differences: a title under the name stays visible in front of NPCs
  behind it, blinking moves in steps of 1/16, enchantment glint can be up to 3 of 255 brighter, single
  edge pixels. Not tested on AMD or Intel graphics. Set `RwNpcScene=0` if anything looks wrong.
  [Evidence](meritve/2026-12-22-M17-skupni-izris-NPC.md).
- **Faster server tick (M18, on by default).** A fight of 1000 NPCs went from 13.75 to 7.90 ms per tick, 500 idle NPCs from
  2.10 to 1.92 ms (Ryzen 5 5600X, flat dev world, no players). Only the NPCs' own share gets faster; other mods, creatures and
  chunks take theirs, so the whole server gains less. It was not measured with players or in the owner's world. If another mod
  writes blocks past the game's own method, NPCs walking straight notice up to half a second later. A coremod patch that does not
  fit leaves that class original and logs `NOT patched`. To go back: `RwPathFollowCache=3`, `RwCrowdIndex=0`,
  `RwEntityTable=0`, `RwBlockReads=0`. [Evidence](meritve/2026-12-24-M18-hitrejsi-tick.md).
- **Without M17, armed and armoured NPCs are not faster (M14.5).** This applies with OptiFine or `RwNpcScene=0`. Batching (`RwNpcInstancing`) does not apply
  to NPCs with armour, held items or a mount. On one RTX 3080 dev client, 200 NPCs with iron armour,
  sword and shield took 11.1 ms per frame against 4.9 ms bare (armour ~3.5 ms, sword and shield
  ~2.6 ms). Two image-identical candidates were measured and rejected because the frame time did
  not change: batching their main model, and drawing held items from a display list. Instead you
  can switch on an equipment level of detail (client config, off by default because it changes the
  look): `RwGearLodStart=16` draws NPCs farther than 16 blocks without held items and shields;
  armour stays (`RwGearLodMode=1`, default since 13. 12.). `RwGearLodMode=2` also drops armour,
  which makes armies look unarmoured at ordinary distances. In the same scene this gave 8.7 ms
  (mode 1) and 5.1 ms (mode 2) per frame. GUI previews and impostors keep all equipment. A lower
  `RwImpostorStart` (for example 32) also helps. Armourer's Workshop and LagGoggles were not in
  these runs.
  [Evidence](meritve/2026-12-13-M14.5-oborozeni-npc.md).
- Performance: against the 5 Oct baseline 8 of 9 cells were faster, idle-500 p95 −92.9 %
  ([M10.2](meritve/2026-10-30-M10.2-baseline.md)); measured on a dev server, one machine.
- `RwPathResume`/`RwFlyLineOfSight` (P3, Q256): the flying corner and maze test courses pass
  6/6 only with **both** switches on; `RwPathResume` alone still fails the corner. The wider search
  (1024 nodes, once per stalled resume, ~0.8 ms) is flying only; walking NPCs keep the vanilla
  200-node limit. Cost in flying combat with the wider search was not measured. With both switches
  on, the wall course also passes 6/6 in every phase (Q457): a flying NPC that the original move
  helper stops at the edge of an obstacle flies via an elbow (straight up or across first).
- Baritone backend (`RwNavBackend`, P8, [note](meritve/2026-11-03-P8-baritone-cena.md)): at 2000 NPCs with an
  unreachable target, MSPT 87.5 → 65.8 ms (TPS 11.4 → 15.1, still below 20); in combat 43.9 → 41.5 ms
  (p99 58.7 → 60.8). Live heap after full GC is higher: +157 MB after the unreachable test, +449 MB after
  both tests in one server; the library keeps about 213 settings objects per NPC created, which may not be
  released when NPCs are removed (not proven). One run on one machine; capacity is not promised.
- Formations (P4, Q257): on the door and open test courses all 8 slots are filled (door 101 ticks,
  open 40), one path search per squad, no stuck members, member lag ≤ 1.1 blocks. Members do not
  all end within 2 blocks of the goal and the squad is wider than 6 blocks at a 1-block door; this
  is the legion shape, not a fault. One test run, one scene; the manual in-game checks (F1–F12)
  were not done. M4.14d (8. 12., [note](meritve/2026-12-08-M4.14d-potrditev.md)) confirms on the
  current code that members follow the squad's shared path through the door: one search, no
  stuck members, done in 100 ticks (limit 246). Same scene and squad size (8) only.
  M4.14c (8. 12., [note](meritve/2026-12-08-M4.14c-cena-formacij.md)) fixes distant anchor
  requests with bounded legs found by the real navigator; the final command goal stays unchanged.
  One flat-world idle/march pair per size gives march p95 1.3107 ms (50 members) and 3.4079 ms
  (200), including movement and chunk loading. Every member advances; the 200-member run also
  has pauses and 90 stuck events. Constants stay unchanged; this does not establish smooth
  movement, final arrival at 512 blocks, natural-terrain performance or a maximum supported size.
- `RwPathFollowSoft` (M4.13, default 0, `/rwpath mehko 0|1`,
  [note](meritve/2026-12-08-M4.13-mehko-sledenje.md)): walking NPCs follow their path point to
  point as in 1.21.1 instead of cutting corners, without reading blocks; doors and danger points
  are never skipped. In one 500-NPC fight path following dropped from 33.6 % to 0.9 % of the tick
  (one run, not a promised speed-up). On the door course 6 of 8 NPCs got through instead of 1;
  on the open course they arrive later (median +40 ticks) and spread wider, because vanilla paths
  are staircase-shaped. Not tested with opening doors, swimming or long army marches.
- **Ground diagonals (M4.11)** are still unimplemented. The
  [completed research](raziskave/M4.11.0-kopenske-diagonale.md) shows that vanilla
  does not offer diagonal neighbours on ordinary flat ground; changing the cost alone
  would leave those paths unchanged. Safe neighbours and a matching search metric are
  planned behind a new switch defaulting to 0; no new setting is available yet.
- `RwAnimHooks` (P7a, [note](meritve/2026-11-01-P7a-dnevnik-animacij.md)): every action start, clip
  event and stop is now reported in order, also several in one tick and a stop in the tick of an event;
  `RwAnimHooks=2` adds walk/idle/death (server-side script calls only). Tested on a packaged server with
  `customnpcentities` 0.7.0 only; if that mod's class does not match, the hooks stay off with an error.
  The end of death is reported at respawn; removing an NPC calls no hook.
- `blendTo(clip, ticks)` (P7b, [note](meritve/2026-11-01-P7b-blendto.md)): needs `RwAnimHooks>=1` on the
  server (otherwise it returns false) and on the client (otherwise the clip starts without a transition).
  The pose moves linearly from the last drawn pose over 0–200 ticks; a new action interrupts, death is never
  blended. Tested on an integrated dev client only, not on a dedicated server or packaged client; a player
  who starts tracking the NPC mid-blend sees the plain clip; client cost not measured.
- `/npcanim reload` (P7c, [note](meritve/2026-11-01-P7c-reload.md)): needs `RwAnimHooks>=1`. Tested on
  a dev client with an integrated and a dev dedicated server and one player; packaged pairs not tested
  and cost not measured. A player who refuses or does not confirm within 10 s aborts the reload; a
  player joining later who cannot accept the files is disconnected. Not kept across a server restart.
- Java scripts (P5, Q263–Q268): `RwJavaClasspath=auto` and Java in the player/forge/block/door/item
  GUIs were tested on a packaged Forge server without other mods. Classes that other mods change
  with coremods or mixins are seen in their Forge form; no real modpack was tested (Q1).
- `RwFlightMode` now has a GUI (P6): Original/Hover selection, cloning and restart passed on an
  integrated dev client (137 checks). The 10 screenshots were reviewed, but the movement tutorial
  toast covers the new button; its label and bounds were checked by the GUI harness. Packaged
  and dedicated clients were not tested for P6. Momentum flight mode stays v2 and cannot be
  selected in the GUI; an existing NBT value of 2 is preserved.
- Armies (`RwArmies`, M11.1/M11.1b/M11.2/M11.3/M11.4/M11.8a/b, [note](meritve/2026-11-03-M11.1-register.md),
  [permissions](meritve/2026-11-03-M11.1b-dovoljenja.md), [clusters](meritve/2026-11-03-M11.2-grozdi-posnetek.md),
  [companies](meritve/2026-11-03-M11.3-cete.md), [swarm/stance](meritve/2026-11-03-M11.4-roj-drza.md)):
  short moves, passive swarm and combat return work for loaded ground members. An NPC without an army can be
  assigned only by an op or a script. Faction membership gives no rights. The full permissions matrix
  used stand-in players; staff deop/view/revoke was also tested
  with one real client. `members`, `list` and `info`
  count loaded NPCs only; after `remove`, NPCs in unloaded chunks keep the old name without effect.
  The register and permissions were tested on a dev dedicated server only. Clusters and the snapshot were tested
  with one real dev client on a dev dedicated server, not on integrated or packaged pairs. The
  [staff GUI](meritve/2026-11-03-M11.8a-palica.md) passed assignment, bulk assignment of 3, aiming,
  physical cluster movement/return, stop, current rights, restart and switch 0. Five PNGs were reviewed;
  a tutorial toast partly covers Refresh and long status text can be cut after two lines. Other resolutions,
  larger bulk groups, integrated/packaged staff pairs and difficult terrain were not tested. The
  [Permissions tab](meritve/2026-11-03-M11.8b-dovoljenja-gui.md) passed 101 checks with one real dev
  client and dev dedicated server, an offline grantee and five test cache profiles; no simultaneous
  grantors or integrated/packaged pair. Five PNGs were reviewed; tutorial partly covers the top row.
  Replies show three lines with wheel scrolling and are capped at 2000 characters (truncation marked).
  Multiple selected armies are not an atomic transaction. The ray's
  vanilla step limit may shorten its reach. The [bridge API v1](api/ARMY-BRIDGE-V1.md) is frozen
  (M11.7a): reflection contract, build and package passed, including 10 new unit tests. This package
  now has a Xaero adapter v0.1.9 (M11.7b): 83/83 unit/regression tests, build and reobf package passed,
  installed in six existing mods folders with old jars backed up. Live map, networked rights, ground resolution,
  online/offline and wrong-thread calls and production reflection remain untested. Since v0.1.11 a map target may be in an unloaded chunk (loaded or generated
  for the click, nearest safe surface within 8 blocks; not runtime-tested from the map); no cave/path safety guarantee, at most 256 markers/16 selected armies.
  After a restart the time of the last position can be older than the last time the army was seen;
  the position itself is kept.
  Movement was tested with 32 NPCs in four companies of 8, legion on flat ground, on a dev dedicated
  server without a client, including a restart mid-march. Column/ring have unit geometry checks only;
  larger companies and manual `/rwsquad` takeover were not tested. M11.4 proved one swarm of 8 after restart,
  six active passive samples, one real melee kill and return of all 8 to a legion company on flat ground,
  dev dedicated only. The combat target was assigned by the harness; natural enemy acquisition, multiple
  swarm companies and ranged/mounted/flying combat were not tested. Macro offsets keep a constant
  direction around turns. At most 2048 loaded members; no complete path means BLOCKED.
  [M11.5 long marches](meritve/2026-11-03-M11.5-dolg-pohod.md) now pass: 32 ground members in four companies
  walk at least 238 blocks to a 240-block goal with a restart, `NpcNavRange=32` and forced chunks.
  Legs keep company membership, offsets and direction; only the final leg anchors home. Each leg requests
  a real path within `min(24, NpcNavRange-8, FOLLOW_RANGE-8)` Manhattan blocks. A blocked intermediate point
  or a leg that does not reduce distance stops the march, even if a larger detour exists. This is not a global
  route planner. Long routes with 200, difficult terrain or multiple swarm companies remain untested.
  M11.9 edge cases passed on a dev dedicated server without a player, with forced chunks and one
  company of 8 per army on a short route: shallow water and a two-block throat arrive; a wide gap blocks without a
  fall; two deaths and a departure during a march leave five who arrive and hold; a world reload resumes the saved
  order. With companies, one member closed in stops the whole army as BLOCKED even when the other seven are at the goal.
  **[M11.12](meritve/2026-12-24-M11.12-lastni-vektorji.md) (24. 12. 2026) replaces companies, legs and lanes; the limits about
  them above and below are history.** What stays: in rocks or dense forest the formation at the goal is uneven (everybody takes
  the nearest safe ground), lines meet in a narrow gap, an enemy on a ledge without a way up can only be shot, flying and
  water NPCs do not march. The live map was checked in a real client with two armies of 200.
  [M11.11 `freeforall`](meritve/2026-11-11-M11.11-freeforall.md) removes that dependency: 199 scattered members crossed
  a wall with one 3-wide gap, a stepped hill, pillars and a pond to their own legion slots after a restart, while the
  walled-in member alone was reported blocked. Dev dedicated without a client, flat world with a built course and forced
  chunks; unloaded terrain, combat during the march, column/ring at the goal and the live map were not tested. It costs
  more than companies: march p95 15.2 ms against idle 7.1 ms with 200 (companies 10.75 against 6.42, another day).
  The route is still searched in bounded legs (turned up to ±90° when a leg fails); it is not a global planner.
  A far march passed too: 100 members walked to a target 600 blocks away in never generated flat terrain with no
  player, held only by the army's own chunk tickets (`RwArmyMaxMarches`, a free-for-all army may hold up to 400
  chunks); all 100 took their slot. Natural terrain far away and a restart during such a march were not tested.
  `ArmyApi.members` leaves out members that are dying or waiting to respawn (Q458). M11.6 travelling chunk tickets (`RwArmyMaxMarches`, accepted under the
  switch, Q355): at most that many armies hold tickets (members' chunks plus one ring, at most 49 chunks); further
  armies march without tickets and get no progress in unloaded chunks. M11.5 clears a stale member path before
  each new anchor request; the strict ticket regression now requires and proves ARRIVED after both unload
  and restart on flat ground (8/2/2 members, no player or diagnostic tickets). This separate short scene does
  not prove a 200-member long route through unloaded chunks. Tickets left by a crash
  are released only at the next world load; members more than about ±32 blocks from the others may be left
  behind. Tested only on a dev dedicated server on flat ground; no separate ticket cost was visible in M11.10. Rebuilding companies can change membership.
  [M11.10 cost](meritve/2026-11-03-M11.10-cena.md), one repetition on a dev dedicated server on flat ground: one army
  of 200 (25 companies) marching with new 28-block orders every 20 s costs server MSPT p95 10.75 ms and 72.7 MB/s
  allocation, against 6.42 ms and 50.4 MB/s for the same 200 idle NPCs (+67 % p95, +44 % allocation); no tick
  over 50 ms. With only M11.6 tickets loading the world: p95 9.70 ms. With a real client commanding 200 through the
  staff: server p95 10.22 ms and the army arrived. Combat, terrain, 50/500 and several armies were not measured.
  With M11.5, the final walkable metre uses the same move helper to reach the unchanged arrival radius;
  ordinary `/rwsquad` keeps its old behaviour. The 200-member short final leg now ARRIVED, with all 25 companies
  settled in the final log. New paired cost data (one repetition, same fixture and 60+180 s window): idle p95
  6.685 ms / 48.2 MB/s, march 10.748 ms / 74.1 MB/s, no tick over 50 ms. The active-company sample in the cost
  JSON is incomplete and is not a final settling check; the final company summaries are the evidence.
  The live Xaero map with an army must be checked by hand in a real modpack client.
- **Linked NPCs (`RwLinkedOwnFields`, off by default):** with 0 the original behaviour stays: every member takes the
  orientation and path index of the NPC edited last, and a member with a path gets the first point of its own path
  as its home, so it can walk there. With 1 a member with a path keeps these
  ([M13.1](meritve/2026-11-04-M13.1-povezani.md)), also after a world reload. Turning the switch on does not restore
  values that were already overwritten. Tested on a dev dedicated server without a player or the GUI;
  a chunk unloading while the server runs, rotation and `RwFlightMode` were not tested in the world.
  A member without a path keeps its home with 0 too, but takes the orientation.
- **Linked NPC groups (`RwLinkedGroups`, off by default):** with 1 a group passes on only its selected categories, and
  scripts are a new category, off by default ([M13.2](meritve/2026-11-04-M13.2-kategorije.md)). Tested with `/rwlinked` and script calls on a dev dedicated
  server: three members, then 200 for the budget. `advanced` and `transform` were checked only by key lists, scripts only in JS. Undo has one level.
  With `RwLinkedOwnFields=0`, linking still moves the home of a member with a path, as in the original; turn both on to
  keep it. Saving after the `scripts` category is turned off removes the scripts from the group, members keep theirs.
  Going from 1 back to 0 in the same world was not tested. Budget: 200 members got a change in 80 ticks at 50 per tick,
  about 91 µs each; server MSPT and client packets were not measured, and transfers when a chunk loads are not limited.
  The *Global → Linked NPCs* boxes and undo button ([M13.2b](meritve/2026-11-04-M13.2b-gui.md)) were tested with one real dev client, a dev
  dedicated server and two members; packaged and integrated pairs and several editors at once were not. With a server at 0
  the screen stays the original; a client at 0 with a server at 1 was not run. The server checks rights on every request.
  M13.3 fixes the stale display after rights are removed: a denied reply clears the previous group's boxes and loaded count.
- **Wand multiple selection ([M13.3](meritve/2026-11-04-M13.3-palica.md), `RwLinkedGroups`, off by default):**
  tested with one real dev client, a dev dedicated server and six NPCs: filter, same-name radius, selection, appearance copy,
  link, delete, reset, primary edit, rights removed, both sides at 0 and client 1/server 0. At most 1000 nearest loaded NPCs
  in the player's dimension are listed; group counts include only loaded members. Long footer text is shortened.
  Shift/Ctrl states were inserted by the harness; physical modifier keys, all copy categories, packaged/integrated
  pairs and simultaneous editors were not tested. Server MSPT, allocation and packet cost were not measured.
  The original tutorial overlay can cover the top right button. The original list can merge same-name rows at the same distance;
  the new list uses entity IDs.
- **Cloner "place as linked" and update message ([M13.4](meritve/2026-11-04-M13.4-kloner.md), `RwLinkedGroups`, off by default):**
  tested with one real dev client, a dev dedicated server and one group of three members: new and existing group from a
  local and a server clone, a member in a truly unloaded chunk (no forced chunks) that updates when loaded and after a
  restart while keeping its own home, orientation and path, rights removed with the cloner open, both sides at 0 and
  client 1/server 0. The message counts only loaded members. Packaged/integrated pairs, simultaneous editors and large
  groups were not tested; MSPT was not measured (one transfer about 0.6 ms as data).
- **100 linked NPCs ([M13.5](meritve/2026-11-04-M13.5-sto.md), `RwLinkedGroups`, off by default):** with one real dev client and a dev dedicated
  server, 100 placed NPCs were selected with *Same name*, linked with one action and all received an edit of one member;
  both sides at 0 kept the original list. All 100 were loaded and within the 32 block radius, with `RwLinkedOwnFields=0`.
  The M13 exit rests on separate scenarios: unloaded members, categories, undo and own fields were tested with a few members,
  not with 100. Packaged/integrated pairs and physical Shift/Ctrl were not tested; MSPT and packets were not measured.
  Saving one group rewrites the files of all groups (original behaviour).
- Removing a Linked NPC group at `RwLinkedGroups=0` keeps its file, so the group comes back after a restart (original
  bug, reproduced). At 1 the group file and its undo copy are deleted and the group stays gone after a restart (Q459;
  server side only, removal called from a script, one dev dedicated server).

- **Nearby model batching (`RwNpcInstancing=1` by default):** M14.2a draws twelve main
  parts in one call per NPC, preserving their place among the original layers and entities.
  It does not batch different NPCs together. One dev-client idle-200 scene passed all 200
  image comparisons (RGB difference at most 1/255); one idle-500 pair measured frame p95
  10.268 → 8.075 ms. M14.3a now preserves foreign program/VAO bindings in the same frame and
  deletes owned meshes/programs on reload/world unload even at 0: 28 native checks and ten
  image/state rows passed; one current idle-500 pair measured p95 10.077 → 8.200 ms.
  M14.3b1 keeps overlay/equipment/riding NPCs on the complete original path. Its 25 frozen
  whole-renderer fixtures passed 54 checks: poses, skins/light/fog/scale, bitwise special
  fallback, events/layers/names and GL state. One current idle-500 pair measured p95
  10.094 → 8.025 ms. Those frozen poses do not test live walking or combat AI.
  M14.3b2 adds 36 checks across 16 frozen image cases: M16 knight
  idle/walk/hurt/death, the CNPC GUI preview method and the baker render stage at eight
  angles retain bitwise original images. Full GUI interaction, rig networking, the complete
  atlas pipeline and shadows/fire remain outside that test. M14.3b3 verifies the live L1/L2
  handover, and M14.3b4 verifies injected program failures and recovery.
  M14.3b5 verifies real patrol/combat AI on one dev client/GPU: 212 images, 825
  interpolation probes and 3,377 world frames. A reproduced depth mismatch is fixed
  with explicit fused clip arithmetic; batching now requires GL 3.2 + ARB_gpu_shader5
  (GLSL 1.50 compatibility), otherwise it uses the original renderer. Required shader
  regressions passed; one current idle-500 pair measured p95 10.1121 → 7.9463 ms.
  M14.3b6 keeps URL skins on the complete original path during download, after success
  and after failure: 14 checks across six image cases passed with real loopback PNG/404,
  known skin references and ordinary batch recovery. This does not cover Internet
  timeouts or disk caching. M14.3b7 verifies the original renderer for MPM parts and
  unknown renderers. M14.3b8 verifies original rendering with OptiFine G5, including BSL.
  M14.4a measured p95 9.91 to 8.02 ms for 500 nearby idle NPCs on one dev client and GPU,
  with L1 off for that comparison. M14.4b enables batching by default after owner approval.
  [M14.2a evidence](meritve/2026-11-18-M14.2-en-izris.md),
  [M14.3a evidence](meritve/2026-11-18-M14.3a-GL-meja.md),
  [M14.3b1 evidence and limits](meritve/2026-11-18-M14.3b-celoten-izris.md),
  [M14.3b2 evidence and limits](meritve/2026-11-18-M14.3b2-konteksti.md),
  [M14.3b5 evidence and limits](meritve/2026-11-18-M14.3b5-hoja-boj.md),
  [M14.3b6 evidence and limits](meritve/2026-11-18-M14.3b6-url.md).

- Smart NPCs (`RwSmart`): they need NPC Baritone; the grappling hook is a way out when the way on foot fails or the goal is well above them, not
  part of route planning, so a long search comes first; they do not trade, enchant, brew or use machines of other mods; badly armed ones still die to creepers,
  skeletons and lava and start again from a wooden pickaxe; a team of ten that starts from nothing
  needs six to ten hours of game time for the dragon and has killed it only with `keepInventory` so far (once in one go, without any change of the mod on the way). A general needs ready-made ships with a helm in deep enough water, he builds none, and his men do not fire the ship's guns or fight at sea; a ship that is sunk on the way leaves its men swimming back to where they gathered; a general finds a target by name only while its land is loaded (else give him the place), his ordinary men cannot fight defenders of their own faction, and assassins do not open gates yet;
  a horse swims slowly (about 2 blocks a second) and does not go into houses or caves, there the rider walks. [Ships and cavalry](meritve/2026-12-25-M22.1-ladja-in-konjenica.md).
  [Evidence and limits](meritve/2026-12-25-M21-pametni-NPC.md).

- Slaves (`RwSlaves`): a plan is made for the ground as it is at that moment; what is built or dug there later is dug away or filled again. Chests and other containers in the
  way are left, so the plan has a gap there. They clear the natural trees on and right beside a lot. A plan has to be reachable from the open air: they do not tunnel to a drawing inside solid rock.
  A slave who finds no way for a while (mostly in an attic he has just closed) is lifted to his work.
  Keep the chests near the site: with long walks they are several times slower. Creepers can damage their work; the repair button (or `/slave build` again) mends it.
  A kept town is built the same on similar ground; where the ground differs it is laid out anew from the same wish. When something cannot be placed, the message at the end says how many blocks.
  Of the tile entities of a `.schematic` or `.nbt` only the colours of beds and banners, flowers in pots and heads are taken over, not the contents of chests or the texts of signs. [Evidence](meritve/2026-12-26-M26-suznji.md).

The full list of behaviour changes is in the [changelog](CHANGELOG.md) and in
[04-REGISTRI.md](04-REGISTRI.md#sprejete-spremembe-obnašanja).
