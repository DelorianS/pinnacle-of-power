"""Draws the ground textures for Tatooine, Hoth and Endor.

Each texture keeps the grain of a vanilla 1.20.1 texture and recolours it along a ramp, then adds the one structure
that sells the place: wind ripples, mud cracks, salt polygons, strata, sastrugi, needle litter, roots.
Everything tiles. Run from the repository root:  python tools/planet_textures.py [--sheet out.png]
"""
import io, math, random, sys, zipfile, pathlib
import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from buildkit import blocks as B  # noqa: E402

OUT = pathlib.Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower/textures/block"
JAR = zipfile.ZipFile(B.jar())


def vanilla(name):
    im = Image.open(io.BytesIO(JAR.read(f"assets/minecraft/textures/block/{name}.png"))).convert("RGBA")
    return np.asarray(im.crop((0, 0, 16, 16)), dtype=float) / 255


def hexes(*cs):
    return [np.array([int(c[i:i + 2], 16) / 255 for i in (1, 3, 5)]) for c in cs]


def lum(a):
    """Luminance spread to 0..1 by rank, so every source uses the whole ramp the same way."""
    l = a[..., 0] * .299 + a[..., 1] * .587 + a[..., 2] * .114
    order = l.flatten().argsort().argsort().reshape(l.shape)
    return order / (l.size - 1)


def ramp(t, colors):
    t = np.clip(t, 0, 1) * (len(colors) - 1)
    i = np.minimum(t.astype(int), len(colors) - 2)
    f = (t - i)[..., None]
    c = np.stack(colors)
    return c[i] * (1 - f) + c[i + 1] * f


def rgba(rgb, alpha=None):
    a = np.ones(rgb.shape[:2]) if alpha is None else alpha
    return np.dstack([np.clip(rgb, 0, 1), a])


def shade(rgb, k):
    """k > 0 lightens towards white, k < 0 darkens, keeping hue."""
    k = np.asarray(k)[..., None] if np.ndim(k) else k
    return np.where(k >= 0, rgb + (1 - rgb) * k, rgb * (1 + k))


def cells(n, seed):
    """Tileable Voronoi: distance to the nearest edge between cells, per pixel."""
    r = random.Random(seed)
    pts = [(r.uniform(0, 16), r.uniform(0, 16)) for _ in range(n)]
    pts = [(x + dx, y + dy) for x, y in pts for dx in (-16, 0, 16) for dy in (-16, 0, 16)]
    edge = np.zeros((16, 16)); owner = np.zeros((16, 16), int)
    for y in range(16):
        for x in range(16):
            d = sorted((math.hypot(x + .5 - px, y + .5 - py), i % n) for i, (px, py) in enumerate(pts))
            edge[y, x] = (d[1][0] - d[0][0]) / 2
            owner[y, x] = d[0][1]
    return edge, owner


def save(name, a):
    OUT.mkdir(parents=True, exist_ok=True)
    Image.fromarray((np.clip(a, 0, 1) * 255).round().astype(np.uint8), "RGBA").save(OUT / f"{name}.png")
    made.append(name)


made = []
Y, X = np.mgrid[0:16, 0:16]

# ---------------------------------------------------------------- Tatooine
DUNE = hexes("#a37a4b", "#c39a63", "#d8b27a", "#e6c592", "#f0d8ae")
sand = lum(vanilla("sand"))
save("dune_sand", rgba(ramp(.3 + sand * .36, DUNE)))
# Four wind ripples a block, bent by a slow sine so neighbouring blocks never line up into stripes.
phase = ((Y + 1.6 * np.sin(2 * np.pi * X / 16 + .7) + .8 * np.sin(4 * np.pi * X / 16)) / 16 * 3) % 1
ripple = np.select([phase < .14, phase < .3, (phase >= .55) & (phase < .85)], [.5, .22, -.3], 0)
save("dune_sand_top", rgba(ramp(.3 + sand * .3 + ripple * .6, DUNE)))

