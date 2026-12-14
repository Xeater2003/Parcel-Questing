#!/usr/bin/env python3
"""Draws the mod's item, block and fluid textures and the block models that use them (all our own art).

    python3 tools/make_art.py

The computer's wallpaper and icons come from make_gui_art.py, barrels 2-6 from make_block_art.py.
Barrel tier 1 deliberately keeps the vanilla wooden barrel.
"""
import json
import math
import random
from pathlib import Path

import make_gui_art as art

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/parcels_questing"
NS = "parcels_questing"
rgb = art.rgb

# One palette for the item sprites; "." is transparent.
PALETTE = {k: rgb(v) for k, v in {
    "k": 0x2b2118, "w": 0xfdf8ea, "c": 0xe9dfc4, "s": 0xc9bc9a, "b": 0xc99457, "B": 0xa9743d, "d": 0x7d5229,
    "t": 0xf0dfae, "r": 0xd8433f, "R": 0x9c2b2b, "l": 0x5b7fd1, "i": 0x8a8f99, "I": 0xc8ccd4, "D": 0x4a4f59,
    "y": 0xffd83a, "Y": 0xe0a91a, "n": 0x3b3f4a,
}.items()}

ITEMS = {
    "van_keys": """
................
................
................
...kkkk.........
..kYyyYk........
.kYk..kYk.......
.kyk..kykkkkkkk.
.kyk..kyyyyyyyk.
.kYk..kYkkkkykk.
..kYyyYk..kyk...
...kkkk...kkk...
....krrk........
....krrrk.......
....kRrrk.......
.....kkk........
................""",
    "rocket_engine": """
................
....kkkkkkkk....
....kIIIIIIk....
....kiiiiiik....
.....kDDDDk.....
....kkkkkkkk....
....kIIIIIik....
...kIIiiiiiik...
...kIiiiiiiDk...
..kIIiiiiiiDDk..
..kIiiiiiiiDDk..
..kkkkkkkkkkkk..
....ryyyyyyr....
.....ryyyyr.....
......ryyr......
.......rr.......""",
    "envelope": """
................
................
................
.kkkkkkkkkkkkkk.
.kswwwwwwwwwwsk.
.kwswwwwwwwwswk.
.kwwswwwwwwswwk.
.kwwwswwwwswwwk.
.kwwwcssssscwwk.
.kwwcwwwwwwcwwk.
.kwcwwwwwwwwcwk.
.kcccccccccccck.
.kkkkkkkkkkkkkk.
................
................
................""",
    "sealed_envelope": """
................
................
................
.kkkkkkkkkkkkkk.
.kswwwwwwwwwwsk.
.kwswwwwwwwwswk.
.kwwswwwwwwswwk.
.kwwwssrrsswwwk.
.kwwwwrrrrwwwwk.
.kwwcwrrRRwcwwk.
.kwcwwwRRwwwcwk.
.kcccccccccccck.
.kkkkkkkkkkkkkk.
................
................
................""",
    "parcel": """
................
................
....kkkkkkkkkkk.
...kbbbbttbbbbk.
..kbbbbttbbbbBk.
.kkkkkkkkkkkkBk.
.kbbbbttbbbbkBk.
.kbbbbttbbbbkBk.
.kbbbbbbbbbbkBk.
.kbbbbbbbbbbkBk.
.kbwwwbbbbbbkBk.
.kbwnwbbbbbbkk..
.kbbbbbbbbbbk...
.kkkkkkkkkkkk...
................
................""",
    "sealed_parcel": """
................
................
....kkkkkkkkkkk.
...kbbbbrrbbbbk.
..kbbbbrrbbbbBk.
.kkkkkkkkkkkkBk.
.kbbbbrrbbbbkRk.
.kbbbbrrbbbbkBk.
.krrrrrrrrrrkBk.
.krrrrrrrrrrkBk.
.kbbbbrrbbbbkBk.
.kbbbbrrbbbbkk..
.kbbbbrrbbbbk...
.kkkkkkkkkkkk...
................
................""",
    "contract": """
................
...kkkkkkkkkk...
..kwwwwwwwwwwk..
..kwnnnnnnwwwk..
..kwwwwwwwwwwk..
..kwnnnnnnnnwk..
..kwwwwwwwwwwk..
..kwnnnnnnnwwk..
..kwwwwwwwwwwk..
..kwnnnnwwwwwk..
..kwwwwwwwrrwk..
..kwwnlnwrrrrk..
..kwlwwlwwrrwk..
..kwwwwwwwwRwk..
...kkkkkkkkkk...
................""",
    "letter": """
................
..kkkkkkkkkkkk..
..kcccccccccck..
..kclllllllcck..
..kcccccccccck..
..kcllllllllck..
..kcccccccccck..
..kcllllllccck..
..kcccccccccck..
..kcllllllllck..
..kcccccccccck..
..kcccccllllck..
..kcccccccccck..
..kksskksskksk..
................
................""",
    "upgrade_base": """
................
................
....i.i.i.i.....
...kkkkkkkkkk...
..ikIIIIIIIIki..
...kIiiiiiiIk...
..ikIiDDDDiIki..
...kIiDnnDiIk...
..ikIiDnnDiIki..
...kIiDDDDiIk...
..ikIiiiiiiIki..
...kIIIIIIIIk...
...kkkkkkkkkk...
....i.i.i.i.....
................
................""",
}
TIER_COLOURS = [0xd9824b, 0xdfe3e8, 0xf6cb45, 0x3fd17a, 0x52d6e8, 0xb26ce6]


