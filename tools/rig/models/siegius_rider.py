"""Mace Rider (Siegius sprite 573, "gaul_mace"): a horned Gaul with a long chain mace on a huge boar."""
import math

import numpy as np

from siegius_kit import Kit, Material, hash3, inside, rgb

FUR = Material("241a13 35291f 47392c 5a4838 6f5a46 8a735a", .54, .13, grain="y", light=.30, edge=.05)
MANE = Material("050506 0c0c0e 151519 202027 2f2f39", .46, .16, grain="y")
SNOUT = Material("4a2c2c 663e3c 835450 9c6a63 b5857b", .5, .07)
IVORY = Material("6b5c40 948263 b5a37f d0c19c e8dcbd f7f0dc", .60, .08)
HORN = Material("5e5038 8a7a58 ad9c76 cbbb94 e2d6b4", .56, .14)
LEATHER = Material("0b0a09 141210 1f1b18 2c2722 3d362f", .48, .10)
BROWN = Material("1a100c 2b1c16 3f2b23 553b31 6e5044 8a6759", .50, .11)
IRON = Material("15161a 24262b 363940 4b4f58 676c77 8b919e", .48, .11)
STEEL = Material("2a2c33 41444d 5c606b 7a7f8c 9ca2ae c4c9d1", .52, .08)
BLUE = Material("04233c 063556 084a76 0b6199 1c7fbd 4ba4da", .52, .10)
SKIN = Material("6d4736 8d6049 ad7c61 c6967a d9af94", .58, .07)
HAIR = Material("0e0908 1a1210 281c18 382822 4a362e", .5, .16, grain="y")
SHADOW = Material("070505 0f0a09 17100e", .5, .1)
EYE = Material("ffffff", .5, 0)
GLINT = Material("eef4f6", .5, 0)
RUST = Material("2b1210 47201a 632f24", .5, .1)

HAND = (-6.0, 20.0, 6.0)        # right fist, arm hanging
SADDLE = (0.0, 19.0, 5.0)
TOP = (-6.0, 34.4, 3.0)         # end of the handle, where the chain hangs
CHAIN = 19.5                    # handle end to the middle of the ball
LEGS = {"fr": (-4.6, 10, -5), "fl": (4.6, 10, -5), "br": (-4.2, 11, 14), "bl": (4.2, 11, 14)}


def model():
    k = Kit("mace_rider", 256)
    k.bone("root")
    k.bone("boar", "root", (0, 11, 4))
    torso(k)
    boar_head(k)
    boar_legs(k)
    tail(k)
    harness(k)
    k.bone("rider", "root", SADDLE)
    man(k)
    helmet(k)
    flail(k)
    return k


# ------------------------------------------------------------------------------------------------ boar
SLICES = ((-12, -7, 6.0, 5.5, 18.5), (-7.5, .5, 7.8, 4, 20.5), (0, 7.5, 7.4, 4.4, 18.6), (7, 13.5, 6.8, 5.4, 17.2),
          (13, 19, 5.6, 6.6, 15.8))


def fringe(k, bone, z0, z1, top, x, seed, long=5.0, axes="zy", mat=FUR, dark=-.08):
    """Ragged locks of fur: a flat picture with a torn lower edge."""
    cells = {}
    for z in range(math.floor(z0), math.ceil(z1)):
        n = hash3((z, seed, 3), seed)
        drop = long * (.55 + .45 * n) + (1.5 if z % 3 == 0 else 0)
        for i in range(int(round(drop)) + 1):
            y = math.floor(top) - i
            cells[(z, y)] = tuple(mat.colour(np.array([z, y, x]), np.array(dark - .05 * i + .1 * (z % 3 == 0))))
    k.card(bone, cells, axes, x)


