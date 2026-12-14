"""Write the Elza army clones (owner, 13. 12. 2026) as readable clone files for one clone tab.

    py -3 tools/clones/make_elza_army.py <server>/world/customnpcs/clones/11

Troops: winter pikemen (main infantry, `pikeman` rig: pike upright, lowered before the attack, thrust),
winter soldiers, berserkers, archers, crossbowmen and riders (snow orcs in ice Uruk gear), a dwarf troop,
ice magicians, an ice troll and an ice golem. The troop kinds follow the army of tab 5. Every snow orc picks
a random skin (and some a berserker helmet) the first time it spawns, so a spawned army is varied.
Pikemen, soldiers and spearmen wear their armour on the skin (no armour items, which lag in big armies).
Stats (owner, 14. 12. 2026): like the long-fighting armies of client tabs 4 and 6 (williams/svinjak/jug):
walking speed 3, health 80-250, melee 5-12 with 35-50 tick intervals, ranged 10-15. The rider rides an ice
skeleton horse in ice armour (RwCloneHorse Type "skeleton", customnpcs:mount, 100 HP); a clone horse dies with
its rider. All are in faction 2 (Aggressive), attack hostile factions, defend their faction and spawn at full
health. The Ice Golem is an iron golem model with an ice texture, the Ice Troll the troll rig.
Fallen troops leave a dead body on the ground (RwDeadBody; SpawnCycle 3: they never come back).
Needs the Rework jar with the LOTR gear (textures/entity/lotr, ice Uruk items) and RwAnimCore=1 for rigs.
"""
import json
import sys
from pathlib import Path

SNOW_ORCS = [f"customnpcs:textures/entity/lotr/snow_orc_{i}.png" for i in range(6)]
# Infantry wears its ice Uruk armour on the skin (owner 14. 12.: armour items lag in big armies; NPC armour
# items only drew, EntityNPCInterface.applyArmorCalculations ignores them). Skins 6 and 7: berserker helmet.
ARMORED_ORCS = [f"customnpcs:textures/entity/lotr/snow_orc_armored_{i}.png" for i in range(8)]
LOTR = "customnpcs:lotr/"


def t(kind, value):
    return {"type": kind, "value": value}


def item(slot, name):
    return {"slot": slot, "item": name, "count": 1, "damage": 0}


ICE_ARMOR = [item(0, LOTR + "ice_helmet_uruk"), item(1, LOTR + "ice_body_uruk"),
             item(2, LOTR + "ice_legs_uruk"), item(3, LOTR + "ice_boots_uruk")]


def lines(src):
    return src.strip("\n").split("\n") + [""]


VARIATION = """
// Spawn variation: every snow orc picks its own skin once (and some a berserker helmet).
var SKINS = %s;
function init(e) {
  var npc = e.npc, data = npc.getStoreddata();
  if (!data.has('elza_variant')) {
    var v = Math.floor(Math.random() * SKINS.length);
    data.put('elza_variant', v);
    npc.getDisplay().setSkinTexture(SKINS[v]);
    if (%s && Math.random() < 0.3) {
      npc.getInventory().setArmor(0, npc.getWorld().createItem('customnpcs:lotr/ice_helmet_uruk_berserker', 0, 1));
    }
    npc.updateClient();
  }
}
"""

PIKE = """
// Pike drill (pikeman rig): pike upright at rest and on the march; on a target it lowers the pike
// forward (pike_lower), advances with it levelled (pike_level), thrusts in reach (pike_thrust, 3.6 blocks)
// and raises it again when the fight is over. Damage comes from the thrust's hit event.
var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var cooldown = 0;
function engaged(npc) { var t = npc.getAttackTarget(); return t != null && t.isAlive(); }
function target(e) { var a = Animators.of(e.npc); if (a.getClip() != 'pike_level') { a.play('pike_lower'); } }
function tick(e) {
  var npc = e.npc, a = Animators.of(npc), clip = a.getClip();
  if (cooldown > 0) { cooldown -= 10; }
  if (!engaged(npc)) { if (clip == 'pike_level') { a.play('pike_raise'); } return; }
  if (clip == '' || clip == 'pike_raise') { a.play('pike_lower'); return; }
  var t = npc.getAttackTarget(), dx = t.getX() - npc.getX(), dz = t.getZ() - npc.getZ();
  if (Math.sqrt(dx * dx + dz * dz) < 3.6 && cooldown <= 0 && clip == 'pike_level') {
    a.play('pike_thrust');
    cooldown = 20;
  }
}
function animationEnd(e) {
  if (e.clip == 'pike_lower' || e.clip == 'pike_thrust') {
    var a = Animators.of(e.npc);
    if (engaged(e.npc)) { a.blendTo('pike_level', 4); } else { a.play('pike_raise'); }
  }
}
function meleeAttack(e) { e.setCanceled(true); }
"""

