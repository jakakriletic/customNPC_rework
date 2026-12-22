"""Behemoth (Siegius sprite 579, "gaul_giant"): a masked giant with a painted tree trunk on his shoulder.

Drawn at a man's size and enlarged twice (SCALE), with the colours of the Mace Rider: he is of the same tribe.
The shape carries the look (broad chest, narrow waist, big fists); the paint stays plain."""
import math

import numpy as np

from siegius_kit import Kit, Material, hash3
import siegius_rider as tribe

SCALE = 2


def calm(m, noise):
    """The same colours with less speckle: his surfaces are big."""
    return Material(" ".join("%02x%02x%02x" % tuple(int(v) for v in c) for c in m.ramp), m.base, noise, m.grain, m.light, m.edge)


SKIN, BROWN, LEATHER = calm(tribe.SKIN, .035), calm(tribe.BROWN, .045), calm(tribe.LEATHER, .05)
IRON, STEEL, BLUE, HAIR = calm(tribe.IRON, .04), calm(tribe.STEEL, .04), calm(tribe.BLUE, .05), calm(tribe.HAIR, .12)
WOAD = Material("4353c4 6076ea 7d93ff a3b4ff", .60, .05, light=.12, edge=.06)
LINEN = Material("4a4131 6c6049 8c7f62 a6997a bdb191", .60, .05, light=.16, edge=.06)
BEARD = Material("1c0a08 30120d 471d15 5e2a1f 793b2b", .52, .13, grain="y", light=.22, edge=.05)
BARK = Material("0d090e 1a131b 271d28 352936 463747", .50, .07, light=.12, edge=0)
WOOD = Material("4a3843 665060 83697b a08497", .52, .03, light=.06, edge=0)
RUNE = Material("0b6fb4 1f9be6 62ccfa", .5, .10, light=0, edge=0)
SHADOW = Material("070505 0f0a09", .5, .1)
EYE = Material("e6f6ff", .5, 0, light=0, edge=0)

# joints in the drawing's units, left side (the right one is mirrored)
LEG = ((3.4, 11, 0), (3.4, 6, 0), (3.4, 2, 0))              # hip, knee, ankle
ARM = ((11.6, 25, 0), (11.6, 16.5, 0), (11.6, 5.4, 0))      # shoulder, elbow, middle of the fist
LOG, THICK = 35, 6                                          # length and half thickness
BUTT = (11.6, 5.4, 0.0)                                     # middle of its near end; in the model it points forward
RINGS = (8, 27)


def model():
    k = Kit("behemoth", 128, scale=SCALE)
    k.bone("root")
    k.bone("pelvis", "root", (0, 11, 0))
    hips(k)
    k.bone("torso", "pelvis", (0, 12.5, 1))
    torso(k)
    head(k)
    for s in (-1, 1):
        arm(k, s)
        leg(k, s)
    log(k)
    return k


def across(c):
    return c.p[..., 0] if c.face in ("north", "south", "up", "down") else c.p[..., 2]


def put(out, where, mat, c, off):
    out[where] = mat.colour(c.p, np.broadcast_to(off, where.shape))[where]
    return out


def linen(c):
    """Bandage: a darker line under every third row, slightly askew."""
    off = c.shade(LINEN.light, LINEN.edge)
    if c.face in ("up", "down"):
        return LINEN.colour(c.p, off)
    row = np.floor(c.p[..., 1]) + np.floor(across(c) / 5)
    return LINEN.colour(c.p, off - .30 * (np.mod(row, 3) == 0))


def fringe(k, bone, x0, x1, top, low, at, mat, seed, axes="xy"):
    cells = {}
    for a in range(math.floor(x0), math.ceil(x1)):
        hem = low + (a % 2) + (1 if hash3((a, seed, 1), seed) > .2 else 0)
        for y in range(int(hem), int(top)):
            p = np.array([a, y, at] if axes == "xy" else [at, y, a], float)
            cells[(a, y)] = tuple(mat.colour(p, np.array(.10 * (a % 3 == 0) - .10 * (y == hem))))
    k.card(bone, cells, axes, at)


