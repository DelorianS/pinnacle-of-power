"""Interior-only Falcon fittings. Regenerate with Python, numpy and Pillow."""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower'
# RGB, LabPBR smoothness, F0 / conductor ID, emission
MATERIALS = {
    'ivory': (232, 230, 220, 158, 12, 255),
    'cushion': (236, 170, 37, 61, 9, 255),
    'rubber': (32, 33, 39, 55, 10, 255),
    'chrome': (132, 137, 148, 195, 230, 255),
    'tile': (29, 30, 37, 238, 18, 255),
    'bulkhead': (230, 229, 222, 144, 10, 255),
    'amber': (255, 184, 55, 154, 11, 225),
    'ice': (161, 240, 255, 174, 11, 215),
    'board': (44, 46, 54, 169, 13, 255),
    'seal': (57, 57, 65, 126, 10, 255),
}


def atlas():
    rng = np.random.default_rng(817)
    rgb = np.zeros((256, 256, 3), dtype='uint8')
    spec = np.zeros((256, 256, 4), dtype='uint8')
    normals = np.full_like(spec, [128, 128, 255, 255])
    y, x = np.indices((64, 64))
    edge = np.minimum.reduce([x, y, 63-x, 63-y])
    for i, (material, values) in enumerate(MATERIALS.items()):
        area = np.s_[(i//4)*64:(i//4+1)*64, (i%4)*64:(i%4+1)*64]
        shade = rng.normal(0, 1.2, x.shape)
        height = np.minimum(edge/3, 1.)
        if material == 'tile':
            shade += 4*np.cos((x-y)*.09) + 7*(edge == 1) - 16*(edge == 0)
            shade += 10*((x % 55 == 4) & (y % 55 == 4))
        if material == 'bulkhead':
            pad = np.minimum(y%32, 31-y%32)
            shade += 5*np.sin(pad*.21) - 42*(pad == 1) - 150*(pad == 0)
            height *= np.minimum(pad/5, 1)
        if material == 'cushion':
            fold = np.minimum.reduce([x%32,31-x%32,y%32,31-y%32])
            shade += 4*((x+y)%2) - 32*np.exp(-fold/3.) + 10*(fold == 2)
            height *= np.minimum(fold/5., 1)
        if material in ('seal', 'chrome'):
            shade += rng.normal(0, 3, (64, 1)) + 13*np.cos(x*.23)
        if material == 'board':
            r = np.hypot(x-31.5, y-31.5)
            sectors = np.arctan2(y-31.5, x-31.5)*6/np.pi
            shade += 137*((np.floor(sectors)+np.floor(r/8))%2)*(r < 28) + 72*(r < 6)
            shade -= 21*(r%8 < 1)
        shade -= (1-height)*10
        rgb[area] = np.clip(values[:3]+shade[:, :, None], 0, 255)
        dy, dx = np.gradient(height)
        normals[area] = np.stack([128-dx*190,128+dy*190,213+42*height,238+17*height], axis=2)
        spec[area] = (*values[3:5], 0, values[5])
    for suffix, pixels in [('', rgb), ('_n', normals), ('_s', spec)]:
        Image.fromarray(pixels).save(ROOT/f'textures/block/falcon_cabin{suffix}.png')


def box(m, x, y, z, w, h, d, cube=False):
    i = list(MATERIALS).index(m)
    u, v = (i%4)*4, (i//4)*4
    faces = {}
    for names, a, b in [('north south', w, h), ('east west', d, h), ('up down', w, d)]:
        for face in names.split():
            scale = 3.98/max(16, a, b)
            f = dict(texture='#atlas', uv=[round(n, 4) for n in
                     [u+2-a*scale/2, v+2-b*scale/2, u+2+a*scale/2, v+2+b*scale/2]])
            if cube:
                f['cullface'] = face
            if m in ('amber','ice'):
                f['forge_data'] = {'block_light': 15}
            faces[face] = f
    return {'from': [x,y,z], 'to': [x+w,y+h,z+d], 'faces': faces}


def save(name, parts, directional=True):
    name = 'falcon_'+name
    def write(path, data):
        (ROOT/path).write_text(json.dumps(data, separators=(',', ':'))+'\n')
    write(f'models/block/{name}.json', dict(parent='minecraft:block/block',
          textures={'atlas':'pinnacleofpower:block/falcon_cabin','particle':'#atlas'}, elements=parts))
    model = 'pinnacleofpower:block/'+name
    variants = {'facing='+f: dict(model=model, y=i*90) for i, f in enumerate(('north','east','south','west'))}
    write(f'blockstates/{name}.json', dict(variants=variants if directional else {'': dict(model=model)}))


def arch(upper):
    # The curve spans three blocks. Each corner fills the outside of a 23-pixel radius.
    parts = []
    for y, depth in [(0,14),(2,10),(4,8),(6,6),(8,5),(10,3),(12,2),(14,1)]:
        row = 14-y if upper else y
        parts += [box('ivory', 0,row,16-depth,16,2,.5),
                  box('rubber', -.6,row,16.5-depth,17.2,2,min(depth-.5,1.5))]
        if depth>2:
            parts.append(box('ivory',-.5,row,18-depth,17,2,depth-2))
    return parts


def bench():
    return [box('rubber', 0,0,1,16,1,15), box('ivory',0,1,0,16,3,16),
            box("rubber",0,4,1,16,1,11), box("ivory",0,4,12,16,15,4), box('rubber',0,19,11,16,1,5),
            box('cushion',.1,5,.25,15.8,3,11), box('cushion',.1,8,9.5,15.8,10.5,3),
            box('cushion',.1,8,8,15.8,3,2), box('chrome',0,4,0,16,.5,1)]


def table():
    parts = [box('seal',2,0,2,12,1,12),box('chrome',5,1,5,6,1,6),
             box('seal',6,2,6,4,10,4), box('chrome',3,10,3,10,1,10)]
    for z, d, w in [(-5,2,14),(-3,4,22),(1,14,26),(15,4,22),(19,2,14)]:
        parts += [box('rubber',8-w/2,11,z,w,2,d),box('chrome',8-w/2,13,z,w,1,d)]
    parts.append(box('board',0,14,0,16,.5,16))
    for x in (-3,17):
        for z in range(3,15,3):
            parts.append(box('amber' if x<0 else 'ice',x,14,z,2,.5,1))
    for x,z,m in [(4,5,'ice'),(9,3,'ice'),(7,11,'amber'),(11,8,'amber')]:
        parts += [box('seal',x-1,14.5,z-1,3,1,3), box(m,x,15.5,z,1,2,1),box(m,x-.5,17.5,z-.5,2,1,2)]
    return parts


if __name__ == '__main__':
    atlas()
    save('sill', arch(False))
    save('cove', arch(True))
    save('banquette', bench())
    save('game_table', table(), False)
    for name in ('tile','bulkhead'):
        save(name, [box(name,0,0,0,16,16,16,True)], False)
