"""Siegius Mysterious Man (sprite 463) and Mace Rider (sprite 573) as articulated Bedrock creature packs.

Second version (13. 12. 2026, owner: the first was "goofy"). Mysterious Man is a plain Steve body
(head 8, body 8x12x4, arms and legs 4x12x4) wearing a painted skin, with 3D beard, hat (gold diadem, white
sickle crown, teal crest), armour (breastplate, pauldrons, belt, tassets), a long cape, a staff with a
teal crystal and a tower shield (purple, gold frame and horn, teal wave). Mace Rider is a Steve-sized
barbarian (braided beard, horned helmet) on a wedge-headed boar with a short chain flail he whirls.

    py -3 tools/rig/models/build_siegius.py
"""

import json
import math
import sys
from pathlib import Path

import numpy as np

from geobuild import ROOT, build

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "anim"))
from preview import Scene
from rig import Clip, RigConfig

# name: (hex, noise, style)  style None = soft outline per box
COLORS = dict(
    black=("17141c", 2, "plain"),
    iron=("3a3844", 5, None),
    iron_dark=("26242e", 4, None),
    steel=("6d6c7a", 6, None),
    shine=("b9b9c6", 4, "plain"),
    gold=("cf9c3c", 6, None),
    gold_dark=("8d6624", 5, None),
    light=("ffe39a", 3, "plain"),
    beard=("eceae2", 5, "fur"),
    white=("f4f4f0", 3, "plain"),
    cloth=("dcdcd8", 5, "stitch"),
    purple=("5e1190", 6, "stitch"),
    violet=("8e1fd0", 5, None),
    dark=("33094f", 4, None),
    teal=("00a3a3", 5, None),
    teal_dark=("006563", 4, None),
    gem=("39f3f0", 3, "plain"),
    skin=("d4a27c", 4, "plain"),
    shadow=("2b2733", 3, "plain"),
    glow=("7ffcff", 2, "plain"),
    face=("d4a27c", 3, "plain"),
    trousers=("2e2534", 5, "stitch"),
    boot=("231c18", 4, None),
    wood=("8e5f3f", 6, "grain"),
    # rider and boar
    tan=("c99474", 5, "plain"),
    chest=("c99474", 4, "plain"),
    hide=("4a3a30", 8, "fur"),
    hide_dark=("2e241e", 6, "fur"),
    mane=("1e1814", 6, "fur"),
    belly=("6a5444", 7, "fur"),
    snout=("a36c66", 5, "plain"),
    pink=("8f5653", 4, "plain"),
    tusk=("e2d6b4", 4, "plain"),
    horn=("d8c596", 5, "grain"),
    leather=("6b4532", 6, "strap"),
    saddle=("231d19", 5, "strap"),
    blue=("0d6aa6", 6, "stitch"),
    sky=("1f97c4", 5, None),
    hair=("3a2b22", 6, "fur"),
    helmet=("5a4436", 6, None),
)

GRIP = (-7.2, 12.9, -1.8)
ORB = (GRIP[0], GRIP[1] + 20, GRIP[2])

D = 1   # texels per model pixel: plain Minecraft resolution, as a vanilla skin


def bx(x, y, z, w, h, d, mat, tag=None, rot=None, pivot=None, density=D):
    """A box by its lowest corner (x, y, z) and size."""
    b = {"origin": [x, y, z], "size": [w, h, d], "mat": mat, "density": density, "tag": tag}
    if rot:
        b["rotation"] = list(rot)
        b["pivot"] = list(pivot if pivot is not None else (x + w / 2, y + h / 2, z + d / 2))
    return b


def cb(x, y, z, w, h, d, mat, tag=None, rot=None, density=D):
    """A box by its centre, rotated about its centre."""
    return bx(x - w / 2, y - h / 2, z - d / 2, w, h, d, mat, tag, rot, (x, y, z) if rot else None, density)


# ----------------------------------------------------------------------------------------------- decals
def rgb(name):
    return np.array(list(bytes.fromhex(COLORS[name][0])), np.float32)


def rect(img, u0, v0, u1, v1, colour, alpha=1.0):
    h, w = img.shape[:2]
    u0, v0, u1, v1 = max(0, int(u0)), max(0, int(v0)), min(w, int(u1)), min(h, int(v1))
    if u1 > u0 and v1 > v0:
        img[v0:v1, u0:u1] = img[v0:v1, u0:u1] * (1 - alpha) + colour * alpha


def d_face(img, face):
    """Steve face, 16x16 texels: white brows, dark eyes under the diadem shadow, tanned nose."""
    if face != "north":
        # long white hair at the back and the sides, under the crown
        h, w = img.shape[:2]
        if face in ("south", "up"):
            img[:] = rgb("beard") * np.linspace(1.0, 0.86, h)[:, None, None]
        elif face in ("east", "west"):
            rect(img, 0, 0, w, h, rgb("beard"))
            rect(img, 0, h * 0.35, w * 0.45, h, rgb("skin") * 0.9)
        return
    rect(img, 0, 0, 16, 4, rgb("iron_dark") * 0.8)                      # shadow of the diadem
    for u in (3, 10):
        rect(img, u, 5, u + 3, 6, rgb("beard"))                           # brows
        rect(img, u, 6, u + 3, 8, rgb("white"))                           # eye
        rect(img, u + (1 if u < 8 else 0), 6, u + (3 if u < 8 else 2), 8, rgb("teal_dark"))
    rect(img, 7, 7, 9, 10, rgb("skin") * 0.82)                            # nose