def shade(color, by):
    return tuple(max(0, min(255, c + by)) for c in color[:3]) + (color[3],)


def sprite(rows, extra=None):
    img = art.Image(16, 16)
    colors = dict(PALETTE, **(extra or {}))
    for y, row in enumerate(rows.strip("\n").split("\n")):
        for x, ch in enumerate(row):
            if ch != ".":
                img.set(x, y, colors[ch])
    return img


def noise(color, seed, amount=6, w=16, h=16):
    rng = random.Random(seed)
    img = art.Image(w, h)
    for y in range(h):
        for x in range(w):
            img.set(x, y, shade(rgb(color), rng.randint(-amount, amount)))
    return img


def frame(img, color, x=0, y=0, w=16, h=16):
    """A bevel: light on the top and left, dark on the bottom and right."""
    for i in range(w):
        img.set(x + i, y, shade(rgb(color), 30))
        img.set(x + i, y + h - 1, shade(rgb(color), -35))
    for j in range(h):
        img.set(x, y + j, shade(rgb(color), 20))
        img.set(x + w - 1, y + j, shade(rgb(color), -25))


def save(img, kind, name):
    art.OUT = ASSETS / "textures" / kind
    img.save(name + ".png")


def item_textures():
    for name, rows in ITEMS.items():
        save(sprite(rows), "item", name)
    # Upgrades: the same chip in the tier's colour, with one pip per tier.
    for tier, colour in enumerate(TIER_COLOURS, 1):
        img = sprite(ITEMS["upgrade_base"], {"I": shade(rgb(colour), 30), "i": rgb(colour), "D": shade(rgb(colour), -70)})
        for pip in range(tier):
            img.set(2 + pip * 2, 14, rgb(colour))
            img.set(2 + pip * 2, 15, shade(rgb(colour), -60))
        save(img, "item", f"upgrade_tier_{tier}")
    save(sprite("""
................
................
....kkkkkkk.....
...kI.....Ik....
..kI.......Ik...
..kkkkkkkkkkk...
..kyyyyyyyyyk...
..kIyYyyyYyIk...
..kIIIIIIIIIk...
...kIiiyiiik....
...kIiyyiiik....
...kIiiyiiik....
....kIiiiik.....
....kkkkkkk.....
................
................"""), "item", "liquid_energy_bucket")


def fluid_textures():
    """Glowing yellow liquid with slow waves; 16 animation frames."""
    for name, size, drift in (("liquid_energy_still", 16, 0), ("liquid_energy_flow", 32, 1)):
        frames = 16
        img = art.Image(size, size * frames)
        for f in range(frames):
            t = f / frames * 2 * math.pi
            for y in range(size):
                for x in range(size):
                    u, v = x / 16 * 2 * math.pi, (y - drift * f * size / frames) / 16 * 2 * math.pi
                    wave = math.sin(u + t) + math.sin(v * 2 - t) + math.sin(u + v + t)
                    color = 0xfff39a if wave > 1.7 else 0xffd83a if wave > 0.4 else 0xf4bd1f if wave > -1.2 else 0xe0a315
                    img.set(x, y + f * size, rgb(color))
        save(img, "block", name)
        (ASSETS / "textures/block" / f"{name}.png.mcmeta").write_text('{"animation":{"frametime":3}}\n')


