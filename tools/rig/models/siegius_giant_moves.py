"""Behemoth: animations after sprite 579 (log over the shoulder, two-handed smash with a grey smear, fall on
the face).  Legs and arms are solved from where feet and hands have to be, so soles stand and fists hold on."""
import math

import numpy as np

from siegius_anim import Baker, curve, pose_rot, ribbon
import siegius_giant as look
from siegius_kit import rgb

S = look.SCALE                                      # everything below is in the model's own pixels
LEG, ARM = (np.array(j, float) * S for j in (look.LEG, look.ARM))
BUTT = np.array(look.BUTT) * S
LOG, THICK, HIP = look.LOG * S, look.THICK * S, LEG[0][0]

HIT = 17 / 30
SLAM = 19 / 30
SIN = lambda t, period, phase=0: math.sin(2 * math.pi * (t / period + phase))
SHOULDER = 24                                     # the log lies on his left shoulder
ANKLE = LEG[2][1]


def at(right, up, forward):
    """A point in the model's (Gecko) frame, seen from the creature."""
    return np.array([right, up, -forward], float)


BASE = dict(
    hip=(0, -.5, 0), hips=(0, 0, 0), torso=(9, 0, 0), look=(4, 0),
    foot_l=(-HIP, 0, 1, 0), foot_r=(HIP, 0, -1, 0), toe=(9, 9),          # right, up, forward, pitch; toes outwards
    grip=(-SHOULDER, 55, 29), elev=150, yaw=0, carry=1,
    left=19, right=0, along=12,                                          # left fist along the log; right: 0 free, 1 on it
    arm=(6, 9, 14),                                                      # free right arm: forward, outwards, elbow
    pelt=0, tail=0, flaps=0, beard=0, nape=0, trophy=0)


def two_bones(b, pose, upper, lower, joint, target, l1, l2, pole, knee=False):
    """Turns two bones so that the end of the second one reaches target.  pole: where the joint points."""
    mats = b.model.world_matrices(pose)
    s = b.model.point(mats, upper, joint)
    d = target - s
    n = float(np.linalg.norm(d))
    r = min(max(n, abs(l1 - l2) + .5), l1 + l2 - .05)
    u = d / n
    w = np.array(pole, float) - u * float(np.dot(pole, u))
    w /= np.linalg.norm(w)
    a = (l1 * l1 - l2 * l2 + r * r) / (2 * r)
    e = s + u * a + w * math.sqrt(max(0, l1 * l1 - a * a))
    end = s + u * r
    x = np.cross(u, w) if knee else np.cross(w, u)
    for bone, v in ((upper, e - s), (lower, end - e)):
        y = -v / np.linalg.norm(v)
        b.aim(pose, bone, np.column_stack([x, y, np.cross(x, y)]))
    return n - r


def log_rot(elev, yaw):
    """elev 0 = the far end forward, 90 = upright, 150 = back over the shoulder; yaw > 0 to his left."""
    return pose_rot(yaw=yaw) @ pose_rot(pitch=-elev)


def skirt(pose, side):
    """Each half of the kilt follows its thigh most of the way."""
    pose[f"skirt_{side}"] = {"rotation": [max(-45, min(40, pose[f"leg_{side}"]["rotation"][0])) * .7, 0, 0]}