def d_torso(img, face):
    """Breastplate under the armour shell: dark iron, gold bands, a purple tabard strip."""
    if face in ("north", "south"):
        for v in (6, 12, 17):
            rect(img, 0, v, img.shape[1], v + 1, rgb("gold"))
        if face == "north":
            rect(img, 6, 0, 10, img.shape[0], rgb("purple"))
            rect(img, 7, 2, 9, 4, rgb("gem"))


def d_stripes(img, face):
    """White and teal lames under a pauldron or on a tasset."""
    if face in ("up", "down"):
        return
    h, w = img.shape[:2]
    for u in range(0, w, 3):
        rect(img, u, 0, u + 2, h - 2, rgb("cloth"))
    rect(img, 0, h - 2, w, h, rgb("teal_dark"))


def d_arm(img, face):
    """Sleeve: purple upper arm, gold bracer, bare hand at the bottom."""
    if face == "up":
        return
    h, w = img.shape[:2]
    if face == "down":
        img[:] = rgb("skin") * 0.85
        return
    rect(img, 0, 0, w, h * 0.55, rgb("purple"))
    rect(img, 0, h * 0.55, w, h * 0.78, rgb("gold"))
    rect(img, 0, h * 0.62, w, h * 0.66, rgb("gold_dark"))
    rect(img, 0, h * 0.78, w, h, rgb("skin"))


def d_leg(img, face):
    if face in ("up", "down"):
        return
    h, w = img.shape[:2]
    rect(img, 0, h * 0.5, w, h * 0.53, rgb("gold_dark"))


def d_shield(img, face):
    """Tower shield front: purple field, violet sheen, a teal wave band down the middle."""
    if face != "north":
        return
    h, w = img.shape[:2]
    rect(img, w * 0.08, 0, w * 0.2, h, rgb("violet"), 0.6)
    for v in range(h):
        c = w * 0.62 + math.sin(v / h * math.pi * 3) * w * 0.13
        rect(img, c - w * 0.16, v, c + w * 0.16, v + 1, rgb("teal_dark"))
        rect(img, c - w * 0.06, v, c + w * 0.14, v + 1, rgb("teal"))


def d_cape(img, face):
    if face not in ("north", "south"):
        return
    h, w = img.shape[:2]
    for u in range(1, w, 4):
        rect(img, u, 0, u + 1, h, rgb("dark"), 0.5)
    rect(img, 0, h - 2, w, h, rgb("violet"))


def d_chest(img, face):
    """Rider's bare chest with a leather strap across."""
    if face not in ("north", "south"):
        return
    h, w = img.shape[:2]
    for v in range(h):
        u = int(w * 0.15 + v / h * w * 0.7)
        rect(img, u - 1, v, u + 2, v + 1, rgb("leather"))
    if face == "north":
        rect(img, w * 0.3, h * 0.3, w * 0.34, h * 0.34, rgb("chest") * 0.85)
        rect(img, w * 0.66, h * 0.3, w * 0.7, h * 0.34, rgb("chest") * 0.85)


def d_rider_face(img, face):
    """8x8 face in the shadow of the helmet: fierce small eyes under a heavy brow, braided beard."""
    if face != "north":
        if face in ("south", "east", "west"):
            rect(img, 0, 0, 8, 8, rgb("hair"))
            if face != "south":
                rect(img, 2, 2, 6, 5, rgb("tan") * 0.55)
        return
    rect(img, 0, 0, 8, 8, rgb("tan") * 0.62)          # shadowed skin
    rect(img, 0, 0, 8, 2, rgb("tan") * 0.38)          # deep shadow under the rim
    rect(img, 1, 2, 3, 3, rgb("hair") * 0.7)          # brows slanting in
    rect(img, 5, 2, 7, 3, rgb("hair") * 0.7)
    rect(img, 3, 2, 5, 3, rgb("tan") * 0.5)
    rect(img, 1, 3, 3, 4, rgb("black"))               # sockets with a white glint
    rect(img, 5, 3, 7, 4, rgb("black"))
    rect(img, 2, 3, 3, 4, rgb("white"))
    rect(img, 5, 3, 6, 4, rgb("white"))
    rect(img, 3, 4, 5, 5, rgb("tan") * 0.75)          # nose
    rect(img, 0, 5, 8, 8, rgb("hair"))                # beard and moustache
    rect(img, 2, 5, 6, 6, rgb("hair") * 0.7)
    rect(img, 3, 6, 5, 7, rgb("black") * 1.5)         # mouth


def d_boar_head(img, face):
    if face not in ("east", "west"):
        return
    h, w = img.shape[:2]
    # eye with a white glint, toward the front (north is u=0 on the side faces of a -Z facing model)
    u = int(w * 0.32) if face == "west" else int(w * 0.62)
    rect(img, u, h * 0.28, u + 3, h * 0.28 + 3, rgb("black"))
    rect(img, u + 1, h * 0.28, u + 2, h * 0.28 + 1, rgb("white"))


DECALS = dict(face=d_face, torso=d_torso, stripes=d_stripes, arm=d_arm, leg=d_leg, shield=d_shield,
              cape=d_cape, chest=d_chest, rider_face=d_rider_face, boar_head=d_boar_head)


