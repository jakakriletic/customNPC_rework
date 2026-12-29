"""Gives the owner's old slave clones (tab 4, Suznji1-5) at least ten skins each; everything else in them stays.

    py -3 tools/clones/slave_skins.py <clones folder> <out folder>

Suznji1-4 get one more script (the same as the men of tab 12); Suznji5 keeps his seven skins from the web and gets more.
Running it on clones that already have it changes nothing.
"""
import json
import sys
from pathlib import Path

IN, OUT = Path(sys.argv[1]), Path(sys.argv[2])
sys.argv = [sys.argv[0], str(IN), str(OUT)]
from make_vojske import AXE, BOW, CLUB, RAGS, SPEAR, variety  # noqa: E402

LOOKS = {"Suznji1": RAGS[:12] + SPEAR, "Suznji2": RAGS[:12] + AXE, "Suznji3": RAGS[:12] + CLUB, "Suznji4": BOW}
dump = lambda doc: json.dumps(doc, ensure_ascii=False, indent=2).replace("\\t", "\\u0009")
for name in [*LOOKS, "Suznji5"]:
    text = (IN / "4" / (name + ".json")).read_text(encoding="utf-8")
    doc = json.loads(text)
    assert json.loads(dump(doc)) == doc
    tabs = doc["scripts"]["tabs"]
    if name in LOOKS:
        if not any("var SKINS" in line for tab in tabs for line in tab["sourceLines"]):
            tabs.append(dict(tabs[0], sourceLines=variety(LOOKS[name]).strip("\n").split("\n") + [""]))
    else:
        lines = next(tab["sourceLines"] for tab in tabs if any("setSkinUrl(k)" in line for line in tab["sourceLines"]))
        if not any("rwslave:" in line for line in lines):
            at = next(i for i, line in enumerate(lines) if line.startswith("item[6]")) + 1
            lines[at:at] = ['item[%d] = "%s";' % (7 + i, skin) for i, skin in enumerate(BOW[4:])]
            at = next(i for i, line in enumerate(lines) if "setSkinUrl(k)" in line)
            lines[at:at + 1] = ['if (k.indexOf("http") == 0) { event.npc.display.setSkinUrl(k); }',
                                'else { event.npc.display.setSkinUrl(""); event.npc.display.setSkinTexture(k); }']
    assert doc["scripts"]["enabled"]
    (OUT / "4").mkdir(parents=True, exist_ok=True)
    (OUT / "4" / (name + ".json")).write_bytes((dump(doc) + "\n").encode("utf-8"))