# ------------------------------------------------------------------------------------------------ body
def hips(k):
    def kilt(c):
        return BLUE.colour(c.p, c.shade(.2, .05) - .16 * (np.mod(np.floor(across(c)), 3) == 0))
    k.box("pelvis", (-6.4, 9.6, -4.6), (12.8, 2.6, 9.2), kilt)
    for s in (-1, 1):       # the lower half goes with each leg
        half = "skirt_l" if s > 0 else "skirt_r"
        k.bone(half, "pelvis", (s * 3.4, 10.6, 0))
        x0 = min(0, s * 7)
        k.box(half, (x0, 6.4, -5.2), (7, 3.9, 10.4), kilt)
        for z in (-5.26, 5.26):
            fringe(k, half, x0, x0 + 7, 7, 4, z, BLUE, 3)
        fringe(k, half, -5, 5, 7, 4, s * 7.06, BLUE, 5, "zy")
    k.box("pelvis", (-6.8, 11.6, -5), (13.6, 2, 10), LEATHER)
    k.bone("pelt", "pelvis", (0, 12, -5))
    k.plate("pelt", [([(-4, 12), (4, 12), (4, 8), (3, 8), (3, 6), (2, 6), (2, 5), (1, 5), (1, 3), (-1, 3), (-1, 5), (-2, 5), (-2, 7), (-3, 7),
                       (-3, 8), (-4, 8)], HAIR)], "xy", (-6.4, -5.3))
    k.bone("tail", "pelvis", (0, 11.6, 5.2))
    k.plate("tail", [([(-4, 12), (4, 12), (4, 5), (3, 5), (3, 3), (1, 3), (1, 4), (-1, 4), (-1, 2), (-3, 2), (-3, 4), (-4, 4)], BLUE)], "xy", (5.3, 6.1))


def torso(k):
    k.box("torso", (-5.5, 13, -3.6), (11, 5.6, 7.4), linen)

    def chest(c):
        off = c.shade(SKIN.light, .08)
        x, y = c.p[..., 0], c.p[..., 1]
        out = SKIN.colour(c.p, off)
        if c.face == "south":               # spine and the lower edge of the shoulder blades
            put(out, (np.abs(x) < .9) & (y < 26), SKIN, c, off - .22)
            put(out, (np.floor(y) == 21) & (np.abs(x) > 2) & (np.abs(x) < 7), SKIN, c, off - .18)
        return out
    k.box("torso", (-8.6, 18, -4.6), (17.2, 9, 9.4), chest)

    def breast(c):
        off = c.shade(.10, .07)
        out = SKIN.colour(c.p, off + .04)
        y = c.p[..., 1]
        put(out, (y > 22.9) & (y < 25), WOAD, c, off * .6)
        return out
    for x in (-8, .5):
        k.box("torso", (x, 20.8, -5.6), (7.5, 5.6, 1.4), breast)
    k.box("torso", (-5.4, 26.6, -3.4), (10.8, 2.2, 7.6), SKIN)
    k.rod("torso", (7, 25.8, -5.7), (-6, 14.4, -4.4), 2.6, LEATHER, d=1.2)
    k.rod("torso", (7, 25.8, 5.0), (-6, 14.4, 4.3), 2.6, LEATHER, d=1.2)
    # the round iron plate on his breast
    ring = lambda r: (lambda a, b: a * a + (b - 18) ** 2 < r * r)
    k.plate("torso", [(ring(3.7), IRON)], "xy", (-7.2, -5.9), shape=(-5, 5, 13, 23), light=.12)
    k.box("torso", (-1.5, 16.5, -8), (3, 3, 1), STEEL)


