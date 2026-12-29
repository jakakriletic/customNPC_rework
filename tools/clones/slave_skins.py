"""The owner's old slave clones (tab 4 Suznji1-5, tab 2 Suznji, tab 1 Suznji gladiator): at least ten skins each and a little less
strength (29. 12. 2026); everything else in them stays.

    py -3 tools/clones/slave_skins.py <clones folder> <out folder>

Who had one skin gets one more script (the same as the men of tab 12); who had a list of skins from the web keeps it and gets more.
Strength is given as numbers, not as a factor: running it again changes nothing.
"""
import json
import sys
from pathlib import Path

IN, OUT = Path(sys.argv[1]), Path(sys.argv[2])
from make_vojske import AXE, BOW, CLUB, PIT, POOR, SKIN, SPEAR, variety  # noqa: E402

#        clone               skins              health, melee, arrow
MEN = {"4/Suznji1": (POOR[:12] + SPEAR, 64, 5, None),
       "4/Suznji2": (POOR[:12] + AXE, 52, 5, None),
       "4/Suznji3": (POOR[:12] + CLUB, 60, 4, None),
       "4/Suznji4": (BOW, 30, 5, 8),
       "4/Suznji5": (BOW[4:], 38, 3, None),
       "2/Suznji": (POOR[:12] + SPEAR, 17, 2, None),
       "1/Suznji gladiator": ([SKIN % s for s in PIT], 15, 2, None)}
dump = lambda doc: json.dumps(doc, ensure_ascii=False, indent=2).replace("\\t", "\\u0009")
for name, (skins, health, melee, arrow) in MEN.items():
    doc = json.loads((IN / (name + ".json")).read_text(encoding="utf-8"))
    assert json.loads(dump(doc)) == doc
    scripts, raw = doc["scripts"], doc["_nbt"]["raw"]["value"]
    tabs = scripts.setdefault("tabs", [])
    web = next((tab["sourceLines"] for tab in tabs if any("setSkinUrl(k" in line for line in tab["sourceLines"])), None)
    if web is None:
        tabs[:] = [tab for tab in tabs if not any("var SKINS" in line for line in tab["sourceLines"])]
        tabs.append(dict(tabs[0] if tabs else {}, sourceLines=variety(skins).strip("\n").split("\n") + [""]))
        scripts["enabled"] = True
    elif not any('indexOf("http")' in line for line in web):
        last = max(i for i, line in enumerate(web) if line.startswith("item["))
        count = sum(line.startswith("item[") for line in web)
        web[last + 1:last + 1] = ['item[%d] = "%s";' % (count + i, skin) for i, skin in enumerate(skins)]
        at = next(i for i, line in enumerate(web) if "setSkinUrl(k)" in line)
        web[at:at + 1] = ['if (k.indexOf("http") == 0) { event.npc.display.setSkinUrl(k); }',
                          'else { event.npc.display.setSkinUrl(""); event.npc.display.setSkinTexture(k); }']
    doc["stats"].update(maxHealth=health, meleeDamage=melee)
    raw["Health"]["value"] = float(health)
    for a in raw["Attributes"]["value"]:
        if a["value"]["Name"]["value"] == "generic.maxHealth":
            a["value"]["Base"]["value"] = float(health)
    if arrow:
        raw["pDamage"]["value"] = arrow
    assert scripts["enabled"]
    path = OUT / (name + ".json")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes((dump(doc) + "\n").encode("utf-8"))
