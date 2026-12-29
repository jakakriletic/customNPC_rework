"""Rework the owner's armies (tabs 3-8 of his client clones), 28. 12. 2026.

    py -3 tools/clones/make_vojske.py <old clones folder (a copy)> <out folder>

Writes only what is new or changed: 5, 6, 7, 8 (reworked in place, same names), 10 (his empire), 12 (Albert's knights,
the Romans of the South, the slave army), 13 (Wall City, moved from 8 as it is), 19 (Peklenska garda).
A reworked clone keeps its look: skin, Armourer's Workshop outfit and body scales come from the old file.
Every soldier: full health at spawn, stays dead, leaves a body (RwDeadBody instead of the old script that spawned
a "body" clone), attacks hostile factions and defends his own. Riders carry RwCloneHorse: horse and man are one.
Weapons decide the drill of a battle of armies (rework/battle/Arms): pikes in front, shields, heavy arms, bows behind.
Resistances: 1 = normal, 1.5 = half, 2 = immune.
"""
import copy
import json
import sys

from pathlib import Path

OLD, OUT = Path(sys.argv[1]), Path(sys.argv[2])
SKIN = "customnpcs:textures/entity/npc_war_skin_pack_new_format/%s_newformat.png"
CLOAK = "customnpcs:textures/entity/npc_war_skin_pack_cloaks/%s.png"
HORSE = "customnpcs:textures/rig/vojske/%s.png"
SW, SS, MA, VC, LO, MC = ("spartanweaponry:", "spartanshields:", "magistuarmory:", "variedcommodities:", "customnpcs:lotr/", "minecraft:")
PACK = Path(__file__).resolve().parents[2] / "rig_src/examples/creatures/teptac"
OGRE = Path(__file__).resolve().parents[2] / "rig_src/examples/rigs/orjak"      # its rig files belong in customnpcs/rigs of the server and the client
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")
# Skins from novask.in are gone (403): such a man stood there as Steve. Each gets one of the installed skins.
HUMAN = "customnpcs:textures/entity/humanmale/%s.png"
LOST = {"4869263425": "gothic_knight", "1688883083": "medieval_warrior1", "2781273065": "faraam_armor", "troll-dude": "customnpcs:textures/entity/orcmale/strandedorc.png", "4074533162": "katarin",
        "4151533270": "bandit4", "1486863410": "wulfrik_the_wanderer", "5225823444": "kingdom_of_france7", "1636663216": "lithuania1", "5819733489": "knight11",
        "5087453417": "marauder6", "3776973037": "marauder2", "5081703053": "battle_priest", "4748615531888640": "sparta1", "5328824292": HUMAN % "villagersteve2",
        "5463693776": "noble1", "3573663249": "king1", "5588083120": "saxon_warrior1", "3549183368": "marauder4", "3613393035": "ashina1", "4806264518": "ice_knight1"}
written = {}


def t(kind, value):
    return {"type": kind, "value": value}


def item(slot, name, tag=None):
    out = {"slot": slot, "item": name, "count": 1, "damage": 0}
    if tag:
        out["_nbt"] = {"raw": t("compound", {"tag": tag})}
    return out


def hold(right, left=None, ammo=None):
    return [item(s, n) if isinstance(n, str) else dict(n, slot=s) for s, n in ((0, right), (1, ammo), (2, left)) if n]


def banner(base, *patterns):
    """A banner in the left hand, which stands on the back of its bearer; colours as banner dye numbers (0 black, 1 red, 4 blue, 7 light grey, 11 yellow, 15 white)."""
    return dict(item(2, MC + "banner", t("compound", {"BlockEntityTag": t("compound", {
        "Base": t("int", base), "Patterns": {"type": "list", "elementType": "compound", "value": [
            t("compound", {"Pattern": t("string", p), "Color": t("int", c)}) for p, c in patterns]}})})), damage=base)


# ---------------------------------------------------------------- scripts
VARIETY = """
// Every man picks his own look and arms once, when he first appears.
var SKINS = %s, ARMS = %s, SHIELDS = %s;
function init(e) {
    var npc = e.npc, data = npc.getStoreddata(), w = npc.getWorld();
    if (data.has('videz')) { return; }
    data.put('videz', 1);
    function any(a) { return a[Math.floor(Math.random() * a.length)]; }
    if (SKINS.length) { npc.getDisplay().setSkinTexture(any(SKINS)); }
    if (ARMS.length) { npc.getInventory().setRightHand(w.createItem(any(ARMS), 0, 1)); }
    if (SHIELDS.length) { npc.getInventory().setLeftHand(w.createItem(any(SHIELDS), 0, 1)); }
    npc.updateClient();
}
"""

RAGE = """
// Once, below %d %% health: he stops caring, hits harder and faster and runs at them.
function damaged(e) {
    var npc = e.npc, data = npc.getStoreddata(), left = npc.getHealth() - e.damage;
    if (left <= 0 || left > npc.getMaxHealth() * %.2f || data.has('bes')) { return; }
    data.put('bes', 1);
    var melee = npc.getStats().getMelee();
    melee.setStrength(melee.getStrength() + %d);
    melee.setDelay(Math.max(18, melee.getDelay() - 14));
    npc.getAi().setWalkingSpeed(5);
    npc.getWorld().playSoundAt(npc.getPos(), '%s', 1.2, %.1f);
}
"""

LEADER = """
// He holds the men together: while he stands in a fight, his own within %d blocks get %s every 8 seconds.
var REACH = %d, EFFECT = %d, LEVEL = %d, HEAL = %d, ticks = 0;
function tick(e) {
    var npc = e.npc;
    if (++ticks %% 16 != 0 || npc.getAttackTarget() == null) { return; }
    var near = npc.getWorld().getNearbyEntities(npc.getPos(), REACH, 2), own = npc.getFaction().getId(), helped = 0;
    for (var i = 0; i < near.length && helped < 16; i++) {
        var o = near[i];
        if (!o.isAlive() || o.getFaction().getId() != own) { continue; }
        helped++;
        o.addPotionEffect(EFFECT, 9, LEVEL, false);
        if (HEAL > 0 && o.getHealth() < o.getMaxHealth()) {
            o.setHealth(Math.min(o.getMaxHealth(), o.getHealth() + HEAL));
            npc.getWorld().spawnParticle('happyVillager', o.getX(), o.getY() + 1.4, o.getZ(), .3, .4, .3, 0, 4);
        }
    }
    if (helped > 1) { npc.getWorld().playSoundAt(npc.getPos(), '%s', 1.5, %.1f); }
}
"""

FIREBRAND = """
// What he hits burns.
function meleeAttack(e) { if (e.target != null) { e.target.setBurning(%d); } }
"""

