"""Curved Roman scutums: textures and models of assets/rwshield.  py -3 tools/shield/make_scutum.py [preview.png]"""
import json
import math
import sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2] / "dev/src/patch/resources/assets/rwshield"
W, H = 36, 48                      # painted face: half a pixel of the model to a pixel
STRIPS = [3.5, 3.5, 4.0, 3.5, 3.5]  # model pixels round the bend, 22.5 degrees apart
KINDS = {"legion": ((158, 22, 18), (240, 196, 44), (255, 236, 130), (196, 198, 204)),
         "praetorian": ((62, 18, 74), (226, 176, 52), (255, 230, 140), (232, 196, 84)),
         "centurion": ((214, 206, 188), (164, 24, 20), (206, 52, 40), (232, 196, 84))}


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c) + (255,)


def paint(field, sign, light, metal):
    im = Image.new("RGBA", (64, 64))
    p = im.load()
    for y in range(H):
        for x in range(W):
            k = 1 - 0.17 * abs(x - 17.5) / 17.5 + 0.05 * ((x * 7 + y * 3) % 5 - 2) / 2 - (0.05 if x % 6 == 0 else 0)
            p[x, y] = shade(field, k)

    def dot(x, y, c, k=1.0):                       # both halves, above and below alike
        for a in (x, W - 1 - x):
            for b in (y, H - 1 - y):
                if 2 <= a < W - 2 and 2 <= b < H - 2:
                    p[a, b] = shade(c, k)
    # wings: three feathers to each corner, bending outwards
    for n, (long, up) in enumerate(((13, 17), (12, 12), (10, 7))):
        for i in range(long * 3):
            s = i / (long * 3)
            x, y = 14.5 - long * math.sin(s * 1.45), 21 - up * s ** 1.15 - n * 0.2
            dot(int(round(x)), int(round(y)), sign, 1.05 - 0.2 * s)
            if s < 0.72:
                dot(int(round(x)), int(round(y)) + 1, sign, 0.82)
    # lightning from the boss up and down
    x = 17
    for y, dx in zip(range(17, 3, -1), (0, -1, -1, -1, 2, 1, -1, -1, -1, 2, 1, -1, -1, 0)):
        x += dx
        dot(x, y, light)
        dot(x - 1, y, sign, 0.9)
    for y in range(3, 7):                          # arrow heads
        for x in range(17 - (y - 2), 18):
            dot(x, y, light if x == 17 else sign)
    # iron or bronze rim
    for y in range(H):
        for x in range(W):
            e = min(x, y, W - 1 - x, H - 1 - y)
            if e < 2:
                p[x, y] = shade(sign if field[0] < 200 else metal, (1.12, 0.78)[e] - (0.18 if (x + y) % 6 == 0 else 0))
    # inner side: planks and a grip
    for y in range(H):
        for x in range(36, 54):
            p[x, y] = shade((112, 78, 46), 0.92 + 0.09 * ((x * 5 + y) % 4) / 3 - (0.22 if (x - 36) % 5 == 0 else 0) - (0.2 if y in (4, 5, 23, 24, 42, 43) else 0))
    # boss: plate and dome
    for y in range(12):
        for x in range(12):
            r = math.hypot(x - 5.5, y - 5.5)
            p[36 + x, 50 + y] = shade(metal, 1.12 - 0.09 * r - (0.25 if min(x, y, 11 - x, 11 - y) == 0 else 0))
    for y in range(4):
        for x in range(4):
            p[50 + x, 50 + y] = shade(metal, 0.75)
    return im


