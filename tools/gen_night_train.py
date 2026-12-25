"""Night Line cars. Run with Python 3, Pillow and numpy. Dimensions are in world blocks."""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
SIZE, DENSITY, PAD = 512, 24, 4
PALETTE = {
    'pearl': '#d6dfdc', 'steel': '#879ca6', 'brass': '#e9a34c', 'teal': '#087c89',
    'hull': '#194457', 'seal': '#182331', 'glass': '#123449', 'deck': '#425362',
    'light': '#d1ffff', 'blue': '#4bebf6', 'amber': '#ffba55', 'vent': '#324659',
    'display': '#0b1b2a', 'console': '#193644',
}
GLOW = {'light', 'blue', 'amber'}
parts, islands = [], {}
rng = np.random.default_rng(421)


def surface(material, w, h):
    """One island per material and face shape, including its own trim and fasteners."""
    im = Image.new('RGB', (w, h), PALETTE[material])
    draw = ImageDraw.Draw(im)
    if material == 'deck' and min(w, h) > 25:
        for y in range(0, h, 12):
            for x in range(0, w, 18):
                draw.rectangle((x, y, x+17, y+11), outline='#334252')
                draw.line((x+2, y+1, x+15, y+1), '#596a77')
                for i in range(4, 15, 4):
                    draw.line((x+i, y+7, x+i+1, y+6), '#384958')
        for y in (7, h-9):
            draw.rectangle((0, y-1, w, y+2), '#233341')
            draw.line((0, y, w, y), '#e3aa61')
            for x in range(3, w, 12):
                draw.line((x, y+1, x+4, y+1), '#a57147')
    elif material == 'glass':
        for x in range(-h, w, 27):
            for offset, colour in enumerate(('#27566a', '#235267', '#174358', '#174358', '#28576b')):
                draw.line((x+offset, h, x+h+offset, 0), colour)
        draw.rectangle((0, 0, w-1, h-1), outline='#091e30', width=2)
    elif material == 'vent':
        for y in range(3, h-2, 4):
            draw.line((2, y, w-3, y), '#131f2c', 2)
            draw.line((2, y+1, w-3, y+1), '#637681')
        for x in range(8, w, 19):
            draw.line((x, 1, x, h-2), '#3e5260', 2)
    elif material == 'console' and min(w, h) >= 8:
        draw.rectangle((1, 1, w-2, h-2), outline='#65838d')
        draw.line((3, h//2, w-4, h//2), '#53bacc')
        for x in range(4, w-3, 5):
            draw.rectangle((x-1, h//2-1, x+1, h//2+1), '#ffc263' if x == 4 else '#94f8f1')
    elif material in ('pearl', 'steel', 'hull', 'teal') and min(w, h) >= 6:
        for x in range(24, w-5, 24):
            draw.line((x, 0, x, h-1), '#435969')
        for x in (2, w-3):
            for y in (2, h-3):
                draw.point((x, y), '#344555')
                draw.point((x, y+1), '#a3b6bb')
    pixels = np.asarray(im, dtype=float)
    relief = np.zeros((h, w))
    if min(w, h) > 2:
        relief[[0, -1], :] = [[.45], [-.55]]
        relief[:, [0, -1]] = [.32, -.48]
    if material not in GLOW:
        grain = rng.normal(0, 1.7, (h, w)) + rng.normal(0, 2, (h, 1))
        if material in ('display', 'seal', 'glass'):
            grain *= .5
        pixels += (grain + relief*42)[:, :, None]
    colour = np.clip(pixels, 0, 255).astype('uint8')
    # LabPBR: smoothness, F0 / conductor ID, porosity, emission. Encode bevels in RG.
    spec = np.full((h, w, 4), (147, 12, 0, 255), dtype='uint8')
    if material in GLOW:
        spec[:] = (209, 10, 0, 235)
    elif material in ('brass', 'steel'):
        spec[:] = (193, 231 if material == 'brass' else 230, 0, 255)
    elif material == 'glass':
        spec[:] = (240, 10, 0, 255)
    elif material in ('deck', 'seal', 'vent'):
        spec[:] = (75, 10, 0, 255)
    normal = np.full((h, w, 4), (128, 128, 255, 255), dtype='uint8')
    if min(w, h) > 2:
        dy, dx = np.gradient(colour.mean(axis=2))
        normal[:, :, 0] = np.clip(128-dx*.7, 45, 211)
        normal[:, :, 1] = np.clip(128+dy*.7, 45, 211)
        normal[:, :, 2] = 255+np.minimum(0, relief*48)
    return colour, spec, normal


def atlas():
    maps = [Image.new('RGB', (SIZE, SIZE)), Image.new('RGBA', (SIZE, SIZE)), Image.new('RGBA', (SIZE, SIZE))]
    x = y = row = 0
    for key in sorted(islands, key=lambda k: -k[2]):
        _, w, h = key
        if x+w+2*PAD > SIZE:
            x, y, row = 0, y+row, 0
        assert y+h+2*PAD <= SIZE, 'Night Line atlas full'
        for image, tile in zip(maps, surface(*key)):
            image.paste(Image.fromarray(np.pad(tile, ((PAD, PAD), (PAD, PAD), (0, 0)), mode='edge')), (x, y))
        u, v = x+PAD, y+PAD
        islands[key].extend(a*16/SIZE for a in (u, v, u+w, v+h))
        x += w+2*PAD
        row = max(row, h+2*PAD)
    for image, suffix in zip(maps, ('', '_s', '_n')):
        image.save(ASSETS / f'textures/block/night_train{suffix}.png')


def point(x, y, z):
    # The renderer applies a uniform 12x scale so the train fits vanilla model bounds.
    return [round((n+6)*4/3, 5) for n in (x, y, z)]


def box(material, x, y, z, w, h, d, angle=0, door=0):
    faces = {}
    for axis, a, b in [('up down', w, d), ('north south', w, h), ('east west', d, h)]:
        key = (material, max(1, round(a*DENSITY)), max(1, round(b*DENSITY)))
        face = dict(texture='#body', uv=islands.setdefault(key, []))
        if door or material in GLOW:
            face['tintindex'] = door or 1
        for side in axis.split():
            faces[side] = face
    part = {'from': point(x-w/2, y-h/2, z-d/2), 'to': point(x+w/2, y+h/2, z+d/2), 'faces': faces}
    if angle:
        part['rotation'] = dict(origin=point(x, y, z), axis='z', angle=angle)
    parts.append(part)


def doorway(x, side):
    # Groups 2/3 slide north, 4/5 south. Each window has a recessed rubber surround.
    for direction in (-1, 1):
        group = (2 if side < 0 else 4) + (direction > 0)
        leaf = x+direction*.31
        box('teal', leaf, .94, side*1.365, .62, .88, .095, door=group)
        box('pearl', leaf, 2.53, side*1.365, .62, .34, .095, door=group)
        for dx in (.045, .575):
            box('seal', x+direction*dx, 1.87, side*1.365, .09, .98, .095, door=group)
        box('brass', leaf, 1.24, side*1.368, .62, .07, .11, door=group)


def car(x):
    cab = abs(x) > 5
    box('deck', x, .39, 0, 3.6, .22, 2.64)
    box('seal', x, .25, 0, 3.36, .21, 2.33)
    box('pearl', x, 3.12, 0, 3.48, .24, 2.74)
    box('steel', x, 3.29, 0, 3.15, .16, 2.38)
    box('vent', x, 3.4, 0, 2.18, .12, 1.47)
    box('seal', x, 3, 0, 3.39, .09, .68)
    box('light', x, 2.94, 0, 3.05, .04, .37)
    for side in (-1, 1):
        z = side*1.23
        box('hull', x, 2.85, z, 3.42, .33, .21)
        box('display', x, 2.86, side*1.34, 3.22, .24, .04)
        box('amber', x, 2.698, side*1.34, 3.35, .045, .05)
        if cab:
            box('pearl', x, .55, z, 3.43, .33, .16)
        else:
            for direction in (-1, 1):
                box('pearl', x+direction*1.17, .55, z, 1.09, .33, .16)
        box('blue', x, .34, side*1.31, 3.28, .07, .09)
        box('brass', x, 2.65, side*1.09, 3.3, .065, .065)
        for direction in (-1, 1):
            post = x+direction*1.62
            box('pearl', post, 1.64, z, .15, 2.28, .18)
            box('brass', post, 1.62, side*1.115, .07, 2.18, .075)
            box('vent', x+direction*1.27, .24, side*1.02, .65, .33, .39)
            box('blue', x+direction*1.27, .085, side*1.02, .49, .08, .3)
        if cab:
            box('teal', x, .96, z, 3.2, .55, .16)
            box('steel', x, 1.25, z, 3.16, .085, .18)
            box('brass', x, 1.12, side*1.313, 3.12, .07, .03)
            box('hull', x, 1.98, z, .09, 1.43, .16)
        else:
            for direction in (-1, 1):
                panel = x+direction*1.09
                box('teal', panel, .96, z, .94, .55, .16)
                box('steel', panel, 1.25, z, .94, .085, .17)
                box('brass', panel, 1.12, side*1.31, .94, .07, .02)
                box('hull', x+direction*.67, 1.96, z, .095, 1.48, .16)
            doorway(x, side)


def nose(end):
    # Keep the lower cowl inside the terminal buffers at +/-9.5. Cant the windshield back.
    box('hull', end*9.1, .75, 0, .58, 1.04, 2.58)
    box('pearl', end*9.44, 1.3, 0, 1.15, .51, 2.69)
    box('teal', end*9.67, 1.17, 0, .8, .18, 2.74)
    box('glass', end*9.47, 2.3, 0, .29, 1.88, 2.57, angle=end*22.5)
    box('steel', end*9.46, 2.3, 0, .32, 1.84, .075, angle=end*22.5)
    box('pearl', end*9, 3.11, 0, .6, .24, 2.7)
    box('console', end*8.84, 1.28, 0, .08, .47, 1.72)
    box('vent', end*9.4, .76, 0, .06, .41, 1.45)
    for side in (-1, 1):
        box('pearl', end*9.46, 2.3, side*1.27, .32, 1.85, .14, angle=end*22.5)
        box('seal', end*10.02, 1.39, side*.89, .09, .25, .76)
        box('light', end*10.08, 1.4, side*.91, .055, .12, .54)
        box('amber', end*10.08, 1.4, side*.56, .055, .12, .075)


for centre in (-7.2, -3.6, 0, 3.6, 7.2):
    car(centre)
for end in (-1, 1):
    nose(end)
    for gap in (1.8, 5.4):
        # Full-height accordion seals around an open passage, with a two-sided destination board.
        x = end*gap
        box('display', x, 2.83, 0, .23, .41, 2.43)
        box('seal', x, 3.12, 0, .21, .19, 2.53)
        for side in (-1, 1):
            box('seal', x, 1.63, side*1.2, .26, 2.33, .16)
            box('steel', x, 1.67, side*1.29, .06, 2.36, .06)
        box('blue', x, 2.63, 0, .24, .04, 1.97)

atlas()
(ASSETS/'models/entity/night_train.json').write_text(
    '{"textures":{"body":"pinnacleofpower:block/night_train","particle":"#body"},"elements":[\n'
    + ',\n'.join(json.dumps(p, separators=(',', ':')) for p in parts)+'\n]}\n')