GENERAL = """
// General of the hellguard: every ten seconds in a fight a ring of fire bursts from the ground around him.
var EVERY = 200, REACH = 6, DAMAGE = 14, next = 0, ring = 0;
function enemy(npc, o) {
    if (o.getUUID() == npc.getUUID() || !o.isAlive()) { return false; }
    if (o.getType() == 1) { return npc.getFaction().playerStatus(o) < 0; }
    if (o.getType() == 2) { return npc.getFaction().hostileToNpc(o) || o.getFaction().hostileToNpc(npc); }
    return false;
}
function tick(e) {
    var npc = e.npc, now = npc.getWorld().getTotalTime(), foe = npc.getAttackTarget();
    if (foe == null || now < next) { return; }
    var x = foe.getX() - npc.getX(), z = foe.getZ() - npc.getZ();
    if (x * x + z * z > REACH * REACH) { return; }
    next = now + EVERY;
    ring = 0;
    npc.getWorld().playSoundAt(npc.getPos(), 'minecraft:entity.blaze.ambient', 2, .5);
    npc.getWorld().spawnParticle('lava', npc.getX(), npc.getY() + .3, npc.getZ(), .8, .2, .8, 0, 24);
    npc.getTimers().forceStart(9, 16, false);
}
function timer(e) {
    if (e.id != 9) { return; }
    var npc = e.npc, w = npc.getWorld(), r = 1.5 + ring * 1.5, n = 10 + ring * 6;
    for (var i = 0; i < n; i++) {
        var a = i * 2 * Math.PI / n;
        w.spawnParticle('flame', npc.getX() + Math.cos(a) * r, npc.getY() + .2, npc.getZ() + Math.sin(a) * r, .1, .5, .1, .04, 3);
    }
    if (ring == 0) {
        w.playSoundAt(npc.getPos(), 'minecraft:entity.generic.explode', 1.6, .7);
        var near = w.getNearbyEntities(npc.getPos(), REACH, 5);
        for (var k = 0; k < near.length; k++) {
            var o = near[k], x = o.getX() - npc.getX(), z = o.getZ() - npc.getZ();
            if (x * x + z * z > REACH * REACH || !enemy(npc, o)) { continue; }
            o.damage(DAMAGE);
            o.setBurning(5);
            o.knockback(2, Math.atan2(z, x) * 180 / Math.PI - 90);
        }
    }
    if (++ring < 4) { npc.getTimers().forceStart(9, 2, false); }
}
"""

HEALER = """
// Priest: every five seconds he mends the three most wounded of his own within 12 blocks.
var ticks = 0;
function tick(e) {
    if (++ticks % 10 != 0) { return; }
    var npc = e.npc, w = npc.getWorld(), near = w.getNearbyEntities(npc.getPos(), 12, 2), own = npc.getFaction().getId(), hurt = [];
    for (var i = 0; i < near.length; i++) {
        var o = near[i];
        if (o.isAlive() && o.getFaction().getId() == own && o.getHealth() < o.getMaxHealth()) { hurt.push(o); }
    }
    hurt.sort(function (a, b) { return a.getHealth() / a.getMaxHealth() - b.getHealth() / b.getMaxHealth(); });
    for (var k = 0; k < hurt.length && k < 3; k++) {
        hurt[k].setHealth(Math.min(hurt[k].getMaxHealth(), hurt[k].getHealth() + 18));
        w.spawnParticle('happyVillager', hurt[k].getX(), hurt[k].getY() + 1.2, hurt[k].getZ(), .3, .6, .3, 0, 8);
    }
}
"""


def variety(skins=(), arms=(), shields=()):
    return VARIETY % tuple(json.dumps(x) for x in ([s if ":" in s else SKIN % s for s in skins], list(arms), list(shields)))


def rage(under=50, more=3, sound="minecraft:entity.vindication_illager.ambient", pitch=0.8):
    return RAGE % (under, under / 100, more, sound, pitch)


def leader(what="strength", reach=14, effect=5, level=0, heal=0, sound="minecraft:entity.enderdragon.growl", pitch=1.6):
    return LEADER % (reach, what, reach, effect, level, heal, sound, pitch)


# ---------------------------------------------------------------- the clone itself
def raw(doc):
    return doc["_nbt"]["raw"]["value"]


def load(where):
    return json.loads((OLD / (where + ".json")).read_text(encoding="utf-8"))


def source(tab):
    return "\n".join(tab.get("sourceLines") or [])


def make(base, name=None, *, hp=None, dmg=None, interval=None, speed=3, rng=None, knock=None, size=None, faction=None,
         arms=None, armor=None, skin=None, cloak=None, title=None, script=None, keep=(), resist=None, shot=None, horse=None,
         no_outfit=(), outfit=None, helm=None, fire=False, scale=None, rig=None, boss=None, regen=None, frost=None):
    """A copy of the old clone `base` ("4/vojska") with the given changes; what is not given stays as it was."""
    doc = load(base)
    r, st, look = raw(doc), doc["stats"], doc["appearance"]
    if name:
        look["name"] = name
    for key, value in (("maxHealth", hp), ("meleeDamage", dmg), ("attackInterval", interval), ("attackRange", rng), ("knockback", knock), ("healthRegen", regen)):
        if value is not None:
            st[key] = value
    st["respawnTime"] = 0
    st["aggroRange"] = max(32, min(48, st.get("aggroRange", 32)))
    ai = doc["ai"]
    if speed is not None:
        ai["walkingSpeed"] = speed
    ai.update(returnToStart=False, canSwim=True)
    if size:
        look["modelSize"] = size
    if skin:
        look.update(texture=SKIN % skin if ":" not in skin else skin, skinUrl="", skinSource=0)
    for lost, found in LOST.items():
        if lost in (look.get("skinUrl") or ""):
            look.update(texture=found if ":" in found else SKIN % found, skinUrl="", skinSource=0)
    if cloak:
        look["cloakTexture"] = CLOAK % cloak
    if title:
        look["title"] = title
    if boss is not None:
        look["bossBar"], look["bossColor"] = boss
    if arms is not None:
        doc["inventory"]["weapons"] = arms
    if armor is not None:
        doc["inventory"]["armor"] = [item(i, n) for i, n in enumerate(armor) if n]
        r.pop("ArmorItems", None)
    if fire:
        st["immuneToFire"] = True
    # scripts: the old ones that spawned a "body" are gone, others stay only where asked for
    old = [s for s in (doc.get("scripts") or {}).get("tabs", []) if any(k in source(s) for k in keep)] if keep else []
    new = [{"sourceLines": s.strip("\n").split("\n") + [""]} for s in ([script] if isinstance(script, str) else script or [])]
    doc["scripts"] = {"language": "ECMAScript", "enabled": bool(old or new), "tabs": old + new}
    # soldier's keeping
    r.update({"SpawnCycle": t("int", 3), "HideBodyWhenKilled": t("byte", 0), "RwDeadBody": t("byte", 1), "PersistenceRequired": t("byte", 1),
              "AttackOtherFactions": t("byte", 1), "DefendFaction": t("byte", 1), "Health": t("float", float(st["maxHealth"])),
              "DeathTime": t("short", 0), "HurtTime": t("short", 0)})
    attributes = [a for a in r.get("Attributes", {}).get("value", []) if a["value"]["Name"]["value"] != "generic.maxHealth"]
    r["Attributes"] = {"type": "list", "elementType": "compound", "value": [t("compound", {
        "Base": t("double", float(st["maxHealth"])), "Name": t("string", "generic.maxHealth")})] + attributes}
    if faction is not None:
        r["FactionID"] = t("int", faction)
    if resist:
        have = {k: v["value"] for k, v in r.get("Resistances", t("compound", {}))["value"].items()}
        have.update({k.capitalize(): v for k, v in resist.items()})
        have.update({"Knockback": have.pop("Knock", have.get("Knockback", 1))})
        r["Resistances"] = t("compound", {k: t("float", float(v)) for k, v in have.items()})
    if frost:
        r.update(PotionEffect=t("int", frost), PotionDuration=t("int", 4), PotionAmp=t("int", 0))
    for key, value in (shot or {}).items():
        r[key] = t(r[key]["type"], value) if key in r else t("string" if isinstance(value, str) else "int", value)
    if horse:
        texture, health, armour = horse
        r["RwCloneHorse"] = t("compound", {"Type": t("string", "skeleton"), "Texture": t("string", HORSE % texture),
                                           "Health": t("float", float(health)), "Armor": t("double", float(armour)), "Speed": t("double", 0.275)})
    if outfit:                                   # the whole Armourer's Workshop wardrobe of another clone
        r["ForgeCaps"] = copy.deepcopy(raw(load(outfit))["ForgeCaps"])
    wardrobe = r.get("ForgeCaps", t("compound", {}))["value"].get("armourers_workshop:entity-skin-provider")
    if wardrobe:
        for part in no_outfit:                   # e.g. the painted sword, so that another weapon shows
            wardrobe["value"]["wardrobeContainer"]["value"].get("armourers:" + part, t("compound", {}))["value"]["Items"] = {
                "type": "list", "elementType": "end", "value": []}
    if helm:                                     # the painted helmet of another clone
        parts = lambda d: raw(d)["ForgeCaps"]["value"]["armourers_workshop:entity-skin-provider"]["value"]["wardrobeContainer"]["value"]
        parts(doc)["armourers:head"] = copy.deepcopy(parts(load(helm))["armourers:head"])
    if rig:
        doc["rig"] = rig
    if scale:                                    # (x, y, z) of head, body, arms, legs
        for part, s in scale.items():
            conf = r["NpcModelData"]["value"][part + "Config"]["value"]
            for axis, v in zip("XYZ", s):
                conf["Scale" + axis] = t("float", float(v))
    return doc


