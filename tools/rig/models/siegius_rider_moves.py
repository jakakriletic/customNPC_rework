"""Mace Rider: animations after sprite 573 (whirl 6-16, strike 1-5, gallop 26-32, death 17-21)."""
import math

import numpy as np

from siegius_anim import Baker, curve, direction, pose_rot, ribbon, turn_to
from siegius_kit import rgb
from siegius_rider import CHAIN, SADDLE, TOP

RELEASE = 11 / 30
WHIRL = 720                 # degrees per second, always
SIN = lambda t, period, phase=0: math.sin(2 * math.pi * (t / period + phase))
FEET = ("fr", "fl", "br", "bl")

SIT = dict(pitch=0, roll=0, turn=0, up=0, slide=0, head=(0, 0), jaw=0, fr=(0, 0), fl=(0, 0), br=(0, 0), bl=(0, 0), hop=0,
           lean=12, twist=0, tilt=0, look=(6, 0), arm_r=(163, -10), arm_l=(48, 6), haft=(0, 1, 0), chain=None, droop=-5,
           tail=(0, 0), flap=0, ears=0, whirl=1)


def ride(b, pose, **change):
    """haft: direction of the handle (right, up, forward); chain: direction of the chain or None = whirling."""
    q = dict(SIT, **change)
    pose["boar"] = {"rotation": [q["pitch"], -q["turn"], q["roll"]], "position": [0, 0, 0]}
    pose["bhead"] = {"rotation": [q["head"][0], -q["head"][1], 0]}
    pose["jaw"] = {"rotation": [q["jaw"] * .45, 0, 0]}
    for f in FEET:
        up, low = q[f]
        pose[f] = {"rotation": [-up, 0, 0]}
        pose[f + "2"] = {"rotation": [low, 0, 0]}
    mats = b.model.world_matrices(pose)
    low = min(b.model.lowest_y(mats, f + "2") for f in FEET)
    lift = q["hop"] - low
    pose["boar"]["position"] = [0, lift + q["up"], -q["slide"]]
    pose["tail"] = {"rotation": [q["tail"][0], q["tail"][1], 0]}
    pose["tail2"] = {"rotation": [q["tail"][0] * .8, q["tail"][1] * 1.3, 0]}
    for s in "lr":
        pose[f"cloth_{s}"] = {"rotation": [q["flap"], 0, abs(q["flap"]) * .35 * (-1 if s == "l" else 1)]}
        pose[f"ear_{s}"] = {"rotation": [q["ears"], 0, 0]}
    # the man sits on the moving saddle
    b.aim(pose, "rider", pose_rot(q["pitch"] * .5, q["turn"], q["roll"] * .7))
    b.put(pose, "rider", b.model.point(b.model.world_matrices(pose), "boar", SADDLE))
    man(b, pose, q)
    return q


def man(b, pose, q):
    pose["body"] = {"rotation": [q["lean"], -q["twist"], q["tilt"]]}
    b.aim(pose, "head", pose_rot(q["look"][0], q["turn"] + q["look"][1], 0))
    pose["beard"] = {"rotation": [q.get("beard", 0), 0, 0]}
    pose["arm_r"] = {"rotation": [-q["arm_r"][0], 0, q["arm_r"][1]]}
    pose["arm_l"] = {"rotation": [-q["arm_l"][0], 0, -q["arm_l"][1]]}
    b.aim(pose, "wrist", pose_rot(yaw=q["turn"]) @ turn_to(direction(*q["haft"])))
    if q["chain"] is None:
        pose["chain"] = {"rotation": [q["droop"], 0, 0]}
    else:
        b.aim(pose, "chain", pose_rot(yaw=q["turn"]) @ turn_to(direction(*q["chain"]), (0, 0, -1)))
    w = q["whirl"]
    pose["whirl"] = {"scale": [w, w, w]}
    # the rein ends at the bridle ring, whatever head and hand do
    mats = b.model.world_matrices(pose)
    hand, ring = b.model.point(mats, "arm_l", (6, 20, 5)), b.model.point(mats, "bhead", (6.4, 12, -10))
    d = ring - hand
    b.aim(pose, "reins", turn_to(d / np.linalg.norm(d), np.array([-.4, -2.6, -17]) / 17.2))
    pose["reins"]["scale"] = [1, 1, float(np.linalg.norm(d) / 17.2)]