class Giant:
    def __init__(self, model):
        self.b = Baker(model)
        self.slip = 0
        self.still = None
        self.stand({})
        self.still = self.b.world(self.body({}, dict(BASE)), "torso")

    def body(self, pose, q):
        r, u, f = q["hip"]
        pose["pelvis"] = {"position": [-r, u, -f]}
        self.b.aim(pose, "pelvis", pose_rot(*q["hips"]))
        self.b.aim(pose, "torso", pose_rot(*q["torso"]))
        self.b.aim(pose, "head", pose_rot(*q["look"]))
        return pose

    def stand(self, pose, **change):
        b, q = self.b, dict(BASE, **change)
        self.body(pose, q)
        for side, sign in (("l", -1), ("r", 1)):
            right, up, forward, pitch = q[f"foot_{side}"]
            toe = -sign * q["toe"][0 if side == "l" else 1]
            sole = pose_rot(pitch, toe)
            knee = pose_rot(yaw=toe) @ at(0, 0, 1)
            # the ankle stands 4 above the sole; when the heel lifts it turns about the toes
            tip = at(right, up, forward) + pose_rot(yaw=toe) @ at(0, 0, 9)
            ankle = tip + sole @ at(0, ANKLE, -9) if pitch > 0 else at(right, up + ANKLE, forward)
            hip, joint = LEG[0], LEG[1]
            x = -sign * hip[0]
            two_bones(b, pose, f"leg_{side}", f"shin_{side}", (x, hip[1], 0), ankle, hip[1] - joint[1], joint[1] - ANKLE, knee, True)
            b.aim(pose, f"foot_{side}", sole)
            skirt(pose, side)
        # the log
        rot = log_rot(q["elev"], q["yaw"])
        grip = at(*q["grip"])
        if self.still is not None and q["carry"] > 0:
            m = b.world(pose, "torso") @ np.linalg.inv(self.still)
            carried = (m @ np.append(grip, 1))[:3]
            grip = grip + (carried - grip) * q["carry"]
        self.grip, self.rot = grip, rot
        on = lambda side, along: grip + rot @ at(side * (THICK + 5), 0, along)
        x, y, z = ARM[0]
        l1, l2 = ARM[0][1] - ARM[1][1], ARM[1][1] - ARM[2][1]
        turn = pose_rot(yaw=q["torso"][1])
        left = two_bones(b, pose, "arm_l", "fore_l", (x, y, z), on(-1, q["left"]), l1, l2, turn @ at(-1, -.7, -.35))
        # right: free, swinging beside him, or on the log
        f, o, e = (math.radians(v) for v in q["arm"])
        shoulder = b.model.point(b.model.world_matrices(pose), "arm_r", (-x, y, z))
        u = at(math.sin(o), -math.cos(o) * math.cos(f), math.cos(o) * math.sin(f))
        v = at(math.sin(o) * .8, -math.cos(o) * math.cos(f + e), math.cos(o) * math.sin(f + e))
        free = shoulder + turn @ (u * l1 + v / np.linalg.norm(v) * l2)
        k = q["right"]
        goal = free + (on(1, q["along"]) - free) * k
        right = two_bones(b, pose, "arm_r", "fore_r", (-x, y, z), goal, l1, l2, turn @ at(.35 + .5 * k, -.45 * k, -1))
        self.slip = max(left, right if k > .99 else 0)
        for hand in ("handL", "handR"):
            pose[hand] = {"rotation": [0, 0, 0]}
        b.aim(pose, "held_log", rot)
        b.put(pose, "held_log", grip)
        lean = q["torso"][0] - BASE["torso"][0]
        pose["pelt"] = {"rotation": [q["pelt"], 0, 0]}
        pose["tail"] = {"rotation": [q["tail"], 0, 0]}
        pose["trophy"] = {"rotation": [q["trophy"], 0, q["trophy"] * .4]}
        pose["beard"] = {"rotation": [q["beard"] + min(0, -.35 * lean), 0, 0]}
        pose["nape"] = {"rotation": [q["nape"], 0, 0]}
        pose["flap_l"] = {"rotation": [q["flaps"] * .5, 0, -abs(q["flaps"])]}
        pose["flap_r"] = {"rotation": [q["flaps"] * .5, 0, abs(q["flaps"])]}
        return pose


# ------------------------------------------------------------------------------------------------ standing, walking
def idle(g, t, pose):
    T = 4.0
    br = SIN(t, T)
    late = SIN(t, T, -.09)
    shift = SIN(t, T, .3)
    g.stand(pose, hip=(.9 * shift, -.8 + .3 * br, 0), torso=(9 + 1.8 * br, 0, -1.3 * shift), look=(4 + 1.6 * SIN(t, T, -.2), 11 * SIN(t, T, .15)),
            elev=150 + 1.3 * late, arm=(6 + 2 * late, 9 + 1.6 * br, 15 + 3 * late), pelt=1.6 * late, tail=1.6 * late, trophy=3 * SIN(t, T / 2),
            flaps=1.6 * late, beard=1.6 * late, nape=2 * late)


STRIDE = 2.46
TIME = 1.2