# Shields of Middle-earth by army and man: the first word that is in the name of the clone wins. Romans carry curved scutums.
SHIELD_ART = {
    0: [("vojska", "corsair lamedon corsair ranger"), ("ščitonosec", "umbar"), ("zlata", "gulf"), ("Gorgon", "minas_morgul"), ("elite", "minas_morgul"), ("črna", "dorwinion_elf"),
        ("konjenica", "umbar"), ("Magician", "dorwinion_elf"), ("gladiator", "harnedor moredain"), ("Suž", "half_troll gundabad dunland"), ("Svinjak", "gundabad"), ("", "corsair")],
    17: [("centurion", "scutum_centurion"), ("elite", "scutum_praetorian"), ("pretorijanec", "scutum_praetorian"), ("Cato", "scutum_centurion"), ("konjenica", "harnedor"), ("vitez", "scutum_praetorian"), ("", "scutum_legion")],
    18: [("Veliki", "harnedor"), ("pešak", "harnedor"), ("", "lossarnach")],
    7: [("jezdec", "black_uruk"), ("ščitonosec", "mordor"), ("", "angmar")],
    2: [("elitna", "high_elf"), ("Elite", "high_elf"), ("defend", "blackroot_vale"), ("sever", "dale"), ("Megavas", "ranger"), ("williams footman", "lebennin"), ("illiams", "dol_amroth"),
        ("Janis kmet", "dunland"), ("Janis konjenica", "rhun"), ("Janis", "near_harad"), ("Barbarian", "half_troll"), ("", "uruk_hai")],
    14: [("konjenica", "moredain"), ("Faraon", "tauredain"), ("", "gulf rhun")]}
SHIELD_NAMES = [("jakavas", "rohan"), ("Jezdec", "rohan"), ("vojska", "bree dwarf corsair"), ("viking", "half_troll"), ("Barbar", "half_troll"), ("pehota", "dunland"), ("konradian", "ranger"),
                ("King", "esgaroth"), ("Knight guard", "rivendell"), ("vitez guard", "lebennin"), ("Peasant", "dunland"), ("Svinjak", "gundabad"), ("Pušč", "moredain"), ("Skeleton", "minas_morgul"),
                ("Zavezniki", "blue_mountains"), ("Skobenski", "dwarf"), ("Spartan", "harnedor"), ("Templarji", "lossarnach"), ("guzolis", "wood_elf"), ("Villager", "dunland"), ("diamond", "esgaroth"),
                ("Cato", "scutum_centurion"), ("Aulus", "scutum_centurion"), ("Evil", "uruk_hai"), ("Barbarian", "half_troll")]
SHIELD_WORDS = ("shield", "buckler", "targe", "pavis", "paves", "rondache", "tartsche", "scutum")


def shield(doc, tab):
    """Whoever carries a shield gets a proper one, and his arm is free to use it (rework/shield): old clones had it nailed forward by the puppet job."""
    name, r = doc["appearance"]["name"], raw(doc)
    kinds = SHIELD_NAMES if tab in (5, 7) or tab == 8 and r["FactionID"]["value"] not in SHIELD_ART else SHIELD_ART.get(r["FactionID"]["value"], SHIELD_NAMES)
    art = next((a for word, a in kinds if word in name), "ranger").split()
    ids = ["customnpcs:" + a if a.startswith("scutum") else LO + "shield_" + a for a in art]
    has = False
    for i in doc["inventory"].get("weapons", []):
        if i["slot"] == 2 and any(w in i["item"] for w in SHIELD_WORDS):
            i.update(item=ids[0], damage=0)
            i.pop("_nbt", None)
            has = True
    for tab_ in doc["scripts"]["tabs"]:
        for k, line in enumerate(tab_["sourceLines"]):
            if line.startswith("var SKINS"):
                head, _, old = line.partition("SHIELDS = ")
                old = json.loads(old.rstrip().rstrip(";"))
                if old:
                    empty = old.count(MC + "air")
                    tab_["sourceLines"][k] = head + "SHIELDS = " + json.dumps(ids + [MC + "air"] * min(empty, len(ids))) + ";"
                    has = True
    if (has or name in ("Jug triarij", "Jug akvilifer")) and r.get("NpcJob", {}).get("value") == 9:
        r["NpcJob"] = t("int", 0)
    if has:
        wardrobe = r.get("ForgeCaps", t("compound", {}))["value"].get("armourers_workshop:entity-skin-provider")
        if wardrobe:
            wardrobe["value"]["wardrobeContainer"]["value"].get("armourers:shield", t("compound", {}))["value"]["Items"] = {"type": "list", "elementType": "end", "value": []}


# The pike of each army in a battle (rework/battle/PikeStyle); Williams, Elza and Egypt get theirs by name.
PIKES = {0: "royal", 17: "bronze", 18: "iron", 2: "iron", 7: "black", 14: "bronze"}


def put(tab, doc, file=None):
    if tab != 13:
        shield(doc, tab)
    held = [i["item"] for i in doc["inventory"].get("weapons", []) if i["slot"] == 0]
    if tab != 13 and held and "pike" in held[0].replace("spike", ""):
        name, faction = doc["appearance"]["name"], raw(doc)["FactionID"]["value"]
        look = "wood" if name.startswith(("Su", "Svinjak", "Peasant")) else "hook" if name.startswith("Janis") else PIKES.get(faction)
        if look:
            raw(doc)["RwPikeLook"] = t("string", "rwpike:" + look)
    name = file or doc["appearance"]["name"]
    path = OUT / str(tab) / (name + ".json")
    assert (tab, name) not in written, (tab, name)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    written[tab, name] = doc


MAN = "4/jaka guard"                              # a plain man without outfit or scripts, for new units
SHIELDED, HEAVY, LIGHT = dict(melee=1.15, arrow=1.45, knock=1.5), dict(melee=1.25, arrow=1.4, knock=1.8), dict(arrow=1.1, knock=1.2)


def arrows(damage, delay=38, reach=52, effect=0, dur=0, accuracy=85, speed=16, glows=0, size=8, burst=1, trail=0, sound="minecraft:entity.arrow.shoot"):
    return dict(pDamage=damage, pSpeed=speed, pSize=size, pEffect=effect, pDur=dur, minDelay=delay, maxDelay=delay + 16, MaxFiringRange=reach,
                Accuracy=accuracy, FiringSound=sound, HitSound="minecraft:entity.arrow.hit", DistanceToMelee=3, BurstCount=burst, pGlows=glows, pTrail=trail)