# ------------------------------------------------------------------------------------------ Mysterious Man
def mage(bone):
    bone("orb_tip", None, (0, 0, 0))
    body = bone("body", "root", (0, 12, 0))
    body += [
        bx(-4, 12, -2, 8, 12, 4, "iron", "skin"),
        bx(-4.5, 15, -2.6, 9, 8.6, 0.7, "iron_dark"),                    # breastplate front
        bx(-4.5, 15, 1.9, 9, 8.6, 0.7, "iron_dark"),                     # back plate
        bx(-4.7, 22.6, -2.8, 9.4, 1.6, 5.6, "gold"),                     # collar
        bx(-4.6, 12, -2.8, 9.2, 2.2, 5.6, "gold"),                       # belt
        bx(-1.2, 12.2, -3.3, 2.4, 1.8, 0.6, "gem"),                      # buckle
        bx(-0.5, 7.5, -3.2, 1, 4.6, 0.6, "gold"),                        # hanging ornament
        bx(-1.8, 7.6, -3.25, 3.6, 0.9, 0.6, "gold"),
        bx(-1.5, 6.5, -3.2, 3, 1.2, 0.6, "gold_dark"),
    ]
    for x in (-4.5, 4.5):                                                # gold cords on the plate
        body.append(bx(x - 0.3, 16, -2.75, 0.6, 7, 0.3, "gold"))
    cape = bone("cape", "body", (0, 24, 2.4))
    cape += [
        bx(-5, 1.5, 2.4, 10, 22.5, 0.8, "purple", "cape"),
        bx(-5.2, 22.6, 2.2, 10.4, 1.6, 1.2, "violet"),
        bx(-5.6, 21.6, 1.6, 1.6, 2, 1.6, "gold"),
        bx(4.0, 21.6, 1.6, 1.6, 2, 1.6, "gold"),
    ]
    head = bone("head", "body", (0, 24, 0))
    head += [
        bx(-4, 24, -4, 8, 8, 8, "face", "skin"),
        # 3D beard: moustache, full beard down to the chest, side whiskers
        bx(-3.2, 25.6, -4.7, 6.4, 1.2, 0.9, "beard"),
        bx(-3.8, 21.2, -4.6, 7.6, 4.6, 1.3, "beard"),
        bx(-3, 18.8, -4.5, 6, 2.6, 1.1, "beard"),
        bx(-1.8, 17.2, -4.3, 3.6, 1.8, 0.9, "beard"),
        bx(-4.5, 24.2, -4.4, 0.8, 4.2, 4, "beard"),
        bx(3.7, 24.2, -4.4, 0.8, 4.2, 4, "beard"),
        # diadem and cheek plates
        bx(-4.6, 30, -4.6, 9.2, 1.8, 9.2, "gold"),
        bx(-4.7, 29.6, -4.7, 9.4, 0.5, 9.4, "gold_dark"),
        bx(-4.4, 29.4, -6.2, 8.8, 1.0, 2.0, "gold_dark"),               # brim shading the face
        bx(-1.4, 30.1, -5.1, 2.8, 2.8, 0.6, "light"),
        bx(-0.8, 30.7, -5.5, 1.6, 1.6, 0.5, "gem"),
        bx(-4.75, 26, -3.4, 0.6, 4.2, 5.6, "gold"),
        bx(4.15, 26, -3.4, 0.6, 4.2, 5.6, "gold"),
        # white crown
        bx(-4.2, 31.6, -4.2, 8.4, 2.6, 8.4, "white"),
    ]
    # the sickle: a white crest sweeping up and back, thinning to a point
    for i in range(8):
        t = i / 7
        w = 6.6 - 4.8 * t
        head.append(cb(0, 34.6 + i * 2.1 + 0.6 * math.sin(t * 3), 0.4 + i * 1.75 + t * t * 3,
                       w, 3.2, 3.4 - 1.6 * t, "white" if i % 3 else "cloth", rot=(-18 - 40 * t, 0, 0)))
    # teal crest at the front of the crown
    head += [
        cb(0, 36.2, -2.6, 5.6, 5.2, 1.4, "teal", rot=(14, 0, 0)),
        cb(0, 36.4, -3.25, 3.6, 3.8, 0.5, "teal_dark", rot=(14, 0, 0)),
        cb(0, 39.4, -1.8, 3.2, 2.4, 1.2, "teal", rot=(26, 0, 0)),
    ]
    for s in (-1, 1):
        x = s * 6
        arm = bone("arm_r" if s < 0 else "arm_l", "body", (s * 5, 22, 0))
        arm += [
            bx(x - 2, 12, -2, 4, 12, 4, "purple", "skin"),
            bx(x - 2.7 + s * 0.4, 20.2, -2.8, 5.4, 4.4, 5.6, "iron_dark"),     # pauldron
            bx(x - 2.85 + s * 0.4, 20, -2.95, 5.7, 0.8, 5.9, "gold"),
            bx(x - 2.8 + s * 0.4, 24.1, -2.9, 5.6, 0.7, 5.8, "gold"),
            bx(x - 2.55 + s * 0.4, 18.2, -2.6, 5.1, 2.2, 5.2, "cloth", "stripes"),
            bx(x - 2.3, 13.6, -2.3, 4.6, 2.6, 4.6, "gold"),                  # bracer
        ]
        leg = bone("leg_r" if s < 0 else "leg_l", "root", (s * 1.9, 12, 0))
        lx = s * 1.9 - 2
        leg += [
            bx(lx, 0, -2, 4, 12, 4, "trousers", "skin"),
            bx(lx - 0.25, 0, -2.4, 4.5, 4, 4.7, "boot"),
            bx(lx - 0.3, 3.6, -2.5, 4.6, 0.7, 4.8, "gold_dark"),
            bx(lx - 0.2, 6.8, -2.75, 4.4, 5.6, 0.6, "cloth", "stripes"),     # tasset front
            bx(lx - 0.25, 10.8, -2.9, 4.5, 1.2, 0.8, "purple"),
            bx(lx + (-0.6 if s < 0 else 4.0), 6.8, -2, 0.6, 5.6, 4, "purple"),  # tasset side
        ]
    # Keep the shaft, ferrules and crystal on one axis. The wrist compensates
    # shoulder pitch about the palm, so the butt never sweeps through the boots.
    bone("wrist", "arm_r", GRIP)
    staff = bone("staff", "wrist", GRIP)
    x, y, z = GRIP
    staff.append(cb(x, y + 3, z, 1.4, 30, 1.4, "wood"))
    for t in (-11.6, -6, 2.5, 13):
        staff.append(cb(x, y + t, z, 2, 1.1, 2, "gold"))
    for s in (-1, 1):
        staff.append(cb(x + s * 1.6, y + 17, z, .9, 4.4, 1.2, "gold", rot=(0, 0, s * 22)))
    orb = ORB
    crystal = bone("crystal", "staff", orb)
    crystal += [
        cb(*orb, 5.4, 5.4, 5.4, "teal", rot=(45, 45, 0)),
        cb(*orb, 3.6, 7.0, 3.6, "gem", rot=(0, 45, 0)),
        cb(*orb, 2.4, 2.4, 2.4, "glow"),
        cb(orb[0], orb[1] + 0.8, orb[2] - 1.9, 0.8, 1.2, 0.5, "white"),
    ]
    # curved tower shield (like a Roman scutum) held in front of the left half of the body
    shield = bone("shield", "arm_l", (6, 13, -1))
    cx, cz, R, top, bottom = 9.2, -6.4, 7.4, 22, 3.2
    for i, a in enumerate((-40, -20, 0, 20, 40)):
        th = math.radians(a)
        x, z = cx + R * math.sin(th), cz + R * (1 - math.cos(th))
        shield.append(cb(x, (top + bottom) / 2, z, 2.75, top - bottom, 0.9, "purple", "shield" if i == 2 else None,
                         rot=(0, -a, 0)))
        for y in (bottom, top):                                              # gold rims at top and bottom
            shield.append(cb(x, y, z - 0.25, 2.85, 1.2, 1.4, "gold", rot=(0, -a, 0)))
        if i in (0, 4):                                                      # gold side rims
            ex = x + math.cos(th) * 1.32 * (1 if a > 0 else -1)
            ez = z + math.sin(th) * 1.32 * (1 if a > 0 else -1)
            shield.append(cb(ex, (top + bottom) / 2, ez - 0.2, 1.1, top - bottom + 1.2, 1.4, "gold", rot=(0, -a, 0)))
    shield += [
        cb(cx, 13, cz - 0.8, 3, 3, 1, "gold"),                             # boss
        cb(cx, 13, cz - 1.2, 1.4, 1.4, 0.6, "light"),
    ]
    # Grip across the fist with two brackets into the back of the curved shield.
    shield.append(cb(6, 13.4, -1.5, 1, 5, 1, "wood"))
    for y in (11, 15.8):
        shield.append(cb(6, y, -3.7, 1, .7, 4.6, "gold_dark"))
    # gold horn curling up and over from the outer top corner
    hx, hy, r = cx + R * math.sin(math.radians(40)) - 0.8, top + 3.2, 3.0
    hz = cz + R * (1 - math.cos(math.radians(40)))
    for i in range(12):
        a = math.radians(-35 + i * 19)
        t = i / 11
        shield.append(cb(hx + r * math.cos(a), hy + r * math.sin(a), hz, 1.9 - 0.8 * t, 2.4, 1.6 - 0.6 * t,
                         "gold" if i % 3 else "gold_dark", rot=(0, 0, math.degrees(a))))