def step(p):
    """Way of a foot in one stride: forward, up, pitch.  On the ground for 58 % of it."""
    p %= 1
    ground, reach = .58, .29 * STRIDE * 16
    if p < ground:
        k = p / ground
        heel = max(0, (k - .72) / .28)
        return reach * (1 - 2 * k), 0, 26 * heel ** 1.4
    k = (p - ground) / (1 - ground)
    s = k * k * (3 - 2 * k)
    return reach * (2 * s - 1), 5.6 * math.sin(math.pi * k) ** 1.2, 26 * (1 - k) ** 2 - 14 * math.sin(math.pi * min(1, k * 1.05)) * k


def walk(g, t, pose):
    p = t / TIME
    r, l = step(p), step(p + .5)
    twice = math.cos(4 * math.pi * (p - .04))           # 1 just after a foot lands: he sinks in
    late = math.cos(4 * math.pi * (p - .12))
    side = math.sin(2 * math.pi * (p + .02))            # over the foot that carries him: right in the first half
    yaw = math.cos(2 * math.pi * p)
    g.stand(pose, hip=(2.0 * side, -4.2 - 1.3 * twice, 1), hips=(3, 7 * yaw, -2.2 * side), torso=(14 + 1.8 * late, -7 * yaw, 3.4 * side), look=(7 - 1.4 * late, 0),
            foot_r=(HIP - .8, r[1], r[0], r[2]), foot_l=(-HIP + .8, l[1], l[0], l[2]), toe=(6, 6),
            elev=149 + 2.6 * late, yaw=-2.4 * yaw, arm=(-26 * yaw + 6, 11, 20 - 12 * yaw), pelt=6 + 9 * abs(yaw) + 3 * late, tail=8 + 6 * late,
            trophy=9 * math.sin(4 * math.pi * p), flaps=4 + 4 * late, beard=3 + 4 * late, nape=6 + 5 * late)