def idle(t, pose, b):
    T = 4.0
    br = SIN(t, T)
    paw = max(0, SIN(t, 1.0)) if 2.0 < t < 3.5 else 0       # he scrapes the ground, eager to go
    c = SIN(t, .5)
    ride(b, pose, pitch=.8 * br, up=.15 * br, head=(5 * SIN(t, T, .1) + 7 * paw, 5 * SIN(t, T, .35)), jaw=2 + 2 * SIN(t, T / 2),
         fr=(26 * paw, 34 * paw), tail=(6 * SIN(t, T / 2), 22 * SIN(t, T / 2, .2)), flap=1.5 * br, ears=8 * SIN(t, T / 4) ** 3,
         lean=12 + 1.2 * br, tilt=1.6 * c, look=(6, 6 * SIN(t, T, .6)), arm_r=(163 + 3 * c, -10 + 2 * SIN(t, .5, .25)),
         arm_l=(48 + 1.5 * br, 6), haft=(.05 * c, 1, .05 * SIN(t, .5, .25)), beard=1.5 * br)


def leg(p, reach, fold):
    """One stride of a galloping leg: on the ground it goes back, in the air it folds and swings forward."""
    p %= 1
    if p < .42:
        return reach * (1 - 2 * p / .42), 4
    k = (p - .42) / .58
    return reach * (-math.cos(math.pi * k)), 4 + fold * math.sin(math.pi * k)


def gallop(p, speed=1.0):
    return dict(fr=leg(p, 36 * speed, 62), fl=leg(p - .14, 36 * speed, 62), br=leg(p - .5, 38 * speed, 40),
                bl=leg(p - .62, 38 * speed, 40), pitch=5.5 * math.sin(2 * math.pi * (p - .05)),
                hop=max(0, 2.6 * math.sin(2 * math.pi * (p + .12))) * speed)


def walk(t, pose, b):
    T = .8
    p = t / T
    g = gallop(p)
    s = math.sin(2 * math.pi * (p + .1))
    c = SIN(t, .4)
    ride(b, pose, **g, head=(-g["pitch"] * .9 + 4 * s, 0), jaw=5 + 3 * s, tail=(26 + 12 * s, 6 * SIN(t, T)), flap=14 + 9 * s, ears=22 + 8 * s,
         lean=19 - 4 * s, tilt=1.4 * c, look=(7, 0), arm_r=(163 + 3 * c, -10), arm_l=(44 + 6 * s, 6), beard=9 + 5 * s,
         haft=(.05 * c, 1, 0))


