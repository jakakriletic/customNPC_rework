# SaveGuard: entity duplication fix (12. 12. 2026)

Switch `RwSaveGuard` (default 1, 0 = original).

## Problem found in the novadvantura world

A scan of all 194,594 chunks found 5,382 extra copies of entities with an already used UUID.
Of these, 1,736 were CustomNPCs, with up to 444 copies of a single NPC in one chunk. The scan
also found 4,343 CustomNPCs projectiles, 1,506 of them stuck in one chunk.

## Causes

1. `EntityCustomNpc.writeToNBTOptional` called `writeToNBTAtomically`, which skips the vanilla
   `!isRiding()` check. An NPC in a boat or on a horse was written twice: by the vehicle (`Passengers`)
   and by its chunk as a free entity. Every reload added one more copy.
2. In vanilla 1.12, `WorldServer.canAddEntity` refuses a UUID duplicate ("Keeping entity ... that already
   exists"), but the refused copy stays in `Chunk.entityLists` and is written again on every save.
   Once a duplicate exists, it never goes away.
3. `EntityProjectile` stored `inTile` as a byte and did not save `ticksInGround`/`ticksInAir`. A projectile
   stuck in a block whose stored block no longer matched reset `ticksInAir` every tick and never
   despawned.

## Fix

- `rework/entity/SaveGuard`: an NPC riding a live vehicle that lists it is not written by its chunk.
  The world does not write a copy it refused. On `ChunkEvent.Load` (after `loadEntities`), refused or
  dead copies are removed from the chunk lists, for all entity types, so existing worlds heal themselves.
- `EntityCustomNpc` and `EntityProjectile` were moved to `src/patch` from `reference-src`. Only CFR
  reconstruction errors were fixed. `javap` signatures match the original; besides the new fields
  `rwLife`/`RW_MAX_LIFE`, the member access sequence differs only by the intended additions.
- Projectile: `RwLife` (counts loaded server ticks, persistent; despawns at 6000), `RwInTile` (registry
  name), `RwTicksInGround`, `RwTicksInAir`.

## Verification

- `test`: 974/974 PASS. `testOriginal` failures in `ArmyEngageTest`/`GuiArmyStaffTextTest` already
  exist on HEAD 808a99b (rework classes, not part of the original).
- Real Forge 14.23.5.2855 server, only this JAR, copy of the pre-cleanup region `r.-1.-3`
  (chunk -11,-94: 888 NPCs, 3 UUIDs, boat with 2 NPC passengers):
  - run 1: `Removed 886 refused duplicate entities from chunk -11,-94`. After save: boat + 2 NPC
    passengers, no free copies.
  - run 2: 0x "Keeping entity", 0 removals. The state is stable and does not grow.
- Region `r.6.0` (chunk 217,28: 1,506 stuck projectiles, `inTile` = `minecraft:log`): `RwLife` is
  300 after the first run (vanilla stops entity ticks after 300 idle ticks with no players) and 600
  after the second. The counter survives a reload. 0 exceptions.
