#!/usr/bin/env python3
"""Draws the computer's wallpaper and icons (our own art) as PNGs. No libraries needed.

    python3 tools/make_gui_art.py
"""
import math
import random
import struct
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/parcels_questing/textures/gui"


def rgb(value, alpha=255):
    return (value >> 16 & 255, value >> 8 & 255, value & 255, alpha)


class Image:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.px = [(0, 0, 0, 0)] * (w * h)

    def set(self, x, y, color):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = color

    def rect(self, x, y, w, h, color):
        for j in range(y, y + h):
            for i in range(x, x + w):
                self.set(i, j, color)

    def round(self, x, y, w, h, r, color):
        for j in range(h):
            for i in range(w):
                dx = max(r - i - 0.5, i + 0.5 - (w - r), 0)
                dy = max(r - j - 0.5, j + 0.5 - (h - r), 0)
                if dx * dx + dy * dy <= r * r:
                    self.set(x + i, y + j, color)

    def circle(self, cx, cy, r, color):
        self.round(cx - r, cy - r, r * 2, r * 2, r, color)

    def save(self, name):
        raw = b"".join(b"\0" + bytes(c for p in self.px[y * self.w:(y + 1) * self.w] for c in p) for y in range(self.h))

        def chunk(kind, data):
            return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

        OUT.mkdir(parents=True, exist_ok=True)
        (OUT / name).write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0))
                                 + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(4))


def wallpaper():
    """A summer valley: sky, far mountains, a lake, rolling hills, a road with a mailbox."""
    w, h = 640, 472  # drawn at half size in game, so it stays smooth
    rng = random.Random(7)
    img = Image(w, h)
    for y in range(h):
        img.rect(0, y, w, 1, mix(rgb(0x3f86d8), rgb(0xcdeafc), min(1, y / 270)))
    for r, a in ((62, 40), (48, 70)):
        for y in range(70 - r, 70 + r):
            for x in range(500 - r, 500 + r):
                if (x - 500) ** 2 + (y - 70) ** 2 <= r * r:
                    img.set(x, y, mix(img.px[y * w + x], rgb(0xfff3b0), a / 255))
    img.circle(500, 70, 32, rgb(0xfff1a8))
    for cx, cy, s in ((110, 80, 1.2), (300, 50, 0.8), (400, 140, 0.6), (600, 160, 0.9)):
        for dx, dy, r in ((-34, 8, 18), (-10, -4, 28), (20, 2, 22), (42, 10, 14)):
            img.circle(int(cx + dx * s), int(cy + dy * s), int(r * s), rgb(0xf6fbff))
        img.rect(int(cx - 48 * s), int(cy + 12 * s), int(100 * s), int(13 * s), rgb(0xf6fbff))

    def ridge(base, waves, color, shade=None):
        for x in range(w):
            top = int(base + sum(a * math.sin(x / f + p) for a, f, p in waves))
            for y in range(max(0, top), h):
                img.set(x, y, mix(rgb(color), rgb(shade or color), min(1, (y - top) / 120)))

    for peak, height, half in ((90, 130, 150), (270, 90, 120), (520, 150, 170)):
        for x in range(max(0, peak - half), min(w, peak + half)):
            top = int(290 - height * (1 - abs(x - peak) / half) + 4 * math.sin(x / 7))
            for y in range(top, 300):
                snow = y < 290 - height + 34 + 6 * math.sin(x / 5)
                img.set(x, y, rgb(0xeef6fb) if snow else rgb(0x6f8fbf if x < peak else 0x5d7cae))
    ridge(285, [(10, 60, 1), (5, 23, 0)], 0x5f9a78, 0x4c8466)
    for y in range(306, 345):
        img.rect(0, y, w, 1, mix(rgb(0x8fcdf0), rgb(0x3d8fc9), (y - 306) / 39))
    for _ in range(70):
        img.rect(rng.randrange(w), rng.randrange(310, 340), rng.randrange(6, 20), 1, rgb(0xd8f1ff))
    ridge(342, [(16, 95, 2), (6, 37, 1)], 0x79c25a, 0x559c44)
    ridge(398, [(22, 130, 4.4), (5, 41, 0)], 0x64b047, 0x3d8232)
    # The road winds from the bottom into the hills.
    for y in range(372, h):
        t = (y - 372) / (h - 372)
        cx = 330 + 90 * math.sin(t * 3.6) - 40 * t
        half = 3 + 30 * t * t
        img.rect(int(cx - half), y, int(half * 2), 1, rgb(0xd9b98a))
        img.rect(int(cx - half), y, max(1, int(half / 8)), 1, rgb(0xb89466))

    def tree(x, y, s):
        img.rect(x - int(2 * s), y, int(4 * s), int(12 * s), rgb(0x6b4a2b))
        for i, width in enumerate((12, 18, 24)):
            top = y - int((30 - i * 10) * s)
            for j in range(int(14 * s)):
                half = int(width * s * j / (14 * s) / 1.2) + 1
                img.rect(x - half, top + j, half, 1, rgb(0x2f7a43))
                img.rect(x, top + j, half, 1, rgb(0x25633a))

    for x, y, s in ((40, 372, 1), (70, 384, 1.3), (110, 368, 0.9), (548, 362, 0.9), (584, 378, 1.4), (622, 366, 1)):
        tree(x, y, s)
    for _ in range(420):
        x, y = rng.randrange(w), rng.randrange(400, h)
        if img.px[y * w + x][1] > img.px[y * w + x][0] + 30:
            img.rect(x, y, 2, 2, rgb(rng.choice((0xffffff, 0xffe066, 0xff9db0, 0x9ad66a))))
    # A mailbox by the road.
    img.rect(428, 410, 6, 30, rgb(0x6b4a2b))
    img.round(414, 388, 34, 24, 10, rgb(0xc1302c))
    img.rect(414, 404, 34, 8, rgb(0xc1302c))
    img.rect(419, 398, 14, 3, rgb(0x3a0d0c))
    img.rect(446, 376, 3, 24, rgb(0x9a7a12))
    img.rect(449, 376, 12, 9, rgb(0xf2c230))
    img.save("wallpaper.png")