CLAY = hexes("#6e5034", "#8b6a47", "#a5845c", "#b99a6f", "#cbb088")
edge, owner = cells(4, 4)
pm = lum(vanilla("packed_mud"))
tone = np.array([random.Random(o).uniform(-.06, .06) for o in range(4)])[owner]
hp = ramp(.4 + pm * .4 + tone, CLAY)
hp = np.where((edge < .36)[..., None], hexes("#5c4329")[0], hp)
hp = np.where(((edge >= .36) & (edge < 1.1))[..., None], shade(hp, .14), hp)  # the curled lip of each plate
save("hardpan_top", rgba(hp))
side = ramp(.3 + pm * .45 + .07 * np.sin(2 * np.pi * Y / 5.3), CLAY)
side[:2] = shade(side[:2], .14)
save("hardpan", rgba(side))

SALT = hexes("#bdb3a0", "#d6cebd", "#e7e1d3", "#f3efe5", "#fbf9f3")
edge, owner = cells(5, 11)
cal = lum(vanilla("calcite"))
st = ramp(.3 + cal * .35, SALT)
st = np.where((edge < .5)[..., None], hexes("#fffef9")[0], st)
lee = np.roll(np.roll(edge < .5, 1, 0), 1, 1) & (edge >= .5)
st = np.where(lee[..., None], shade(st, -.12), st)
save("salt_crust_top", rgba(st))
salt_side = hp_side = rgba(side).copy()
cap = rgba(ramp(.35 + cal[:3] * .5, SALT))
ragged = np.array([3, 3, 2, 3, 3, 4, 3, 2, 2, 3, 3, 3, 4, 3, 2, 3])
for x in range(16):
    salt_side[:ragged[x], x] = cap[np.arange(ragged[x]) % 3, x]
save("salt_crust", salt_side)

ss = lum(vanilla("sandstone"))
STRATA = [hexes("#e2c189", "#d2a96b", "#bf8f52")[1], hexes("#c9824d")[0], hexes("#a8603a")[0],
          hexes("#d9b47c")[0], hexes("#8f4e33")[0], hexes("#c59a62")[0]]
rows = [0, 0, 0, 1, 2, 2, 3, 3, 3, 4, 1, 5, 5, 0, 0, 2]
bend = (Y + .7 * np.sin(2 * np.pi * X / 16 + 1.3)).round().astype(int) % 16
band = np.stack(STRATA)[np.array(rows)[bend]]
save("banded_sandstone", rgba(shade(band, (ss - .5) * .32)))
save("banded_sandstone_top", rgba(ramp(.2 + lum(vanilla("sandstone_top")) * .6, hexes("#a8744a", "#c08d5c", "#d3a674", "#e0bb8b"))))

RUST = hexes("#4e271a", "#6e3b26", "#8a4b2f", "#a3603c", "#bd7c52")
save("rust_rock", rgba(ramp(.1 + lum(vanilla("dripstone_block")) * .85, RUST)))
save("rust_rock_top", rgba(ramp(.1 + lum(vanilla("granite")) * .8, RUST)))

peb = np.zeros((16, 16, 4))
r = random.Random(7)
for px, py, w, h, c in [(2, 3, 2, 1, "#8d7a62"), (9, 1, 1, 1, "#a58f72"), (12, 6, 2, 2, "#6f6052"), (5, 9, 1, 1, "#b49c78"),
                        (1, 13, 2, 1, "#7a5a44"), (10, 12, 3, 2, "#9a8466"), (14, 15, 1, 1, "#857565"), (6, 14, 1, 1, "#6e5544")]:
    base = hexes(c)[0]
    for dy in range(h):
        for dx in range(w):
            k = .18 if dx == 0 and dy == 0 else (-.25 if dx == w - 1 and dy == h - 1 and w * h > 1 else 0)
            peb[(py + dy) % 16, (px + dx) % 16] = [*shade(base, k), 1]
    sx, sy = (px + w) % 16, (py + h) % 16  # contact shadow
    if peb[sy, sx, 3] == 0: peb[sy, sx] = [.33, .25, .17, .55]
save("desert_pebbles", peb)

