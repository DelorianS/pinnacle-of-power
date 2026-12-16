# Original furnishings for the Coruscant apartments: textures, block models, states, items and loot. Requires Pillow.
from math import cos, pi, sin, sqrt
from pathlib import Path
from random import Random
import json
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / 'src/main/resources'
assets = root / 'assets/pinnacleofpower'
rng = Random(1977)
NS = 'pinnacleofpower:'
mined = []


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=1) + '\n', encoding='utf-8')


def shade(c, n):
    return tuple(max(0, min(255, v + n)) for v in c[:3]) + tuple(c[3:])


def canvas(base, grain=3, size=16):
    image = Image.new('RGBA', (size, size))
    for y in range(size):
        for x in range(size):
            image.putpixel((x, y), shade((*base, 255), rng.randrange(-grain, grain + 1)))
    return image, ImageDraw.Draw(image)


def save(name, image):
    path = assets / 'textures/block' / ('apartment_' + name + '.png')
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


# ---- Materials ----
IVORY, GREY, WORN, STEEL = (226, 229, 224), (143, 148, 146), (184, 181, 164), (62, 66, 69)
for name, base, grain in [('ivory', IVORY, 2), ('cushion', (176, 178, 170), 4), ('trim', GREY, 4), ('steel', STEEL, 5),
                          ('black', (33, 35, 37), 4), ('worn', WORN, 7), ('cup', (171, 163, 141), 4)]:
    save(name, canvas(base, grain)[0])
for name, light in [('glow', (255, 252, 236)), ('tube', (214, 240, 226))]:
    image, pen = canvas(light, 1)
    save(name, image)

image, pen = canvas(IVORY, 2)  # Long wall panels with one recessed seam.
pen.line((0, 15, 15, 15), fill=shade(IVORY, -62))
pen.line((0, 0, 15, 0), fill=shade(IVORY, 12))
save('pale_panel', image)
image, pen = canvas((176, 181, 176), 3)  # Polished concrete, lightly clouded.
for _ in range(5):
    x, y = rng.randrange(16), rng.randrange(16)
    pen.line((x, y, x + rng.randrange(2, 6), y), fill=shade((176, 181, 176, 255), rng.choice((-7, 6))))
save('pale_floor', image)
image, pen = canvas((246, 246, 236), 2)
pen.rectangle((0, 0, 15, 15), outline=(176, 180, 176))
save('glow_panel', image)

image, pen = canvas((104, 106, 98), 6)  # Riveted lower panels, scuffed at the skirting.
pen.rectangle((0, 0, 15, 15), outline=(70, 72, 68))
pen.line((1, 1, 14, 1), fill=(126, 128, 118))
for x in (2, 13):
    for y in (3, 12):
        pen.point((x, y), fill=(58, 60, 57))
for _ in range(11):
    x = rng.randrange(1, 14)
    pen.line((x, rng.randrange(11, 15), x + rng.randrange(3), 14), fill=(78, 74, 64))
save('worn_panel', image)
image, pen = canvas((122, 126, 116), 4)  # Corrugated sheet.
for x in range(16):
    for y in range(16):
        image.putpixel((x, y), shade(image.getpixel((x, y)), (14, 2, -22, -34)[x % 4]))
pen.line((0, 15, 15, 15), fill=(72, 75, 70))
save('corrugated_panel', image)

image = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16):
        n = rng.randrange(-3, 4)
        image.putpixel((x, y), (190 + n, 219 + n, 196 + n, 172 + rng.randrange(-5, 6)))
save('haze_window', image)
image = Image.new('RGBA', (16, 16), (214, 232, 234, 15))
pen = ImageDraw.Draw(image)
for k in range(3):
    pen.point([(3 + k, 5 - k), (11 + k, 13 - k)], fill=(255, 255, 255, 46))
save('viewport', image)

# ---- Fronts ----


