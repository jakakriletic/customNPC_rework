"""Mysterious Man: animations after sprite 463 (idle 1, wind-up 2, whirl 3-4, staff upright 5, death 6-10)."""
import math

import numpy as np

from siegius_anim import Baker, curve, direction, pose_rot, ribbon, turn_to
from siegius_kit import rgb
from siegius_mage import HAND_R, TIP

RELEASE = 11 / 30
SIN = lambda t, period, phase=0: math.sin(2 * math.pi * (t / period + phase))

STAND = dict(lean=7, twist=-6, roll=0, up=0, slide=0, head=(4, 5, 0), arm_r=(38, 12), arm_l=(42, 21),
             staff=(.10, .89, .42), shield=(2, 22, 0), legs=(-9, 10), spread=3, cape=(9, 5, 4), tab=0, spin=0)


def stance(b, pose, **change):
    """Whole-body pose from its meaning (degrees; staff = direction right/up/forward)."""
    q = dict(STAND, **change)
    pose["root"] = {"rotation": [0, -q["spin"], 0], "position": [0, q["up"], -q["slide"]]}
    r, l = q["legs"]
    pose["leg_r"] = {"rotation": [-r, 0, q["spread"]], "position": [0, 0, 0]}
    pose["leg_l"] = {"rotation": [-l, 0, -q["spread"]], "position": [0, 0, 0]}
    if not q.get("free"):       # the lower foot always stands on the ground
        mats = b.model.world_matrices(pose)
        pose["root"]["position"][1] = max(0, q["up"]) - min(b.model.lowest_y(mats, n) for n in ("leg_r", "leg_l"))
    pose["body"] = {"rotation": [q["lean"], -q["twist"], q["roll"]], "position": [0, 0, 0]}
    turned = pose_rot(yaw=q["spin"])
    pitch, yaw, roll = q["head"]
    b.aim(pose, "head", turned @ pose_rot(pitch, yaw, roll))
    pose["arm_l"] = {"rotation": [-q["arm_l"][0], 0, -q["arm_l"][1]]}
    for lift in range(20):      # the foot of the staff touches the ground, never sinks into it
        pose["arm_r"] = {"rotation": [-q["arm_r"][0] - 1.5 * lift, 0, q["arm_r"][1]]}
        b.aim(pose, "wrist", turned @ turn_to(direction(*q["staff"])))
        if q.get("free") or b.model.lowest_y(b.model.world_matrices(pose), "staff") > -.15:
            break
    pose["staff"] = {"position": [0, q.get("push", 0), 0]}      # thrust forward through the fist
    b.aim(pose, "wrist_l", turned @ pose_rot(*q["shield"]))
    c = q["cape"]
    side = q.get("sway", 0)
    pose["cape"] = {"rotation": [c[0] - q["lean"] * .7, 0, side * .5]}
    pose["cape2"] = {"rotation": [c[1], 0, side]}
    pose["cape3"] = {"rotation": [c[2], 0, side]}
    pose["tabard"] = {"rotation": [-q["tab"] - q["lean"], 0, 0]}
    pose["beard"] = {"rotation": [q.get("beard", 0), 0, side * .3]}
    g = q.get("glow", 1)
    pose["halo"] = {"scale": [g, g, g]}
    return pose


def idle(t, pose, b):
    T = 4.0
    br = SIN(t, T)
    stance(b, pose, lean=7 + br * 1.2, up=.12 * SIN(t, T, .1) - .12, head=(4 - br * 1.5, 5 + 3 * SIN(t, T, .3), 0),
           arm_r=(38 + 1.5 * br, 12), arm_l=(42 + 2 * SIN(t, T, .1), 21),
           staff=(.10 + .02 * br, .89, .42 + .03 * SIN(t, T, .2)), shield=(2 + br, 22, 1.2 * SIN(t, T, .4)),
           cape=(9 + 2.5 * SIN(t, T, .15), 6 + 3.5 * SIN(t, T, .02), 5 + 5 * SIN(t, T, -.12)),
           sway=1.6 * SIN(t, T, .35), tab=2 + 2 * SIN(t, T, .2), beard=1.5 * SIN(t, T, .1),
           glow=1 + .13 * SIN(t, T / 2))


def walk(t, pose, b):
    T = 1.0
    s, d = SIN(t, T), SIN(t, T / 2)
    stance(b, pose, lean=11 + d, up=.45 * SIN(t, T / 2, .2) - .45, twist=-6 + 5 * s, head=(6, 3, 0), legs=(30 * s, -30 * s),
           arm_r=(42 - 9 * s, 16), arm_l=(44 + 3 * s, 21), staff=(-.03, .9, .36 - .13 * s), shield=(3 + 1.5 * d, 20, 2 * s),
           cape=(24 + 3 * d, 11 + 5 * SIN(t, T / 2, -.15), 9 + 8 * SIN(t, T / 2, -.3)), sway=3 * SIN(t, T, -.1),
           tab=16 + 10 * abs(s), beard=4 + 3 * d, glow=1 + .1 * SIN(t, T / 2))