# ---------------------------------------------------------------- Hoth
SNOW = hexes("#9fb3cc", "#c3d3e5", "#dde7f2", "#eef4fa", "#fbfdff")
sn = lum(vanilla("snow"))
# Sastrugi: three wind-cut ridges a block, running diagonally, each with a lit crest and a blue lee.
ph = (3 * (((X + 2 * Y + 1.4 * np.sin(2 * np.pi * Y / 16)) % 16) / 16)) % 1
cut = np.select([ph < .18, (ph >= .4) & (ph < .52), (ph >= .52) & (ph < .72)], [.4, -.55, -.3], 0)
save("wind_packed_snow_top", rgba(ramp(.76 + sn * .14 + cut * .42, SNOW)))
layers = .08 * np.sin(2 * np.pi * Y / 4) - .12 * ((Y % 7) == 5)
save("wind_packed_snow", rgba(ramp(.7 + sn * .2 + layers * .8, SNOW)))

GLACIER = hexes("#2c5594", "#3f6fb5", "#5a8ad0", "#7ba9e3", "#b4d2f3")
pi_ = lum(vanilla("packed_ice"))
bands = np.select([(Y % 8) == 2, (Y % 8) == 3, (Y % 8) == 6], [.3, .12, -.18], 0)
gl = ramp(.2 + pi_ * .55 + bands, GLACIER)
bub = random.Random(3)
for _ in range(9):
    y = bub.choice([2, 3, 2, 10, 11, 3]); x = bub.randrange(16)
    gl[y, x] = hexes("#e3effb")[0]
save("glacier_ice", rgba(gl))
edge, _ = cells(3, 21)
gt = ramp(.3 + lum(vanilla("blue_ice")) * .5, GLACIER)
gt = np.where((edge < .3)[..., None], hexes("#b9d6f5")[0], gt)
save("glacier_ice_top", rgba(gt))

ROCK = hexes("#2b3039", "#3f4653", "#56606e", "#6e7987", "#8893a0")
FROST = hexes("#c9d8e7")[0]
dl = lum(vanilla("deepslate"))
rk = ramp(.08 + dl * .85, ROCK)
rk = np.where((dl < .1)[..., None], FROST, rk)  # rime in the cracks
cap = np.array([2, 3, 3, 2, 1, 2, 2, 3, 2, 2, 1, 1, 2, 3, 3, 2])
for x in range(16):
    rk[:cap[x], x] = ramp(sn[:cap[x], x] * .4 + .6, SNOW)
save("frostbitten_rock", rgba(rk))
tp = ramp(.08 + dl * .85, ROCK)
save("frostbitten_rock_top", rgba(np.where((dl < .26)[..., None], ramp(.55 + sn * .4, SNOW), tp)))

shard = np.zeros((16, 16, 4))
ICEC = hexes("#2f5d9e", "#5c8fd3", "#9cc5f0", "#e6f3ff")
for bx, top, w in [(3, 6, 2), (7, 1, 3), (11, 5, 2), (13, 10, 1), (5, 10, 1)]:
    for y in range(top, 16):
        t = (y - top) / max(1, 15 - top)
        half = max(0, round(w * t ** .7))
        for x in range(bx - half, bx + half + 1):
            if 0 <= x < 16:
                k = 3 if x == bx - half else (0 if x == bx + half else 2 if y < top + 2 else 1)
                shard[y, x] = [*ICEC[k], 1]
save("ice_shards", shard)

# ---------------------------------------------------------------- Endor
LOAM = hexes("#1d140c", "#2d2015", "#3e2c1d", "#523b27", "#67503a")
NEEDLES = hexes("#6f4123", "#80502b", "#8f603a", "#5a5730", "#435a27", "#57391f")


def strokes(img, seed, n, colors, length=(2, 4)):
    r = random.Random(seed)
    for _ in range(n):
        x, y = r.randrange(16), r.randrange(16)
        dx, dy = r.choice([(1, 0), (0, 1), (1, 1), (1, -1)])
        c = r.choice(colors)
        for i in range(r.randint(*length)):
            img[(y + dy * i) % 16, (x + dx * i) % 16] = shade(c, .12 if i == 0 else 0)


pz = lum(vanilla("podzol_top"))
ff = ramp(.28 + pz * .5, LOAM)
strokes(ff, 5, 18, NEEDLES[:4], (2, 3))
strokes(ff, 6, 6, NEEDLES[4:5], (1, 2))
save("forest_floor_top", rgba(ff))
fs = ramp(.15 + lum(vanilla("dirt")) * .7, LOAM)
fringe = np.array([3, 4, 3, 2, 3, 5, 4, 3, 3, 2, 4, 3, 3, 4, 2, 3])
for x in range(16):
    fs[:fringe[x], x] = ff[:fringe[x], x]
    fs[fringe[x], x] = shade(fs[fringe[x], x], -.3)