def front(name, base, kind):
    image, pen = canvas(base, 2 if base == IVORY else 6)
    dark, line = shade(base, -120), shade(base, -48)
    if kind == 0:  # Two doors and a drawer.
        pen.rectangle((0, 3, 15, 15), outline=line)
        pen.line((8, 5, 8, 15), fill=line)
        pen.line((0, 5, 15, 5), fill=line)
        pen.point([(6, 8), (10, 8), (8, 4)], fill=dark)
    elif kind == 1:  # Cooling slots.
        pen.rectangle((0, 3, 15, 15), outline=line)
        for x in range(2, 14, 2):
            pen.line((x, 5, x, 7), fill=dark)
        for y in (10, 12):
            pen.line((3, y, 12, y), fill=shade(base, -84))
    elif kind == 2:  # Switches and gauges.
        pen.rectangle((1, 4, 14, 9), fill=shade(base, -68), outline=line)
        pen.ellipse((2, 5, 5, 8), fill=(31, 37, 39), outline=shade(base, 12))
        pen.ellipse((7, 5, 10, 8), fill=(31, 37, 39), outline=shade(base, 12))
        pen.point([(12, 6), (3, 6)], fill=(92, 205, 236))
        pen.point([(12, 7), (8, 7)], fill=(238, 132, 62))
        pen.line((0, 12, 15, 12), fill=line)
    save(name, image)


for k in range(3):
    front('counter_' + str(k), IVORY, k)
    front('worn_counter_' + str(k), WORN, k)

image, pen = canvas((151, 156, 153), 3, 32)  # Small framed monitor over a row of switches.
pen.rectangle((0, 0, 31, 31), outline=(104, 109, 108))
pen.rectangle((4, 3, 27, 20), fill=(17, 38, 34), outline=(67, 75, 73))
for x in range(5, 27):
    for k, light in enumerate([(191, 235, 211), (95, 170, 142), (54, 112, 95)]):
        y = 11.5 + (4.6 - k) * sin(x * .42 + k * 1.3)
        pen.line((x, y, x, y + 1 + (k == 0)), fill=light)
pen.rectangle((4, 24, 27, 28), fill=(201, 206, 200), outline=(98, 103, 102))
for x, tint in [(6, (44, 50, 51)), (10, (83, 171, 133)), (14, (44, 50, 51)), (19, (204, 103, 57)), (23, (44, 50, 51))]:
    pen.rectangle((x, 25, x + 2, 27), fill=tint)
save('monitor', image)
image, pen = canvas((73, 92, 91), 6)
pen.line((0, 7, 15, 7), fill=(38, 49, 50))
for x in (3, 11):
    pen.rectangle((x, 5, x + 2, 9), fill=(149, 151, 140), outline=(46, 52, 52))
save('case', image)
image, pen = canvas((99, 103, 101), 5)
for x in (0, 8):
    pen.line((x, 0, x, 15), fill=(65, 69, 69))
pen.line((4, 0, 4, 15), fill=(119, 123, 120))
save('duct', image)

image, pen = canvas((34, 44, 52), 2, 32)  # Listing screen: a tower, its storeys and a price line.
pen.rectangle((0, 0, 31, 31), outline=(150, 156, 154))
pen.rectangle((2, 2, 29, 29), fill=(11, 27, 36), outline=(48, 139, 152))
pen.rectangle((6, 12, 14, 26), fill=(31, 84, 98))
pen.rectangle((4, 7, 16, 12), fill=(104, 226, 229))
pen.line((10, 4, 10, 7), fill=(104, 226, 229))
for y in range(14, 26, 3):
    for x in (8, 11):
        pen.rectangle((x, y, x + 1, y + 1), fill=(252, 204, 118))
for y, w, tint in [(6, 7, (208, 250, 246)), (10, 5, (71, 143, 154)), (14, 7, (71, 143, 154)), (20, 8, (252, 204, 118)), (24, 5, (252, 204, 118))]:
    pen.line((19, y, 19 + w, y), fill=tint, width=2)