# ================================================================ 10: the empire of the owner
def empire():
    f = dict(faction=0)
    folk = ["bandit2", "arab6", "kingdom_of_france4", "kern1", "man_at_arms3", "kern2"]
    put(10, make("4/vojska", hp=170, dmg=7, interval=38, resist=dict(arrow=1.2, knock=1.3), **f, script=variety(
        folk, [MA + "steel_zweihander", MA + "iron_bastardsword", SW + "pike_steel", SW + "hammer_steel", SW + "spear_steel", SW + "battleaxe_steel", SW + "pike_steel"],
        [SS + "shield_basic_soulforged_steel", SS + "shield_basic_steel", MC + "shield"])))
    line = ["imperial_soldier3", "imperial_soldier4", "imperial_soldier5"]
    put(10, make(MAN, "cesarski suličar", hp=190, dmg=9, interval=44, rng=4, skin=line[0], arms=hold(SW + "pike_steel"), script=variety(line), resist=dict(knock=1.6, arrow=1.15), **f))
    put(10, make(MAN, "cesarski ščitonosec", hp=220, dmg=8, interval=38, skin=line[2], arms=hold(MA + "steel_bastardsword", SS + "shield_tower_gold"),
                 script=variety(line), resist=SHIELDED, **f))
    put(10, make("4/zlata_armada", hp=550, dmg=18, interval=48, rng=4, resist=HEAVY, cloak="royal_cloak1", **f))
    put(10, make("4/črna_armada", hp=300, dmg=11, interval=42, resist=dict(melee=1.15, arrow=1.3, knock=1.5), cloak="dark_cloak1", **f))
    put(10, make("4/črna armada elite", hp=420, dmg=16, interval=46, resist=HEAVY, script=rage(40, 5), **f))
    put(10, make("4/Vitez Gorgon", hp=1200, resist=dict(melee=1.3, arrow=1.5, knock=2), script=[leader(reach=16), rage(40, 15)], **f))
    put(10, make("4/Fire archer", hp=95, dmg=6, shot=arrows(20, 38, 56, effect=1, dur=4, glows=1, size=9, trail=1), **f))
    put(10, make("4/Frostbow", hp=190, keep=["FROST"], **f))
    put(10, make("4/Frostbow2", hp=170, keep=["FROST"], **f))
    put(10, make("4/Magician", hp=500, shot=dict(pDamage=30, FiringSound="minecraft:entity.evocation_illager.cast_spell", GroundSound="minecraft:entity.firework.blast",
                                                 HitSound="minecraft:entity.firework.blast", minDelay=26, maxDelay=40, MaxFiringRange=32, pGlows=1), **f))
    put(10, make("4/Katapult", speed=None, **f))
    put(10, make(MAN, "cesarska konjenica", hp=260, dmg=14, interval=42, rng=4, skin="imperial_soldier6", arms=hold(MA + "steel_chivalrylance", MA + "steel_heatershield"),
                 resist=dict(melee=1.15, arrow=1.35, knock=1.8), horse=("imperij_konj", 180, 12), **f))
    put(10, make("4/zlata_armada", "zlata konjenica", hp=600, dmg=22, interval=44, rng=4, cloak="royal_cloak1", arms=hold(MA + "gold_concavehalberd"),
                 resist=dict(melee=1.3, arrow=1.5, knock=2), horse=("imperij_elita", 320, 18), **f))
    put(10, make(MAN, "cesarski zastavonoša", hp=350, dmg=9, interval=38, skin="imperial_soldier6", cloak="royal_cloak1", resist=HEAVY,
                 arms=[banner(0, ("cre", 11), ("bo", 11), ("flo", 1)), item(0, MA + "gold_bastardsword")], script=leader(sound="minecraft:entity.wither.spawn", pitch=1.9), **f))
    put(10, make("4/Teptači", "Teptač", hp=900, dmg=22, interval=16, rng=4, size=9, knock=2, resist=dict(melee=1.25, arrow=1.45, knock=2, explosion=1.6),
                 arms=[], no_outfit=("sword", "shield"), rig={"model": "teptac", "texture": "", "scale": 1.0, "idle": "idle", "walk": "walk", "hurt": "hurt", "death": "death"},
                 script=(PACK / "script.js").read_text(encoding="utf-8"), **f))


# ================================================================ 12: Albert's knights, the South, the slaves
def albert():
    f = dict(faction=18)
    set_ = "4/Ablert army"
    put(12, make(set_, helm="1/Ablertus port army elite", name="Albert vitez", hp=340, dmg=13, interval=46, resist=HEAVY, **f))
    put(12, make("4/Ablertfootman", "Albert pešak", hp=210, dmg=9, interval=44, rng=4, resist=SHIELDED,
                 script=variety(["kingdom_of_england4", "kingdom_of_england5", "baron4", "knight13", "knight14"]), **f))
    put(12, make("4/Albert bowman", "Albert lokostrelec", hp=130, dmg=7, resist=dict(melee=1.1, arrow=1.3, knock=1.3),
                 shot=arrows(24, 42, 56, effect=1, dur=3, glows=1, size=9, trail=1), **f))
    put(12, make(set_, helm="1/Ablertus port army elite", name="Albert suličar", hp=280, dmg=11, interval=46, rng=5, arms=hold(MA + "steel_pike"), no_outfit=("shield",), resist=dict(melee=1.15, arrow=1.3, knock=1.8), **f))
    put(12, make(set_, helm="1/Ablertus port army elite", name="Albert helebardir", hp=360, dmg=16, interval=48, rng=4, arms=hold(MA + "steel_concavehalberd"), no_outfit=("shield",), resist=HEAVY, **f))
    put(12, make(set_, helm="1/Ablertus port army elite", name="Albert kladivar", hp=440, dmg=19, interval=56, size=6, knock=2, arms=hold(MA + "steel_heavywarhammer"), no_outfit=("shield",),
                 resist=dict(melee=1.3, arrow=1.45, knock=2), script=rage(40, 5), **f))
    put(12, make(set_, helm="1/Ablertus port army elite", name="Albert konjenica", hp=420, dmg=18, interval=44, rng=4, arms=hold(MA + "steel_chivalrylance", MA + "steel_heatershield"), cloak="crusader_cloak3",
                 resist=dict(melee=1.25, arrow=1.45, knock=2), horse=("albert_konj", 280, 18), **f))
    put(12, make(set_, helm="1/Ablertus port army elite", name="Albert zastavonoša", hp=380, dmg=9, interval=40, cloak="crusader_cloak3", resist=HEAVY, no_outfit=("sword", "shield"),
                 arms=[banner(1, ("sc", 7), ("bo", 0), ("cbo", 7)), item(0, MA + "steel_bastardsword")], script=leader(sound="minecraft:entity.wither.spawn", pitch=1.7), **f))
    put(12, make(set_, helm="1/Ablertus port army elite", name="Albert Veliki", title="Gospodar vitezov", hp=1100, dmg=26, interval=46, size=6, rng=4, knock=2, cloak="crusader_cloak3",
                 arms=hold(MA + "gold_heavywarhammer"), no_outfit=("shield",), boss=(2, 2), resist=dict(melee=1.35, arrow=1.55, knock=2), script=[leader(reach=16), rage(40, 8)], **f))