STRIKE = dict(
    pitch=curve((0, 0), (.2, -9), (.32, -4), (RELEASE, 7), (.5, 5), (.8, 0), (1, 0)),
    head=curve((0, (0, 0)), (.2, (-12, 0)), (RELEASE, (8, 0)), (.5, (6, 0)), (1, (0, 0))),
    jaw=curve((0, 2), (.2, 16), (.45, 20), (.7, 4), (1, 2)),
    fr=curve((0, (0, 0)), (.2, (34, 40)), (.34, (20, 6)), (.45, (12, 4)), (1, (0, 0))),
    fl=curve((0, (0, 0)), (.22, (22, 52)), (.36, (26, 6)), (.5, (16, 4)), (1, (0, 0))),
    br=curve((0, (0, 0)), (.2, (12, 6)), (RELEASE, (-22, 6)), (1, (0, 0))),
    bl=curve((0, (0, 0)), (.2, (8, 6)), (RELEASE, (-26, 6)), (1, (0, 0))),
    lean=curve((0, 12), (.2, -12), (.3, 2), (RELEASE, 40), (.48, 42), (.75, 14), (1, 12)),
    twist=curve((0, 0), (.2, -26), (RELEASE, 30), (.5, 28), (.8, 0), (1, 0)),
    look=curve((0, (6, 0)), (.2, (-2, 0)), (RELEASE, (10, 0)), (1, (6, 0))),
    arm_r=curve((0, (163, -10)), (.2, (196, -8)), (.3, (150, -4)), (RELEASE, (72, 0)), (.48, (62, 0)), (.75, (130, -8)), (1, (163, -10))),
    haft=curve((0, (0, 1, 0)), (.2, (.12, .72, -.7)), (.29, (.05, .95, .3)), (RELEASE, (0, .12, 1)), (.48, (0, -.05, 1)),
               (.72, (.2, .8, .5)), (.88, (0, 1, 0)), (1, (0, 1, 0))),
    chain=curve((0, (.0, -.07, 1)), (.10, (.7, .2, -.5)), (.2, (.2, .25, -1)), (.27, (.1, 1, -.35)), (.32, (.05, .8, .7)),
                (RELEASE, (0, .02, 1)), (.46, (0, -.22, 1)), (.6, (.5, -.3, .8)), (.74, (.9, .1, .2)), (.86, (.4, 0, .9)), (1, (0, -.07, 1))),
    arm_l=curve((0, (48, 6)), (.2, (70, 0)), (RELEASE, (30, 24)), (1, (48, 6))),
    flap=curve((0, 0), (.2, -8), (.45, 16), (.75, -4), (1, 0)), ears=curve((0, 0), (.3, 30), (1, 0)),
    tail=curve((0, (0, 0)), (.2, (-16, 0)), (.45, (30, 8)), (1, (0, 0))), beard=curve((0, 0), (.2, -10), (.45, 16), (1, 0)),
    whirl=curve((0, 1), (.06, 0), (.86, 0), (1, 1)),
)


def strike(t, pose, b):
    ride(b, pose, **{k: f(t) for k, f in STRIKE.items()})


HURT = dict(pitch=curve((0, 0), (.1, -7), (.4, 0)), head=curve((0, (0, 0)), (.1, (-20, 14)), (.4, (0, 0))), jaw=curve((0, 2), (.1, 24), (.4, 2)),
            lean=curve((0, 12), (.1, -8), (.4, 12)), tilt=curve((0, 0), (.1, 12), (.4, 0)), ears=curve((0, 0), (.1, 30), (.4, 0)),
            look=curve((0, (6, 0)), (.1, (-14, 10)), (.4, (6, 0))), beard=curve((0, 0), (.1, 14), (.4, 0)))
RUSH = dict(
    head=curve((0, (0, 0)), (.2, (-14, 0)), (.38, (20, 0)), (.74, (24, 0)), (.86, (-34, 0)), (1.0, (-26, 0)), (1.3, (0, 0))),
    jaw=curve((0, 2), (.2, 24), (.5, 8), (.88, 26), (1.3, 2)),
    lean=curve((0, 12), (.2, -2), (.4, 24), (.76, 25), (.95, 4), (1.3, 12)), rear=curve((0, 0), (.2, -15), (.36, 5), (.76, 4), (.9, -9), (1.3, 0)),
    look=curve((0, (6, 0)), (.4, (12, 0)), (1.3, (6, 0))), beard=curve((0, 0), (.45, 24), (.9, 4), (1.3, 0)),
    flap=curve((0, 0), (.2, -8), (.5, 28), (1.0, 6), (1.3, 0)), ears=curve((0, 0), (.2, 30), (.9, 34), (1.3, 0)),
    tail=curve((0, (0, 0)), (.2, (-20, 0)), (.5, (38, 0)), (1.3, (0, 0))), run=curve((0, 0), (.22, 0), (.34, 1), (.8, 1), (1.0, 0), (1.3, 0)),
)


