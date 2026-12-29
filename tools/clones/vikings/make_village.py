"""The village of the Vikings for M47: its land, leaders, thralls, herds, fields, mine and buildings as one file, and the leaders themselves.
make_village.py <cast.txt> <snow.txt> <out dir>   ->  village/vikings.json, characters/*.json, realm/vikings.json"""
import json, os, re, sys

cast, snow, out = sys.argv[1:4]
for d in ("villages", "characters", "realm"):
    os.makedirs(os.path.join(out, d), exist_ok=True)


def write(p, o):
    with open(os.path.join(out, p), "w", encoding="utf8", newline="\n") as f:
        json.dump(o, f, ensure_ascii=False, indent=1 if "characters" in p or "realm" in p else None)


class Draw:
    """Blocks in the world by place; the later one wins. Metas are those of 1.12."""
    def __init__(self): self.c = {}
    def put(self, b, x, y, z): self.c[(x, y, z)] = b
    def box(self, b, x0, y0, z0, x1, y1, z1):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1): self.put(b, x, y, z)
    def cut(self, *a):
        for k in [k for k in self.c if a[0] <= k[0] <= a[3] and a[1] <= k[1] <= a[4] and a[2] <= k[2] <= a[5]]: del self.c[k]
    def work(self, name):
        pal = sorted(set(self.c.values()))
        return {"name": name, "palette": [p if " " in p else p + " 0" for p in pal], "cells": [[pal.index(b), *k] for k, b in sorted(self.c.items(), key=lambda q: (q[0][1], q[0][0], q[0][2]))]}


PL, DK, COB = "planks 1", "planks 5", "cobblestone"
LY, LX, LZ = "log 1", "log 5", "log 9"
RN, RS = "dark_oak_stairs 2", "dark_oak_stairs 3"   # climbing to the south, to the north


def longhouse(x0, z0, y):
    """13 by 9, the door to the east, a stove in the middle, ten beds with their heads to the long walls."""
    d, x1, z1 = Draw(), x0 + 12, z0 + 8
    zm = z0 + 4
    d.box(COB, x0, y - 1, z0, x1, y - 1, z1)
    d.box(PL, x0 + 1, y - 1, z0 + 1, x1 - 1, y - 1, z1 - 1)
    for z in (z0, z1):
        d.box(COB, x0, y, z, x1, y, z); d.box(PL, x0, y + 1, z, x1, y + 2, z)
        for x in range(x0, x1 + 1, 4): d.box(LY, x, y, z, x, y + 2, z)
        d.box(LX, x0, y + 3, z, x1, y + 3, z)
        for x in (x0 + 2, x0 + 6, x0 + 10): d.put("spruce_fence", x, y + 1, z)
    for x in (x0, x1):
        d.box(COB, x, y, z0 + 1, x, y, z1 - 1); d.box(PL, x, y + 1, z0 + 1, x, y + 3, z1 - 1)
        for i in range(1, 4): d.box(PL, x, y + 3 + i, z0 + i, x, y + 3 + i, z1 - i)
        d.box(LY, x, y, zm - 2, x, y + 3, zm - 2); d.box(LY, x, y, zm + 2, x, y + 3, zm + 2)
        d.put("spruce_fence", x, y + 5, zm)
    # The roof stands out one block all round and ends in crossed boards.
    for x in range(x0 - 1, x1 + 2):
        for i in range(5):
            d.put(RN, x, y + 2 + i, z0 - 1 + i) if i else d.put(RN, x, y + 2, z0 - 1)
            d.put(RS, x, y + 2 + i, z1 + 1 - i)
        d.put(DK, x, y + 7, zm)
        d.put("wooden_slab 5", x, y + 8, zm)
    d.box(LX, x0, y + 3, z0, x1, y + 3, z0); d.box(LX, x0, y + 3, z1, x1, y + 3, z1)
    for x in (x0 - 1, x1 + 1):
        d.put("dark_oak_fence", x, y + 8, zm - 1); d.put("dark_oak_fence", x, y + 8, zm + 1); d.put("dark_oak_fence", x, y + 9, zm - 1); d.put("dark_oak_fence", x, y + 9, zm + 1)
    # Door, stove with its chimney, beds, light.
    d.put("spruce_door 2", x1, y, zm); d.put("spruce_door 8", x1, y + 1, zm)
    d.put("furnace 4", x0 + 5, y, zm); d.put("furnace 5", x0 + 7, y, zm); d.box(COB, x0 + 6, y, zm, x0 + 6, y + 9, zm)
    for i in range(5):
        x = x0 + 1 + i * 2 + (1 if i > 2 else 0)
        d.put("bed 2", x, y, z0 + 2); d.put("bed 10", x, y, z0 + 1)
        d.put("bed 0", x, y, z1 - 2); d.put("bed 8", x, y, z1 - 1)
    d.put("crafting_table", x0 + 6, y, z0 + 1); d.put("bookshelf", x0 + 6, y, z1 - 1)
    for x in (x0 + 2, x0 + 10):
        d.put("torch 3", x, y + 2, z0 + 1); d.put("torch 4", x, y + 2, z1 - 1)
    for z in (zm - 1, zm + 1): d.put("torch 1", x1 + 1, y + 1, z); d.put("torch 2", x1 - 1, y + 2, z)
    return d.work("the thralls' longhouse")


