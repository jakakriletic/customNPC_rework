"""Siegius sprites 463 and 573, rebuilt as articulated Bedrock creature packs."""

import json
import sys
from pathlib import Path

from geobuild import ROOT, box, build

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "anim"))
from preview import Scene
from rig import Clip, RigConfig

COLORS = dict(
    black="17141c",
    iron="383541",
    steel="666574",
    shine="aaaabb",
    gold="c99639",
    light="ffe39a",
    beard="eee9da",
    silver="cfced6",
    purple="601090",
    violet="9d19dc",
    dark="350955",
    teal="00898c",
    gem="00e4e6",
    white="ffffff",
    skin="634032",
    tan="d7a785",
    hide="524136",
    fur="382923",
    leather="805342",
    horn="d5c293",
    blue="006a9f",
    sky="1697ba",
    pink="ae726e",
    wood="946448",
)


def part(x, y, z, w, h, d, mat, tilt=0, roll=0):
    return box(
        (x - w / 2, y - h / 2, z - d / 2),
        (w, h, d),
        mat,
        2,
        (tilt, 0, roll) if tilt or roll else None,
        (x, y, z),
    )


def mage(bone):
    p = part
    body = bone("body", "root", (0, 10, 0))
    body.extend(
        [
            p(0, 16, 0, 10, 12, 7, "iron"),
            p(0, 11, 0, 11, 2, 8, "gold"),
            p(0, 11, -4.3, 3, 3, 1, "light"),
            p(0, 11, -5, 1.8, 1.8, 0.6, "gem", 0, 45),
            p(0, 8.5, 0, 12, 4, 8, "purple"),
            p(0, 7, 0, 12.4, 1, 8.4, "violet"),
            p(0, 20, 0, 13, 3, 9, "dark"),
            p(0, 21, 0, 13.2, 1, 9.3, "violet"),
        ]
    )
    for y in (14, 17, 19):
        body.append(p(0, y, -3.6, 10.2, 0.65, 0.6, "gold"))
    for x in range(-5, 6, 2):
        body.append(p(x, 8.6, -4.1, 1.6, 3, 0.6, "silver"))
    cape = bone("cape", "body", (0, 21, 4))
    cape.append(p(0, 13, 5, 14, 17, 1.4, "purple"))
    for i in range(-3, 4):
        cape.append(p(i * 2, 12, 6, 1.8, 17 - abs(i), 1, "dark" if i % 2 else "violet"))
    head = bone("head", "body", (0, 21, -1))
    head.extend(
        [
            p(0, 25, -1, 9, 8, 8, "skin"),
            p(0, 26, -5, 9.2, 3, 1, "black"),
            p(0, 23, -5.7, 7, 2, 2, "beard"),
            p(0, 21, -6, 5, 4, 2, "silver"),
            p(0, 20, -7, 3, 5, 1, "beard", -12),
            p(0, 24, -6, 1.6, 1.6, 1.5, "skin"),
            p(0, 28, -1, 13, 1.5, 12, "gold"),
            p(0, 30, 0, 12, 3, 10, "silver"),
            p(0, 32, 1, 10, 2, 9, "beard"),
            p(0, 34, 2, 7, 3, 7, "silver", -14),
            p(0, 36, 3.5, 4, 2, 5, "beard", -24),
            p(0, 37.5, 5, 2, 2, 3, "white", -35),
            p(0, 29, -7, 3, 3, 1, "light", 0, 45),
            p(0, 29, -7.7, 2, 2, 0.6, "gem", 0, 45),
        ]
    )
    for s in (-1, 1):
        head.extend(
            [
                p(s * 2.4, 26, -5.6, 1.6, 0.8, 0.5, "white", 0, s * 12),
                p(s * 4.6, 24, -2, 2, 6, 6.3, "beard"),
                p(s * 5, 25, 0, 2, 6, 7, "gold"),
                p(s * 5.6, 32, 0, 1.4, 7, 5, "teal", 0, s * 16),
            ]
        )
        x = s * 7
        arm = bone("staff_arm" if s < 0 else "sleeve", "body", (x, 20, 0))
        arm.extend(
            [
                p(x, 17, 0, 4, 8, 5, "iron"),
                p(x, 20, 0, 5, 3, 6, "gold"),
                p(x, 14, 0, 4.6, 2.9, 5.5, "silver"),
                p(x, 13, 0, 4.8, 1, 5.7, "teal"),
                p(x, 12, -2, 3.9, 4, 5, "skin"),
            ]
        )
        leg = bone("leg" + str(s), "root", (s * 3, 10, 0))
        leg.extend(
            [
                p(s * 3, 6, 0, 4, 9, 5, "iron"),
                p(s * 3, 2, -1, 5, 4, 7, "black"),
                p(s * 3, 4, 0, 5.15, 1, 6.2, "gold"),
            ]
        )
    staff = bone("staff", "staff_arm", (-7, 12, -3))
    staff.extend(
        [p(-7, 17, -3, 1.5, 29, 1.5, "wood"), p(-7, 3, -3, 2, 2, 2, "gold"), p(-7, 30, -3, 3, 2, 3, "light")]
    )
    for y in (8, 16, 24, 27):
        staff.append(p(-7, y, -3, 2, 1, 2, "gold"))
    for s in (-1, 1):
        staff.append(p(-7 + s * 2.3, 32, -3, 1, 6, 2, "gold", 0, s * 28))
    crystal = bone("crystal", "staff", (-7, 35, -3))
    crystal.extend(
        [
            p(-7, 35, -3, 4, 4, 4, "teal", 0, 45),
            p(-7, 35, -3, 3, 6, 3, "gem"),
            p(-7, 36, -5, 1, 2, 0.5, "white"),
        ]
    )


