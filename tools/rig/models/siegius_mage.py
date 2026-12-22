"""Mysterious Man (Siegius sprite 463, "Battle Mage"): model.  A plain Steve body with a painted 64x64 skin;
3D are the beard, the winged helmet, armour, cape, staff and shield, drawn after the sprite."""
import math

import numpy as np

from siegius_kit import Kit, Material, hash3, inside, rgb

GOLD = Material("452a0c 6f4a12 a07020 c8963a e6bd5c fbe69a", .56, .07)
GOLD_DARK = Material("452a0c 6f4a12 8b6018 a87a26 c8963a", .5, .08)
IRON = Material("121318 1c1e26 292c37 383c4a 4d5264 6e7488", .44, .09)
WHITE = Material("868993 a8abb3 c6c8cc dcdcda efeee8 ffffff", .62, .05)
BEARD = Material("6a717d 949ba5 bcc1c7 d9dcdd eff0ee ffffff", .66, .13, grain="y")
TEAL = Material("003a3e 00575b 00787b 009a9b 14bab7 5fe3da", .55, .07)
TEAL_DARK = Material("00282c 003e42 005458 006d70 008f91", .5, .10, grain="y")
PURPLE = Material("1d0230 32054f 4a0a70 640c97 8018bd a43be0", .50, .08)
LINING = Material("10011c 1b0329 28063d 370a54", .5, .10)
SKIN = Material("0c0706 1a0f0c 2b1a14 40281f 573a2e", .5, .10)
CLOTH = Material("160f0d 241916 33241f 45322a 5a4338", .5, .12)
WOOD = Material("35211a 523628 74503d 97725a bd957a", .52, .12, grain="y")
STRAP = Material("1d130e 33221a 4b3427 654836", .5, .10)
VOID = Material("040306 08070c 0d0c13", .5, .10)
CRYSTAL = Material("0592a0 0cc0c9 25e6e6 7dfcf4 d9fffb ffffff", .50, .16, light=.25)
PLANK = Material("17161a 222127 302e35 3f3c43 514d52", .46, .10, grain="x")

ARM = 11.0                      # shoulder to the middle of the fist
HAND_R, HAND_L = (-6.0, 11.0, 0.0), (6.0, 11.0, 0.0)
TIP = 36.5                      # height of the crystal's middle when the staff stands upright
SEG = 3.0                       # width of one shield panel
BEND = 13.5                     # degrees between two panels
CAPE = ((23.6, 7.4), (16.2, 7.2), (9.0, 7.6))   # top, length of the three cape parts


def skin_painters():
    """Painters of the six Steve parts; positions are model pixels, so every row is a Minecraft row."""

    def head(c):
        p, off = c.p, c.shade(.10, .0)
        out = SKIN.colour(p, off - .12)
        y = p[..., 1]
        hair = y < 26 if c.face == "north" else (p[..., 2] < 0) & (y < 28) | (p[..., 2] > 1.5)
        if c.face != "up":
            out[hair] = BEARD.colour(p, off - .12)[hair]
        dark = y > 28
        out[dark] = VOID.colour(p, off)[dark]
        if c.face == "north":       # sockets: the hat's shadow, only the eyes glow in it
            sock = (y > 27) & (y < 28) & (np.abs(p[..., 0]) > .9) & (np.abs(p[..., 0]) < 3.2)
            out[sock] = VOID.colour(p, off)[sock]
        return out

    def body(c):
        p, off = c.p, c.shade(.16, .05)
        x, y = np.abs(p[..., 0]), p[..., 1]
        out = PURPLE.colour(p, off - .1)
        plate = y > 14
        band = np.floor(y + x * .45) % 3 == 0
        out[plate] = IRON.colour(p, off)[plate]
        out[plate & band] = GOLD_DARK.colour(p, off)[plate & band]
        return out

    def arm(c):
        p, off = c.p, c.shade(.16, .05)
        y = p[..., 1]
        out = PURPLE.colour(p, off)
        fore = y < 15
        out[fore] = CLOTH.colour(p, off)[fore]
        hand = y < 12
        out[hand] = SKIN.colour(p, off + .15)[hand]
        return out

    def leg(c):
        p, off = c.p, c.shade(.16, .05)
        y = p[..., 1]
        out = CLOTH.colour(p, off)
        sole = y < 1
        out[sole] = VOID.colour(p, off)[sole]
        up = y > 8
        out[up] = PURPLE.colour(p, off - .15)[up]
        return out

    return dict(head=head, body=body, arm_r=arm, arm_l=arm, leg_r=leg, leg_l=leg)


