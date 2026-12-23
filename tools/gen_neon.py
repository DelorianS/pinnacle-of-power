"""Coruscant shop marquees. Run directly to refresh just the sign assets."""
import json
from pathlib import Path
from random import Random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
import gen_metal_pbr as pbr

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
NS = 'pinnacleofpower:block/'
# Each business has a pictogram and two syllables of its vertical trade name.
TUBES = {'cyan': (8, 208, 255), 'pink': (255, 24, 112), 'orange': (255, 88, 6)}
GLYPHS = [
    [(16,17),(24,11),(44,11),(44,23),(23,23),(23,35),(39,42)],
    [(16,12),(26,12),(26,33),(39,20),(46,20),(46,36),(39,42),(22,42),(16,36)],
    [(16,17),(23,10),(45,10),(45,19),(25,37),(43,37),(47,32)],
    [(17,11),(17,21),(32,36),(46,21),(46,11),(32,24),(26,18)],
    [(17,40),(17,17),(26,10),(44,10),(44,21),(29,21),(29,33),(46,33)],
    [(17,12),(45,12),(45,21),(33,21),(33,40),(17,30),(17,24),(23,24)],
]


def marquee(key, variant):
    color = TUBES[key]
    rng = Random(key + str(variant))
    bg = Image.new('RGB', (64,64))
    for y in range(64):
        grain = rng.randrange(-3,4)
        for x in range(64):
            edge = min(x,63-x)
            base = [24,76,46,31,17,42,10][edge] if edge < 7 else 11 + (y%3==0)*3
            v = base + grain + rng.randrange(-2,3)
            bg.putpixel((x,y),(v,v+4,v+13))
    d = ImageDraw.Draw(bg)
    for x in [2,60]:
        for y in [4,56]:
            d.rectangle((x-1,y,x+1,y+2),fill=(10,13,22))
            d.line((x-1,y,x+1,y),fill=(107,116,137))
    tube = Image.new('L',(64,64))
    p = ImageDraw.Draw(tube)
    def line(*points, w=4):
        p.line(points,255,width=w,joint='curve')
    for x in [6,57]:
        line((x,1),(x,24),(x,27),w=2)
        line((x,32),(x,62),w=2)
    if variant:
        line(*GLYPHS[list(TUBES).index(key)*2 + variant-1],w=5)
        if variant == 1:
            line((37,28),(44,28),w=2)
        else:
            line((14,43),(22,43),w=2)
    elif key == 'cyan':  # winged orbital transit roundel
        p.ellipse((19,12,44,37),outline=255,width=4)
        line((12,33),(51,16),w=4)
        line((13,19),(20,19),w=3)
        line((43,31),(50,31),w=3)
    elif key == 'pink':  # cantina
        line((15,14),(48,14),(32,30),(15,14))
        line((32,30),(32,40))
        line((23,40),(41,40))
        line((34,20),(46,7),w=3)
        p.ellipse((18,8,22,12),fill=255)
    else:  # night kitchen
        line((15,25),(48,25),(42,36),(23,36),(15,25))
        line((24,41),(40,41),w=3)
        for x in (23,32,41):
            line((x,20),(x-2,15),(x+1,9),w=3)
    # Serial strip and tiny alien shop marks below the main tube.
    line((13,47),(50,47),w=1)
    for x in range(14,49,8):
        line((x,56),(x,51),(x+5,51),(x+5,54),(x+rng.randrange(2,6),57),w=2)
        if rng.randrange(2):
            line((x,54),(x+3,54),w=1)
    mask = np.asarray(tube,dtype=float)[...,None]/255
    glow = np.asarray(tube.filter(ImageFilter.GaussianBlur(3.2)),dtype=float)[...,None]/255
    core = np.asarray(tube.filter(ImageFilter.MinFilter(3)),dtype=float)[...,None]/255
    rgb = np.asarray(bg) + np.array(color) * (glow*.64 + mask*.88)
    rgb += (255-np.array(color)) * core * .64
    return Image.fromarray(np.clip(rgb,0,255).astype('uint8'))


def write(path, obj):
    (ROOT/path).write_text(json.dumps(obj,indent=2)+'\n')


def generate():
    # Stepped steel caps project over inset luminous glass on all street faces.
    parts = []
    def shell(lo,hi,inset,texture):
        faces = {f: {'texture':texture, 'uv':[0,0,16,16] if texture=='#glass' else [0,5,16,7]}
                 for f in ('north','east','south','west')}
        if lo==0 or hi==16:
            face='down' if lo==0 else 'up'
            faces[face]={'texture':'#frame','cullface':face}
            faces['up' if lo==0 else 'down']={'texture':'#frame'}
        parts.append({'from':[inset,lo,inset],'to':[16-inset,hi,16-inset],'faces':faces})
    shell(0,.75,0,'#frame')
    shell(.75,15.25,.5,'#glass')
    shell(15.25,16,0,'#frame')
    write('models/block/neon_case.json',{'parent':'minecraft:block/block','ambientocclusion':False,
          'textures':{'particle':'#glass','frame':NS+'dark_panel'},'elements':parts})
    for key in TUBES:
        name = key + '_sign'
        variants = []
        for i, suffix in enumerate(('', '_a', '_b')):
            item = name+suffix
            marquee(key,i).save(pbr.root/(item+'.png'))
            for channel,pixels in zip('sn',pbr.maps(item)):
                Image.fromarray(pixels).save(pbr.root/(item+'_'+channel+'.png'), optimize=True)
            write('models/block/'+item+'.json',{'parent':NS+'neon_case','textures':{'glass':NS+item}})
            variants.append({'model':NS+item})
        write('blockstates/'+name+'.json',{'variants':{'':variants}})


if __name__=='__main__':
    generate()
