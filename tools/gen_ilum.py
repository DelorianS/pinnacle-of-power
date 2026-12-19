"""Generate the Ilum sanctuary's original 16x16 building materials. Requires Pillow."""
import json
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources'
ASSETS = ROOT / 'assets/pinnacleofpower'
DATA = ROOT / 'data/pinnacleofpower'
blocks = []


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf8')


def tile(name, pattern, colors):
    rows = pattern.strip().split()
    assert len(rows) == 16 and all(len(row) == 16 for row in rows), name
    palette = [tuple(bytes.fromhex(c)) for c in colors.split()]
    im = Image.new('RGB', (16, 16))
    im.putdata([palette[int(index)] for row in rows for index in row])
    im.save(ASSETS / f'textures/block/ilum_{name}.png')


def block(name, top=None, elements=None, source=None):
    key = 'ilum_' + name
    model = 'pinnacleofpower:block/' + key
    blocks.append('pinnacleofpower:' + key)
    state = {'variants': {'': {'model': model}}}
    if name in ('rime', 'blue_schist') or name.endswith(('_tip', '_prism')):
        state = {'variants': {'': [{'model': model, 'y': y} for y in (0, 90, 180, 270)]}}
    geom = {'parent': 'minecraft:block/cube_all', 'textures': {'all': model}}
    if top:
        geom = {'parent': 'minecraft:block/cube_column',
                'textures': {'side': model, 'end': 'pinnacleofpower:block/ilum_' + top}}
    if elements:
        tex = 'pinnacleofpower:block/ilum_' + source if source else model
        geom = {'parent': 'minecraft:block/block', 'textures': {'particle': tex, 'ice': tex},
                'elements': elements}
    write(ASSETS / f'blockstates/{key}.json', state)
    write(ASSETS / f'models/block/{key}.json', geom)
    write(ASSETS / f'models/item/{key}.json', {'parent': model})
    write(DATA / f'loot_tables/blocks/{key}.json', {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': blocks[-1]}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


# Narrow mineral seams, staggered across the tile edge.
tile('blue_schist', """
2221112233334322
2222222223332221
1123332222222211
1233443332221110
3443333322111001
3322222210001122
2211111000122222
2110000012333222
1100112234332222
0012223443321221
2223343332211110
2233332221110022
2222221110012222
2211110001222333
3310001122233343
3201112232333333
""", '2c4057 344b61 3c5368 465e73 516e82')
block('blue_schist')

tile('froststone', """
1343334433332142
3544433444444431
3433344444433231
3333444333433421
3423443333333341
3433334333333341
4333333333322341
4333323333223341
3333233333334331
3343333343333431
3434333344333341
3433333332333241
3333223433333241
3232233433333341
2323334432233331
1111111111111110
""", '748fa3 839fb0 96b1c2 a1b9c8 aac2d0 b8d1dc')
block('froststone')

tile('fluted_froststone', """
1421453115423540
1531443114423540
1531443114423440
1531342114433440
1431342114533540
1432443114533540
1432453114523540
1532453114523440
1531442114423440
1431443114423540
1431443114523540
1431443114522540
1531343114422540
1531343114423540
1521443114423540
1421453115423540
""", '425f79 68879c 7c9aaf 95b0c0 abc3d2 bdd3dd')
block('fluted_froststone', 'froststone')

# Eight-point sun inlaid in midnight slate.
tile('sun_tile', """
3444444444444442
4621111661111263
4211111661111123
4116113663116113
4111616776161113
4111167227611113
4113672442763113
4666724884276653
4555724884275553
4112572442752113
4111157227511113
4111515775151113
4115112552115113
4211111551111123
3521111551111252
2333333333333320
""", '101e31 263954 304865 4a6276 5f8095 a57039 d8984e f8c36b fff1b6')
block('sun_tile')

tile('rime', """
2222111123322233
2221111233222332
2321113332223432
2233322232234322
1223322222343221
1122322233332211
1122222333221111
2222223322221112
2222343211121122
2123443221221222
1234432112233321
2333321111223341
2223221111333333
3322221113322223
3322111233222223
3221111233222233
""", '4d7f9f 598fad 639bba 6da6c3 82b6ce a3d4e2')
block('rime')

tile('star_ice', """
2221112223333322
2221112333332232
2122112343322322
1222223443233221
1122334543332221
1122344543322211
1223445654432111
2234556765543222
2234556765543222
1123445654432222
1112344543332221
1112334543222221
2112233443222112
2112233343222122
2222223332221122
2222112323322222
""", '28568e 33759c 4389ae 5fadd1 79cce1 a1e9eb d6fcf5 ffffff')
block('star_ice')

# Interlocking tilted planes, with a solid heart at the trial raycast point.
def crown(lean):
    def facet(bounds, angle=0, axis='z'):
        part = {'from': bounds[:3], 'to': bounds[3:],
                'faces': {face: {'texture': '#ice'} for face in
                          ('north', 'south', 'east', 'west', 'down', 'up')}}
        if angle:
            part['rotation'] = {'origin': [8, 4, 8], 'axis': axis, 'angle': angle}
        return part
    return [facet([0, 0, 0, 16, 3, 16]),
            facet([2, 2, 1, 14, 8, 14]),
            facet([4, 3, 3, 12, 13, 12], 22.5 * lean),
            facet([6, 7, 5, 10, 16, 10], 22.5 * lean),
            facet([1, 3, 5, 6, 10, 12], 22.5, 'x'),
            facet([9, 3, 4, 15, 9, 11], -22.5, 'x')]


MINERAL = """
2233355444222333
2233355444222333
2233345444222333
1233345444223333
1233344444233333
1223334444233343
1223334442333443
1123334442333443
1123334443334443
1122334433344442
1122334433344442
1222333433445442
1222333333445442
1222333333455442
1222333333455442
1222333334455442
"""

# Refracting crystal facets. Side facets align with the cap at each edge.
SIDE = """
2233415552223314
2233415552223414
2233415552233414
2233415552234614
2233415553346614
2233415563346114
2233415663364114
2233416663464114
2234416653463114
2246416554463214
2446415554233314
4463415552223314
4633415552223314
6333415552223315
3333415552223316
2333415552223316
"""
CAP = """
2233415552223314
2333455555223144
2333455555221144
2333425552211144
3333425552111144
1111322551111122
2111222541111222
2211224441112222
3222144444322223
3321144444332233
3333144444433333
3334144444443333
3344114444444333
3444115554444433
2444115555444443
2444115555444444
"""
for name, palette in {
    'cyan_prism': '1a4160 255776 377594 569bb2 79bed0 a2dee1 d6f5f2',
    'violet_prism': '253759 35486c 4e6194 747fb2 999ed1 bfbde4 e1e0ff',
    'gold_prism': '4b4854 695958 997969 bb9977 d6b789 ebd4a5 fff1ca',
    'lumen': '357fa9 5596bc 7bbbd6 a0d5e4 c4f2f5 e0fcfb ffffff'
}.items():
    tile(name, MINERAL if name.endswith('_prism') else SIDE, palette)
    tile(name + '_cap', CAP, palette)
    block(name, name + '_cap')
    if name.endswith('_prism'):
        hue = name.split('_')[0]
        tilt = {'cyan': -1, 'violet': 0, 'gold': 1}[hue]
        block(hue + '_tip', elements=crown(tilt), source=name)

tile('icicle', MINERAL, '305387 4571a1 5f94ba 79afd3 99c9e1 c7eef7 effcff')


def frost(x, z, width, end):
    def piece(radius, bottom, top):
        return {'from': [x-radius, bottom, z-radius], 'to': [x+radius, top, z+radius],
                'faces': {face: {'texture': '#ice'} for face in
                          ('north', 'south', 'east', 'west', 'down', 'up')}}
    return [piece(width, 12, 16), piece(width*.54, 8+end/2, 12), piece(.85, end, 8+end/2)]


block('icicle', elements=frost(8, 8, 4, 0))
models = [frost(8, 8, 4, 0), frost(7, 8, 3, 1) + frost(12, 10, 2, 6),
          frost(8, 9, 5, 5), frost(8, 7, 3, 0) + frost(4, 12, 2, 3) + frost(12, 5, 2, 7)]
variants = []
for i, pieces in enumerate(models):
    key = 'ilum_icicle' + (f'_{i}' if i else '')
    texture = 'pinnacleofpower:block/ilum_icicle'
    write(ASSETS / f'models/block/{key}.json', {
        'parent': 'minecraft:block/block', 'textures': {'particle': texture, 'ice': texture},
        'elements': pieces})
    variants.extend({'model': 'pinnacleofpower:block/' + key, 'y': y} for y in (0, 90, 180, 270))
write(ASSETS / 'blockstates/ilum_icicle.json', {'variants': {'': variants}})
write(DATA / 'tags/blocks/ilum_masonry.json', {'values': blocks})