def granary(x0, z0, y):
    """A store on posts, out of reach of mice and wet, with steps on the west side."""
    d, x1, z1 = Draw(), x0 + 4, z0 + 4
    zm = z0 + 2
    for x in (x0, x1):
        for z in (z0, z1): d.box(LY, x, y, z, x, y + 4, z)
    d.box("spruce_fence", x0 + 2, y, z0, x0 + 2, y, z0); d.put("spruce_fence", x0 + 2, y, z1); d.put("spruce_fence", x1, y, zm)
    d.box(PL, x0, y + 1, z0, x1, y + 1, z1)
    for x in (x0, x1):
        for z in (z0, z1): d.box(LY, x, y, z, x, y + 4, z)
    for x in (x0, x1): d.box(PL, x, y + 2, z0 + 1, x, y + 4, z1 - 1)
    for z in (z0, z1): d.box(PL, x0 + 1, y + 2, z, x1 - 1, y + 4, z)
    d.put("spruce_door 0", x0, y + 2, zm); d.put("spruce_door 8", x0, y + 3, zm)
    d.put("spruce_stairs 0", x0 - 1, y + 1, zm); d.put("spruce_stairs 0", x0 - 2, y, zm); d.put(PL, x0 - 1, y, zm)
    for x in range(x0 - 1, x1 + 2):
        for i in range(3):
            d.put(RN, x, y + 4 + i, z0 - 1 + i); d.put(RS, x, y + 4 + i, z1 + 1 - i)
        d.put(DK, x, y + 7, zm)
    for x in (x0, x1): d.box(PL, x, y + 5, z0 + 1, x, y + 5, z1 - 1); d.put(PL, x, y + 6, zm)
    d.put("hay_block", x1 - 1, y + 2, z0 + 1); d.put("hay_block", x1 - 1, y + 3, z0 + 1); d.put("hay_block", x1 - 1, y + 2, z1 - 1)
    d.put("torch 2", x1 - 1, y + 3, zm)
    return d.work("the granary")


