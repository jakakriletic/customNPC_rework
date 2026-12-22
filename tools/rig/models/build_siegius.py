"""Siegius Mysterious Man (sprite 463), Mace Rider (573) and Behemoth (579) as creature packs.

Fourth version (22. 12. 2026): all three redrawn from the original sprites.
    siegius_kit.py           painted boxes and extruded drawings, short colour ramps, render modes
    siegius_anim.py          animations by meaning (lean, staff direction, ...) baked to key frames, trails
    siegius_mage*.py         model and moves of the Mysterious Man (a plain Steve with a 64x64 skin)
    siegius_rider*.py        model and moves of the Mace Rider
    siegius_giant*.py        model and moves of the Behemoth (drawn at a man's size, enlarged twice)

    py -3 tools/rig/models/build_siegius.py [mysterious_man|mace_rider|behemoth]     packs + checks + pictures in downloads/
"""
import json
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "anim"))
import siegius_giant  # noqa: E402
import siegius_giant_moves  # noqa: E402
import siegius_mage  # noqa: E402
import siegius_mage_moves  # noqa: E402
import siegius_rider  # noqa: E402
import siegius_rider_moves  # noqa: E402
from render import Renderer  # noqa: E402
from rig import Clip, Model  # noqa: E402

FILES = ("model.geo.json", "texture.png", "animations.json", "creature.json", "script.js")


def need(ok, text):
    if not ok:
        raise SystemExit("NAPAKA: " + text)


def check_mage(model, clips):
    """The staff clears body, head and shield and never sinks into the ground; the crystal's path is
    baked as orb_tip, from which the magic ball starts."""
    hand = siegius_mage.HAND_R
    tip = (hand[0], siegius_mage.TIP, hand[2])
    # the part of the staff above and below the fist
    points = [(hand[0], y, hand[2]) for y in np.r_[np.arange(-2, 7, 1.5), np.arange(16, 34, 1.5)]]
    for name, data in clips.items():
        clip = Clip(name, data)
        worst = {}
        for t in np.linspace(0, clip.length, max(12, round(clip.length * 20)) + 1):
            mats = model.world_matrices(clip.sample(t))
            if name == "death":
                continue
            pts = np.array([model.point(mats, "staff", p) for p in points])
            for part in ("body", "head", "shield", "leg_r"):
                gap = float(model.clearance(mats, part, pts).min())
                if gap < worst.get(part, 99):
                    worst[part] = gap
                    if gap < .3:
                        print(f"    {name} t={t:.2f}: palica v {part} ({gap:.1f})")
            low = min(model.lowest_y(mats, b) for b in ("staff", "leg_r", "leg_l", "shield"))
            worst["tla"] = min(worst.get("tla", 99), low)
        print(f"  {name}: " + ", ".join(f"{k} {v:.1f}" for k, v in worst.items()))
        need(all(v > (-1.2 if k == "tla" else .3) for k, v in worst.items()), f"{name}: palica ali tla {worst}")
        data["bones"]["orb_tip"] = model.bake_marker(clip, "staff", tip)


def check_rider(model, clips):
    """The ball passes over helmet and horns while it whirls, the hooves stay on the ground."""
    for name in ("idle", "walk", "boar_charge"):
        clip = Clip(name, clips[name])
        ball, hoof = 99., 99.
        for t in np.linspace(0, clip.length, 25):
            for turn in range(0, 360, 45):
                pose = clip.sample(t)
                pose.setdefault("spin", {})["rotation"] = [0, turn, 0]
                mats = model.world_matrices(pose)
                at = model.point(mats, "mace", (siegius_rider.TOP[0], siegius_rider.TOP[1], siegius_rider.TOP[2] - siegius_rider.CHAIN))
                chain = [model.point(mats, "chain", (siegius_rider.TOP[0], siegius_rider.TOP[1], siegius_rider.TOP[2] - r))
                         for r in np.arange(1, siegius_rider.CHAIN, 1.5)]
                ball = min(ball, float(model.clearance(mats, "head", np.array([at])).min()) - 5,
                           float(model.clearance(mats, "head", np.array(chain)).min()) - 1)
            hoof = min(hoof, *(model.lowest_y(mats, f + "2") for f in siegius_rider.LEGS))
        print(f"  {name}: odmik krogle in verige od glave {ball:.1f}, kopita {hoof:.1f}")
        need(ball > 0 and hoof > -1, f"{name}: krogla {ball:.1f}, kopita {hoof:.1f}")


