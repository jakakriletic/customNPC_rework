"""Write the Elza army clones (owner, 13. 12. 2026) as readable clone files for one clone tab.

    py -3 tools/clones/make_elza_army.py <server>/world/customnpcs/clones/11

Troops: winter pikemen (main infantry, ice Uruk pikes),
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
Rework 26. 12. 2026 (owner): every troop has a job, and what it needs for a battle of armies (docs M19) as soon as it
gets an army name; the clones themselves carry none. Pikemen have no rig and no script that
swings for them any more, or their blows in a battle would be lost. Only the Ice Troll keeps a scripted blow. Resistances: CustomNPCs multiplies by (2 - value): 1 = normal, 2 = immune, below 1 = weak.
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


def tough(melee=1.0, arrow=1.0, knock=1.0, explosion=1.0):
    """1 = normal, 1.5 = half, 2 = none of it."""
    return {"Resistances": t("compound", {"Melee": t("float", melee), "Arrow": t("float", arrow),
                                          "Knockback": t("float", knock), "Explosion": t("float", explosion)})}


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

RAGE = """
// Berserker rage: once, below 40 % health, he strikes harder and faster and runs.
function damaged(e) {
  var npc = e.npc, data = npc.getStoreddata();
  if (data.has('elza_rage') || npc.getHealth() - e.damage > npc.getMaxHealth() * 0.4) { return; }
  data.put('elza_rage', 1);
  var melee = npc.getStats().getMelee();
  melee.setStrength(melee.getStrength() + 4);
  melee.setDelay(Math.max(20, melee.getDelay() - 12));
  npc.getAi().setWalkingSpeed(5);
  npc.getWorld().playSoundAt(npc.getPos(), 'minecraft:entity.polar_bear.warning', 1.5, 0.7);
}
"""

BLESSING = """
// Archmage: with every spell the frost mends the three most wounded of his own within 12 blocks.
var NPCS = 2;
function rangedLaunched(e) {
  var npc = e.npc, near = npc.getWorld().getNearbyEntities(npc.getPos(), 12, NPCS), hurt = [], own = npc.getFaction().getId();
  for (var i = 0; i < near.length; i++) {
    var o = near[i];
    if (o.isAlive() && o.getFaction().getId() == own && o.getHealth() < o.getMaxHealth()) { hurt.push(o); }
  }
  hurt.sort(function (a, b) { return a.getHealth() / a.getMaxHealth() - b.getHealth() / b.getMaxHealth(); });
  for (var k = 0; k < hurt.length && k < 3; k++) {
    hurt[k].setHealth(Math.min(hurt[k].getMaxHealth(), hurt[k].getHealth() + 8));
    npc.getWorld().spawnParticle('snowshovel', hurt[k].getX(), hurt[k].getY() + 1, hurt[k].getZ(), 0.3, 0.6, 0.3, 0.02, 12);
  }
}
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
           physics=1, accuracy=80, area=0, trail=0, burst=1):
    return {"pDamage": t("int", damage), "pSpeed": t("int", speed), "pSize": t("int", size),
            "pEffect": t("int", effect), "pDur": t("int", dur), "pEffAmp": t("int", amp),
            "pGlows": t("byte", glows), "pRender3D": t("byte", render3d), "pPhysics": t("byte", physics),
            "pArea": t("int", area), "pTrail": t("int", trail), "pImpact": t("int", 0), "pSpin": t("int", 0),
            "pStick": t("byte", 0), "pXlr8": t("byte", 0),
            "minDelay": t("int", delay), "maxDelay": t("int", delay + 20), "MaxFiringRange": t("int", rng),
            "Accuracy": t("int", accuracy), "AimWhileShooting": t("byte", 1), "FireRate": t("int", 5),
            "BurstCount": t("int", burst), "ShotCount": t("int", 1), "FiringSound": t("string", sound),
            "HitSound": t("string", hit), "FireIndirect": t("int", 0), "DistanceToMelee": t("int", 3)}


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
          rig=None, extra=None, frost=True, knockback=0, resist=None):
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
    raw.update(tough(**(resist or {})))
    raw.update(extra or {})
    doc = {
        "$format": "customnpcs-readable-clone", "version": 1, "defaults": "cnpc-01oct19-v1",
        "entity": {"type": "customnpcs:customnpc"},
        "appearance": {"name": name, "texture": texture, "skinUrl": "", "skinSource": 0, "nameVisibility": 1,
                       "modelSize": size},
        "stats": {"maxHealth": hp, "meleeDamage": dmg, "attackInterval": interval, "attackRange": rng, "knockback": knockback,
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
    # The wall: pikes hold, soldiers and spearmen with shields fight beside them.
    yield infantry("Winter Pikeman", hp=140, dmg=10, interval=45, speed=3, rng=4, resist=dict(knock=1.6),
                   weapons=[item(0, LOTR + "ice_pike_uruk")])
    yield infantry("Winter Soldier", hp=130, dmg=9, interval=38, speed=3, resist=dict(melee=1.1, arrow=1.35, knock=1.3),
                   weapons=[item(0, LOTR + "ice_scimitar_uruk"), item(2, LOTR + "shield_ice_uruk")])
    yield infantry("Winter Spearman", hp=130, dmg=9, interval=42, speed=3, rng=4, resist=dict(arrow=1.35, knock=1.3),
                   weapons=[item(0, LOTR + "ice_spear_uruk"), item(2, LOTR + "shield_ice_uruk")])
    # Breaks the line: heavy axe, no shield, rages when badly hurt.
    yield orc("Winter Berserker", helmet_variation=False, hp=190, dmg=12, interval=40, speed=3, knockback=1,
              resist=dict(knock=1.5), script=RAGE,
              armor=[item(0, LOTR + "ice_helmet_uruk_berserker"), item(1, LOTR + "ice_body_uruk"),
                     item(2, LOTR + "ice_legs_uruk")],
              weapons=[item(0, LOTR + "ice_battleaxe_uruk")])
    # Behind the line: archers quick and far, crossbowmen slow and hard. Closer than 3 blocks they use their hands.
    yield orc("Winter Archer", hp=90, dmg=6, interval=35, speed=3, armor=ICE_ARMOR[:2],
              weapons=[item(0, LOTR + "ice_uruk_bow"), item(1, "minecraft:arrow")],
              extra=ranged(12, 12, 8, 35, 48, "minecraft:entity.arrow.shoot", "minecraft:entity.arrow.hit",
                           effect=5, dur=2, accuracy=85))
    yield orc("Winter Crossbowman", hp=110, dmg=6, interval=35, speed=3, armor=ICE_ARMOR[:3],
              weapons=[item(0, LOTR + "ice_uruk_crossbow"), item(1, LOTR + "crossbow_bolt")],
              extra=ranged(16, 16, 8, 60, 42, "minecraft:entity.arrow.shoot", "minecraft:entity.arrow.hit",
                           effect=5, dur=3, accuracy=92))
    # Rider on an ice skeleton horse in ice armour (customnpcs:mount); the horse dies with its rider.
    yield orc("Winter Rider", hp=180, dmg=12, interval=40, speed=3, armor=ICE_ARMOR[:3], knockback=1,
              resist=dict(arrow=1.2, knock=1.5), weapons=[item(0, LOTR + "ice_battleaxe_uruk")],
              extra={"RwCloneHorse": t("compound", {
                  "Type": t("string", "skeleton"),
                  "Texture": t("string", "customnpcs:textures/entity/lotr/ice_skeleton_horse.png"),
                  "Health": t("float", 150.0), "Armor": t("double", 10.0), "Speed": t("double", 0.275)})})
    # Dwarves: slow to die, hard to move.
    dwarf_set = [item(0, LOTR + "helmet_dwarven"), item(1, LOTR + "body_dwarven"),
                 item(2, LOTR + "legs_dwarven"), item(3, LOTR + "boots_dwarven")]
    yield clone("Dwarf Warrior", hp=180, dmg=10, interval=42, speed=3, size=4, frost=False,
                resist=dict(melee=1.15, arrow=1.4, knock=1.8),
                texture="customnpcs:textures/entity/lotr/winter_dwarf_0.png", armor=dwarf_set,
                weapons=[item(0, LOTR + "axe_dwarven"), item(2, LOTR + "shield_dwarf")])
    yield clone("Dwarf Hammerer", hp=240, dmg=13, interval=50, speed=3, size=4, frost=False, knockback=2,
                resist=dict(melee=1.15, arrow=1.2, knock=2.0),
                texture="customnpcs:textures/entity/lotr/winter_dwarf_1.png",
                armor=[item(0, LOTR + "helmet_dwarven_silver"), item(1, LOTR + "body_dwarven_silver"),
                       item(2, LOTR + "legs_dwarven_silver"), item(3, LOTR + "boots_dwarven_silver")],
                weapons=[item(0, LOTR + "hammer_dwarven")])
    yield clone("Dwarf Crossbowman", hp=120, dmg=6, interval=35, speed=3, size=4, frost=False,
                resist=dict(arrow=1.2, knock=1.8),
                texture="customnpcs:textures/entity/lotr/winter_dwarf_2.png", armor=dwarf_set[:2],
                weapons=[item(0, LOTR + "ice_uruk_crossbow"), item(1, LOTR + "crossbow_bolt")],
                extra=ranged(16, 16, 8, 55, 42, "minecraft:entity.arrow.shoot", "minecraft:entity.arrow.hit",
                             accuracy=92))
    # Magic slows what it hits. No area: an explosion would slow their own men and break blocks (mobGriefing).
    spell = ("minecraft:entity.evocation_illager.cast_spell", "minecraft:block.glass.break")
    yield clone("Ice Magician", hp=100, dmg=6, interval=35, speed=3,
                texture="customnpcs:textures/entity/lotr/ice_mage_0.png",
                weapons=[item(0, "variedcommodities:frost_staff"), item(1, "variedcommodities:spell_ice")],
                extra=ranged(12, 14, 10, 40, 30, *spell, effect=5, dur=4, amp=1, glows=1, render3d=0, physics=0,
                             accuracy=92, trail=3))
    yield clone("Ice Archmage", hp=200, dmg=8, interval=35, speed=3, script=BLESSING, resist=dict(melee=1.2, arrow=1.3, knock=1.5),
                texture="customnpcs:textures/entity/lotr/ice_mage_1.png",
                weapons=[item(0, "variedcommodities:frost_staff"), item(1, "variedcommodities:spell_ice")],
                extra=ranged(10, 14, 14, 60, 34, *spell, effect=5, dur=5, amp=2, glows=1, render3d=0, physics=0,
                             accuracy=95, trail=3, burst=3))
    # Two giants (the owner's own trolls and giants have 350-400 health).
    yield clone("Ice Troll", hp=350, dmg=20, interval=45, speed=3, rng=4, size=8, script=GIANT % "Ice Troll",
                resist=dict(arrow=1.2, knock=2.0),
                texture="customnpcs:textures/entity/humanmale/steve.png",
                rig={"model": "troll", "texture": "customnpcs:textures/entity/lotr/ice_troll.png", "scale": 0.5,
                     "idle": "idle", "walk": "walk", "hurt": "hurt", "death": "death"})
    # Ice Golem (owner 14. 12.: not a second troll, a smaller golem creature): the NPC takes the vanilla iron
    # golem model (CustomNPCs Display -> Model) with an ice iron golem texture from the LOTR gear, ~2.7 blocks.
    yield clone("Ice Golem", hp=350, dmg=20, interval=45, speed=3, rng=3, size=5, knockback=2,
                resist=dict(melee=1.1, arrow=1.6, knock=2.0, explosion=1.5),
                texture="customnpcs:textures/entity/lotr/ice_golem.png",
                extra={"NpcModelData": model_data("net.minecraft.entity.monster.EntityIronGolem")})


if __name__ == "__main__":
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for doc in troops():
        path = out / (doc["appearance"]["name"] + ".json")
        path.write_text(json.dumps(doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print(path.name)
