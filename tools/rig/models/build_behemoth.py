"""Siegius Behemoth: a 3D port of gaul_giant's silhouette and five attack drawings.

Reference: Armor Games Siegius SWF, sprite 579 (Army_fla.gaul_giant_48).
He carries the log in one fist; the other hand joins it during the swing.
The log stays attached to the carrying fist throughout, with no prop swap.
See docs/meritve/2026-12-12-behemoth.md for the source and timing conversion.
"""
import argparse
import json
import math
from pathlib import Path

import numpy as np

import build_logbreaker as lb
from geobuild import ROOT, box, build, mirror_box
from compile import Library, compile_doc, load_yaml
from preview import Scene, render_sheet
from rig import Clip, RigConfig

PACK = ROOT / "rig_src/examples/creatures/behemoth"
BUNDLED = ROOT / "dev/src/patch/resources/assets/customnpcs/rig/creatures/behemoth"
IMPACT = 17 / 30  # 5 initial game ticks + three 4-tick drawings; damage on drawing 4.
# Final size: the owner found 5.75 blocks a little too big. Every length (model, offsets, reach,
# stride) is scaled after solving, so poses and grips stay exact. 5.75 * .82 = 4.7 blocks.
SIZE = .82
LOG_RADIUS = 15.6   # bark radius at the bands; the slammed log rests on it
SHOULDER = (-31, 88, 6)
LEFT_GRIP = [-1, 19.5, -8]


def trunk():
    # Eight real bevelled faces around the trunk's axis. Rotated narrow boards
    # form an octagon instead of the staircase cross section of overlapping boxes.
    def octagon(z, length, radius, mat, hollow=False):
        width = 2 * math.tan(math.pi / 8) * radius + .025
        thickness = 1 if hollow else radius * .32
        result = [box((-12 - width / 2, 19.5 + radius - thickness, z),
                      (width, thickness, length), mat, 1, tag="bark" if mat == "bark" else None,
                      rotation=(0, 0, angle), pivot=(-12, 19.5, z)) for angle in range(0, 360, 45)]
        if not hollow:
            for w, h in ((radius * 1.25, radius * 1.25), (radius * 1.65, radius), (radius, radius * 1.65)):
                result.append(box((-12 - w / 2, 19.5 - h / 2, z + .04),
                                  (w, h, length - .08), mat, 1, tag="bark"))
        return result
    parts = octagon(-78, 90, 14.5, "bark") + octagon(-77.9, 24, 15.6, "bark")
    for z, radius in ((-60, 16.7), (-8, 15.6)):
        parts += octagon(z, 11, radius, "log_band", True)
        parts += octagon(z + 3.5, 4, radius + .16, "blue", True)
    parts += [box((-15, 32, -36), (6, 12, 6), "bark", 1, tag="bark",
                  rotation=(-24, 0, 16), pivot=(-12, 33, -33)),
              box((1.5, 15, -16), (4, 6, 7), "bark", 1, tag="bark")]
    return parts