def model(kind):
    def uv(a, b, c, d):
        return [round(v / 4, 3) for v in (a, b, c, d)]    # 64 pixels are 16 units
    out, half = [], len(STRIPS) // 2
    start = [0.0]
    for w in STRIPS:
        start.append(start[-1] + w * 2)
    ends = {}
    for side in (1, -1):
        x, z = STRIPS[half] / 2, 3.0
        for k in range(1, half + 1):
            a = math.radians(22.5 * k)
            ends[side * k] = (side * x, z)
            x += STRIPS[half + k] * math.cos(a)
            z -= STRIPS[half + k] * math.sin(a)
    for i, w in enumerate(STRIPS):
        k = i - half
        px, pz = ends.get(k, (0, 3.0))
        x0, x1 = (-w / 2, w / 2) if k == 0 else (px, px + w) if k > 0 else (px - w, px)
        u0, u1 = start[i], start[i + 1]
        edge = uv(u0, 0, u1, 2)
        e = {"from": [round(x0, 3), -12, round(pz - 0.7, 3)], "to": [round(x1, 3), 12, round(pz, 3)],
             "faces": {"south": {"uv": uv(u0, 0, u1, 48), "texture": "#a"}, "north": {"uv": uv(37 + 3 * i, 0, 40 + 3 * i, 48), "texture": "#a"},
                       "up": {"uv": edge, "texture": "#a"}, "down": {"uv": edge, "texture": "#a"},
                       "east": {"uv": uv(34, 0, 36, 48), "texture": "#a"}, "west": {"uv": uv(0, 0, 2, 48), "texture": "#a"}}}
        if k:
            e["rotation"] = {"origin": [round(px, 3), 0, round(pz, 3)], "axis": "y", "angle": 22.5 * k}
        out.append(e)
    side = {"uv": uv(50, 50, 54, 54), "texture": "#a"}
    for r, z0, z1, a, b in ((2.6, 2.9, 3.5, 36, 48), (1.6, 3.5, 4.4, 38, 46), (0.9, 4.4, 5.0, 40, 44)):
        n = 50 + (a - 36)
        faces = {f: side for f in ("up", "down", "east", "west")}
        faces["south"] = {"uv": uv(a, n, b, n + b - a), "texture": "#a"}
        out.append({"from": [-r, -r, z0], "to": [r, r, z1], "faces": faces})
    out.append({"from": [-3, -0.6, 0.6], "to": [3, 0.6, 1.4], "faces": {f: {"uv": uv(37, 4, 43, 6), "texture": "#a"} for f in ("north", "south", "up", "down", "east", "west")}})
    return {"ambientocclusion": False, "textures": {"a": "rwshield:items/scutum_" + kind, "particle": "rwshield:items/scutum_" + kind}, "elements": out}


if __name__ == "__main__":
    gui = {"rotation": [15, -25, -5], "translation": [8, 8, 0], "scale": [.62, .62, .62]}
    first = lambda r, t: {"rotation": r, "translation": t, "scale": [1.15, 1.15, 1.15]}
    idle = {"thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [10.51, 6, -4]}, "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [10.51, 6, 12]},
            "firstperson_righthand": first([0, 180, 5], [-10, 2, -10]), "firstperson_lefthand": first([0, 180, 5], [10, 0, -10]),
            "gui": {"rotation": [15, -25, -5], "translation": [2, 3, 0], "scale": [.6, .6, .6]}, "fixed": {"rotation": [0, 180, 0], "translation": [-2, 4, -5], "scale": [.5, .5, .5]},
            "ground": {"translation": [4, 4, 2], "scale": [.25, .25, .25]}}
    block = dict(idle, thirdperson_righthand={"rotation": [45, 135, 0], "translation": [3.51, 11, -2]}, thirdperson_lefthand={"rotation": [45, 135, 0], "translation": [13.51, 3, 5]},
                 firstperson_righthand=first([0, 180, -5], [-15, 5, -11]), firstperson_lefthand=first([0, 180, -5], [5, 5, -11]))
    for d in ("models/item", "textures/items"):
        (ROOT / d).mkdir(parents=True, exist_ok=True)
    sheet = Image.new("RGBA", (3 * 400, 520), (90, 100, 110, 255))
    for i, (kind, colours) in enumerate(KINDS.items()):
        im = paint(*colours)
        im.save(ROOT / f"textures/items/scutum_{kind}.png")
        sheet.paste(im.crop((0, 0, W, H)).resize((W * 10, H * 10), 0), (i * 400 + 20, 20))
        base = model(kind)
        (ROOT / f"models/item/scutum_{kind}.json").write_text(json.dumps(dict(base, display=idle, overrides=[
            {"predicate": {"blocking": 1}, "model": f"rwshield:item/scutum_{kind}_blocking"}])), encoding="utf-8")
        (ROOT / f"models/item/scutum_{kind}_blocking.json").write_text(json.dumps(dict(base, display=block)), encoding="utf-8")
    if len(sys.argv) > 1:
        sheet.save(sys.argv[1])