# ------------------------------------------------------------------------------------------------ attacks
SWING = dict(
    hip=curve((0, (0, -.5, 0)), (.13, (-1, -4.6, 1)), (.34, (0, -.4, -4)), (.44, (0, -.6, -2)), (HIT, (0, -6.4, 6)), (.72, (0, -6.8, 6.4)), (.98, (0, -4, 3)), (1.2, (-1, -3, 0)), (1.4, (0, -.5, 0))),
    hips=curve((0, (0, 0, 0)), (.34, (-6, 0, 0)), (HIT, (12, 0, 0)), (.75, (12, 0, 0)), (1.1, (2, 0, 0)), (1.4, (0, 0, 0))),
    torso=curve((0, (9, 0, 0)), (.13, (17, 6, 0)), (.34, (-13, 0, 0)), (.44, (-15, 0, 0)), (HIT, (44, 0, 0)), (.72, (46, 0, 0)), (.98, (22, 4, 0)), (1.2, (12, 5, 0)), (1.4, (9, 0, 0))),
    look=curve((0, (4, 0)), (.13, (12, 0)), (.34, (-2, 0)), (.44, (4, 0)), (HIT, (26, 0)), (.72, (22, 0)), (1.0, (8, -6)), (1.4, (4, 0))),
    foot_l=curve((0, (-HIP, 0, 1, 0)), (.16, (-HIP, 0, 1, 0)), (.32, (-9, 4.5, 6, -8)), (.44, (-10, 1.5, 10, -12)), (.5, (-10.5, 0, 11, 0)), (.95, (-10.5, 0, 11, 0)), (1.12, (-9, 3, 5, 6)), (1.28, (-HIP, 0, 1, 0)), (1.4, (-HIP, 0, 1, 0))),
    foot_r=curve((0, (HIP, 0, -1, 0)), (.44, (HIP, 0, -1, 0)), (HIT, (HIP, 0, -1, 24)), (.75, (HIP, 0, -1, 22)), (1.0, (HIP, 0, -1, 0)), (1.4, (HIP, 0, -1, 0))),
    grip=curve((0, (-SHOULDER, 55, 29)), (.13, (-22, 53, 30)), (.24, (-12, 74, 21)), (.34, (0, 84, 8)), (.44, (0, 85, 2)), (.5, (0, 70, 17)), (HIT, (0, 25.5, 36)), (.72, (0, 24, 36.6)), (.9, (-4, 34, 36)), (1.08, (-15, 46, 33)), (1.24, (-23, 53, 30)), (1.4, (-SHOULDER, 55, 29))),
    elev=curve((0, 150), (.13, 147), (.24, 152), (.34, 150), (.44, 157), (.5, 96), (HIT, -9), (.62, -5), (.70, -9), (.78, -7), (.96, 48), (1.12, 112), (1.26, 146), (1.4, 150)),
    left=curve((0, 19), (.13, 19), (.3, 10), (.44, 8), (HIT, 9), (.8, 10), (1.2, 17), (1.4, 19)),
    right=curve((0, 0), (.08, 0), (.24, 1), (.98, 1), (1.18, 0), (1.4, 0)), along=curve((0, 14), (.44, 12), (HIT, 18), (1.0, 20), (1.4, 14)),
    carry=curve((0, 1), (.13, .9), (.26, 0), (1.12, 0), (1.32, .95), (1.4, 1)),
    arm=curve((0, (6, 9, 14)), (.14, (22, 10, 40)), (.3, (60, 5, 60)), (1.0, (50, 8, 60)), (1.22, (14, 10, 26)), (1.4, (6, 9, 14))),
    pelt=curve((0, 0), (.36, -6), (HIT, 26), (.8, 30), (1.1, 8), (1.25, -3), (1.4, 0)), tail=curve((0, 0), (.36, 6), (HIT, 34), (.7, 26), (.8, 12), (1.0, 4), (1.4, 0)),
    flaps=curve((0, 0), (.36, 4), (HIT - .03, 22), (.68, 4), (.8, 8), (1.4, 0)), beard=curve((0, 0), (.36, -12), (HIT, 18), (.68, 4), (1.4, 0)),
    nape=curve((0, 0), (.36, -4), (HIT, 38), (.7, 12), (1.0, 4), (1.4, 0)), trophy=curve((0, 0), (.34, -14), (.6, 36), (.8, 12), (.95, 24), (1.2, -4), (1.4, 0)),
)
STOMP = dict(
    hip=curve((0, (0, -.5, 0)), (.16, (-1, -4.8, 1)), (.36, (0, .2, -2)), (.5, (0, .2, -2)), (SLAM, (0, -7.4, 1)), (.86, (0, -7, 1)), (1.12, (0, -3.6, 1)), (1.5, (0, -.5, 0))),
    hips=curve((0, (0, 0, 0)), (.42, (-5, 0, 0)), (SLAM, (7, 0, 0)), (.9, (6, 0, 0)), (1.5, (0, 0, 0))),
    torso=curve((0, (9, 0, 0)), (.16, (18, 6, 0)), (.38, (-6, 0, 0)), (.5, (-8, 0, 0)), (SLAM, (27, 0, 0)), (.86, (25, 0, 0)), (1.12, (15, 5, 0)), (1.5, (9, 0, 0))),
    look=curve((0, (4, 0)), (.16, (12, 0)), (.42, (-14, 0)), (.5, (-14, 0)), (SLAM, (12, 0)), (.76, (4, 0)), (.92, (-6, 14)), (1.1, (0, -14)), (1.5, (4, 0))),
    foot_l=curve((0, (-HIP, 0, 1, 0)), (.18, (-HIP, 0, 1, 0)), (.3, (-10.5, 4, 1, 0)), (.4, (-13, 0, 1, 0)), (1.12, (-13, 0, 1, 0)), (1.24, (-10, 3, 1, 0)), (1.36, (-HIP, 0, 1, 0)), (1.5, (-HIP, 0, 1, 0))),
    foot_r=curve((0, (HIP, 0, -1, 0)), (.26, (HIP, 0, -1, 0)), (.38, (10.5, 4, 0, 0)), (.48, (13, 0, 0, 0)), (1.02, (13, 0, 0, 0)), (1.14, (10, 3, 0, 0)), (1.26, (HIP, 0, -1, 0)), (1.5, (HIP, 0, -1, 0))),
    grip=curve((0, (-SHOULDER, 55, 29)), (.16, (-22, 53, 31)), (.36, (0, 44, 36)), (.5, (0, 45, 34)), (SLAM, (0, 0, 40)), (.86, (0, 0, 40)), (1.04, (-9, 26, 37)), (1.24, (-22, 52, 31)), (1.5, (-SHOULDER, 55, 29))),
    elev=curve((0, 150), (.16, 145), (.36, 93), (.5, 90), (SLAM, 90), (.86, 90), (1.04, 100), (1.26, 144), (1.5, 150)),
    left=curve((0, 19), (.36, 13), (.5, 13), (SLAM, 34), (.86, 34), (1.1, 22), (1.5, 19)), right=curve((0, 0), (.12, 0), (.3, 1), (.98, 1), (1.18, 0), (1.5, 0)),
    along=curve((0, 14), (.36, 13), (.5, 13), (SLAM, 34), (.86, 34), (1.5, 14)), carry=curve((0, 1), (.16, .9), (.3, 0), (1.12, 0), (1.36, .95), (1.5, 1)),
    arm=curve((0, (6, 9, 14)), (.16, (30, 10, 50)), (.3, (60, 5, 60)), (1.0, (50, 8, 60)), (1.24, (14, 10, 26)), (1.5, (6, 9, 14))),
    pelt=curve((0, 0), (.42, -5), (SLAM, 24), (.72, 14), (1.5, 0)), tail=curve((0, 0), (.42, 4), (SLAM + .03, 40), (.8, 14), (1.5, 0)), flaps=curve((0, 0), (.42, 4), (SLAM, 26), (.8, 6), (1.5, 0)),
    beard=curve((0, 0), (.42, -10), (SLAM, 16), (.76, 2), (1.5, 0)), nape=curve((0, 0), (.4, -2), (SLAM, 40), (.8, 8), (1.5, 0)), trophy=curve((0, 0), (.42, -10), (SLAM + .02, 40), (.8, 8), (1.5, 0)),
)
HURT = dict(
    hip=curve((0, (0, -.5, 0)), (.1, (2, -3, -3)), (.5, (0, -.5, 0))), torso=curve((0, (9, 0, 0)), (.1, (-3, -10, 6)), (.24, (0, -6, 3)), (.5, (9, 0, 0))),
    look=curve((0, (4, 0)), (.09, (-16, -18)), (.24, (-6, -10)), (.5, (4, 0))), arm=curve((0, (6, 9, 14)), (.12, (24, 30, 34)), (.5, (6, 9, 14))),
    elev=curve((0, 150), (.12, 144), (.26, 154), (.5, 150)), flaps=curve((0, 0), (.1, 14), (.5, 0)), beard=curve((0, 0), (.1, 16), (.5, 0)),
    pelt=curve((0, 0), (.12, 10), (.5, 0)), tail=curve((0, 0), (.12, 14), (.5, 0)), nape=curve((0, 0), (.12, 16), (.5, 0)), trophy=curve((0, 0), (.12, 18), (.5, 0)),
)