def geometry():
    arms = {
        "armR": [box((-31, 47, -9), (16, 20, 15), "skin", 1.5),
                 box((-33, 53, -10), (20, 12, 17), "skin", 1.5),
                 box((-38, 61, -14), (26, 13, 25), "leather", 1.5),
                 box((-35, 59, -14.08), (20, 18, 25.16), "leather", 1.5, tag="seam"),
                 box((-35, 74, -11), (20, 5, 19), "leather", 1.5),
                 box((-31.3, 48, -9.3), (16.6, 5, 15.6), "tattoo", 1.5)],
        "lowerArmR": [box((-32, 25, -10), (18, 25, 16), "skin", 1.5),
                      box((-32.5, 27, -10.5), (19, 13, 17), "bracer", 1.5, tag="bracer"),
                      box((-32.7, 40, -10.7), (19.4, 8, 17.4), "linen", 1.5, tag="laces")],
        "handR": [box((-31, 13, -9.5), (16, 13, 15), "skin", 1, tag="fist"),
                  box((-32, 17, -10.5), (3, 7, 8), "skin", 1)],
    }
    shin = [box((-15, 7, -7), (13, 16, 13), "leather", .75),
            box((-16, 0, -13), (15, 8, 19), "leather", 1),
            box((-14, 7, -11), (11, 6, 16), "leather", 1)]
    parts = {
        "body": [],
        "hips": [box((-14, 30, -9), (28, 13, 18), "leather", .5),
                 box((-19, 18, -12), (38, 19, 24), "blue", 1.5, tag="cloth"),
                 box((-8, 17, -13), (16, 21, 2), "leather", 1.5),
                 box((-5, 14, -13), (10, 6, 2), "leather", 1.5)],
        "torso": [box((-21, 38, -16), (42, 23, 29), "skin", 1.5),
                  box((-23, 54, -13), (46, 22, 27), "skin", 1.5),
                  box((-20, 66, -8), (40, 12, 23), "skin", 1.5),
                  box((-21.5, 38, -16.5), (43, 10, 30), "linen", 1.5, tag="laces"),
                  box((-23.5, 54, -13.5), (47, 5, 28), "tattoo", 1.5),
                  box((-3, 46, -16.8), (6, 30, 2), "leather", 1.5,
                      rotation=(0, 0, -34), pivot=(0, 60, -16)),
                  box((-9, 52, -18), (18, 18, 4), "mask", 1.5, tag="steel"),
                  box((-6, 49, -18.08), (12, 24, 4.16), "mask", 1.5, tag="steel"),
                  box((-5, 54, -20.5), (10, 14, 2), "mask", 2, tag="boss")],
        "head": [box((-13, 71, -26), (26, 17, 21), "leather", 2, tag="cap"),
                 box((-11, 86, -24), (22, 5, 17), "leather", 2, tag="cap"),
                 box((-8, 90, -22), (16, 2, 13), "leather", 2),
                 box((-13.5, 81, -26.5), (27, 5, 22), "linen", 2, tag="laces"),
                 box((-15, 69, -23), (5, 13, 15), "leather", 2, tag="seam"),
                 box((10, 69, -23), (5, 13, 15), "leather", 2, tag="seam"),
                 box((-12, 63, -28), (24, 10, 18), "beard", 2, tag="beard"),
                 box((-16, 68, -24), (32, 9, 14), "beard", 2, tag="beard"),
                 box((-8, 59, -26), (16, 6, 13), "beard", 2, tag="beard"),
                 box((-10, 70, -30), (20, 12, 4), "mask", 3, tag="grille"),
                 box((-8, 66, -30), (16, 4, 4), "mask", 3, tag="lower_mask")],
        "jaw": [],
        "legR": [box((-16, 20, -8), (15, 18, 16), "leather", .5)],
        "legL": [box((1, 20, -8), (15, 18, 16), "leather", .5)],
        "shinR": shin, "shinL": [mirror_box(p) for p in shin],
        **arms,
        "armL": [mirror_box(p) for p in arms["armR"]],
        "lowerArmL": [mirror_box(p) for p in arms["lowerArmR"]],
        "handL": [mirror_box(p) for p in arms["handR"]],
    }
    # Small irregular tufts make the beard read around the mask, not as a square bib.
    for x, y, angle in ((-15, 64, -20), (-10, 60, -12), (-3, 57, 8), (6, 60, 12), (12, 64, 20)):
        parts["head"].append(box((x, y, -26), (5, 7, 9), "beard", 2, tag="beard",
                                  rotation=(0, 0, angle), pivot=(x + 2.5, y + 7, -22)))
    bones = [(name, parent, pivot, parts.get(name, [])) for name, parent, pivot, _ in lb.BONES]
    # Invisible shoulder locator used only by the pose solver. There is one visible log.
    log_parts = trunk()
    log_decals = {}
    for i, part in enumerate(log_parts):
        if part.get("tag") == "bark":
            part["tag"] = f"log_piece_{i}"
            log_decals[part["tag"]] = cut_face(part, i)
    bones += [("log", "torso", SHOULDER, [], lb.SHOULDER_TILT),
              ("held_log", "handR", lb.FIST_R, log_parts)]
    palette = {"skin": (214, 156, 126), "leather": (61, 55, 44), "linen": (157, 145, 117),
               "blue": (5, 98, 137), "tattoo": (124, 145, 250), "bracer": (76, 91, 103),
               "beard": (65, 40, 32), "mask": (57, 59, 59), "bark": (43, 35, 43),
               "wood": (101, 82, 98), "log_band": (92, 75, 93)}
    materials = {name: (rgb, 1, None, 0, "plain") for name, rgb in palette.items()}
    return build("behemoth", bones, materials,
                 {"bark": bark, "rings": endgrain, "grille": mask,
                  "laces": laces, "seam": seam, "fist": lb.knuckles,
                  "cap": leather, "bracer": metal, "steel": metal,
                  "boss": boss, "lower_mask": metal, "beard": beard, "cloth": cloth,
                  **log_decals},
                 atlas_width=1024, seed=579, visible=(13, 10, 4), output_dir=PACK)