# ------------------------------------------------------------------------------------------- Mace Rider
def rider(bone):
    boar = bone("boar", "root", (0, 12, 0))
    boar += [
        cb(0, 14, 2, 13, 11, 22, "hide"),                       # barrel
        cb(0, 15.5, -6, 14.5, 13.5, 10, "hide"),                # heavy shoulders
        cb(0, 10, 2, 11, 3, 20, "belly"),
        cb(0, 13.5, 13, 11, 9, 5, "hide"),                      # rump
        cb(0, 18, 4, 9, 2, 9, "saddle"),                        # saddle
        cb(0, 19.2, 9, 7, 2.4, 2, "saddle"),                    # cantle
        cb(0, 19, -0.6, 4, 2.2, 2, "saddle"),                   # pommel
        cb(0, 15, 14.8, 1.2, 1.2, 3, "hide_dark", rot=(-40, 0, 0)),
    ]
    for i in range(7):                                         # bristly mane along the back
        boar.append(cb(0, 21.5 - i * 0.55, -11 + i * 2.6, 3 - i * 0.2, 4 - i * 0.35, 2.4, "mane", rot=(-25, 0, 0)))
    for s in (-1, 1):
        boar += [
            cb(s * 6.8, 13, 4, 0.8, 9, 9, "blue"),               # saddle cloth, ragged
            cb(s * 6.9, 8.6, 2.5, 0.8, 2, 3, "blue"),
            cb(s * 6.9, 8.8, 6.5, 0.8, 2.6, 2.5, "sky"),
            cb(s * 6.5, 17, 4, 0.8, 1, 9.4, "leather"),
        ]
    tail = bone("tail", "boar", (0, 16, 15.5))
    tail += [cb(0, 13.5, 16.3, 1, 5, 1, "hide_dark", rot=(20, 0, 0)), cb(0, 10.6, 17.3, 2.2, 2.4, 1.4, "mane")]
    head = bone("snout", "boar", (0, 15, -11))
    head += [
        cb(0, 14, -15, 11, 10, 9, "hide", "boar_head"),
        cb(0, 11.5, -21, 8, 7, 6, "hide"),
        cb(0, 10.5, -24.5, 6.4, 5.4, 2, "snout"),
        cb(0, 10.5, -25.6, 5.4, 4.2, 0.4, "pink"),
        cb(-1.3, 10.6, -25.9, 1, 1.4, 0.3, "black"),
        cb(1.3, 10.6, -25.9, 1, 1.4, 0.3, "black"),
        cb(0, 17.6, -14, 5, 3, 8, "mane", rot=(-12, 0, 0)),
        cb(0, 13, -20, 8.6, 0.8, 0.6, "leather"),                # bridle
    ]
    for s in (-1, 1):
        head += [
            cb(s * 5.6, 19.4, -12.5, 1.2, 4, 3, "hide_dark", rot=(-20, 0, s * 28)),   # ears
            cb(s * 5.75, 19.2, -12.6, 0.4, 2.8, 2, "pink", rot=(-20, 0, s * 28)),
            cb(s * 4.6, 9.5, -23, 1.4, 2.4, 1.4, "tusk", rot=(0, 0, s * 18)),        # tusks curve up
            cb(s * 5.2, 11.6, -23.5, 1.1, 2.2, 1.1, "tusk", rot=(-15, 0, s * 38)),
            cb(s * 5.5, 13.4, -24, 0.8, 1.4, 0.8, "tusk", rot=(-25, 0, s * 60)),
            cb(s * 4.3, 13, -18.5, 0.6, 0.8, 4, "leather"),
            cb(s * 4.7, 13, -17.5, 1, 1, 1, "steel"),
        ]
    for s in (-1, 1):
        for z in (-8, 11):
            leg = bone(f"hoof{s}_{z}", "root", (s * 4.2, 9, z))
            leg += [
                cb(s * 4.2, 6.5, z, 3.6, 6, 3.6, "hide"),
                cb(s * 4.2, 2.5, z, 2.8, 3, 2.8, "hide_dark"),
                cb(s * 4.2, 0.6, z - 0.3, 3.2, 1.2, 3.4, "black"),
            ]
    # the rider: a Steve-sized barbarian on the saddle
    torso = bone("body", "boar", (0, 20, 4))
    torso += [
        bx(-4, 21, 2, 8, 11, 4, "chest", "chest"),
        bx(-4.3, 20.2, 1.7, 8.6, 2, 4.6, "leather"),
        bx(-1, 20.3, 1.4, 2, 1.6, 0.5, "steel"),
        bx(-4.4, 17.2, 1.6, 8.8, 3.2, 4.8, "blue"),             # loincloth over the saddle
    ]
    for s in (-1, 1):                                          # legs astride, thigh forward, shin down
        torso += [
            bx(s * 2 - 2 + s * 3.2, 17.2, -0.8, 4, 4, 6.4, "leather"),
            bx(s * 2 - 2 + s * 4.6, 9.6, -1.3, 4, 8, 4, "leather"),
            bx(s * 2 - 2.25 + s * 4.6, 9.2, -1.8, 4.5, 3.2, 4.8, "boot"),
            bx(s * 2 - 2.3 + s * 4.6, 14.8, -1.6, 4.6, 1, 4.6, "hair"),
        ]
    face = bone("head", "body", (0, 32, 4))
    face += [
        bx(-4, 32, 0, 8, 8, 8, "tan", "rider_face"),
        bx(-4.6, 38, -0.6, 9.2, 1.6, 9.2, "iron"),             # helmet rim
        bx(-4.3, 39.4, -0.3, 8.6, 2.6, 8.6, "helmet"),
        bx(-3.4, 41.8, 0.6, 6.8, 2, 6.8, "helmet"),
        bx(-2.2, 43.6, 1.8, 4.4, 1.6, 4.4, "helmet"),
        bx(-1, 45, 3, 2, 1.4, 2, "iron"),
        bx(-0.5, 35.2, -0.7, 1.0, 3.2, 0.7, "iron"),            # nose guard
    ]
    for s in (-1, 1):
        face += [
            cb(s * 5.6, 40.4, 4, 2.4, 2.4, 2.4, "horn"),
            cb(s * 7.6, 41.6, 4, 2.6, 2, 2, "horn", rot=(0, 0, s * 30)),
            cb(s * 9.4, 43.6, 4, 2.2, 1.7, 1.7, "horn", rot=(0, 0, s * 55)),
            cb(s * 10.2, 45.8, 4, 1.6, 1.4, 1.4, "white", rot=(0, 0, s * 80)),
        ]
        for i in range(4):                                     # braids
            face.append(cb(s * 2.6, 31.2 - i * 1.9, -0.4, 1.8 - i * 0.1, 2.1, 1.8, "hair", rot=(0, 0, (-1) ** i * 15)))
        face.append(cb(s * 2.6, 23.8, -0.4, 1.6, 1, 1.6, "blue"))
    reins = bone("arm_l", "body", (5, 30, 4))
    reins += [
        bx(4, 19.5, 2, 4, 11, 4, "tan", rot=(-55, 0, 0), pivot=(5, 30, 4)),
        bx(3.9, 21.5, 1.9, 4.2, 2.4, 4.2, "leather", rot=(-55, 0, 0), pivot=(5, 30, 4)),
    ]
    arm = bone("swing", "body", (-5, 30, 4))
    arm += [
        bx(-8, 19, 2, 4, 11, 4, "tan"),
        bx(-8.2, 21, 1.8, 4.4, 3, 4.4, "leather"),
        bx(-8.3, 27.4, 1.7, 4.6, 3, 4.6, "hair"),               # fur shoulder
    ]
    # flail: handle in the fist, a short chain, spiked ball; "spin" turns it round the handle
    flail = bone("wrist", "swing", (-6, 19.5, 4))
    flail += [bx(-6.8, 13, 3.2, 1.6, 9, 1.6, "blue"), bx(-7, 12, 3, 2, 1.2, 2, "steel")]
    bone("spin", "wrist", (-6, 12, 4))
    chain = bone("chain", "spin", (-6, 12, 4))
    n = 11                                                   # a long chain: the ball whirls in a wide circle
    for i in range(n):
        chain.append(cb(-6, 11 - i * 2, 4, 0.7 if i % 2 else 1.3, 2.2, 1.3 if i % 2 else 0.7, "steel"))
    by = 11 - n * 2 - 2.5
    ball = bone("mace", "chain", (-6, by, 4))
    ball += [cb(-6, by, 4, 4.6, 4.6, 4.6, "iron"), cb(-6, by, 4, 3.6, 5.4, 3.6, "iron_dark")]
    for axis in range(3):
        for s in (-1, 1):
            pos = [-6, by, 4]
            pos[axis] += s * 3
            size = [1.2, 1.2, 1.2]
            size[axis] = 2.2
            ball.append(cb(*pos, *size, "shine"))


