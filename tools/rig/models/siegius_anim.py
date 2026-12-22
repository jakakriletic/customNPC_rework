"""Animation by meaning, baked to key frames: an animator function gives body lean, arm angles and WORLD
directions of staff and shield; Baker turns them into bone rotations with the model's own matrices."""
import math

import numpy as np

from siegius_kit import angles, rotation


def curve(*keys):
    """Smooth track through (time, value) keys (monotone cubic: no overshoot); value may be a tuple."""
    ts = np.array([k[0] for k in keys], float)
    vs = np.array([np.atleast_1d(k[1]) for k in keys], float)
    h = np.diff(ts)
    d = np.diff(vs, axis=0) / h[:, None]
    m = np.zeros_like(vs)
    for i in range(1, len(ts) - 1):
        for j in range(vs.shape[1]):
            a, b = d[i - 1, j], d[i, j]
            if a * b > 0:
                w1, w2 = 2 * h[i] + h[i - 1], h[i] + 2 * h[i - 1]
                m[i, j] = (w1 + w2) / (w1 / a + w2 / b)

    def at(t):
        t = min(max(t, ts[0]), ts[-1])
        i = min(int(np.searchsorted(ts, t, "right")) - 1, len(ts) - 2)
        s = (t - ts[i]) / h[i]
        v = ((1 + 2 * s) * (1 - s) ** 2 * vs[i] + s * (1 - s) ** 2 * h[i] * m[i]
             + s * s * (3 - 2 * s) * vs[i + 1] + s * s * (s - 1) * h[i] * m[i + 1])
        return float(v[0]) if len(v) == 1 else v
    return at


def direction(right, up, forward):
    """Unit vector in the model's (Gecko) frame."""
    v = np.array([right, up, -forward], float)
    return v / np.linalg.norm(v)


def turn_to(v, frm=(0, 1, 0)):
    """The shortest rotation taking frm to v."""
    a, b = np.array(frm, float), np.asarray(v, float)
    c = np.cross(a, b)
    s, co = np.linalg.norm(c), float(a @ b)
    if s < 1e-9:
        return np.eye(3)
    k = c / s
    K = np.array([[0, -k[2], k[1]], [k[2], 0, -k[0]], [-k[1], k[0], 0]])
    return np.eye(3) + s * K + (1 - co) * K @ K


class Baker:
    def __init__(self, model):
        self.model = model
        self.near = {}

    def world(self, pose, bone):
        return self.model.world_matrices(pose)[bone]

    def aim(self, pose, bone, world_rot):
        """Sets the bone's rotation so that it stands as world_rot (3x3), whatever its parents do."""
        parent = self.model.bones[bone].parent
        rp = self.world(pose, parent)[:3, :3] if parent else np.eye(3)
        rp = rp / np.linalg.norm(rp, axis=0)
        a = angles(rp.T @ world_rot, self.near.get(bone, (0, 0, 0)))
        self.near[bone] = a
        pose.setdefault(bone, {})["rotation"] = list(a)

    def put(self, pose, bone, world_point):
        """Moves the bone so that its pivot lies at a world point (Gecko pixels)."""
        b = self.model.bones[bone]
        mp = self.world(pose, b.parent) if b.parent else np.eye(4)
        p = (np.linalg.inv(mp) @ np.append(world_point, 1))[:3] - b.pivot
        pose.setdefault(bone, {})["position"] = [-p[0], p[1], p[2]]

    def bake(self, animate, length, hz=30, loop=False, near=None):
        """animate(t, pose, baker) fills pose; returns the clip's bones with redundant keys left out."""
        self.near = dict(near or {})
        n = int(round(length * hz))
        times = [length * i / n for i in range(n + 1)]
        frames = []
        for t in times:
            pose = {}
            animate(0 if loop and t == times[-1] else t, pose, self)
            frames.append(pose)
        self.frames = list(zip(times, frames))
        return tracks(times, frames)