SKIN_PARTS = {"head": (0, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "arm_r": (40, 16, 4, 12, 4),
              "arm_l": (32, 48, 4, 12, 4), "leg_r": (0, 16, 4, 12, 4), "leg_l": (16, 48, 4, 12, 4)}


def model():
    k = Kit("mysterious_man", 256, skin=True)
    paint = skin_painters()
    k.bone("root")
    k.bone("orb_tip")
    k.bone("body", "root", (0, 12, 0))
    k.bone("head", "body", (0, 24, 0))
    k.bone("arm_r", "body", (-6, 22, 0))
    k.bone("arm_l", "body", (6, 22, 0))
    k.bone("leg_r", "root", (-2, 12, 0))
    k.bone("leg_l", "root", (2, 12, 0))
    for part, lo, size in (("head", (-4, 24, -4), (8, 8, 8)), ("body", (-4, 12, -2), (8, 12, 4)),
                           ("arm_r", (-8, 12, -2), (4, 12, 4)), ("arm_l", (4, 12, -2), (4, 12, 4)),
                           ("leg_r", (-4, 0, -2), (4, 12, 4)), ("leg_l", (0, 0, -2), (4, 12, 4))):
        k.box(part, lo, size, paint[part], skin=SKIN_PARTS[part])
    face(k)
    helmet(k)
    armour(k)
    cape(k)
    staff(k)
    shield(k)
    return k


def face(k):
    # two narrow slits slanting down to the nose: the only light under the hat
    k.bone("eyes", "head", (0, 27.5, -4), render="glow")
    slit = Material("7ff2f6 c9fdff", .75, 0, light=0, edge=0)
    for e in (-1, 1):
        k.box("eyes", (e * 2.15 - .95, 27.15, -4.12), (1.9, .62, .3), slit, rot=(0, 0, -e * 17))

    k.bone("beard", "head", (0, 25.5, -4))
    wide = [(-4.6, 26), (4.6, 26), (5, 22), (4, 19), (3.2, 16), (2.2, 17), (1.6, 13), (.4, 11), (-.6, 14), (-1.6, 12),
            (-2.4, 16.5), (-3.4, 15), (-4, 19), (-5, 22)]
    k.plate("beard", [(wide, BEARD)], "xy", (-5.2, -3.9), pivot=(0, 25, -4), rot=(-5, 0, 0))
    front = [(-3, 25), (3, 25), (3.2, 20), (2, 16), (1, 15), (0, 12.6), (-1, 16), (-2.2, 15), (-3.2, 20)]
    k.plate("beard", [(front, BEARD)], "xy", (-6.4, -5.2), pivot=(0, 25, -4), rot=(-5, 0, 0))
    for s in (-1, 1):       # drooping moustache and the long locks before the ears
        k.rod("beard", (s * .3, 26.2, -5.6), (s * 3.2, 24.2, -5.9), 1.6, BEARD, d=1.5)
        k.rod("beard", (s * 3.1, 24.7, -5.9), (s * 3.9, 20.4, -6.1), 1.4, BEARD, d=1.3)
        k.rod("beard", (s * 4.7, 28.5, -2.0), (s * 4.9, 22.0, -2.4), 2.6, BEARD, d=1.7)
        k.rod("beard", (s * 4.9, 22.6, -2.4), (s * 4.5, 19.4, -2.9), 1.6, BEARD, d=1.2)


def helmet(k):
    """Two white blades sweeping up and back from a ship's prow, a teal fan between them, gold rim and hook."""
    k.bone("hat", "head", (0, 29, 0))

    def flare(y):
        return .10 * max(0, y - 33) ** 1.42

    white = [(6.6, 25), (6.0, 30), (6.8, 33.6), (9.2, 38), (13.6, 43.2), (8.8, 42.4), (3.4, 39.6), (-.6, 36.6),
             (-3.6, 35.2), (-4, 35), (-4, 30.4), (1.6, 30.4), (3.6, 26.4)]
    rim = [(6.9, 25.6), (6.9, 23.2), (3.0, 23.6), (.6, 28.6), (-4, 28.6), (-4, 30.8), (1.9, 30.8), (4.0, 25.9)]
    for s in (-1, 1):
        def side(a, b, s=s):
            o = flare(b)
            t = 2.0 if b < 36 else 1.7 if b < 40 else 1.2
            gold = inside(rim, np.array(a), np.array(b))
            return (s * (4.05 + o), s * (4.05 + o + t + (.5 if gold else 0)))
        # one row at a time, so the blade leans outwards in fine steps
        k.plate("hat", [(white, WHITE), (rim, GOLD)], "zy", side)
    # prow: every slice a little narrower, the top edge falling towards the point
    for i, (half, top) in enumerate(((4.9, 34.8), (3.9, 34.4), (2.8, 34.0), (1.7, 33.6))):
        z = -5 - i
        k.box("hat", (-half, 30.8 + i * .15, z), (2 * half, top - 30.8 - i * .15, 1), WHITE)
        k.box("hat", (-half - .4, 28.7 + i * .15, z - .15), (2 * half + .8, 2.2, 1.15), GOLD)
    hook = [((-7.4, 30), (-9.4, 33.4)), ((-9.2, 33), (-10.3, 36.8)), ((-10.3, 36.4), (-11.8, 38.4)),
            ((-11.6, 38.3), (-13.4, 37.8)), ((-13.2, 38.2), (-13.6, 36.0))]
    for i, ((z0, y0), (z1, y1)) in enumerate(hook):
        w = 1.9 - i * .14
        k.rod("hat", (0, y0, z0), (0, y1, z1), w, GOLD, over=.25)
    # crown between the blades, and the back plate
    k.box("hat", (-4.05, 31.9, -4), (8.1, 2.4, 10.3), WHITE)
    k.box("hat", (-4.6, 26, 5), (9.2, 8.2, 1.7), WHITE)
    k.box("hat", (-4.9, 23.6, 4.9), (9.8, 2.4, 2.2), GOLD)
    # crest: dark ribs with a bright border
    fan = [(5.6, 33), (4.8, 39.4), (2.0, 42.8), (-1.6, 44.8), (-6.2, 45), (-6.0, 34), (-4.4, 33)]
    core = [(4.4, 33), (3.6, 38.6), (1.2, 41.2), (-1.8, 43), (-4.7, 43.2), (-4.7, 33)]

    def ribs(z, y):
        a = math.degrees(math.atan2(y - 30, z + 1))
        return -.17 if int(a // 9) % 2 else .06
    k.plate("hat", [(fan, TEAL), (core, TEAL_DARK)], "zy", (-1.1, 1.1), detail=ribs)
    k.plate("hat", [(core, TEAL_DARK)], "zy", (-1.6, 1.6), detail=ribs)
    # its tail runs down the back plate to the gold neck guard
    tail = [(5, 35.5), (6.4, 37), (8.2, 34), (8.8, 29), (8.0, 24.6), (6.4, 24.6)]
    k.plate("hat", [(tail, TEAL)], "zy", (-1.1, 1.1))


def bands(mat_a, mat_b, axis, step, first=0):
    """Two materials in turn along an axis."""
    i = "xyz".index(axis)

    def paint(c):
        off = c.shade(.16, .10)
        pick = np.floor((c.p[..., i] - first) / step).astype(int) % 2 == 0
        return np.where(pick[..., None], mat_a.colour(c.p, off), mat_b.colour(c.p, off))
    return paint


def rows(lo, *mats):
    """One material per pixel row from the bottom up."""
    def paint(c):
        off = c.shade(.14, .06)
        i = np.clip(np.floor(c.p[..., 1] - lo + 1e-4).astype(int), 0, len(mats) - 1)
        out = np.empty((c.h, c.w, 4))
        for n, m in enumerate(mats):
            hit = i == n
            if hit.any():
                out[hit] = m.colour(c.p, off)[hit]
        return out
    return paint


def pleats(c):
    """White pleats with a teal and a purple hem (the sprite's skirt and shoulder strips)."""
    off = c.shade(.10, .04)
    a = c.p[..., 0] if c.face in ("north", "south") else c.p[..., 2]
    off = off - np.where(np.floor(a) % 2 == 0, .20, 0)
    y = c.p[..., 1] - c.lo[1]
    out = WHITE.colour(c.p, off)
    low = 2 if c.size[1] > 3.5 else 1
    out[y < low] = TEAL.colour(c.p, off)[y < low]
    if c.size[1] > 3.5:
        out[y < 1] = PURPLE.colour(c.p, off)[y < 1]
    return out


def armour(k):
    def chest(c):
        off = c.shade(.18, .08)
        x, y = np.abs(c.p[..., 0]), c.p[..., 1]
        out = IRON.colour(c.p, off)
        edge = np.floor(y + x * .5) % 4 == 0
        out[edge] = GOLD.colour(c.p, off)[edge]
        return out
    k.box("body", (-4.5, 14, -2.8), (9, 8.6, 5.6), chest)
    k.box("body", (-3.6, 16.4, -3.5), (7.2, 5, 1), chest)
    # gold and teal collar over a purple mantle
    k.box("body", (-5, 22, -3.2), (10, 1.3, 6.4), GOLD)
    k.box("body", (-4.6, 23.1, -3.6), (9.2, 1.4, 7.4), TEAL)
    k.box("body", (-4.9, 24.1, 2.2), (9.8, 2.2, 2.4), PURPLE, rot=(-12, 0, 0))
    # belt of gold plates, purple shirt under it
    k.box("body", (-4.6, 11.4, -2.9), (9.2, 2.2, 5.8), bands(GOLD, GOLD_DARK, "x", 2, -1))
    k.box("body", (-1.6, 11.0, -3.5), (3.2, 3, 1), GOLD)
    k.box("body", (-.6, 11.9, -3.8), (1.2, 1.2, .5), TEAL)
    for s in (-1, 1):
        def m(x, w):
            return x if s > 0 else -x - w
        # hip plate: dark, gold rim and stud
        k.box("body", (m(2.0, 3.6), 8.0, -3.3), (3.6, 3.8, 6.6), IRON, rot=(0, 0, -s * 9), pivot=(s * 3, 12, 0))
        k.box("body", (m(1.9, 4.0), 7.3, -3.6), (4.0, 1.1, 7.2), GOLD, rot=(0, 0, -s * 9), pivot=(s * 3, 12, 0))
        k.box("body", (m(2.9, 1.7), 9.0, -3.9), (1.7, 1.7, .8), GOLD, rot=(0, 0, -s * 9), pivot=(s * 3, 12, 0))
        leg = "leg_l" if s > 0 else "leg_r"
        k.box(leg, (m(.25, 4.4), 4.4, -2.9), (4.4, 4.6, 5.8), pleats)
        k.box(leg, (m(-.3, 4.6), 0, -2.6), (4.6, 1.6, 4.9), CLOTH)
        k.box(leg, (m(-.2, 4.4), 2.6, -2.2), (4.4, 1.2, 4.4), GOLD_DARK)
        # shoulder: dark dome with a gold rim, white strips under it, wide purple sleeve
        arm = "arm_l" if s > 0 else "arm_r"
        turn = dict(rot=(0, 0, -s * 7), pivot=(s * 5, 22, 0))
        k.box(arm, (m(3.6, 5.6), 23.6, -2.9), (5.6, 1.5, 5.8), IRON, **turn)
        k.box(arm, (m(3.4, 6.8), 21.4, -3.5), (6.8, 2.4, 7), IRON, **turn)
        k.box(arm, (m(3.3, 7.3), 20.4, -3.8), (7.3, 1.2, 7.6), GOLD, **turn)
        k.box(arm, (m(3.6, 6.3), 17.6, -3.2), (6.3, 3, 6.4), pleats, **turn)
        k.box(arm, (m(3.8, 5), 14.2, -2.6), (5, 4, 5.2), PURPLE)
        k.box(arm, (m(3.6, 5.5), 13.4, -2.9), (5.5, 1.4, 5.8), PURPLE)
        k.box(arm, (m(3.7, 4.6), 11.9, -2.3), (4.6, 1.4, 4.6), GOLD)
    # tabard with the gold anchor
    k.bone("tabard", "body", (0, 11.5, -3.2))
    cloth = [(-2.6, 11.6), (2.6, 11.6), (2.8, 3.6), (0, 1.6), (-2.8, 3.6)]
    anchor = ["..g..", ".g.g.", "..g..", ".ggg.", "..g..", "..g..", "g.g.g", "ggggg", ".ggg.", "..g.."]
    gold = {(x - 2, 11 - r) for r, line in enumerate(anchor) for x, ch in enumerate(line) if ch == "g"}
    k.plate("tabard", [(cloth, PURPLE)], "xy", (-3.7, -2.9))
    k.plate("tabard", [(lambda a, b: np.array([(math.floor(x), math.floor(y)) in {(q[0], q[1]) for q in gold}
                                               for x, y in zip(a.ravel(), b.ravel())]).reshape(a.shape), GOLD)],
            "xy", (-4.2, -3.6), shape=(-3, 4, 1, 12), rot=None)


def folds(p, y0=0):
    x = p[..., 0]
    f = np.sin(x * .95 + .6) + .45 * np.sin(x * 2.1 + p[..., 1] * .12)
    return f * .13


def cape(k):
    """Three parts that bend one after another; each is five panels wrapped round the back."""
    parent = "body"
    emblem = {}
    art = ["....g....", "...g.g...", "....g....", "..ggggg..", "....g....", "....g....", "....g....", "g...g...g",
           "gg..g..gg", ".gg.g.gg.", "..ggggg..", "....g...."]
    for r, line in enumerate(art):
        for i, ch in enumerate(line):
            if ch == "g":
                emblem[(i - 4, 19 - r)] = 1
    for n, (top, length) in enumerate(CAPE):
        name = f"cape{n + 1}" if n else "cape"
        k.bone(name, parent, (0, top, 3.0 if n == 0 else 3.6))
        parent = name
        low = top - length
        half = (6.6, 7.6, 8.6)[n]
        w = 2 * half / 5
        for i in range(5):
            x0 = -half + i * w
            c0 = i - 2

            def paint(c, i=i, last=n == 2, low=low):
                p = c.p.copy()
                front = c.face == "north"
                off = c.shade(.06, .0) + folds(p)
                out = (LINING if front else PURPLE).colour(p, off - (.05 if n == 0 else 0))
                if c.face == "south":
                    for v in range(c.h):
                        for u in range(c.w):
                            if (math.floor(p[v, u, 0] + .5), math.floor(p[v, u, 1])) in emblem:
                                out[v, u] = GOLD.colour(p[v, u], np.array(off[v, u]))
                if last and not front and c.face not in ("up", "down"):
                    hem = p[..., 1] - low
                    out[(hem > 1) & (hem < 2)] = GOLD.colour(p, off)[(hem > 1) & (hem < 2)]
                return out
            cut = (0, .9, .2, 1.1, .4)[i] if n == 2 else 0
            z = 3.0 + (0, .1, .2)[n] - abs(c0) ** 1.7 * .42
            k.box(name, (x0 - .15, low + cut - (.35 if n < 2 else 0), z), (w + .3, length - cut + (.35 if n < 2 else .2), 1),
                  paint, rot=(0, -c0 * 12, 0))
    # drape over the shoulders
    for s in (-1, 1):
        k.box("cape", (s * 4.6 - 2.6, 22.3, -.6), (5.2, 2, 4.6), PURPLE, rot=(-8, 0, -s * 14))


def staff(k):
    x, y, z = HAND_R
    k.bone("wrist", "arm_r", HAND_R)
    k.bone("staff", "wrist", HAND_R)
    # a crooked pole: every part leans a little
    pts = [(0, -2.2, .5), (0, 2.5, .2), (.3, 8, 0), (0, 13.5, 0), (-.35, 19, .2), (.2, 24, -.1), (0, 28.6, 0)]
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        k.rod("staff", (x + a[0], a[1], z + a[2]), (x + b[0], b[1], z + b[2]), 1.7 if i else 2.0, WOOD, over=.2, twist=8 * (i % 3))
    k.box("staff", (x - 1.3, -3, z - .8), (2.6, 1.6, 2.6), GOLD_DARK)
    for h, tilt in ((15.6, 24), (17.6, -24), (21.6, 24), (23.6, -24), (8.2, 0)):
        k.box("staff", (x - 1.25, h - .5, z - 1.25), (2.5, 1.0, 2.5), GOLD, rot=(tilt * .6, 0, tilt))
    # claw: four bent twigs round the stone
    for a in range(4):
        t = math.radians(45 + 90 * a)
        dx, dz = math.cos(t), math.sin(t)
        long = (6.4, 4.6, 5.6, 4.2)[a]
        p = [(0, 27.6), (2.7, 30.4), (3.2, 30.4 + long * .55), (2.2, 30.4 + long)]
        for i, ((r0, y0), (r1, y1)) in enumerate(zip(p, p[1:])):
            k.rod("staff", (x + dx * r0, y0, z + dz * r0), (x + dx * r1, y1, z + dz * r1), 1.5 - .3 * i, WOOD, over=.15)
    k.bone("crystal", "staff", (x, TIP, z), render="glow")
    for (ox, oy, oz), (w, h), rot in (((0, 0, 0), (3.4, 7.4), (6, 20, 8)), ((.9, -.6, .5), (2.8, 5.4), (-14, 50, -18)),
                                      ((-1.0, -.3, -.4), (2.6, 5.8), (12, -30, 20)), ((0, .4, -1.0), (2.2, 5.0), (24, 10, 4)),
                                      ((.2, 1.6, .3), (2.0, 7.0), (-6, 40, 10))):
        k.box("crystal", (x + ox - w / 2, TIP + oy - h / 2, z + oz - w / 2), (w, h, w), CRYSTAL, rot=rot)
    flare(k, "halo", "staff", (x, TIP, z), 11, "1fd6e0", .62)


def flare(k, name, parent, at, radius, colour, power):
    """A round pixel glow that always faces the camera."""
    k.bone(name, parent, at, render="flare")

    def paint(c):
        d = np.hypot(c.p[..., 0] - at[0], c.p[..., 1] - at[1]) / radius
        a = np.clip(1 - d, 0, 1) ** 1.7 * power
        a = np.round(a * 14) / 14         # steps, as drawn by hand
        out = np.empty((c.h, c.w, 4))
        white = np.clip(1.5 - d * 5, 0, 1)[..., None]
        out[..., :3] = rgb(colour) * (1 - white) + 255 * white
        out[..., 3] = a * 255
        return out
    k.box(name, (at[0] - radius, at[1] - radius, at[2]), (2 * radius, 2 * radius, 0), paint, faces=("north",))


# ---------------------------------------------------------------------------------------- the shield
def shield(k):
    """A tall curved shield (Roman scutum): gold frame, two horns curling in over the top, teal waves."""
    x, y, z = HAND_L
    k.bone("wrist_l", "arm_l", HAND_L)
    k.bone("shield", "wrist_l", HAND_L)
    base = 11 - 12.0        # the fist holds the middle of the back
    zf = z - 3.2            # front of the middle panel

    def horns(a, b):
        out = (a / 7.6) ** 2 + ((b - 20) / 8.2) ** 2 < 1
        hole = a ** 2 / 4.2 ** 2 + ((b - 24.2) / 4.4) ** 2 < 1
        gap = (np.abs(a) < 1.6) & (b > 25)
        return out & ~hole & ~gap & (b > 19)

    def field(a, b):
        return (np.abs(a) < 7.5) & (b > .0) & (b < 22) & ~(a ** 2 / 4.2 ** 2 + ((b - 24.2) / 4.4) ** 2 < 1)

    def frame(a, b):
        return field(a, b) & ((np.abs(a) > 5.5) | (b < 2.2)) | horns(a, b)

    def bevel(a, b):
        return field(a, b) & ((np.abs(a) > 4.5) | (b < 3.2)) & ~frame(a, b)

    lobes = dict(zip(range(18, 3, -1), (1, 2, 3, 4, 4, 4, 3, 2, 3, 4, 4, 4, 3, 2, 1)))

    def lobe(a, b, less=0):
        w = np.vectorize(lambda q: lobes.get(math.floor(q), -9))(b)
        return np.abs(a) <= w - less

    def wave(a, b):
        return lobe(a, b)

    def crest(a, b):        # the light falls on each lobe from the upper left
        return lobe(a, b) & (a < 1) & ~(lobe(a - 1, b) & lobe(a, b + 1))

    bright = Material("32054f 640c97 8018bd a43be0 c56cf5", .52, .05)
    light = Material("006d70 008f91 0db0ae 4fdcd3 a8fbef", .58, .06)
    layers = [(field, PURPLE), (bevel, bright), (wave, TEAL), (crest, light), (frame, GOLD)]

    def back(c):
        """Dark iron planks, purple rim and a leather strap."""
        off = c.shade(.05, 0)
        b = c.p[..., 1] - base
        out = PLANK.colour(c.p, off - np.where(np.floor(b) % 4 == 0, .28, 0))
        a = c.art
        rimm = (np.abs(a) > 6) | (b < 1.4) | (b > 20)
        out[rimm] = PURPLE.colour(c.p, off - .1)[rimm]
        strap = np.abs(b - 12) < 1.1
        out[strap & ~rimm] = STRAP.colour(c.p, off)[strap & ~rimm]
        return out

    A, B = np.meshgrid(np.arange(-8, 8) + .5, np.arange(0, 29) + .5)
    # drawing columns are 1 px; the shield is 15 px wide, columns -7.5..7.5
    cols = np.arange(-7, 8)
    grid = {}
    for a in cols:
        for b in range(0, 29):
            for i, (test, _) in enumerate(layers):
                if test(np.array(float(a)), np.array(b + .5)):
                    grid[(a, b)] = i
    off = {}
    for (a, b), i in grid.items():
        o = (.17 if grid.get((a, b + 1), -1) != i else 0) - (.17 if grid.get((a, b - 1), -1) != i else 0)
        o += (.08 if grid.get((a - 1, b), -1) != i else 0) - (.12 if grid.get((a + 1, b), -1) != i else 0)
        off[(a, b)] = o
    radius = SEG / 2 / math.tan(math.radians(BEND / 2))
    raised = {4: 1.0, 2: .6, 3: .6, 1: 0, 0: 0}
    for n in range(-2, 3):
        t = math.radians(n * BEND)
        cx, cz = x + radius * math.sin(t), zf + radius * (1 - math.cos(t))
        mine = {(a, b): i for (a, b), i in grid.items() if (a + 7) // 3 - 2 == n}
        from siegius_kit import rectangles

        def art(c, n=n, cx=cx):
            c.art = c.p[..., 0] - cx + n * SEG
            return c.art

        def paint(c, n=n, cx=cx):
            a = np.clip(np.floor(art(c) + .5).astype(int), -7, 7)
            b = np.floor(c.p[..., 1] - base + 1e-4).astype(int)
            if c.face == "south":
                return back(c)
            out = np.zeros((c.h, c.w, 4))
            for v in range(c.h):
                for u in range(c.w):
                    q = (a[v, u], b[v, u])
                    if q not in grid:
                        q = min(grid, key=lambda g: abs(g[0] - q[0]) + abs(g[1] - q[1]))
                    e = off[q] if c.face == "north" else {"up": .15, "down": -.3}.get(c.face, -.1)
                    out[v, u] = layers[grid[q]][1].colour(c.p[v, u], np.array(e))
            return out
        for a, b, w, h in rectangles(mine, lambda a, b: (raised[grid[(math.floor(a), math.floor(b))]],)):
            up = raised[grid[(a, b)]]
            lo = (cx + (a - .5) - n * SEG, base + b, cz - .6 - up)
            k.box("shield", lo, (w, h, 1.2 + up), paint, rot=(0, -math.degrees(t), 0), pivot=(cx, base + b, cz))
    # a cold gem between the horns
    k.box("shield", (x - 1.5, base + 17.9, zf - 1.9), (3, 3, 1.4), GOLD, rot=(0, 0, 45))
    k.bone("gem", "shield", (x, base + 19.4, zf - 2), render="glow")
    k.box("gem", (x - .9, base + 18.5, zf - 2.3), (1.8, 1.8, 1), CRYSTAL, rot=(0, 0, 45))
