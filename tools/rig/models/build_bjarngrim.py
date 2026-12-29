"""Build Bjarngrim Mountain-Shoulder: the right hand of the jarl in battle. A Viking a head taller than others, bear fur over mail,
a spectacle helmet, a braided red beard, and Winterbite, a greatsword as long as another man, which he carries on his shoulder.

    py -3 tools/rig/models/build_bjarngrim.py
"""
import sys
from pathlib import Path

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.path.insert(0, str(Path(__file__).resolve().parent))
from geobuild import ROOT, box, px, build  # noqa: E402
from build_humanoid import ORDER, PARENT, PIV, mirrored  # noqa: E402

X = -7.6                                           # his right arm hangs here
JOINTS = {**PIV, "torso": (0, 13, 0), "head": (0, 25, -.4),
          "armR": (-6.6, 23, 0), "lowerArmR": (X, 17.5, 0), "handR": (X, 12.4, 0), "weapon": (X, 10.6, 0),
          "armL": (6.6, 23, 0), "lowerArmL": (-X, 17.5, 0), "handL": (-X, 12.4, 0), "shield": (10, 14, 0),
          "legR": (-2.5, 12, 0), "shinR": (-2.5, 6.4, 0), "legL": (2.5, 12, 0), "shinL": (2.5, 6.4, 0)}
SIDES = ("north", "south", "east", "west")


def greatsword():
    """In the bind pose it points forward (-Z), the flat of the blade to the sides."""
    y = 10.6
    return [box((X - .7, y - .7, -4), (1.4, 1.4, 12), "leather", 1.0, tag="wrap"),
            box((X - 1.4, y - 1.4, 8), (2.8, 2.8, 2.6), "gold", 1.0, tag="gem"),
            box((X - 1, y - 6, -6), (2, 12, 2), "gold", 1.0, tag="guard"),
            box((X - 1.2, y - 7, -7), (2.4, 2, 3), "gold", 1.0), box((X - 1.2, y + 5, -7), (2.4, 2, 3), "gold", 1.0),
            box((X - .6, y - 2.6, -17), (1.2, 5.2, 11), "blade", 1.0, tag="runes"),
            box((X - .5, y - 2.2, -32), (1, 4.4, 15), "blade", 1.0, tag="runes"),
            box((X - .45, y - 1.6, -35), (.9, 3.2, 3), "blade", 1.0, tag="edge"),
            box((X - .4, y - .8, -37), (.8, 1.6, 2), "blade", 1.0)]


