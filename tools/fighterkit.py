"""Shared material and geometry conventions for the six native starfighters."""
import json
import math
import random
from pathlib import Path
from PIL import Image, ImageDraw, ImageColor

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
(WHITE, SILVER, GOLD, YELLOW, RED, WINE, GUN, INK, GLASS, VENT, SEAT, CONSOLE, SCREEN,
 ICE, AMBER, JET, RUST, BRONZE, SAND, BLUE, CYAN, PINK, GREEN, RUBBER, CHROME, CHARCOAL,
 COPPER, NAVY, BLACK, STRIPE, PLUM, LIME) = range(32)
PALETTE = ('e5e3d7 b1bdc9 da8c12 ffd327 c53133 932737 4e5c6c 172333 183347 293442 '
           '51352b 1c2835 062634 adfcff ffad35 218bfa 884632 754339 c3aa7b 225ac3 '
           '54bcea ff4177 44ffc0 20252b c6d9e9 383c45 b26436 16284b 0c111b ebb632 462f39 b9ff63').split()
TINT = {GLASS:1, CYAN:1, CONSOLE:2, SCREEN:2, ICE:2, AMBER:2, GREEN:2, LIME:2, PINK:3, JET:3}
parts = []


def point(x, y, z):
    # One model unit per block. StarshipRenderer removes the shared item origin.
    return [round(x + 8, 5), round(y + 6, 5), round(z + 8, 5)]


def box(tile, x, y, z, w, h, l, angle=0, axis='x', group=None):
    assert min(w, h, l) > 0 and abs(angle) in (0, 22.5, 45) and axis in 'xyz'
    u, v = tile % 4 * 4, tile // 4 % 4 * 4
    face = dict(texture='#metal' if tile < 16 else '#trim', uv=[u+.05, v+.05, u+3.95, v+3.95])
    tint = TINT.get(tile) if group is None else group
    if tint is not None:
        face['tintindex'] = tint
    part = {'from':point(x-w/2, y-h/2, z-l/2), 'to':point(x+w/2, y+h/2, z+l/2),
            'faces':dict.fromkeys('up down north south east west'.split(), face)}
    if angle:
        part['rotation'] = dict(origin=point(x,y,z), axis=axis, angle=angle)
    parts.append(part)


def save(name):
    # Frame the actual silhouette in the hotbar, including off-centre tail spikes.
    from modelkit.render_model import rot_matrix
    from itertools import product
    import numpy as np
    corners = []
    for part in parts:
        pts = np.array(list(product(*zip(part['from'], part['to']))))
        if 'rotation' in part:
            r = part['rotation']
            pts = (pts-r['origin']) @ rot_matrix(r['axis'],r['angle']).T + r['origin']
        corners.extend(pts-8)
    view = rot_matrix("x", 29) @ rot_matrix("y", -40)
    projected = np.einsum("ij,kj->ik", np.asarray(corners), view)
    low, high = projected.min(axis=0), projected.max(axis=0)
    scale = round(15 / float(max((high-low)[:2])), 4)
    offset = [round(float(a), 3) for a in -scale*(low+high)/2]
    model = dict(textures=dict(metal='pinnacleofpower:item/fighter_metal', trim='pinnacleofpower:item/fighter_trim',
                               particle='#metal'),
                 display={'gui':dict(rotation=[29,-40,0], translation=offset, scale=[scale]*3),
                          'ground':dict(translation=[0,3,0],scale=[.58]*3),
                          'fixed':dict(rotation=[0,180,0],scale=[.8]*3),
                          **{f'{view}person_{hand}hand':dict(rotation=[10,180,0],translation=[0,3,0],scale=[.5]*3)
                             for view in ('first','third') for hand in ('left','right')}})
    header = json.dumps(model, indent=2)[:-1].rstrip()
    body = ',\n    '.join(json.dumps(part, separators=(',',':')) for part in parts)
    (ROOT / 'models/item' / (name+'.json')).write_text(header + ',\n  "elements": [\n    ' + body + '\n  ]\n}\n')
    parts.clear()