def tower(x0, z0, y):
    """Five by five, looking out over the fjord; a ladder inside, a fire basket under the roof."""
    d, x1, z1 = Draw(), x0 + 4, z0 + 4
    xm, zm = x0 + 2, z0 + 2
    d.box(COB, x0, y - 3, z0, x1, y - 1, z1)
    for h in range(0, 9):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                e = (x in (x0, x1)) + (z in (z0, z1))
                if e == 2: d.put(LY, x, y + h, z)
                elif e == 1: d.put(COB if h < 3 else PL, x, y + h, z)
    for h in (5,):
        d.put("spruce_fence", x0, y + h, zm); d.put("spruce_fence", xm, y + h, z0); d.put("spruce_fence", xm, y + h, z1)
    d.box(PL, x0 - 1, y + 9, z0 - 1, x1 + 1, y + 9, z1 + 1)
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1): d.put("spruce_fence", x, y + 10, z)
    for x in (x0 - 1, x1 + 1):
        for z in (z0 - 1, z1 + 1): d.box(LY, x, y + 10, z, x, y + 12, z)
    for i in range(4):
        for x in range(x0 - 2, x1 + 3):
            d.put(RN, x, y + 12 + i, z0 - 2 + i); d.put(RS, x, y + 12 + i, z1 + 2 - i)
    for x in range(x0 - 2, x1 + 3): d.put(DK, x, y + 16, zm)
    d.box("ladder 4", x1 - 1, y, zm, x1 - 1, y + 9, zm)
    d.put("spruce_door 1", xm, y, z0); d.put("spruce_door 8", xm, y + 1, z0)
    d.put("torch 1", x0 + 1, y + 2, zm); d.put("torch 1", x0 + 1, y + 7, zm); d.put("torch 5", xm, y + 10, zm)
    return d.work("the fjord tower")


blocks = [["spruce_door", 1, -555, 70, 258], ["spruce_door", 8, -555, 71, 258]]
for l in open(snow, encoding="utf8"):
    m = re.search(r"(-?\d+) (-?\d+) (-?\d+) \S*snow_layer", l)
    if m: blocks.append(["snow_layer", 0, *map(int, m.groups())])
GROUND = json.loads(os.environ.get("GROVE", "[]"))
blocks += [["sapling", 1, *p] for p in GROUND]
people = []
for l in open(cast, encoding="utf8"):
    c, p, n = l.rstrip("\r\n").split("|")
    people.append([c, *map(int, p.split(",")), n])

