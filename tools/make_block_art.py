#!/usr/bin/env python3
"""Draws barrel textures and models for tiers 2-6 (tier 1 stays the vanilla wooden barrel).

    python3 tools/make_block_art.py

Each tier is tougher than the last: iron hoops, an iron cage, an iron drum, a steel drum, a heavy tank.
"""
import json
import random
from pathlib import Path

import make_gui_art as art

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/parcels_questing"
art.OUT = ASSETS / "textures/block"
rgb = art.rgb


def shade(color, by):
    return tuple(max(0, min(255, c + by)) for c in color[:3]) + (255,)


def fill(img, color, seed, noise=6):
    rng = random.Random(seed)
    for y in range(16):
        for x in range(16):
            img.set(x, y, shade(color, rng.randint(-noise, noise)))


def band(img, y, height, color):
    """A raised horizontal hoop: light on top, shadow underneath."""
    for x in range(16):
        for j in range(height):
            img.set(x, y + j, shade(color, 30 if j == 0 else -35 if j == height - 1 else 0))


def rivet(img, x, y, color):
    img.set(x, y, shade(color, 60))
    img.set(x, y + 1, shade(color, -60))


def rounded(img):
    """Darken towards the left and right edges so a flat face reads as a drum."""
    for y in range(16):
        for x, by in ((0, -35), (1, -20), (2, -8), (4, 18), (5, 10), (13, -8), (14, -20), (15, -35)):
            img.set(x, y, shade(img.px[y * 16 + x], by))


def staves(img):
    fill(img, rgb(0x8a6236), 2, 7)
    for x in (0, 4, 8, 12):
        for y in range(16):
            img.set(x, y, rgb(0x54391d))


IRON, DARK_IRON, STEEL, HEAVY = rgb(0xb4b9bd), rgb(0x6c7278), rgb(0x66707d), rgb(0x3b424e)


def side(tier):
    img = art.Image(16, 16)
    if tier == 2:  # wood with two iron hoops
        staves(img)
        band(img, 2, 2, DARK_IRON)
        band(img, 12, 2, DARK_IRON)
    elif tier == 3:  # wood caged in iron
        staves(img)
        for y in (0, 7, 13):
            band(img, y, 3 if y != 7 else 2, IRON)
        for x in (2, 13):
            for y in range(16):
                img.set(x, y, shade(IRON, -15))
            for y in (0, 7, 13):
                rivet(img, x, y, IRON)
    elif tier == 4:  # iron drum
        fill(img, IRON, 4, 4)
        for y in (0, 5, 10, 14):
            band(img, y, 2, shade(IRON, -15))
        rounded(img)
    elif tier == 5:  # steel drum with riveted hoops
        fill(img, STEEL, 5, 3)
        for y in (0, 6, 13):
            band(img, y, 3, shade(STEEL, -12))
            for x in (1, 5, 10, 14):
                rivet(img, x, y, STEEL)
        rounded(img)
        for x in range(6, 10):
            img.set(x, 10, rgb(0x5ec8e8))
            img.set(x, 11, rgb(0x3b93b5))
    else:  # heavy tank: thick plate, rivets, warning stripe, level gauge
        fill(img, HEAVY, 6, 3)
        band(img, 0, 3, shade(HEAVY, 22))
        band(img, 13, 3, shade(HEAVY, 22))
        for x in range(1, 16, 3):
            rivet(img, x, 0, shade(HEAVY, 30))
            rivet(img, x, 13, shade(HEAVY, 30))
        for y in range(4, 7):
            for x in range(16):
                img.set(x, y, rgb(0xf2c230) if (x + y) // 3 % 2 == 0 else rgb(0x22252b))
        rounded(img)
        img.rect(6, 8, 4, 5, rgb(0x1b1e24))
        img.rect(7, 9, 2, 3, rgb(0xffd21f))
    return img


def top(tier):
    img = art.Image(16, 16)
    base = {2: rgb(0x8a6236), 3: rgb(0x8a6236), 4: IRON, 5: STEEL, 6: HEAVY}[tier]
    rim = {2: DARK_IRON, 3: IRON, 4: shade(IRON, -30), 5: shade(STEEL, -30), 6: shade(HEAVY, 25)}[tier]
    fill(img, base, 20 + tier, 5 if tier < 4 else 3)
    if tier < 4:
        for x in (4, 8, 12):
            img.rect(x, 0, 1, 16, rgb(0x54391d))
    width = 1 if tier < 3 else 2
    for i in range(width):
        for k in range(i, 16 - i):
            for x, y in ((k, i), (k, 15 - i), (i, k), (15 - i, k)):
                img.set(x, y, shade(rim, 20 - 30 * i))
    if tier >= 4:  # filler cap
        img.circle(8, 8, 4, shade(base, -40))
        img.circle(8, 8, 2, shade(base, 40))
    if tier >= 5:  # bolts
        for x, y in ((3, 3), (12, 3), (3, 11), (12, 11)):
            rivet(img, x, y, base)
    return img


def cube(start, end, sides, ends):
    faces = {f: {"texture": sides, "uv": [0, 0, 16, 16]} for f in ("north", "south", "east", "west")}
    faces.update({f: {"texture": ends, "uv": [0, 0, 16, 16]} for f in ("up", "down")})
    return {"from": start, "to": end, "faces": faces}


def model(tier):
    inset = 6 - tier
    low, high, height = inset, 16 - inset, 16 - inset
    # Metal barrels get real hoops that stick out; the body is set in to make room for them.
    lip = 0 if tier < 4 else 0.5
    elements = [cube([low + lip, 0, low + lip], [high - lip, height - lip, high - lip], "#side", "#top")]
    if tier >= 4:
        hoops = [(0, 1.5), (height - 1.5, height)]
        if tier == 6:
            hoops.append((height / 2 - 1, height / 2))
        for bottom, upper in hoops:
            elements.append(cube([low, bottom, low], [high, upper, high], "#rim", "#top"))
    if tier == 6:  # a valve on top
        elements.append(cube([6, height - 0.5, 6], [10, 16, 10], "#rim", "#rim"))
    name = f"parcels_questing:block/barrel_{tier}"
    textures = {"particle": name + "_side", "side": name + "_side", "top": name + "_top"}
    if tier >= 4:
        textures["rim"] = name + "_rim"
    return {"parent": "minecraft:block/block", "textures": textures, "elements": elements}


def rim(tier):
    color = {4: shade(IRON, -35), 5: shade(STEEL, -35), 6: shade(HEAVY, 20)}[tier]
    img = art.Image(16, 16)
    fill(img, color, 40 + tier, 3)
    for x in range(1, 16, 4):
        for y in range(1, 16, 4):
            rivet(img, x, y, color)
    return img


def main():
    for tier in range(2, 7):
        side(tier).save(f"barrel_{tier}_side.png")
        top(tier).save(f"barrel_{tier}_top.png")
        if tier >= 4:
            rim(tier).save(f"barrel_{tier}_rim.png")
        path = ASSETS / f"models/block/barrel_tier_{tier}.json"
        path.write_text(json.dumps(model(tier), indent=2) + "\n")
    print("Barrel art written")


if __name__ == "__main__":
    main()