def torso(k):
    def coat(c):
        off = c.shade(.34, 0)
        # lighter flank, dark spine
        off = off + np.where(c.p[..., 1] > 17.5, -.22, 0) + .10 * np.sin(c.p[..., 2] * .55 + c.p[..., 1] * .35)
        return FUR.colour(c.p, off)
    for z0, z1, half, low, high in SLICES:
        k.box("boar", (-half, low + 2.4, z0), (2 * half, high - low - 4.8, z1 - z0), coat)
        k.box("boar", (-half + 1.4, low + .9, z0), (2 * half - 2.8, high - low - 1.9, z1 - z0), coat)
        k.box("boar", (-half + 3.2, low, z0), (2 * half - 6.4, high - low, z1 - z0), coat)
    for s in (-1, 1):
        fringe(k, "boar", -11, 0, 7, s * 7.0, 11 + s, 5.6)
        fringe(k, "boar", 0, 9, 7, s * 6.5, 21 + s, 4.6)
        fringe(k, "boar", 9, 19, 9, s * 5.9, 31 + s, 4.4)
        fringe(k, "boar", -9, 1, 5.6, s * 4.6, 41 + s, 4.2)
    fringe(k, "boar", -6, 6, 9, -12.05, 51, 6.6, axes="xy")
    fringe(k, "boar", -5, 5, 13, 19.05, 61, 6.0, axes="xy")
    spikes(k, "boar", [(-11, -7, -9.5, 29), (-8.5, -4.5, -5.4, 32.5), (-6, -2, -1.6, 32), (-3.5, .5, 1.6, 28.5)], 18)
    spikes(k, "boar", [(14, 17, 18.4, 18.6), (16.4, 19, 20.6, 17.6)], 15, FUR, (-3.2, -1.1, 1.1, 3.2), .6)


