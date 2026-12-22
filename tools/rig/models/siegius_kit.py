"""Painted voxels for the Siegius pair: boxes and extruded silhouettes painted texel by texel.

Coordinates are Bedrock ones (1 unit = 1 model pixel = 1 texel, Y up, the creature faces -Z, x < 0 is ITS
RIGHT side).  Every texel is coloured from the place it sits on in the model, so a pattern runs across
neighbouring boxes without seams.  Colours come only from short hand-picked ramps (Material), which keeps
the plain Minecraft look: no gradients, no photo noise.

A bone may ask for a render mode (JSON key "render", see GeoMesh.java):
    glow   full bright, opaque                      (crystal, eyes)
    add    full bright, added to the background     (magic trails)
    flare  as add, but always turned to the camera  (halo round the crystal)
    fade   ordinary light, translucent              (motion blur)
"""
import json
import math

import numpy as np
from PIL import Image

FACES = ("north", "south", "east", "west", "up", "down")
# Face -> texel axes in Bedrock space: (corner, direction of +u, direction of +v, outward normal), each
# corner in 0..1 of the box.  The same table as render.py/GeoMesh.java with x mirrored back.
AXES = {
    "north": ((0, 1, 0), (1, 0, 0), (0, -1, 0), (0, 0, -1)),
    "south": ((1, 1, 1), (-1, 0, 0), (0, -1, 0), (0, 0, 1)),
    "east": ((0, 1, 1), (0, 0, -1), (0, -1, 0), (-1, 0, 0)),
    "west": ((1, 1, 0), (0, 0, 1), (0, -1, 0), (1, 0, 0)),
    "up": ((1, 1, 0), (-1, 0, 0), (0, 0, 1), (0, 1, 0)),
    "down": ((1, 0, 1), (-1, 0, 0), (0, 0, -1), (0, -1, 0)),
}


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


def hash3(p, seed=0):
    """Repeatable noise in -1..1, one value per whole model pixel."""
    q = np.atleast_2d(np.floor(np.asarray(p) + 1e-4)).astype(np.int64).astype(np.uint32).astype(np.uint64)
    m = np.uint64(0xFFFFFFFF)
    n = (q[..., 0] * np.uint64(374761393) + q[..., 1] * np.uint64(668265263)
         + q[..., 2] * np.uint64(2246822519) + np.uint64(seed * 1274126177)) & m
    n = ((n ^ (n >> np.uint64(13))) * np.uint64(1274126177)) & m
    n = (n ^ (n >> np.uint64(16))).astype(np.int64)
    if np.ndim(p) == 1:
        n = n[0]
    return ((n & 0xFFFF) / 32767.5) - 1


class Material:
    """A ramp of 4-7 colours, dark to light.  base picks the usual shade (0..1)."""

    def __init__(self, ramp, base=.55, noise=.10, grain=None, light=.20, edge=.13, alpha=255):
        self.ramp = np.array([rgb(c) for c in ramp.split()])
        self.base, self.noise, self.grain = base, noise, grain
        self.light, self.edge, self.alpha = light, edge, alpha

    def colour(self, p, off):
        p = np.asarray(p, float)
        if self.grain:      # streaks along one axis: the noise ignores that axis
            q = p.copy()
            i = "xyz".index(self.grain)
            q[..., i] = np.floor(q[..., i] / 7) * 7
            n = hash3(q, 5) * .75 + hash3(p, 9) * .25
        else:
            n = hash3(p, 7)
        v = self.base + off + n * self.noise
        idx = np.clip((v * len(self.ramp)).astype(int), 0, len(self.ramp) - 1)
        out = np.empty(idx.shape + (4,))
        out[..., :3] = self.ramp[idx]
        out[..., 3] = self.alpha
        return out

    def __call__(self, c):
        return self.colour(c.p, c.shade(self.light, self.edge))


