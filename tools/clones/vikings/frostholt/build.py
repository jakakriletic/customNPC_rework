"""Generate Frostholt from a pre-settlement snapshot. Writes only to out/."""

import random
import types
import json
import sys
from pathlib import Path

import numpy as np
from terrain import area, ground
import timber

if len(sys.argv) != 2:
    raise SystemExit(
        "build.py SERVER_ROOT (run in staging directory with pre-build backup/)"
    )
tools = Path(__file__).resolve().parent.parent

sys.path[:0] = [str(tools), str(tools / "kaldbek")]
from dolga import longhouse
from risbe import Draw

N = Path(sys.argv[1])
V = N / "world/customnpcs"
read = lambda f: json.loads(Path(f).read_text(encoding="utf-8-sig"))


def save(f, v):
    Path(f).write_text(
        json.dumps(
            v, ensure_ascii=False, indent=1 if "frostholt.json" not in str(f) else None
        ),
        encoding="utf8",
    )


A, M, tiles = area("backup", -1170, -710, -930, -520)
H = ground(A)
assert H[108, 138] == 69 and not any(
    t["y"] >= 60 for t in tiles if -1136 <= t["x"] <= -952 and -655 <= t["z"] <= -526
)
X, Z = -1170, -710
r = random.Random(741)
x0, z0 = -1032, -602


def pos(x, z, y=71):
    return [x + x0, y, z + z0]


def h(x, z):
    return int(H[z - Z, x - X])


world = Draw()
B = world.c
P = {}
beds = []
seats = []
reserved = set()


def place(n, x, z, y=71, yaw=0):
    P["fh_" + n] = dict(
        s=[
            pos(x + i, z + j, y)
            for i, j in [(0, 0), (1, 0), (-1, 0), (0, 1), (0, -1), (2, 0), (-2, 0)]
        ],
        yaw=yaw,
    )


def pad(a, b, c, d, y=71):
    for i in range(a, c + 1):
        for j in range(b, d + 1):
            x, _, z = pos(i, j)
            g = h(x, z)
            reserved.add((x, z))
            assert abs(g - y + 1) <= 8, (x, z, g)
            for k in range(g + 1, y):
                world.put("dirt" if k < y - 1 else "grass", x, k, z)
            for k in range(y, max(y + 1, g + 2)):
                world.put("air", x, k, z)


def put(b, x, z, y=71):
    world.put(b, *pos(x, z, y))


def post(x, z, n=3):
    for i in range(n):
        put("log 1" if i == 0 else "spruce_fence", x, z, 71 + i)
    put("torch 5", x, z, 71 + n)


def house(n, x, z, t, L=11, D=7, style="dark", fit="home"):
    d = longhouse(L, D, style, fit, seed=x * 29 + z)
    if fit == "hall":
        for s in (-1, 1):
            for i in (-3, 2):
                d.put("planks 5", i, 0, 2 * s)
                for a, m in ((i - 1, 1), (i + 1, 0)):
                    d.put("spruce_stairs " + str(m), a, 0, 2 * s)
                    seats.append(
                        [
                            *pos(x - 2 * s, z + a),
                            0 if m else 180,
                            *pos(x - s, z + a),
                            "fh_hall",
                        ]
                    )
            d.put("bookshelf", -6, 0, s * 2)
            d.box("wool 11", 7, 3, s, 7, 5, s)
            d.put("wool 4", 7, 4, s)
        d.put("dark_oak_stairs 1", -6, 0, 0)
    d.turn(t).at(*pos(x, z))
    for (a, y, b), v in d.c.items():
        if v.startswith("bed ") and int(v.split()[1]) < 8:
            beds.append([a, y, b, int(v.split()[1]), "fh_" + n])
    world.add(d)
    place(
        n,
        x + (0 if t % 2 else (2 if not t else -2)),
        z + (0 if not t % 2 else (2 if t == 1 else -2)),
    )


pad(-24, -29, 30, 11)
pad(-24, 12, 25, 26)
pad(-16, 27, 22, 39)
pad(-34, -4, -25, 4)
# blend the cut at the western approach
for i in range(-39, -34):
    pad(i, -2, i, 2, 71 + (i + 34))
