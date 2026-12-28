"""Build the Teptac (trampler) after the owner's old skin: a huge human brute in a grated helmet with a blue plume,
mail sleeves, bare forearms, riveted gauntlets, a blue belt with a gold buckle, and a spiked mace.

    py -3 tools/rig/models/build_teptac.py

Bones of the humanoid family (build_humanoid), but his own joints: shoulders far apart, short thick legs.
"""
import sys
from pathlib import Path

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.path.insert(0, str(Path(__file__).resolve().parent))
from geobuild import ROOT, box, px, build  # noqa: E402
from build_humanoid import ORDER, PARENT, PIV, mirrored  # noqa: E402

GOLD, GOLD_DARK, BLUE = (238, 216, 58), (214, 186, 34), (10, 146, 226)
X = -12.6                                         # his right arm hangs here
JOINTS = {**PIV, "torso": (0, 13, 0), "head": (0, 25, -1),
          "armR": (-10.6, 23, 0), "lowerArmR": (X, 17, 0), "handR": (X, 11.5, 0), "weapon": (X, 10, 0),
          "armL": (10.6, 23, 0), "lowerArmL": (-X, 17, 0), "handL": (-X, 11.5, 0), "shield": (15.5, 14, 0),
          "legR": (-3.6, 11, 0), "shinR": (-3.7, 6, 0), "legL": (3.6, 11, 0), "shinL": (3.7, 6, 0)}


def mace():
    """Spiked mace, held along z: a round iron head with studs, a blue band and a gold cap at each end of the shaft."""
    y, z = 10, -29
    out = [box((X - .8, y - .8, z + 9), (1.6, 1.6, 27), "wood", 1.0),
           box((X - 1.1, y - 1.1, -4), (2.2, 2.2, 8), "leather", 1.0),
           box((X - 1.4, y - 1.4, 7), (2.8, 2.8, 2), "gold", 1.0),
           box((X - 1.5, y - 1.5, z + 10), (3, 3, 3), "band", 1.0),
           box((X - 5, y - 5, z), (10, 10, 10), "iron", 1.0),
           box((X - 6, y - 3.5, z + 1.5), (12, 7, 7), "iron", 1.0),
           box((X - 3.5, y - 6, z + 1.5), (7, 12, 7), "iron", 1.0)]
    for a in (-2.6, 1.2):
        for b in (z + 2.4, z + 6.2):
            out += [box((X + a, y + 6, b), (1.4, 2.4, 1.4), "steel", 1.0), box((X + a, y - 8.4, b), (1.4, 2.4, 1.4), "steel", 1.0),
                    box((X + 6, y + a, b), (2.4, 1.4, 1.4), "steel", 1.0), box((X - 8.4, y + a, b), (2.4, 1.4, 1.4), "steel", 1.0)]
        out += [box((X + a, y - 2.6, z - 2.2), (1.4, 1.4, 2.2), "steel", 1.0), box((X + a, y + 1.2, z - 2.2), (1.4, 1.4, 2.2), "steel", 1.0)]
    return out


