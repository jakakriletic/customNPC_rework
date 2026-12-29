"""Build the slave ogre (Sužnji orjak): the player body in his broad proportions, split at elbows and knees, drawn with the
NPC's own skin (rig "skin": true), and a rough wooden club with iron bands and nails as gear.

    py -3 tools/rig/models/build_orjak.py [skin.png for the preview]

Writes the rig folder rig_src/examples/rigs/orjak (copy its rig files to customnpcs/rigs on the server and the clients), compiles
the clips of rig_src/orjak and makes the preview model there.
"""
import json
import subprocess
import sys
import tempfile
from pathlib import Path

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image  # noqa: E402
from geobuild import ROOT, box, build  # noqa: E402
from build_humanoid import ORDER, PARENT  # noqa: E402
from build_steve import cube, faces  # noqa: E402

OUT, SRC = ROOT / "rig_src/examples/rigs/orjak", ROOT / "rig_src/orjak"
# The proportions the clone always had: head 0.8; body 1.25 broad and deep; arms 1.25 thick, 1.1 long; legs 1.1 thick, 0.95 long.
HIP, NECK, X = 11.4, 23.4, -7.5
PIV = {"body": (0, 0, 0), "hips": (0, HIP, 0), "torso": (0, HIP, 0), "head": (0, NECK, 0),
       "armR": (-6.6, 21.4, 0), "lowerArmR": (X, 16.8, 0), "handR": (X, 10.9, 0), "weapon": (X, 10, 0),
       "armL": (6.6, 21.4, 0), "lowerArmL": (-X, 16.8, 0), "handL": (-X, 10.9, 0), "shield": (10, 14, 0),
       "legR": (-2.2, HIP, 0), "shinR": (-2.2, HIP / 2, 0), "legL": (2.2, HIP, 0), "shinL": (2.2, HIP / 2, 0)}


def limb(x0, wide, top, half, U, V, U2, V2, upper):
    y, rows = top - half * (1 if upper else 2), (0, 6) if upper else (6, 12)
    return [cube((x0, y, -wide / 2), (wide, half, wide), faces(u, v, 4, 12, 4, rows), grow) for u, v, grow in ((U, V, 0), (U2, V2, .28))]


def body_bones():
    parts = {"torso": [cube((-5, HIP, -2.5), (10, 12, 5), faces(16, 16, 8, 12, 4)), cube((-5, HIP, -2.5), (10, 12, 5), faces(16, 32, 8, 12, 4), .3)],
             "head": [cube((-3.2, NECK, -3.2), (6.4, 6.4, 6.4), faces(0, 0, 8, 8, 8)), cube((-3.2, NECK, -3.2), (6.4, 6.4, 6.4), faces(32, 0, 8, 8, 8), .4)]}
    for upper, arm, leg in ((True, "arm", "leg"), (False, "lowerArm", "shin")):
        parts[arm + "R"] = limb(-10, 5, NECK, 6.6, 40, 16, 40, 32, upper)
        parts[arm + "L"] = limb(5, 5, NECK, 6.6, 32, 48, 48, 48, upper)
        parts[leg + "R"] = limb(-4.4, 4.4, HIP, HIP / 2, 0, 16, 0, 32, upper)
        parts[leg + "L"] = limb(0, 4.4, HIP, HIP / 2, 16, 48, 0, 48, upper)
    out = []
    for name in ORDER:
        bone = {"name": name, "pivot": list(PIV[name])}
        if PARENT[name]:
            bone["parent"] = PARENT[name]
        if name in parts:
            bone["cubes"] = parts[name]
        out.append(bone)
    return out