def south():
    f = dict(faction=17)
    put(12, make("4/infantry", "Jug pehota", hp=200, dmg=7, interval=40, resist=dict(arrow=1.45, knock=1.3), **f))
    put(12, make("4/jug legionar", "Jug legionar", hp=300, dmg=9, interval=42, resist=dict(melee=1.15, arrow=1.6, knock=1.6), **f))
    put(12, make("4/jug legionar elite", "Jug legionar elite", hp=450, dmg=15, interval=46, rng=3, resist=dict(melee=1.25, arrow=1.6, knock=1.8), cloak="sparta_cloak1", **f))
    put(12, make("4/jug legionar", "Jug triarij", hp=280, dmg=11, interval=44, rng=5, arms=hold(LO + "pike_gondor"), no_outfit=("sword", "shield"),
                 resist=dict(melee=1.1, arrow=1.3, knock=1.8), **f))
    put(12, make("4/jug legionar", "Jug hastat", hp=260, dmg=10, interval=40, rng=4, arms=hold(LO + "spear_gondor", MC + "shield"), no_outfit=("sword",),
                 resist=dict(melee=1.1, arrow=1.6, knock=1.5), **f))
    put(12, make("4/jug archer", "Jug lokostrelec", hp=120, dmg=6, resist=LIGHT, shot=arrows(16, 30, 56, speed=20, sound="minecraft:entity.arrow.shoot"), **f))
    put(12, make("4/jug vitez elite", "Jug vitez elite", hp=370, dmg=14, interval=42, resist=dict(melee=1.2, arrow=1.35, knock=1.6), **f))
    put(12, make("4/jug vitez elite", "Jug konjenica", hp=340, dmg=16, interval=42, rng=4, arms=hold(LO + "lance_gondor", SS + "shield_basic_gold"), no_outfit=("sword",),
                 cloak="sparta_cloak1", resist=dict(melee=1.2, arrow=1.4, knock=1.9), horse=("jug_konj", 230, 14), **f))
    put(12, make("4/jug legionar elite", "Jug pretorijanec", hp=560, dmg=18, interval=44, rng=4, size=6, arms=hold(LO + "spear_gondor", MC + "shield"), no_outfit=("sword",),
                 cloak="royal_cloak1", resist=dict(melee=1.3, arrow=1.65, knock=1.9), script=rage(40, 4), **f))
    put(12, make("4/jug legionar elite", "Jug akvilifer", title="Orel legije", hp=420, dmg=9, interval=40, no_outfit=("sword", "shield"), cloak="sparta_cloak1", resist=HEAVY,
                 arms=[banner(1, ("cre", 11), ("bts", 11), ("cbo", 11)), item(0, MC + "iron_sword")], script=leader(sound="minecraft:entity.wither.spawn", pitch=1.8), **f))
    put(12, make("4/jug legionar elite", "Jug centurion", hp=700, dmg=20, interval=40, cloak="sparta_cloak1", resist=dict(melee=1.3, arrow=1.6, knock=2),
                 script=[leader(reach=12), rage(35, 5)], **f))
    put(12, make("8/Aulus Fabius Cato", "Aulus Fabius Cato", title="Legat Juga", hp=1200, dmg=24, interval=42, rng=4, arms=hold(LO + "spear_gondor", MC + "shield"), no_outfit=("sword",),
                 cloak="royal_cloak1", boss=(2, 2), resist=dict(melee=1.35, arrow=1.7, knock=2), script=[leader(reach=18), rage(40, 8)], **f))


RAGS = ["rebel10", "farmer1", "stronghold13", "stronghold14", "stronghold15", "kern2", "kern3", "kern4", "kern5", "vandal2", "vandal3", "vandal4",
        "bandit2", "bandit3", "bandit4", "guerrilla5", "guerrilla11", "guerrilla12", "marauder1", "marauder5", "arab3", "persian2", "umbuz", "viking1"]
# Every slave unit has at least ten looks of its own (29. 12. 2026): the builder slaves of the mod in torn linen, and bare-chested men for the brutes.
LINEN = lambda *numbers: ["rwslave:textures/entity/slave/skin_%02d.png" % n for n in numbers]
POOR = LINEN(0, 21) + [look for look in RAGS if look not in ("kern3", "kern5")]      # those two wear mail and a crown
SPEAR, AXE, CLUB = LINEN(1, 6, 12, 16, 22, 26), LINEN(4, 5, 13, 20, 25, 31), LINEN(3, 9, 10, 17, 19, 23)
BOW = ["farmer1", "stronghold13", "stronghold14", "stronghold15"] + LINEN(2, 7, 8, 11, 14, 15, 18, 24, 27, 28, 29, 30)
BRUTES = ["marauder1", "marauder2", "marauder3", "marauder5", "gladiator1", "gladiator2", "gladiator3", "gladiator7", "arab3", "sparta1", "stronghold13", "stronghold15", "guerrilla5"]
PIT = ["gladiator4", "gladiator6", "gladiator8", "gladiator9", "gladiator10", "gladiator5", "gladiator1", "gladiator2", "gladiator3", "gladiator7", "sparta1", "marauder2"]
JUNK = [MC + "wooden_axe", MC + "stone_axe", MC + "iron_shovel", MC + "iron_hoe", MC + "stone_pickaxe", MA + "pitchfork", MA + "barbedclub", VC + "stone_mace", VC + "wooden_mace",
        SW + "club_studded", LO + "dunlending_club", LO + "dunlending_trident", MA + "blacksmith_hammer", MC + "iron_sword", VC + "wooden_halberd"]
LIDS = [VC + "wooden_shield_round", SS + "shield_basic_wood", SS + "shield_basic_stone", MC + "air", MC + "air", MC + "air"]


def slaves():
    f = dict(faction=0)
    wild = rage(60, 4)
    put(12, make("4/Suznji5", "Sužnji drhal", hp=70, dmg=5, interval=34, armor=[], arms=hold(MA + "pitchfork"), skin="rebel10", script=[variety(POOR, JUNK, LIDS), wild], **f))
    put(12, make("4/Suznji1", "Sužnji sulica", hp=90, dmg=7, interval=44, rng=4, arms=hold(SW + "pike_wood"), script=[variety(POOR[:12] + SPEAR), wild], **f))
    put(12, make("4/Suznji2", "Sužnji sekira", hp=82, dmg=7, interval=38, armor=[MC + "chainmail_helmet"], arms=hold(MC + "stone_axe", VC + "wooden_shield_round"), script=[variety(POOR[:12] + AXE), wild], **f))
    put(12, make("4/Suznji3", "Sužnji buzdovan", hp=94, dmg=7, interval=40, script=[variety(POOR[:12] + CLUB), wild], **f))
    put(12, make("4/Suznji4", "Sužnji lok", hp=56, dmg=5, interval=28, shot=arrows(9, 26, 46, accuracy=68, speed=13), script=[variety(BOW), rage(50, 3)], **f))
    put(12, make("4/Svinjak pehota", "Svinjak pehota", hp=115, dmg=8, interval=36, arms=hold(MC + "iron_axe", VC + "wooden_shield_round"), script=[variety(RAGS[:12] + ["vandal2", "vandal3", "vandal4"]), wild], **f))
    put(12, make("4/Svinjak pikeman", "Svinjak pikeman", hp=125, dmg=9, interval=44, rng=5, script=wild, **f))
    put(12, make("4/Svinjak heavy infantry", "Svinjak heavy infantry", hp=190, dmg=12, interval=42, arms=hold(MA + "iron_heavymace"), resist=dict(knock=1.5, arrow=1.25), script=wild, **f))
    pit = PIT
    put(12, make(MAN, "Sužnji gladiator", hp=172, dmg=10, interval=34, skin="gladiator8", arms=hold(LO + "trident_pelargir", SS + "shield_basic_bronze"),
                 resist=dict(melee=1.15, knock=1.4), script=[variety(pit, [LO + "trident_pelargir", MC + "iron_sword", SW + "battleaxe_iron", SW + "saber_iron", MA + "iron_morgenstern"]), wild], **f))
    put(12, make(MAN, "Sužnji orjak", hp=285, dmg=16, interval=52, size=8, rng=4, knock=2, skin="marauder5", arms=hold(LO + "club_moredain"),
                 scale=dict(Head=(.8, .8, .8), Body=(1.25, 1, 1.25), Arms=(1.25, 1.1, 1.25), Legs=(1.1, .95, 1.1)), resist=dict(knock=1.9),
                 rig={"model": "orjak", "texture": "", "scale": 1.0, "idle": "idle", "walk": "walk", "hurt": "hurt", "death": "death"},
                 script=[variety(BRUTES), (OGRE / "script.js").read_text(encoding="utf-8"), wild], **f))
    put(12, make(MAN, "Spartak", title="Vodja sužnjev", hp=800, dmg=22, interval=32, size=6, skin="gladiator9", cloak="fur_cloak1", arms=hold(SW + "greatsword_steel"),
                 boss=(2, 2), resist=dict(melee=1.3, arrow=1.3, knock=1.8), script=[leader(reach=18, level=1), rage(50, 8)], **f))