def rush(t, pose, b):
    f = {k: c(t) for k, c in RUSH.items()}
    run, rear = f.pop("run"), f.pop("rear")
    g = gallop((t - .3) / .36, 1.12)
    calm = dict(fr=(40, 46) if .1 < t < .3 else (0, 0), fl=(30, 56) if .1 < t < .3 else (0, 0), br=(8, 4), bl=(-6, 4), pitch=0, hop=0)
    if t < .22:
        k = math.sin(min(1, t / .2) * math.pi / 2)
        calm.update(fr=(40 * k, 46 * k), fl=(30 * k, 56 * k), br=(8 * k, 4 * k), bl=(-6 * k, 4 * k))
    elif t > .8:
        k = max(0, 1 - (t - .8) / .4)
        calm.update(fr=(18 * k, 6 * k), fl=(10 * k, 6 * k), br=(8 * k, 4 * k), bl=(-6 * k, 4 * k))
    mix = {k: tuple(np.array(calm[k]) * (1 - run) + np.array(g[k]) * run) if k in FEET else calm[k] * (1 - run) + g[k] * run for k in g}
    mix["pitch"] += rear
    c = SIN(t, .5)
    ride(b, pose, **mix, **f, arm_r=(163 + 3 * c, -10), arm_l=(40, 6), haft=(.05 * c, 1, 0))


FALL = dict(
    pitch=curve((0, 0), (.25, 16), (.5, 6), (1.6, 0)), roll=curve((0, 0), (.3, 10), (.62, 82), (.74, 90), (.84, 84), (.95, 88), (1.6, 88)),
    head=curve((0, (0, 0)), (.2, (-26, 0)), (.6, (14, 0)), (.8, (4, 0)), (1.6, (4, 0))), jaw=curve((0, 2), (.2, 26), (1.6, 14)),
    tail=curve((0, (0, 0)), (.3, (30, 0)), (.8, (-20, 0)), (1.6, (-24, 0))), ears=curve((0, 0), (.3, 30), (1.6, 10)),
    lean=curve((0, 12), (.25, 30), (.6, 10), (.9, 0), (1.6, 0)),
    # the man flies over the boar's head, turns over once and lands on his back
    fly=curve((0, (0, 19, -5)), (.18, (0, 21, -4)), (.45, (9, 34, 16)), (.72, (17, 17, 23)), (.92, (21, 3.6, 25)), (1.02, (22, 5, 25.6)), (1.12, (22.6, 3.6, 26)), (1.6, (22.6, 3.6, 26))),
    flip=curve((0, 0), (.18, 14), (.45, 120), (.72, 220), (.92, 272), (1.6, 270)), swing=curve((0, 0), (.4, -10), (.92, -52), (1.6, -55)),
    arm_r=curve((0, (163, -10)), (.4, (120, -10)), (.92, (150, -40)), (1.6, (152, -44))), arm_l=curve((0, (48, 6)), (.4, (110, 30)), (.92, (60, 70)), (1.6, (40, 76))),
    haft=curve((0, (0, 1, 0)), (.3, (.3, 1, .6)), (.6, (.7, .4, .8)), (.92, (.9, .04, .4)), (1.6, (.9, .02, .4))),
    chain=curve((0, (0, -.07, 1)), (.2, (-.8, .3, .6)), (.45, (.4, 1, .6)), (.75, (.9, .2, .9)), (.98, (.8, -.06, .9)), (1.6, (.8, -.05, .9))),
    legs=curve((0, 0), (.4, 30), (.92, -14), (1.6, -18)),
)