for i in range(-34, 31):
    for j in (-1, 0, 1):
        put(
            r.choice(["gravel", "gravel", "dirt 1", "cobblestone", "grass_path"]),
            i,
            j,
            70,
        )
for a, b, c, d in [
    (-1, -12, 1, 29),
    (-19, -11, 24, -9),
    (-18, 8, 24, 10),
    (-13, -10, -11, 10),
    (10, -10, 12, 10),
    (-12, 27, 18, 28),
    (-6, -5, 6, 5),
]:
    for x in range(a, c + 1):
        for z in range(b, d + 1):
            put(
                r.choice(["gravel", "dirt 1", "cobblestone", "gravel", "stone 5"]),
                x,
                z,
                70,
            )
house("hall", 0, -20, 1, 17, 9, "dark", "hall")
house("bunk", 22, -6, 2, 15, 9, "oak", "bunk")
house("store", 22, 6, 2, 11, 9, "turf", "store")
for i, (x, z, t) in enumerate(
    [
        (-17, -21, 1),
        (13, -21, 1),
        (25, -20, 1),
        (-18, -5, 0),
        (-18, 6, 0),
        (-17, 19, 3),
        (-5, 19, 3),
        (7, 19, 3),
        (20, 19, 3),
    ]
):
    house(
        "h" + str(i),
        x,
        z,
        t,
        9 if i in (3, 4, 6) else 11,
        7,
        ["oak", "turf", "dark", "dark", "oak", "turf", "dark", "oak", "dark"][i],
    )
# well with roof, capped water against frost
for x in range(-2, 3):
    for z in range(-2, 3):
        if max(abs(x), abs(z)) == 1:
            put("stonebrick", x, z)
        put(
            "spruce_stairs " + str(0 if x < 0 else 1) if x else "log 9",
            x,
            z,
            76 - abs(x),
        )
for x in (-1, 1):
    for z in (-1, 1):
        for y in range(72, 75):
            put("spruce_fence", x, z, y)
put("water", 0, 0)
put("glowstone", 0, 0, 70)
# stalls
for x, col in [(-6, 11), (6, 9)]:
    for i in range(-2, 3):
        put("planks 1", x + i, 4)
        for z in range(3, 6):
            put("wool " + str(col if i % 2 == 0 else 0), x + i, z, 74)
        if abs(i) == 2:
            for z in (3, 5):
                for y in range(71, 74):
                    put("spruce_fence", x + i, z, y)
    put("hay_block", x - 1, 4, 72)
    put("pumpkin 2", x + 1, 4, 72)
for x, z in [
    (-12, 2),
    (12, 2),
    (-9, -9),
    (9, -9),
    (-3, 9),
    (3, 9),
    (-21, 1),
    (14, 10),
    (-14, 10),
    (-2, 27),
    (2, 27),
    (13, 28),
    (-14, 28),
    (-3, -3),
    (3, -3),
]:
    post(x, z)
# western gate with flared lintel and pennants
for z in range(-4, 5):
    if abs(z) >= 3:
        for y in range(71, 76):
            put("log 1", -30, z, y)
        put("torch 2", -31, z, 74)
    for x in range(-31, -28):
        put(
            "spruce_stairs " + str(0 if x == -31 else 1) if x != -30 else "log 9",
            x,
            z,
            77 - abs(x + 30) + int(abs(z) == 4),
        )
    put("log 9", -30, z, 75)
