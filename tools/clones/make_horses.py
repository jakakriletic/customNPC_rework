"""War horses for clone riders (RwCloneHorse Type "skeleton", customnpcs:mount): 128x128 horse sheets.

    py -3 tools/clones/make_horses.py <folder with the vanilla horse textures> <out>

Coat of a vanilla horse + horse armour (recoloured metal) + a cloth in the colours of the army over body, neck and rump.
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image

# (name, coat, marking or None, armour, metal tint or None, cloth, trim, pattern)
HORSES = [
    ("imperij_konj", "horse_brown", None, "iron", None, (28, 28, 34), (212, 168, 52), "border"),
    ("imperij_elita", "horse_black", None, "gold", None, (22, 20, 26), (226, 178, 48), "diamonds"),
    ("albert_konj", "horse_gray", None, "iron", (0.62, 0.66, 0.74), (120, 22, 26), (222, 222, 226), "border"),
    ("jug_konj", "horse_chestnut", "horse_markings_white", "gold", (1.0, 0.86, 0.66), (150, 24, 22), (226, 180, 70), "border"),
    ("williams_konj", "horse_white", None, "iron", None, (24, 54, 130), (236, 236, 240), "quarters"),
    ("williams_elita", "horse_white", None, "diamond", (0.95, 1.0, 1.1), (16, 36, 100), (236, 196, 72), "diamonds"),
    ("janis_konj", "horse_darkbrown", None, "iron", (0.85, 0.8, 0.7), (26, 92, 52), (232, 214, 150), "border"),
    ("jaka_konj", "horse_creamy", None, "iron", None, (150, 90, 24), (240, 226, 190), "quarters"),
    ("egipt_konj", "horse_creamy", None, "gold", None, (24, 100, 130), (234, 196, 84), "stripes"),
    ("pekel_konj", "horse_black", None, "iron", (0.42, 0.30, 0.32), (92, 12, 10), (255, 122, 20), "embers"),
]
# The box of the body on the sheet (ModelHorse of 1.12): back, right side, chest, left side, rump. The corner left of the back holds a mule's chests.
FACES = [(24, 34, 10, 24), (0, 58, 24, 10), (34, 58, 24, 10), (58, 58, 10, 10)]


def load(src, name):
    return np.asarray(Image.open(src / (name + ".png")).convert("RGBA")).astype(float)


def over(base, top):
    a = top[..., 3:4] / 255
    out = base.copy()
    out[..., :3] = base[..., :3] * (1 - a) + top[..., :3] * a
    out[..., 3] = np.maximum(base[..., 3], top[..., 3])
    return out


def cloth(base, colour, trim, pattern, rng):
    out = base.copy()
    for face, (x0, y0, w, h) in enumerate(FACES):
        side = face > 0
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                u, v = x - x0, y - y0
                hem = side and v >= h - 2
                c = np.array(colour, float)
                if hem:
                    c = np.array(trim, float) * (.72 if v == h - 1 and u % 2 else 1)
                elif pattern == "border" and side and v == h - 4:
                    c = np.array(trim, float)
                elif pattern == "diamonds" and ((u + v) % 6 == 0 or (u - v) % 6 == 0):
                    c = np.array(trim, float)
                elif pattern == "quarters" and ((u // 5 + v // 4) % 2 == 0):
                    c = np.array(trim, float)
                elif pattern == "stripes" and (u % 4 == 0 if side else v % 4 == 0):
                    c = np.array(trim, float)
                elif pattern == "embers" and rng.random() < .12:
                    c = np.array(trim, float) * rng.uniform(.6, 1)
                shade = (.80 + .20 * (h - v) / h if side else .97) * (.94 + .06 * np.sin(u * 1.6)) + rng.uniform(-.03, .03)
                out[y, x, :3] = np.clip(c * shade, 0, 255)
                out[y, x, 3] = 255
    return out


if __name__ == "__main__":
    src, out = Path(sys.argv[1]), Path(sys.argv[2])
    out.mkdir(parents=True, exist_ok=True)
    for i, (name, coat, marks, armour, tint, colour, trim, pattern) in enumerate(HORSES):
        rng = np.random.default_rng(100 + i)
        t = load(src, coat)
        if marks:
            t = over(t, load(src, marks))
        a = load(src, "horse_armor_" + armour)
        if tint:
            a[..., :3] = np.clip(a[..., :3] * np.array(tint), 0, 255)
        t = cloth(over(t, a), colour, trim, pattern, rng)
        Image.fromarray(t.astype(np.uint8)).save(out / (name + ".png"))
        print(name)