def rider(bone):
    p = part
    boar = bone("boar", "root", (0, 11, 0))
    boar.extend(
        [
            p(0, 12, 0, 15, 12, 25, "hide"),
            p(0, 12, -6, 17, 14, 12, "fur"),
            p(0, 12, 10, 14, 11, 9, "hide"),
            p(0, 17, 2, 17, 4, 14, "leather"),
            p(0, 16, 13, 2, 2, 8, "hide", 18),
        ]
    )
    head = bone("snout", "boar", (0, 14, -10))
    head.extend(
        [
            p(0, 12, -15, 13, 11, 11, "hide"),
            p(0, 9, -21, 10, 7, 7, "hide"),
            p(0, 9, -25, 9, 5, 2, "pink"),
            p(0, 10, -22, 10.6, 7.3, 1.6, "black"),
            p(0, 14, -16, 13.4, 8, 1.4, "black"),
        ]
    )
    for i in range(6):
        head.append(p(0, 17 + i * 0.48, -17 + 2 * i, 4, 5, 3, "black", 32))
    torso = bone("body", "boar", (0, 19, 1))
    torso.extend(
        [
            p(0, 25, 1, 11, 12, 8, "tan"),
            p(0, 21, 1, 12, 4, 9, "black"),
            p(0, 19, 1, 14, 3, 11, "blue"),
            p(0, 25, -3.15, 2, 12, 1, "leather", 0, 34),
        ]
    )
    face = bone("head", "body", (0, 30, 0))
    face.extend(
        [
            p(0, 34, -1, 10, 8, 9, "tan"),
            p(0, 35, -5.5, 10, 3, 1, "black"),
            p(0, 31, -6, 8, 4, 2.1, "fur"),
            p(0, 29, -6.2, 5, 4, 2, "hide"),
            p(0, 33, -6, 2, 2, 2, "tan"),
            p(0, 37, -1, 12, 2, 11, "iron"),
            p(0, 39, -1, 11, 3, 10, "leather"),
            p(0, 41, -1, 8, 2, 8, "hide"),
            p(0, 42.5, -1, 4, 1.5, 5, "leather"),
        ]
    )
    for s in (-1, 1):
        head.extend(
            [
                p(s * 6.6, 14, -18.5, 0.55, 2.4, 3, "black"),
                p(s * 6.95, 14, -19, 0.3, 1.1, 1.2, "white"),
                p(s * 2.4, 9, -26, 1.4, 2, 0.5, "fur"),
                p(s * 5, 13, -20.6, 3.3, 2.6, 1, "black", 0, s * 18),
                p(s * 5, 13, -21.3, 1.3, 1.1, 0.65, "white"),
                p(s * 5.8, 9, -23, 2, 4, 2, "horn", 0, s * 25),
                p(s * 6.6, 11.4, -23.5, 1.2, 3, 1.3, "beard", 20),
                p(s * 6, 18, -12, 3, 5, 2, "pink", 0, s * 24),
                p(s * 6.7, 10, -18, 1, 1.4, 8, "black", -22),
                p(s * 7, 11, -16, 1, 2, 2, "steel"),
            ]
        )
        boar.extend(
            [
                p(s * 8, 12, 3, 1.55, 12, 10, "blue"),
                p(s * 8, 7, 3, 1.8, 1, 10, "sky"),
                p(s * 8.6, 14, -6, 2, 9, 10, "iron"),
                p(s * 9.6, 14, -6, 1, 7, 8, "fur"),
                p(s * 8, 14, 10, 2, 7, 8, "fur"),
            ]
        )
        for z in (-8, 10):
            leg = bone(f"hoof{s}_{z}", "root", (s * 5, 10, z))
            leg.extend([p(s * 5, 6, z, 4, 9, 5, "hide"), p(s * 5, 1.5, z - 0.5, 4.2, 3, 5.2, "black")])
        torso.extend(
            [
                p(s * 7, 18, 0, 4, 5, 7, "fur"),
                p(s * 9, 15, -1, 3, 7, 4, "leather"),
                p(s * 9, 12, -2, 3.6, 3, 6, "black"),
                p(s * 9, 14, -1, 3.5, 1, 4.5, "gold"),
            ]
        )
        face.extend(
            [
                p(s * 2.5, 35, -6.2, 1.2, 0.8, 0.5, "white"),
                p(s * 6, 39, -1, 2, 4, 4, "iron"),
                p(s * 8, 40, -1, 5, 3, 3, "horn", 0, s * 20),
                p(s * 11, 40.5, -1, 4, 2, 2, "horn", 0, -s * 12),
                p(s * 13.4, 40, -1, 2, 1, 1, "beard", 0, -s * 15),
            ]
        )
        for i in range(4):
            face.append(p(s * 4.6, 34 - i * 2, -5.3, 2, 2.5, 2 + i * 0.08, "hide", 0, (-1) ** i * 22))
        face.append(p(s * 4.6, 27, -5.3, 2.1, 1, 2.1, "blue"))
        x = s * 8
        torso.extend([p(x, 29, 1, 6, 6, 8, "blue"), p(x + s * 3, 29, 1, 1, 3, 3, "steel")])
    torso.extend([p(8, 24, -2, 4, 10, 5, "leather", -30), p(8, 21, -5, 4, 4, 4, "tan")])
    arm = bone("swing", "body", (-9, 30, 0))
    arm.extend(
        [
            p(-9, 36, 0, 4, 11, 4, "leather"),
            p(-9, 42, 0, 4, 4, 4, "tan"),
            p(-9, 43, 0, 1.6, 10, 1.6, "iron"),
            p(-9, 46, 0, 2, 2, 2, "sky"),
        ]
    )
    for y in (33, 36, 39):
        arm.append(p(-9, y, 0, 4.3, 1, 4.3, "fur"))
    bone("wrist", "swing", (-9, 48, 0))
    chain = bone("chain", "wrist", (-9, 48, 0))
    for i in range(16):
        for s in (-1, 1):
            a = s * 0.7
            chain.append(
                p(-9 + (a if i % 2 else 0), 48 + (0 if i % 2 else a), -1.5 - 3 * i, 0.65, 0.65, 3.5, "steel")
            )
            chain.append(
                p(-9, 48, -1.5 - 3 * i + s * 1.6, 2 if i % 2 else 0.65, 0.65 if i % 2 else 2, 0.6, "iron")
            )
    ball = bone("mace", "chain", (-9, 48, -48))
    ball.extend([p(-9, 48, -48, 6, 6, 6, "iron"), p(-9, 48, -48, 5, 5, 7, "steel")])
    for axis in range(3):
        for s in (-1, 1):
            for j in range(3):
                pos, size = [-9, 48, -48], [2.4 - j * 0.85] * 3
                pos[axis] += s * (3.4 + j)
                size[axis] = 1.1
                ball.append(p(*pos, *size, "shine"))