def keyed(keys):
    return lambda g, t, pose: g.stand(pose, **{k: f(t) for k, f in keys.items()})


# ------------------------------------------------------------------------------------------------ death
FALL = dict(
    drop=curve((0, -.5), (.2, -5), (.42, -9.5), (1.4, -9.5)), tip=curve((0, 0), (.24, -7), (.42, 8), (.62, 38), (.8, 88), (.86, 92), (.93, 87), (1.0, 90), (1.4, 90)),
    lean=curve((0, 9), (.2, -8), (.42, 26), (.62, 22), (.8, 2), (1.4, 0)), look=curve((0, 4), (.2, -24), (.5, 18), (.8, -8), (1.0, 0), (1.4, 0)),
    knees=curve((0, 0), (.2, 18), (.42, 62), (.62, 50), (.82, 6), (1.4, 0)),
    arm_r=curve((0, (6, 9)), (.24, (40, 34)), (.5, (70, 40)), (.8, (146, 34)), (1.0, (141, 38)), (1.4, (141, 38))), arm_l=curve((0, (62, 40)), (.24, (30, 60)), (.5, (20, 50)), (.8, (22, 32)), (1.0, (20, 36)), (1.4, (20, 36))),
    elbow=curve((0, 14), (.4, 50), (.8, 10), (1.4, 8)), turn=curve((0, 0), (.5, 0), (.82, 66), (.95, 72), (1.4, 72)),
    log=curve((0, (-SHOULDER, 55, 29)), (.2, (-26, 56, 26)), (.45, (-42, 38, 26)), (.66, (-52, THICK + 1, 28)), (.74, (-53, THICK + 4, 28)), (.84, (-55, THICK, 28)), (1.4, (-57, THICK, 28))),
    elev=curve((0, 150), (.2, 156), (.45, 164), (.66, 181), (.74, 177), (.84, 180), (1.4, 180)), swing=curve((0, 0), (.3, -4), (.66, -14), (1.4, -18)),
)


