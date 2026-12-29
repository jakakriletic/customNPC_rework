"""Build Vitez Gorgon: the mad glutton of the Black Army. A knight a head broader than others, great helm with a slit, black mail,
a red beast on the chest, and a maul nobody else could lift. In his left hand, when a clip shows it: a ham (prop_ham) or a pork chop (prop_chop).

    py -3 tools/rig/models/build_gorgon.py
"""
import sys
from pathlib import Path

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.path.insert(0, str(Path(__file__).resolve().parent))
from geobuild import ROOT, box, px, build  # noqa: E402
from build_humanoid import ORDER, PARENT, PIV, mirrored  # noqa: E402

RED, RED_DARK, BLOOD = (176, 26, 26), (120, 14, 16), (110, 10, 12)
X = -8.0                                          # his right arm hangs here
JOINTS = {**PIV, "torso": (0, 13, 0), "head": (0, 25, -.4),
          "armR": (-6.8, 23, 0), "lowerArmR": (X, 17.5, 0), "handR": (X, 12.4, 0), "weapon": (X, 10.6, 0),
          "armL": (6.8, 23, 0), "lowerArmL": (-X, 17.5, 0), "handL": (-X, 12.4, 0), "shield": (10, 14, 0),
          "legR": (-2.5, 12, 0), "shinR": (-2.5, 6.4, 0), "legL": (2.5, 12, 0), "shinL": (2.5, 6.4, 0)}


def maul():
    y, z = 10.6, -25
    return [box((X - .8, y - .8, z + 4), (1.6, 1.6, 31), "wood", 1.0),
            box((X - 1.1, y - 1.1, -4), (2.2, 2.2, 8), "leather", 1.0),
            box((X - 1.1, y - 1.1, z + 8), (2.2, 2.2, 5), "leather", 1.0),
            box((X - 1.6, y - 1.6, 9), (3.2, 3.2, 3), "steel", 1.0),
            box((X - 1.7, y - 1.7, z + 4), (3.4, 3.4, 3), "band", 1.0),
            box((X - 4.4, y - 7, z - 4.4), (8.8, 14, 8.8), "iron", 1.0, tag="skull"),
            box((X - 4.8, y - 1.6, z - 4.8), (9.6, 3.2, 9.6), "band", 1.0),
            box((X - 5.3, y + 6.4, z - 5.3), (10.6, 2.8, 10.6), "steel", 1.0, tag="blood"),
            box((X - 5.3, y - 9.2, z - 5.3), (10.6, 2.8, 10.6), "steel", 1.0, tag="blood")]