CAST = dict(
    push=curve((0, 0), (.24, 0), (RELEASE, 6), (.52, 6), (.8, 0), (1.1, 0)),
    lean=curve((0, 7), (.17, -9), (.27, -5), (RELEASE, 19), (.52, 17), (.75, 9), (1.1, 7)),
    twist=curve((0, -6), (.17, -46), (.26, -40), (RELEASE, 26), (.52, 24), (.78, 4), (1.1, -6)),
    slide=curve((0, 0), (.17, -1.6), (RELEASE, 2.6), (.55, 2.4), (1.1, 0)),
    up=curve((0, 0), (.17, -.4), (RELEASE, -1.1), (.55, -1), (1.1, 0)),
    legs=curve((0, (-9, 10)), (.17, (-24, 17)), (RELEASE, (-30, 24)), (.55, (-28, 23)), (1.1, (-9, 10))),
    arm_r=curve((0, (38, 12)), (.17, (118, 34)), (.25, (135, 30)), (RELEASE, (84, 14)), (.5, (78, 15)), (.75, (50, 6)), (1.1, (38, 12))),
    staff=curve((0, (.10, .89, .42)), (.16, (.30, .78, -.55)), (.24, (.30, .72, -.62)), (.31, (.16, .95, .25)),
                (RELEASE, (-.20, .50, .84)), (.48, (-.24, .42, .87)), (.75, (.1, .8, .6)), (1.1, (.10, .89, .42))),
    arm_l=curve((0, (42, 21)), (.17, (74, -10)), (RELEASE, (30, 30)), (.52, (28, 30)), (1.1, (42, 21))),
    shield=curve((0, (2, 22, 0)), (.17, (-6, 6, -4)), (RELEASE, (4, 58, 6)), (.52, (4, 56, 6)), (1.1, (2, 22, 0))),
    head=curve((0, (4, 5, 0)), (.17, (-2, 8, 0)), (RELEASE, (8, 0, 0)), (.55, (6, 0, 0)), (1.1, (4, 5, 0))),
    cape=curve((0, (9, 5, 4)), (.17, (4, -2, -4)), (RELEASE, (40, 20, 12)), (.5, (48, 24, 22)), (.8, (16, 4, 0)), (1.1, (9, 5, 4))),
    sway=curve((0, 0), (.17, 8), (.42, -9), (.7, 3), (1.1, 0)),
    tab=curve((0, 2), (.17, 4), (RELEASE, 26), (.6, 14), (1.1, 2)),
    beard=curve((0, 0), (.17, -6), (RELEASE, 8), (.55, 12), (1.1, 0)),
    glow=curve((0, 1), (.2, 1.5), (.33, 1.9), (RELEASE, 2.2), (.47, .55), (.8, .8), (1.1, 1)),
)
# three balls in a row: after the first release the staff is drawn back and thrust out again, twice
AGAIN = curve((0, 0), (.42, .42), (.62, .27), (.77, .42), (.97, .27), (1.12, .42), (1.80, 1.1))
VOLLEY_AT = (RELEASE, .62 + .15 * (RELEASE - .27) / .15, .97 + .15 * (RELEASE - .27) / .15)
WHIRL = dict(
    spin=curve((0, 0), (.16, -24), (.24, 0), (RELEASE, 170), (.52, 344), (.62, 366), (.74, 360), (1.1, 360)),
    lean=curve((0, 7), (.16, 2), (RELEASE, 17), (.55, 15), (.8, 5), (1.1, 7)),
    twist=curve((0, -6), (.16, -34), (.3, 10), (.55, 26), (.8, 4), (1.1, -6)),
    up=curve((0, 0), (.16, -1.2), (RELEASE, -.6), (.6, -1.2), (1.1, 0)),
    legs=curve((0, (-9, 10)), (.16, (-16, 16)), (RELEASE, (14, -12)), (.6, (-18, 18)), (1.1, (-9, 10))),
    arm_r=curve((0, (38, 12)), (.16, (40, 62)), (.3, (66, 58)), (.52, (74, 44)), (.8, (52, 8)), (1.1, (38, 12))),
    staff=curve((0, (.10, .89, .42)), (.16, (.86, .34, -.36)), (.28, (.95, .10, .26)), (.52, (.86, .10, .50)),
                (.66, (.40, .70, .60)), (.8, (.06, .97, .26)), (1.1, (.10, .89, .42))),
    arm_l=curve((0, (42, 21)), (.16, (66, -8)), (.32, (34, 52)), (.55, (30, 48)), (.85, (50, 6)), (1.1, (42, 21))),
    shield=curve((0, (2, 22, 0)), (.16, (0, -8, 0)), (.32, (0, 74, 8)), (.55, (0, 66, 8)), (.85, (2, 20, 0)), (1.1, (2, 22, 0))),
    head=curve((0, (4, 5, 0)), (.16, (2, 20, 0)), (.3, (8, 16, 0)), (.55, (8, 0, 0)), (1.1, (4, 5, 0))),
    cape=curve((0, (9, 5, 4)), (.16, (10, 6, 2)), (.32, (46, 20, 12)), (.5, (58, 22, 16)), (.72, (30, 8, 2)), (1.1, (9, 5, 4))),
    sway=curve((0, 0), (.16, -8), (.36, 22), (.55, 24), (.75, -6), (1.1, 0)),
    tab=curve((0, 2), (RELEASE, 24), (.7, 8), (1.1, 2)),
    beard=curve((0, 0), (.36, 6), (.6, -4), (1.1, 0)),
    glow=curve((0, 1), (.2, 1.5), (RELEASE, 1.9), (.6, 1.3), (1.1, 1)),
)
HURT = dict(
    lean=curve((0, 7), (.10, -10), (.4, 7)), twist=curve((0, -6), (.1, 8), (.4, -6)), arm_r=curve((0, (38, 12)), (.1, (62, 34)), (.4, (38, 12))),
    head=curve((0, (4, 5, 0)), (.1, (-16, -12, 8)), (.4, (4, 5, 0))),
    shield=curve((0, (2, 22, 0)), (.1, (-10, 0, 8)), (.4, (2, 22, 0))),
    arm_l=curve((0, (42, 21)), (.1, (70, -12)), (.4, (42, 21))),
    cape=curve((0, (9, 5, 4)), (.12, (-4, -10, -12)), (.4, (9, 5, 4))),
    glow=curve((0, 1), (.1, .5), (.4, 1)),
)