class Face:
    """What a painter sees: texel centres p (just under the surface), the face name and its size."""

    def __init__(self, face, lo, size, w, h):
        self.face, self.w, self.h, self.lo, self.size = face, w, h, lo, size
        corner, du, dv, normal = (np.array(a, float) for a in AXES[face])
        self.u, self.v = np.meshgrid((np.arange(w) + .5) / w, (np.arange(h) + .5) / h)
        rel = corner + self.u[..., None] * du + self.v[..., None] * dv
        self.surface = lo + rel * size
        self.p = self.surface - normal * np.minimum(.5, size / 2)
        self.normal = normal

    def shade(self, light, edge):
        """Light from above, a bright top edge and a darker outline: the usual hand-drawn box shading."""
        if self.face == "up":
            off = np.full((self.h, self.w), .16)
        elif self.face == "down":
            off = np.full((self.h, self.w), -.32)
        else:
            off = light * (.5 - self.v) - (.05 if self.face in ("east", "west") else 0)
            if self.h > 2:
                off[0] += edge
                off[-1] -= edge
        if self.w > 3 and self.h > 2:
            off[:, 0] -= edge * .6
            off[:, -1] -= edge * .6
        return off


def inside(poly, x, y):
    """Point in polygon (even-odd), vectorised."""
    hit = np.zeros(np.shape(x), bool)
    n = len(poly)
    for i in range(n):
        (x0, y0), (x1, y1) = poly[i], poly[(i + 1) % n]
        if y0 == y1:
            continue
        hit ^= ((y0 > y) != (y1 > y)) & (x < (x1 - x0) * (y - y0) / (y1 - y0) + x0)
    return hit