def gorgon():
    arm_r = [box((-10.2, 17, -2.4), (4.6, 7, 4.8), "mail", 1.0, tag="mail"),
             box((-10.9, 20.6, -3.1), (5.7, 4.2, 6.2), "plate", 1.0, tag="rim"),
             box((-10.4, 24.6, -2.4), (4.6, 1, 4.8), "plate", 1.0)]
    fore_r = [box((-10.1, 13, -2.2), (4.3, 5, 4.4), "mail", 1.0, tag="mail"),
              box((-10.4, 12.2, -2.6), (4.9, 3.2, 5.2), "plate", 1.0, tag="rim")]
    hand_r = [box((-10.6, 8.4, -2.7), (5.2, 4.2, 5.4), "gauntlet", 1.0, tag="knuckles")]
    leg_r = [box((-4.7, 6.2, -2.4), (4.5, 6, 4.8), "cloth", 1.0),
             box((-5.1, 8.6, -2.8), (4.6, 3.2, 5.6), "mail", 1.0, tag="mail")]
    shin_r = [box((-4.5, 1, -2.2), (4.1, 5.6, 4.4), "cloth", 1.0),
              box((-4.8, 4.6, -2.8), (4.6, 2.4, 5.2), "plate", 1.0, tag="rim"),
              box((-4.8, 0, -4), (4.6, 2.4, 6.6), "plate", 1.0)]
    parts = {
        "hips": [box((-4.7, 10.4, -2.7), (9.4, 3, 5.4), "cloth", 1.0),
                 box((-5, 12.4, -3), (10, 2.2, 6), "leather", 1.0),
                 box((-1.8, 12.1, -3.6), (3.6, 2.8, .8), "steel", 1.0, tag="buckle"),
                 # What he carries for bad times: a small ham at the belt.
                 box((4.4, 8.4, -.6), (2.4, 3.4, 2.6), "ham", 1.0), box((5.1, 11.6, .2), (1, 1.8, 1), "bone", 1.0)],
        "torso": [box((-4.8, 14.2, -2.8), (9.6, 4, 5.6), "cloth", 1.0),
                  box((-5.9, 17.6, -3.5), (11.8, 7.2, 7), "cloth", 1.0, tag="beast"),
                  box((-4.2, 24.4, -3.2), (8.4, 1.4, 6.4), "mail", 1.0, tag="mail")],
        "head": [box((-4.2, 25, -4.6), (8.4, 9, 8.4), "helm", 1.0, tag="face"),
                 box((-4.5, 30.4, -4.9), (9, 1.2, 9), "plate", 1.0),
                 box((-.6, 25, -5.1), (1.2, 5.2, .6), "steel", 1.0),
                 box((-4.5, 24.6, -4.9), (9, 1.2, 9), "plate", 1.0),
                 box((-3.4, 33.8, -3.8), (6.8, .9, 6.8), "helm", 1.0)],
        "armR": arm_r, "lowerArmR": fore_r, "handR": hand_r, "weapon": maul(),
        "armL": mirrored(arm_r), "lowerArmL": mirrored(fore_r), "handL": mirrored(hand_r),
        "legR": leg_r, "shinR": shin_r, "legL": mirrored(leg_r), "shinL": mirrored(shin_r),
    }
    h = 10.4
    ham = [box((7.4, h - .6, -4), (1.2, 1.2, 8), "bone", 1.0), box((6.9, h - 1.1, 3.6), (2.2, 2.2, 1.4), "bone", 1.0),
           box((6.1, h - 1.9, -5.6), (3.8, 3.8, 2.6), "ham", 1.0), box((5.2, h - 2.8, -11.4), (5.6, 5.6, 6.2), "ham", 1.0, tag="bitten"),
           box((6, h - 2, -12.4), (4, 4, 1.2), "meat", 1.0)]
    chop = [box((5.4, h - .8, -8.6), (5.2, 1.6, 5.4), "meat", 1.0, tag="fat"), box((7.4, h - .5, -3.6), (1.2, 1, 5), "bone", 1.0)]
    mats = {
        "plate": ((92, 92, 95), 7, (106, 106, 110), 0.12, "plain"),
        "helm": ((104, 104, 106), 7, (120, 120, 122), 0.14, "plain"),
        "gauntlet": ((84, 84, 88), 6, None, 0.0, "plain"),
        "mail": ((58, 58, 61), 4, None, 0.0, "plain"),
        "cloth": ((21, 20, 22), 6, (36, 36, 39), 0.22, "plain"),
        "leather": ((112, 66, 32), 7, None, 0.0, "strap"),
        "steel": ((150, 152, 158), 8, (172, 174, 180), 0.12, "plain"),
        "iron": ((50, 50, 55), 7, (68, 68, 74), 0.14, "plain"),
        "band": (RED_DARK, 7, RED, 0.12, "plain"),
        "wood": ((74, 50, 32), 8, None, 0.0, "grain"),
        "bone": ((226, 216, 190), 6, None, 0.0, "plain"),
        "ham": ((176, 84, 58), 9, (204, 118, 78), 0.18, "plain"),
        "meat": ((206, 112, 96), 8, (226, 150, 128), 0.2, "plain"),
    }
    decals = {"mail": mail, "rim": rim, "knuckles": knuckles, "face": face_, "beast": beast, "buckle": buckle, "blood": blood,
              "skull": skull, "bitten": bitten, "fat": fat}
    bones = [(n, PARENT[n], JOINTS[n], parts.get(n, [])) for n in ORDER]
    return bones + [("prop_ham", "handL", (8, h, 0), ham), ("prop_chop", "handL", (8, h, 0), chop)], mats, decals