def animations(mounted, attack):
    clips = {}
    for name, length in (("idle", 2.4), ("walk", 0.8), ("hurt", 0.4), ("death", 1.1), (attack, 0.8)):
        tracks = {}
        clip = clips[name] = dict(animation_length=length, bones=tracks)
        walk, strike = name == "walk", name == attack
        if walk or name == "idle":
            clip["loop"] = True
        if walk:
            clip["stride"] = 2.8 if mounted else 1.6

        def track(b, values, axis=0, channel="rotation", times=None, ease="easeInOutSine"):
            if times is None:
                times = [length * i / (len(values) - 1) for i in range(len(values))]
            keys = tracks.setdefault(b, {})[channel] = {}
            for t, v in zip(times, values):
                vec = [0, 0, 0]
                vec[axis] = v
                keys[str(round(t, 5))] = dict(vector=vec, easing=ease)

        if mounted:
            track("snout", [0, 6 if walk else 3, 0])
            track("boar", [0, 1, 0, 1, 0] if walk else [0, 0.45, 0], 1, "position")
            if walk:
                for s in (-1, 1):
                    for z in (-8, 10):
                        a = s * (30 if z < 0 else -30)
                        track(f"hoof{s}_{z}", [a, -a, a])
            times = [0, 0.15, 0.25, 11 / 30, 0.46, 0.64, 0.8]
            if strike:
                angles = [0, -15, 14, 91, 92, 32, 0]
                track("swing", angles, times=times)
                track("wrist", [-a for a in angles], times=times)
                track("chain", [-360, -200, -80, -11, -7, 0, 0], 1, times=times, ease="linear")
                track("body", [0, -10, 0, 14, 12, 4, 0], times=times)
            elif name == "death":
                track("swing", [0, 70, 100])
                track("wrist", [0, -70, -100])
            else:
                turns = 2 if name == "idle" else 1
                track("chain", [i * 90 for i in range(4 * turns + 1)], 1, ease="linear")
        else:
            track("cape", [12, 28 if walk or strike else 18, 12])
            track("crystal", [0, 90, 180, 270, 360], 1, ease="linear")
            track("sleeve", [-10, -48, -10] if strike else [-16, 17, -16] if walk else [-10, -14, -10])
            if walk:
                for s in (-1, 1):
                    track("leg" + str(s), [s * 24, -s * 24, s * 24])
            if strike:
                times = [0, 0.16, 0.26, 11 / 30, 0.46, 0.8]
                track("staff_arm", [-24, -72, -88, -57, -54, -24], times=times)
                track("staff", [15, 95, 96, 116, 112, 15], times=times)
                track("body", [0, -8, -4, 12, 10, 0], times=times)
            else:
                track("staff_arm", [-24, -29, -24])
                track("staff", [15, 19, 15])
                track("body", [0, 0.6, 0], 1, "position")
        if name == "hurt":
            track("body", [0, -18, 0])
        if name == "death":
            track("root", [0, 12, 85, 90], 2)
            track("root", [0, 1, 9 if mounted else 6, 8 if mounted else 5], 1, "position")
            clip["events"] = [dict(t=0.65, type="sound", sound="troll.body_fall")]
        if strike:
            event = (
                dict(type="hit", shape="line", radius=4.4, width=0.86, knockback=0.35)
                if mounted
                else dict(type="magic_bolt", radius=16)
            )
            clip["events"] = [
                dict(t=11 / 30, type="sound", sound="siegius.cut" if mounted else "siegius.mage"),
                dict(t=11 / 30, **event),
            ]
    return clips