# ------------------------------------------------------------------------------------------------ head
def head(k):
    k.bone("head", "torso", (0, 27, -4))
    k.box("head", (-4.5, 26, -10.4), (9, 8, 8.6), lambda c: SHADOW(c) if c.face == "north" else BEARD.colour(c.p, c.shade(.2, .05) - .12))
    k.bone("eyes", "head", (0, 29.5, -10), render="glow")
    for s in (-1, 1):
        k.box("eyes", (s * 2.6 - .9, 29.2, -11.3), (1.8, .6, .2), EYE, rot=(0, 0, -s * 14))
    # iron mask with three slits and a ridge
    face = [(-5, 31), (5, 31), (5, 26), (4, 26), (4, 25), (3, 25), (3, 24), (-3, 24), (-3, 25), (-4, 25), (-4, 26), (-5, 26)]
    slit = lambda y, w: [(-w, y), (w, y), (w, y + 1), (-w, y + 1)]
    k.plate("head", [(face, IRON), (slit(29, 4), SHADOW), (slit(27, 4), SHADOW), (slit(25, 3), SHADOW)], "xy", (-11.2, -10.2))
    k.box("head", (-.5, 24, -11.8), (1, 7, .8), STEEL)
    # leather cap, linen band, flaps over the ears and the neck
    k.box("head", (-5.3, 30.8, -11.8), (10.6, 3, 10.8), linen)
    k.box("head", (-5, 33.6, -11.4), (10, 1.8, 10), BROWN)
    k.box("head", (-4, 35.2, -10.4), (8, 1.2, 8), BROWN)
    for s in (-1, 1):
        flap = "flap_l" if s > 0 else "flap_r"
        k.bone(flap, "head", (s * 5, 31.4, -6))
        k.box(flap, (s * 5.2 - .6, 25.4, -8.6), (1.2, 6, 5), BROWN, rot=(0, 0, s * 6), pivot=(s * 5, 31.4, -6))
    k.bone("nape", "head", (0, 31.4, -1.6))
    k.box("nape", (-4.7, 25.6, -2.2), (9.4, 6, 1.2), BROWN, rot=(14, 0, 0), pivot=(0, 31.4, -1.6))
    # beard: a block with two jagged layers in front and two short braids
    k.bone("beard", "head", (0, 26, -9))
    k.box("beard", (-5.2, 22.4, -10.4), (10.4, 4, 6.6), BEARD)
    k.plate("beard", [([(-6, 27), (-5, 27), (-5, 26), (-3, 25), (-3, 24), (3, 24), (3, 25), (5, 26), (5, 27), (6, 27), (6, 22), (5, 22), (5, 23),
                        (4, 23), (4, 20), (3, 20), (3, 21), (2, 21), (2, 20), (1, 20), (1, 19), (-1, 19), (-1, 20), (-2, 20), (-2, 21), (-3, 21),
                        (-3, 20), (-4, 20), (-4, 23), (-5, 23), (-5, 22), (-6, 22)], BEARD)], "xy", (-11.4, -10.2))
    k.plate("beard", [([(-3, 24), (3, 24), (3, 22), (2, 22), (2, 21), (-2, 21), (-2, 22), (-3, 22)], BEARD)], "xy", (-12.2, -11.3))


# ------------------------------------------------------------------------------------------------ limbs
def arm(k, s):
    side = "l" if s > 0 else "r"
    upper, fore, hand = f"arm_{side}", f"fore_{side}", "handL" if s > 0 else "handR"
    (x, y, z), (_, ey, _), _ = ARM
    k.bone(upper, "torso", (s * x, y, z))

    def bare(c):
        off = c.shade(SKIN.light, .06)
        out = SKIN.colour(c.p, off)
        h = c.p[..., 1]
        return put(out, (h > 18) & (h < 20), WOAD, c, off * .6)
    k.box(upper, (s * x - 3, 15.8, -3), (6, 10, 6), bare)

    def pad(c):
        off = c.shade(.22, .12)
        out = BROWN.colour(c.p, off)
        if c.face in ("north", "south", "up"):      # one crooked seam
            a, h = c.p[..., 0] - s * x, c.p[..., 1]
            put(out, np.floor(a) == (0 if c.face == "up" else np.floor((h - 25) / 2)), LEATHER, c, off - .1)
        return out
    k.box(upper, (s * (x + .2) - 4.4, 23.2, -4.7), (8.8, 4.2, 9.4), pad)
    k.box(upper, (s * (x + .2) - 3.4, 27.2, -3.7), (6.8, 1.4, 7.4), pad)
    k.box(upper, (s * (x + .5) - 4.1, 21, -4.3), (8.2, 2.8, 8.6), LEATHER, rot=(0, 0, s * 7), pivot=(s * x, 24, 0))

    k.bone(fore, upper, (s * x, ey, z))
    k.box(fore, (s * x - 3.3, 13, -3.3), (6.6, 4.4, 6.6), linen)

    def guard(c):
        off = c.shade(.18, .06)
        out = IRON.colour(c.p, off + .10)
        h = np.floor(c.p[..., 1])
        return put(out, (h == 12) | (h == 7), STEEL, c, off * .5) if c.face not in ("up", "down") else out
    k.box(fore, (s * x - 3.7, 7.4, -3.7), (7.4, 6, 7.4), guard)
    k.bone(hand, fore, (s * x, 7.6, z))

    def fist(c):
        off = c.shade(.16, .06)
        out = SKIN.colour(c.p, off)
        if c.face in ("east", "west", "down"):
            put(out, np.mod(np.floor(c.p[..., 2]), 2) == 0, SKIN, c, off - .16)
        return out
    k.box(hand, (s * x - 3.1, 2.4, -3.2), (6.2, 5.6, 6.4), fist)
    k.box(hand, (s * (x - 2) - 1.2, 3.4, -4.4), (2.4, 3.4, 2.2), SKIN)