def spikes(k, bone, tufts, base, mat=MANE, rows=(-3.4, -1.7, 0, 1.7, 3.4), step=3.0):
    """Bristles in rows, the middle row highest, so from the front they make one pointed mass."""
    for n, x in enumerate(rows):
        layers = []
        out = abs(n - len(rows) // 2)
        for i, (z0, z1, tz, ty) in enumerate(tufts):
            top = ty - step * out - (1.3 if (i + n) % 2 else 0)
            shift = (.8 if n % 2 else 0)
            z0, z1, tz = z0 + shift, z1 + shift, tz + shift
            low = base - .8 * out
            layers.append(([(z0, low), (z0 + .5, low + (top - low) * .45), (tz, top),
                            (z1 - .3, low + (top - low) * .4), (z1, low)], mat))
        k.plate(bone, layers, "zy", (x - .75, x + .75))


def boar_head(k):
    k.bone("bhead", "boar", (0, 14, -9), rotation=(24, 0, 0))

    def hide(c):
        off = c.shade(.26, .04)
        x, y, z = np.abs(c.p[..., 0]), c.p[..., 1], c.p[..., 2]
        out = FUR.colour(c.p, off + np.where(y > 15.5, -.1, .02))
        if c.face in ("east", "west"):      # black patch round the eye, as in the sprite
            patch = ((z + 15.2) / 2.7) ** 2 + ((y - 14.2) / 1.9) ** 2 < 1
            out[patch] = SHADOW.colour(c.p, off)[patch]
        return out
    k.box("bhead", (-5.6, 8.6, -17.6), (11.2, 9.4, 10), hide)
    k.box("bhead", (-4.4, 7.4, -17), (8.8, 11.8, 9.6), hide)
    k.box("bhead", (-4.6, 8.4, -20.6), (9.2, 7.6, 3.4), hide)
    k.box("bhead", (-3.5, 8.2, -26), (7, 5.9, 6), hide)
    k.box("bhead", (-2.8, 13.6, -24.6), (5.6, 1.4, 5), hide)
    k.bone("jaw", "bhead", (0, 9, -14))
    k.box("jaw", (-2.9, 6.1, -24.6), (5.8, 2.4, 11), hide)

    def nose(c):
        out = SNOUT(c)
        if c.face == "north":
            hole = (np.abs(np.abs(c.p[..., 0]) - 1.6) < .7) & (np.abs(c.p[..., 1] - 11.2) < 1.2)
            out[hole] = SHADOW.colour(c.p, np.zeros(hole.shape))[hole]
        return out
    k.box("bhead", (-3.4, 7.8, -27.4), (6.8, 6.6, 1.7), nose)
    k.bone("beyes", "bhead", (0, 14, -15), render="glow")
    for s in (-1, 1):
        k.box("beyes", (s * 5.7 - .15, 13.8, -16.1), (.3, 1.1, 1.3), GLINT)
        # heavy brow, falling to the snout
        k.rod("bhead", (s * 5.5, 17.0, -12.6), (s * 4.9, 15.0, -18.6), 1.7, FUR, d=1.5)
        # tusks: out, up and in again
        p = [(3.0, 9.0, -22.0), (5.2, 8.7, -24.4), (6.3, 11.4, -26.2), (6.1, 14.6, -26.6), (5.0, 17.0, -26.0)]
        for i, (a, b) in enumerate(zip(p, p[1:])):
            k.rod("bhead", (s * a[0], a[1], a[2]), (s * b[0], b[1], b[2]), 2.5 - .5 * i, IVORY, over=.3)
        p = [(3.0, 11.4, -20.6), (4.7, 11.9, -21.8), (5.2, 14.0, -22.6)]
        for i, (a, b) in enumerate(zip(p, p[1:])):
            k.rod("bhead", (s * a[0], a[1], a[2]), (s * b[0], b[1], b[2]), 1.8 - .6 * i, IVORY, over=.2)
        ear = "ear_l" if s > 0 else "ear_r"
        k.bone(ear, "bhead", (s * 4.4, 17.6, -10))
        k.rod(ear, (s * 4.2, 17, -10), (s * 6.6, 21.4, -7.6), 3.4, FUR, d=1.2)
        k.rod(ear, (s * 4.35, 17.2, -10.5), (s * 6.3, 20.6, -8.6), 2.0, SNOUT, d=1.0)
        k.rod(ear, (s * 6.4, 21, -7.8), (s * 7.6, 23.6, -6.6), 1.6, FUR, d=1.0)
        # bridle
        k.rod("bhead", (s * 3.8, 13.6, -21.2), (s * 5.9, 15.8, -10.0), 1.2, LEATHER, d=.8)
        k.rod("bhead", (s * 4.8, 9.6, -20.8), (s * 5.9, 11.2, -10.0), 1.2, LEATHER, d=.8)
        k.box("bhead", (s * 4.9 - .9, 10.9, -21.8), (1.8, 2, 2), STEEL)
        k.box("bhead", (s * 6.0 - .8, 11.4, -11.4), (1.6, 2.2, 2.2), STEEL)
        fringe(k, "bhead", -17, -8, 8, s * 5.0, 71 + s, 4.0)
    k.box("bhead", (-5.0, 7.6, -21.6), (10, 9, 1.4), LEATHER)
    k.box("bhead", (-6.0, 7.2, -11.2), (12, 11.6, 1.4), LEATHER)
    spikes(k, "bhead", [(-15.5, -12, -11.8, 23.6), (-13, -9, -7.8, 28), (-10.5, -6.5, -3.6, 30)], 17)


def boar_legs(k):
    def shank(c):
        off = c.shade(.2, .05)
        out = FUR.colour(c.p, off - .08)
        hoof = c.p[..., 1] < 2
        out[hoof] = MANE.colour(c.p, off + .1)[hoof]
        return out
    for name, (x, y, z) in LEGS.items():
        back = name[0] == "b"
        k.bone(name, "boar", (x, y, z))
        if back:
            k.box(name, (x - 2.4, 5.4, z - 4), (4.8, 8.2, 7.6), FUR)
            k.box(name, (x - 1.8, 4.4, z - .6), (3.6, 3.4, 4.6), FUR)
        else:
            k.box(name, (x - 2.2, 5.4, z - 2.8), (4.4, 7, 5.6), FUR)
        low = name + "2"
        kz = z + 1.8 if back else z
        k.bone(low, name, (x, 5.8, kz))
        k.box(low, (x - 1.4, 0, kz - 1.5), (2.8, 6.4, 3), shank)
        k.box(low, (x - 1.7, 0, kz - 2.2), (3.4, 1.7, 3.6), MANE)


def tail(k):
    k.bone("tail", "boar", (0, 14.5, 18.5))
    k.rod("tail", (0, 14.2, 18), (0, 16.6, 22.4), 1.8, FUR, over=.2)
    k.bone("tail2", "tail", (0, 16.6, 22.4))
    k.rod("tail2", (0, 16.6, 22.4), (0, 17.6, 26.6), 1.4, FUR, over=.2)
    for a, b, w in (((0, 17.4, 26), (0, 19.6, 30.6), 2.6), ((0, 17.6, 26.4), (.6, 21.6, 29.2), 1.6),
                    ((0, 17.4, 26.4), (-.6, 17.4, 31.6), 1.6), ((0, 17.4, 26.2), (1.7, 18.8, 29.8), 1.4),
                    ((0, 17.4, 26.2), (-1.7, 19.2, 29.6), 1.4)):
        k.rod("tail2", a, b, w, MANE)


def harness(k):
    def pad(c):
        """Black leather with a stitched border."""
        off = c.shade(.24, .12)
        out = LEATHER.colour(c.p, off)
        if c.face in ("east", "west"):
            border = (np.minimum(c.u, 1 - c.u) * c.w < 1.1) | (np.minimum(c.v, 1 - c.v) * c.h < 1.1)
            stitch = border & (np.floor(c.p.sum(axis=-1)) % 2 == 0)
            out[stitch] = BROWN.colour(c.p, off + .28)[stitch]
        return out
    for s in (-1, 1):
        def m(x, w):
            return x if s > 0 else -x - w
        k.box("boar", (m(6.9, 2.0), 9.6, -7.2), (2.0, 8.2, 8.8), pad)
        k.box("boar", (m(6.3, 2.0), 15.6, -6.2), (2.0, 4.0, 7), pad, rot=(0, 0, s * 24))
        k.box("boar", (m(6.2, 1.7), 9.4, 8.2), (1.7, 6.8, 6.4), pad)
        k.box("boar", (m(6.0, 3.2), 9.8, 10.6), (3.2, 4.6, 4.0), BROWN)
        k.box("boar", (m(5.8, 3.6), 13.2, 10.3), (3.6, 1.4, 4.6), LEATHER)
        flap = "cloth_l" if s > 0 else "cloth_r"
        k.bone(flap, "boar", (s * 7.8, 15.5, 5))
        cells = {}
        for z in range(1, 10):
            low = 3.5 + 2.2 * hash3((z, 5, s), 3) + (1.6 if z % 4 == 1 else 0)
            for y in range(math.floor(low), 16):
                hole = (z, y) in ((3, 6), (4, 6), (7, 7), (7, 8))
                if not hole:
                    o = .10 * math.sin(z * 1.4) + (y - 10) * .012 - (.2 if y - low < 1 else 0)
                    cells[(z, y)] = tuple(BLUE.colour(np.array([s * 8, y, z]), np.array(o)))
        k.card(flap, cells, "zy", s * 8.0)
        k.card(flap, cells, "zy", s * 8.35)
    # seat with a raised front and back
    k.box("boar", (-5.2, 17.4, 0), (10.4, 1.8, 9.6), pad)
    k.box("boar", (-4.2, 18.6, -1.2), (8.4, 2.6, 2.0), BROWN, rot=(-14, 0, 0))
    k.box("boar", (-4.6, 18.4, 8.8), (9.2, 3.2, 1.8), BROWN, rot=(16, 0, 0))
    k.box("boar", (-8.2, 4.2, 2.8), (16.4, 13.6, 1.5), LEATHER)
    # bedroll

    def roll(c):
        out = BLUE(c)
        if c.face in ("east", "west"):
            ring = np.floor(np.abs(c.u - .5) * c.w) % 2 == 0
            out[ring] = BLUE.colour(c.p, np.full(ring.shape, -.3))[ring]
        band = np.abs(np.abs(c.p[..., 0]) - 4.2) < .8
        out[band] = LEATHER.colour(c.p, np.zeros(band.shape))[band]
        return out
    for i in range(4):          # an octagon of four boards
        k.box("boar", (-7.4 + i * .02, 18.95, 12.0), (14.8 - i * .04, 1.95, 4.7), roll, rot=(45 * i, 0, 0))


# ------------------------------------------------------------------------------------------------ man
def man(k):
    k.bone("body", "rider", SADDLE)
    x0, y0, z0 = SADDLE

    def chest(c):
        off = c.shade(.18, .05)
        x, y = c.p[..., 0], c.p[..., 1]
        out = SKIN.colour(c.p, off)
        if c.face == "north":       # chest and belly muscles as a few darker texels
            line = ((np.abs(x) < .6) & (y > 22) & (y < 28)) | ((np.floor(y) == 26) & (np.abs(x) < 3))
            out[line] = SKIN.colour(c.p, off - .28)[line]
        straps = np.abs((y - 25) - np.where(x > 0, x, -x) * .9 + 1.2) < 1.0
        back = c.face == "south"
        if back:
            straps = np.abs(y - 26) < 1.2
        out[straps] = LEATHER.colour(c.p, off + .15)[straps]
        return out
    k.box("body", (-4, 19, 3), (8, 12, 4), chest)
    k.box("body", (-4.4, 20.2, 2.6), (8.8, 2.2, 4.8), LEATHER)
    k.box("body", (-1.5, 20.0, 2.1), (3, 2.6, 1), STEEL)

    def kilt(c):
        off = c.shade(.16, .05)
        y = c.p[..., 1]
        a = c.p[..., 0] if c.face in ("north", "south") else c.p[..., 2]
        out = BLUE.colour(c.p, off + .1 * np.sin(a * 1.7))
        fur = y > 18.2 + 1.2 * (np.floor(a) % 2)
        out[fur] = HAIR.colour(c.p, off + .12)[fur]
        return out
    k.box("body", (-5.2, 15.8, 1.6), (10.4, 5, 7), kilt)
    k.box("body", (-6.4, 14.4, 2.2), (12.8, 4.4, 5.4), kilt)
    # fur collar over the shoulders
    k.box("body", (-5.6, 29.2, 2.2), (11.2, 2.2, 5.6), HAIR)
    fringe(k, "body", -5, 5, 29, 2.1, 81, 2.6, axes="xy", mat=HAIR, dark=.1)
    for s in (-1, 1):
        leg = "rleg_l" if s > 0 else "rleg_r"
        k.bone(leg, "body", (s * 4, 18.6, 4.5))
        k.rod(leg, (s * 4.6, 18.4, 4.6), (s * 9.7, 14.2, .8), 4.2, BROWN, over=.4)
        k.rod(leg, (s * 9.8, 15.4, .6), (s * 10.0, 6.6, 3.4), 3.8, HAIR, over=.2)
        k.box(leg, (s * 10.0 - 2.1, 12.4, -1.7), (4.2, 1.2, 4.8), BROWN)
        k.box(leg, (s * 10.0 - 2.1, 8.6, -.6), (4.2, 1.1, 4.8), BROWN)
        k.box(leg, (s * 10.0 - 1.9, 4.6, -1.0), (3.8, 2.6, 6), BROWN)
        k.rod(leg, (s * 9.2, 14, 3), (s * 9.9, 5, 2.4), .8, LEATHER)
        k.box(leg, (s * 10.0 - 2.3, 3.9, .4), (4.6, .9, 2.4), STEEL)

    def right(c):       # bare arm with dark bands
        off = c.shade(.18, .05)
        y = c.p[..., 1]
        out = SKIN.colour(c.p, off)
        for lo, hi in ((27, 28.4), (24.6, 25.4)):
            hit = (y > lo) & (y < hi)
            out[hit] = LEATHER.colour(c.p, off + .1)[hit]
        return out
    k.bone("arm_r", "body", (-6, 29, 5))
    k.box("arm_r", (-8, 19, 3), (4, 12, 4), right)
    k.box("arm_r", (-8.4, 20.8, 2.6), (4.8, 3.2, 4.8), BROWN)
    k.box("arm_r", (-8.6, 29.4, 2.2), (5, 2.2, 5.6), HAIR)
    k.bone("arm_l", "body", (6, 29, 5))
    k.box("arm_l", (4, 19, 3), (4, 12, 4), right)
    for i in range(4):          # overlapping leather lames
        k.box("arm_l", (3.6 - i * .05, 27.6 - i * 2.5, 2.4), (5.2, 3, 5.2), BROWN, rot=(0, 0, 6), pivot=(6, 29 - i * 2.5, 5))
    buckler(k)
    # reins from the left fist to the bridle
    k.bone("reins", "arm_l", (6, 20, 5))
    k.rod("reins", (6, 20, 5), (6.4, 17.4, -12), .7, LEATHER)


def buckler(k):
    """Round blue shield with an iron rim and boss, slung on the left shoulder."""
    k.bone("buckler", "arm_l", (9.4, 27, 6))
    cx, cy = 6.0, 26.5

    def disc(r):
        return lambda a, b: (a - cx) ** 2 + (b - cy) ** 2 < r * r

    def cross(a, b):
        return disc(5.4)(a, b) & ((np.abs(a - cx) < .6) | (np.abs(b - cy) < .6))
    k.plate("buckler", [(disc(6.5), IRON), (disc(5.4), BLUE), (cross, STEEL)], "zy", (9.2, 10.4), shape=(-1, 13, 19, 34))
    k.plate("buckler", [(disc(2.3), STEEL)], "zy", (10.3, 11.5), shape=(-1, 13, 19, 34))
    k.box("buckler", (11.2, cy - 1, cx - 1), (1.2, 2, 2), STEEL)


def helmet(k):
    k.bone("head", "body", (0, 31, 5))

    def face(c):
        off = c.shade(.12, .02)
        x, y, z = np.abs(c.p[..., 0]), c.p[..., 1], c.p[..., 2]
        out = SKIN.colour(c.p, off - .10)
        hair = (z > 3) | (c.face == "south")
        if c.face in ("east", "west", "south"):
            out[hair] = HAIR.colour(c.p, off)[hair]
        if c.face == "north":
            band = y > 34.9        # the helmet's shadow
            out[band] = SHADOW.colour(c.p, off)[band]
            nose = (x < 1) & (y > 33.9) & (y < 36)
            out[nose] = SKIN.colour(c.p, off - .35)[nose]
        else:
            band = y > 36
            out[band] = SHADOW.colour(c.p, off)[band]
        return out
    k.box("head", (-4, 31, 1), (8, 8, 8), face)
    k.bone("eyes", "head", (0, 35.5, 1), render="glow")
    slit = Material("d9e3e6", .5, 0)
    for s in (-1, 1):
        k.box("eyes", (s * 2.15 - .7, 35.2, .9), (1.4, .55, .3), slit, rot=(0, 0, -s * 20))
        # moustache and braids with blue ties
        k.rod("head", (s * .2, 33.9, .1), (s * 3.4, 32.4, -.1), 1.7, HAIR, d=1.5)
        k.rod("head", (s * 3.2, 32.9, -.1), (s * 4.2, 29.6, .1), 1.4, HAIR, d=1.4)
        for i in range(4):
            k.box("head", (s * 4.6 - 1.0, 31.2 - i * 1.9, 1.1 - .1 * i), (2.0 - .15 * i, 2.1, 2.0 - .15 * i), HAIR,
                  rot=(0, 0, s * (14 if i % 2 else -14)))
        k.box("head", (s * 4.6 - 1.15, 24.4, .7), (2.1, 1.1, 2.1), BLUE)
        k.box("head", (s * 4.6 - .6, 22.6, 1.1), (1.2, 2, 1.2), HAIR)
    beard = [(-3.8, 33.4), (3.8, 33.4), (4, 30.4), (3, 27.6), (2, 28), (1.4, 25.4), (0, 24.2), (-1.4, 25.4), (-2, 28), (-3, 27.6), (-4, 30.4)]
    k.bone("beard", "head", (0, 32.5, 1))
    k.plate("beard", [(beard, HAIR)], "xy", (-.6, 1.2), rot=(-8, 0, 0), pivot=(0, 33, 1))
    k.plate("beard", [([(-2, 32.4), (2, 32.4), (1.8, 28.4), (0, 25.6), (-1.8, 28.4)], HAIR)], "xy", (-1.6, -.5),
            rot=(-8, 0, 0), pivot=(0, 33, 1))
    k.box("beard", (-1.2, 26.8, -2.4), (2.4, 1.1, 2.4), BLUE)
    # iron band with a nose guard, brown cone in rising rings with lighter ribs
    k.box("head", (-4.7, 36.3, .3), (9.4, 2.0, 9.4), IRON)
    k.box("head", (-.8, 34.0, -.2), (1.6, 3.6, 1), IRON)

    def shell(c):
        off = c.shade(.10, .06)
        a = c.p[..., 0] if c.face in ("north", "south") else c.p[..., 2] - 5
        rib = np.abs(a) < .8
        out = BROWN.colour(c.p, off)
        out[rib] = BROWN.colour(c.p, off + .34)[rib]
        return out
    y = 38.3
    for half, h in ((4.5, 2.2), (3.9, 1.8), (3.1, 1.8), (2.2, 1.7), (1.3, 1.6), (.6, 1.4)):
        k.box("head", (-half, y, 5 - half), (2 * half, h, 2 * half), shell)
        y += h
    for s in (-1, 1):
        k.rod("head", (s * 4.0, 38.6, 6), (s * 6.0, 39.1, 6.4), 3.8, IRON)
        p = [(5.8, 39.1, 6.4), (8.7, 38.9, 7.4), (11.2, 39.6, 8.8), (12.9, 41.4, 10.0), (13.3, 43.9, 10.4)]
        for i, (a, b) in enumerate(zip(p, p[1:])):
            k.rod("head", (s * a[0], a[1], a[2]), (s * b[0], b[1], b[2]), 3.2 - .62 * i, HORN, over=.35)


# ------------------------------------------------------------------------------------------------ flail
def flail(k):
    k.bone("wrist", "arm_r", HAND)
    k.bone("spin", "wrist", HAND)

    def grip(c):
        out = BROWN(c)
        wrap = (c.p[..., 1] > 23.5) & (c.p[..., 1] < 28.5)
        out[wrap] = BLUE(c)[wrap]
        return out
    hx, hy, hz = HAND
    k.rod("spin", (hx, hy - 2.6, hz + .7), TOP, 1.8, grip)
    k.box("spin", (hx - 1.3, hy - 3.4, hz - .5), (2.6, 1.4, 2.6), IRON)
    k.box("spin", (TOP[0] - 1.2, TOP[1] - .9, TOP[2] - 1.2), (2.4, 1.8, 2.4), IRON)
    k.bone("chain", "spin", TOP)
    x, y, z = TOP
    n = 8
    step = (CHAIN - 3.2) / n
    for i in range(n):      # links stand and lie in turn
        w, h = ((2.2, .8) if i % 2 else (.8, 2.2))
        k.box("chain", (x - w / 2, y - h / 2, z - (i + 1) * step - .35), (w, h, step + .7), STEEL if i % 2 else IRON)
    at = (x, y, z - CHAIN)
    k.bone("mace", "chain", at)

    def ball(c):
        off = c.shade(.24, .10)
        out = IRON.colour(c.p, off + .06)
        blood = hash3(np.floor(c.p / 2), 77) > .62
        out[blood] = RUST.colour(c.p, off)[blood]
        return out
    for size in ((7, 5, 5), (5, 7, 5), (5, 5, 7), (6.2, 6.2, 6.2)):
        k.box("mace", tuple(a - s / 2 for a, s in zip(at, size)), size, ball)
    dirs = [d for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, -1))]
    dirs += [(a, b, c) for a in (-1, 1) for b in (-1, 1) for c in (-1, 1)]
    for d in dirs:
        d = np.array(d, float) / np.linalg.norm(d)
        a = np.array(at)
        k.rod("mace", a + d * 2.8, a + d * 5.2, 1.9, STEEL)
        k.rod("mace", a + d * 4.6, a + d * 6.6, 1.0, STEEL)
    blur(k)