REST = {"rotation": (0, 0, 0), "position": (0, 0, 0), "scale": (1, 1, 1)}
TOLERANCE = {"rotation": .35, "position": .03, "scale": .01}


def tracks(times, frames):
    names = {}
    for f in frames:
        for bone, channels in f.items():
            for ch in channels:
                names.setdefault(bone, set()).add(ch)
    out = {}
    for bone in names:
        for ch in sorted(names[bone]):
            vals = np.array([f.get(bone, {}).get(ch, REST[ch]) for f in frames], float)
            keep = thin(np.array(times), vals, TOLERANCE[ch])
            out.setdefault(bone, {})[ch] = {
                f"{times[i]:.4f}".rstrip("0").rstrip(".") or "0": {"vector": [round(float(v), 3) for v in vals[i]],
                                                                   "easing": "linear"} for i in keep}
    return out


def thin(ts, vs, tol):
    """Douglas-Peucker on a sampled track: the fewest linear keys within tol."""
    keep = {0, len(ts) - 1}
    stack = [(0, len(ts) - 1)]
    while stack:
        a, b = stack.pop()
        if b - a < 2:
            continue
        k = (ts[a + 1:b] - ts[a]) / (ts[b] - ts[a])
        err = np.abs(vs[a + 1:b] - (vs[a] + (vs[b] - vs[a]) * k[:, None])).max(axis=1)
        i = int(err.argmax())
        if err[i] > tol:
            m = a + 1 + i
            keep.add(m)
            stack += [(a, m), (m, b)]
    if len(keep) == 2 and np.abs(vs[0] - vs[-1]).max() < 1e-6:
        return [0]
    return sorted(keep)


def ribbon(kit, prefix, path, paint, fade, tail=.08, render="add"):
    """A trail in the air.  path: [(time, tip point, inner point)] in Gecko pixels.  One prop_ bone per piece:
    it appears when the tip has passed and shrinks towards the tip's line until it is gone, so the trail
    is a crescent, wide at the head and thin at the tail.  Returns the clip tracks of those bones."""
    out = {}
    for i, ((t0, a0, b0), (t1, a1, b1)) in enumerate(zip(path, path[1:])):
        mid, step = (a0 + a1) / 2, a1 - a0
        n = np.linalg.norm(step)
        if n < .4:
            continue
        x = step / n
        inner = (b0 + b1) / 2 - mid
        inner -= x * (inner @ x)
        w = np.linalg.norm(inner)
        y = -inner / w
        rot = angles(np.column_stack([x, y, np.cross(x, y)]))
        name = f"prop_{prefix}{i}"
        at = np.array([-mid[0], mid[1], mid[2]])
        kit.bone(name, None, at, rotation=[round(float(v), 3) for v in rot], render=render)
        kit.box(name, (at[0] - n * .505, at[1] - w, at[2]), (n * 1.01, w, 0), paint, faces=("north",))
        keys = {}
        if t1 > .001:
            keys["0"] = [0, 0, 0]
            keys[f"{t1 - .0011:.4f}"] = [0, 0, 0]
        for k in range(5):
            s = 1 - k / 4
            keys[f"{t1 + fade * k / 4:.4f}"] = [1, max(tail, s ** 1.3), 1] if k < 4 else [0, 0, 0]
        out[name] = {"scale": {t: {"vector": [round(v, 3) for v in vec], "easing": "linear"} for t, vec in keys.items()}}
    return out


def pose_rot(pitch=0, yaw=0, roll=0):
    """World rotation: pitch > 0 leans forward, yaw > 0 turns to its left, roll > 0 tips to its left."""
    return rotation((0, 0, 0)) @ _y(yaw) @ _x(-pitch) @ _z(roll)


def _x(a):
    a = math.radians(a)
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def _y(a):
    a = math.radians(a)
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def _z(a):
    a = math.radians(a)
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])