def teptac():
    arm_r = [box((X - 3.4, 16.5, -3.4), (6.8, 8, 6.8), "mail", 1.0),
             box((X - 4, 21, -4.2), (8.6, 5.4, 8.4), "plate", 1.0, tag="rivets"),
             box((X - 3.2, 26, -3.2), (6.6, 1.2, 6.4), "plate", 1.0)]
    fore_r = [box((X - 3, 13.4, -3), (6, 4.4, 6), "skin", 1.0),
              box((X - 3.4, 12.8, -3.4), (6.8, 2, 6.8), "band", 1.0)]
    hand_r = [box((X - 4, 7.8, -4), (8, 5.4, 8), "gauntlet", 1.0, tag="rivets")]
    leg_r = [box((-6.9, 5.6, -3.4), (6.6, 6, 6.8), "mail", 1.0, tag="hem")]
    shin_r = [box((-6.6, 1, -3), (6.2, 5.4, 6), "gauntlet", 1.0),
              box((-7, 4, -3.6), (6.8, 1.6, 6.8), "plate", 1.0),
              box((-7.1, 0, -5), (7, 2.8, 8.6), "plate", 1.0)]
    parts = {
        "hips": [box((-7, 9, -4), (14, 4.6, 8), "mail", 1.0),
                 box((-7.6, 11.8, -4.6), (15.2, 2.4, 9.2), "band", 1.0),
                 box((-3.2, 10.6, -5.4), (6.4, 4.8, 1.2), "gold", 1.0, tag="buckle")],
        "torso": [box((-7.2, 13.6, -4.4), (14.4, 4, 8.8), "steel_dark", 1.0, tag="ridge"),
                  box((-9.2, 16.8, -5.6), (18.4, 8.4, 11), "steel_dark", 1.0, tag="ridge"),
                  box((-7.4, 24.8, -4.4), (14.8, 1.8, 9), "plate", 1.0),
                  box((-9.5, 16.6, -5.9), (19, 1.2, 11.6), "plate", 1.0)],
        "head": [box((-4, 25, -5), (8, 8.4, 8), "skin", 1.0, tag="face"),
                 box((-4.6, 24.6, -4.2), (9.2, 9.4, 8), "helm", 1.0),          # open at the eyes: brow above, grate below
                 box((-4.8, 30.6, -5.8), (9.6, 2.8, 3), "helm", 1.0, tag="brow"),
                 box((-4.8, 24.2, -5.9), (9.6, 4.4, 3), "helm", 1.0, tag="grate"),
                 box((-5.2, 25.4, -5.2), (1.2, 7, 3), "helm", 1.0), box((4, 25.4, -5.2), (1.2, 7, 3), "helm", 1.0),
                 box((-3.6, 33.8, -4), (7.2, 1.2, 7), "helm", 1.0),
                 box((-1, 34.6, -3), (2, 1.6, 6), "plate", 1.0),
                 box((-.9, 35.4, 0), (1.8, 4, 3.4), "plume", 1.0, tag="plume"),
                 box((-.9, 33.6, 3), (1.8, 5, 3), "plume", 1.0, tag="plume"),
                 box((-.9, 28.6, 5), (1.8, 7, 2), "plume", 1.0, tag="plume")],
        "armR": arm_r, "lowerArmR": fore_r, "handR": hand_r, "weapon": mace(),
        "armL": mirrored(arm_r), "lowerArmL": mirrored(fore_r), "handL": mirrored(hand_r),
        "legR": leg_r, "shinR": shin_r, "legL": mirrored(leg_r), "shinL": mirrored(shin_r),
    }
    mats = {
        "plate": ((40, 40, 42), 6, (52, 52, 55), 0.10, "plain"),
        "steel_dark": ((58, 58, 60), 5, None, 0.0, "plain"),
        "gauntlet": ((47, 47, 48), 4, None, 0.0, "plain"),
        "helm": ((50, 50, 52), 8, (62, 62, 64), 0.16, "plain"),
        "mail": ((212, 212, 214), 3, None, 0.0, "scales"),
        "skin": ((238, 188, 134), 4, None, 0.0, "plain"),
        "band": (BLUE, 6, (8, 122, 196), 0.10, "plain"),
        "plume": ((12, 140, 216), 10, (60, 180, 244), 0.18, "plain"),
        "gold": ((238, 216, 58), 5, None, 0.0, "plain"),
        "iron": ((44, 45, 50), 8, (66, 67, 74), 0.14, "plain"),
        "steel": ((186, 190, 198), 6, None, 0.0, "plain"),
        "leather": ((70, 46, 30), 6, None, 0.0, "strap"),
        "wood": ((92, 64, 40), 8, None, 0.0, "grain"),
    }
    decals = {"face": face_, "brow": brow, "grate": grate, "ridge": ridge, "buckle": buckle, "rivets": rivets, "hem": hem, "plume": plume}
    return [(n, PARENT[n], JOINTS[n], parts.get(n, [])) for n in ORDER], mats, decals


def face_(img, face):
    if face == "north":
        w = img.shape[1]
        for a, b in ((1, 2), (w - 2, w - 3)):      # white outside, pupil inside, a dark scowl above
            img[3:5, a] = (250, 250, 250)
            img[3:5, b] = (16, 14, 14)
        img[2, 1:3] = img[2, w - 3:w - 1] = (70, 44, 28)
        img[5, w // 2 - 1:w // 2 + 1] = (226, 150, 110)


def brow(img, face):
    if face == "north":
        w = img.shape[1]
        img[1, 1] = img[1, w - 2] = (142, 140, 138)
        img[1, w // 2 - 1:w // 2 + 1] = (142, 140, 138)
        img[-1, :] = (30, 30, 32)


def grate(img, face):
    if face == "north":
        w = img.shape[1]
        img[1:-1, 1:w - 1:2] = (4, 4, 5)
        img[0, :] = (34, 34, 36)


def ridge(img, face):
    """The bright rib down the middle of the breastplate, as on the skin."""
    if face in ("north", "south"):
        h, w = img.shape[:2]
        for u in range(w):
            d = abs(u - (w - 1) / 2) / (w / 2)
            img[:, u] *= 1.42 - 0.72 * d
        img[0, :] *= .6
        img[-1, :] *= .7


def buckle(img, face):
    if face == "north":
        h, w = img.shape[:2]
        img[:, 0] = img[:, -1] = img[0, :] = img[-1, :] = GOLD_DARK
        img[h // 2 - 1:h // 2 + 1, w // 2 - 1:w // 2 + 1] = BLUE


def rivets(img, face):
    h, w = img.shape[:2]
    if h > 3:
        for u in range(1, w - 1, 3):
            for v in range(1, h - 1, 3):
                px(img, u, v, (92, 92, 96))
                px(img, u + 1, v, (72, 72, 76))
                px(img, u, v + 1, (72, 72, 76))
    if face in ("north", "south", "east", "west"):
        img[-1, :] *= .6


def hem(img, face):
    if face in ("north", "south", "east", "west"):
        img[-1, :] = (238, 188, 134)


def plume(img, face):
    img[:, ::2] *= .86
    if face in ("north", "south", "east", "west"):
        img[-1, ::2] *= .8


if __name__ == "__main__":
    bones, mats, decals = teptac()
    build("teptac", bones, mats, decals, atlas_width=128, visible=(6, 6, 2), output_dir=ROOT / "rig_src/examples/creatures/teptac")