def by(table):
    def animate(t, pose, b):
        stance(b, pose, **{k: f(t) for k, f in table.items()})
    return animate


def death(t, pose, b):
    """His knees give way, he falls on his face under the cape; the hat rolls away, the light goes out."""
    f = {k: c(t) for k, c in FALL.items()}
    stance(b, pose, free=True, **{k: v for k, v in f.items() if k not in ("tip", "drop", "hat", "hat_rot", "stone")})
    pose["root"]["rotation"] = [f["tip"], 0, 0]
    pose["root"]["position"] = [0, f["drop"], 0]
    # aims were solved for an upright body: solve them again under the tilted one
    b.aim(pose, "wrist", turn_to(direction(*f["staff"])))
    b.aim(pose, "wrist_l", pose_rot(*f["shield"]))
    b.aim(pose, "head", pose_rot(*f["head"]))
    hp, hr = f["hat"], f["hat_rot"]
    if t > .55:
        b.aim(pose, "hat", pose_rot(*hr))
        b.put(pose, "hat", np.array(hp))
        low = b.model.lowest_y(b.model.world_matrices(pose), "hat")
        if low < 0:
            b.put(pose, "hat", np.array(hp) - (0, low, 0))
    pose["halo"] = {"scale": [f["stone"]] * 3}


FALL = dict(
    lean=curve((0, 7), (.25, -10), (.6, 22), (.95, 6), (1.6, 3)), twist=curve((0, -6), (.25, 12), (.9, 0), (1.6, 0)),
    tip=curve((0, 0), (.45, 4), (.72, 40), (.95, 84), (1.05, 80), (1.2, 86), (1.6, 86)),
    drop=curve((0, 0), (.3, -.5), (.55, -2.5), (.95, 3.4), (1.6, 3.2)),
    legs=curve((0, (-9, 10)), (.5, (-38, -26)), (.95, (-6, 6)), (1.6, (-4, 5))),
    arm_r=curve((0, (38, 12)), (.3, (64, 26)), (.7, (110, 30)), (.95, (150, 34)), (1.6, (150, 34))),
    arm_l=curve((0, (42, 21)), (.3, (60, 10)), (.7, (80, 40)), (.95, (104, 62)), (1.6, (104, 62))),
    staff=curve((0, (.2, .88, .42)), (.35, (.3, .86, .3)), (.7, (.5, .4, .7)), (.95, (.62, -.04, .78)), (1.6, (.62, -.05, .78))),
    shield=curve((0, (2, 22, 0)), (.35, (-8, 24, 4)), (.7, (-50, 30, 0)), (.95, (-88, 24, 0)), (1.6, (-88, 24, 0))),
    head=curve((0, (4, 5, 0)), (.3, (-22, -10, 0)), (.6, (30, 0, 0)), (.95, (80, 0, 24)), (1.6, (84, 0, 28))),
    cape=curve((0, (9, 5, 4)), (.4, (-4, -8, -8)), (.7, (44, 16, 10)), (.95, (22, 2, -6)), (1.2, (4, 1, 1)), (1.6, (3, 1, 1))),
    glow=curve((0, 1), (1.6, 1)), stone=curve((0, 1), (.2, 1.6), (.6, .7), (1.1, .02), (1.6, .02)),
    hat=curve((.5, (0, 24, -8)), (.72, (4, 22, -20)), (.95, (9, 4.5, -27)), (1.12, (12, 6.5, -29)), (1.3, (14, 5, -30)), (1.6, (14, 5, -30))),
    hat_rot=curve((.5, (24, 0, 0)), (.72, (70, 0, 20)), (.95, (100, -40, 50)), (1.3, (96, -70, 78)), (1.6, (96, -70, 80))),
)