def warrior():
    arm_r = [box((-9.7, 17, -2.3), (4.3, 6.6, 4.6), "mail", 1.0, tag="mail"),
             box((-10.6, 20.8, -3.2), (5.8, 4.4, 6.4), "fur", 1.0), box((-10, 24.8, -2.4), (4.8, 1.2, 4.8), "fur_light", 1.0)]
    fore_r = [box((-9.6, 13, -2.1), (4.1, 5, 4.2), "skin", 1.0, tag="scar"),
              box((-9.9, 12.4, -2.4), (4.7, 3.4, 4.8), "leather", 1.0, tag="ring")]
    hand_r = [box((-9.9, 8.6, -2.4), (4.7, 4, 4.8), "skin", 1.0, tag="knuckles")]
    leg_r = [box((-4.7, 6.2, -2.4), (4.5, 6, 4.8), "wool", 1.0), box((-5, 8.8, -2.8), (4.6, 3.2, 5.6), "mail", 1.0, tag="mail")]
    shin_r = [box((-4.4, 1, -2.1), (4, 5.6, 4.2), "wrap", 1.0, tag="bands"),
              box((-4.8, 4.8, -2.6), (4.7, 1.8, 5.2), "fur", 1.0), box((-4.7, 0, -3.8), (4.5, 2.4, 6.2), "boot", 1.0)]
    parts = {
        "hips": [box((-4.7, 10.4, -2.7), (9.4, 3, 5.4), "mail", 1.0, tag="mail"), box((-5, 12.4, -3), (10, 2, 6), "leather", 1.0),
                 box((-1.7, 12, -3.6), (3.4, 2.8, .8), "gold", 1.0, tag="buckle"),
                 box((-2.2, 6.6, -3.1), (4.4, 5.6, .7), "red", 1.0, tag="knot"),
                 box((4.6, 9.4, -1), (2, 3.6, 2), "horn", 1.0), box((4.4, 12.4, -1.2), (2.4, 1, 2.4), "gold", 1.0)],
        "torso": [box((-4.8, 14.2, -2.8), (9.6, 4, 5.6), "mail", 1.0, tag="mail"),
                  box((-5.8, 17.6, -3.4), (11.6, 7.2, 6.8), "mail", 1.0, tag="chest"),
                  box((-6.4, 22.4, -4), (12.8, 3.2, 8), "fur", 1.0), box((-4.6, 25, -3.4), (9.2, 1.2, 6.8), "fur_light", 1.0),
                  # the bear's skin down his back
                  box((-5.6, 9, 3.4), (11.2, 14.6, 1.2), "fur", 1.0, tag="hem"), box((-1.2, 21.4, -4.6), (2.4, 2.4, .9), "gold", 1.0, tag="gem")],
        "head": [box((-4, 25, -4.4), (8, 8.6, 8), "skin", 1.0, tag="face"),
                 box((-4.4, 30.2, -4.8), (8.8, 3.8, 8.8), "helm", 1.0, tag="rim"), box((-3.3, 34, -3.7), (6.6, 1, 6.6), "helm", 1.0),
                 box((-.7, 30, -5.1), (1.4, 4.4, 9.4), "gold", 1.0), box((-.6, 27.6, -5.2), (1.2, 3, .8), "helm", 1.0),
                 box((-3.7, 28, -4.9), (7.4, .9, .6), "helm", 1.0), box((-3.9, 28.2, -4.9), (.9, 2.4, .6), "helm", 1.0), box((3, 28.2, -4.9), (.9, 2.4, .6), "helm", 1.0),
                 # hair behind, beard in front with two braids
                 box((-4.3, 24.4, .4), (8.6, 6.4, 3.8), "hair", 1.0, tag="strands"),
                 box((-4.2, 24.2, -5), (8.4, 3.4, 4.4), "hair", 1.0, tag="strands"), box((-3, 21.6, -5.4), (6, 3.4, 2.4), "hair", 1.0, tag="strands"),
                 box((-2.5, 18.8, -5.3), (1.6, 3.2, 1.6), "hair", 1.0), box((.9, 18.8, -5.3), (1.6, 3.2, 1.6), "hair", 1.0),
                 box((-2.7, 19.4, -5.5), (2, 1, 2), "gold", 1.0), box((.7, 19.4, -5.5), (2, 1, 2), "gold", 1.0)],
        "armR": arm_r, "lowerArmR": fore_r, "handR": hand_r, "weapon": greatsword(),
        "armL": mirrored(arm_r), "lowerArmL": mirrored(fore_r), "handL": mirrored(hand_r),
        "legR": leg_r, "shinR": shin_r, "legL": mirrored(leg_r), "shinL": mirrored(shin_r)}
    mats = {
        "skin": ((206, 158, 128), 6, None, 0.0, "plain"), "hair": ((150, 66, 28), 9, (184, 92, 42), 0.25, "plain"),
        "mail": ((96, 100, 108), 5, None, 0.0, "plain"), "helm": ((120, 124, 132), 7, (142, 146, 154), 0.14, "plain"),
        "fur": ((74, 52, 36), 10, (104, 78, 54), 0.3, "fur"), "fur_light": ((128, 102, 74), 10, (154, 126, 94), 0.3, "fur"),
        "leather": ((92, 56, 30), 7, None, 0.0, "strap"), "boot": ((60, 42, 28), 6, None, 0.0, "plain"),
        "wool": ((38, 52, 78), 6, (52, 68, 98), 0.2, "stitch"), "wrap": ((140, 122, 94), 6, None, 0.0, "plain"),
        "red": ((146, 30, 28), 7, (170, 42, 36), 0.2, "stitch"), "gold": ((196, 152, 62), 8, (228, 188, 96), 0.16, "plain"),
        "blade": ((178, 188, 202), 5, (206, 216, 228), 0.14, "plain"), "horn": ((214, 196, 160), 8, None, 0.0, "plain")}
    decals = dict(mail=mail, scar=scar, ring=ring, knuckles=knuckles, bands=bands, buckle=buckle, knot=knot, chest=chest, hem=hem, gem=gem,
                  face=face_, rim=rim, strands=strands, wrap=wrap, guard=guard, runes=runes, edge=edge)
    return [(n, PARENT[n], JOINTS[n], parts.get(n, [])) for n in ORDER], mats, decals