def leg(k, s):
    side = "l" if s > 0 else "r"
    up, low, foot = f"leg_{side}", f"shin_{side}", f"foot_{side}"
    (x, y, z), (_, ky, _), (_, ay, _) = LEG
    k.bone(up, "pelvis", (s * x, y, z))
    k.box(up, (s * x - 2.7, 5.4, -2.8), (5.4, 6, 5.6), BROWN)
    k.bone(low, up, (s * x, ky, z))
    k.box(low, (s * x - 2.4, 1.6, -2.5), (4.8, 5, 5), LEATHER)
    k.box(low, (s * x - 2.9, 4.2, -3), (5.8, 2, 6), HAIR)
    k.bone(foot, low, (s * x, ay, z))
    k.box(foot, (s * x - 2.8, 0, -5), (5.6, 2.6, 8), BROWN)
    k.box(foot, (s * x - 2.9, .05, -5.5), (5.8, 1.6, 2), IRON)


# ------------------------------------------------------------------------------------------------ log
def log(k):
    k.bone("held_log", "handL", BUTT)
    bx, by, bz = BUTT

    def skin(c):
        """Bark in long strips; at two places it is torn off and the bare wood painted blue."""
        s = bz - c.p[..., 2]                # distance from the near end
        if c.face in ("north", "south"):
            r = np.hypot(c.p[..., 0] - bx, c.p[..., 1] - by)
            out = WOOD.colour(c.p, -.22 * (np.mod(np.floor(r), 2) == 0))
            return put(out, r > THICK - 1.1, BARK, c, .1)
        flat = c.face in ("up", "down")
        u = np.floor((c.p[..., 0] - bx) if flat else (c.p[..., 1] - by))
        lit = {"up": .14, "down": -.14}.get(c.face, 0)
        strip = np.floor((u + 21) / 3)
        gap = np.mod(u + 21, 3) == 0
        cut = np.floor(s + 5 * hash3(np.stack([strip, strip * 0 + flat, strip * 0], -1), 31)) % 13 == 0
        out = BARK.colour(c.p, lit + .10 * hash3(np.stack([strip, np.floor(s / 13), strip * 0], -1), 37) - .26 * (gap | cut))
        torn = np.where(np.mod(u, 2) == 0, .6, -.4)
        for at in RINGS:
            put(out, np.abs(s - at) < 2.4 + torn, WOOD, c, lit - .1)
            put(out, np.abs(s - at) < 1.1, RUNE, c, lit)
        return out

    def glow(c):
        s = bz - c.p[..., 2]
        out = np.zeros((c.h, c.w, 4))
        for at in RINGS:
            hit = np.abs(s - at) < 1.1
            out[hit] = RUNE.colour(c.p, np.zeros(s.shape))[hit]
        return out
    k.bone("runes", "held_log", BUTT, render="glow")
    for hx, hy, cut in ((THICK, 4, 0), (4, THICK, 0), (5, 5, .5)):
        k.box("held_log", (bx - hx, by - hy, bz - LOG + cut), (2 * hx, 2 * hy, LOG - 2 * cut), skin)
        for at in RINGS:
            k.box("runes", (bx - hx - .06, by - hy - .06, bz - at - 2), (2 * hx + .12, 2 * hy + .12, 4), glow, faces=("east", "west", "up", "down"))
    a = np.array([bx + 1.5, by - 5, bz - 17.0])
    k.rod("held_log", a, a + np.array([1.6, -3.6, .8]), 2.6, lambda c: WOOD(c) if c.face == "down" else BARK(c))