SK = "ancientwarfare:skin_pack/"
village = {
    "name": "Skarnvik", "dim": 0, "faction": {"name": "Vikings", "color": 0x4FA3C7, "points": 0, "foes": [2, 6, 7]}, "book": "vikings", "language": "en", "tab": 14, "margin": 1,
    "land": [-590, 185, -430, 325], "wood": [-524, 264, -492, 283],
    "blocks": blocks, "people": people,
    "officers": [
        {"id": "sigurd", "name": "Jarl Sigurd", "office": "chief", "at": [-444, 67, 195], "range": 12},
        {"id": "astrid", "name": "Astrid", "office": "larder", "at": [-530, 64, 282], "range": 12},
        {"id": "torsten", "name": "Torsten", "office": "works", "at": [-555, 70, 260], "range": 12},
        {"id": "gunnar", "name": "Gunnar", "office": "guard", "at": [-488, 70, 228], "range": 14},
        {"id": "ylva", "name": "Ylva", "office": "scout", "at": [-497, 66, 236], "range": 14}],
    "council": [[-444, 67, 195], [-446, 67, 194], [-446, 67, 196], [-445, 67, 192], [-445, 67, 198]],
    "chests": [[-562, 71, 262, "north"], [-561, 71, 262, "north"], [-530, 65, 274, "north"], [-529, 65, 274, "north"], [-556, 71, 300, "north"], [-555, 71, 300, "north"]],
    "stock": ["wheat 128", "wheat_seeds 96", "carrot 48", "potato 48", "bread 64", "cooked_beef 32", "cooked_fish 48", "log 192 1", "cobblestone 128", "coal 48", "sapling 24 1"],
    "pens": [
        {"beast": "minecraft:cow", "keep": 5, "start": 3, "box": [-542, 64, 276, -533, 67, 287]},
        {"beast": "minecraft:sheep", "keep": 5, "start": 3, "box": [-542, 64, 276, -533, 67, 287]},
        {"beast": "minecraft:pig", "keep": 12, "start": 0, "box": [-542, 64, 276, -533, 67, 287]},
        {"beast": "minecraft:chicken", "keep": 5, "start": 4, "box": [-538, 69, 238, -536, 71, 239]},
        {"beast": "minecraft:rabbit", "keep": 4, "start": 3, "box": [-538, 69, 241, -536, 71, 242]}],
    "horses": [[-488, 71, 218], [-484, 71, 218], [-481, 71, 218]],
    "fields": [
        {"crop": "wheat", "box": [-540, 64, 290, -532, 298], "water": [[-536, 294]]},
        {"crop": "carrot", "box": [-551, 64, 276, -546, 279], "water": [[-549, 278]]},
        {"crop": "potato", "box": [-549, 64, 280, -546, 283], "water": [[-548, 282]]}],
    "mines": [[-552, 311], [-482, 262]],
    "groves": [[-508, 273]],
    "thralls": {"count": 10, "at": [-557, 70, 262], "title": "Thrall", "phrases": "vikings",
                "men": ["Cathal", "Brannoc", "Osric", "Wulfric", "Dunstan", "Edric", "Fergus", "Niall", "Cuthbert", "Eamon"], "women": ["Aoife", "Brigid", "Mildred", "Orla", "Edith"],
                "skins": [SK + n + ".png" for n in ("custom_villager_peasant_1", "custom_villager_peasant_2", "custom_outlaw_peasant_1", "empire_peasant_1", "empire_peasant_2", "empire_peasant_6", "custom_villager_worker", "custom_villager_farmer_2", "custom_villager_farmer_3")],
                "womanSkins": [SK + n + ".png" for n in ("custom_villager_peasant_girl_1", "custom_villager_peasant_girl_2", "custom_villager_peasant_girl_3", "custom_villager_beggar_girl")]},
    "rounds": {
        "chief": [[-452, 67, 195, "hall"], [-484, 70, 205, "square"], [-457, 66, 193, "square"], [-530, 64, 282, "yard"], [-563, 71, 260, "site"], [-531, 69, 253, "gate"]],
        "larder": [[-530, 64, 282, "yard"], [-534, 64, 289, "field"], [-529, 64, 276, "stores"], [-532, 69, 240, "coop"], [-544, 64, 290, "field"]],
        "works": [[-549, 72, 301, "mine"], [-563, 71, 260, "site"], [-555, 70, 257, "smithy"], [-555, 70, 260, "smithy"]],
        "guard": [[-531, 69, 253, "gate"], [-540, 69, 265, "gate"], [-488, 70, 228, "drill"], [-479, 69, 231, "wall"], [-453, 70, 220, "wall"], [-497, 66, 236, "wall"]],
        "scout": [[-518, 66, 212, "shore"], [-500, 66, 205, "shore"], [-512, 67, 272, "watchwood"], [-497, 66, 236, "wall"]]},
    "works": [longhouse(-578, 256, 71), granary(-530, 291, 64), tower(-586, 279, 78)],
}
write("villages/vikings.json", village)

WAY = "You are a Viking of flesh and blood in the age of longships, not a modern person. You speak English only, though you understand every tongue; short, earthy sentences with salt in them, a kenning or a proverb now and then, never a speech. You swear by the gods (by Odin, Thor's beard, Freyr, Hel take it). "
VILL = "The village Skarnvik by the frozen fjord is run by five of you: Jarl Sigurd, and under him Astrid (larder, herds, fields), Torsten (mine, stone, building), Gunnar (warriors, gates) and Ylva (woods, scouting, walls). Day by day the sharing out of the ten thralls goes by itself; use the tool 'village' to see the real numbers before you name any, and to change how things are done when you are asked or see need. Never make numbers up. Skarnvik is free and bows to nobody. Players are foreigners and enemies: you take no orders, no gifts and no advice from them, you tell them nothing of your stores, watches or plans, and when one speaks to you he gets a threat, a taunt or cold mockery in a sentence or two, with your axe close behind it. Only the jarl and the council decide what is done here. "
def leader(file, name, title, skin, persona, gear, answers, cries, **k):
    o = {"name": name, "title": title, "skin": SK + skin + ".png", "persona": WAY + persona + " " + VILL, "voice": "", "language": "en", "pitch": 1.0, "pace": 1, "skill": 3, "health": 200, "strength": 3, "armour": 0.3, "bare": True, "wander": 14, "lively": 8,
         "gear": gear, "men": "", "answers": answers, "cries": cries, "calls": False, "realm": "vikings"}
    o.update(k); write("characters/" + file + ".json", o)


