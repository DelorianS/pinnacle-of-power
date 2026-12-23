"""Hand-pixelled 16px sheets for the blaster generators. Run this file to rebuild all eight items."""
from PIL import Image

# Dark outline, occlusion, body, lit face and chipped edge. Keep adjacent pixels in
# clusters so the silhouette and the finish still read at hotbar scale.
RAMPS = {
    'coal':   '121019 1e1c27 2c2d39 414450 626571',
    'iron':   '1c1b27 30303d 444959 606879 9199a1',
    'steel':  '292738 464656 646d7d 8a96a0 c1ced0',
    'silver': '474359 73788c a5b2bc cfdad9 ffffee',
    'frost':  '29415e 496385 7298b1 a4c6d1 edffff',
    'blue':   '172045 253675 3357a5 508ae0 98d5ff',
    'teal':   '132434 203946 31535b 4c777a 8db4ac',
    'bronze': '3c2427 694134 9e6649 cd9162 ffd197',
    'gold':   '643621 9e551e d99029 ffc654 fff3ae',
    'wood':   '351c21 5b2c21 8e4827 bc7240 e29858',
    'rose':   '301824 50202a 82352c ab5136 d77c51',
    'rubber': '130f18 221b23 332b30 483d40 63545a',
    'black':  '0c0b13 15131d 22212b 343540 4a4e5c',
    'red':    '561328 9e1a25 e63624 ff7943 ffe9a4',
    'green':  '063933 097957 19c86d 61f997 e1ffca',
    'ice':    '102948 116195 269eee 61e6ff e3ffff',
    'amber':  '771f19 be4515 f88613 ffce44 fffaba',
}
# The top three rows hold details. The bottom row has two longer 8x4 islands
# for the receiver and barrel to avoid stretching a tiny bolt over an entire rail.
SHEETS = {
    'e11_blaster':    ('coal iron steel black silver amber black red iron', 1, 2),
    'dl44_blaster':   ('coal iron steel wood wood gold black red ice steel', 0, 1),
    'westar34_blaster': ('silver steel blue rubber coal frost silver ice', 0, 1),
    'kestrel':        ('coal iron steel bronze black silver black red rubber red iron', 0, 3),
    'aurora':         ('teal steel iron frost coal silver black green black green teal', 0, 3),
    'dlt19x_sniper':  ('coal iron steel rubber iron ice black red bronze', 0, 1),
    'last_word':      ('coal gold bronze silver rose black gold amber rubber gold', 0, 1),
}
METAL = ('3433','2232','1222','0111')
DETAIL = ('3343','2223','2122','1110')
PATTERNS = {
    'wood': ('2312','1321','1221','0210'),
    'rose': ('2312','1321','1221','0210'),
    'rubber': ('2322','1110','2221','1000'),
    'black': ('2332','1001','1001','0110'),
}
LENS = ('0110','1431','1221','0110')
GLOW = ('1221','2443','2342','1221')
PLATE = ('33344332','22233221','12222121','01121110')
RAIL = ('34333323','23222212','22211212','11110001')


def finish(name, parts, folder):
    palette, primary, secondary = SHEETS[name]
    materials = palette.split()
    diffuse = Image.new('RGB', (16, 16), '#191822')
    spec = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    normal = Image.new('RGBA', (16, 16), (128, 128, 255, 255))

    def paint(u, v, index, rows):
        material = materials[index]
        ramp = [tuple(bytes.fromhex(c)) for c in RAMPS[material].split()]
        organic = material in ('wood', 'rose', 'rubber', 'black')
        glass = rows in (LENS, GLOW)
        for y, row in enumerate(rows):
            for x, value in enumerate(row):
                tone = int(value)
                pos = (u+x, v+y)
                diffuse.putpixel(pos, ramp[tone])
                rough = 48 if organic else 194 if glass else 124
                spec.putpixel(pos, (rough+tone*12, 10 if organic or glass else 230, 0,
                                    64+tone*46 if rows == GLOW else 255))
                normal.putpixel(pos, (128, (138, 128, 128, 118)[y], min(255, 201+tone*20), 255))

    for i, material in enumerate(materials):
        rows = PATTERNS.get(material, METAL if i%2 == 0 else DETAIL)
        if i == 7:
            rows = GLOW
        elif material in ('ice', 'amber', 'red', 'green'):
            rows = LENS
        elif material == 'gold' and i in (5, 6):
            rows = ('1331','3423','3212','1221')
        paint(i%4*4, i//4*4, i, rows)
    paint(0, 12, primary, PLATE)
    paint(8, 12, secondary, RAIL)

    for part in parts:
        w, h, depth = [b-a for a, b in zip(part['from'], part['to'])]
        for side, face in part['faces'].items():
            u, v = (int(c) for c in face['uv'][:2])
            index = u//4 + v//4*4
            assert index < len(materials)
            top = side in ('up', 'down')
            end = side in ('north', 'south')
            width, height = (w, h) if end else (depth, w if top else h)
            wide = width >= 5 and index in (primary, secondary)
            if wide:
                u, v = (0 if index == primary else 8), 12
            # Small parts sample a few pixels of the same material. Preserve full
            # lens/diode patterns on the face of the scope and on the muzzle.
            if end and materials[index] in ('ice','amber','red','green'):
                width = height = 4
            cols = min(8 if wide else 4, max(1, round(width*1.45)))
            rows = min(4, max(1, round(height*1.45)))
            x = u + ((8 if wide else 4)-cols)//2
            y = v + (4-rows)//2
            if side == 'down' and rows < 4:
                y += 1
            # Every generated cuboid initially shares a single face dictionary.
            part['faces'][side] = dict(face, uv=[x+.1, y+.1, x+cols-.1, y+rows-.1])
            if top:
                part['faces'][side]['rotation'] = 90
    folder.mkdir(parents=True, exist_ok=True)
    for suffix, image in (('', diffuse), ('_n', normal), ('_s', spec)):
        image.save(folder / (name+suffix+'.png'))
    if name == 'westar34_blaster':
        diffuse.save(folder / 'dual_westar34.png')


if __name__ == '__main__':
    import gen_arsenal, gen_dlt19x, gen_last_word, gen_westar34
    gen_arsenal.model('aurora', True)
    gen_arsenal.model('kestrel', False)
    gen_arsenal.build_e11()
    gen_arsenal.build_dl44()
    gen_dlt19x.build_dlt19x_model()
    gen_last_word.build()
    gen_westar34.save_models()
