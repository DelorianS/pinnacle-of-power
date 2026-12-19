# Original city materials and a projection of the night hemisphere. Requires Pillow and NumPy.
from pathlib import Path
from random import Random
import json
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

root = Path(__file__).resolve().parents[1] / 'src/main/resources'
assets = root / 'assets/pinnacleofpower'
data = root / 'data/pinnacleofpower'
rng = Random(2401)
noise = np.random.default_rng(2401)
blocks = []


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + '\n', encoding='utf-8')


def block(name, image):
    blocks.append('pinnacleofpower:' + name)
    path = assets / 'textures/block' / (name + '.png')
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)
    model = 'pinnacleofpower:block/' + name
    write(assets / 'blockstates' / (name+'.json'), {'variants': {'': {'model': model}}})
    write(assets / 'models/block' / (name+'.json'), {'parent': 'minecraft:block/cube_all', 'textures': {'all': model}})
    write(assets / 'models/item' / (name+'.json'), {'parent': model})
    write(data / 'loot_tables/blocks' / (name+'.json'), {'type': 'minecraft:block', 'pools': [
        {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': blocks[-1]}],
         'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


def shade(col, n):
    return tuple(max(0, min(255, c+n)) for c in col)


for key, base in [('titanium',(169,173,176)), ('gold',(181,137,80)), ('dark',(57,64,76))]:
    panel = Image.new('RGB', (16,16))
    for y in range(16):
        v = rng.randrange(-4,5)
        for x in range(16):
            d = -24 if max(x,y)==15 else 12 if min(x,y)==0 else v
            panel.putpixel((x,y),shade(base,d+rng.randrange(-4,5)))
    pen = ImageDraw.Draw(panel)
    pen.line((3,12,9,12),fill=shade(base,-13))
    pen.line((3,13,9,13),fill=shade(base,8))
    for x in (2,12):
        for y in (2,12):
            pen.point((x,y),fill=shade(base,-35))
    block(key+'_panel',panel)

for key, light in [('amber',(255,188,88)), ('ice',(133,214,251)), ('night',(42,61,84))]:
    image = Image.new('RGB',(16,16),(27,32,44))
    pen = ImageDraw.Draw(image)
    for x in (0,8):
        pen.rectangle((x+1,2,x+7,12),fill=shade(light,-14))
        pen.rectangle((x+1,3,x+7,5),fill=shade(light,19))
        pen.line((x+1,9,x+7,9),fill=shade(light,-36))
        pen.line((x+6,3,x+6,11),fill=shade(light,-26))
    pen.line((0,14,15,14),fill=(85,92,101))
    block(key+'_windows',image)

for key, light in [('pink',(255,53,132)), ('cyan',(41,206,253)), ('orange',(255,91,24))]:
    image = Image.new('RGB',(16,16),(18,20,37))
    pen = ImageDraw.Draw(image)
    pen.rectangle((1,0,14,15),fill=tuple(c//4 for c in light))
    pen.line((1,0,1,15),fill=light)
    pen.line((14,0,14,15),fill=light)
    pen.line((4,4,7,2,11,2,11,6,5,6,5,10,9,13),fill=light,width=2)
    pen.line((8,9,11,12),fill=shade(light,57),width=2)
    block(key+'_sign',image)
write(root/'data/minecraft/tags/blocks/mineable/pickaxe.json', {'replace':False,'values':blocks})

# The fixed platform is infrastructure. It has no item or loot.
image = Image.new('RGB',(16,16),(17,39,54))
pen = ImageDraw.Draw(image)
pen.rectangle((0,0,15,15),outline=(32,186,206))
pen.ellipse((2,2,13,13),outline=(109,238,255))
for y in (5,8):
    pen.line((5,y+2,7,y,8,y,10,y+2), fill=(196,254,255))
image.save(assets/'textures/block/transit_pad.png')
write(assets/'blockstates/transit_pad.json', {'variants': {'': {'model': 'pinnacleofpower:block/transit_pad'}}})
write(assets/'models/block/transit_pad.json', {'parent': 'minecraft:block/cube_all',
      'textures': {'all': 'pinnacleofpower:block/transit_pad'}})

# Irregular belts of urban development with radial transit lines, ring roads and luminous hubs.
n = 2048
network = Image.new('L',(n,n))
roads = ImageDraw.Draw(network)
centers = [(rng.randrange(n),rng.randrange(n)) for _ in range(175)]
for x,y in centers:
    radius = int(15+115*rng.random()**3)
    for i in range(3):
        r = int(radius*(.33+.31*i))
        roads.ellipse((x-r,y-r,x+r,y+r),outline=140-25*i,width=2)
    for i in range(8):
        a = i*math.pi/4 + x
        roads.line((x,y,x+radius*math.sin(a),y+radius*math.cos(a)),fill=93,width=1)
    for neighbor in sorted(centers, key=lambda c: math.dist(c,(x,y)))[1:4]:
        roads.line(((x,y),neighbor),fill=rng.randrange(40,105),width=2)
    roads.ellipse((x-5,y-5,x+5,y+5),fill=250)
roads = np.asarray(network,dtype='f') / 255
halo = np.asarray(network.filter(ImageFilter.GaussianBlur(9)),dtype='f') / 255


def field(side):
    return np.asarray(Image.fromarray(noise.random((side,side)).astype('f')).resize((n,n),Image.Resampling.BICUBIC))


density = .45*field(9)+.24*field(36)+.18*field(76)+.13*field(270)
lights = np.maximum(0,density-.49)*5 * noise.random((n,n))**5 + roads*.84+halo*2
size = 1024
y,x = np.mgrid[-1:1:complex(size),-1:1:complex(size)]
x,y = x*1.055, y*1.055
r = np.hypot(x,y)
z = np.sqrt(np.maximum(0,1-r*r))
j = np.clip(((np.arcsin(y.clip(-1,1))/np.pi+.5)*n).astype(int),0,n-1)
i = np.clip(((np.arctan2(x,z)/np.pi+.5)*n).astype(int),0,n-1)
energy = lights[j,i]
sun = (.64*x-.56*y-.31*z).clip(0,1)
planet = (7+18*density[j,i])[...,None]*[.66,.83,1.34]
planet += energy[...,None]*[315,148,43] + np.maximum(0,energy-.59)[...,None]*[240,285,250]
planet += (sun**1.8*(.36+.64*density[j,i]))[...,None]*[160,182,218]
planet += ((1-z)**4*(.33+sun))[...,None]*[65,140,255]
planet[r>1] = [52,136,238]
alpha = np.exp(-np.maximum(0,r-1)*113)*255
orb = Image.fromarray(np.dstack([planet,alpha]).clip(0,255).astype('uint8'))
path = assets/'textures/environment/coruscant.png'
path.parent.mkdir(parents=True, exist_ok=True)
orb.save(path)