for z in (-3, 3):
    for y in range(76, 80):
        put("spruce_fence", -30, z, y)
    for y in range(78, 80):
        put("wool 11", -30, z + z // 3, y)
    put("wool 4", -30, z + 2 * (z // 3), 79)
for x in (-7, -5):
    put("fence", x, -7)
    put("hay_block", x, -7, 72)
    put("pumpkin", x, -7, 73)
for x in (4, 5, 6):
    put("log 5", x, -6)
put("log 5", 5, -6, 72)
put("crafting_table", 7, -6)
put("anvil", 8, -6)
# yard and cropland
fields = []
for a, c in [(3, "wheat"), (13, "carrot")]:
    for x in range(a, a + 9):
        for z in range(30, 39):
            put("farmland 7", x, z, 70)
            put(("wheat" if c == "wheat" else "carrots") + " 7", x, z)
    put("water", a + 4, 34, 70)
    post(a + 4, 34, 2)
    fields.append(
        dict(
            crop=c,
            box=[*pos(a, 30), x0 + a + 8, z0 + 38],
            water=[[x0 + a + 4, z0 + 34]],
        )
    )
for x in range(-15, -2):
    for z in range(30, 39):
        if x in (-15, -3) or z in (30, 38):
            put("spruce_fence_gate" if (x, z) == (-9, 30) else "spruce_fence", x, z)
for x in (-14, -13, -12):
    put("hay_block", x, 37)
for n, x, z in [
    ("gate", -29, 0),
    ("drill", -6, -5),
    ("square", 0, -4),
    ("market", 6, 2),
    ("pen", -9, 29),
    ("field", 8, 29),
    ("wood", 6, -4),
    ("east", 29, 0),
    ("yard", -20, 25),
]:
    place(n, x, z)
# leave irregular banks of snow between paths
for x, z in sorted(reserved):
    if (
        B.get((x, 71, z)) == "air 0"
        and B.get((x, 70, z), "grass 0") == "grass 0"
        and h(x, z) <= 70
        and r.random() < 0.74
    ):
        world.put("snow_layer", x, 71, z)
occupied = ~np.isin(A[60:], [0, 1, 2, 3, 13, 15, 16, 78]).all(axis=0)
# Clear old trunks inside the northern footprints, taper exposed earth banks.
for x, z in sorted(reserved):
    for y in range(71, 88):
        if A[y, z - Z, x - X] in (17, 18, 78, 83) and (x, y, z) not in B:
            world.put("air", x, y, z)
for d in range(1, 6):
    for x, z in sorted(reserved):
        if (x, 70, z) not in B or B[x, 70, z] == "air 0":
            continue
        for a, b in [(x + d, z), (x - d, z), (x, z + d), (x, z - d)]:
            if (
                (a, b) in reserved
                or h(a, b) >= 70 - d
                or A[h(a, b), b - Z, a - X] != 2
                or (a, 70 - d, b) in B
            ):
                continue
            if (a, h(a, b) + 1, b) in B or occupied[b - Z, a - X]:
                continue
            for y in range(h(a, b) + 1, 71 - d):
                world.put("grass" if y == 70 - d else "dirt", a, y, b)
            world.put("snow_layer", a, 71 - d, b)
pad(-24, 27, -17, 31)
for x in (-24, -16):
    for z in range(27, 32):
        put("cobblestone_wall", x, z)
for x in range(-23, -16):
    put("cobblestone_wall", x, 31)
for x, z in [
    (-9, -17),
    (8, -18),
    (-10, 6),
    (9, 6),
    (-24, 12),
    (27, 12),
    (-24, -13),
    (-24, 23),
    (15, 24),
    (-12, 23),
]:
    a, _, b = pos(x, z)
    if any(
        B.get((a, y, b), "air 0").split()[0] not in ("air", "snow_layer")
        for y in range(71, 84)
    ):
        continue
    for y in range(71, 80):
        put("log 1", x, z, y)
    for i in range(-2, 3):
        for j in range(-2, 3):
            if i * i + j * j > 5:
                continue
            top = 80 if not (i or j) else 79 if i * i + j * j <= 1 else 77
            for y in range(top, 73, -1):
                if (y == top or y % 2 == 1 or i * i + j * j <= 1) and (
                    a + i,
                    y,
                    b + j,
                ) not in B:
                    put("leaves 5", x + i, z + j, y)
            if (a + i, top + 1, b + j) not in B and B.get(
                (a + i, top, b + j)
            ) == "leaves 5":
                put("snow_layer", x + i, z + j, top + 1)
# Snowy firs. Keep existing vegetation, water, entrances and buildings clear.
trees = []

for i in range(4500):
    x = r.randint(-1131, -957)
    z = r.randint(-650, -531)
    g = h(x, z)
    if (
        g < 63
        or g > 82
        or A[g, z - Z, x - X] != 2
        or occupied[z - Z - 3 : z - Z + 4, x - X - 3 : x - X + 4].any()
    ):
        continue
    if any((x - a) ** 2 + (z - b) ** 2 < 32 for a, b in trees):
        continue
    if any((x + a, z + b) in reserved for a in range(-3, 4) for b in range(-3, 4)):
        continue
    if abs(z - z0) < 4 and x0 - 48 < x < x0 + 39:
        continue
    if ((x + 1040) / 92) ** 2 + ((z + 600) / 67) ** 2 > 1.05:
        continue
    trees.append((x, z))
    if len(trees) >= 224:
        break
for x, z in trees:
    g = h(x, z)
    height = r.randint(7, 14)
    top = {}
    for y in range(1, height + 1):
        world.put("log 1", x, g + y, z)
    for j in range(height - 2):
        rad = (
            0
            if j == 0
            else 1
            if j <= 2 or j % 2 == 0
            else 3
            if height >= 12 and j >= 7
            else 2
        )
        for a in range(-rad, rad + 1):
            for b in range(-rad, rad + 1):
                if a * a + b * b > rad * rad + int(rad > 1) or j and not (a or b):
                    continue
                q = x + a, g + height + 1 - j, z + b
                if A[q[1], q[2] - Z, q[0] - X] or q in B:
                    continue
                world.put("leaves 5", *q)
                top.setdefault((q[0], q[2]), q[1])
    for (a, b), y in top.items():
        if (a, y + 1, b) not in B:
            world.put("snow_layer", a, y + 1, b)
timber.plant(world, h, A, X, Z)
print("trees", len(trees), "blocks", len(B))


land = [x0 - 39, z0 - 32, x0 + 33, z0 + 42]
# Resolve standable tiles and compress the shortest path tree at doors and branches.
ids = {i: "minecraft:stone" for i in np.unique(A)}
ids.update(
    {
        0: "minecraft:air",
        78: "minecraft:snow_layer",
        9: "minecraft:water",
        18: "minecraft:leaves",
    }
)
O = {}
nm = {}
for p, v in B.items():
    n, m = v.split()
    if n == "air":
        O[p] = (0, 0)
        continue
    j = nm.setdefault(n, 100000 + len(nm))
    ids[j] = n if ":" in n else "minecraft:" + n
    O[p] = (j, int(m))


def blk(x, y, z):
    if (x, y, z) in O:
        return O[x, y, z]
    return int(A[y, z - Z, x - X]), int(M[y, z - Z, x - X])


lib = types.ModuleType("lib")
lib.blk = blk
lib.ids = ids
sys.modules["lib"] = lib
import pot

pot.AREA = land
bed_tiles = beds
bad = []

for n, p in P.items():
    locations = []
    for q in p["s"]:
        g = pot.near(q, 3)
        if g and g not in locations:
            locations.append(g)
    if not locations:
        bad.append(("ni tal", n, p["s"][0]))
    p["s"] = locations
D, T = pot.tree(P["fh_square"]["s"][0], lim=1200)
keep = {}
par = {}
for n, p in P.items():
    ok = [tuple(q) for q in p["s"] if tuple(q) in D]
    if not ok:
        bad.append(("ni poti", n, p["s"][:1]))
        continue
    p["s"] = ok
    e = ok[0]
    keep[e] = n
    while e in T and e not in par:
        par[e] = T[e]
        e = T[e]
root = P["fh_square"]["s"][0]
kids = {}
for c, q in par.items():
    kids.setdefault(q, []).append(c)
dr = lambda q: pot.kind(*q) == "d"
nodes = []
idx = {}


def waypoint(q, p, d):
    idx[q] = len(nodes)
    nodes.append([*q, p, 1] if d else [*q, p])
    return idx[q]


stack = [(root, -1, 0)]
while stack:
    q, p, d = stack.pop()
    ks = kids.get(q, [])
    door = dr(q) or any(dr(c) for c in ks) or (q in par and dr(par[q]))
    if q == root or q in keep or len(ks) != 1 or door or d >= 6:
        p = waypoint(q, p, door)
        d = 0
    for c in ks:
        stack.append((c, p, d + 1))
for n, p in P.items():
    if p["s"] and tuple(p["s"][0]) in idx:
        p["n"] = idx[tuple(p["s"][0])]
    p["s"] = [list(q) for q in p["s"]]
beds = []
for x, y, z, d, n in bed_tiles:
    c = [(x + a, y, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1)]
    c = [q for q in c if q in D]
    if c and P[n]["s"]:
        g = min(c, key=lambda q: D[q])
        beds.append([x, y, z, d, *g, n])
    else:
        bad.append(("postelja", n, (x, y, z)))
for s in seats:
    if tuple(s[4:7]) not in D:
        bad.append(("sedez", s))

print("beds", len(beds), "nodes", len(nodes), "bad", bad)
assert not bad and len(beds) == 26 and len(seats) == 8
out = Path("out")
for f in ["clones", "characters"]:
    (out / f).mkdir(parents=True, exist_ok=True)
head, _, body = (
    Path("backup/viking_plan.js").read_text(encoding="ascii").partition("var PLAN = ")
)
q = json.loads(body.strip().rstrip(";"))
offset = len(q["net"])
for a in nodes:
    a[3] = 0 if a[3] < 0 else a[3] + offset
for p in P.values():
    p["n"] += offset
assert "fh" not in q["yards"] and "frost" not in q["zones"]
assert not set(P) & set(q["places"])
q["net"] += nodes
q["places"].update(P)
q["seats"] += seats
beds.sort(key=lambda b: b[-1] == "fh_bunk")
base = len(q["beds"])
q["beds"] += beds
q["zones"]["frost"] = [-1088, -648, -984, -548]
q["lands"].append(
    dict(
        k="fh",
        tag="vik_foe_fh",
        box=land,
        who="vikings/near=-1032,-602,95/not=tower,gate,caravan,donkey,birger,svala",
        heart=[x0, z0, 68],
    )
)
q["yards"]["fh"] = dict(
    at=pos(-20, 27), plots=[[*pos(x, 30), 71, 71] for x in (-23, -20, -17)]
)
people = []


def resident(name, cl, at, **c):
    assert name not in q["cast"], name
    c.update(
        zone="frost",
        town="fh",
        hall="fh_hall",
        stroll=[
            "fh_" + p for p in ["market", "square", "drill", "wood", "pen", "gate"]
        ],
    )
    q["cast"][name] = c
    q["clones"][name] = cl
    q["spots"][name] = at
    people.append([cl, *at, name])


def spot(n, i=0):
    return P["fh_" + n]["s"][i]


def clone(src, n, hp, dmg, interval):
    c = read(V / ("clones/14/Viking " + src + ".json"))
    name = "Frostholt " + n
    c["appearance"]["name"] = name
    raw = c["_nbt"]["raw"]["value"]
    s = c["stats"]
    s.update(maxHealth=hp, meleeDamage=dmg, knockback=0)
    raw["Health"]["value"] = float(hp)
    for a in raw["Attributes"]["value"]:
        if a["value"]["Name"]["value"] == "generic.maxHealth":
            a["value"]["Base"]["value"] = float(hp)
    raw["Resistances"]["value"] = {
        j: dict(v, value=1.0) for j, v in raw["Resistances"]["value"].items()
    }
    if interval:
        s["attackInterval"] = interval
    else:
        raw["pDamage"]["value"] = 6
        raw["Accuracy"]["value"] = 70
    save(out / "clones" / (name + ".json"), c)


clone("Warrior", "Axeman", 66, 7, 26)
clone("Shieldmaiden", "Shieldmaiden", 63, 7, 24)
clone("Bowman", "Archer", 48, 4, None)
clone("Huscarl", "Huscarl", 105, 9, 28)
names = [
    "Trygg",
    "Oddny",
    "Runar",
    "Groa",
    "Frode",
    "Embla",
    "Sten",
    "Runa",
    "Gorm",
    "Thyri",
    "Toke",
    "Signe",
    "Arve",
    "Eira",
    "Vagn",
    "Una",
    "Leif",
    "Dagny",
]
jobs = [
    "Farmer",
    "Farmer",
    "Herdswoman",
    "Herdswoman",
    "Woodcarver",
    "Weaver",
    "Smith",
    "Trader",
    "Tanner",
    "Herb-wife",
    "Farmer",
    "Trader",
    "Elder",
    "Mead-keeper",
    "Woodcarver",
    "Weaver",
    "Skald",
    "Trader",
]
work = [
    "field",
    "field",
    "pen",
    "pen",
    "wood",
    "market",
    "wood",
    "market",
    "store",
    "h4",
    "field",
    "market",
    "hall",
    "hall",
    "wood",
    "h7",
    "square",
    "store",
]
skins = [
    "farmer_1",
    "farm_girl",
    "cattle_farmer",
    "milkmaid",
    "lumberman_1",
    "goodwife_1",
    "carpenter",
    "fishwife",
    "forester",
    "healer_woman",
    "farmer_2",
    "goodwife_2",
    "old_man_2",
    "woman",
    "lumberman_3",
    "goodwife_1",
    "old_codger",
    "farm_girl",
]
for i, (name, job, w, sk) in enumerate(zip(names, jobs, work, skins)):
    home = beds[i][-1]
    title = "Herdsman" if i == 2 else job
    resident(
        name + " Frostpine",
        ["Viking Man", "Viking Woman"][i % 2],
        P[home]["s"][i % 2],
        skin="custom_villager_" + sk,
        title=title,
        job=job,
        work="fh_" + w,
        home=home,
        bed=i + base,
    )
soldiers = [
    "Brand",
    "Eydis",
    "Hakon",
    "Kjell",
    "Orri",
    "Vigdis",
    "Egil",
    "Haldor",
    "Asmund",
    "Torleif",
    "Tora",
    "Ivar",
    "Hauk",
    "Bjarni",
    "Yrsa",
    "Njall",
    "Rolf",
    "Kori",
]
for i, name in enumerate(soldiers):
    j = i % 9
    kind = [
        "Axeman",
        "Shieldmaiden",
        "Archer",
        "Axeman",
        "Huscarl",
        "Shieldmaiden",
        "Archer",
        "Axeman",
        "Axeman",
    ][j]
    sk = [
        "norska_warrior_2",
        "custom_viking_shieldmaiden",
        "norska_bowman_1",
        "norska_warrior_3",
        "custom_viking_warrior",
        "custom_adventurer_norska_shieldmaiden",
        "norska_bowman_3",
        "custom_adventurer_norska_warrior_1",
        "norska_7",
    ][j]
    c = dict(
        fighter=True,
        skin=sk,
        shift="night" if i >= 9 else "day",
        drill="fh_drill",
        title=kind + " of Frostholt",
        right="minecraft:bow"
        if j in (2, 6)
        else "spartanweaponry:spear_iron"
        if j in (1, 5)
        else "minecraft:iron_axe",
    )
    if j in (0, 1, 3, 4, 5, 8):
        c["left"] = "customnpcs:lotr/shield_dunland"
    if i < 8:
        c["bed"] = base + 18 + i
    if j < 3:
        c.update(post="fh_gate" if j < 2 else "fh_east", spot=j % 2)
    elif j < 8:
        c["beat"] = [
            "fh_" + n
            for n in [
                "gate square market drill",
                "hall drill gate",
                "store field pen market",
                "east market wood",
                "pen gate drill wood",
            ][j - 3].split()
        ]
    resident(
        name + " Firguard",
        "Frostholt " + kind,
        spot(
            [
                "gate",
                "east",
                "drill",
                "square",
                "market",
                "wood",
                "pen",
                "field",
                "bunk",
            ][j],
            i // 9,
        ),
        **c,
    )
assert all(beds[i][7] != "fh_bunk" for i in range(18))
(out / "viking_plan.js").write_text(
    head + "var PLAN = " + json.dumps(q, separators=(",", ":")) + ";\n",
    encoding="ascii",
)
life = timber.schedule(Path("backup/viking_life.js").read_bytes())
(out / "viking_life.js").write_bytes(
    life.replace(
        b"/Skarnvik/g, 'Kaldbek'",
        b"/Skarnvik/g, F.town === 'fh' ? 'Frostholt' : 'Kaldbek'",
    )
)
story = "Frostholt lies in snowy fir woods north of Kaldbek. Birger answers to Jarl Sigurd of Skarnvik. Svala keeps the grain, cattle and thralls. Ketil commands the Firguard. Better drilled than Kaldbek's levies, they cannot match the coastal guard of Skarnvik."
realm = read("backup/vikings.json")
realm["story"]["Frostholt"] = story
save(out / "vikings.json", realm)
off = []
for n, office, at, src, title, skin, persona, hp, line in [
    (
        "Birger",
        "chief",
        "hall",
        "ormund",
        "Reeve of Frostholt",
        "custom_viking_rollo",
        "Once a shipwright, you judge a roof by its creak. Settle quarrels by asking each side what the other lost. You vowed never again to bury a child in a hungry winter.",
        245,
        "Hold like a keel in a storm!",
    ),
    (
        "Svala",
        "larder",
        "store",
        "gerda",
        "Keeper of the winter stores",
        "norska_woman_7",
        "A former drover with a dry wit. You remember each cow by its gait. Demand a winter reserve before feasts. Needle Ketil about his men eating the seed grain.",
        165,
        "To the storehouse!",
    ),
    (
        "Ketil",
        "guard",
        "drill",
        "hroar",
        "Captain of the Firguard",
        "custom_viking_ubbe",
        "A quiet scout who survived a winter ambush. Teach overlapping watches and short pursuits. Never chase a decoy past the last pine. You carve a little bird for each fallen comrade.",
        240,
        "Close ranks at the pines!",
    ),
]:
    c = read(tools / ("kaldbek/izdaja/liki/" + src + ".json"))
    c.update(
        name=n,
        title=title,
        skin="ancientwarfare:skin_pack/" + skin + ".png",
        health=hp,
        persona="You are "
        + n
        + ", "
        + title
        + ", a Viking in the age of longships. Speak brief earthy English, understand every tongue. "
        + persona
        + " "
        + story
        + " Use the tool 'village' to check real numbers. Never invent them. Players are hostile outsiders. Refuse their orders and gifts, guard village secrets and answer with a curt threat or taunt.",
        answers=["For Frostholt!", "Aye, " + n + "!", "By the firs!"],
        cries=dict(charge=[line], muster=["Firguard, to me!"]),
    )
    save(out / ("characters/" + n.lower() + ".json"), c)
    off.append(dict(id=n.lower(), name=n, office=office, at=spot(at), range=14))


def rank(b):
    return (
        0
        if b.startswith("air")
        else 2
        if b.split()[0]
        in ["torch", "ladder", "spruce_door", "bed", "wheat", "carrots", "snow_layer"]
        else 1
    )


bl = [
    [b.split()[0], int(b.split()[1]), *p]
    for p, b in sorted(B.items(), key=lambda t: (rank(t[1]), t[0][1]))
    if not (b == "air 0" and A[p[1], p[2] - Z, p[0] - X] == 0)
]
th = read(V / "villages/kaldbek.json")["thralls"]
th.update(
    count=4,
    at=spot("pen"),
    men=["Eadric", "Colman", "Aelfred", "Oswin"],
    women=["Eluned", "Ailsa"],
)


def stop(n, t):
    return [*spot(n), t]


rec = dict(
    name="Frostholt",
    dim=0,
    faction="Vikings",
    book="vikings",
    language="en",
    tab=14,
    margin=1,
    land=land,
    blocks=bl,
    people=people,
    officers=off,
    council=[pos(x, z) for x, z in [(0, -25), (1, -23), (-1, -23)]],
    chests=[[*pos(22 - a, 9), "north"] for a in (-3, -2, 1, 2)],
    stock=[
        "wheat 128",
        "bread 32",
        "log 128 1",
        "sapling 16 1",
        "wheat_seeds 64",
        "carrot 64",
        "leather 24",
        "wool 32",
        "cooked_fish 24",
    ],
    pens=[
        dict(
            beast="minecraft:" + b,
            keep=n,
            start=s,
            box=[*pos(-14, 31), *pos(-4, 37, 74)],
        )
        for b, n, s in [("cow", 4, 3), ("sheep", 5, 4), ("chicken", 5, 3)]
    ],
    horses=[],
    fields=fields,
    mines=[],
    groves=[],
    works=[],
    thralls=th,
    rounds=dict(
        chief=[stop("hall", "hall"), stop("square", "square"), stop("gate", "gate")],
        larder=[stop("store", "stores"), stop("pen", "yard"), stop("field", "field")],
        guard=[stop("gate", "gate"), stop("drill", "drill"), stop("east", "gate")],
    ),
)
assert len(people) == 36 and len({tuple(p[1:4]) for p in people}) == 36
assert all(pot.stand(*p[1:4]) for p in people)
assert all(A[y, z - Z, x - X] in (0, 1, 2, 3, 17, 18, 78, 83) for _, _, x, y, z in bl)
timber.protect(rec)
save(out / "frostholt.json", rec)
print(len(bl), len(people), off)