def death(g, t, pose):
    """He staggers, the log slides off his shoulder, the knees give way and he falls flat on his face."""
    b = g.b
    f = {k: c(t) for k, c in FALL.items()}
    pose["pelvis"] = {"position": [0, 0, 0]}
    b.aim(pose, "pelvis", pose_rot(f["tip"]))
    b.aim(pose, "torso", pose_rot(f["tip"] + f["lean"], 0, 4 * SIN(min(t, .5), .5)))
    b.aim(pose, "head", pose_rot(f["tip"] + f["look"]) @ pose_rot(yaw=f["turn"]))
    for side, s in (("l", 1), ("r", -1)):
        k = f["knees"] * (1 if side == "l" else .84)
        pose[f"leg_{side}"] = {"rotation": [-k * .5, 0, -s * 5 * min(1, t)]}
        pose[f"shin_{side}"] = {"rotation": [k, 0, 0]}
        pose[f"foot_{side}"] = {"rotation": [-k * .5 + 42 * max(0, (f["tip"] - 30) / 60), 0, 0]}
        skirt(pose, side)
        fw, out = f[f"arm_{side}"]
        pose[f"arm_{side}"] = {"rotation": [-fw, 0, -s * out]}
        pose[f"fore_{side}"] = {"rotation": [-f["elbow"], 0, 0]}
        pose["handL" if s > 0 else "handR"] = {"rotation": [0, 0, 0]}
    if t < .12:         # starts from the way he stands
        start = g.stand({})
        k = t / .12
        for bone in start:
            for ch in ("rotation", "position"):
                a = start[bone].get(ch)
                if a is not None:
                    c = pose.setdefault(bone, {}).get(ch, [0, 0, 0])
                    pose[bone][ch] = [x + (y - x) * k for x, y in zip(a, c)]
    # rest on the ground: feet first, then the belly and the face
    parts = ("foot_l", "foot_r", "shin_l", "shin_r", "torso", "head", "pelvis", "handL", "handR", "fore_l", "fore_r")
    mats = b.model.world_matrices(pose)
    low = min(b.model.lowest_y(mats, n) for n in (parts if t > .5 else parts[:4]))
    p = pose["pelvis"]["position"]
    pose["pelvis"]["position"] = [p[0], p[1] - low - 1.5 * min(1, t), p[2] - 4 * min(1, t)]
    b.aim(pose, "held_log", log_rot(f["elev"], f["swing"]))
    b.put(pose, "held_log", at(*f["log"]))
    wave = math.exp(-3 * max(0, t - .8)) if t > .8 else t / .8
    for bone, a in (("pelt", 20), ("tail", 26), ("nape", 24), ("beard", -10), ("trophy", 14)):
        pose[bone] = {"rotation": [a * wave * (1 if t < .8 else math.cos(18 * (t - .8))), 0, 0]}


# ------------------------------------------------------------------------------------------------ trails and shock waves
def smear(c):
    """Bands of dirty wind with two blue streaks from the painted rings, as in the sprite."""
    out = np.empty((c.h, c.w, 4))
    v = np.floor(c.v * c.h)
    band = np.mod(np.floor(v / 2), 2) == 0
    out[..., :3] = np.where(band[..., None], rgb("7d7386"), rgb("3f3946"))
    out[..., 3] = np.where(band, 165, 120) * (1 - .55 * c.v)
    for at_, col in ((.18, "45bdf5"), (.62, "1695dc")):
        hit = np.abs(c.v - at_) < 1.1 / c.h
        out[hit] = np.append(rgb(col), 215)
    return out


def wave(radius, width, strength, seed):
    """A jagged ring of blue light on the ground."""
    def paint(c):
        x, z = (c.u - .5) * c.w, (c.v - .5) * c.h
        r, a = np.hypot(x, z), np.arctan2(z, x)
        d = np.abs(r + 1.2 * np.sin(a * 9 + seed) - radius)
        out = np.zeros((c.h, c.w, 4))
        for limit, col in ((width, "0b4f96"), (width * .6, "1f9be6"), (width * .3, "9be4ff")):
            out[d < limit] = np.append(rgb(col) * strength, 255)
        return out
    return paint


