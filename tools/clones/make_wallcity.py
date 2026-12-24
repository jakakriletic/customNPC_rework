"""Stage the three Wallcity troops from the existing readable clones.

    py -3 tools/clones/make_wallcity.py <customnpcs>/clones/8 <staging>

Run separately for the client (tab 8) and the server (world/customnpcs/clones/12).
Copy staged clones/<tab> beside their templates and assets into customnpcs/assets
at the instance root. Every player needs the textures. No JAR changes.
"""
import json
import shutil
import sys
from pathlib import Path

from make_elza_army import LOTR, item


SKINS = Path(__file__).with_name("wallcity")
TEXTURE = "customnpcs:textures/entity/wallcity/"
KNIGHT = ["sword_gondor", "halberd_mithril", "mace_black_numenorean"]

# The client templates have a disabled legacy body script. The server templates
# forward events to city_life.js, whose outfit() uses city_look as a one-time flag.
OUTFIT = """function outfitWallcity(npc) {
  var d = npc.getStoreddata();
  if (d.has('wallcity_variant')) { return; }
  var skins = %s;
  var v = Math.floor(Math.random() * skins.length);
  npc.getDisplay().setSkinTexture(skins[v]);
%s  d.put('city_look', 1);
  d.put('wallcity_variant', v);
  npc.updateClient();
}
"""
ARM_KNIGHT = """  var weapons = %s;
  var weapon = weapons[Math.floor(Math.random() * weapons.length)];
  npc.getInventory().setRightHand(npc.getWorld().createItem(weapon, 0, 1));
""" % json.dumps([LOTR + key for key in KNIGHT])


def spawn_script(scripts, skins, knight):
    tab, = scripts["tabs"]
    outfit = OUTFIT % (json.dumps(skins), ARM_KNIGHT if knight else "")
    if scripts["enabled"]:
        source = "\n".join(tab["sourceLines"])
        hook = "function init(e) {"
        if source.count(hook) != 1 or "city_life.js" not in source:
            raise ValueError("Expected the Wallcity city_life.js forwarding script")
        source = source.replace(hook, hook + " outfitWallcity(e.npc);")
    else:
        source = "function init(e) { outfitWallcity(e.npc); }\n"
    tab["sourceLines"] = (outfit + source).split("\n")
    scripts["enabled"] = True


def troop(tab, textures, template, title, kind, hp, damage, weapons):
    doc = json.loads((tab / f"Wallcity {template}.json").read_text(encoding="utf-8-sig"))
    skins = []
    for i in range(1, 7):
        name = f"{kind}_{i}.png"
        shutil.copyfile(SKINS / name, textures / name)
        skins.append(TEXTURE + name)
    doc["appearance"].update(name="Wallcity " + title, texture=skins[0], skinUrl="", skinSource=0)
    doc["inventory"].update(armor=[], weapons=weapons)
    doc["stats"].update(maxHealth=hp, meleeDamage=damage)
    raw = doc["_nbt"]["raw"]["value"]
    raw["NpcModelData"]["value"]["Eyes"]["value"]["Type"]["value"] = -1
    raw["Health"]["value"] = float(hp)
    for attr in raw["Attributes"]["value"]:
        fields = attr["value"]
        name = fields["Name"]["value"]
        if name == "generic.maxHealth":
            fields["Base"]["value"] = float(hp)
        if name == "generic.attackDamage":
            fields["Base"]["value"] = float(damage)
    if kind == "archer":
        doc["stats"].update(aggroRange=32, attackRange=2)
        for key, value in dict(pDamage=12, pSpeed=12, pSize=8, AimWhileShooting=1,
                               MaxFiringRange=32, minDelay=32, maxDelay=48, Accuracy=85).items():
            raw[key]["value"] = value
    spawn_script(doc["scripts"], skins, kind == "knight")
    return doc


def stage(tab, output):
    textures = output / "assets/customnpcs/textures/entity/wallcity"
    clones = output / "clones" / tab.name
    textures.mkdir(parents=True, exist_ok=True)
    clones.mkdir(parents=True, exist_ok=True)
    troops = [
        troop(tab, textures, "Shieldguard", "T1 Footsoldier", "footsoldier", 160, 6,
              [item(0, LOTR + "spear_gondor"), item(2, LOTR + "shield_gondor")]),
        troop(tab, textures, "Halberdier", "T2 Archer", "archer", 140, 5,
              [item(0, LOTR + "gondor_bow"), item(1, "minecraft:arrow")]),
        troop(tab, textures, "Knight", "T3 Plate Knight", "knight", 260, 10, [item(0, LOTR + KNIGHT[0])]),
    ]
    for doc in troops:
        path = clones / (doc["appearance"]["name"] + ".json")
        path.write_text(json.dumps(doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


if __name__ == "__main__":
    stage(Path(sys.argv[1]), Path(sys.argv[2]))