SIDES = ("north", "south", "east", "west")


def mail(img, face):
    img[::2, ::2] *= .55
    img[1::2, 1::2] *= .55


def rim(img, face):
    if face in SIDES:
        img[0, :] *= 1.22
        img[-1, :] *= .6


def knuckles(img, face):
    if face in SIDES:
        img[0, :] *= .6
        img[2:, 1::2] *= .82


def face_(img, face):
    h, w = img.shape[:2]                                   # 9 x 8
    if face == "north":
        img[4, 1:w - 1] = (6, 5, 6)                        # the slit; behind it one eye wide open, one half shut
        img[3, 1:3] = (6, 5, 6)
        px(img, 1, 4, (236, 226, 214)); px(img, 2, 4, (206, 24, 20))
        px(img, w - 3, 4, (190, 30, 24))
        for u, v in ((1, 6), (2, 7), (w - 2, 6), (w - 3, 7), (1, 8), (w - 2, 8)):
            px(img, u, v, (10, 9, 10))
        px(img, 5, 1, (66, 66, 68)); px(img, 6, 2, (66, 66, 68)); px(img, 6, 1, (76, 76, 78))        # a dent
    elif face in SIDES:
        img[4, 1:3 if face == "west" else 2] *= .5
        img[1::3, 1::3] *= .8


BEAST = ("............",
         ".....##..#..",
         "....#####...",
         "...######...",
         "..##.####...",
         "...#######..",
         "...##..##...")


def beast(img, face):
    """The red beast rampant, as on his old coat."""
    if face != "north":
        return
    h, w = img.shape[:2]
    for v in range(min(h, 7)):
        for u in range(min(w, 12)):
            if BEAST[v][u] == "#":
                img[v, u] = RED if (u + v) % 3 else (198, 40, 36)


def buckle(img, face):
    if face == "north":
        h, w = img.shape[:2]
        img[h // 2, 1:w - 1] = (60, 60, 64)


def blood(img, face):
    h, w = img.shape[:2]
    if face in ("up", "down"):
        for v in range(h):
            for u in range(w):
                d = ((u - w * .45) ** 2 + (v - h * .55) ** 2) ** .5
                if d + ((u * 7 + v * 13) % 5) * .55 < 4.6:
                    img[v, u] = BLOOD if (u * 3 + v) % 4 else (70, 8, 10)
        for u, v in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
            px(img, u, v, (64, 64, 68))
    else:
        img[0, :] *= 1.12
        for u, n in ((1, 2), (2, 1), (6, 3), (7, 1)) if face in ("north", "east") else ((3, 1), (8, 2)):
            for v in range(n):
                px(img, u, h - 1 - v, BLOOD)


SKULL = ("..####..",
         ".######.",
         ".#..#..#",
         ".#..#..#",
         ".######.",
         "..#.#.#.")


def skull(img, face):
    if face in ("east", "west", "north"):
        h, w = img.shape[:2]
        for top in (0,):
            for v, row in enumerate(SKULL[:max(0, h)]):
                for u, c in enumerate(row):
                    if c == "#" and u < w:
                        px(img, u, top + v, (128, 126, 120))


def bitten(img, face):
    h, w = img.shape[:2]
    if face in SIDES:
        img[0, :] = (120, 50, 34)
        img[-1, ::2] *= .8
    if face == "up":
        img[: h // 2, w // 2:] = (214, 122, 104)
        px(img, w // 2 + 1, 1, (232, 222, 198))


def fat(img, face):
    if face in ("up", "down"):
        img[0, :] = img[:, 0] = (240, 220, 196)
        img[::2, 2::3] *= .82


if __name__ == "__main__":
    bones, mats, decals = gorgon()
    build("gorgon", bones, mats, decals, atlas_width=128, visible=(6, 6, 2), output_dir=ROOT / "rig_src/examples/creatures/gorgon")