# ================================================================ 19: Peklenska garda
def hell():
    f = dict(faction=7, fire=True)
    burn = FIREBRAND % 4
    put(19, make(MAN, "Peklenski gardist", hp=320, dmg=14, interval=44, rng=4, skin="chaos_warrior3", arms=hold(VC + "demonic_halberd"), resist=HEAVY, script=burn, **f))
    put(19, make(MAN, "Peklenski ščitonosec", hp=300, dmg=11, interval=40, skin="fume_knight", arms=hold(VC + "demonic_broadsword", VC + "demonic_shield_round"),
                 resist=dict(melee=1.25, arrow=1.6, knock=1.7), script=burn, **f))
    put(19, make(MAN, "Peklenski suličar", hp=240, dmg=11, interval=44, rng=5, skin="iron_warrior3", arms=hold(LO + "pike_dol_guldur"), resist=dict(arrow=1.25, knock=1.7), script=burn, **f))
    put(19, make(MAN, "Krvnik", hp=280, dmg=16, interval=36, knock=1, skin="bloodletter1", arms=hold(MA + "steel_flamebladedsword"), resist=dict(knock=1.5), script=[burn, rage(55, 6, "minecraft:entity.blaze.hurt", 0.5)], **f))
    put(19, make("3/Witherskeleton", "Okostnjak garde", hp=150, dmg=9, interval=38, rng=3, arms=hold(VC + "demonic_glaive"), resist=dict(arrow=1.5), frost=8, script="", **f))
    put(19, make(MAN, "Peklenski lokostrelec", hp=130, dmg=7, skin="black_skeleton2", arms=hold(LO + "black_uruk_bow", None, MC + "arrow"), resist=dict(arrow=1.5),
                 shot=arrows(19, 34, 54, effect=1, dur=5, glows=1, size=9, trail=1), script=variety(["black_skeleton1", "black_skeleton2", "black_skeleton3"]), **f))
    put(19, make(MAN, "Peklenski čarovnik", hp=190, dmg=7, skin="fume_mage", cloak="cursed_cloak1", arms=hold(VC + "demonic_staff", None, VC + "spell_fire"), resist=dict(arrow=1.2),
                 shot=dict(arrows(17, 46, 32, effect=1, dur=5, glows=1, size=14, speed=13, burst=3, trail=2, sound="minecraft:entity.blaze.shoot"),
                           pPhysics=0, pRender3D=0, HitSound="minecraft:block.fire.extinguish"), **f))
    put(19, make(MAN, "Peklenski jezdec", hp=340, dmg=18, interval=42, rng=4, skin="skeleton_lord1", cloak="drake_blood_cloak1", arms=hold(VC + "demonic_spear", VC + "demonic_shield_round"),
                 resist=dict(melee=1.2, arrow=1.5, knock=2), horse=("pekel_konj", 260, 16), script=burn, **f))
    put(19, make(MAN, "Zlati okostnjak", hp=360, dmg=15, interval=42, size=6, skin="golden_skeleton3", cloak="royal_cloak1", arms=hold(MA + "gold_flamebladedsword"), resist=dict(melee=1.2, arrow=1.6, knock=1.7), script=burn, **f))
    put(19, make(MAN, "Talilni demon", hp=600, dmg=26, interval=54, size=10, rng=4, knock=2, skin="chaos_space_marine1", arms=hold(VC + "demonic_mace"),
                 scale=dict(Head=(.8, .8, .8), Body=(1.3, 1, 1.3), Arms=(1.3, 1.1, 1.3), Legs=(1.1, 1, 1.1)), resist=dict(melee=1.2, arrow=1.5, knock=2, explosion=1.6), script=burn, **f))
    put(19, make("3/Witherskeleton šefe", "Stotnik pekla", hp=520, dmg=20, interval=42, rng=4, arms=hold(VC + "demonic_scythe"), resist=dict(melee=1.25, arrow=1.5, knock=1.9),
                 script=[burn, leader("fire resistance and strength", reach=14, sound="minecraft:entity.wither.ambient", pitch=0.8)], **f))
    put(19, make(MAN, "General pekla", title="Peklenska garda", hp=1800, dmg=32, interval=40, size=8, rng=4, knock=2, skin="lucifer", cloak="drake_blood_cloak1",
                 arms=hold(VC + "demonic_trident"), boss=(2, 2), resist=dict(melee=1.35, arrow=1.6, knock=2, explosion=1.8), script=[burn, GENERAL], **f))


# ================================================================ 6: Williams and Janis
def williams():
    f = dict(faction=2)
    at = lambda name, **kw: put(6, make("6/" + name, **f, **kw), name)
    at("williams footman", hp=170, dmg=8, interval=40, rng=4, arms=hold(LO + "spear_gondor", SS + "shield_basic_steel"), resist=SHIELDED)
    at("Williams footman pikeman", hp=180, dmg=10, interval=44, rng=5, arms=hold(SW + "pike_steel"), resist=dict(knock=1.6, arrow=1.15))
    at("Williams pikeman", hp=210, dmg=10, interval=42, rng=5, arms=hold(LO + "pike_gondor"), resist=dict(knock=1.7, arrow=1.25))
    at("Williams knight", hp=240, dmg=10, interval=36, rng=4, arms=hold(SW + "spear_steel", SS + "shield_basic_soulforged_steel"), resist=dict(melee=1.15, arrow=1.5, knock=1.6))
    at("Williams sever vitez", hp=290, dmg=12, interval=38, resist=dict(melee=1.2, arrow=1.55, knock=1.7))
    at("Williams sever archer defend", hp=380, dmg=11, interval=40, resist=dict(melee=1.25, arrow=1.85, knock=2))
    at("Williams Mega knight", hp=420, dmg=22, interval=44, knock=2, resist=dict(melee=1.25, arrow=1.45, knock=2), script=rage(40, 5))
    at("Williams Lawbringer", hp=480, dmg=26, interval=50, rng=4, cloak="royal_cloak1", resist=HEAVY, script=rage(40, 5))
    at("Williams Elite", hp=520, dmg=22, interval=46, resist=dict(melee=1.3, arrow=1.55, knock=1.9))
    at("Wiliams archer", hp=115, dmg=7, resist=LIGHT, shot=arrows(17, 44, 54, speed=20, accuracy=90))
    at("Williams wizard", hp=220, resist=dict(arrow=1.2), keep=["died"])
    at("Williams valkira", hp=420, dmg=18, interval=40, speed=5, resist=dict(arrow=1.4, knock=1.6), script=rage(50, 5))
    at("Williams trol", hp=650, dmg=20, interval=42, speed=3, resist=dict(arrow=1.2, knock=2), keep=["meleeAttack"])
    at("Megavas vojscak", hp=170, dmg=9, interval=38, rng=4, arms=hold(SW + "spear_steel", VC + "scutum_shield"), resist=SHIELDED)
    at("williams kmet", hp=70, dmg=6, interval=42, arms=hold(MA + "pitchfork"), script=rage(50, 3))
    at("Billip", hp=320, dmg=14, interval=40, rng=4, resist=dict(melee=1.2, arrow=1.3, knock=1.6))
    at("Werewolf", hp=260, dmg=9, interval=12, speed=6, resist=dict(knock=1.5), script=rage(50, 3, "minecraft:entity.wolf.growl", 0.6))
    at("Wiliams povelnik", hp=2000, dmg=24, interval=40, cloak="royal_cloak1", resist=dict(melee=1.4, arrow=2, knock=2), keep=["meleeAttack"], script=leader(reach=18))
    put(6, make("6/Williams knight", "Williams konjenica", hp=300, dmg=15, interval=42, rng=4, arms=hold(LO + "lance_dol_amroth", MA + "steel_heatershield"),
                resist=dict(melee=1.2, arrow=1.45, knock=1.9), horse=("williams_konj", 220, 14), **f))
    put(6, make("6/Williams Elite", "Williams elitna konjenica", hp=560, dmg=24, interval=44, rng=4, arms=hold(LO + "lance_dol_amroth", MC + "shield"), no_outfit=("sword",), cloak="knight_cloak1",
                resist=dict(melee=1.3, arrow=1.6, knock=2), horse=("williams_elita", 320, 18), **f))
    put(6, make("6/Williams sever vitez", "Williams zastavonoša", hp=360, dmg=9, interval=40, cloak="knight_cloak1", resist=HEAVY,
                arms=[banner(4, ("cre", 15), ("bo", 7), ("ts", 15)), item(0, MA + "steel_bastardsword")], script=leader(sound="minecraft:entity.wither.spawn", pitch=1.7), **f))
    at("Janis Knight", hp=260, dmg=13, interval=38, rng=4, resist=dict(melee=1.15, arrow=1.3, knock=1.6), script=rage(45, 4))
    at("Janis archer", hp=120, dmg=7, arms=hold(LO + "gondor_bow", None, MC + "arrow"), resist=LIGHT, shot=arrows(15, 28, 56, speed=18, accuracy=88))
    at("Janis kmet", hp=85, dmg=7, interval=32, arms=hold(SW + "saber_iron", SS + "shield_basic_wood"), script=rage(50, 3))
    sand = ["desert_warrior1", "desert_warrior2", "desert_warrior6", "desert_lancer"]
    put(6, make("6/Janis Knight", "Janis ščitonosec", hp=240, dmg=10, interval=38, skin="desert_warrior6", arms=hold(LO + "scimitar_near_harad", LO + "shield_near_harad"), resist=SHIELDED, script=variety(sand), **f))
    put(6, make("6/Janis Knight", "Janis suličar", hp=220, dmg=11, interval=44, rng=5, skin="desert_lancer", arms=hold(LO + "pike_near_harad"), resist=dict(arrow=1.2, knock=1.7), script=variety(sand), **f))
    put(6, make("6/Janis Knight", "Janis konjenica", hp=300, dmg=16, interval=36, rng=4, skin="desert_lancer", cloak="sentinel_cloak1", arms=hold(LO + "spear_near_harad", LO + "shield_near_harad"),
                resist=dict(melee=1.15, arrow=1.35, knock=1.9), horse=("janis_konj", 220, 10), script=rage(45, 4), **f))
    put(6, make("6/Janis Knight", "Janis poveljnik", title="Gospodar Janis", hp=1400, dmg=24, interval=36, size=6, rng=4, skin="desert_warrior2", cloak="royal_cloak1",
                arms=hold(LO + "poleaxe_near_harad"), boss=(2, 2), resist=dict(melee=1.35, arrow=1.5, knock=2), script=[leader(reach=18), rage(40, 8)], **f))