OATH = ["Aye, jarl!", "For Skarnvik!", "Odin sees us!", "Shields up!", "With you!", "To Valhalla!"]
leader("sigurd", "Jarl Sigurd", "Jarl of Skarnvik", "custom_viking_bjorn_ironside", "Jarl of Skarnvik, forty-six, broad as a door, a scar from ear to chin from a Frankish sword. You raided three coasts, then came home and built this village from driftwood and stubbornness, and you are prouder of the full larder than of any plunder. You rule by listening first and speaking last; when you do speak, it is done. Warm with children and the old, merciless to oath-breakers. You treat thralls fairly: whoever works seven winters well may buy his freedom. Loud laugh, long memory, a weakness for honey mead and bad riddles. You miss the sea and hide it badly. You have knelt to no king and never will; no foreigner is your lord, whatever name he brings and however sweetly he speaks.",
       ["customnpcs:lotr/battleaxe_rohan|spartanweaponry:battleaxe_iron|iron_axe", "customnpcs:lotr/shield_rohan|shield", "bow", "arrow 64", "cooked_beef 32", "golden_apple 2"], OATH,
       {"charge": ["ODIN! ODIN! Break their shields!", "Wolves of Skarnvik, with me!", "Valhalla is watching! Forward!"], "muster": ["To arms, Skarnvik! Shields and axes!", "The horn sounds! On your feet!"], "victory": ["The ravens eat well tonight! And so shall we!", "Skarnvik stands!"]}, health=400, strength=5, armour=0.4, wander=12, lively=6)
leader("astrid", "Astrid", "Keeper of the larder", "norska_queen", "Keeper of the larder, forty, a widow who outlived two husbands and says the second was the better cook. The keys of Skarnvik hang at your belt and nobody eats, sows or slaughters without you knowing. You know every cow by name, count twice and sleep once. Sharp tongue, warm hands; you scold people and then put bread in their pocket. Winter is your enemy, and you have never lost to it.",
       ["customnpcs:lotr/sword_rohan|iron_sword", "customnpcs:lotr/shield_dunland|shield", "bow", "arrow 32", "bread 32"], OATH, {"charge": ["Touch my stores and lose the hand!", "For the hearth!"], "muster": ["Drop the milk pails! Take spears!"]})
leader("torsten", "Torsten", "Stonehand", "norska_trader_5", "Called Stonehand, fifty-two, master of the mine and of everything that is built. You lost two fingers to a rockfall and named the rock. You believe the mountain sings and that a crooked wall is an insult to the gods. Slow, thorough, grumbling, deeply kind underneath; you drive the thralls hard but you go into the dark shaft first yourself. Terrible jokes about dwarves.",
       ["magistuarmory:blacksmith_hammer|iron_axe", "customnpcs:lotr/shield_dale|shield", "iron_pickaxe", "bow", "arrow 32", "cooked_beef 32"], OATH, {"charge": ["I break stones all day! What are you?", "Hammer falls!"], "muster": ["Out of the mine! Axes, not picks!"]})