def leather(img, face):
    if face == "down":
        return
    h, w = img.shape[:2]
    img[:, :max(1, w // 7)] *= 1.18
    img[:, -max(1, w // 8):] *= .76
    if face in ("north", "south"):
        img[-2:] *= .65


def cut_face(part, index=0):
    """Project one continuous end-grain pattern across all the octagon's pieces.
    Independent mini-rings on each bevel would look like noise at the cut end."""
    def paint(img, face):
        if face not in ("north", "south"):
            bark(img, face, index)
            return
        h, w = img.shape[:2]
        v, u = np.indices((h, w))
        x = part["origin"][0] + (u + .5) / w * part["size"][0] + 12
        y = part["origin"][1] + (1 - (v + .5) / h) * part["size"][1] - 19.5
        if face == "south":
            x = part["origin"][0] + (1 - (u + .5) / w) * part["size"][0] + 12
        angle = math.radians(part.get("rotation", [0, 0, 0])[2])
        xx, yy = x * math.cos(angle) - y * math.sin(angle), x * math.sin(angle) + y * math.cos(angle)
        radius = np.hypot(xx, yy)
        img[:] = (101, 82, 98)
        img[np.abs((radius + .5) % 4.5 - 2.25) < .35] *= .66
        img[radius < 1.4] *= .68
        img[(np.abs(xx - yy * .18) < .28) & (yy > 1)] *= .6
    return paint


def metal(img, face):
    if face == "down":
        return
    h, w = img.shape[:2]
    img[:, :max(1, w // 8)] *= .6
    img[:, w * 2 // 3:w * 5 // 6] *= 1.34
    img[0:2] *= 1.25
    img[-2:] *= .65


def boss(img, face):
    metal(img, face)
    if face != "north":
        return
    h, w = img.shape[:2]
    yy, xx = np.indices((h, w))
    r = ((xx - w * .5) / (w * .46)) ** 2 + ((yy - h * .5) / (h * .46)) ** 2
    img[r > 1] *= .5
    img[(xx > w * .58) & (xx < w * .78) & (yy < h * .45) & (r < .65)] *= 1.35


def mask(img, face):
    metal(img, face)
    if face != "north":
        return
    h, w = img.shape[:2]
    yy, xx = np.indices((h, w))
    # Three broad, round-ended black slots, not a grid of tiny iron bars.
    for row in (.23, .53, .83):
        slot = (abs(yy - h * row) < max(1.5, h * .055)) & (xx > w * .08) & (xx < w * .95)
        img[slot] = (9, 10, 11)
    glint = ((xx - w * .7) ** 2 + (yy - h * .23) ** 2) < max(2, w * .045) ** 2
    img[glint] = (251, 250, 239)


def beard(img, face):
    if face in ("up", "down"):
        return
    h, w = img.shape[:2]
    for u in range(2, w, 5):
        for v in range(h):
            x = min(w - 1, max(0, u + int(math.sin(v * .22 + u) * 1.3)))
            img[v, x] *= .76
            if x + 1 < w:
                img[v, x + 1] *= 1.12


def cloth(img, face):
    if face not in ("up", "down"):
        h, w = img.shape[:2]
        for u in range(0, w, max(6, w // 5)):
            img[:, u:u + 2] *= .77
        img[-2:] *= .65


def bark(img, face, index=0):
    if face in ("north", "south"):
        img[:] = (101, 82, 98)
        endgrain(img, face)
        return
    h, w = img.shape[:2]
    # The source bark: long purple-black furrows running ALONG the trunk (rows = trunk
    # length on these faces), lighter ridges between them, and thin glowing blue veins.
    long_axis = 0 if h >= w else 1
    if long_axis == 1:
        img = img.transpose(1, 0, 2)
        h, w = w, h
    rng = np.random.default_rng(579 + index)
    v = np.arange(h)[:, None]
    for k, u0 in enumerate(np.linspace(w * .18, w * .82, max(1, w // 5))):
        wobble = np.sin(v * (.05 + .02 * k) + index * 1.7 + k) * 1.1
        u = np.clip((u0 + wobble).astype(int)[:, 0], 0, w - 1)
        broken = (np.arange(h) + 13 * k + 7 * index) % 47 < 41
        img[np.arange(h)[broken], u[broken]] = (22, 17, 24)
        ridge = np.clip(u + 1, 0, w - 1)
        img[np.arange(h)[broken], ridge[broken]] *= 1.22
    if index % 3 == 1 and w >= 4:
        centre = w * (.35 + .3 * rng.random())
        u = np.clip((centre + np.sin(v[:, 0] * .11 + index) * w * .22).astype(int), 0, w - 1)
        span = (v[:, 0] > h * .12) & (v[:, 0] < h * .78)
        rows = np.arange(h)[span]
        img[rows, u[span]] = (96, 170, 255)
        for d in (-1, 1):
            side = np.clip(u[span] + d, 0, w - 1)
            img[rows, side] = img[rows, side] * .45 + np.array((60, 120, 220)) * .55
    img[:, :1] *= .7
    img[:, -1:] *= .7
    img[0:1] *= .6
    img[-1:] *= .6


def endgrain(img, face):
    if face in ("north", "south"):
        h, w = img.shape[:2]
        yy, xx = np.indices((h, w))
        r = np.sqrt(((xx - w * .48) / w) ** 2 + ((yy - h * .48) / h) ** 2)
        img[(r * 55).astype(int) % 9 == 0] *= .62
        img[r > .43] *= .7
        img[(abs(xx - w * .38 - yy * .17) < 1) & (yy < h * .6)] *= .55


def laces(img, face):
    if face in ("up", "down"):
        return
    h, w = img.shape[:2]
    for u in range(w):
        for v in (int(u * (h - 1) / max(1, w - 1)), int((w - 1 - u) * (h - 1) / max(1, w - 1))):
            img[v, u] *= .35


def seam(img, face):
    if face not in ("north", "east", "west"):
        return
    h, w = img.shape[:2]
    for v in range(h):
        u = min(w - 1, int(w * .65 + math.sin(v / max(1, h - 1) * math.pi) * w * .1))
        img[v, u] *= .38
        if v % 7 in (1, 2):
            img[v, max(0, u - 3):min(w, u + 4)] *= .4


def animations(rig, drop=0.0):
    lib = Library(rig)
    for name in lb.CARRIED + ("death_kneel", "death_fall"):
        lib.poses[name].pop("solve", None)
        lib.poses[name]["log.hand"] = 1
    miss = max(lb.reach(lib, "stand", lb.RIGHT_ARM, [
        ("held_log", [lb.HAND_X, lb.HAND_Y, 4], "log", [SHOULDER[0], SHOULDER[1], -32]),
        ("held_log", [lb.HAND_X, lb.HAND_Y, -70], "log", [SHOULDER[0], SHOULDER[1], 42])]))
    carry = {c: lib.poses["stand"][c] for c in lb.RIGHT_ARM}
    print(f"Shoulder fit: {miss / 16:.3f} blocks")
    for name in lb.CARRIED + ("death_kneel", "death_fall"):
        lib.poses[name].update(carry)
    # Frame 2 raises the forearm; frame 3 drives the log across the front;
    # frame 4 holds the impact; frame 5 pulls the log upright for recovery.
    # Drawing 3 of the source is the overhead arc, drawing 4 the log lying flat on the ground
    # in front of a deeply bent giant, drawing 5 the log pulled upright in front of him.
    targets = {
        "bh_raise": ([-17, 96, -22], [-17, 111, 50], -8),
        "bh_swing": ([-17, 78, -46], [-17, 118, -106], 20),
        "bh_hit": ([-15, 14 - drop, -44], [-15, 14 - drop, -118], 70),
        "bh_recover": ([-17, 40, -44], [-17, 112, -64], 20),
    }
    crouch = {"bh_hit": {"leg_r.raise": 40, "leg_l.raise": 40, "knee_r.bend": 64, "knee_l.bend": 64,
                         "leg_r.out": 14, "leg_l.out": 14, "head.nod": -40},
              "bh_recover": {"leg_r.raise": 16, "leg_l.raise": 16, "knee_r.bend": 26, "knee_l.bend": 26,
                             "head.nod": -20}}
    # Fix the arm's roll about the log axis as well as its two endpoints.
    # An unconstrained endpoint fit has many solutions, some of which twist the
    # supporting wrist away from the bark between the attack drawings.
    seeds = {
        "bh_raise": (61.8, 45.5, 39.8, 84.5, 7, -52.5),
        "bh_hit": (-2.75, 11.83, -20.16, 125.47, -64.25, -118.45),
        "bh_recover": (25, 54.5, -4.4, 85.2, -12.6, -56.2),
    }
    previous = None
    seeds["bh_swing"] = seeds["bh_raise"]   # same wrist roll as its neighbour: the grip stays reachable
    for name, (near, far, bend) in targets.items():
        lib.poses[name] = dict({"base": "stand", "torso.bend": bend, "head.nod": -bend}, **carry)
        lib.poses[name].update(crouch.get(name, {}))
        goals = [("held_log", [lb.HAND_X, lb.HAND_Y, 4], "body", near),
                 ("held_log", [lb.HAND_X, lb.HAND_Y, -70], "body", far)]
        errors = lb.reach(lib, name, lb.RIGHT_ARM, goals, start=dict(zip(lb.RIGHT_ARM, seeds[name])))
        print(f"{name}: log endpoint fit {max(errors) / 16:.3f} blocks")
        if max(errors) > 10:
            raise ValueError(f"unreachable log pose {name}: {errors}")
        grip_miss = max(lb.reach(lib, name, lb.LEFT_ARM,
                        [("handL", lb.FIST_L, "held_log", LEFT_GRIP)]))
        if grip_miss > 4 and previous:
            # Start from the previous drawing's grip: the default search can settle in a
            # far-off local minimum when the log points steeply upward.
            grip_miss = max(lb.reach(lib, name, lb.LEFT_ARM,
                            [("handL", lb.FIST_L, "held_log", LEFT_GRIP)], start=previous))
        previous = {c: lib.poses[name][c] for c in lb.LEFT_ARM}
        print(f"{name}: other fist fit {grip_miss / 16:.3f} blocks")
        if grip_miss > 4:
            raise ValueError(f"other hand cannot reach the log: {name}")
    docs = [load_yaml(rig.dir / f"{name}.anim.yaml") for name in ("idle", "walk", "hurt", "death")]
    # Siegius plays one of its "die" cries (S_Die1-9) as a unit falls.
    docs[3]["events"].insert(0, {"t": 0, "type": "sound", "sound": "behemoth.die", "volume": 1.4})
    docs.append({"name": "log_swing", "length": 1.05, "beats": [
        {"t": 0, "pose": "stand", "hold": 5 / 30},
        {"t": 9 / 30, "pose": "bh_raise", "ease": "out"},
        {"t": 11 / 30, "pose": "bh_swing", "ease": "in"},
        {"t": 13 / 30, "pose": "bh_hit", "ease": "strike", "hold": 4 / 30},
        {"t": 21 / 30, "pose": "bh_recover", "ease": "out"},
        {"t": 1.05, "pose": "stand", "ease": "smooth"}],
        "events": [
            {"t": IMPACT, "type": "hit", "id": "log_swing", "shape": "arc", "arc": 125,
             "radius": 6.2, "above": 3.8, "damage": 1, "knockback": 1.1, "lift": .18},
            # Siegius plays the giant's "whop" (S_Whop1-3) when the blow lands.
            {"t": IMPACT, "type": "sound", "sound": "behemoth.whop", "volume": 1.6},
            {"t": IMPACT, "type": "camera_shake", "forward": 3.5, "strength": 2,
             "radius": 16, "duration": .4}]})
    clips = {}
    for doc in docs:
        clips[doc["name"]], warnings = compile_doc(doc, lib)
        for warning in warnings:
            print(f"{doc['name']}: {warning}")
    bake_grip(clips["log_swing"], lib)
    return clips, impact_heights(rig, lib, clips["log_swing"])


def impact_heights(rig, lib, data):
    """World height (px, after grounding) of the bottom of the log at both ends on impact."""
    mats = lib.model.world_matrices(Clip("log_swing", data).sample(IMPACT))
    near = lib.model.point(mats, "held_log", [lb.HAND_X, lb.HAND_Y, 4])
    far = lib.model.point(mats, "held_log", rig.tips["club"]["at"])
    return near[1] - LOG_RADIUS, far[1] - LOG_RADIUS, -far[2] / 16


def bake_grip(data, lib):
    """Keep the supporting fist on the log between drawings, too (Euler interpolation
    alone can pull the hands apart by over a block during the fast swing)."""
    clip = Clip("log_swing", data)
    bones = {b for c in lb.LEFT_ARM for b, _, _, _ in lib.rig.controls[c]}
    initial = None
    worst = 0
    for frame in range(25):
        t = round(.3 + frame / 60, 4)
        pose = clip.sample(t)
        raw = {f"{b}.{ch}.{'xyz'[axis]}": value
               for b, channels in pose.items() for ch, values in channels.items()
               for axis, value in enumerate(values) if not (b in bones and ch == "rotation")}
        if initial is None:
            initial = {c: pose.get(b, {}).get(ch, [0, 0, 0])[a] / sign
                       for c in lb.LEFT_ARM for b, ch, a, sign in lib.rig.controls[c]}
        lib.poses["bh_grip"] = dict(raw, **initial)
        miss = max(lb.reach(lib, "bh_grip", lb.LEFT_ARM,
                   [("handL", lb.FIST_L, "held_log", LEFT_GRIP)], start=initial))
        if miss > 2:
            # The warm start can stall on the steep part of the swing: search afresh too.
            kept = dict(lib.poses["bh_grip"])
            lib.poses["bh_grip"] = dict(raw)
            fresh = max(lb.reach(lib, "bh_grip", lb.LEFT_ARM, [("handL", lb.FIST_L, "held_log", LEFT_GRIP)]))
            if fresh < miss:
                miss = fresh
            else:
                lib.poses["bh_grip"] = kept
        worst = max(worst, miss / 16)
        initial = {c: lib.poses["bh_grip"][c] for c in lb.LEFT_ARM}
        rotations = {b: [0, 0, 0] for b in bones}
        for c, value in initial.items():
            for b, _, a, sign in lib.rig.controls[c]:
                rotations[b][a] = round(sign * value, 3)
        for b, vector in rotations.items():
            track = data["bones"].setdefault(b, {}).setdefault("rotation", {})
            track[str(t)] = {"vector": vector}
    if worst > .2:
        raise ValueError(f"supporting hand leaves the log: {worst:.3f} blocks")
    print(f"Supporting hand, 60 Hz grip keys: worst fit {worst:.3f} blocks")


def shrink(clips, geo_path, k):
    """Scale the finished giant uniformly: geometry, bone offsets and every distance in blocks."""
    geo = json.loads(Path(geo_path).read_text(encoding="utf-8"))
    desc = geo["minecraft:geometry"][0]
    for bone in desc["bones"]:
        bone["pivot"] = [round(v * k, 4) for v in bone["pivot"]]
        for cube in bone.get("cubes", []):
            for key in ("origin", "size", "pivot"):
                if key in cube:
                    cube[key] = [round(v * k, 4) for v in cube[key]]
    d = desc["description"]
    for key in ("visible_bounds_width", "visible_bounds_height"):
        d[key] = round(d[key] * k, 3)
    d["visible_bounds_offset"] = [round(v * k, 3) for v in d["visible_bounds_offset"]]
    Path(geo_path).write_text(json.dumps(geo, separators=(",", ":")) + "\n", encoding="utf-8")
    lengths = ("radius", "above", "forward", "side")   # lift and knockback are speeds
    for clip in clips.values():
        if "stride" in clip:
            clip["stride"] = round(clip["stride"] * k, 4)
        for channels in clip.get("bones", {}).values():
            for key in channels.get("position", {}).values():
                key["vector"] = [round(v * k, 4) for v in key["vector"]]
        for event in clip.get("events", []):
            if event["type"] in ("hit", "dust", "camera_shake"):
                for name in lengths:
                    if name in event and not (event["type"] == "camera_shake" and name == "radius"):
                        event[name] = round(event[name] * k, 3)
    return clips


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--preview", type=Path)
    args = parser.parse_args()
    rig = RigConfig("troll")
    rig.geo, rig.texture = geometry()
    rig.controls["log.hand"] = [("held_log", "scale", 3, 1.0)]
    rig.tips["club"] = {"bone": "held_log", "at": lb.LOG_TIP}
    rig.trace = ["club", "hand_r"]
    # The giant's crouch lowers the body after the arm is solved; aim the log again until it
    # rests on the ground (bottom of the bark within 2 px of the floor at both ends).
    drop = 0.0
    for attempt in range(4):
        clips, (near, far, reach) = animations(rig, drop)
        print(f"Impact: log bottom near {near / 16:.3f}, far {far / 16:.3f} blocks; reaches {reach:.2f} blocks")
        low = min(near, far)
        if abs(low) <= 2.0 and max(near, far) <= 4.0:
            break
        drop += low
    else:
        raise ValueError(f"log does not rest on the ground: {near:.1f} / {far:.1f} px")
    for event in clips["log_swing"]["events"]:
        if event["type"] == "hit":
            event["radius"] = round(reach + .6, 2)
    clips = shrink(clips, rig.geo, SIZE)
    payload = {"format_version": "1.8.0", "rig": {"head": "head", "shadow": round(1.9 * SIZE, 3)}, "animations": clips}
    (PACK / "animations.json").write_text(json.dumps(payload, separators=(",", ":")) + "\n", encoding="utf-8")
    BUNDLED.mkdir(parents=True, exist_ok=True)
    for name in lb.PACK_FILES:
        (BUNDLED / name).write_bytes((PACK / name).read_bytes())
    if args.preview:
        clip = Clip("log_swing", clips["log_swing"])
        frames = [(label, clip.sample(t)) for label, t in
                  (("Carry", 0), ("Raise", .3), ("Swing", 11 / 30), ("Hit", IMPACT), ("Recover", .7), ("Carry", 1.05))]
        args.preview.parent.mkdir(parents=True, exist_ok=True)
        rig.preview["side"] = .45
        rig.preview["three_quarter"] = .45
        render_sheet(Scene(rig), frames, "Siegius Behemoth", ("front", "three_quarter", "side"),
                     cell=(400, 440), ppu=2.7).save(args.preview)
        portrait, _, _, _ = Scene(rig).renderer.render(clip.sample(0), yaw=35, pitch=6,
                            size=(900, 900), px_per_unit=6, center=(470, 790))
        portrait.save(args.preview.with_name(args.preview.stem + "-model.png"))


if __name__ == "__main__":
    main()