GIANT = """
// %s: the CustomNPCs swing is replaced by the rig's own blows (damage from their hit events).
var Animators = Java.type('noppes.npcs.rework.anim.Animators');
var ATTACKS = ['smash', 'sweep', 'backhand', 'smash', 'stomp'];
function tick(e) { if (Animators.of(e.npc).getClip() != '' && e.npc.getAttackTarget() != null) { e.npc.clearNavigation(); } }
function meleeAttack(e) {
  e.setCanceled(true);
  var a = Animators.of(e.npc);
  if (a.getClip() == '') { e.npc.clearNavigation(); a.play(ATTACKS[Math.floor(Math.random() * ATTACKS.length)]); }
}
"""


def ranged(damage, speed, size, delay, rng, sound, hit, effect=0, dur=0, amp=0, glows=0, render3d=1,
           physics=1, accuracy=80, area=0, trail=0):
    return {"pDamage": t("int", damage), "pSpeed": t("int", speed), "pSize": t("int", size),
            "pEffect": t("int", effect), "pDur": t("int", dur), "pEffAmp": t("int", amp),
            "pGlows": t("byte", glows), "pRender3D": t("byte", render3d), "pPhysics": t("byte", physics),
            "pArea": t("int", area), "pTrail": t("int", trail), "pImpact": t("int", 0), "pSpin": t("int", 0),
            "pStick": t("byte", 0), "pXlr8": t("byte", 0),
            "minDelay": t("int", delay), "maxDelay": t("int", delay + 20), "MaxFiringRange": t("int", rng),
            "Accuracy": t("int", accuracy), "AimWhileShooting": t("byte", 1), "FireRate": t("int", 5),
            "BurstCount": t("int", 1), "ShotCount": t("int", 1), "FiringSound": t("string", sound),
            "HitSound": t("string", hit), "FireIndirect": t("int", 0)}


def model_data(entity_class):
    """NpcModelData of a CustomNPCs NPC drawn with another entity's model (default parts, as CNPC writes them)."""
    part = {"NotShared": t("byte", 0), "ScaleX": t("float", 1.0), "ScaleY": t("float", 1.0), "ScaleZ": t("float", 1.0),
            "TransX": t("float", 0.0), "TransY": t("float", 0.0), "TransZ": t("float", 0.0)}
    return t("compound", {
        "ArmsConfig": t("compound", dict(part)), "BodyConfig": t("compound", dict(part)),
        "HeadConfig": t("compound", dict(part)), "LegsConfig": t("compound", dict(part)),
        "EntityClass": t("string", entity_class), "ExtraData": t("compound", {}),
        "Eyes": t("compound", {"BrowColor": t("int", 5982516), "BrowThickness": t("int", 4), "Color": t("int", 4210943),
                               "Glint": t("byte", 1), "Pattern": t("byte", 0), "PlayerTexture": t("byte", 0),
                               "PositionY": t("int", 1), "SkinColor": t("int", 11830381), "Type": t("byte", 0)}),
        "LegParts": t("compound", {"Color": t("int", 16777215), "Pattern": t("byte", 0), "PlayerTexture": t("byte", 0),
                                   "Type": t("byte", 0)}),
        "Parts": {"type": "list", "elementType": "end", "value": []}})