class Kit:
    def __init__(self, key, width=256, skin=False, scale=1):
        """scale: the drawing is enlarged so many times when saved (a giant drawn at a man's size keeps
        the calm big texels of a man)."""
        self.key, self.width, self.scale = key, width, scale
        self.bones, self.index = [], {}
        self.jobs = []
        self.skin = np.zeros((64, 64, 4), np.uint8) if skin else None

    def bone(self, name, parent=None, pivot=(0, 0, 0), rotation=None, render=None):
        b = {"name": name, "pivot": [round(float(v), 3) for v in pivot]}
        if parent:
            b["parent"] = parent
        if rotation:
            b["rotation"] = list(rotation)
        if render:
            b["render"] = render
        b["cubes"] = []
        self.bones.append(b)
        self.index[name] = b
        return name

    def box(self, bone, lo, size, paint, rot=None, pivot=None, faces=FACES, skin=None, density=1.0):
        lo, size = np.array(lo, float), np.array(size, float)
        cube = {"origin": [round(float(v), 3) for v in lo], "size": [round(float(v), 3) for v in size]}
        if rot is not None and any(abs(r) > 1e-6 for r in rot):
            cube["rotation"] = [round(float(v), 3) for v in rot]
            cube["pivot"] = [round(float(v), 3) for v in (lo + size / 2 if pivot is None else pivot)]
        cube["uv"] = {}
        dims = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}
        for face in faces:
            w, h = (max(1, int(round(size[a] * density))) for a in dims[face])
            img = np.clip(paint(Face(face, lo, size, w, h)), 0, 255).astype(np.uint8)
            if not img[..., 3].any():
                continue
            self.jobs.append((img, cube["uv"], face, skin))
        if skin:
            u, v, w, h, d = skin
            self.jobs = [(i, c, f, (box_uv(u, v, w, h, d)[f] if c is cube["uv"] else s)) for i, c, f, s in self.jobs]
        self.index[bone]["cubes"].append(cube)
        return cube

    def rod(self, bone, a, b, w, paint, d=None, twist=0, density=1.0, over=0):
        """A box from point a to point b (its +y axis), w wide."""
        a, b = np.array(a, float), np.array(b, float)
        n = np.linalg.norm(b - a)
        dx, dy, dz = (b - a) / n
        d = w if d is None else d
        rx = -math.asin(max(-1, min(1, dz)))
        rz = math.atan2(dx, dy)
        lo = a - np.array([w / 2, over, d / 2])
        rot = (math.degrees(rx), 0, math.degrees(rz))
        if twist:       # turn about its own axis first
            m = rotation(rot) @ rotation((0, twist, 0))
            rot = angles(m)
        return self.box(bone, lo, (w, n + 2 * over, d), paint, rot=rot, pivot=a, density=density)

    def plate(self, bone, layers, axes, span, shape=None, light=.16, rot=None, pivot=None, detail=None):
        """Extrude a drawing.  layers: [(polygon or test(a, b), Material)], later ones on top; axes "zy"
        means a drawing in the z-y plane, extruded along x.  span: (lo, hi) along the third axis or a
        function of (a, b) returning it.  Whole pixels only, so it looks like a Minecraft item."""
        ia, ib = "xyz".index(axes[0]), "xyz".index(axes[1])
        it = 3 - ia - ib
        a0, a1, b0, b1 = shape or bounds(layers)
        A, B = np.meshgrid(np.arange(a0, a1) + .5, np.arange(b0, b1) + .5)
        grid = np.full(A.shape, -1)
        for i, (area, _) in enumerate(layers):
            grid[area(A, B) if callable(area) else inside(area, A, B)] = i
        cells = {}
        for r, c in zip(*np.nonzero(grid >= 0)):
            cells[(c + a0, r + b0)] = grid[r, c]
        const = not callable(span)
        off = {}
        for (a, b), i in cells.items():
            o = 0
            if cells.get((a, b + 1), -1) != i:
                o += light
            if cells.get((a, b - 1), -1) != i:
                o -= light
            if (a - 1, b) not in cells or (a + 1, b) not in cells:
                o -= light * .5
            off[(a, b)] = o

        def paint(c):
            out = np.zeros((c.h, c.w, 4))
            side = {"up": .10, "down": -.25}.get(c.face, 0) if c.normal[it] == 0 else 0
            for v in range(c.h):
                for u in range(c.w):
                    p = c.p[v, u]
                    k = (math.floor(p[ia] + 1e-4), math.floor(p[ib] + 1e-4))
                    if k not in cells:
                        k = min(cells, key=lambda q: (q[0] - k[0]) ** 2 + (q[1] - k[1]) ** 2)
                    mat = layers[cells[k]][1]
                    o = off[k] if c.normal[it] != 0 else side - .04
                    if detail:
                        o += detail(p[ia], p[ib])
                    out[v, u] = mat.colour(p, np.array(o))
            return out

        for a, b, w, h in rectangles(cells, None if const else span):
            lo, size = np.zeros(3), np.zeros(3)
            s = span if const else span(a + w / 2, b + h / 2)
            lo[ia], lo[ib], lo[it] = a, b, min(s)
            size[ia], size[ib], size[it] = w, h, abs(s[1] - s[0])
            self.box(bone, lo, size, paint, rot=rot, pivot=pivot)
        return cells

    def card(self, bone, cells, axes, at, rot=None, pivot=None, density=1.0):
        """A single flat picture with holes: cells {(a, b): rgba}, drawn on a plane (fringes, hair)."""
        ia, ib = "xyz".index(axes[0]), "xyz".index(axes[1])
        it = 3 - ia - ib
        a0, a1 = min(k[0] for k in cells), max(k[0] for k in cells) + 1
        b0, b1 = min(k[1] for k in cells), max(k[1] for k in cells) + 1

        def paint(c):
            out = np.zeros((c.h, c.w, 4))
            for v in range(c.h):
                for u in range(c.w):
                    k = (math.floor(c.p[v, u, ia] + 1e-4), math.floor(c.p[v, u, ib] + 1e-4))
                    if k in cells:
                        out[v, u] = cells[k]
            return out

        lo, size = np.zeros(3), np.zeros(3)
        lo[ia], lo[ib], lo[it] = a0, b0, at
        size[ia], size[ib] = a1 - a0, b1 - b0
        face = {0: "west", 1: "up", 2: "north"}[it]
        self.box(bone, lo, size, paint, rot=rot, pivot=pivot, faces=(face,), density=density)

    def save(self, geo_path, tex_path, visible=(8, 6, 1.5)):
        """Packs the painted faces (equal pictures share a place) and writes the model and its texture."""
        W = self.width
        place = {}
        base = 64 if self.skin is not None else 0
        order = sorted({(i.shape[0], i.shape[1], i.tobytes()) for i, _, _, s in self.jobs if s is None},
                       key=lambda k: (-k[0], -k[1], k[2]))
        x, y, row = (64 if base else 0), 0, 0
        for h, w, data in order:
            left = 64 if y < base else 0
            if x + w > W:
                y, x, row = y + row, (64 if y + row < base else 0), 0
            place[(h, w, data)] = (x, y)
            x += w
            row = max(row, h)
        H = 1 << math.ceil(math.log2(max(y + row, base, 16)))
        tex = np.zeros((H, W, 4), np.uint8)
        for (h, w, data), (px, py) in place.items():
            tex[py:py + h, px:px + w] = np.frombuffer(data, np.uint8).reshape(h, w, 4)
        for img, uv, face, skin in self.jobs:
            if skin is None:
                px, py = place[(img.shape[0], img.shape[1], img.tobytes())]
                uv[face] = {"uv": [px, py], "uv_size": [img.shape[1], img.shape[0]]}
            else:
                u, v, w, h = skin
                self.skin[v:v + h, u:u + w] = img
                uv[face] = {"uv": [u, v], "uv_size": [w, h]}
        if self.skin is not None:
            tex[:64, :64] = self.skin
        for b in self.bones:
            for part in [b] + b["cubes"]:
                for what in ("pivot", "origin", "size"):
                    if what in part:
                        part[what] = [round(v * self.scale, 3) for v in part[what]]
            if not b["cubes"]:
                del b["cubes"]
        geo = {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": f"geometry.{self.key}", "texture_width": W, "texture_height": H,
                            "visible_bounds_width": visible[0], "visible_bounds_height": visible[1],
                            "visible_bounds_offset": [0, visible[2], 0]},
            "bones": self.bones}]}
        text = json.dumps(geo, separators=(",", ":")).replace('{"name"', '\n{"name"').replace('{"origin"', '\n {"origin"')
        geo_path.write_text(text + "\n", encoding="utf-8", newline="\n")
        Image.fromarray(tex, "RGBA").save(tex_path)
        n = sum(len(b.get("cubes", ())) for b in self.bones)
        print(f"{self.key}: {len(self.bones)} kosti, {n} kock, tekstura {W}x{H}, geo {len(text) // 1024} KB")