def shock(kit, prefix, centre, t0, size, frames=5, gap=.055):
    """Rings that run outwards: each is its own picture, wider and fainter, shown one after another."""
    out = {}
    for i in range(frames):
        k = (i + 1) / frames
        name = f"prop_{prefix}{i}"
        half = round(size * (.35 + .65 * k)) + 2
        kit.bone(name, None, centre, render="glow")
        kit.box(name, (centre[0] - half, centre[1] + .2 + .03 * i, centre[2] - half), (2 * half, 0, 2 * half),
                wave(half - 2.4, 3.0 - 1.8 * k, 1 - .35 * (i / (frames - 1)), 1 + i), faces=("up",))
        a, b = t0 + gap * i, t0 + gap * (i + 1.15)
        keys = [(0, 0), (a - .002, 0), (a, .9), (b, 1.03), (b + .002, 0)]
        out[name] = {"scale": {f"{t:.4f}": {"vector": [v, v and 1, v], "easing": "linear"} for t, v in keys}}
    return out


def path(b, t0, t1, n, far, near):
    """Tip and inner point of the log between two times, from the frames just baked."""
    times, frames = zip(*b.frames)
    out = []
    for t in np.linspace(t0, t1, n + 1):
        i = min(int(np.searchsorted(times, t, "right")) - 1, len(times) - 2)
        k = (t - times[i]) / (times[i + 1] - times[i])
        pts = []
        for r in (far, near):
            p = [b.model.point(b.model.world_matrices(frames[j]), "held_log", (BUTT[0], BUTT[1], BUTT[2] - r)) for j in (i, i + 1)]
            pts.append(p[0] + (p[1] - p[0]) * k)
        out.append((t, *(q / S for q in pts)))
    return out


def clips(kit, model):
    g = Giant(model)
    b = g.b
    near = dict(b.near)
    out = {}

    def add(name, animate, length, hz=30, loop=False, **extra):
        worst = [0, 0]

        def frame(t, pose, _):
            g.slip = 0
            animate(g, t, pose)
            worst[:] = max(worst, [g.slip, t])
        out[name] = dict(animation_length=length, bones=b.bake(frame, length, hz, loop, near), **extra)
        if loop:
            out[name]["loop"] = True
        print(f"  {name}: roka do hloda zmanjka {worst[0]:.1f} px (t={worst[1]:.2f})")
        return out[name]

    add("idle", idle, 4.0, 10, True)
    add("walk", walk, TIME, 30, True, stride=STRIDE)
    hit = add("log_swing", keyed(SWING), 1.4)
    trail = path(b, .44, HIT + .02, 12, LOG, 30)
    end = trail[-1][1]
    hit["bones"].update(ribbon(kit, "swing", trail, smear, .22, render="fade"))
    hit["bones"].update(shock(kit, "hit", (0, 0, round(end[2]) + 3), HIT, 17, 4))
    hit["events"] = [dict(t=.36, type="sound", sound="siegius.cut", pitch=.55, volume=1.1),
                     dict(t=HIT, type="hit", id="log_swing", shape="arc", arc=125, radius=6.863, above=3.116, damage=1, knockback=1.1, lift=.18),
                     dict(t=HIT, type="sound", sound="behemoth.whop", volume=1.6),
                     dict(t=HIT, type="camera_shake", forward=4.5, strength=2, radius=16, duration=.4)]
    slam = add("log_slam", keyed(STOMP), 1.5)
    slam["bones"].update(shock(kit, "slam", (0, 0, -20), SLAM, 40, 6))
    slam["events"] = [dict(t=.4, type="sound", sound="siegius.cut", pitch=.5, volume=1.1),
                      dict(t=SLAM, type="hit", id="log_slam", shape="circle", radius=5.2, above=3.116, damage=.6, knockback=2.4, lift=.42),
                      dict(t=SLAM, type="sound", sound="behemoth.whop", volume=1.8, pitch=.8),
                      dict(t=SLAM, type="camera_shake", forward=2.5, strength=2.4, radius=16, duration=.5)]
    add("hurt", keyed(HURT), .5)
    fall = add("death", death, 1.4)
    fall["events"] = [dict(t=0, type="sound", sound="behemoth.die", volume=1.4), dict(t=.8, type="sound", sound="troll.body_fall"),
                      dict(t=.8, type="camera_shake", forward=2.5, strength=.9, radius=20, duration=.6)]
    return out