def clone(name, *, hp, dmg, interval, speed, texture, armor=(), weapons=(), rng=3, size=5, script="",
          rig=None, extra=None, frost=True):
    raw = {"SpawnCycle": t("int", 3), "HideBodyWhenKilled": t("byte", 0), "RwDeadBody": t("byte", 1),
           "PersistenceRequired": t("byte", 1),
           # Faction tab, as in every client army: attack hostile factions and defend their own faction.
           # Faction 2 (novadvantura "Aggressive", owner 14. 12.): an enemy army, like the frost army of tab 9.
           "AttackOtherFactions": t("byte", 1), "DefendFaction": t("byte", 1), "FactionID": t("int", 2),
           # Current health and the max-health attribute: without them a clone spawns with the default 20 HP
           # (Minecraft reads Health before CustomNPCs raises the max health; client clones store both).
           "Attributes": {"type": "list", "elementType": "compound", "value": [t("compound", {
               "Base": t("double", float(hp)), "Name": t("string", "generic.maxHealth")})]},
           "Health": t("float", float(hp))}
    if frost:  # melee frost: Slowness I for 2 s (CustomNPCs melee potion 5)
        raw.update({"PotionEffect": t("int", 5), "PotionDuration": t("int", 2), "PotionAmp": t("int", 0)})
    raw.update(extra or {})
    doc = {
        "$format": "customnpcs-readable-clone", "version": 1, "defaults": "cnpc-01oct19-v1",
        "entity": {"type": "customnpcs:customnpc"},
        "appearance": {"name": name, "texture": texture, "skinUrl": "", "skinSource": 0, "nameVisibility": 1,
                       "modelSize": size},
        "stats": {"maxHealth": hp, "meleeDamage": dmg, "attackInterval": interval, "attackRange": rng,
                  "aggroRange": 32, "respawnTime": 0, "healthRegen": 1},
        "ai": {"walkingSpeed": speed, "returnToStart": False, "directLineOfSight": True, "canSwim": True},
        "inventory": {"armor": list(armor), "weapons": list(weapons)},
        "scripts": {"language": "ECMAScript", "enabled": bool(script), "tabs": [{"sourceLines": lines(script)}] if script else []},
        "rig": rig or {},
        "advanced": {"role": 0},
        "extensions": {},
        "_nbt": {"raw": t("compound", raw)},
    }
    return doc


def orc(name, helmet_variation=True, skins=SNOW_ORCS, **kw):
    script = VARIATION % (json.dumps(skins), "true" if helmet_variation else "false") + kw.pop("script", "")
    return clone(name, texture=skins[0], script=script, **kw)


def infantry(name, **kw):
    """Snow orc in ice Uruk armour drawn on the skin, no armour items."""
    return orc(name, helmet_variation=False, skins=ARMORED_ORCS, **kw)