def club():
    """Half a young oak: rags round the grip, thicker and thicker towards the end, two iron bands, nails all round."""
    y = 10
    ring = lambda r, z, long, mat: box((X - r, y - r, z), (2 * r, 2 * r, long), mat, 1.0)
    parts = [ring(1.0, -14, 19, "wood"), ring(1.3, -4, 7, "rag"), ring(1.4, 4.6, 1.6, "wood"),
             ring(1.7, -17, 5, "wood"), ring(2.4, -22, 6, "bark"), ring(3.0, -29, 8, "bark"), ring(2.3, -30.4, 1.6, "wood"),
             ring(2.8, -20.4, 1.4, "iron"), ring(3.4, -26.6, 1.6, "iron"),
             box((X + 1.2, y + 1.4, -18.6), (2, 2, 2.4), "bark", 1.0), box((X - 3.4, y - 2.4, -15.8), (1.8, 1.6, 2), "bark", 1.0)]
    for z in (-28.4, -24):
        for a, b in ((3, -.5), (-4.6, -.5)):
            parts += [box((X + a, y + b, z), (1.6, 1, 1), "nail", 1.0), box((X + b, y + a, z), (1, 1.6, 1), "nail", 1.0)]
    return parts


MATS = {"wood": ((104, 72, 44), 10, (84, 56, 34), .12, "grain"), "bark": ((78, 54, 34), 12, (58, 40, 26), .2, "grain"),
        "rag": ((150, 134, 104), 10, (116, 100, 76), .15, "strap"), "iron": ((66, 64, 64), 8, (104, 62, 40), .12, "plain"),
        "nail": ((134, 132, 130), 8, None, 0.0, "plain")}


def geometry(name, bones, w=64, h=64):
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {"identifier": "geometry." + name, "texture_width": w, "texture_height": h,
            "visible_bounds_width": 6, "visible_bounds_height": 5, "visible_bounds_offset": [0, 1, 0]}, "bones": bones}]}


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "orjak.geo.json").write_text(json.dumps(geometry("orjak", body_bones()), indent=1) + "\n", encoding="utf-8")
    with tempfile.TemporaryDirectory(dir=ROOT) as tmp:
        build("orjak_gear", [(n, PARENT[n], PIV[n], club() if n == "weapon" else []) for n in ORDER], MATS, atlas_width=64, visible=(6, 5, 1), output_dir=Path(tmp))
        gear = json.loads((Path(tmp) / "model.geo.json").read_text(encoding="utf-8"))
        image = Image.open(Path(tmp) / "texture.png").convert("RGBA")
    (OUT / "orjak_gear.geo.json").write_text(json.dumps(gear, indent=1) + "\n", encoding="utf-8")
    image.save(OUT / "orjak_gear.png")
    # preview: body and club in one mesh, skin on the left, club on the right
    skin = Image.open(sys.argv[1] if len(sys.argv) > 1 else ROOT / "rig_src/steve/preview_skin.png").convert("RGBA")
    bones = body_bones()
    for bone, own in zip(bones, gear["minecraft:geometry"][0]["bones"]):
        for c in own.get("cubes", []):
            for f in c["uv"].values():
                f["uv"] = [f["uv"][0] + 64, f["uv"][1]]
            bone.setdefault("cubes", []).append(c)
    w, h = 64 + image.width, max(64, image.height)
    (SRC / "preview.geo.json").write_text(json.dumps(geometry("orjak", bones, w, h)), encoding="utf-8")
    both = Image.new("RGBA", (w, h))
    both.paste(skin, (0, 0))
    both.paste(image, (64, 0))
    both.save(SRC / "preview.png")
    subprocess.run([sys.executable, str(ROOT / "tools/rig/anim/compile.py"), "orjak"], check=True)
    path = OUT / "orjak.animation.json"
    clips = json.loads(path.read_text(encoding="utf-8"))
    clips["rig"] = {"head": "head", "shadow": .8, "skin": True, "gear": True}
    path.write_text(json.dumps(clips, indent=1) + "\n", encoding="utf-8")
    # the club is looked up as a model of its own: an empty clip file keeps the log quiet
    (OUT / "orjak_gear.animation.json").write_text('{"format_version": "1.8.0", "animations": {}}\n', encoding="utf-8")