save("forest_floor", rgba(fs))

loam = ramp(.1 + lum(vanilla("rooted_dirt")) * .75, LOAM)
strokes(loam, 9, 5, hexes("#8a6a48", "#6f5236"), (2, 3))
save("forest_loam", rgba(loam))

rt = loam.copy()
BARK = hexes("#2a170d", "#4f2c19", "#6a3e25", "#845437")
for k, (x0, amp, ph0) in enumerate([(2, 2.6, 0), (9, 1.2, 2.4)]):
    for y in range(16):
        x = x0 + amp * math.sin(2 * np.pi * y / 16 + ph0)
        xi = int(round(x))
        for dx, c in [(-1, 0), (0, 2), (1, 3), (2, 1)]:
            rt[y, (xi + dx) % 16] = BARK[c]
for y0, amp, ph0 in [(5, 2.4, 1)]:
    for x in range(16):
        y = int(round(y0 + amp * math.sin(2 * np.pi * x / 16 + ph0)))
        for dy, c in [(-1, 3), (0, 2), (1, 0)]:
            rt[(y + dy) % 16, x] = BARK[c]
save("root_tangle", rgba(rt))

lit = np.zeros((16, 16, 4))
r = random.Random(17)
LEAF = hexes("#a8552a", "#7a4a25", "#b58a3a", "#6d7330", "#445b28", "#8f3f22")
for _ in range(15):
    x, y = r.randrange(16), r.randrange(16)
    c = r.choice(LEAF)
    shape = r.choice([[(0, 0), (1, 0), (0, 1), (1, 1)], [(0, 0), (1, 0), (2, 0), (1, 1)], [(1, 0), (0, 1), (1, 1), (2, 1), (1, 2)],
                      [(0, 0), (1, 1)], [(0, 0), (1, 0), (1, 1), (2, 1)]])
    for i, (dx, dy) in enumerate(shape):
        lit[(y + dy) % 16, (x + dx) % 16] = [*shade(c, .15 if i == 0 else (-.15 if i == len(shape) - 1 else 0)), 1]
save("leaf_litter", lit)

fung = np.zeros((16, 16, 4))
CAP = hexes("#5b3a22", "#7f5532", "#a77d4c", "#c9a777", "#e6d3ae")
for y in range(8):
    for x in range(16):
        d = math.hypot(x - 7.5, (y - 8.5) * 1.6)
        fung[y, x] = [*CAP[[0, 1, 2, 3, 2, 3, 4, 4, 4, 4][min(9, int(d / 1.2) % 10)]], 1]
for x in range(16):
    fung[8, x] = [*CAP[1], 1]; fung[9, x] = [*CAP[2], 1]
pores = random.Random(2)
for y in range(10, 16):
    for x in range(16):
        fung[y, x] = [*shade(hexes("#eadcc0")[0], -.12 if pores.random() < .25 else 0), 1]
save("bracket_fungus", fung)

if "--sheet" in sys.argv:
    out = sys.argv[sys.argv.index("--sheet") + 1]
    S, cols = 8, 6
    sheet = Image.new("RGB", (cols * (16 * S * 2 + 10), ((len(made) + cols - 1) // cols) * (16 * S * 2 + 20)), (40, 40, 40))
    d = ImageDraw.Draw(sheet)
    for i, n in enumerate(made):
        im = Image.open(OUT / f"{n}.png")
        tile = Image.new("RGBA", (32, 32), (60, 60, 60, 255))
        for ox in (0, 16):
            for oy in (0, 16):
                tile.alpha_composite(im, (ox, oy))
        big = tile.resize((16 * S * 2, 16 * S * 2), Image.NEAREST)
        x, y = (i % cols) * (16 * S * 2 + 10), (i // cols) * (16 * S * 2 + 20)
        sheet.paste(big, (x, y)); d.text((x, y + 16 * S * 2 + 4), n, fill=(255, 255, 255))
    sheet.save(out)
print(len(made), "textures")