def troops():
    yield infantry("Winter Pikeman", hp=130, dmg=9, interval=45, speed=3, rng=3,
                   weapons=[item(0, LOTR + "ice_pike_uruk")], script=PIKE,
                   rig={"model": "pikeman", "idle": "idle", "walk": "walk", "hurt": "hurt", "death": "death"})
    yield infantry("Winter Soldier", hp=100, dmg=8, interval=40, speed=3,
                   weapons=[item(0, LOTR + "ice_scimitar_uruk"), item(2, LOTR + "shield_ice_uruk")])
    yield infantry("Winter Spearman", hp=110, dmg=8, interval=45, speed=3, rng=3,
                   weapons=[item(0, LOTR + "ice_spear_uruk"), item(2, LOTR + "shield_ice_uruk")])
    yield orc("Winter Berserker", helmet_variation=False, hp=180, dmg=12, interval=40, speed=3,
              armor=[item(0, LOTR + "ice_helmet_uruk_berserker"), item(1, LOTR + "ice_body_uruk"),
                     item(2, LOTR + "ice_legs_uruk")],
              weapons=[item(0, LOTR + "ice_scimitar_uruk_berserker")])
    yield orc("Winter Archer", hp=80, dmg=5, interval=35, speed=3, armor=ICE_ARMOR[:2],
              weapons=[item(0, LOTR + "ice_uruk_bow"), item(1, "minecraft:arrow")],
              extra=ranged(12, 10, 8, 40, 48, "minecraft:entity.arrow.shoot", "minecraft:entity.arrow.hit",
                           effect=5, dur=2))
    yield orc("Winter Crossbowman", hp=90, dmg=5, interval=35, speed=3, armor=ICE_ARMOR[:3],
              weapons=[item(0, LOTR + "ice_uruk_crossbow"), item(1, LOTR + "crossbow_bolt")],
              extra=ranged(15, 14, 8, 60, 40, "minecraft:entity.arrow.shoot", "minecraft:entity.arrow.hit",
                           effect=5, dur=3, accuracy=90))
    # Rider on an ice skeleton horse in ice armour (customnpcs:mount); the horse dies with its rider.
    yield orc("Winter Rider", hp=150, dmg=10, interval=40, speed=3, armor=ICE_ARMOR[:3],
              weapons=[item(0, LOTR + "ice_battleaxe_uruk")],
              extra={"RwCloneHorse": t("compound", {
                  "Type": t("string", "skeleton"),
                  "Texture": t("string", "customnpcs:textures/entity/lotr/ice_skeleton_horse.png"),
                  "Health": t("float", 100.0), "Armor": t("double", 8.0), "Speed": t("double", 0.275)})})
    dwarf_set = [item(0, LOTR + "helmet_dwarven"), item(1, LOTR + "body_dwarven"),
                 item(2, LOTR + "legs_dwarven"), item(3, LOTR + "boots_dwarven")]
    yield clone("Dwarf Warrior", hp=160, dmg=9, interval=45, speed=3, size=4, frost=False,
                texture="customnpcs:textures/entity/lotr/winter_dwarf_0.png", armor=dwarf_set,
                weapons=[item(0, LOTR + "axe_dwarven"), item(2, LOTR + "shield_dwarf")])
    yield clone("Dwarf Hammerer", hp=220, dmg=12, interval=50, speed=3, size=4, frost=False,
                texture="customnpcs:textures/entity/lotr/winter_dwarf_1.png",
                armor=[item(0, LOTR + "helmet_dwarven_silver"), item(1, LOTR + "body_dwarven_silver"),
                       item(2, LOTR + "legs_dwarven_silver"), item(3, LOTR + "boots_dwarven_silver")],
                weapons=[item(0, LOTR + "hammer_dwarven")])
    yield clone("Dwarf Crossbowman", hp=100, dmg=5, interval=35, speed=3, size=4, frost=False,
                texture="customnpcs:textures/entity/lotr/winter_dwarf_2.png", armor=dwarf_set[:2],
                weapons=[item(0, LOTR + "ice_uruk_crossbow"), item(1, LOTR + "crossbow_bolt")],
                extra=ranged(15, 14, 8, 50, 40, "minecraft:entity.arrow.shoot", "minecraft:entity.arrow.hit",
                             accuracy=90))
    spell = ("minecraft:entity.evocation_illager.cast_spell", "minecraft:block.glass.break")
    yield clone("Ice Magician", hp=80, dmg=5, interval=35, speed=3,
                texture="customnpcs:textures/entity/lotr/ice_mage_0.png",
                weapons=[item(0, "variedcommodities:frost_staff"), item(1, "variedcommodities:spell_ice")],
                extra=ranged(10, 12, 10, 40, 28, *spell, effect=5, dur=4, amp=1, glows=1, render3d=0, physics=0,
                             accuracy=90, trail=3))
    yield clone("Ice Archmage", hp=150, dmg=6, interval=35, speed=3,
                texture="customnpcs:textures/entity/lotr/ice_mage_1.png",
                weapons=[item(0, "variedcommodities:frost_staff"), item(1, "variedcommodities:spell_ice")],
                extra=ranged(14, 12, 14, 60, 32, *spell, effect=5, dur=5, amp=2, glows=1, render3d=0, physics=0,
                             accuracy=95, area=2, trail=3))
    yield clone("Ice Troll", hp=250, dmg=12, interval=45, speed=3, rng=4, size=8, script=GIANT % "Ice Troll",
                texture="customnpcs:textures/entity/humanmale/steve.png",
                rig={"model": "troll", "texture": "customnpcs:textures/entity/lotr/ice_troll.png", "scale": 0.5,
                     "idle": "idle", "walk": "walk", "hurt": "hurt", "death": "death"})
    # Ice Golem (owner 14. 12.: not a second troll, a smaller golem creature): the NPC takes the vanilla iron
    # golem model (CustomNPCs Display -> Model) with an ice iron golem texture from the LOTR gear, ~2.7 blocks.
    yield clone("Ice Golem", hp=250, dmg=12, interval=45, speed=3, rng=3, size=5,
                texture="customnpcs:textures/entity/lotr/ice_golem.png",
                extra={"Resistances": t("compound", {"Arrow": t("float", 0.5), "Explosion": t("float", 1.0),
                                                       "Knockback": t("float", 0.2), "Melee": t("float", 0.9)}),
                       "NpcModelData": model_data("net.minecraft.entity.monster.EntityIronGolem")})


if __name__ == "__main__":
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for doc in troops():
        path = out / (doc["appearance"]["name"] + ".json")
        path.write_text(json.dumps(doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print(path.name)