def death(t, pose, b):
    f = {k: c(t) for k, c in FALL.items()}
    kick = max(0, 1 - t / 1.2)
    q = dict(SIT, **{k: v for k, v in f.items() if k not in ("fly", "flip", "swing", "legs")})
    q.update(fr=(30 * kick * SIN(t, .3) + 24, 30), fl=(-26 * kick * SIN(t, .3) + 34, 40), br=(20 * kick * SIN(t, .34) - 10, 20),
             bl=(-24 * kick * SIN(t, .34) - 18, 26), whirl=0)
    ride(b, pose, **q)
    # the boar rolls on its right side and rests on the ground
    low = min(b.model.lowest_y(b.model.world_matrices(pose), n) for n in ("boar", "bhead", "fr2", "br2", "cloth_r"))
    y = pose["boar"]["position"][1]
    pose["boar"]["position"][1] = y - low if t > .3 or low < 0 else y
    b.aim(pose, "rider", pose_rot(yaw=-f["swing"]) @ pose_rot(pitch=f["flip"]))
    b.put(pose, "rider", direction(1, 0, 0) * f["fly"][0] + np.array([0, f["fly"][1], -f["fly"][2]]))
    man(b, pose, dict(q, look=(0, 0), beard=0))
    pose["head"] = {"rotation": [10, 24 * min(1, t), 0]}
    pose["rleg_r"] = {"rotation": [f["legs"], 0, f["legs"] * .5]}
    pose["rleg_l"] = {"rotation": [f["legs"] * .4, 0, 0]}
    pose["reins"]["scale"] = [0, 0, 0] if t > .2 else pose["reins"]["scale"]


def streak(c):
    """Grey wind of the swung ball."""
    out = np.empty((c.h, c.w, 4))
    row = np.floor(c.v * c.h) % 2 == 0
    out[..., :3] = np.where(row[..., None], rgb("8b909a"), rgb("4a4d55"))
    out[..., 3] = np.where(row, 150, 95) * (1 - c.v * .5)
    return out


def path(baker, model, t0, t1, n):
    times, frames = zip(*baker.frames)
    out = []
    for t in np.linspace(t0, t1, n + 1):
        i = min(int(np.searchsorted(times, t, "right")) - 1, len(times) - 2)
        k = (t - times[i]) / (times[i + 1] - times[i])
        pts = []
        for r in (CHAIN + 3, CHAIN - 5):
            p = [model.point(model.world_matrices(frames[j]), "chain", (TOP[0], TOP[1], TOP[2] - r)) for j in (i, i + 1)]
            pts.append(p[0] + (p[1] - p[0]) * k)
        out.append((t, *pts))
    return out


def clips(kit, model):
    b = Baker(model)
    ride(b, {})
    near = dict(b.near)
    out = {}

    def add(name, animate, length, hz=30, loop=False, **extra):
        out[name] = dict(animation_length=length, bones=b.bake(animate, length, hz, loop, near), **extra)
        if loop:
            out[name]["loop"] = True
        return out[name]

    add("idle", idle, 4.0, 12, True, spin={"spin": [0, WHIRL, 0]})
    add("walk", walk, .8, 30, True, stride=3.0)
    hit = add("chain_strike", strike, 1.0)
    hit["bones"]["spin"] = {"rotation": {"0": {"vector": [0, 0, 0], "easing": "linear"}}}
    hit["bones"].update(ribbon(kit, "strike", path(b, model, .2, .44, 26), streak, .16, render="fade"))
    hit["events"] = [dict(t=.24, type="sound", sound="siegius.cut", pitch=.85),
                     dict(t=RELEASE, type="hit", shape="line", radius=4.8, width=.95, knockback=1.1, lift=.25),
                     dict(t=RELEASE + .01, type="camera_shake", forward=3, radius=7, strength=.9, duration=.25)]
    dash = add("boar_charge", rush, 1.3)
    dash["events"] = [dict(t=.05, type="sound", sound="minecraft:entity.pig.death", pitch=.55, volume=1.2)]
    dash["events"] += [dict(t=round(.34 + .1 * i, 2), type="lunge", forward=.62) for i in range(5)]
    dash["events"] += [dict(t=.6, type="hit", shape="circle", forward=1.5, radius=1.5, damage=.6, knockback=1.6, lift=.4),
                       dict(t=.84, type="hit", shape="arc", radius=3.0, arc=130, damage=1.2, knockback=3.0, lift=.55)]
    add("hurt", lambda t, p, q: ride(q, p, **{k: f(t) for k, f in HURT.items()}), .4)
    fall = add("death", death, 1.6)
    fall["events"] = [dict(t=.70, type="sound", sound="troll.body_fall")]
    return out
