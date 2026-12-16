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


def block(name, top=None, elements=None):
    key = 'ilum_' + name
    model = 'pinnacleofpower:block/' + key
    blocks.append('pinnacleofpower:' + key)
    state = {'variants': {'': {'model': model}}}
    geom = {'parent': 'minecraft:block/cube_all', 'textures': {'all': model}}
    if top:
        geom = {'parent': 'minecraft:block/cube_column',
                'textures': {'side': model, 'end': 'pinnacleofpower:block/ilum_' + top}}
    if elements:
        geom = {'parent': 'minecraft:block/block', 'textures': {'particle': model, 'ice': model},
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
2222111133322244
2321111333223543
2331113332235432
1233432232354322
1223342223543221
1122322234432211
1122223443321111
2222234533221112
2222354322221122
2123543223321222
1235432112333321
2354321111233341
3543221111332333
5432221113322224
4322111233222245
3221111233222455
""", '4d7f9f 578cad 639bba 71abc5 88bed2 a3d4e2')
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
    'cyan_prism': '073562 105180 117da6 26b2cf 4cdfea 93fffa e8fff6',
    'violet_prism': '231554 492780 6c44b8 9863dc c693f3 e7bfff fff6ff',
    'gold_prism': '6f2e15 973d1b d06826 f19b31 ffca4b ffe985 fffff2',
    'lumen': '357fa9 5596bc 7bbbd6 a0d5e4 c4f2f5 e0fcfb ffffff'
}.items():
    tile(name, SIDE, palette)
    tile(name + '_cap', CAP, palette)
    block(name, name + '_cap')

tile('icicle', SIDE, '305387 4571a1 5f94ba 79afd3 99c9e1 c7eef7 effcff')
block('icicle', elements=[
    {'from': [8 - r, bottom, 8 - r], 'to': [8 + r, top, 8 + r],
     'faces': {face: {'texture': '#ice'} for face in
               ('north', 'south', 'east', 'west', 'down', 'up') if face != 'up' or top == 16}}
    for r, bottom, top in [(6, 13, 16), (4, 10, 13), (3, 6, 10), (2, 3, 6), (1, 0, 3)]
])
write(DATA / 'tags/blocks/ilum_masonry.json', {'values': blocks})