def generate(model, key, title, attack):
    bones = []

    def bone(name, parent, pivot):
        boxes = []
        bones.append((name, parent, pivot, boxes))
        return boxes

    bone("root", None, (0, 0, 0))
    model(bone)
    path = ROOT / "rig_src/examples/creatures" / key
    path.mkdir(exist_ok=True)
    materials = {
        k: (tuple(bytes.fromhex(c)), 3, None, 0, "fur" if k == "fur" else "plain") for k, c in COLORS.items()
    }
    rig = RigConfig("troll")
    rig.floor = 0
    rig.geo, rig.texture = build(
        key,
        bones,
        materials,
        atlas_width=512,
        seed=573 if model == rider else 463,
        visible=(9, 7, 2),
        output_dir=path,
    )
    clips = animations(model == rider, attack)
    config = dict(name=title, idle="idle", walk="walk", hurt="hurt", death="death")
    data = dict(
        format_version="1.8.0", rig=dict(head="head", shadow=1 if model == rider else 0.6), animations=clips
    )
    for name, obj in (("creature", config), ("animations", data)):
        (path / (name + ".json")).write_text(json.dumps(obj, separators=(",", ":")) + "\n")
    dest = ROOT / "dev/src/patch/resources/assets/customnpcs/rig/creatures" / key
    dest.mkdir(exist_ok=True)
    for name in ("model.geo.json", "texture.png", "animations.json", "creature.json", "script.js"):
        (dest / name).write_bytes((path / name).read_bytes())
    scene = Scene(rig)
    for name, t in (("idle", 0.31), (attack, 11 / 30)):
        pose = Clip(name, clips[name]).sample(t)
        pic = scene.renderer.render(
            pose, yaw=42, pitch=-9, size=(680, 490), px_per_unit=6 if model == rider else 9, center=(300, 424)
        )[0]
        pic.save(ROOT / "downloads" / f"{key}-{name}.png")


if __name__ == "__main__":
    generate(mage, "mysterious_man", "Mysterious Man", "cast_bolt")
    generate(rider, "mace_rider", "Mace Rider", "chain_strike")
