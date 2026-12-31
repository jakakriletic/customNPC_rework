"""Frostholt's protected timber plot and slow work schedule."""

from pathlib import Path

CENTER = [-1004, -608]
PLOT = [-953, -636, -932, -620]


def protect(recipe):
    # Woods.look scans a square. Only points inside the estate are filtered.
    x, z = CENTER
    recipe.update(land=[x - 72, z - 72, x + 72, z + 72], wood=PLOT, groves=[CENTER])


def schedule(source):
    if b"function frostholtShift(" in source:
        return source
    code = Path(__file__).with_name("shift.js").read_bytes()
    marker = b" function tick(e) {"
    call = b"    s.now = now;" if b"    s.now = now;" in source else b"  s.now = now;"
    assert source.count(marker) == source.count(call) == 1
    return source.replace(marker, code + b"\n" + marker).replace(
        call, call + b"\n  if (s.c && s.c.town === 'fh') { frostholtShift(npc, now); }"
    )


def plant(world, ground, blocks, x0, z0):
    """Three rows outside the forest. Decayable needles allow felling and replanting."""
    for i, x in enumerate(range(-951, -932, 6)):
        for j, z in enumerate(range(-634, -621, 6)):
            g = ground(x, z)
            top = g + 6 + (i + j) % 3
            assert blocks[g, z - z0, x - x0] == 2

            def put(b, a, y, c):
                assert (a, y, c) not in world.c and blocks[y, c - z0, a - x0] in (0, 78)
                world.put(b, a, y, c)

            for y in range(g + 1, top + 1):
                put("log 1", x, y, z)
            for k, radius in [(-3, 2), (-2, 1), (-1, 2), (0, 1), (1, 0)]:
                for a in range(-radius, radius + 1):
                    for c in range(-radius, radius + 1):
                        if a or c or k > 0:
                            put("leaves 1", x + a, top + k, z + c)
            put("snow_layer", x, top + 2, z)