def box_uv(u, v, w, h, d):
    """Java/Bedrock box UV of a player skin part."""
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "east": (u, v + d, d, h),
            "north": (u + d, v + d, w, h), "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}


def bounds(layers):
    pts = np.array([p for area, _ in layers if not callable(area) for p in area])
    return (math.floor(pts[:, 0].min()), math.ceil(pts[:, 0].max()),
            math.floor(pts[:, 1].min()), math.ceil(pts[:, 1].max()))


def rectangles(cells, span=None):
    """Cover the drawing with few rectangles; cells of one rectangle share the same extrusion."""
    left = dict(cells)
    out = []
    key = (lambda a, b: tuple(np.round(span(a + .5, b + .5), 3))) if span else (lambda a, b: 0)
    for b in sorted({k[1] for k in cells}):
        for a in sorted(k[0] for k in cells if k[1] == b):
            if (a, b) not in left:
                continue
            k = key(a, b)
            w = 1
            while (a + w, b) in left and key(a + w, b) == k:
                w += 1
            h = 1
            while all((a + i, b + h) in left and key(a + i, b + h) == k for i in range(w)):
                h += 1
            for i in range(w):
                for j in range(h):
                    del left[(a + i, b + j)]
            out.append((a, b, w, h))
    return out


# ------------------------------------------------------------------ rotations (Bedrock numbers, as in files)
def rotation(r):
    """3x3 matrix of file angles (degrees) in Gecko space, as rig.euler_zyx([-x, -y, z])."""
    x, y, z = math.radians(-r[0]), math.radians(-r[1]), math.radians(r[2])
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return np.array([[cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx],
                     [sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx],
                     [-sy, cy * sx, cy * cx]])


def angles(m, near=None):
    """File angles of a 3x3 Gecko matrix; near: the equal triple closest to these angles."""
    y = math.asin(max(-1, min(1, -m[2, 0])))
    x, z = math.atan2(m[2, 1], m[2, 2]), math.atan2(m[1, 0], m[0, 0])
    first = np.degrees([-x, -y, z])
    if near is None:
        return first
    near = np.asarray(near, float)
    best = None
    for cand in (first, np.array([first[0] + 180, 180 - first[1], first[2] + 180])):
        cand = cand - 360 * np.round((cand - near) / 360)
        d = np.abs(cand - near).sum()
        if best is None or d < best[0]:
            best = (d, cand)
    return best[1]
