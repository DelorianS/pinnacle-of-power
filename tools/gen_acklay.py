"""Build the Acklay's jointed GeckoLib rig, cuticle atlas, LabPBR maps and inventory sprite.
Run with Python 3, numpy and Pillow. All distances here and in AcklayModel are sixteenths.
"""
from pathlib import Path
import json
import math
import random

import numpy as np
from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"
rng = random.Random(933)
bones = []
islands = {}
palette = dict(shell="527455", ridge="7f9957", seam="283d31", edge="b7bd70", horn="ddd29c",
               claw="4b4335", leg="788456", joint="46533e", belly="c19459", chest="e2bf7d",
               gum="853b36", mouth="391d23", eye="ffb621", black="221b1c", fang="fff1c9")
N = 256
img = Image.new("RGB", (N, N), "#313b32")
spec = Image.new("RGBA", img.size, (85, 10, 0, 255))
light = Image.new("L", img.size, 128)
shine = Image.new("RGBA", img.size)
u = v = row = 0


def uv(material, w, h):
    """Deduplicate UV islands by face size, so matching plates share growth rings."""
    global u, v, row
    w, h = max(1, round(w)), max(1, round(h))
    key = material, w, h
    if key in islands:
        return islands[key]
    if u + w > N:
        u, v, row = 0, v + row, 0
    assert v + h <= N, key
    base = bytes.fromhex(palette[material])
    for y in range(h):
        for x in range(w):
            border = min(x, w-1-x, y, h-1-y)
            d = rng.uniform(-7, 7)
            if material in ('shell', 'ridge', 'leg', 'joint', 'edge'):
                # Offset rows of scales and calcified rim.
                scale = (x+2*(y//4)) % 5
                d += -14 if y % 4 == (1 if scale in (1, 2, 3) else 0) else 3
                if rng.random() < .09:
                    d += rng.choice((-19, 19))
            if material in ('horn', 'claw', 'chest', 'belly'):
                d += 7*math.sin(x*2) + 14*(.5-y/h)
            if min(w, h) > 2:
                d += (22 if y == 0 or x == 0 else -22) if not border else 6
            pos = (u+x, v+y)
            img.putpixel(pos, tuple(int(c+d) for c in base))
            light.putpixel(pos, int(128+d*.64))
            spec.putpixel(pos, (int((158 if material in ('shell','ridge','claw','eye') else 87)+d*.42), 12, 0, 255))
            if material == "eye":
                shine.putpixel(pos, (*base, 255))
    ref = {"uv":[u, v], "uv_size":[w, h]}
    islands[key] = ref
    u, row = u+w, max(row, h)
    return ref


def bone(name, parent, pivot, rx=0, ry=0):
    b = dict(name=name, pivot=pivot, cubes=[])
    if parent:
        b["parent"] = parent
    if rx or ry:
        b["rotation"] = [round(-math.degrees(a), 4) for a in (rx, ry, 0)]
    bones.append(b)
    return b


def box(b, m, x, y, z, w, h, d, tilt=0):
    tex = {k: uv(m, *size) for k, size in (("north",(w,h)), ("south",(w,h)), ("east",(d,h)),
                                            ("west",(d,h)), ("up",(w,d)), ("down",(w,d)))}
    cube = dict(origin=[round(t-s/2, 3) for t, s in zip((x,y,z), (w,h,d))], size=[w,h,d], uv=tex)
    if tilt:
        cube.update(rotation=[tilt,0,0], pivot=[x,y,z])
    b["cubes"].append(cube)


root = bone("root", None, [0,0,0])
body = bone("thorax", "root", [0,32,0])
# The low abdomen is overlapped by three dorsal shields. Separate ventral scutes catch the light.
box(body,"joint",0,32,0,22,15,34)
for i,(z,y,w) in enumerate(((-14,35,25),(-4,34,26),(6,33,24),(15,32,20),(23,31,14))):
    box(body,"shell",0,y,z,w,13,11,-9)
    box(body,"ridge",0,y+5,z,w-4,5,10,-13)
    box(body,"edge",0,y+6,z-4,w-5,2,2)
    box(body,"belly",0,y-7,z,w-6,6,10,-8)
    for s in (-1,1):
        box(body,"seam",s*(w/2-1),y+2,z,3,4,9,-9)
        box(body,"ridge",s*(w/2-1),y+4,z+3,3,4,9,24)
        box(body,"horn",s*(w/2-1),y+6,z+7,2,2,5,25)
    box(body,"ridge",0,y+9,z,5,5,6,23)
    box(body,"edge",0,y+12,z+2,3,4,3,27)
for j in range(8):
    box(body,"chest",0,23-j*.38,-16+j*5,12-j*.5,3,4,-6)
neck = bone("neck","thorax",[0,35,-15])
box(neck,"leg",0,42,-19,13,20,13,-21)
box(neck,"chest",0,42,-25,9,18,4,-21)
for i in range(4):
    box(neck,"belly",0,36+i*4,-25-i*1.55,10,1.6,3,-21)
for s in (-1,1):
    box(neck,"ridge",s*6,44,-18,3,17,7,-21)
    box(neck,"horn",s*7,46,-16,2,3,10,35)
head = bone("skull","neck",[0,51,-22])
box(head,"shell",0,54,-24,16,12,16)
box(head,"leg",0,53,-32,15,7,8)
box(head,"shell",0,53,-36,10,5,6,-15)
box(head,"ridge",0,54,-38,5,5,5,-18)
box(head,"seam",0,58,-35,6,5,4)
box(head,"eye",0,58,-37,3,2.2,1.2)
box(head,"black",0,58,-37.7,1,2,1)
box(head,"ridge",0,56,-33,11,4,9,-12)
box(head,"gum",0,49,-33,14,2,10)
box(head,"mouth",0,47,-29,12,7,4)
# A swept, broad leaf crest with dark rim and golden midrib.
for i,(z,y,w) in enumerate(((-23,60,16),(-16,64,21),(-9,67,24),(-2,69,22),(4,70,16))):
    box(head,"seam",0,y,z,w+1,4,9,21-i*4)
    box(head,"ridge",0,y+1.5,z,w,4,9,21-i*4)
    box(head,"edge",0,y+3.4,z,4,1.8,9,21-i*4)
jaw = bone("jaw","skull",[0,46,-27])
box(jaw,"belly",0,43,-31,12,4,13,-9)
box(jaw,"gum",0,45,-32,12,1.5,11,-9)
for s in (-1,1):
    box(head,"seam",s*6.7,54,-32,3,5,6,-22)
    box(head,"eye",s*7.2,54,-33,2.5,2.5,4,-22)
    box(head,"black",s*8.35,54,-33,1,2.6,1,-22)
    box(head,"ridge",s*7,57,-30,4,3,10,16)
    box(head,"horn",s*8,50,-23,3,3,12,-26)
    box(head,"seam",s*5.8,54,-36,5,5,4)
    box(head,"eye",s*5.8,54,-38,4,2.5,1.4)
    box(head,"black",s*5.6,54,-38.8,1,2.5,1)
    box(head,"ridge",s*6.5,56.3,-36,6,2.3,6,-22)
    head["cubes"][-1]["rotation"][2] = -s*18
    box(head,"black",s*1.45,53,-40.4,1,1,1)
    box(head,"fang",s*6,47,-37.9,2,5.5,2,-9)
    box(head,"fang",s*5.8,44,-37.8,1,2.3,1,10)
    for i in range(4):
        box(head,"fang",s*5.6,47.3,-36.7+2.3*i,1.4,3.5 if i == 0 else 2.4,1.45,8)
        box(jaw,"horn",s*4.9,45.6,-35.6+2.3*i,1.3,2,1.35,-4)
    for x in (1.3,3.6):
        box(head,"fang",s*x,47.7,-37,1.5,3.2 if x<2 else 2,1.6)
        box(jaw,"fang",s*x,45,-37,1.5,2 if x<2 else 3.1,1.6)
# Each leg starts along local +Z. The two joint angles below give the same rest pose as runtime IK.
for side, sign in (("l",-1),("r",1)):
    for i, (z, out, stride) in enumerate(((-14,29,-32),(0,44,2),(14,32,31))):
        tag = side+str(i)
        x, y = sign*10, 32
        length = math.hypot(out,stride)
        b = math.acos((length**2+y**2-28**2-46**2)/(2*28*46))
        a = math.atan2(y,length)-math.atan2(46*math.sin(b),28+46*math.cos(b))
        hip = bone("coxa_"+tag,"root",[x,y,z],ry=math.atan2(sign*out,stride))
        upper = bone("femur_"+tag,hip["name"],[x,y,z],rx=a)
        shin = bone("scythe_"+tag,upper["name"],[x,y,z+28],rx=b)
        box(upper,"joint",x,y,z,10,10,9)
        box(upper,"leg",x,y,z+12,7,7,24)
        box(upper,"belly",x,y-3,z+12,5,3,20)
        box(upper,"ridge",x,y+2,z+18,8,5,16,6)
        box(upper,"edge",x,y+4,z+20,3,2,12,6)
        box(upper,"seam",x,y,z+27,8,9,7)
        box(upper,"shell",x,y+2,z+28,9,8,7)
        box(upper,"horn",x,y+5,z+31,4,4,10,30)
        box(upper,"edge",x,y+8,z+35,2,2,5,32)
        z += 28
        w = 9 if i == 0 else 6
        box(shin,"leg",x,y,z+10,w,8,22)
        box(shin,"shell",x,y+3,z+10,w+1,6,18,-5)
        box(shin,"ridge",x,y+6,z+9,3,2,15,-6)
        box(shin,"joint",x,y,z+23,w-1,6,9)
        box(shin,"claw",x,y+.5,z+30,w-1,7,12,-4)
        box(shin,"horn",x,y-2,z+31,w-2,3,13,2)
        box(shin,"claw",x,y,z+39,w-3,4,9,-6)
        box(shin,"horn",x,y-.5,z+44,2,2,4,-9)
        box(shin,"edge",x,y+3,z+29,2,2,14,-5)
        box(shin,"seam",x,y+1.5,z+39,2,2,8,-7)
        for j in range(3 if i == 0 else 2):
            box(shin,"edge",x,y-5,z+9+j*6,3,3,7,-36)
        if i == 0:
            box(shin,"ridge",x,y-5,z+21,4,6,12,-31)
            box(shin,"horn",x,y-9,z+28,3,3,9,-21)

desc = dict(identifier="geometry.acklay", texture_width=N, texture_height=N,
            visible_bounds_width=10, visible_bounds_height=7, visible_bounds_offset=[0,2,0])
geo = {"format_version":"1.12.0","minecraft:geometry":[dict(description=desc,bones=bones)]}
(ASSETS/"geo/entity/acklay.geo.json").write_text(json.dumps(geo,separators=(',',':')).replace('},{"name"', '},\n{"name"')+'\n')
folder = ASSETS/"textures/entity"
img.save(folder/"acklay.png")
spec.save(folder/"acklay_s.png")
shine.save(folder/"acklay_glowmask.png")
height = np.array(light, dtype=float)
ny,nx = np.gradient(height)
normal = np.stack([128-nx,128+ny,np.clip(240+(height-128),0,255),np.full_like(nx,255)],axis=2)
Image.fromarray(normal.astype('uint8')).save(folder/"acklay_n.png")
# Two ridged green plates with an ivory cutting edge.
icon = Image.new("RGBA",(32,32))
draw = ImageDraw.Draw(icon)
for x,y in ((1,4),(10,1)):
    for color, points in (
            ("232523",[(0,5),(9,0),(17,2),(19,12),(12,22),(5,26),(1,18)]),
            ("d2ac64",[(1,6),(10,1),(16,3),(18,12),(12,21),(6,24),(2,18)]),
            ("35493b",[(1,6),(10,1),(16,3),(17,12),(10,20),(6,22),(2,18)]),
            ("719452",[(2,6),(10,2),(15,4),(15,11),(10,17),(5,19)]),
            ("adc661",[(2,6),(10,2),(15,4),(10,4),(4,9)]),
            ("446341",[(4,10),(9,7),(15,6),(8,10),(5,14)]),
            ("f8e5a6",[(3,6),(10,2),(11,3),(4,7)]),
            ("b1bf67",[(6,18),(11,11),(14,10),(11,14)])):
        draw.polygon([(x+a,y+b) for a,b in points],fill="#"+color)
icon.save(ASSETS/"textures/item/acklay_scales.png")
