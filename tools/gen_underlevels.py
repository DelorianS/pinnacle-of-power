"""Original spray art and the repulsor whine for Coruscant's lower levels. Requires Pillow, NumPy and soundfile."""
from math import cos, pi, sin
from pathlib import Path
from random import Random

import numpy as np
import soundfile as sf
from PIL import Image, ImageChops, ImageDraw, ImageFilter

assets = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
rng = Random(1313)
S = 4  # drawn large, then reduced to pixel art
INK = (19, 16, 29)
PINK, CYAN, GOLD, LIME, ORANGE, VIOLET, BONE, RED, TEAL = (
    (255, 62, 148), (48, 214, 244), (255, 203, 64), (158, 232, 70), (255, 121, 38),
    (139, 84, 232), (238, 231, 212), (226, 48, 52), (24, 138, 146))


def mask(w, h):
    m = Image.new('L', (w * S, h * S))
    return m, ImageDraw.Draw(m)


def stroke(pen, pts, width):
    pts = [(x * S, y * S) for x, y in pts]
    r = width * S / 2
    pen.line(pts, fill=255, width=int(width * S), joint='curve')
    for x, y in pts:
        pen.ellipse((x - r, y - r, x + r, y + r), fill=255)


def grow(m, px):
    for _ in range(int(px * S / 2)):
        m = m.filter(ImageFilter.MaxFilter(5))
    return m


def gradient(size, top, bottom):
    ramp = np.linspace(0, 1, size[1])[:, None, None]
    ramp = np.floor(ramp * 7) / 6
    rows = np.array(top) * (1 - ramp) + np.array(bottom) * ramp
    return Image.fromarray(np.broadcast_to(rows, (size[1], size[0], 3)).clip(0, 255).astype('uint8'))


def paint(art, m, top, bottom=None):
    art.paste(gradient(art.size, top, bottom or top), (0, 0), m)


def canvas(w, h):
    return Image.new('RGBA', (w * S, h * S))