save('terminal', image)

# ---- Geometry. Boxes are authored facing north and may reach one block past the cell. ----


def tex(name):
    return NS + 'block/apartment_' + name


def box(a, b, t, light=0, **faces):
    """One box. Keyword faces replace a side's texture; a trailing ! asks the neighbour to cull it."""
    out = {}
    size = [b[i] - a[i] for i in range(3)]
    for side in ('north', 'south', 'east', 'west', 'up', 'down'):
        w, h = (size[0], size[2]) if side in ('up', 'down') else (size[2] if side in ('east', 'west') else size[0], size[1])
        # Keep detailed fronts aligned with the block, but let long furniture reuse the plain material.
        u = a[2] if side in ('east', 'west') else a[0]
        v = 16 - b[1] if side not in ('up', 'down') else a[2]
        if side in ('north', 'east'):
            u = 16 - u - w
        uv = [u, v, u + w, v + h] if 0 <= u and u + w <= 16 and 0 <= v and v + h <= 16 else [0, 0, min(16, w), min(16, h)]
        out[side] = {'uv': [round(n, 3) for n in uv], 'texture': '#' + faces.get(side, t)}
        edge = {'north': a[2] == 0, 'south': b[2] == 16, 'west': a[0] == 0, 'east': b[0] == 16, 'up': b[1] == 16, 'down': a[1] == 0}[side]
        if edge and all(0 <= a[i] and b[i] <= 16 for i in range(3)):
            out[side]['cullface'] = side
    e = {'from': [round(n, 3) for n in a], 'to': [round(n, 3) for n in b], 'faces': out}
    if light:
        e['forge_data'] = {'block_light': light, 'sky_light': light, 'ambient_occlusion': False}
    return e


def disc(x, z, r, y0, y1, t, sides=16, light=0):
    """A regular prism made from rectangles between opposite sides."""
    half, short = r * cos(pi / sides), r * sin(pi / sides)
    out = []
    for angle in ((0, 22.5, 45, -22.5) if sides == 16 else (0, 45)):
        for p, q in ((half, short), (short, half)):
            e = box([x - p, y0, z - q], [x + p, y1, z + q], t, light)
            for f in e['faces'].values():
                f.pop('cullface', None)
            if angle:
                e['rotation'] = {'origin': [x, 8, z], 'axis': 'y', 'angle': angle}
            out.append(e)
    return out