def atlas(name, start):
    rng = random.Random(170 + start)
    diffuse = Image.new('RGB', (256,256))
    normal = Image.new('RGBA', diffuse.size)
    spec = Image.new('RGBA', diffuse.size)
    for i in range(start, start+16):
        base = ImageColor.getrgb('#'+PALETTE[i])
        tile = Image.new('RGB', (64,64), base)
        draw = ImageDraw.Draw(tile)
        def shade(factor):
            return tuple(max(0,min(255,round(c*factor))) for c in base)
        glass = i in (CYAN, GLASS)
        lit = TINT.get(i) in (2,3)
        metal = not (glass or lit or i in (SEAT, RUBBER))
        if glass or i == CHROME:
            for y in range(64):
                shine = 1.4 - .014*y if glass else 1.05-.005*y+.19*math.cos(y*.14)
                draw.line((0,y,63,y), shade(shine))
            for x,w in ((-25,5),(-16,2),(16,8),(28,1)):
                draw.line((x,63,x+34,0),tuple(min(255,c+26) for c in base), w)
            draw.rectangle((0,0,63,63), outline=shade(.68))
        elif i in (VENT,SEAT,RUBBER):
            for y in range(2,62,6 if i != SEAT else 10):
                draw.rectangle((3,y,60,y+4),fill=shade(.38 if i == VENT else .72))
                draw.line((4,y+4,59,y+4), shade(1.6))
        elif i == STRIPE:
            for x in range(-64,65,32):
                draw.line((x,63,x+64,0),'#282c39',11)
        elif i == CONSOLE:
            for y in range(4,59,10):
                for x in range(3,60,10):
                    draw.rectangle((x,y,x+7,y+5),fill='#070f1d')
                    draw.rectangle((x+1,y+1,x+6,y+3),fill=rng.choice(['#41e6f2','#486882','#922f24','#fea437','#d6dce8']))
        elif i == SCREEN:
            for j in range(0,64,8):
                draw.line((0,j,63,j),'#0c475b')
                draw.line((j,0,j,63),'#0c475b')
            for j in (10,17,23):
                draw.ellipse((31-j,31-j,31+j,31+j),outline='#2999a1')
            draw.line((8,48,31,31,27,20,53,9),'#75fff6',2)
            for x,y in ((8,48),(31,31),(53,9)):
                draw.rectangle((x-2,y-2,x+2,y+2),fill='#ffbd58')
            for j in range(4):
                draw.line((3,4+j*3,rng.randint(8,22),4+j*3),'#d8fafb')
        elif lit:
            for j in range(31):
                glow = tuple(round(c+(255-c)*j/34) for c in base)
                draw.rectangle((j,j,63-j,63-j), outline=glow)
        else:
            draw.rectangle((0,0,63,63), outline=shade(.66))
            draw.line((1,62,1,1,62,1), shade(1.16))
            draw.line((1,45,16,45,23,38,62,38), shade(.82))
            draw.line((16,46,23,39,62,39), shade(1.08))
            draw.line((40,1,40,13,49,22,62,22), shade(.86))
            for x in (4,59):
                for y in (4,59):
                    draw.rectangle((x,y,x+1,y+1),fill=shade(.55))
                    draw.point((x,y+2),shade(1.24))
            for _ in range(15):
                x = rng.randrange(2,61)
                y = rng.choice((1,62,rng.randrange(2,62)))
                draw.line((x,y,x+rng.randint(1,3),y),shade(rng.uniform(.72,1.18)))
        ox,oy = i%4*64,i//4%4*64
        for y in range(64):
            grain = rng.gauss(0,1.9)
            for x in range(64):
                p = (ox+x, oy+y)
                noise = 0 if lit else grain+rng.gauss(0,2.5)
                diffuse.putpixel(p,tuple(max(0,min(255,round(c+noise))) for c in tile.getpixel((x,y))))
                def bevel(n):
                    return 98 if n == 0 else 156 if n == 63 else 128
                normal.putpixel(p, (bevel(x),bevel(y),222 if x in (0,63) or y in (0,63) else 255,255))
                spec.putpixel(p, (237 if glass or i==CHROME else 156 if metal else 72,
                                  234 if i==COPPER else 230 if metal else 10,0,205 if lit else 255))
    for suffix, image in (('',diffuse),('_s',spec),('_n',normal)):
        image.save(ROOT / 'textures/item' / f'fighter_{name}{suffix}.png')


if __name__ == '__main__':
    atlas('metal',0)
    atlas('trim',16)