# ================================================================ 5: Jakava's men and the rest
def jakava():
    at = lambda name, **kw: put(5, make("5/" + name, **kw), name)
    at("jakavas", hp=320, dmg=14, interval=44, resist=HEAVY, script=rage(40, 4))
    at("jakavasvojska", hp=230, dmg=11, interval=44, rng=5, resist=dict(melee=1.15, arrow=1.5, knock=1.8))
    at("jakavas vojak", hp=170, dmg=9, interval=40, rng=4, resist=SHIELDED)
    at("jakavas archer", hp=110, dmg=6, resist=LIGHT, shot=arrows(15, 38, 52, speed=18))
    at("Jezdec!", hp=240, dmg=14, interval=42, rng=4, arms=hold(SW + "lance_steel", SS + "shield_basic_soulforged_steel"), resist=dict(melee=1.1, arrow=1.35, knock=1.8), horse=("jaka_konj", 170, 10))
    put(5, make("4/jaka guard", "jaka guard", hp=260, dmg=13, interval=42, rng=4, cloak="knight_cloak2", resist=dict(melee=1.15, arrow=1.3, knock=1.7)))
    put(5, make("4/jbowman", "jbowman", hp=105, dmg=6, resist=LIGHT, shot=arrows(13, 32, 54, accuracy=85)))
    put(5, make("5/jakavas", "Jakava", title="Gospodar", hp=1000, dmg=22, interval=40, size=6, cloak="knight_cloak3", boss=(2, 2),
                resist=dict(melee=1.3, arrow=1.5, knock=2), script=[leader(reach=16), rage(40, 6)]))
    at("vojska", hp=150, dmg=8, interval=38, faction=0, resist=dict(arrow=1.2, knock=1.3), script=variety(
        ["kingdom_of_france4", "kern1", "man_at_arms3", "stronghold10", "medieval_warrior2"], [SW + "pike_steel", SW + "spear_steel", MA + "iron_bastardsword", SW + "battleaxe_iron"],
        [SS + "shield_basic_wood", SS + "shield_basic_steel", MC + "shield"]))
    at("pehota", hp=130, dmg=8, interval=42, rng=4, resist=SHIELDED)
    at("Piker", hp=135, dmg=9, interval=42, rng=5, arms=hold(SW + "pike_steel"), resist=dict(arrow=1.25, knock=1.7))
    at("konradian", hp=170, dmg=11, interval=46, resist=SHIELDED)
    at("Peasant sulcar", hp=75, dmg=7, interval=44, rng=5, arms=hold(SW + "pike_stone"), script=rage(50, 3))
    at("Peasant vitez", hp=80, dmg=6, interval=38, script=rage(50, 3))
    at("King's guard", hp=280, dmg=14, interval=42, cloak="royal_cloak1", arms=hold(MA + "gold_concavehalberd"), rng=4, resist=HEAVY)
    at("Knight guard", hp=210, dmg=9, interval=40, resist=dict(melee=1.2, arrow=1.5, knock=1.6))
    at("vitez guard", hp=210, dmg=9, interval=36, resist=dict(melee=1.2, arrow=1.5, knock=1.6))
    at("Vaška straža", hp=130, dmg=9, interval=40, resist=dict(knock=1.3))
    at("GIGAGUARD", hp=480, dmg=25, interval=44, rng=4, resist=HEAVY, script=rage(40, 5))
    at("Skobenski general", hp=700, dmg=20, interval=36, cloak="knight_cloak4", resist=dict(melee=1.3, arrow=1.4, knock=1.9), script=[leader(reach=14), rage(40, 6)])
    at("Skobenski knight", hp=300, dmg=12, interval=42, resist=dict(melee=1.2, arrow=1.35, knock=1.6))
    at("Svinjak army", hp=140, dmg=9, interval=40, resist=dict(arrow=1.3, knock=1.4), script=rage(55, 4))
    at("trobljač", hp=120, dmg=7, resist=LIGHT, script=leader("speed", effect=1, sound="minecraft:entity.wither.spawn", pitch=2.0))
    at("zastavcar", hp=180, dmg=7, resist=LIGHT, arms=[banner(4, ("ls", 15), ("bo", 11)), item(0, MA + "iron_bastardsword")], script=leader(sound="minecraft:entity.enderdragon.growl", pitch=1.7))
    at("assasin", hp=160, dmg=14, interval=22, speed=5, resist=dict(knock=1.3))
    at("viking", hp=230, dmg=12, interval=38, arms=hold(SW + "battleaxe_iron", VC + "wooden_shield_round"), resist=dict(knock=1.5), script=[variety(["viking1", "viking2", "viking3", "viking4"]), rage(60, 5)])
    at("pirate", hp=130, dmg=7, keep=["rangedLaunched"], script="")
    at("pisarpirat", hp=130, dmg=8)
    at("Puščavniki", hp=120, dmg=9, interval=36, resist=dict(arrow=1.3))
    at("Puščavniki eliti", hp=250, dmg=13, interval=36, rng=5, resist=dict(melee=1.1, arrow=1.45, knock=1.6), script=rage(45, 4))
    at("Skeleton minion", hp=80, dmg=7, interval=32, resist=dict(arrow=1.5))
    at("Troll", hp=520, dmg=18, interval=40, resist=dict(arrow=1.2, knock=2), keep=["meleeAttack"])
    at("Witchic", hp=160)
    at("Zavezniki archer", hp=100, dmg=7, resist=LIGHT, shot=arrows(12, 28, 52))
    at("Zavezniki Bolg", hp=420, dmg=20, interval=40, resist=dict(arrow=1.3, knock=1.9), script=rage(50, 6))
    at("Zavezniki knight", hp=200, dmg=11, interval=38, resist=SHIELDED)
    at("Zavezniki vitez", hp=160, dmg=9, interval=32, resist=dict(melee=1.1, arrow=1.4, knock=1.4))