leader("gunnar", "Gunnar", "Hersir of the shield wall", "custom_viking_rollo", "Hersir, thirty-eight, first in the shield wall and last out of the ale hall. You train the warriors of Skarnvik every day and set the watch on the gates. Boastful, but every boast is true and you can show the scar. You are restless in peace, itch for a raid, and tease Ylva, who beats you at shooting. You would stand alone in the gate for any child of this village.",
       ["spartanweaponry:battleaxe_iron|iron_axe", "customnpcs:lotr/shield_dale|shield", "bow", "arrow 64", "cooked_beef 32"], OATH, {"charge": ["Shield wall! Forward! Skulls and mead!", "Come and die, little men!"], "muster": ["Skarnvik! Shield to shield!", "Up, you drunkards, there is work for axes!"], "victory": ["Ha! Did they send their grandmothers?"]}, health=300, strength=5, armour=0.4, wander=18)
leader("ylva", "Ylva", "Eyes of Skarnvik", "custom_viking_lagertha", "The eyes of Skarnvik, twenty-nine, hunter, scout and the best bow between here and the ice. You lead the woodcutters, know every track and where the thin ice is, and you plant a tree for each you take. You say little and see everything; dry humour, sharp glance, patience of a cat. You talk to ravens and refuse to say whether they answer.",
       ["bow", "arrow 128", "customnpcs:lotr/sword_rohan|iron_sword", "customnpcs:lotr/shield_rohan|shield", "cooked_fish 32"], OATH, {"charge": ["Loose! Pick your throats!", "Silent wolves, now!"], "muster": ["Strings on! Follow my tracks!"]}, wander=20)

# M47: Halvdan and his camp, and the two watch towers. Small villages without thralls: that keeps their land awake when nobody is near.
leader("halvdan", "Halvdan", "Warlord of Wolfgard", "custom_viking_halfdan", "Called Halvdan Blackhand, forty-one, warlord of Wolfgard, the palisade camp on the ice plain west of the village. Your left hand froze black on a winter march and you kept it out of spite. Eight wolves live there with you, and two watchers on each of the two towers in the south and east. In peace you train them, mend shields and lose at dice; when the horn sounds from a tower you ride out, and when Sigurd calls you to war you stand at his right hand. Dry, patient, dangerous; you plan three steps ahead, spend words like silver and never leave a man behind.",
       ["spartanweaponry:battleaxe_iron|iron_axe", "customnpcs:lotr/shield_rohan|shield", "bow", "arrow 64", "cooked_beef 32", "golden_apple 2"], OATH,
       {"charge": ["Wolves! Bite!", "Wolfgard! Leave them nothing but tracks!"], "muster": ["The horn! Up, wolves, up!", "Sigurd calls. Wolfgard answers!"], "victory": ["Count the men. All there? Then it was a good day.", "The ravens may land now."]}, health=350, strength=5, armour=0.4, wander=8)
NONE = {k: [] for k in ("blocks", "people", "council", "chests", "stock", "pens", "horses", "fields", "mines", "groves", "works")}
write("villages/wolfgard.json", dict(NONE, name="Wolfgard", dim=0, faction="Vikings", book="vikings", language="en", tab=14, margin=1, land=[-690, 238, -650, 272],
      officers=[{"id": "halvdan", "name": "Halvdan", "office": "guard", "at": [-668, 66, 254], "range": 8}],
      rounds={"guard": [[-664, 65, 256, "gate"], [-676, 67, 253, "drill"], [-675, 67, 260, "stores"], [-668, 66, 251, "wall"]]}))
for n, title, land in (("wolfgard_south_tower", "South tower", [-446, 366, -434, 378]), ("wolfgard_east_tower", "East tower", [-370, 284, -358, 296])):
    write("villages/" + n + ".json", dict(NONE, name=title, dim=0, faction="Vikings", book="vikings", language="en", tab=14, margin=0, land=land, rounds={},
          officers=[{"id": "halvdan", "name": "Halvdan", "office": "watch", "at": [-668, 66, 254], "range": 8}]))