def tile(top, bottom):
    img = Image(64, 64)
    img.round(2, 4, 60, 60, 14, rgb(0x000000, 60))
    img.round(2, 2, 60, 58, 14, rgb(top))
    for y in range(2, 60):
        for x in range(2, 62):
            if img.px[y * 64 + x] == rgb(top):
                img.set(x, y, mix(rgb(top), rgb(bottom), (y - 2) / 58))
    return img


def icons():
    white, ink = rgb(0xffffff), rgb(0x33415c)

    img = tile(0x52a8ff, 0x1f6fd6)  # mail: an envelope
    img.round(12, 17, 40, 28, 3, white)
    for i in range(19):
        for d in range(3):
            img.set(13 + i, 19 + i * 13 // 18 + d, rgb(0x7fa8d8))
            img.set(50 - i, 19 + i * 13 // 18 + d, rgb(0x7fa8d8))
    img.save("icon_mail.png")

    img = tile(0xffb545, 0xe8761d)  # shop: a bag
    for r, c in ((9, white), (6, rgb(0xf8a235))):
        img.circle(32, 24, r, c)
    img.round(15, 23, 34, 28, 4, white)
    img.rect(23, 28, 4, 5, rgb(0xe8761d))
    img.rect(37, 28, 4, 5, rgb(0xe8761d))
    img.save("icon_shop.png")

    img = tile(0xffe27a, 0xf2bd2c)  # notes: a lined pad
    img.round(15, 11, 34, 42, 3, white)
    img.rect(15, 11, 34, 8, rgb(0xd9534f))
    for y in (25, 32, 39, 46):
        img.rect(20, y, 24, 3, rgb(0x9fb0cc))
    img.save("icon_notes.png")

    img = tile(0x8f7cf0, 0x5a46c4)  # log: a clock
    img.circle(32, 31, 20, white)
    img.circle(32, 31, 16, rgb(0xeef0ff))
    img.rect(30, 19, 4, 14, ink)
    img.rect(30, 29, 13, 4, ink)
    img.save("icon_log.png")

    img = tile(0x4fd39a, 0x1f9a6a)  # games: a controller
    img.round(9, 22, 46, 24, 11, white)
    img.rect(17, 31, 13, 4, ink)
    img.rect(21, 27, 4, 12, ink)
    img.circle(42, 37, 3, rgb(0x2f6bd8))
    img.circle(47, 30, 3, rgb(0xd9534f))
    img.save("icon_games.png")

    img = Image(32, 32)  # start button: a parcel
    img.round(3, 7, 26, 22, 3, rgb(0xc9925a))
    img.rect(3, 7, 26, 7, rgb(0xe0ad72))
    img.rect(13, 7, 6, 22, rgb(0xf3e2b8))
    img.save("start.png")


if __name__ == "__main__":
    wallpaper()
    icons()
    print(f"Written to {OUT}")