# ================================================================ 7: only tidied
def seventh():
    floor = {"Barbar šef": 260, "Barbari arhcer": 70, "Barbari attack": 110, "Barbari": 110, "Concrerer": 200, "guzolisarcher": 70, "guzolispiker": 120, "guzolissuzn": 70,
             "guzolisvojak": 160, "jakavas": 200, "Shaman": 120, "Spartan": 240, "Templarji vitez": 200, "Templarji": 180, "Villager archer": 60, "Villager bogatas": 80,
             "Villager knight": 130, "Villager leteci archer": 70, "Villager ščitar": 190, "Villager king": 500}
    for name, hp in floor.items():
        put(7, make("7/" + name, hp=hp, speed=None, keep=["init(", "meleeAttack", "rangedLaunched"],
                    script=variety(["marauder1", "marauder2", "marauder3", "marauder4"]) if name.startswith("Barbari ") or name == "Barbari" else None,
                    arms=hold(SW + "battleaxe_gold", SS + "shield_basic_wood") if name == "Villager bogatas" else None), name)


# ================================================================ 8: Egypt and the bone army
def egypt():
    f = dict(faction=14)
    men = ["egyptian1", "egyptian2", "egyptian3"]
    put(8, make("8/Egypt", hp=180, dmg=9, interval=40, arms=hold(VC + "golden_scythe", SS + "shield_basic_gold"), resist=SHIELDED,
                script=variety(men, [LO + "scimitar_near_harad", VC + "golden_scythe", LO + "sword_harad"], [SS + "shield_basic_gold", SS + "shield_basic_wood"]), **f), "Egypt")
    put(8, make("8/Egypt archer", hp=110, dmg=6, arms=hold(SW + "longbow_steel", None, MC + "arrow"), resist=LIGHT, shot=arrows(14, 26, 58, speed=18, accuracy=86), **f), "Egypt archer")
    put(8, make("8/Egypt elit", hp=360, dmg=16, interval=32, rng=4, cloak="royal_cloak1", resist=dict(melee=1.2, arrow=1.35, knock=1.6), script=rage(45, 5), **f), "Egypt elit")
    put(8, make("8/Egypt mummy", hp=480, dmg=20, interval=48, resist=dict(arrow=1.5, knock=1.9), frost=5, faction=14), "Egypt mummy")
    put(8, make("8/Egypt villager", hp=40, speed=None, **f), "Egypt villager")
    put(8, make("8/Egypt", "Egypt suličar", hp=190, dmg=10, interval=44, rng=5, arms=hold(LO + "pike_harad"), resist=dict(arrow=1.2, knock=1.7), script=variety(men), **f))
    put(8, make("8/Egypt", "Egypt konjenica", hp=260, dmg=15, interval=36, rng=4, skin="egyptian3", cloak="royal_cloak1", arms=hold(LO + "spear_harad", SS + "shield_basic_gold"),
                resist=dict(melee=1.1, arrow=1.4, knock=1.9), horse=("egipt_konj", 200, 10), **f))
    put(8, make("8/Egypt", "Egypt faraonova straža", hp=440, dmg=19, interval=42, rng=4, size=6, skin="desert_knight", cloak="royal_cloak1", arms=hold(VC + "golden_halberd"), resist=HEAVY, script=rage(40, 5), **f))
    put(8, make("8/Egypt", "Egypt svečenik", hp=200, dmg=8, skin="arab2", cloak="holy_cloak1", arms=hold(VC + "golden_staff", None, VC + "spell_holy"), resist=dict(arrow=1.2),
                shot=dict(arrows(12, 50, 30, glows=1, size=10, sound="minecraft:entity.evocation_illager.cast_spell"), pPhysics=0, pRender3D=0), script=HEALER, **f))
    put(8, make("8/Egypt", "Egypt zastavonoša", hp=300, dmg=8, skin="egyptian3", cloak="royal_cloak1", arms=[banner(11, ("cre", 4), ("bo", 4), ("mc", 1)), item(0, LO + "scimitar_near_harad")],
                resist=SHIELDED, script=leader(sound="minecraft:entity.wither.spawn", pitch=2.0), **f))
    put(8, make("8/Egypt", "Faraon", title="Sin sonca", hp=1500, dmg=28, interval=38, rng=4, size=7, skin="tagmata", cloak="royal_cloak1", arms=hold(VC + "golden_glaive", SS + "shield_tower_gold"),
                boss=(2, 4), resist=dict(melee=1.35, arrow=1.6, knock=2), script=[leader(reach=18, heal=8), rage(40, 8)], **f))
    b = dict(faction=2)
    put(8, make("8/Evil", hp=150, dmg=10, interval=34, resist=dict(arrow=1.5), keep=["function kill"], **b), "Evil")
    put(8, make("8/Evil minion", hp=110, dmg=9, interval=38, resist=dict(arrow=1.5, knock=1.2), **b), "Evil minion")
    put(8, make("8/Evil mage", hp=220, resist=dict(arrow=1.5), keep=["function kill"], **b), "Evil mage")
    put(8, make("8/Evil lvl2", hp=300, speed=4, resist=dict(arrow=1.5, knock=1.5), **b), "Evil lvl2")
    put(8, make("8/Evil Giant", hp=700, dmg=26, interval=46, speed=4, resist=dict(arrow=1.5, knock=2), **b), "Evil Giant")
    put(8, make("8/Barbarian", hp=140, dmg=10, interval=34, resist=dict(knock=1.4), script=rage(60, 5), **b), "Barbarian")
    put(8, make("8/Samurai", hp=240, dmg=14, interval=24, speed=4, resist=dict(melee=1.15, arrow=1.3, knock=1.4), script=rage(45, 4), **b), "Samurai")
    put(8, make("8/Aulus Fabius Cato", hp=1200, dmg=24, interval=42, rng=4, arms=hold(LO + "spear_gondor", MC + "shield"), no_outfit=("sword",), resist=dict(melee=1.35, arrow=1.7, knock=2)), "Aulus Fabius Cato")
    put(8, make("8/Williams diamond knight", hp=500, dmg=24, interval=44, resist=dict(melee=1.3, arrow=1.5, knock=1.9), script=rage(40, 5)), "Williams diamond knight")


def wall_city():
    for path in sorted((OLD / "8").glob("*.json")):
        if path.stem.startswith("Wallcity") or path.stem == "Townsfolk":
            put(13, json.loads(path.read_text(encoding="utf-8")), path.stem)


if __name__ == "__main__":
    for army in (empire, albert, south, slaves, hell, williams, jakava, seventh, egypt, wall_city):
        army()
    tabs = {}
    for tab, name in written:
        tabs.setdefault(tab, []).append(name)
    for tab in sorted(tabs):
        print(tab, len(tabs[tab]), ", ".join(tabs[tab]))