def mail(img, face):
    img[::2, ::2] *= .62
    img[1::2, 1::2] *= .62


def chest(img, face):
    """Mail with a leather baldric across it."""
    mail(img, face)
    if face in ("north", "south"):
        h, w = img.shape[:2]
        for v in range(h):
            u = int((v if face == "north" else h - v) * w / h * .8) + 1
            for k in range(2):
                px(img, min(w - 1, u + k), v, (104, 62, 32))


def scar(img, face):
    if face in SIDES:
        h, w = img.shape[:2]
        for u in range(w):
            px(img, u, 1, (52, 76, 104)) if u % 3 else None          # woad rings
            px(img, u, 2, (52, 76, 104)) if (u + 1) % 3 == 0 else None


def ring(img, face):
    if face in SIDES:
        img[0, :] = (196, 152, 62)
        img[-1, :] *= .7


def knuckles(img, face):
    if face in SIDES:
        img[2:, 1::2] *= .84


def bands(img, face):
    if face in SIDES:
        for v in range(img.shape[0]):
            for u in range(img.shape[1]):
                if (u + 2 * v) % 5 == 0:
                    img[v, u] *= .6


def buckle(img, face):
    if face == "north":
        img[img.shape[0] // 2, 1:-1] = (90, 60, 24)


def knot(img, face):
    if face == "north":
        h, w = img.shape[:2]
        img[-1, :] = (196, 152, 62)
        for u, v in ((1, 1), (2, 2), (1, 3), (2, 0), (w - 2, 2)):
            px(img, u, v, (214, 170, 78))


def hem(img, face):
    if face in ("north", "south"):
        img[-1, ::2] *= .45
        img[-2, ::3] *= .7


def gem(img, face):
    h, w = img.shape[:2]
    px(img, w // 2, h // 2, (60, 150, 210))


def face_(img, face):
    if face != "north":
        return
    w = img.shape[1]                                       # 8 wide; the helmet's spectacles leave rows 3-4 free
    for u in (1, 2, w - 3, w - 2):
        px(img, u, 3, (120, 60, 30))
    px(img, 1, 4, (240, 240, 240)); px(img, 2, 4, (70, 150, 220)); px(img, w - 2, 4, (240, 240, 240)); px(img, w - 3, 4, (70, 150, 220))
    for v in (4, 5):
        px(img, w - 2, v + 1, (160, 84, 72))               # an old cut below the left eye


def rim(img, face):
    if face in SIDES:
        img[-1, :] = (196, 152, 62)
        img[0, :] *= 1.15
        img[1:-1, 2::5] *= .7


def strands(img, face):
    if face in SIDES:
        img[:, ::3] *= .74
        img[:, 1::4] *= 1.14


def wrap(img, face):
    if face not in ("north", "south"):
        (img[::3, :] if img.shape[0] > img.shape[1] else img[:, ::3]).__imul__(.55)


def guard(img, face):
    if face in SIDES:
        img[::3, :] *= .72


RUNES = ("#..#.#.##..#.", "#.#..##..#.##", "##...#..#..#.")


def runes(img, face):
    """A dark fuller with runes in cold blue along the blade."""
    if face not in ("east", "west"):
        return
    a = img if img.shape[1] >= img.shape[0] else img.transpose(1, 0, 2)
    h, w = a.shape[:2]
    a[0, :] = a[-1, :] = (226, 234, 242)
    m = h // 2
    a[m - (h > 3):m + 1, 1:-1] = (96, 106, 122)
    for u in range(1, w - 1):
        if RUNES[1][u % 13] == "#":
            a[m, u] = (92, 196, 240)


def edge(img, face):
    if face in ("east", "west"):
        img[0, :] = img[-1, :] = (226, 234, 242)


if __name__ == "__main__":
    bones, mats, decals = warrior()
    build("bjarngrim", bones, mats, decals, atlas_width=128, visible=(6, 6, 2), output_dir=ROOT / "rig_src/examples/creatures/bjarngrim")