def glint(c):
    """Bright along the crystal's path, thinning out inwards in drawn steps."""
    v = c.v
    a = np.select([v < .10, v < .28, v < .55, v < .8], [.80, .55, .34, .18], .07)
    out = np.empty((c.h, c.w, 4))
    out[..., :3] = np.where((v < .10)[..., None], rgb("b8fffb"), rgb("14b9c4"))
    out[..., 3] = a * 255
    return out


def path(baker, model, t0, t1, n, reach):
    """Crystal and a point lower on the staff at n moments of the clip baked last."""
    times, frames = zip(*baker.frames)
    out = []
    for t in np.linspace(t0, t1, n + 1):
        i = min(int(np.searchsorted(times, t, "right")) - 1, len(times) - 2)
        k = (t - times[i]) / (times[i + 1] - times[i])
        pts = []
        for h in (TIP + 1.5, TIP - reach):
            p = [model.point(model.world_matrices(frames[j]), "staff", (HAND_R[0], h, HAND_R[2])) for j in (i, i + 1)]
            pts.append(p[0] + (p[1] - p[0]) * k)
        out.append((t, *pts))
    return out


def clips(kit, model):
    b = Baker(model)
    zero = {}
    stance(b, zero)
    near = dict(b.near)
    out = {}

    def add(name, animate, length, hz=30, loop=False, **extra):
        out[name] = dict(animation_length=length, bones=b.bake(animate, length, hz, loop, near), **extra)
        if loop:
            out[name]["loop"] = True
        return out[name]

    add("idle", idle, 4.0, 15, True, spin={"crystal": [0, 70, 0]})
    add("walk", walk, 1.0, 24, True, stride=1.55)
    cast = add("cast_bolt", by(CAST), 1.1)
    cast["bones"].update(ribbon(kit, "cast", path(b, model, .245, .42, 20, 9), glint, .20))
    cast["events"] = [dict(t=RELEASE, type="sound", sound="siegius.mage"),
                      dict(t=RELEASE, type="magic_bolt", radius=16, splash=2.2)]
    volley = add("cast_volley", by({k: (lambda t, f=f: f(AGAIN(t))) for k, f in CAST.items()}), 1.8)
    volley["events"] = [e for at in VOLLEY_AT for e in (dict(t=at, type="sound", sound="siegius.mage", pitch=1.12),
                                                         dict(t=at, type="magic_bolt", radius=16, splash=1.6, damage=.55))]
    whirl = add("staff_whirl", by(WHIRL), 1.1)
    # after one full turn he stands as before: 0 degrees again, so the fade out does not unwind him
    whirl["bones"]["root"]["rotation"] = unwind(whirl["bones"]["root"]["rotation"])
    whirl["bones"].update(ribbon(kit, "whirl", path(b, model, .235, .60, 38, 11), glint, .24))
    whirl["events"] = [dict(t=.25, type="sound", sound="siegius.cut", pitch=.8),
                       dict(t=RELEASE, type="hit", shape="circle", radius=3.1, damage=.7, knockback=2.2, lift=.35)]
    add("hurt", by(HURT), .4)
    fall = add("death", death, 1.6)
    fall["events"] = [dict(t=.93, type="sound", sound="troll.body_fall")]
    return out


def unwind(track):
    """Yaw past a whole turn is written as the same angle without it."""
    keys = sorted(track, key=float)
    out = {}
    done = False
    for k in keys:
        v = list(track[k]["vector"])
        if v[1] <= -359.9 and not done and float(k) > .7:
            out[k] = {"vector": v, "easing": "linear"}
            v = [v[0], v[1] + 360, v[2]]
            out[f"{float(k) + .0005:.4f}"] = {"vector": v, "easing": "linear"}
            done = True
            continue
        if done:
            v[1] += 360
        out[k] = {"vector": v, "easing": "linear"}
    return out
