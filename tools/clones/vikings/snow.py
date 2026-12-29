"""Snow lying so high under a low ceiling (torch trees, eaves) that a man bumps his head: the commands that sweep it to one layer."""
import sys
sys.path.insert(0, sys.argv[1])
from pot import blk, ids, kind, tree, near
D, _ = tree(near((-484, 71, 205), 4))
for x, y, z in sorted({(a, b, c) for a, b, c in D}):
    b, d = blk(x, y, z)
    if ids.get(b) == "minecraft:snow_layer" and (d & 7) >= 1 and blk(x, y + 2, z)[0] and kind(x, y + 2, z) not in "od":
        print(f"setblock {x} {y} {z} minecraft:snow_layer 0")
