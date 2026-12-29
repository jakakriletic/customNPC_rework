"""The Viking settlement at -482 227 of the owner's world: clones (tab 14) and viking_plan.js.

    python make_vikings.py <folder with lib.py, pot.py and vas.pkl (a scan of the world)> <clones out> <scripts out>

viking_plan.js holds who lives there (cast), their places, beds and seats, and the ways between all places, walked out here on the scan.
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, sys.argv[1])
import pot  # noqa: E402

scanned = pot.kind
pot.kind = lambda x, y, z: "d" if (x, z) == (-555, 258) and y in (70, 71) else scanned(x, y, z)  # the iron door of the smithy gives way to one of wood
kind, near, tree = pot.kind, pot.near, pot.tree

CLONES, SCRIPTS = Path(sys.argv[2]), Path(sys.argv[3])
SW, SS, MA, LO, MC = "spartanweaponry:", "spartanshields:", "magistuarmory:", "customnpcs:lotr/", "minecraft:"
SKINS = "ancientwarfare:skin_pack/"

# name: spots, the first is where the ways end; yaw = where a guard looks
PLACES = {
    "hall": dict(s=[(-452, 67, 195), (-448, 67, 192), (-445, 67, 195), (-448, 67, 198), (-444, 67, 199), (-444, 67, 191)]),
    "longhouse": dict(s=[(-470, 70, 195), (-472, 70, 196), (-474, 70, 195)]),
    "stonehouse": dict(s=[(-471, 71, 209), (-472, 71, 210)]),
    "stonesmithy": dict(s=[(-470, 71, 216), (-471, 71, 214)]),
    "stable": dict(s=[(-484, 71, 222), (-487, 71, 221), (-481, 71, 221)]),
    "stableback": dict(s=[(-484, 71, 215), (-488, 71, 214)]),
    "sheds": dict(s=[(-532, 69, 240), (-532, 69, 238), (-532, 69, 241)]),
    "hut": dict(s=[(-517, 68, 240), (-519, 68, 240)]),
    "smithyyard": dict(s=[(-555, 70, 260), (-553, 70, 260), (-557, 70, 260)]),
    "smithy": dict(s=[(-555, 70, 257), (-554, 70, 255), (-556, 70, 255)]),
    "bunkhouse": dict(s=[(-541, 70, 253), (-542, 70, 255), (-540, 70, 255)]),
    "market": dict(s=[(-527, 69, 251), (-526, 69, 252), (-528, 69, 250)]),
    "farmhouse": dict(s=[(-526, 65, 281), (-525, 65, 282), (-525, 65, 280)]),
    "farmyard": dict(s=[(-530, 64, 281), (-530, 64, 283), (-530, 64, 280)]),
    "field": dict(s=[(-520, 66, 296), (-524, 66, 295)]),
    "south": dict(s=[(-528, 73, 314), (-527, 73, 315), (-527, 73, 313)]),
    "river": dict(s=[(-500, 66, 205), (-502, 66, 206), (-497, 66, 204)]),
    "shore": dict(s=[(-515, 66, 211), (-518, 66, 212)]),
    "square": dict(s=[(-484, 70, 205), (-486, 70, 207), (-480, 71, 207), (-483, 70, 203)]),
    "crossroad": dict(s=[(-520, 68, 247), (-523, 69, 245)]),
    "drill": dict(s=[(-490, 70, 228), (-493, 70, 226), (-487, 70, 229), (-491, 70, 226)]),
    "gate": dict(s=[(-531, 69, 253), (-532, 70, 256)], yaw=0),
    "southgate": dict(s=[(-540, 69, 264), (-537, 69, 264)], yaw=0),
    "wallwest": dict(s=[(-497, 66, 236), (-501, 66, 237)], yaw=0),
    "wallmid": dict(s=[(-479, 69, 231), (-475, 69, 231)], yaw=0),
    "walleast": dict(s=[(-468, 70, 226), (-464, 70, 226)], yaw=320),
    "wallnorth": dict(s=[(-453, 70, 220), (-454, 70, 217)], yaw=290),
    "halldoor": dict(s=[(-457, 67, 193), (-457, 67, 197)], yaw=90),
}
STROLL = ["square", "crossroad", "market", "river", "shore", "stableback", "drill", "farmyard", "halldoor", "sheds"]

# beds: foot cell and where the head is (0 S, 1 W, 2 N, 3 E); the house they are in
BEDS = [(-474, 70, 194, 1, "longhouse"), (-474, 70, 198, 1, "longhouse"), (-472, 71, 211, 1, "stonehouse"), (-520, 68, 239, 2, "hut"),
        (-523, 65, 278, 2, "farmhouse"), (-524, 65, 278, 2, "farmhouse"), (-526, 65, 278, 2, "farmhouse"),
        (-525, 73, 316, 3, "south"), (-525, 73, 317, 3, "south"),
        (-539, 70, 254, 2, "bunkhouse"), (-539, 70, 256, 0, "bunkhouse"), (-542, 70, 257, 3, "bunkhouse"), (-543, 70, 254, 2, "bunkhouse"), (-543, 70, 256, 0, "bunkhouse")]
SEATS = [(x, 67, z) for x in (-451, -449, -447) for z in (192, 193, 194, 196, 197, 198) if (x, z) not in ((-447, 198), (-451, 193), (-451, 197))]


def folk(clone, skin, title, job, work, home=None, bed=None, **more):
    return dict(clone=clone, skin=skin, title=title, job=job, work=work, **({"home": home} if home else {}), **({"bed": bed} if bed is not None else {}), **more)


def man(clone, skin, title, right, left=None, **duty):
    return dict(clone=clone, skin=skin, title=title, fighter=True, right=right, **({"left": left} if left else {}), **duty)


M, W = "Viking Man", "Viking Woman"
CAST = {
    "Bjarte Ironhand": folk(M, "custom_viking_floki", "Smith", "Smith", "smithy", "longhouse", 0, right=MA + "blacksmith_hammer"),
    "Solveig Kettledottir": folk(W, "norska_woman_6", "Mead-keeper", "Mead-keeper", "hall"),
    "Gudrun Threadwise": folk(W, "norska_woman_3", "Weaver", "Weaver", "longhouse", "longhouse", 1),
    "Knut Pikefist": folk(M, "norska_man_1", "Fisherman", "Fisherman", "river", right=MC + "fishing_rod"),
    "Ragna Rootwife": folk(W, "custom_villager_woman", "Herb-wife", "Herb-wife", "hut", "hut", 3),
    "Egil Silvertongue": folk(M, "norska_trader_3", "Skald", "Skald", "square"),
    "Thyra Goatfoot": folk(W, "norska_woman_8", "Herdswoman", "Herdswoman", "farmyard", "farmhouse", 4),
    "Olaf Mudboots": folk(M, "norska_man_7", "Farmer", "Farmer", "field", "farmhouse", 5, right=MC + "iron_hoe"),
    "Sven Horsebreath": folk(M, "norska_man_5", "Horse-master", "Horse-master", "stable"),
    "Yrsa Silverscale": folk(W, "norska_noblewoman", "Trader", "Trader", "market"),
    "Hrolf Keelson": folk(M, "norska_trader_1", "Shipwright", "Shipwright", "shore", right=MC + "iron_axe"),
    "Groa Ravenseye": folk(W, "norska_seidhr", "Seeress", "Seeress", "crossroad", "south", 7),
    "Leif Woodcarver": folk(M, "norska_man_8", "Woodcarver", "Woodcarver", "stonesmithy", "stonehouse", 2),
    "Freydis Hidescraper": folk(W, "norska_woman_4", "Tanner", "Tanner", "sheds", "south", 8),
    "Hakon the Old": folk(M, "norska_goddi_3", "Elder", "Elder", "hall"),
    "Runa": folk(W, "norska_girl", "Child of the village", "Child", "square", "farmhouse", 6, child=1, size=3),
    # fighters
    "Ulf Wallbreaker": man("Viking Huscarl", "custom_viking_huscarl", "Huscarl", LO + "battleaxe_rohan", LO + "shield_rohan", post="halldoor", spot=0),
    "Ragnvald Shieldfast": man("Viking Huscarl", "custom_viking_thane", "Huscarl", LO + "battleaxe_rohan", LO + "shield_rohan", post="halldoor", spot=1),
    "Torvald Oakarm": man("Viking Warrior", "norska_warrior_1", "Gate guard", SW + "spear_iron", LO + "shield_dale", post="gate", spot=0, shift="day", bed=9),
    "Skarde Bitebone": man("Viking Warrior", "norska_warrior_2", "Gate guard", SW + "spear_iron", LO + "shield_dale", post="gate", spot=1, shift="day", bed=10),
    "Steinar Coldeye": man("Viking Warrior", "norska_warrior_3", "Gate guard", SW + "spear_iron", LO + "shield_dale", post="gate", spot=0, shift="night"),
    "Birger Longstride": man("Viking Warrior", "custom_viking_warrior", "Warrior", SW + "battleaxe_iron", LO + "shield_dunland", beat=["gate", "southgate", "farmyard", "field", "smithyyard", "crossroad"], shift="day", bed=11),
    "Asger Halfbeard": man("Viking Warrior", "norska_7", "Warrior", SW + "battleaxe_iron", LO + "shield_dunland", beat=["square", "walleast", "wallmid", "wallwest", "market", "shore"], shift="day", bed=12),
    "Orm Snaketooth": man("Viking Warrior", "norska_12", "Warrior", SW + "battleaxe_iron", LO + "shield_dunland", beat=["halldoor", "wallnorth", "walleast", "square", "river"], shift="night"),
    "Hervor Stormborn": man("Viking Shieldmaiden", "custom_viking_shieldmaiden", "Shieldmaiden", LO + "sword_rohan", LO + "shield_rohan", post="southgate", spot=0, shift="day"),
    "Sigrun Swanfeather": man("Viking Shieldmaiden", "custom_viking_shieldmaiden_veteran", "Shieldmaiden", LO + "sword_rohan", LO + "shield_rohan", post="southgate", spot=1, shift="night"),
    "Alfhild Wolfsister": man("Viking Shieldmaiden", "custom_adventurer_norska_shieldmaiden", "Shieldmaiden", LO + "sword_rohan", LO + "shield_rohan", beat=["market", "crossroad", "wallwest", "drill", "wallmid", "square"], shift="night"),
    "Grim Bearskin": man("Viking Berserker", "custom_viking_berserker", "Berserker", SW + "battleaxe_iron", shift="none"),
    "Hallbjorn Mad-Eye": man("Viking Berserker", "norska_berserker_4", "Berserker", SW + "battleaxe_iron", shift="none"),
    "Kettil Farsight": man("Viking Bowman", "norska_bowman_1", "Bowman", SW + "longbow_iron", post="wallmid", spot=0, shift="day", bed=13),
    "Eyvind Quickstring": man("Viking Bowman", "norska_bowman_3", "Bowman", SW + "longbow_iron", post="walleast", spot=0, shift="night"),
    "Hild Hawkfeather": man("Viking Bowwoman", "norska_woman_7", "Bowwoman", SW + "longbow_iron", post="wallnorth", spot=0, shift="day"),
}
for c in CAST.values():
    if c.get("shift") == "none":
        c["shift"] = "day"
        c.pop("post", None)

SCRIPT = '''// A Viking of the settlement. Daily life, places and all texts are in world/customnpcs/scripts/ecmascript/viking_*.js.
function vik(e) {
  var t = e.npc.getWorld().getTempdata(), c = t.get('viking_core');
  if (c == null) {
    var f = Java.type('noppes.npcs.controllers.ScriptController').Instance.scripts;
    if (f.get('viking_plan.js') == null || f.get('viking_text.js') == null || f.get('viking_life.js') == null) { return null; }
    c = load({name: 'viking_life.js', script: f.get('viking_plan.js') + '\\n' + f.get('viking_text.js') + '\\n' + f.get('viking_life.js')});
    t.put('viking_core', c);
  }
  return c;
}
function init(e) { var c = vik(e); if (c != null) { c.init(e); } }
function tick(e) { var c = vik(e); if (c != null) { c.tick(e); } }
function interact(e) { var c = vik(e); if (c != null) { c.interact(e); } }
function damaged(e) { var c = vik(e); if (c != null) { c.damaged(e); } }
'''
RAGE = '''
// Once, below half of his health: the bear is loose.
function bear(npc) {
  var d = npc.getTempdata();
  if (d.has('bear')) { return; }
  d.put('bear', 1);
  var m = npc.getStats().getMelee();
  m.setStrength(m.getStrength() + 4);
  m.setDelay(Math.max(16, m.getDelay() - 12));
  npc.getAi().setWalkingSpeed(5);
  npc.getWorld().playSoundAt(npc.getPos(), 'minecraft:entity.polar_bear.warning', 1.6, .8);
  npc.say('RAAAAAH! ODIN!');
}
function damaged(e) { var c = vik(e); if (c != null) { c.damaged(e); } if (e.npc.getHealth() - e.damage < e.npc.getMaxHealth() / 2 && e.npc.getHealth() > e.damage) { bear(e.npc); } }
'''


def t(k, v):
    return {"type": k, "value": v}


def lines(*text):
    return t("compound", {"Lines": {"type": "list", "elementType": "compound", "value": [
        t("compound", {"Slot": t("int", i), "Line": t("string", x), "Song": t("string", ""), "Sound": t("string", "")}) for i, x in enumerate(text)]}})


ATTACK = ["To Valhalla!", "Odin counts you already!", "Blood for the ravens!", "Skjaldborg!", "Come closer, my axe is cold!", "For the Jarl!", "Run, little southerner!"]
KILL = ["Tell Hel I sent you.", "The ravens eat tonight.", "Next!", "That was my best axe-swing this winter.", "Sleep, dog."]
DEATH = ["Valhalla... I see the gates...", "Tell the skald... make it a good verse...", "Odin... I come...", "Not... in the snow..."]


def alex():
    """The body with thin arms. A part without its size would be read as 0 and drawn at half size, so all sizes are written."""
    part = {k: t("float", v) for k, v in dict(ScaleX=1.0, ScaleY=1.0, ScaleZ=1.0, TransX=0.0, TransY=0.0, TransZ=0.0).items()}
    return t("compound", dict({p + "Config": t("compound", dict(part, NotShared=t("byte", 0))) for p in ("Arms", "Body", "Head", "Legs")}, EntityClass=t("string", "noppes.npcs.entity.EntityNpcAlex")))


def clone(name, skin, hp, dmg, script=SCRIPT, speed=4, interval=24, reach=3, aggro=32, woman=False, fights=True, right=None, left=None, bow=None, resist=None, knock=0, tower=False):
    weapons = [{"slot": s, "item": i, "count": 1, "damage": 0} for s, i in ((0, right), (1, MC + "arrow" if bow else None), (2, left)) if i]
    raw = {"SpawnCycle": t("int", 3), "HideBodyWhenKilled": t("byte", 0), "RwDeadBody": t("byte", 1), "PersistenceRequired": t("byte", 1),
           "AttackOtherFactions": t("byte", int(fights)), "DefendFaction": t("byte", 1), "FactionID": t("int", 1),
           "Attributes": {"type": "list", "elementType": "compound", "value": [t("compound", {"Base": t("double", float(hp)), "Name": t("string", "generic.maxHealth")})]},
           "Health": t("float", float(hp)), "stopAndInteract": t("byte", 1),
           "Resistances": t("compound", {k: t("float", v) for k, v in dict(dict(Melee=1.0, Arrow=1.0, Knockback=1.0, Explosion=1.0), **(resist or {})).items()}),
           "NpcAttackLines": lines(*ATTACK), "NpcKillLines": lines(*KILL), "NpcKilledLines": lines(*DEATH)}
    if woman:
        raw["NpcModelData"] = alex()
        raw["NpcHurtSound"] = t("string", "customnpcs:human.girl.hurt")
        raw["NpcDeathSound"] = t("string", "customnpcs:human.girl.death")
    if bow:
        raw.update(pDamage=t("int", bow), pSpeed=t("int", 16), MaxFiringRange=t("int", 34), Accuracy=t("int", 82), minDelay=t("int", 34), maxDelay=t("int", 52), DistanceToMelee=t("int", 4),
                   pTrail=t("int", 0), pPhysics=t("byte", 1), AimWhileShooting=t("byte", 1), FireIndirect=t("int", 1))
    if tower:  # he never leaves the platform for a fight, shoots far and is not pushed off
        raw.update(TacticalVariant=t("int", 6), MaxFiringRange=t("int", 56), Accuracy=t("int", 88), DistanceToMelee=t("int", 3))
    return {
        "$format": "customnpcs-readable-clone", "version": 1, "defaults": "cnpc-01oct19-v1", "entity": {"type": "customnpcs:customnpc"},
        "appearance": {"name": name, "texture": SKINS + skin + ".png", "skinUrl": "", "skinSource": 0, "nameVisibility": 0, "modelSize": 5},
        "stats": {"maxHealth": hp, "meleeDamage": dmg, "attackInterval": interval, "attackRange": reach, "knockback": knock, "aggroRange": aggro, "respawnTime": 0, "healthRegen": 1},
        "ai": {"walkingSpeed": speed, "returnToStart": False, "directLineOfSight": True, "canSwim": True, "doorInteraction": 1, "onAttack": 0 if fights or not woman else 2},
        "inventory": {"armor": [], "weapons": weapons},
        "scripts": {"language": "ECMAScript", "enabled": True, "tabs": [{"sourceLines": script.split("\n")}]},
        "rig": {}, "advanced": {"role": 0}, "extensions": {}, "_nbt": {"raw": t("compound", raw)}}


KINDS = [
    clone("Viking Man", "norska_man_1", 40, 6, fights=False, aggro=16),
    clone("Viking Woman", "norska_woman_1", 34, 5, woman=True, fights=False, aggro=16),
    clone("Viking Warrior", "norska_warrior_1", 90, 9, right=SW + "battleaxe_iron", left=LO + "shield_dunland", resist=dict(Melee=1.15, Arrow=1.2)),
    clone("Viking Huscarl", "custom_viking_huscarl", 150, 12, right=LO + "battleaxe_rohan", left=LO + "shield_rohan", interval=26, resist=dict(Melee=1.3, Arrow=1.3, Knockback=1.4), knock=1),
    clone("Viking Shieldmaiden", "custom_viking_shieldmaiden", 85, 9, woman=True, right=LO + "sword_rohan", left=LO + "shield_rohan", interval=20, resist=dict(Melee=1.15, Arrow=1.2)),
    clone("Viking Berserker", "custom_viking_berserker", 130, 14, script=SCRIPT + RAGE, right=SW + "battleaxe_iron", interval=28, resist=dict(Knockback=1.6), knock=1),
    clone("Viking Bowman", "norska_bowman_1", 65, 6, right=SW + "longbow_iron", bow=8),
    clone("Viking Bowwoman", "norska_woman_7", 60, 6, woman=True, right=SW + "longbow_iron", bow=8),
    clone("Viking Watchman", "norska_bowman_2", 80, 7, right=SW + "longbow_iron", bow=9, aggro=56, resist=dict(Arrow=1.3, Knockback=2.0), tower=True),
    clone("Viking Watchwoman", "norska_woman_9", 75, 7, woman=True, right=SW + "longbow_iron", bow=9, aggro=56, resist=dict(Arrow=1.3, Knockback=2.0), tower=True),
]


def simplify(path):
    """Points about seven blocks apart; both sides of a door, and wherever it goes up or down steeply, always."""
    out, last = [], 0
    for i, p in enumerate(path):
        door = any(kind(q[0], q[1], q[2]) == "d" for q in path[max(0, i - 1):i + 2])
        if i == len(path) - 1 or i > 0 and (i - last >= 7 or door and i - last >= 1):
            out.append([*p, 1] if door else p)  # 1 = to be walked to exactly
            last = i
    return out


def main():
    spots = {}
    for name, p in PLACES.items():
        s = []
        for q in p["s"]:
            n = near(q, 3)
            if name == "smithy":  # behind an iron door now; it gets one of wood
                n = q
            if n is None:
                print("no footing", name, q)
            elif n not in s:
                s.append(n)
        spots[name] = s
    ways, bad = {}, []
    names = list(spots)
    for i, a in enumerate(names):
        D, P = tree(tuple(spots[a][0]))
        for b in names[i + 1:]:
            e = tuple(spots[b][0])
            if e not in D:
                bad.append((a, b))
                continue
            path = [e]
            while path[-1] in P:
                path.append(P[path[-1]])
            path.reverse()
            ways[a + ">" + b] = simplify(path)
        for q in spots[a][1:]:
            if tuple(q) not in D or D[tuple(q)] > 16:
                print("far spot", a, q, D.get(tuple(q)))
    print("no way:", bad[:20], len(bad))
    beds = []
    for x, y, z, d, house in BEDS:
        n = min((q for q in ((x + a, y, z + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (1, -1), (-1, -1))) if near(q, 0)), key=lambda q: abs(q[0] - spots[house][0][0]) + abs(q[2] - spots[house][0][2]), default=None)
        if n is None:
            print("no side of bed", x, y, z)
            n = spots[house][0]
        beds.append([x, y, z, d, *n, house])
    seats = []
    for x, y, z in SEATS:
        n = (x - 1, y, z)
        if near(n, 0) is None:
            print("no side of seat", x, z)
        seats.append([x, y, z, 270, *n])
    plan = dict(jarl="Sigurd", skins=SKINS, foes=[2, 6, 7], box=[-600, 150, -415, 340], bench=0.57, stroll=STROLL, seats=seats, beds=beds,
                places={n: dict(s=spots[n], **({"yaw": p["yaw"]} if "yaw" in p else {})) for n, p in PLACES.items()},
                cast={n: {k: v for k, v in c.items() if k != "clone"} for n, c in CAST.items()}, ways=ways)
    SCRIPTS.mkdir(parents=True, exist_ok=True)
    text = "// Made by tools/clones/vikings/make_vikings.py: people, places, beds, seats and the ways of the Viking settlement.\nvar PLAN = " + json.dumps(plan, separators=(",", ":")) + ";\n"
    (SCRIPTS / "viking_plan.js").write_text(text, encoding="ascii")
    for f in ("viking_text.js", "viking_life.js"):
        (SCRIPTS / f).write_text((HERE / f).read_text(encoding="ascii"), encoding="ascii", newline="\n")
    CLONES.mkdir(parents=True, exist_ok=True)
    for k in KINDS:
        (CLONES / (k["appearance"]["name"] + ".json")).write_text(json.dumps(k, indent=1), encoding="utf-8")
    # who stands where at first
    home = lambda c: c.get("work") or c.get("post") or (c.get("beat") or ["drill"])[0]
    out = []
    for i, (n, c) in enumerate(CAST.items()):
        s = spots[home(c)]
        x, y, z = s[(c.get("spot") or i) % len(s)]
        out.append((c["clone"], x, y, z, n))
    (SCRIPTS / "cast.txt").write_text("\n".join("%s|%d,%d,%d|%s" % (a, x, y, z, n) for a, x, y, z, n in out), encoding="ascii")
    print(len(text), "bytes of plan,", len(ways), "ways,", len(CAST), "people")


if __name__ == "__main__":
    main()
