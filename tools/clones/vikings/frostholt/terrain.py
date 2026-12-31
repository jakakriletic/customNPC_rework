import struct
import zlib

import numpy as np


def rd(d):
    p = [0]

    def u(f):
        n = struct.calcsize(">" + f)
        v = struct.unpack(">" + f, d[p[0] : p[0] + n])[0]
        p[0] += n
        return v

    def s():
        n = u("H")
        v = d[p[0] : p[0] + n].decode("utf-8", "replace")
        p[0] += n
        return v

    def t(k):
        if k in (1, 2, 3, 4, 5, 6):
            return u(" bhiqfd"[k])
        if k == 7:
            n = u("i")
            v = np.frombuffer(d, np.uint8, n, p[0])
            p[0] += n
            return v
        if k == 8:
            return s()
        if k == 9:
            e = u("b")
            n = u("i")
            return [t(e) for _ in range(n)]
        if k == 10:
            o = {}
            while 1:
                e = u("b")
                if e == 0:
                    return o
                n = s()
                o[n] = t(e)
        if k == 11:
            n = u("i")
            v = np.frombuffer(d, ">i4", n, p[0])
            p[0] += 4 * n
            return v
        if k == 12:
            n = u("i")
            v = np.frombuffer(d, ">i8", n, p[0])
            p[0] += 8 * n
            return v

    e = u("b")
    s()
    return t(e)


R = {}


def chunk(w, cx, cz):
    k = (w, cx >> 5, cz >> 5)
    if k not in R:
        try:
            R[k] = open(w + "/region/r.%d.%d.mca" % k[1:], "rb").read()
        except OSError:
            R[k] = b""
    d = R[k]
    if not d:
        return None
    i = 4 * ((cx & 31) + (cz & 31) * 32)
    o = int.from_bytes(d[i : i + 3], "big") * 4096
    if o == 0:
        return None
    n = int.from_bytes(d[o : o + 4], "big")
    return rd(zlib.decompress(d[o + 5 : o + 4 + n]))["Level"]


def nib(a):
    b = np.empty(4096, np.uint8)
    b[0::2] = a & 15
    b[1::2] = a >> 4
    return b


def area(w, x0, z0, x1, z1):
    A = np.zeros((256, z1 - z0 + 1, x1 - x0 + 1), np.uint16)
    M = np.zeros_like(A, np.uint8)
    T = []
    for cx in range(x0 >> 4, (x1 >> 4) + 1):
        for cz in range(z0 >> 4, (z1 >> 4) + 1):
            c = chunk(w, cx, cz)
            if c is None:
                continue
            T += [t for t in c.get("TileEntities", [])]
            for s in c["Sections"]:
                if not 0 <= s["Y"] < 16:
                    continue
                b = s["Blocks"].astype(np.uint16)
                if "Add" in s:
                    b = b | nib(s["Add"]).astype(np.uint16) << 8
                b = b.reshape(16, 16, 16)
                m = nib(s["Data"]).reshape(16, 16, 16)
                y = s["Y"] * 16
                ax, az = max(x0, cx * 16), max(z0, cz * 16)
                bx, bz = min(x1, cx * 16 + 15), min(z1, cz * 16 + 15)
                A[y : y + 16, az - z0 : bz - z0 + 1, ax - x0 : bx - x0 + 1] = b[
                    :, az - cz * 16 : bz - cz * 16 + 1, ax - cx * 16 : bx - cx * 16 + 1
                ]
                M[y : y + 16, az - z0 : bz - z0 + 1, ax - x0 : bx - x0 + 1] = m[
                    :, az - cz * 16 : bz - cz * 16 + 1, ax - cx * 16 : bx - cx * 16 + 1
                ]
    return A, M, T


# nad tlemi: zrak, listje, les, trava, roze, sneg, trte
SOFT = [0, 18, 161, 17, 162, 31, 32, 37, 38, 39, 40, 78, 106, 175, 6, 59, 83, 127]


def ground(A):
    S = ~np.isin(A, SOFT)
    return 255 - np.argmax(S[::-1], axis=0)