# --------------------------------------------------------------------------------- Steve skin (64x64)
# Java/Bedrock box UV of a player skin: part -> (u, v, w, h, d)
SKIN_PARTS = {"head": (0, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "arm_r": (40, 16, 4, 12, 4),
              "arm_l": (32, 48, 4, 12, 4), "leg_r": (0, 16, 4, 12, 4), "leg_l": (16, 48, 4, 12, 4)}


def box_uv(u, v, w, h, d):
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "east": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


def mage_skin():
    """The Mysterious Man as an ordinary 64x64 Minecraft skin, pixel by pixel."""
    rng = np.random.default_rng(463)
    img = np.zeros((64, 64, 4), np.float32)

    def fill(part, face, colour_rows):
        """colour_rows(y, x, w, h) -> colour name or rgb for each pixel of that face."""
        u, v, w, h = box_uv(*SKIN_PARTS[part])[face]
        for y in range(h):
            for x in range(w):
                c = colour_rows(y, x, w, h)
                c = rgb(c) if isinstance(c, str) else np.array(c, np.float32)
                img[v + y, u + x, :3] = np.clip(c * (1 + rng.normal(0, 0.045)), 0, 255)
                img[v + y, u + x, 3] = 255

    def face_px(y, x, w, h):
        if y < 2:
            return "gold"
        if y == 2:
            return "beard"
        # the face lies in the shadow of the hat: only two cold glowing eyes and the beard show
        if y == 2:
            return "shadow"
        if y == 3:
            return "glow" if x in (1, 2, 5, 6) else rgb("shadow") * 0.8
        if y == 4:
            return rgb("teal_dark") * 0.6 if x in (1, 2, 5, 6) else rgb("shadow") * 1.15 if x in (3, 4) else "shadow"
        if y == 5:
            return "beard" if x in (0, 1, 6, 7) else "shadow"
        return "beard"

    fill("head", "north", face_px)
    for f in ("east", "west", "south"):
        fill("head", f, lambda y, x, w, h: "gold" if y < 2 else "beard" if f == "south" or y < 4 or x > 4 and f == "west"
             or x < 3 and f == "east" else "shadow")
    fill("head", "up", lambda y, x, w, h: "white")
    fill("head", "down", lambda y, x, w, h: "beard")

    def torso(y, x, w, h):
        if y >= 10:
            return "gem" if x in (3, 4) and y == 10 else "gold"
        if y in (3, 6, 9):
            return "gold"
        if 3 <= x <= 4:
            return "purple"
        return "iron_dark" if (x + y) % 5 else "iron"
    fill("body", "north", torso)
    fill("body", "south", lambda y, x, w, h: "gold" if y >= 10 else "purple")
    for f in ("east", "west"):
        fill("body", f, lambda y, x, w, h: "gold" if y >= 10 or y in (3, 6, 9) else "iron_dark")
    fill("body", "up", lambda y, x, w, h: "gold")
    fill("body", "down", lambda y, x, w, h: "purple")

    def arm(y, x, w, h):
        if y < 7:
            return "violet" if x == 0 and y < 6 else "purple"
        if y < 10:
            return "gold_dark" if y == 8 else "gold"
        return "skin"
    for part in ("arm_r", "arm_l"):
        for f in ("north", "south", "east", "west"):
            fill(part, f, arm)
        fill(part, "up", lambda y, x, w, h: "purple")
        fill(part, "down", lambda y, x, w, h: "skin")

    def leg(y, x, w, h):
        if y < 4:
            return "purple"
        if y < 8:
            return "trousers"
        if y == 8:
            return "gold_dark"
        return "boot"
    for part in ("leg_r", "leg_l"):
        for f in ("north", "south", "east", "west"):
            fill(part, f, leg)
        fill(part, "up", lambda y, x, w, h: "purple")
        fill(part, "down", lambda y, x, w, h: "boot")
    return img.astype(np.uint8)


def apply_skin(geo_path, tex_path, folder):
    """Body, head, arms and legs read an ordinary 64x64 skin pasted below the gear atlas."""
    from PIL import Image
    skin = mage_skin()
    Image.fromarray(skin, "RGBA").save(folder / "skin.png")
    atlas = Image.open(tex_path).convert("RGBA")
    W, H = atlas.size
    out = Image.new("RGBA", (W, H + 64), (0, 0, 0, 0))
    out.paste(atlas, (0, 0))
    out.paste(Image.fromarray(skin, "RGBA"), (0, H))
    out.save(tex_path)
    geo = json.loads(Path(geo_path).read_text(encoding="utf-8"))
    desc = geo["minecraft:geometry"][0]
    desc["description"]["texture_height"] = H + 64
    for b in desc["bones"]:
        part = b["name"]
        if part in SKIN_PARTS and b.get("cubes"):
            cube = b["cubes"][0]
            cube["uv"] = {f: {"uv": [u, H + v], "uv_size": [w, h]} for f, (u, v, w, h) in box_uv(*SKIN_PARTS[part]).items()}
    Path(geo_path).write_text(json.dumps(geo, indent=1) + "\n", encoding="utf-8")


RIDER_BONES = ("body", "head", "arm_l", "swing", "wrist", "spin", "chain", "mace")


def scale_bones(bones, names, k, origin):
    """The rider smaller on his boar: boxes and pivots of these bones scaled about the saddle."""
    def at(p):
        return [origin[i] + (p[i] - origin[i]) * k for i in range(3)]
    for i, (name, parent, pivot, boxes) in enumerate(bones):
        if name not in names:
            continue
        for b in boxes:
            b["origin"] = at(b["origin"])
            b["size"] = [v * k for v in b["size"]]
            if "pivot" in b:
                b["pivot"] = at(b["pivot"])
        bones[i] = (name, parent, tuple(at(pivot)), boxes)


# ---------------------------------------------------------------------------------------------- clips
def animations(mounted, attack):
    clips = {}
    for name, length in (("idle", 2.4), ("walk", 0.8), ("hurt", 0.4), ("death", 1.1), (attack, 0.8)):
        tracks = {}
        clip = clips[name] = dict(animation_length=length, bones=tracks)
        walk, strike, idle = name == "walk", name == attack, name == "idle"
        if walk or idle:
            clip["loop"] = True
        if walk:
            clip["stride"] = 2.6 if mounted else 1.6

        def track(b, values, axis=0, channel="rotation", times=None, ease="easeInOutSine", vec=None):
            if times is None:
                times = [length * i / (len(values) - 1) for i in range(len(values))]
            keys = tracks.setdefault(b, {})[channel] = {}
            for t, v in zip(times, values):
                out = list(vec(v)) if vec else [0, 0, 0]
                if not vec:
                    out[axis] = v
                keys[str(round(t, 5))] = dict(vector=out, easing=ease)

        if mounted:
            track("snout", [0, 7 if walk else 3, 0])
            track("tail", [0, 25, 0, -25, 0] if walk else [0, 12, 0])
            track("boar", [0, 1, 0, 1, 0] if walk else [0, 0.35, 0], 1, "position")
            if walk:
                for s in (-1, 1):
                    for z in (-8, 11):
                        a = s * (32 if z < 0 else -32)
                        track(f"hoof{s}_{z}", [a, -a, a])
            # the flail whirls overhead: arm up, wrist back, chain swung out and spun round the handle
            if strike:
                # still whirling, then the ball is brought down forward onto the target
                times = [0, 0.15, 0.25, 11 / 30, 0.46, 0.64, 0.8]
                track("swing", [-176, -178, -178, -80, -70, -130, -176], times=times)
                track("wrist", [0, 15, 30, -20, -25, -5, 0], times=times)
                track("chain", [72, 75, 80, -15, -5, 40, 72], times=times)
                track("spin", [0, 240, 400, 520, 540, 630, 720], 1, times=times, ease="linear")
                track("body", [0, -8, -12, 14, 12, 4, 0], times=times)
            elif name == "death":
                track("swing", [-176, -60, -20])
                track("chain", [72, 20, 0])
            else:
                # as in the game the flail never stops whirling over his head
                turns = 4 if idle else 1
                track("swing", [-176, -178, -176])
                track("chain", [72, 72])
                track("spin", [i * 90 for i in range(4 * turns + 1)], 1, ease="linear")
                track("body", [0, 0.4, 0] if idle else [0, 0.8, 0, 0.8, 0], 1, "position")
        else:
            track("cape", [8, 24 if walk or strike else 12, 8])
            track("crystal", [0, 90, 180, 270, 360], 1, ease="linear")
            track("arm_l", [-12, -15, -12] if not walk else [-12, -18, -12])
            times = [0, .16, .26, 11 / 30, .46, .8] if strike else None
            arm = [-35, -72, -103, -65, -58, -35] if strike else (
                [-34, -39, -34] if walk else [-35, -37, -35])
            track("arm_r", arm, times=times)
            track("wrist", [-a for a in arm], times=times)
            rest = (35, 0, 57)
            poses = [rest, (30, 0, 40), (18, 0, 48), (58, -14, 43), (55, -14, 43), rest] if strike else [rest, rest]
            track("staff", poses, times=times, vec=lambda v: v)
            if walk:
                for s in (-1, 1):
                    track("leg_r" if s < 0 else "leg_l", [s * 26, -s * 26, s * 26])
                track("body", [0, 0.6, 0, 0.6, 0], 1, "position")
            elif strike:
                track("body", [0, -6, -4, 10, 8, 0], times=times)
                track("head", [0, -6, -4, 6, 4, 0], times=times)
                track("crystal", [0, 300, 520, 720, 760, 900], 1, times=times, ease="linear")
            else:
                track("body", [0, 0.4, 0], 1, "position")
                track("head", [0, 2, 0])
        if name == "hurt":
            track("body", [0, -16, 0])
            track("head", [0, -10, 0])
        if name == "death":
            track("root", [0, 12, 85, 90] if mounted else [0, -12, -85, -90], 2)
            if not mounted:
                track("staff", [(35, 0, 57), (30, 0, 19), (28, 0, 10), (28, 0, 10)], vec=lambda v: v)
            track("root", [0, 1, 9 if mounted else 10.6, 8 if mounted else 10.6], 1, "position")
            clip["events"] = [dict(t=0.65, type="sound", sound="troll.body_fall")]
        if strike:
            event = (
                dict(type="hit", shape="line", radius=4.4, width=0.86, knockback=0.35)
                if mounted
                else dict(type="magic_bolt", radius=16)
            )
            clip["events"] = [
                dict(t=11 / 30, type="sound", sound="siegius.cut" if mounted else "siegius.mage"),
                dict(t=11 / 30, **event),
            ]
    return clips


def check_mage(model, clips):
    for name, data in clips.items():
        clip = Clip(name, data)
        for t in np.linspace(0, clip.length, round(clip.length * 60) + 1):
            mats = model.world_matrices(clip.sample(t))
            for part in ("staff", "shield", "crystal"):
                if model.lowest_y(mats, part) < 0:
                    raise ValueError(f"{name} {t:.3f}: {part} below floor")
            grip = model.point(mats, "arm_r", GRIP)
            tip = model.point(mats, "crystal", ORB)
            # Sample every half pixel from the butt through the crystal.
            shaft = np.linspace(grip - .6 * (tip - grip), tip, 65)
            for part in ("head", "body", "cape", "shield", "leg_r", "leg_l", "arm_l", "arm_r"):
                clearance = model.clearance(mats, part, shaft)
                if part == "arm_r":
                    clearance[16:32] = np.inf  # intended palm contact
                if clearance[:60].min() < .7 or clearance[-1] < 4:
                    raise ValueError(f"{name} {t:.3f}: staff intersects {part}")
        data["bones"]["orb_tip"] = model.bake_marker(clip, "crystal", ORB)


def generate(model, key, title, attack):
    bones = []

    def bone(name, parent, pivot):
        boxes = []
        bones.append((name, parent, pivot, boxes))
        return boxes

    bone("root", None, (0, 0, 0))
    model(bone)
    if model == rider:
        scale_bones(bones, RIDER_BONES, 0.8, (0, 18.5, 4))
    path = ROOT / "rig_src/examples/creatures" / key
    path.mkdir(exist_ok=True)
    materials = {k: (tuple(bytes.fromhex(c)), n, None, 0, s) for k, (c, n, s) in COLORS.items()}
    rig = RigConfig("troll")
    rig.floor = 0
    rig.geo, rig.texture = build(
        key, bones, materials, decals=DECALS, atlas_width=512,
        seed=573 if model == rider else 463, visible=(9, 7, 2), output_dir=path,
    )
    if model == mage:
        apply_skin(rig.geo, rig.texture, path)
    clips = animations(model == rider, attack)
    scene = Scene(rig)
    if model == mage:
        check_mage(scene.model, clips)
    config = dict(name=title, idle="idle", walk="walk", hurt="hurt", death="death")
    data = dict(
        format_version="1.8.0", rig=dict(head="head", shadow=1 if model == rider else 0.6), animations=clips
    )
    for name, obj in (("creature", config), ("animations", data)):
        (path / (name + ".json")).write_text(json.dumps(obj, separators=(",", ":")) + "\n")
    dest = ROOT / "dev/src/patch/resources/assets/customnpcs/rig/creatures" / key
    dest.mkdir(exist_ok=True)
    for name in ("model.geo.json", "texture.png", "animations.json", "creature.json", "script.js"):
        (dest / name).write_bytes((path / name).read_bytes())
    for name, t in (("idle", 0.31), (attack, 11 / 30)):
        for yaw, tag in ((42, ""), (200, "-back"), (-60, "-left")):
            pose = Clip(name, clips[name]).sample(t)
            pic = scene.renderer.render(
                pose, yaw=yaw, pitch=-9, size=(680, 560), px_per_unit=6 if model == rider else 8, center=(340, 500)
            )[0]
            pic.save(ROOT / "downloads" / f"{key}-{name}{tag}.png")


if __name__ == "__main__":
    generate(mage, "mysterious_man", "Mysterious Man", "cast_bolt")
    generate(rider, "mace_rider", "Mace Rider", "chain_strike")
