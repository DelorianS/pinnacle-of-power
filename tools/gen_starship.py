"""Original starship atlas and item icons. Run from the repository root."""
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path("src/main/resources/assets/pinnacleofpower/textures")
random.seed(47)


def clamp(v):
    return max(0, min(255, int(v)))


def atlas():
    img = Image.new("RGBA", (64, 64))
    for tile, base in enumerate([(226, 220, 202), (38, 122, 124), (64, 70, 80), (126, 255, 232)]):
        ox, oy = tile % 2 * 32, tile // 2 * 32
        shade = {}
        for x in range(32):
            for y in range(32):
                f = 1 + random.uniform(-.025, .025)
                if tile != 3:
                    shift = (y // 11) % 2 * 4
                    panel = ((x + shift) // 8, y // 11)  # staggered plating
                    f *= shade.setdefault(panel, random.uniform(.93, 1.05))
                    if (x + shift) % 8 == 0 or y % 11 == 0:
                        f *= .8
                    if y % 11 == 2 and (x + shift) % 8 == 2:  # rivets
                        f *= .72
                else:
                    f *= .86 + .14 * math.cos((y - 15.5) / 15.5 * 1.4)
                img.putpixel((ox + x, oy + y), tuple(clamp(c * f) for c in base) + (255,))
    img.save(ROOT / "entity/starship.png")


COLORS = {"i": "e8e2d0", "s": "b9b29e", "t": "2f8f90", "d": "1d5d62", "m": "414753", "g": "7effe8",
          "a": "ffb45e", "k": "20242d", "y": "ffd26a", "o": "c98a2c"}


def icon(name, rows):
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, key in enumerate(row):
            if key != ".":
                img.putpixel((x, y), tuple(int(COLORS[key][i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    img.save(ROOT / f"item/{name}.png")


atlas()
icon("starship", [
    ".......ii.......",
    "......iiis......",
    "......iiis......",
    ".t...iiaais...d.",
    ".tt..iiaais..dd.",
    ".ttt.iaaaas.ddd.",
    "..tttiaaaasddd..",
    "..ttiiiaasssdd..",
    "...tiiiiisssd...",
    "....iiiiisss....",
    "..ttiiiiisssdd..",
    ".tggiiiiisssggd.",
    ".tg.iiiiisss.gd.",
    ".d..mmiissmm..d.",
    "....mmkkkkmm....",
    "....gg....gg....",
])
icon("trade_datapad", [
    "................",
    "...mmmmmmmmmm...",
    "..mkkkkkkkkkkm..",
    "..mkgkkkkkkykm..",
    "..mkkkkkkkkkkm..",
    "..mkkkkkkkgkkm..",
    "..mkkkkgkgkkkm..",
    "..mkkgkkgkkkkm..",
    "..mkgkkkkkkkkm..",
    "..mkkkkkkkkkkm..",
    "..mkttttkyyykm..",
    "..mkkkkkkkkkkm..",
    "..mmmmmmmmmmmm..",
    "..mitimimittim..",
    "...mmmmmmmmmm...",
    "................",
])
icon("credit_chip", [
    "................",
    "................",
    "....oooooooo....",
    "...oyyyyyyyyo...",
    "..oyyoooooyyyo..",
    "..oyokkkkkoyyo..",
    "..oyokgggkoyyo..",
    "..oyokgkkkoyyo..",
    "..oyokgkkkoyyo..",
    "..oyokgggkoyyo..",
    "..oyokkkkkoyyo..",
    "..oyyoooooyyyo..",
    "...oyyyyyyyyo...",
    "....oooooooo....",
    "................",
    "................",
])