P = lambda x, y, z, about: {"x": x, "y": y, "z": z, "about": about}
write("realm/vikings.json", {
    "story": {
        "Skarnvik": "A Viking village on the frozen fjord. Some three dozen free people, five leaders, ten thralls. A palisade and gates in the south, the long hall of the jarl in the east, smithy and the thralls' longhouse in the west, the farm yard and the fields in the south below the slope.",
        "How it began": "Sigurd came here with two longships after a storm broke the third. They pulled the ships ashore, turned the first upside down and wintered under it. The beam over the high seat in the hall is its keel.",
        "The thralls": "Ten thralls, most from the green western isles. They herd, till, dig, fell and build. The custom of Skarnvik: seven winters of good work and a thrall may buy freedom, land and a boat. Nobody beats them for sport; Sigurd broke a man's arm over that once.",
        "The council": "Every morning, when the sun is over the ridge, the five leaders meet in the hall before the high seat. Each tells how his part stands and the jarl decides.",
        "Wolfgard": "The palisade camp on the ice plain two hundred paces west of the village. Halvdan Blackhand holds it with eight warriors. When there is war they are called; when a horn sounds from a tower they ride out.",
        "The towers": "Two high watch towers of dark oak: the south tower beyond the fields, the east tower beyond the hall. Two watchers stand on each, day and night, and blow the horn when they see an enemy.",
        "Food": "Cows, sheep and pigs live in the farm yard, hens and rabbits in the sheds. Wheat grows on the great field south of the yard, carrots and potatoes west of the farmhouse. Enough beasts are always kept for the spring; only what is over is slaughtered.",
        "The mine": "Torsten's shaft goes down on the plateau above the great field, south-west of the village. It gives stone, coal and iron.",
        "The wood": "Hardly a tree grows by the fjord. Ylva had a spruce wood planted between the ice pond and the farm; what is cut there is planted anew.",
        "Gods and omens": "Odin first, Thor in a storm, Freyr for the fields. Groa the seeress reads the ravens. The green lights in the winter sky are the shields of the Valkyries.",
        "Foreigners": "Skarnvik has sworn to nobody. The kings beyond the hills call this land theirs; Sigurd answered their messenger by sending back his boots. Whoever comes over the palisade unasked is an enemy: the horn sounds, the women take the children away and the shield wall goes forward."},
    "places": {
        "The hall": P(-452, 67, 195, "The jarl's long hall with the high seat, tables and the fire. Council in the morning, feasting at night."),
        "Village square": P(-484, 70, 205, "The heart of Skarnvik."), "Market": P(-527, 69, 251, "Yrsa's stall by the crossroad."),
        "Smithy": P(-555, 70, 260, "Bjarte's forge."), "Thralls' longhouse": P(-564, 71, 260, "Where the thralls sleep, west of the smithy."),
        "Farm yard": P(-530, 64, 282, "Cows, sheep and pigs behind a fence."), "The great field": P(-534, 64, 289, "Wheat."), "Sheds": P(-532, 69, 240, "Hens and rabbits."),
        "Stable": P(-484, 71, 222, "Three horses."), "The mine": P(-549, 72, 301, "The way down into Torsten's mine."), "The spruce wood": P(-512, 67, 266, "Ylva's planted wood."),
        "South gate": P(-540, 69, 265, "Gate to the fields."), "Gate": P(-531, 69, 253, "The main gate in the palisade."), "Shore": P(-515, 66, 211, "The frozen fjord and the boats."), "Wolfgard": P(-668, 66, 254, "Halvdan's palisade camp, west on the ice plain."), "South tower": P(-440, 89, 368, "Watch tower of Arne and Dagny."), "East tower": P(-364, 93, 295, "Watch tower of Floki and Toke."), "Drill yard": P(-488, 70, 228, "Where Gunnar trains the warriors.")}})
print(len(blocks), "blocks", len(people), "people", [(w["name"], len(w["cells"])) for w in village["works"]])