def model(name, elements, *textures, render=None, display=None, ao=True, particle=None):
    names = sorted({f['texture'][1:] for e in elements for f in e['faces'].values()})
    obj = {'parent': 'minecraft:block/block', 'textures': {n: tex(n) for n in names}, 'elements': elements}
    obj['textures']['particle'] = tex(particle or names[0])
    if render:
        obj['render_type'] = render
    if not ao:
        obj['ambientocclusion'] = False
    if display:
        obj['display'] = {'gui': {'rotation': [24, 215, 0], 'translation': [0, display[1], 0], 'scale': [display[0]] * 3},
                          'ground': {'scale': [.2] * 3}, 'fixed': {'scale': [.3] * 3},
                          'firstperson_righthand': {'rotation': [0, 45, 0], 'scale': [.2] * 3},
                          'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2, 0], 'scale': [.2] * 3}}
    write(assets / 'models/block/apartment' / (name + '.json'), obj)


TURN = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def ref(name, **turn):
    return {'model': NS + 'block/apartment/' + name, **{k: v for k, v in turn.items() if v}}


def register(name, states, item=None):
    write(assets / 'blockstates' / (name + '.json'), {'variants': states})
    mined.append(NS + name)
    if item is None:
        return
    write(assets / 'models/item' / (name + '.json'), {'parent': NS + 'block/apartment/' + item})
    write(root / 'data/pinnacleofpower/loot_tables/blocks' / (name + '.json'), {'type': 'minecraft:block', 'pools': [
        {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': NS + name}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


def faced(name, elements, **kw):
    model(name, elements, **kw)
    register(name, {'facing=' + d: ref(name, y=r) for d, r in TURN.items()}, name)


for name in ('pale_panel', 'pale_floor', 'glow_panel', 'worn_panel', 'corrugated_panel', 'haze_window'):
    model(name, [box([0, 0, 0], [16, 16, 16], name)], render='minecraft:translucent' if name == 'haze_window' else None)
    register(name, {'': ref(name)}, name)
model('residence_terminal', [box([0, 0, 0], [16, 16, 16], 'trim', north='terminal', south='terminal', east='terminal', west='terminal')])
register('residence_terminal', {'': ref('residence_terminal')})

# Windows. Corner 1 to 4 is top first, top last, bottom first, bottom last along the window's axis.
states = {}
for corner in range(5):
    parts = [box([0, 0, 7], [16, 16, 9], 'viewport')]
    if corner:
        for k in range(6):
            depth = round(8 - sqrt(64 - (7.5 - k) ** 2), 2)
            x = k if corner % 2 else 15 - k
            parts.append(box([x, 16 - depth if corner < 3 else 0, 1], [x + 1, 16 if corner < 3 else depth, 15], 'trim'))
    model('viewport_' + str(corner), parts, render='minecraft:translucent', ao=False, particle='viewport')
    for axis, turn in (('x', 0), ('z', 90)):
        states[f'axis={axis},corner={corner}'] = ref('viewport_' + str(corner), y=turn)
register('viewport', states, 'viewport_0')

for name, skin in (('counter', 'ivory'), ('worn_counter', 'worn')):
    for k in range(4):
        if k < 3:
            parts = [box([0, 0, 3], [16, 2, 16], 'steel'), box([0, 2, 1], [16, 14, 16], skin, north=f'{name}_{k}'),
                     box([0, 14, 0], [16, 16, 16], skin)]
        else:  # Open shelves with a few things left on them.
            parts = [box([0, 0, 14], [16, 14, 16], skin), box([0, 0, 1], [1.5, 14, 14], skin), box([14.5, 0, 1], [16, 14, 14], skin),
                     box([0, 14, 0], [16, 16, 16], skin)]
            parts += [box([1.5, y, 1], [14.5, y + 1, 14], skin) for y in (0, 5, 9.5)]
            parts += [box([3, 1, 4], [8, 4, 11], 'case'), box([10, 6, 5], [12, 8.5, 8], 'cup'), box([4, 10.5, 4], [10, 12, 10], 'steel')]
        model(f'{name}_{k}', parts, particle=skin)
    register(name, {f'facing={d},style={k}': ref(f'{name}_{k}', y=r) for d, r in TURN.items() for k in range(4)}, name + '_0')

tops = []
jars = []
for x in (3, 8, 13):
    jars += disc(x, 8, 2.4, 0, 2, 'ivory', 8) + disc(x, 8, 2, 2, 9, 'trim', 8) + disc(x, 8, 2.2, 5, 5.8, 'steel', 8) + disc(x, 8, 2.4, 9, 11.5, 'ivory', 8)
tops.append(jars)
kettle = disc(8, 8, 4.4, 0, 5, 'ivory', 16) + disc(8, 8, 3.6, 5, 7, 'ivory', 16) + disc(8, 8, 1, 7, 8, 'steel', 8)
kettle += [box([3.4, 5, 7.4], [4.3, 11, 8.6], 'black'), box([11.7, 5, 7.4], [12.6, 11, 8.6], 'black'), box([3.4, 11, 7.4], [12.6, 11.9, 8.6], 'black')]
tops.append(kettle)
tops.append([box([2, 0, 4], [9, 9, 13], 'ivory', north='counter_2'), box([2.5, 9, 5], [8.5, 10.5, 12], 'trim'),
             box([9, 0, 5], [14, 1, 12], 'steel')] + disc(11.6, 8.2, 1.8, 1, 5, 'trim', 8))
tops.append([box([1, 0, 5], [11, 5, 12], 'trim', north='counter_2'), box([2, 5, 6], [10, 5.6, 11], 'steel'),
             box([12, 0, 5], [15, 1, 11], 'case'), box([12.3, 1, 5.4], [14.8, 2, 10.6], 'worn')])
globe = []
for y in range(8):
    globe += disc(9, 8, sqrt(max(.1, 17.6 - (y + .5 - 4) ** 2)), 1 + y, 2 + y, 'trim' if y == 3 else 'ivory', 16)
tops.append(disc(8, 8, 7.6, 0, 1, 'trim', 16) + globe + disc(2.8, 5.6, 1.5, 1, 6, 'cup', 8) + disc(3.2, 10, 1.4, 1, 4, 'cup', 8))
for k, parts in enumerate(tops):
    model('countertop_' + str(k), parts, particle='ivory', ao=False)
register('countertop', {f'facing={d},style={k}': ref(f'countertop_{k}', y=r) for d, r in TURN.items() for k in range(5)}, 'countertop_0')

faced('tulip_chair', disc(8, 8, 5.6, 0, .8, 'ivory') + disc(8, 8, 3.4, .8, 1.8, 'ivory') + disc(8, 8, 1.2, 1.8, 7, 'ivory', 8) + [
    box([2.5, 7, 2.5], [13.5, 8.5, 13.5], 'ivory'), box([3.2, 8.5, 2.9], [12.8, 9.6, 12], 'cushion'),
    box([2, 8, 6], [3.2, 12, 13.5], 'ivory'), box([12.8, 8, 6], [14, 12, 13.5], 'ivory'),
    box([2.5, 8.5, 12.6], [13.5, 19, 14.2], 'ivory'), box([3.4, 19, 13], [12.6, 25, 14.6], 'ivory'),
    box([3.6, 9.6, 12], [12.4, 18.6, 12.6], 'cushion'), box([4.4, 18.6, 12.5], [11.6, 24, 13], 'cushion')],
      display=(.5, -1), ao=False, particle='ivory')
faced('steel_chair', [box([x, 0, z], [x + 1, 8, z + 1], 'steel') for x in (3, 12) for z in (3, 12)] + [
    box([2.6, 8, 2.6], [13.4, 9.2, 13.4], 'black'), box([3, 9, 12.2], [4, 17, 13.2], 'steel'), box([12, 9, 12.2], [13, 17, 13.2], 'steel'),
    box([3, 16, 12.2], [13, 17.2, 13.2], 'steel'), box([4, 11, 12.5], [12, 12, 13], 'steel'), box([4, 13.5, 12.5], [12, 14.5, 13], 'steel')],
      display=(.55, 0), ao=False, particle='steel')
faced('bar_stool', disc(8, 8, 5, 0, 1, 'steel') + disc(8, 8, 1.1, 1, 10, 'trim', 8) + disc(8, 8, 3.2, 4, 4.8, 'steel', 8)
      + disc(8, 8, 5.4, 10, 12.2, 'black') + [box([3.5, 12, 11.6], [12.5, 16, 13], 'black')], ao=False, particle='steel')
faced('pedestal_table', disc(8, 8, 23.5, 14.4, 16, 'ivory') + disc(8, 8, 22.8, 13.8, 14.4, 'trim') + disc(8, 8, 20, 12.6, 13.8, 'ivory')
      + disc(8, 8, 16.4, 11, 12.6, 'ivory') + disc(8, 8, 13.4, 9, 11, 'ivory') + disc(8, 8, 11.6, 6.4, 9, 'ivory') + disc(8, 8, 11, 5.8, 6.4, 'steel')
      + disc(8, 8, 11.6, 1.2, 5.8, 'ivory') + disc(8, 8, 12.4, 0, 1.2, 'trim'), display=(.26, 0), ao=False, particle='ivory')
faced('work_table', [box([-7, 14, -1], [23, 16, 17], 'worn')] + disc(-6.8, 8, 9.1, 14, 15.99, 'worn') + disc(22.8, 8, 9.1, 14, 15.99, 'worn') + [
    box([-7, 0, 3], [-3, 14, 13], 'worn'), box([19, 0, 3], [23, 14, 13], 'worn'), box([-3, 11, 7], [19, 13, 9], 'steel')],
      display=(.26, 0), ao=False, particle='worn')
# The pendant hangs from one block below its cell to the top of the cell above.
lamp = disc(8, 8, 23.9, -15.8, -14.2, 'trim') + disc(8, 8, 22.6, -14.2, -12, 'trim') + disc(8, 8, 19, -12, -9.6, 'trim')
lamp += disc(8, 8, 15.4, -9.6, -6.4, 'trim') + disc(8, 8, 12.6, -6.4, -2, 'trim') + disc(8, 8, 10.8, -2, 5, 'trim')
lamp += disc(8, 8, 9.8, 5, 14, 'trim') + disc(8, 8, 10.6, 14, 15.4, 'steel') + disc(8, 8, 10.6, 15.4, 22, 'trim') + disc(8, 8, 8.6, 22, 32, 'trim')
# Nested rings share the underside, so each steps down by a hair.
lamp += disc(8, 8, 20.4, -15.9, -15.5, 'glow', light=15) + disc(8, 8, 14.6, -16, -15.5, 'trim')
faced('bell_lamp', lamp, display=(.26, 0), ao=False, particle='trim')
faced('strip_light', [box([1, 14, 5.5], [15, 16, 10.5], 'steel'), box([1.6, 12.8, 6.6], [14.4, 14, 9.4], 'tube', light=15)], ao=False, particle='steel')
faced('wall_monitor', [box([1, 1, 14], [15, 15, 16], 'trim', north='monitor')], ao=False, particle='trim')
lit = json.loads((assets / 'models/block/apartment/wall_monitor.json').read_text())
lit['elements'][0]['faces']['north'] |= {'uv': [0, 0, 16, 16], 'forge_data': {'block_light': 12, 'sky_light': 12}}
write(assets / 'models/block/apartment/wall_monitor.json', lit)
faced('equipment_case', [box([1, 0, 3], [15, 8, 13], 'case'), box([5.5, 8, 7.2], [6.5, 9.4, 8.8], 'black'), box([9.5, 8, 7.2], [10.5, 9.4, 8.8], 'black'),
                         box([5.5, 9.4, 7.2], [10.5, 10.2, 8.8], 'black')], ao=False, particle='case')
model('air_duct', [box([2.5, 0, 2.5], [13.5, 16, 13.5], 'duct'), box([1.8, 0, 1.8], [14.2, 1.5, 14.2], 'trim')], ao=False, particle='duct')
register('air_duct', {'axis=y': ref('air_duct'), 'axis=z': ref('air_duct', x=90), 'axis=x': ref('air_duct', x=90, y=90)}, 'air_duct')
model('ceiling_joist', [box([6.5, 7, 0], [9.5, 16, 16], 'steel'), box([4, 5.5, 0], [12, 7, 16], 'steel')], ao=False, particle='steel')
register('ceiling_joist', {'axis=z': ref('ceiling_joist'), 'axis=x': ref('ceiling_joist', y=90)}, 'ceiling_joist')

tag = root / 'data/minecraft/tags/blocks/mineable/pickaxe.json'
values = json.loads(tag.read_text())
values['values'] += [n for n in mined if n not in values['values']]
tag.write_text(json.dumps(values, indent=2) + '\n', encoding='utf-8')