def drips(pen, m, count, longest):
    """Paint runs start on the lower edge of whatever is already in the mask."""
    a = np.array(m) > 128
    columns = [x for x in range(a.shape[1]) if a[:, x].any()]
    for x in rng.sample(columns, min(count, len(columns))):
        y = int(np.nonzero(a[:, x])[0].max())
        n = rng.randrange(longest // 3, longest) * S
        pen.line((x, y - 2 * S, x, y + n), fill=255, width=S + S // 2)
        pen.ellipse((x - S, y + n - S, x + S, y + n + S), fill=255)


def finish(art, w, h, haze=None):
    small = art.resize((w, h), Image.Resampling.BOX)
    a = np.array(small).astype(float)
    alpha = np.where(a[..., 3] > 118, 238, 0)
    # Worn paint: coherent chips plus fine speckle.
    noise = np.random.default_rng(rng.randrange(1 << 30))
    chips = np.array(Image.fromarray((noise.random((h // 4 + 1, w // 4 + 1)) * 255).astype('uint8'))
                     .resize((w, h), Image.Resampling.BICUBIC))
    alpha = np.where((chips > 226) & (noise.random((h, w)) < .62), alpha * .30, alpha)
    a[..., :3] += noise.integers(-9, 10, (h, w, 1))
    if haze:
        # Overspray is dithered, so it stays crisp at block scale.
        halo = np.array(Image.fromarray(alpha.astype('uint8')).filter(ImageFilter.GaussianBlur(5))) / 255
        dots = (alpha == 0) & (noise.random((h, w)) < halo * .62)
        a[dots, :3] = haze
        alpha = np.where(dots, 120, alpha)
    edge = np.zeros((h, w), bool)
    edge[1:-1, 1:-1] = True
    a[..., 3] = np.where(edge, alpha, 0)
    return Image.fromarray(a.clip(0, 255).astype('uint8'), 'RGBA')


# An invented street alphabet: each letter is a set of strokes in a 1 x 1 box.
GLYPHS = [
    [[(.1, 1), (.1, .1), (.9, .1), (.9, .55), (.15, .55)], [(.5, .6), (.95, 1)]],
    [[(.9, .1), (.15, .1), (.15, .9), (.9, .9), (.9, .5), (.5, .5)]],
    [[(.1, .1), (.5, .95), (.9, .1)], [(.3, .45), (.72, .45)]],
    [[(.1, 1), (.1, .3), (.5, .05), (.9, .3), (.9, 1)], [(.1, .62), (.9, .62)]],
    [[(.9, .1), (.1, .1), (.1, .5), (.9, .5), (.9, .95), (.05, .95)]],
    [[(.1, .05), (.1, 1)], [(.9, .05), (.15, .52), (.95, 1)]],
    [[(.05, .1), (.95, .1), (.1, .92), (.95, .92)]],
    [[(.5, .05), (.95, .5), (.5, .97), (.05, .5), (.5, .05)]],
    [[(.1, 1), (.1, .1), (.5, .6), (.9, .1), (.9, 1)]],
]


def scaled(art):
    """Drawing helpers in final pixel units."""
    pen = ImageDraw.Draw(art)

    def ell(cx, cy, rx, ry, c):
        pen.ellipse(((cx - rx) * S, (cy - ry) * S, (cx + rx) * S, (cy + ry) * S), fill=c + (255,))

    def poly(pts, c):
        pen.polygon([(x * S, y * S) for x, y in pts], fill=c + (255,))

    def line(pts, width, c):
        pts = [(x * S, y * S) for x, y in pts]
        r = width * S / 2
        pen.line(pts, fill=c + (255,), width=int(width * S), joint='curve')
        for x, y in pts:
            pen.ellipse((x - r, y - r, x + r, y + r), fill=c + (255,))
    return ell, poly, line


def backdrop(art, w, h, color, seed):
    r = Random(seed)
    m, pen = mask(w, h)
    for _ in range(26):
        x, y, q = r.randrange(30, w - 30), r.randrange(26, h - 36), r.randrange(12, 24)
        pen.ellipse(((x - q) * S, (y - q) * S, (x + q) * S, (y + q) * S), fill=255)
    drips(pen, m, 9, 20)
    paint(art, m, color, tuple(c * 2 // 3 for c in color))


def traveller():
    art = canvas(160, 128)
    backdrop(art, 160, 128, VIOLET, 5)
    ell, poly, line = scaled(art)
    for s in (-1, 1):
        line([(80 + s * 34, 52), (80 + s * 58, 26), (80 + s * 65, 34)], 13, INK)
        line([(80 + s * 34, 52), (80 + s * 58, 26), (80 + s * 65, 34)], 8, LIME)
    ell(80, 62, 43, 41, INK)
    ell(80, 61, 39, 37, LIME)
    ell(80, 72, 31, 24, (112, 190, 56))
    for s in (-1, 1):
        ell(80 + s * 19, 55, 19, 18, INK)
        ell(80 + s * 19, 55, 15, 14, ORANGE)
        ell(80 + s * 19, 58, 12, 10, GOLD)
        ell(80 + s * 19 - 5, 49, 4, 3, BONE)
    line([(39, 53), (121, 53)], 3, INK)
    line([(60, 83), (74, 89), (92, 88), (103, 79)], 4, INK)
    for x in (70, 82, 93):
        poly([(x - 3, 87), (x + 3, 87), (x, 93)], BONE)
    for k, x in enumerate((54, 66, 79, 92, 105)):
        ell(x, 33 + abs(k - 2) * 3, 3, 2, TEAL)
    return finish(art, 160, 128, VIOLET)


def racer():
    art = canvas(160, 128)
    ell, poly, line = scaled(art)
    for k, (c, y) in enumerate(((PINK, 47), (ORANGE, 59), (GOLD, 71), (CYAN, 83))):
        poly([(4, y + 7), (94, y - 7), (100, y + 5), (9 + k * 6, y + 18)], c)
    hull = [(42, 78), (62, 52), (94, 42), (149, 62), (155, 72), (118, 84), (66, 92)]
    poly([(x + (3 if x > 90 else -3), y + (4 if y > 65 else -4)) for x, y in hull], INK)
    poly(hull, BONE)
    poly([(42, 78), (66, 92), (118, 84), (155, 72), (112, 74), (64, 78)], RED)
    poly([(84, 47), (95, 45), (122, 55), (96, 60), (79, 58)], INK)
    poly([(87, 49), (95, 47), (114, 55), (97, 57)], CYAN)
    ell(48, 78, 14, 13, INK)
    ell(47, 78, 10, 9, ORANGE)
    ell(46, 78, 5, 5, GOLD)
    poly([(58, 54), (50, 26), (64, 28), (80, 46)], INK)
    poly([(61, 51), (55, 30), (63, 31), (75, 46)], RED)
    for x, y in ((128, 32), (141, 42), (24, 34), (34, 102), (126, 99)):
        line([(x - 4, y), (x + 4, y)], 2, BONE)
        line([(x, y - 4), (x, y + 4)], 2, BONE)
    return finish(art, 160, 128, ORANGE)


def watcher():
    """The city as an eye: skyline lashes over a lit iris."""
    art = canvas(160, 128)
    ell, poly, line = scaled(art)
    for i, h in enumerate((17, 30, 22, 40, 28, 46, 25, 38, 21, 31, 15)):
        x = 25 + i * 11
        base = 62 - 21 * sin((i + .5) / 11 * pi)
        poly([(x - 5, base + 8), (x - 5, base - h + 14), (x, base - h + 6), (x + 5, base - h + 14), (x + 5, base + 8)], INK)
        for y in range(int(base - h + 17), int(base + 3), 5):
            poly([(x - 2, y), (x + 2, y), (x + 2, y + 2), (x - 2, y + 2)], GOLD if (i + y) % 3 else PINK)
    rim = [(80 + 67 * cos(t / 20 * pi), 74 - 35 * sin(t / 20 * pi) * (1 if t <= 20 else .82)) for t in range(40)]
    poly(rim, INK)
    poly([(80 + (x - 80) * .91, 74 + (y - 74) * .84) for x, y in rim], BONE)
    ell(80, 73, 27, 27, INK)
    ell(80, 73, 24, 24, TEAL)
    for k in range(20):
        a = k * pi / 10
        line([(80 + 12 * cos(a), 73 + 12 * sin(a)), (80 + 22 * cos(a), 73 + 22 * sin(a))], 2, CYAN if k % 2 else GOLD)
    ell(80, 73, 11, 11, INK)
    ell(73, 65, 5, 4, BONE)
    for x, n in ((50, 24), (66, 17), (97, 22), (112, 12)):
        line([(x, 98), (x, 98 + n)], 3, TEAL)
    return finish(art, 160, 128, CYAN)


def scrapper():
    art = canvas(160, 128)
    backdrop(art, 160, 128, RED, 14)
    ell, poly, line = scaled(art)
    poly([(43, 37), (56, 21), (106, 21), (118, 37), (114, 90), (98, 108), (62, 108), (47, 90)], INK)
    poly([(48, 39), (58, 26), (103, 26), (113, 39), (109, 87), (95, 103), (65, 103), (52, 87)], (151, 163, 170))
    poly([(81, 26), (103, 26), (113, 39), (109, 87), (95, 103), (81, 103)], (111, 122, 134))
    line([(81, 24), (81, 9)], 4, INK)
    ell(81, 9, 6, 6, INK)
    ell(81, 9, 3, 3, GOLD)
    ell(64, 54, 13, 13, INK)
    ell(64, 54, 9, 9, CYAN)
    ell(61, 51, 3, 3, BONE)
    line([(89, 45), (106, 63)], 6, INK)
    line([(106, 45), (89, 63)], 6, INK)
    poly([(60, 78), (102, 78), (99, 94), (63, 94)], INK)
    for x in range(65, 100, 7):
        poly([(x, 81), (x + 4, 81), (x + 4, 91), (x, 91)], BONE)
    line([(91, 28), (86, 37), (95, 42)], 2, INK)
    for x, y in ((54, 41), (107, 41), (56, 84), (105, 84)):
        ell(x, y, 2, 2, INK)
    return finish(art, 160, 128, RED)


def deepworm():
    art = canvas(160, 128)
    ell, poly, line = scaled(art)
    path = [(9 + t * 1.05, 88 + 17 * sin(t / 13)) for t in range(0, 96, 3)]
    path += [(112 + 18 * sin(t / 10), 83 - t * 1.9) for t in range(0, 17)]
    for width, c in ((36, INK), (29, PINK)):
        line(path, width, c)
    for x, y in path[::2]:
        ell(x, y + 5, 10, 8, (190, 36, 116))
    for x, y in path[::3]:
        ell(x, y - 9, 4, 3, GOLD)
    ell(123, 45, 33, 31, INK)
    ell(123, 45, 28, 26, (190, 36, 116))
    ell(123, 45, 20, 19, INK)
    for k in range(11):
        a = k * 2 * pi / 11
        poly([(123 + 22 * cos(a - .2), 45 + 21 * sin(a - .2)), (123 + 22 * cos(a + .2), 45 + 21 * sin(a + .2)),
              (123 + 9 * cos(a), 45 + 9 * sin(a))], BONE)
    for x, y in ((99, 19), (116, 12), (136, 14)):
        ell(x, y, 6, 6, INK)
        ell(x, y, 4, 4, LIME)
        ell(x + 1, y, 1.5, 2, INK)
    return finish(art, 160, 128, PINK)


# Hand-drawn Aurebesh, each letter as strokes in a 1 x 1 box.
AUREBESH = {
    'A': [[(0, .04), (.38, .5), (0, .96)], [(.38, .5), (1, .04)], [(.38, .5), (1, .96)]],
    'B': [[(0, .04), (1, .04)], [(.12, .5), (1, .5)], [(0, .96), (1, .96)], [(.95, .04), (.95, .96)]],
    'C': [[(0, .04), (0, .96), (1, .96), (1, .04)], [(.5, .2), (.5, .96)]],
    'K': [[(0, .06), (1, .06), (1, .94), (.5, .94)]],
    'L': [[(0, .06), (.36, .96), (1, .06)], [(.39, .06), (.39, .54)]],
    'N': [[(0, .96), (.18, .06), (.66, .84), (1, .04)]],
    'S': [[(0, .08), (.48, .58)], [(1, .02), (.42, .98)]],
    'U': [[(.04, .04), (.04, .96), (.96, .96), (.96, .34), (.38, .34), (.38, .66)]],
}
RUST, BLOOD, OCHRE = (112, 43, 25), (176, 25, 19), (190, 112, 38)


def word(pen, text, x, y, gw, gh, weight, gap=.2, slope=0):
    for i, c in enumerate(text):
        x0, y0 = x + i * gw * (1 + gap), y + i * slope + rng.uniform(-1.5, 1.5)
        for line in AUREBESH[c]:
            stroke(pen, [(x0 + gw * px, y0 + gh * py) for px, py in line], weight)


def sunburst(pen, cx, cy, r, spikes=13):
    """Ringed core with a crown of spikes."""
    for k in range(spikes):
        a = k * 2 * pi / spikes
        d = .17
        tip = r * (1 if k % 2 else .86)
        pen.polygon([((cx + q * cos(b)) * S, (cy + q * sin(b)) * S)
                     for q, b in ((r * .6, a - d), (tip, a), (r * .6, a + d))], fill=255)
    for q, fill in ((.68, 255), (.47, 0)):
        pen.ellipse(((cx - r * q) * S, (cy - r * q) * S, (cx + r * q) * S, (cy + r * q) * S), fill=fill)


def black_sun():
    w, h = 160, 128
    art = canvas(w, h)
    m, pen = mask(w, h)
    word(pen, 'BLACK', 9, 17, 17, 37, 6.4, .34, -1.2)
    word(pen, 'SUN', 21, 65, 20, 38, 6.8, .34, -1.5)
    shell = grow(m, 4)
    drips(ImageDraw.Draw(shell), shell, 7, 15)
    paint(art, shell, OCHRE)
    paint(art, m, BLOOD, (130, 16, 13))
    marks, p2 = mask(w, h)
    sunburst(p2, 112, 83, 11)
    sunburst(p2, 138, 90, 20, 15)
    paint(art, marks, INK)
    small, p3 = mask(w, h)
    word(p3, 'BLACK', 123, 17, 4.6, 10, 2, .35, .6)
    word(p3, 'SUN', 129, 35, 5.4, 11, 2, .4, .5)
    drips(p3, small, 4, 9)
    paint(art, small, RUST)
    return finish(art, w, h, OCHRE)


def starbird():
    w, h = 160, 128
    art = canvas(w, h)
    m, pen = mask(w, h)
    left = [(80, 12), (73, 29), (76, 42), (63, 34), (55, 17), (37, 33), (27, 58), (31, 84),
            (48, 104), (80, 116), (80, 101), (58, 93), (47, 75), (48, 55), (55, 44), (59, 57),
            (72, 67), (76, 84), (80, 91)]
    for pts in (left, [(160 - x, y) for x, y in left]):
        pen.polygon([(x * S, y * S) for x, y in pts], fill=255)
    drips(pen, m, 9, 12)
    paint(art, m, (224, 91, 32), (160, 31, 21))
    # Stencil bridges leave bare wall through the paint.
    cut, p2 = mask(w, h)
    for y in (48, 79):
        p2.rectangle((0, y * S, w * S, (y + 2.4) * S), fill=255)
    art.paste((0, 0, 0, 0), (0, 0), cut)
    return finish(art, w, h, (190, 57, 24))


def defaced_cog():
    w, h = 160, 128
    art = canvas(w, h)
    m, pen = mask(w, h)

    def disc(r, fill):
        pen.ellipse(((80 - r) * S, (62 - r) * S, (80 + r) * S, (62 + r) * S), fill=fill)
    disc(51, 255)
    disc(43, 0)
    disc(30, 255)
    for k in range(6):
        a = k * pi / 3 - pi / 2
        pen.line(((80 + 9 * cos(a)) * S, (62 + 9 * sin(a)) * S, (80 + 46 * cos(a)) * S, (62 + 46 * sin(a)) * S),
                 fill=0, width=7 * S)
        b = a + pi / 6
        stroke(pen, [(80 + 27 * cos(b), 62 + 27 * sin(b)), (80 + 46 * cos(b), 62 + 46 * sin(b))], 10)
    disc(12, 255)
    paint(art, m, (207, 205, 195), (137, 139, 139))
    cross, p2 = mask(w, h)
    stroke(p2, [(23, 17), (58, 46), (99, 78), (139, 109)], 11)
    stroke(p2, [(140, 14), (104, 49), (61, 80), (20, 112)], 10)
    drips(p2, cross, 9, 22)
    paint(art, grow(cross, 2), INK)
    paint(art, cross, BLOOD, (132, 15, 12))
    return finish(art, w, h, BLOOD)


def scrawl(text, color):
    w, h = 96, 64
    art = canvas(w, h)
    m, pen = mask(w, h)
    step = min(20, 78 / len(text))
    gw = step / 1.28
    x = (w - step * len(text)) / 2 + 2
    word(pen, text, x, 13, gw, 30, 3.1, .28, -1)
    stroke(pen, [(10, 53), (46, 49), (87, 47)], 2.6)
    drips(pen, m, 5, 11)
    paint(art, m, color)
    return finish(art, w, h, color)


def sun_tag():
    w, h = 96, 64
    art = canvas(w, h)
    m, pen = mask(w, h)
    sunburst(pen, 48, 31, 29, 15)
    paint(art, grow(m, 2), OCHRE)
    paint(art, m, INK)
    return finish(art, w, h, OCHRE)


def tag(kind):
    w, h = 96, 64
    art = canvas(w, h)
    ell, poly, line = scaled(art)
    c = (PINK, CYAN, BONE, LIME, ORANGE, RED, GOLD, BONE, CYAN, VIOLET, RED, LIME)[kind]
    if kind in (0, 3, 8, 11):
        # Quick one-line signatures with an underline flick.
        word = {0: (2, 5, 1, 0), 3: (6, 3, 8), 8: (4, 7, 2, 6), 11: (1, 0, 4)}[kind]
        step = 68 / len(word)
        for i, g in enumerate(word):
            for s in GLYPHS[g]:
                line([(13 + i * step + step * .74 * x + (1 - y) * 7, 12 + 28 * y + rng.uniform(-2, 2)) for x, y in s], 4, c)
        line([(10, 50), (48, 46), (86, 49), (72, 54)], 3, c)
    elif kind == 1:
        poly([(18, 45), (14, 17), (32, 31), (48, 9), (64, 31), (82, 17), (78, 45)], c)
        poly([(24, 39), (22, 28), (34, 37), (48, 20), (62, 37), (74, 28), (72, 39)], INK)
        poly([(18, 49), (78, 49), (77, 55), (19, 55)], c)
    elif kind == 2:
        pts = [(48 + (3 + a * 1.35) * cos(a), 31 + (2 + a * 1.2) * sin(a)) for a in np.arange(0, 17, .3)]
        line(pts, 4, c)
    elif kind == 4:
        poly([(57, 3), (27, 35), (45, 35), (35, 60), (70, 25), (51, 25)], INK)
        poly([(54, 9), (33, 32), (50, 32), (43, 49), (63, 28), (47, 28)], c)
    elif kind == 5:
        ell(48, 32, 28, 28, c)
        ell(48, 32, 22, 22, INK)
        for k in range(3):
            a = k * 2 * pi / 3 - pi / 2
            line([(48, 32), (48 + 24 * cos(a), 32 + 24 * sin(a))], 6, c)
        ell(48, 32, 7, 7, c)
    elif kind == 6:
        ell(48, 31, 27, 27, INK)
        ell(48, 31, 24, 24, c)
        for s in (-1, 1):
            line([(48 + s * 10 - 4, 20), (48 + s * 10 + 4, 28)], 3, INK)
            line([(48 + s * 10 + 4, 20), (48 + s * 10 - 4, 28)], 3, INK)
        line([(33, 37), (42, 45), (55, 45), (63, 36)], 4, INK)
        ell(56, 48, 5, 6, PINK)
    elif kind == 7:
        # Torn notice: a missing pet with too many legs.
        poly([(22, 3), (74, 5), (73, 49), (61, 60), (52, 53), (23, 59)], c)
        poly([(28, 9), (68, 10), (67, 34), (29, 34)], (115, 109, 104))
        ell(48, 22, 12, 7, INK)
        for x in range(35, 64, 5):
            line([(x, 24), (x - 2, 32)], 2, INK)
        for x in (43, 49, 54):
            ell(x, 19, 1.5, 1.5, GOLD)
        for y, x in ((40, 66), (45, 60), (50, 47)):
            line([(30, y), (x, y)], 2, (133, 124, 116))
    elif kind == 9:
        poly([(6, 25), (58, 25), (58, 9), (91, 32), (58, 55), (58, 39), (6, 39)], INK)
        poly([(10, 28), (61, 28), (61, 17), (84, 32), (61, 47), (61, 36), (10, 36)], c)
    elif kind == 10:
        m, pen = mask(w, h)
        for i, g in enumerate((3, 6, 5)):
            for s in GLYPHS[g]:
                stroke(pen, [(13 + i * 25 + 19 * x, 13 + 31 * y) for x, y in s], 8)
        paint(art, grow(m, 4), INK)
        paint(art, m, GOLD, c)
    # Wet paint runs under every mark except the paper notice.
    if kind != 7:
        m = art.getchannel('A')
        runs = Image.new('L', m.size)
        base = m.copy()
        drips(ImageDraw.Draw(base), m, 5, 13)
        runs = ImageChops.subtract(base, m)
        paint(art, runs, c)
    return finish(art, w, h, None if kind == 7 else c)


murals = [black_sun(), traveller(), racer(), watcher(),
          starbird(), scrapper(), deepworm(),
          defaced_cog()]
sheet = Image.new('RGBA', (640, 384))
for i, image in enumerate(murals):
    sheet.paste(image, (i % 4 * 160, i // 4 * 128))
for i in range(12):
    custom = {0: lambda: scrawl('SUN', BLOOD), 3: lambda: scrawl('BLACK', OCHRE), 5: sun_tag,
              8: lambda: scrawl('LUCK', CYAN), 10: lambda: scrawl('BACK', (224, 91, 32)),
              11: lambda: scrawl('SCUBA', BONE)}
    sheet.paste(custom[i]() if i in custom else tag(i), (i % 6 * 96, 256 + i // 6 * 64))
(assets / 'textures/city').mkdir(parents=True, exist_ok=True)
sheet.save(assets / 'textures/city/graffiti.png', optimize=True)

# A seamless two second repulsor whine. Every partial completes whole cycles in the loop.
# The game bends its pitch as a vehicle closes and recedes.
rate, seconds = 44100, 2
t = np.arange(rate * seconds) / rate


def partial(hz, gain, depth=0, wobble=1):
    hz = round(hz * seconds) / seconds
    return gain * np.sin(2 * np.pi * hz * t + depth * np.sin(2 * np.pi * wobble * t))


whine = (partial(1180, .50, 1.6, 6) + partial(1187, .34, 1.1, 5) + partial(1770, .25, 2.0, 7)
         + partial(2360, .17, 1.4, 11) + partial(3541, .07, 2.4, 9) + partial(590, .20, .6, 3)
         + partial(148, .15) + partial(296, .09))
whine *= 1 + .13 * np.sin(2 * np.pi * 23 * t) + .06 * np.sin(2 * np.pi * 47 * t)
spectrum = np.fft.rfft(np.random.default_rng(88).normal(size=len(t)))
hz = np.fft.rfftfreq(len(t), 1 / rate)
air = np.fft.irfft(spectrum * np.exp(-((np.log2(np.maximum(hz, 1) / 2300)) / .75) ** 2), len(t))
mix = np.tanh(whine + .19 * air / air.std())
(assets / 'sounds/city').mkdir(parents=True, exist_ok=True)
sf.write(assets / 'sounds/city/speeder_hum.ogg', mix / np.abs(mix).max() * .72, rate)