def cardboard(tier):
    tape = [0xe8e2d2, 0x7cc04b, 0x4aa8e0, 0xc55fd1, 0xf08a2e, 0xd8433f][tier - 1]
    side = noise(0xc29257, tier, 5)
    for y in range(3, 16, 4):
        for x in range(16):
            side.set(x, y, shade(side.px[y * 16 + x], -9))
    frame(side, 0xc29257)
    side.rect(6, 0, 4, 5, rgb(tape))
    side.rect(6, 4, 4, 1, shade(rgb(tape), -40))
    # A label with one mark per tier.
    side.rect(2, 8, 12, 6, rgb(0xfdf8ea))
    for i in range(tier):
        side.rect(3 + (i % 3) * 4, 9 + (i // 3) * 3, 2, 2, rgb(0x3b3f4a))
    top = noise(0xcf9f62, 30 + tier, 5)
    frame(top, 0xcf9f62)
    top.rect(1, 7, 14, 1, rgb(0x8c6433))
    top.rect(6, 0, 4, 16, rgb(tape))
    top.rect(6, 0, 1, 16, shade(rgb(tape), 30))
    top.rect(9, 0, 1, 16, shade(rgb(tape), -40))
    save(side, "block", f"box_{tier}_side")
    save(top, "block", f"box_{tier}_top")


def metal(seed, color=0x8d939e):
    img = noise(color, seed, 3)
    frame(img, color)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.set(x, y, shade(rgb(color), 45))
        img.set(x, y + 1, shade(rgb(color), -45))
    return img


def block_textures():
    for tier in range(1, 7):
        cardboard(tier)

    # Mailbox: red painted tin, a slot on the front, and a yellow flag that stands out against it.
    body = noise(0xc1302c, 1, 3)
    frame(body, 0xc1302c)
    save(body, "block", "mailbox_side")
    front = noise(0xc1302c, 2, 3)
    frame(front, 0xc1302c)
    front.rect(4, 7, 8, 2, rgb(0x3a0d0c))
    front.rect(4, 9, 8, 1, rgb(0xee8a86))
    front.rect(6, 11, 4, 3, rgb(0xfdf8ea))
    front.rect(7, 12, 2, 1, rgb(0xd8433f))
    save(front, "block", "mailbox_front")
    flag = noise(0xf2c230, 3, 4)
    frame(flag, 0xf2c230)
    save(flag, "block", "mailbox_flag")

    wood = noise(0x8a6236, 4, 7)
    for x in (0, 5, 10, 15):
        for y in range(16):
            wood.set(x, y, rgb(0x5e4023))
    save(wood, "block", "post_wood")

    cork = noise(0xc8955a, 5, 18)
    save(cork, "block", "board_cork")
    paper = noise(0xfdf8ea, 6, 3)
    for y in (4, 7, 10, 13):
        paper.rect(2, y, 12 - (y % 3) * 2, 1, rgb(0x6b7690))
    paper.rect(7, 0, 2, 2, rgb(0xd8433f))
    save(paper, "block", "board_paper")

    case = noise(0xd9d5c9, 7, 3)
    frame(case, 0xd9d5c9)
    save(case, "block", "computer_case")
    for name, lit in (("computer_off", False), ("computer_on", True)):
        screen = noise(0x1b2130, 8, 2)
        if lit:
            for y in range(16):
                screen.rect(0, y, 16, 1, art.mix(rgb(0x4a93dd), rgb(0xcdeafc), y / 12 if y < 12 else 1))
            for x in range(16):
                for y in range(int(9 + math.sin(x / 3)), 14):
                    screen.set(x, y, rgb(0x64b047))
            screen.rect(0, 14, 16, 2, rgb(0x202736))
            for y, c in ((2, 0x2f6bd8), (5, 0xf0942a), (8, 0xf2c230)):
                screen.rect(2, y, 2, 2, rgb(c))
        else:
            for i in range(5):
                screen.set(3 + i, 7 - i, rgb(0x39445c))
        save(screen, "block", name)
    keys = noise(0x3b3f4a, 9, 2)
    for y in range(1, 15, 3):
        for x in range(1, 15, 3):
            keys.rect(x, y, 2, 2, rgb(0xd9d5c9))
    save(keys, "block", "computer_keys")

    save(metal(10), "block", "machine_side")
    top = metal(11)
    top.rect(4, 4, 8, 8, rgb(0x3b3f4a))
    top.rect(5, 5, 6, 6, rgb(0xc99457))
    top.rect(7, 5, 2, 6, rgb(0xf0dfae))
    save(top, "block", "packager_top")
    front = metal(12)
    front.rect(3, 4, 10, 9, rgb(0x2b2f38))
    for x in (4, 7, 10):
        front.rect(x, 5, 2, 7, rgb(0x4a4f59))
    front.rect(6, 8, 4, 4, rgb(0xc99457))
    front.rect(7, 8, 2, 4, rgb(0xf0dfae))
    front.rect(3, 2, 2, 1, rgb(0x3fd17a))
    save(front, "block", "packager_front")

    top = metal(13)
    top.circle(8, 8, 5, rgb(0x3b3f4a))
    top.circle(8, 8, 3, rgb(0xffd83a))
    save(top, "block", "liquifier_top")
    front = metal(14)
    front.round(3, 3, 10, 10, 3, rgb(0x2b2f38))
    front.rect(4, 8, 8, 4, rgb(0xf4bd1f))
    front.rect(4, 7, 8, 1, rgb(0xfff39a))
    for x, y in ((9, 4), (8, 5), (7, 6), (8, 7), (9, 7), (8, 8), (7, 9)):
        front.set(x, y, rgb(0xffffff))
    save(front, "block", "liquifier_front")

    pad = metal(15, 0x5a606b)
    for i in range(16):
        if (i // 2) % 2 == 0:
            for j in range(2):
                pad.set(i, j, rgb(0xf2c230))
                pad.set(i, 15 - j, rgb(0xf2c230))
                pad.set(j, i, rgb(0xf2c230))
                pad.set(15 - j, i, rgb(0xf2c230))
    pad.circle(8, 8, 5, rgb(0xf2c230))
    pad.circle(8, 8, 4, rgb(0x5a606b))
    pad.rect(6, 6, 4, 4, rgb(0xc99457))
    pad.rect(7, 6, 2, 4, rgb(0xf0dfae))
    save(pad, "block", "pad_top")

    save(metal(16, 0x3b424e), "block", "drone_body")
    rotor = art.Image(16, 16)
    rotor.circle(8, 8, 8, (200, 208, 220, 70))
    rotor.rect(0, 7, 16, 2, rgb(0x20242c))
    rotor.circle(8, 8, 2, rgb(0x8d939e))
    save(rotor, "block", "drone_rotor")
    light = noise(0x52d6e8, 17, 8)
    save(light, "block", "drone_light")
    save(noise(0xb98b52, 18, 6), "item", "advancement_background")


def tex(name):
    return f"{NS}:block/{name}"


def cube(start, end, texture, **faces):
    """A cuboid; keyword arguments name faces that use a different texture, stretched over the whole face."""
    out = {f: {"texture": texture} for f in ("north", "south", "east", "west", "up", "down")}
    for face, other in faces.items():
        out[face] = {"texture": other, "uv": [0, 0, 16, 16]}
    return {"from": start, "to": end, "faces": out}


def model(name, textures, elements, folder="block"):
    path = ASSETS / "models" / folder / f"{name}.json"
    path.parent.mkdir(exist_ok=True)
    for element in elements:
        if min(element["from"]) < 0 or max(element["to"]) > 16:
            for face in element["faces"].values():
                face.setdefault("uv", [0, 0, 16, 16])
    data = {"parent": "minecraft:block/block", "textures": {k: tex(v) for k, v in textures.items()}, "elements": elements}
    if name.startswith("bulletin_board"):
        data["display"] = {"gui": {"rotation": [0, 180, 0], "scale": [0.9, 0.9, 0.9]}}
    path.write_text(json.dumps(data, indent=2) + "\n")


def flat_item(name):
    path = ASSETS / "models/item" / f"{name}.json"
    path.write_text(json.dumps({"parent": "minecraft:item/generated",
                                "textures": {"layer0": f"{NS}:item/{name}"}}, indent=2) + "\n")


def models():
    for name in list(ITEMS) + [f"upgrade_tier_{t}" for t in range(1, 7)] + ["liquid_energy_bucket"]:
        flat_item(name)

    for tier in range(1, 7):
        i = 6 - tier
        model(f"cardboard_box_tier_{tier}", {"particle": f"box_{tier}_side", "side": f"box_{tier}_side", "top": f"box_{tier}_top"},
              [cube([i, 0, i], [16 - i, 16 - 2 * i, 16 - i], "#side", north="#side", south="#side", east="#side",
                    west="#side", up="#top", down="#top")])

    textures = {"particle": "mailbox_side", "side": "mailbox_side", "front": "mailbox_front", "flag": "mailbox_flag"}
    body = [cube([2, 0, 2], [14, 8, 14], "#side", north="#front"),
            # A rounded lid in two steps.
            cube([2.5, 8, 2], [13.5, 10, 14], "#side"), cube([4, 10, 2], [12, 11, 14], "#side")]
    model("mailbox", textures, body + [cube([14, 3, 7], [15, 4, 13], "#flag"), cube([14, 3, 11], [15, 6, 13], "#flag")])
    model("mailbox_mail", textures, body + [cube([14, 3, 7], [15, 15, 8], "#flag"), cube([14, 11, 8], [15, 15, 13], "#flag")])

    model("mailbox_post", {"particle": "post_wood", "wood": "post_wood"},
          [cube([6, 0, 6], [10, 14, 10], "#wood"), cube([3, 14, 3], [13, 16, 13], "#wood")])

    model("bulletin_board", {"particle": "post_wood", "wood": "post_wood", "cork": "board_cork", "paper": "board_paper"},
          [cube([1, 2, 15], [15, 14, 16], "#cork"),
           cube([0, 1, 14], [16, 2, 16], "#wood"), cube([0, 14, 14], [16, 15, 16], "#wood"),
           cube([0, 2, 14], [1, 14, 16], "#wood"), cube([15, 2, 14], [16, 14, 16], "#wood"),
           cube([2, 6, 14.8], [7, 13, 15], "#paper", north="#paper"),
           cube([8, 8, 14.8], [14, 13, 15], "#paper", north="#paper"),
           cube([9, 3, 14.8], [13, 7, 15], "#paper", north="#paper")])

    for name, screen in (("computer", "computer_off"), ("computer_on", "computer_on")):
        model(name, {"particle": "computer_case", "case": "computer_case", "screen": screen, "keys": "computer_keys"},
              [cube([4, 0, 8], [12, 1, 13], "#case"), cube([7, 1, 10], [9, 4, 11], "#case"),
               cube([1, 4, 9], [15, 15, 12], "#case"), cube([2, 5, 8.9], [14, 14, 9], "#case", north="#screen"),
               cube([2, 0, 2], [14, 1, 6], "#case", up="#keys")])

    for name, front, top in (("packager", "packager_front", "packager_top"),
                             ("energy_liquifier", "liquifier_front", "liquifier_top")):
        model(name, {"particle": "machine_side", "side": "machine_side", "front": front, "top": top},
              [cube([0, 0, 0], [16, 16, 16], "#side", north="#front", up="#top")])

    model("drone_pad", {"particle": "machine_side", "side": "machine_side", "top": "pad_top"},
          [cube([0, 0, 0], [16, 3, 16], "#side", up="#top")])

    # The drone is an item model, drawn by its renderer.
    parts = [cube([5, 6, 5], [11, 10, 11], "#body"), cube([7, 10, 7], [9, 11, 9], "#light"),
             cube([6, 7, 4.9], [10, 9, 5], "#light")]
    for x, z in ((0, 0), (11, 0), (0, 11), (11, 11)):
        arm_x, arm_z = (2, 2 if z == 0 else 13)
        arm_x = 2 if x == 0 else 13
        parts += [cube([min(arm_x, 5) if x == 0 else 11, 8, arm_z], [5 if x == 0 else arm_x + 1, 9, arm_z + 1], "#body"),
                  cube([arm_x, 8, arm_z], [arm_x + 1, 10, arm_z + 1], "#body"),
                  cube([x, 10, z], [x + 5, 10.1, z + 5], "#rotor", up="#rotor", down="#rotor"),
                  cube([4 if x == 0 else 11, 3, 5 if z == 0 else 10], [5 if x == 0 else 12, 6, 6 if z == 0 else 11], "#body")]
    model("drone", {"particle": "drone_body", "body": "drone_body", "rotor": "drone_rotor", "light": "drone_light"},
          parts, folder="item")


def vehicle_textures():
    body = noise(0xc1302c, 40, 3); frame(body, 0xc1302c); body.rect(0, 9, 16, 2, rgb(0xfdf8ea)); save(body, "block", "van_body")
    glass = noise(0x6fb4e8, 41, 3); frame(glass, 0x3b424e); glass.rect(3, 3, 3, 8, rgb(0xcdeafc)); save(glass, "block", "van_glass")
    tyre = noise(0x22252c, 42, 3); tyre.circle(8, 8, 4, rgb(0x8d939e)); save(tyre, "block", "van_wheel")
    hull = noise(0xe8eaf0, 43, 3); frame(hull, 0xd4d7df)
    hull.circle(8, 7, 4, rgb(0x2f6bd8)); hull.circle(8, 7, 2, rgb(0xcdeafc)); save(hull, "block", "rocket_hull")
    save(noise(0xd8433f, 44, 5), "block", "rocket_red")
    station_textures()


def station_textures():
    """The garage's building materials, and the launch pad as one 48 x 48 picture cut into nine tiles."""
    wall = noise(0xe4dcc8, 45, 3)
    for x in range(0, 16, 4):
        wall.rect(x, 0, 1, 16, rgb(0xf4eedd))
        wall.rect(x + 3, 0, 1, 16, rgb(0xc4bba4))
    save(wall, "block", "garage_wall")

    brick = noise(0xa8483a, 46, 8)
    for y in range(0, 16, 4):
        brick.rect(0, y + 3, 16, 1, rgb(0xd5c9b4))
        for x in range(3 if y % 8 else 7, 16, 8):
            brick.rect(x, y, 1, 3, rgb(0xd5c9b4))
    save(brick, "block", "garage_brick")

    window = noise(0xe4dcc8, 45, 3)
    window.rect(1, 2, 14, 12, rgb(0x5a3b2c))
    window.rect(2, 3, 12, 10, rgb(0x7fc0ea))
    for i in range(4):
        window.rect(3 + i, 7 - i, 1, 2, rgb(0xd6efff))
    window.rect(7, 3, 2, 10, rgb(0x5a3b2c))
    window.rect(0, 14, 16, 1, rgb(0xf4eedd))
    save(window, "block", "garage_window")

    steel = noise(0x3b424e, 47, 3)
    steel.rect(0, 0, 1, 16, rgb(0x5a6270))
    steel.rect(15, 0, 1, 16, rgb(0x262b33))
    save(steel, "block", "garage_pillar")

    shutter = noise(0xaab0ba, 48, 2)
    for y in range(0, 16, 3):
        shutter.rect(0, y, 16, 1, rgb(0x6c737f))
    save(shutter, "block", "garage_shutter")

    fascia = noise(0xb93632, 49, 4)
    fascia.rect(0, 0, 16, 2, rgb(0xfdf8ea))
    fascia.rect(0, 14, 16, 2, rgb(0x7d2220))
    save(fascia, "block", "garage_fascia")

    # A parcel on a cream plate.
    sign = noise(0xb93632, 49, 4)
    sign.rect(2, 2, 12, 12, rgb(0xfdf8ea))
    sign.rect(4, 5, 8, 7, rgb(0x7d5229))
    sign.rect(5, 6, 6, 5, rgb(0xc99457))
    sign.rect(5, 4, 6, 1, rgb(0xe0b070))
    sign.rect(7, 4, 2, 7, rgb(0xf0dfae))
    save(sign, "block", "garage_sign")

    roof = noise(0x4a4f59, 50, 5)
    for y in range(0, 16, 4):
        roof.rect(0, y, 16, 1, rgb(0x353a43))
        for x in range(2 if y % 8 else 6, 16, 8):
            roof.rect(x, y, 1, 4, rgb(0x353a43))
    save(roof, "block", "garage_roof")

    floor = noise(0x80848c, 51, 5)
    frame_line = rgb(0x70747c)
    floor.rect(0, 0, 16, 1, frame_line)
    floor.rect(0, 0, 1, 16, frame_line)
    save(floor, "block", "garage_floor")
    edge = noise(0xf2c230, 52, 4)
    save(edge, "block", "garage_line")

    rng = random.Random(53)
    pad = art.Image(48, 48)
    for y in range(48):
        for x in range(48):
            concrete = shade(rgb(0x8d9098), rng.randint(-4, 4))
            from_edge = min(x, y, 47 - x, 47 - y)
            d = math.hypot(x - 23.5, y - 23.5)
            colour = concrete
            if from_edge < 4:
                colour = rgb(0xf2c230) if (x + y) % 8 < 4 else rgb(0x2b2f38)
            elif from_edge == 4:
                colour = rgb(0x5b5f68)
            elif d < 4:
                colour = rgb(0xd8433f)
            elif d < 11:
                # The flame pit, with a grate over it.
                colour = rgb(0x555b66) if x % 4 == 1 or y % 4 == 1 else rgb(0x22252c)
            elif d < 13:
                colour = rgb(0x4a4f59)
            elif 17 <= d < 19.5:
                colour = rgb(0xfdf8ea)
            elif abs(x - y) < 2 or abs(x + y - 47) < 2:
                colour = rgb(0x767a83) if d > 19.5 else concrete
            pad.set(x, y, colour)
    for cx in (8, 39):
        for cy in (8, 39):
            pad.circle(cx, cy, 2, rgb(0x2b2f38))
            pad.set(cx, cy, rgb(0xff6a5c))
    for col in range(3):
        for row in range(3):
            tile = art.Image(16, 16)
            for x in range(16):
                for y in range(16):
                    tile.set(x, y, pad.px[(row * 16 + y) * 48 + col * 16 + x])
            save(tile, "block", f"pad_{col}_{row}")
    save(pad, "block", "pad_full")
    console = metal(54, 0x3b424e)
    console.rect(3, 3, 10, 7, rgb(0x14161a))
    console.rect(4, 4, 8, 5, rgb(0x52d6e8))
    console.rect(5, 5, 4, 1, rgb(0x14161a))
    console.rect(5, 7, 6, 1, rgb(0x14161a))
    for x, c in ((4, 0xd8433f), (7, 0xf2c230), (10, 0x3fd17a)):
        console.rect(x, 12, 2, 2, rgb(c))
    save(console, "block", "pad_console")


def station_models():
    """The garage and launch pad are 3 x 3; every position has its own piece, drawn facing north (front at -z)."""
    garage = {"particle": "garage_wall", **{k: f"garage_{k}" for k in (
        "wall", "brick", "window", "pillar", "shutter", "fascia", "sign", "roof", "floor", "line")}}
    pad = {"particle": "pad_console", "side": "garage_pillar", "console": "pad_console", "full": "pad_full"}
    facings = {"north": 0, "east": 90, "south": 180, "west": 270}

    def variant(name, y):
        return {"model": f"{NS}:block/{name}", "y": y} if y else {"model": f"{NS}:block/{name}"}

    def states(block, variants):
        (ASSETS / "blockstates" / f"{block}.json").write_text(json.dumps({"variants": variants}, indent=2) + "\n")

    def wall(x0, z0, x1, z1, height, texture="#wall"):
        """A stretch of wall, on a brick base along the ground."""
        if height == 0:
            return [cube([x0, 0, z0], [x1, 7, z1], "#brick"), cube([x0, 7, z0], [x1, 16, z1], texture)]
        return [cube([x0, 0, z0], [x1, 16, z1], texture)]

    def garage_part(side, depth, height):
        # Seen from the front, side 0 is on the east edge and side 2 on the west.
        # No two faces may share a plane, or they flicker: everything else stops where a side wall starts.
        outer = (13, 16) if side == 0 else (0, 3)
        left, right = 3 if side == 2 else 0, 13 if side == 0 else 16
        parts = []
        if height == 0:
            parts.append(cube([left, 0, 0], [right, 2, 13 if depth == 2 else 16], "#floor"))
            if depth == 0:
                parts.append(cube([left, 2, 0.5], [right, 2.1, 2.5], "#line"))
        if height < 2:
            if depth == 2:
                parts += wall(left, 13, right, 16, height)
            if side != 1:
                window = "#window" if depth == 1 and height == 1 else "#wall"
                parts += wall(outer[0], 0, outer[1], 16, height, window)
                if depth == 0:
                    parts.append(cube([12 if side == 0 else -0.2, 0, -0.5], [16.2 if side == 0 else 4, 16, 3.5], "#pillar"))
            return parts
        parts.append(cube([0, 8, 0], [16, 11, 16], "#roof"))
        # Walls up to the roof, and a low rim around the top of it.
        if depth == 2:
            parts += [cube([left, 0, 13], [right, 8, 16], "#wall"),
                      cube([2 if side == 2 else 0, 11, 14], [14 if side == 0 else 16, 13, 16], "#pillar")]
        if side != 1:
            parts += [cube([outer[0], 0, 0], [outer[1], 8, 16], "#wall"),
                      cube([14 if side == 0 else 0, 11, 0], [16 if side == 0 else 2, 13, 16], "#pillar")]
        if depth == 0:
            # The sign board over the door, with the shutter rolled up behind it.
            front = "#sign" if side == 1 else "#fascia"
            parts += [cube([-0.2 if side == 2 else 0, 3, -0.6], [16.2 if side == 0 else 16, 15, 1.4], "#fascia", north=front),
                      cube([left, 1, 1.4], [right, 4, 4], "#shutter")]
        return parts

    garage_parts, pad_parts = {}, {}
    for side in range(3):
        for depth in range(3):
            tile = {**pad, "top": f"pad_{2 - side}_{depth}"}
            parts = [cube([0, 0, 0], [16, 3, 16], "#side")]
            parts[0]["faces"]["up"] = {"texture": "#top", "uv": [0, 0, 16, 16]}
            if side == 1 and depth == 0:
                # The block you placed: it carries the launch console.
                console = cube([4, 3, 0.5], [12, 10, 4.5], "#side", north="#console")
                model("launch_pad", tile, parts + [console])
            else:
                model(f"pad/{side}{depth}", tile, parts)
            for height in range(3):
                name = f"garage/{side}{depth}{height}"
                model(name, garage, garage_part(side, depth, height))
                for facing, y in facings.items():
                    key = f"depth={depth},facing={facing},height={height},side={side}"
                    garage_parts[key] = variant(name, y)
                    # The pad is one layer; the other heights and the console's place never appear as parts.
                    pad_parts[key] = variant("launch_pad" if side == 1 and depth == 0 else f"pad/{side}{depth}", y)
    model("van_garage", garage, garage_part(1, 0, 0))
    states("van_garage_part", garage_parts)
    states("launch_pad_part", pad_parts)
    # In the inventory they show as a small version of the whole thing.
    model("van_garage", garage, [
        cube([0, 0, 0], [16, 1, 16], "#floor"), *[cube(a, b, "#brick") for a, b in (
            ([0, 1, 13], [16, 4, 16]), ([0, 1, 0], [2, 4, 13]), ([14, 1, 0], [16, 4, 13]))],
        *[cube(a, b, "#wall") for a, b in (([0, 4, 13], [16, 10, 16]), ([0, 4, 0], [2, 10, 13]), ([14, 4, 0], [16, 10, 13]))],
        cube([0, 10, 0], [16, 12, 16], "#roof"), cube([-0.1, 9, -0.2], [16.1, 13, 1], "#fascia"),
        cube([5, 8, -0.4], [11, 14, 1], "#fascia", north="#sign")], folder="item")
    model("launch_pad", pad, [cube([0, 0, 0], [16, 2, 16], "#side", up="#full"),
                              cube([5, 2, 1], [11, 7, 4], "#side", north="#console")], folder="item")


def vehicle_models():
    station_models()
    wheels = [cube([x, 1, z], [x + 2, 5, z + 4], "#side" if False else "#wheel",
                   east="#wheel", west="#wheel") for x in (2, 12) for z in (2, 11)]
    model("van", {"particle": "van_body", "body": "van_body", "glass": "van_glass", "wheel": "van_wheel"},
          [cube([3, 3, 0], [13, 13, 10], "#body"),
           cube([3, 3, 10], [13, 8, 16], "#body"),
           cube([3.5, 8, 10], [12.5, 12, 14], "#body", south="#glass", east="#glass", west="#glass")] + wheels,
          folder="item")
    model("rocket", {"particle": "rocket_hull", "hull": "rocket_hull", "red": "rocket_red"},
          [cube([5, 2, 5], [11, 12, 11], "#hull"),
           cube([5.5, 12, 5.5], [10.5, 14, 10.5], "#red"), cube([6.5, 14, 6.5], [9.5, 16, 9.5], "#red"),
           cube([6, 0, 6], [10, 2, 10], "#red"), cube([4.8, 4, 4.8], [11.2, 5, 11.2], "#red"),
           cube([3, 0, 7.5], [5, 6, 8.5], "#red"), cube([11, 0, 7.5], [13, 6, 8.5], "#red"),
           cube([7.5, 0, 3], [8.5, 6, 5], "#red"), cube([7.5, 0, 11], [8.5, 6, 13], "#red")],
          folder="item")


def main():
    item_textures()
    fluid_textures()
    block_textures()
    models()
    vehicle_textures()
    vehicle_models()
    for name in ("van_keys", "rocket_engine"):
        flat_item(name)
    print("Art written")


if __name__ == "__main__":
    main()