def check_giant(model, clips):
    """Soles on the ground, the log clear of the head while he stands and walks, nothing sunk in the ground."""
    for name, data in clips.items():
        clip = Clip(name, data)
        sole, head, low = [], 99., 99.
        for t in np.linspace(0, clip.length, max(12, round(clip.length * 20)) + 1):
            mats = model.world_matrices(clip.sample(t))
            feet = [model.lowest_y(mats, f"foot_{s}") for s in "lr"]
            sole.append(min(feet))
            low = min(low, *(model.lowest_y(mats, b) for b in ("held_log", "handL", "handR", "torso", "head")))
            grip, long = np.array(siegius_giant.BUTT) * 2, siegius_giant.LOG * 2
            axis = np.array([model.point(mats, "held_log", (grip[0], grip[1], grip[2] - r)) for r in range(0, long, 3)])
            head = min(head, float(model.clearance(mats, "head", axis).min()) - siegius_giant.THICK * 2)
        print(f"  {name}: podplati {min(sole):.1f}..{max(sole):.1f}, najnizja tocka {low:.1f}, hlod od glave {head:.1f}")
        if name != "death":
            need(-1.2 < min(sole) and max(sole) < 2.5, f"{name}: podplati {min(sole):.1f}..{max(sole):.1f}")
        need(low > -4, f"{name}: v tleh {low:.1f}")
        if name in ("idle", "walk"):
            need(head > -1.5, f"{name}: hlod v glavi {head:.1f}")


KINDS = {       # model, moves, check, name in the game, shadow, size of a pixel in the pictures
    "mysterious_man": (siegius_mage, siegius_mage_moves, check_mage, "Mysterious Man", .6, 12.5, 6.5),
    "mace_rider": (siegius_rider, siegius_rider_moves, check_rider, "Mace Rider", 1, 9.5, 5),
    "behemoth": (siegius_giant, siegius_giant_moves, check_giant, "Behemoth", 1.558, 6, 3.1),
}


def generate(key):
    look, moves, check, title, shadow = KINDS[key][:5]
    path = ROOT / "rig_src/examples/creatures" / key
    path.mkdir(exist_ok=True)
    geo, tex = path / "model.geo.json", path / "texture.png"
    kit = look.model()
    kit.save(geo, tex)
    kit = look.model()                          # again, now with the trails its animations draw
    clips = moves.clips(kit, Model(geo))
    kit.save(geo, tex, visible=(14, 10, 3) if key == "behemoth" else (9, 7, 2))
    if kit.skin is not None:
        Image.fromarray(kit.skin, "RGBA").save(path / "skin.png")
    model = Model(geo)
    check(model, clips)
    config = dict(name=title, idle="idle", walk="walk", hurt="hurt", death="death")
    data = dict(format_version="1.8.0", rig=dict(head="head", shadow=shadow), animations=clips)
    for name, obj in (("creature", config), ("animations", data)):
        (path / f"{name}.json").write_text(json.dumps(obj, separators=(",", ":")) + "\n", newline="\n")
    dest = ROOT / "dev/src/patch/resources/assets/customnpcs/rig/creatures" / key
    dest.mkdir(exist_ok=True)
    for name in FILES:
        (dest / name).write_bytes((path / name).read_bytes())
    pictures(key, model, tex, clips)


def pictures(key, model, tex, clips):
    """downloads/<key>.png: three views at rest, downloads/<key>-moves.png: the moves beat by beat."""
    r = Renderer(model, tex)
    large, small = KINDS[key][5:]

    def sheet(frames, size, ppu, cy, name, cols):
        out = Image.new("RGB", (size[0] * cols, size[1] * ((len(frames) + cols - 1) // cols)))
        for i, (clip, t, yaw, pitch) in enumerate(frames):
            pic = r.render(Clip(clip, clips[clip]).sample(t), yaw, pitch=pitch, size=size, px_per_unit=ppu,
                           center=(size[0] // 2, cy), background=(98, 112, 122))[0]
            out.paste(pic, (i % cols * size[0], i // cols * size[1]))
        out.save(ROOT / "downloads" / f"{name}.png")

    sheet([("idle", .31, y, -8) for y in (0, 38, 205)], (600, 680), large, 640, key, 3)
    beats = {
        "mysterious_man": (("cast_bolt", (.1, .2, .3, .367, .5)), ("staff_whirl", (.15, .27, .367, .48, .6)), ("walk", (0, .2, .4, .6, .8)),
                           ("death", (.3, .6, .8, 1.0, 1.6))),
        "mace_rider": (("chain_strike", (.12, .22, .3, .367, .5)), ("boar_charge", (.18, .4, .6, .86, 1.05)), ("walk", (0, .16, .32, .48, .64)),
                       ("death", (.2, .45, .7, .95, 1.6))),
        "behemoth": (("log_swing", (.24, .44, .5, .567, .95)), ("log_slam", (.36, .5, .6, .68, .8)), ("walk", (0, .24, .48, .72, .96)),
                     ("death", (.25, .45, .62, .8, 1.4)))}[key]
    sheet([(c, t, 50, -12) for c, ts in beats for t in ts], (400, 380), small, 320, key + "-moves", 5)


if __name__ == "__main__":
    keys = sys.argv[1:] or list(KINDS)
    with ProcessPoolExecutor(len(keys)) as pool:
        list(pool.map(generate, keys))