def blur(k):
    """Motion blur of the whirl: a fading ring behind the ball and two ghosts of it."""
    k.bone("whirl", "spin", (TOP[0], TOP[1], TOP[2]), render="fade")
    x, y, z = HAND[0], TOP[1], HAND[2]
    r = (z - TOP[2]) + CHAIN
    step = 14

    def smoke(alpha):
        def paint(c):
            d = np.abs(np.hypot(c.p[..., 0] - x, c.p[..., 2] - z) - r)
            out = np.empty((c.h, c.w, 4))
            out[..., :3] = np.where((np.floor(d) % 2 == 0)[..., None], rgb("565a63"), rgb("3a3d45"))
            out[..., 3] = alpha
            return out
        return paint
    for i in range(12):
        a = step * (i + .5)
        width = 6.2 * (1 - i / 14)
        chord = 2 * r * math.tan(math.radians(step / 2))
        k.box("whirl", (x - chord / 2, y, z - r - width / 2), (chord, 0, width), smoke(150 * (1 - i / 12) ** 1.2 + 10),
              rot=(0, -a, 0), pivot=(x, y, z), faces=("up",))
    for a, alpha, s in ((20, 105, 5.6), (41, 55, 4.8)):
        for size in ((s + 1, s - 1, s - 1), (s - 1, s + 1, s - 1), (s - 1, s - 1, s + 1)):
            k.box("whirl", (x - size[0] / 2, y - size[1] / 2, z - r - size[2] / 2), size, smoke(alpha), rot=(0, -a, 0), pivot=(x, y, z))
