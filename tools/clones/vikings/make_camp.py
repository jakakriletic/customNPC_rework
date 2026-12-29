"""The camp Wolfgard west of Skarnvik and the two watch towers: people, places and ways, added to the viking_plan.js of the village.

    python make_camp.py <folder with lib.py and vas.pkl (a scan that holds the camp)> <viking_plan.js> <scripts out> <camp cast out>

Eight men and the general Halvdan live in the camp; two watchers stand on each tower. What they do is in viking_life.js (tell, direct, watch).
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
SCAN, PLAN, OUT, CAST_OUT = sys.argv[1], Path(sys.argv[2]), Path(sys.argv[3]), Path(sys.argv[4])
sys.argv = [sys.argv[0], SCAN, ".", "."]
from make_vikings import LO, SW, man, near, pot, simplify, tree  # noqa: E402

pot.AREA[:] = [-685, 243, -661, 266]
PLACES = {
    "fire": dict(s=[(-668, 66, 256), (-668, 66, 254), (-671, 66, 260)]),
    "campgate": dict(s=[(-664, 65, 255), (-664, 65, 257)], yaw=270),
    "bench": dict(s=[(-668, 66, 251), (-669, 66, 251)]),
    "stores": dict(s=[(-676, 67, 260), (-674, 67, 260)]),
    "yard": dict(s=[(-677, 67, 253), (-676, 67, 251), (-678, 67, 256)]),
    "northhut": dict(s=[(-675, 66, 247), (-675, 66, 246)]),
    "westhut": dict(s=[(-682, 68, 255), (-681, 68, 255)]),
}
SEATS = [(-669, 66, z, 90, -668, 66, z) for z in (254, 255, 256)] + [(x, 66, 258, 180, x, 66, 259) for x in (-673, -672, -671)] + [(-675, 67, z, 270, -676, 67, z) for z in (255, 256, 257)] + [(x, 67, 253, 0, x, 67, 252) for x in (-674, -673)]
# furs on the floor of the huts: they lie half a block lower than in a bed
BEDS = [(-676, 65.5, 246, 2, -675, 66, 246, "northhut"), (-674, 65.5, 246, 2, -675, 66, 246, "northhut"), (-683, 67.5, 254, 1, -682, 68, 255, "westhut"), (-683, 67.5, 256, 1, -682, 68, 255, "westhut")]
camp = dict(zone="camp", hall="fire", drill="yard", stroll=["bench", "stores", "yard", "northhut", "fire"])
ROUND = ["campgate", "bench", "yard", "stores", "fire"]
B = 100  # filled in below: where the beds of the camp begin
CAST = {
    "Bodvar Bearjaw": man("Viking Huscarl", "norska_blood_jarl_1", "Huscarl of Wolfgard", LO + "battleaxe_rohan", LO + "shield_rohan", post="campgate", spot=0, shift="day", bed=B, **camp),
    "Sigmund Ironribs": man("Viking Huscarl", "custom_viking_ivars_guard", "Huscarl of Wolfgard", LO + "battleaxe_rohan", LO + "shield_rohan", post="campgate", spot=0, shift="night", **camp),
    "Hrafn Twoaxe": man("Viking Warrior", "custom_adventurer_norska_warrior_1", "Warrior of Wolfgard", SW + "battleaxe_iron", LO + "shield_dunland", beat=ROUND, shift="night", **camp),
    "Vidar Frostbeard": man("Viking Warrior", "norska_10", "Warrior of Wolfgard", SW + "battleaxe_iron", LO + "shield_dunland", shift="day", bed=B + 1, **camp),
    "Kari Longshank": man("Viking Warrior", "custom_adventurer_norska_varangian", "Warrior of Wolfgard", SW + "spear_iron", LO + "shield_dale", post="campgate", spot=1, shift="day", bed=B + 2, **camp),
    "Thora Spearsinger": man("Viking Shieldmaiden", "custom_viking_princess", "Shieldmaiden of Wolfgard", LO + "sword_rohan", LO + "shield_rohan", beat=ROUND, shift="day", **camp),
    "Starkad Redmane": man("Viking Berserker", "norska_berserker_7", "Berserker of Wolfgard", SW + "battleaxe_iron", shift="day", bed=B + 3, **camp),
    "Ivar Owlsight": man("Viking Bowman", "norska_bowman_5", "Bowman of Wolfgard", SW + "longbow_iron", shift="day", **camp),
    "Arne Highwatch": man("Viking Watchman", "norska_bowman_2", "Tower watch", SW + "longbow_iron", tower="south", spot=0),
    "Dagny Keeneye": man("Viking Watchwoman", "norska_woman_9", "Tower watch", SW + "longbow_iron", tower="south", spot=1),
    "Floki Galewind": man("Viking Watchman", "norska_bowman_6", "Tower watch", SW + "longbow_iron", tower="east", spot=0),
    "Toke Hornblower": man("Viking Watchman", "norska_bowman_7", "Tower watch", SW + "longbow_iron", tower="east", spot=1),
}
# the four sides of each platform and the way one looks out there; at = the middle of it
TOWERS = {"south": dict(at=[-440, 372], s=[(-440, 101, 370, 180), (-438, 101, 372, 270), (-440, 101, 374, 0), (-442, 101, 372, 90)]),
          "east": dict(at=[-364, 290], s=[(-364, 105, 288, 180), (-362, 105, 290, 270), (-364, 105, 292, 0), (-366, 105, 290, 90)])}


def main():
    head, _, body = PLAN.read_text(encoding="ascii").partition("var PLAN = ")
    plan = json.loads(body.rstrip().rstrip(";"))
    for name in PLACES:  # made anew when it is run twice
        plan["places"].pop(name, None)
    plan["ways"] = {k: v for k, v in plan["ways"].items() if not set(k.split(">")) & set(PLACES)}
    plan["seats"] = [s for s in plan["seats"] if len(s) == 7]
    plan["beds"] = [b for b in plan["beds"] if b[7] not in PLACES]
    spots = {}
    for name, p in PLACES.items():
        l = []
        for q in p["s"]:
            n = near(q, 2)
            if n is None:
                print("no footing", name, q)
            elif n not in l:
                l.append(n)
        spots[name] = l
        plan["places"][name] = dict(s=l, **({"yaw": p["yaw"]} if "yaw" in p else {}))
        print(name, l)
    names = list(spots)
    for i, a in enumerate(names):
        D, P = tree(tuple(spots[a][0]))
        for b in names[i + 1:]:
            e = tuple(spots[b][0])
            if e not in D:
                print("no way", a, b)
                continue
            path = [e]
            while path[-1] in P:
                path.append(P[path[-1]])
            plan["ways"][a + ">" + b] = simplify(path[::-1])
        for q in spots[a][1:]:
            if tuple(q) not in D or D[tuple(q)] > 16:
                print("far spot", a, q, D.get(tuple(q)))
    for s in SEATS:
        if not near(s[4:7], 0):
            print("no side of seat", s)
        plan["seats"].append([*s, "fire"])
    first = len(plan["beds"])
    plan["beds"] += [list(b) for b in BEDS]
    for n, c in CAST.items():
        c = {k: v for k, v in c.items() if k != "clone"}
        if "bed" in c:
            c["bed"] += first - B
        plan["cast"][n] = c
    plan.update(zones={"camp": [-690, 238, -650, 272]}, towers=TOWERS, gate=[-661, 65, 256], fence=[-673, 254, 11.5, 10.5], gateway=[[-656, 65, 256], [-664, 65, 256, 1]], camp=[-666, 66, 256],
                chiefs={"jarl": dict(name="Jarl Sigurd", team="JarlSigurd", at=[-484, 70, 205]), "war": dict(name="Halvdan", team="Halvdan", at=[-668, 66, 256])})
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / "viking_plan.js").write_text(head + "var PLAN = " + json.dumps(plan, separators=(",", ":")) + ";\n", encoding="ascii")
    out = []
    for n, c in CAST.items():
        x, y, z = TOWERS[c["tower"]]["s"][c["spot"] * 2][:3] if "tower" in c else spots[c.get("post") or (c.get("beat") or ["yard"])[0]][0]
        out.append("%s|%d,%d,%d|%s" % (c["clone"], x, y, z, n))
    CAST_OUT.write_text("\n".join(out) + "\n", encoding="ascii")


main()
