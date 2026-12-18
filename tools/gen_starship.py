"""Original starship atlas and item icons. Run from the repository root."""
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path("src/main/resources/assets/pinnacleofpower/textures")
random.seed(47)


def clamp(v):
    return max(0, min(255, int(v)))


# The Wayfarer atlas: 4x4 tiles of 32 px. StarshipRenderer names the tiles in this order.
IVORY, TEAL, METAL, LIGHT, UNDER, VENT, GLASS, STRIPE, FRAME, NOZZLE, CONSOLE, RED, GREEN, AMBER, SCREEN, SPARE = range(16)
T = 32


def noise_grid(seed, cell):
    rnd = random.Random(seed)
    return [[rnd.uniform(-1, 1) for _ in range(T // cell + 2)] for _ in range(T // cell + 2)]


def smooth_noise(grid, cell, x, y):
    gx, gy = x / cell, y / cell
    x0, y0 = int(gx), int(gy)
    fx, fy = gx - x0, gy - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = grid[y0][x0] * (1 - fx) + grid[y0][x0 + 1] * fx
    b = grid[y0 + 1][x0] * (1 - fx) + grid[y0 + 1][x0 + 1] * fx
    return a * (1 - fy) + b * fy


def plating(base, seed, rows=(13, 11, 8), cols=(17, 12, 21), grime=1.0, stripe=None):
    """Hull plating: staggered panels with bevelled seams, rivets, soft streaks and edge wear."""
    rnd = random.Random(seed)
    big, fine = noise_grid(seed, 8), noise_grid(seed + 1, 2)
    # Panel layout: rows of varying height, each with its own column offsets.
    edges_y, y = [0], 0
    while y < T:
        y += rows[len(edges_y) % len(rows)]
        edges_y.append(min(y, T))
    panels = []
    for r in range(len(edges_y) - 1):
        x, k, xs = -rnd.randint(0, 6), 0, []
        while x < T:
            xs.append(x)
            x += cols[(r + k) % len(cols)]
            k += 1
        xs.append(x)
        panels.append(xs)
    tone = {}
    streaks = {rnd.randrange(T): rnd.uniform(.9, .97) for _ in range(5)}
    px = [[None] * T for _ in range(T)]
    for yy in range(T):
        r = max(i for i in range(len(edges_y) - 1) if edges_y[i] <= yy)
        top, bottom = edges_y[r], edges_y[r + 1]
        xs = panels[r]
        for xx in range(T):
            c = max(i for i in range(len(xs) - 1) if xs[i] <= xx)
            left, right = xs[c], xs[c + 1]
            f = tone.setdefault((r, c), rnd.uniform(.94, 1.05))
            # Large-scale mottling and fine grain.
            f *= 1 + .035 * smooth_noise(big, 8, xx, yy) + .02 * smooth_noise(fine, 2, xx, yy)
            # Soft vertical light falloff inside each panel, like a slightly domed plate.
            v = (yy - top) / max(1, bottom - top - 1)
            f *= 1.03 - .07 * v
            # Bevelled seams: dark groove, lit lip below/right of it.
            if yy == top or xx == left:
                f *= .7
            elif yy == top + 1 or xx == left + 1:
                f *= 1.07
            elif yy == bottom - 1 or xx == right - 1:
                f *= .94
            # A rivet in the upper corners of larger plates.
            if bottom - top > 9 and yy - top == 2 and (xx - left == 2 or right - xx == 3):
                f *= .72
            # Grime streaks run down from seams.
            if xx in streaks:
                f *= 1 - (1 - streaks[xx]) * grime * (1 - v)
            if rnd.random() < .025 * grime:
                f *= rnd.uniform(.8, 1.12)
            col = [c_ * f for c_ in base]
            if stripe and stripe[0] <= yy < stripe[1]:
                col = [c_ * f for c_ in stripe[2]]
            px[yy][xx] = col
    return px


def grille(base):
    px = []
    for y in range(T):
        row = []
        for x in range(T):
            f = 1.0
            k = y % 4
            f *= (1.35, 1.0, .55, .32)[k]
            if x % 16 in (0, 15):
                f = .5
            row.append([c * f for c in base])
        px.append(row)
    return px


def glow(base, core):
    px = []
    for y in range(T):
        row = []
        for x in range(T):
            t = math.cos((y - 15.5) / 15.5 * 1.45) * math.cos((x - 15.5) / 15.5 * .9)
            t = max(0, t)
            col = [b + (c - b) * t ** 1.5 for b, c in zip(base, core)]
            if y % 4 == 0:
                col = [c * .94 for c in col]
            row.append(col)
        px.append(row)
    return px


def glass():
    """Tinted canopy glass: a sky-to-deep gradient with one soft diagonal glint."""
    px = []
    for y in range(T):
        row = []
        for x in range(T):
            t = y / (T - 1)
            col = [60 + 50 * (1 - t), 105 + 70 * (1 - t), 128 + 80 * (1 - t)]
            d = abs((x + y * .7) - 20)
            glint = max(0, 1 - d / 3.5) * (1 - t * .5)
            col = [c + 60 * glint for c in col]
            row.append(col)
        px.append(row)
    return px


def frame(base):
    px = []
    for y in range(T):
        row = []
        for x in range(T):
            f = 1.0
            if y < 2 or x < 2:
                f = 1.35
            elif y > T - 3 or x > T - 3:
                f = .6
            elif y % 8 == 4 and x % 8 == 4:
                f = .55
            f *= 1 + random.uniform(-.03, .03)
            row.append([c * f for c in base])
        px.append(row)
    return px


def nozzle():
    px = []
    for y in range(T):
        row = []
        for x in range(T):
            t = y / (T - 1)
            ring = 1.0 if y % 5 else .55
            heat = max(0, t - .45) / .55
            col = [(46 + 150 * heat ** 2) * ring, (50 + 60 * heat) * ring, (58 + 40 * heat) * ring]
            row.append(col)
        px.append(row)
    return px


def console():
    rnd = random.Random(91)
    px = [[[34, 38, 46] for _ in range(T)] for _ in range(T)]
    for y in range(T):
        for x in range(T):
            if y % 10 == 0 or x % 16 == 0:
                px[y][x] = [22, 24, 30]
    for x0, y0, w, h, col in [(2, 2, 12, 7, (40, 160, 150)), (18, 2, 12, 7, (40, 120, 170)),
                              (2, 12, 8, 6, (200, 140, 50)), (20, 12, 9, 6, (40, 160, 150))]:
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                lit = .8 + .2 * ((x + y) % 3 == 0)
                px[y][x] = [c * lit for c in col]
    for _ in range(24):
        x, y = rnd.randrange(1, T - 1), rnd.randrange(21, T - 1)
        px[y][x] = rnd.choice([[230, 70, 60], [90, 230, 140], [240, 200, 90], [200, 210, 220]])
    return px


def solid(col, spread=.04):
    return [[[c * (1 + random.uniform(-spread, spread)) for c in col] for _ in range(T)] for _ in range(T)]


def atlas():
    img = Image.new("RGBA", (T * 4, T * 4))
    tiles = {
        IVORY: plating((228, 222, 204), 1),
        TEAL: plating((34, 118, 122), 2, rows=(16, 16), cols=(14, 18), grime=.6,
                      stripe=(3, 5, (214, 208, 190))),
        METAL: plating((66, 72, 82), 3, rows=(16, 9, 7), cols=(11, 16, 9), grime=.4),
        LIGHT: glow((70, 200, 190), (235, 255, 252)),
        UNDER: plating((168, 164, 150), 5, rows=(10, 12), cols=(15, 11, 19), grime=2.2),
        VENT: grille((70, 76, 86)),
        GLASS: glass(),
        STRIPE: plating((34, 118, 122), 7, rows=(32,), cols=(32,), grime=.3,
                        stripe=(10, 22, (226, 220, 202))),
        FRAME: frame((52, 56, 66)),
        NOZZLE: nozzle(),
        CONSOLE: console(),
        RED: glow((150, 20, 20), (255, 190, 170)),
        GREEN: glow((20, 140, 60), (190, 255, 200)),
        AMBER: glow((170, 100, 20), (255, 230, 170)),
        SCREEN: glow((20, 90, 110), (150, 250, 255)),
        SPARE: solid((200, 200, 200)),
    }
    for tile, px in tiles.items():
        ox, oy = tile % 4 * T, tile // 4 * T
        for y in range(T):
            for x in range(T):
                img.putpixel((ox + x, oy + y), tuple(clamp(c) for c in px[y][x]) + (255,))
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
