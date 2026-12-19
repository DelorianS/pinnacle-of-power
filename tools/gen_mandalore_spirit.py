"""Mandalore the Ultimate. Generate the layered armour, jointed cloth, spear and HUD medallion."""
from pathlib import Path
import json
import math
import random

import numpy as np
from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"
rng = random.Random(784)
bones = []
islands = {}
palette = dict(gold="d49a40", bright="ffda82", bronze="945026", gun="3e4759", steel="8996a7",
               edge="c9d7dc", black="171620", leather="56372e", cloth="9d1d30", hem="e33a32",
               shadow="620e23", eye="77fbff", shaft="32262a", blade="a4d9e4")
N = 256
img = Image.new("RGB", (N, N), "#1b151b")
spec = Image.new("RGBA", img.size, (85, 10, 0, 255))
light = Image.new("L", img.size, 128)
shine = Image.new("RGBA", img.size)
u = v = row = 0

def uv(material, w, h):
    """Deduplicate UV islands by face size, so matching plates share grain."""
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
            metal = material in ('gold','bright','bronze','gun','steel','edge','blade')
            if metal:
                d += 7*math.sin(4*y)+17*math.sin(2.7*x/w)+rng.uniform(-3,3)
                if rng.random() < .045:
                    d += 27
            elif material in ('shadow','cloth','hem'):
                d += 14*math.cos(5*x/w)-8*y/h
            if min(w, h)>2:
                d += (24 if y == 0 or x == 0 else -26) if not border else 0
            pos = (u+x, v+y)
            img.putpixel(pos, tuple(min(255,max(0,int(c+d))) for c in base))
            light.putpixel(pos, int(128+d*.64))
            spec.putpixel(pos, (int((194 if metal else 70)+d*.42), 231 if metal else 12, 0, 255))
            if material == "eye":
                shine.putpixel(pos, (*base, 255))
    ref = {"uv":[u, v], "uv_size":[w, h]}
    islands[key] = ref
    u, row = u+w, max(row, h)
    return ref


def bone(name, parent, pivot, rx=0, ry=0):
    # Mirror the X coordinate once so the spear is in his right hand in game.
    b = dict(name=name, pivot=[-pivot[0], *pivot[1:]], cubes=[])
    if parent:
        b["parent"] = parent
    if rx or ry:
        b["rotation"] = [round(-math.degrees(a), 4) for a in (rx, ry, 0)]
    bones.append(b)
    return b


def box(b, m, x, y, z, w, h, d, tilt=0):
    x = -x
    tex = {k: uv(m, *size) for k, size in (("north",(w,h)), ("south",(w,h)), ("east",(d,h)),
                                            ("west",(d,h)), ("up",(w,d)), ("down",(w,d)))}
    cube = dict(origin=[round(t-s/2, 3) for t, s in zip((x,y,z), (w,h,d))], size=[w,h,d], uv=tex)
    if tilt:
        cube.update(rotation=[tilt,0,0], pivot=[x,y,z])
    b["cubes"].append(cube)


root = bone("root",None,[0,0,0])
body = bone("body","root",[0,15,0])
box(body,"black",0,22,0,11,15,6)
box(body,"gun",0,26,0,13,7,7)
box(body,"cloth",0,29.4,0,13,2,7.5)
box(body,"black",0,30.5,0,6,3,5)
box(body,"bronze",0,25,-3.7,2,5,1)
for i in range(3):
    box(body,"steel",0,19+i*1.8,-3.2,9+i,2,1.3,-10)
box(body,"leather",0,16.3,0,12,2.7,7.5)
box(body,"gold",0,16.3,-3.9,3,2.6,1)
box(body,"gun",0,16.3,-4.5,1.7,1.5,.3)
for s in (-1,1):
    box(body,"steel",s*3.45,26.3,-3.9,5.3,5.2,1.7,-6)
    box(body,"edge",s*3.45,28.6,-4.2,5.4,.7,1.5)
    box(body,"gun",s*3.45,24.8,-4.75,4,.5,.35)
    box(body,"bronze",s*5.5,28.9,-4.1,1.8,2.1,1.6)
    box(body,"bright",s*5.5,28.9,-5,1,1,.5)
    box(body,"leather",s*4.35,16,-3.8,2.5,3.4,2)
    box(body,"bronze",s*4.35,16.4,-4.9,2.5,1,.4)

# Black inset visor with a hairline of spirit light below a continuous crest.
head = bone("mask","body",[0,30.5,0])
box(head,"black",0,34.8,0,8,8,7.9)
box(head,"bronze",0,33.6,3.8,8,6,.8)
box(head,"gold",0,33.6,4,2,6,.8)
box(head,"gold",0,37.6,0,9,3.1,9)
box(head,"gold",0,39.45,0,7,1.4,7)
box(head,"bright",0,40.3,0,4,.55,4)
box(head,"bright",0,38.3,-4.56,1,4,.5)
box(head,"bright",0,36.3,-4.54,9,.55,.65)
box(head,"bronze",0,34.9,-4.1,8,.4,.6)
for s in (-1,1):
    box(head,"gold",s*4.05,33.5,.8,1.3,6,6.9)
    box(head,"bronze",s*4.75,35,-1.25,.6,4.7,2)
    box(head,"bright",s*4.8,38.2,-.7,.8,3,1.1,-21)
    box(head,"gold",s*2.3,32.8,-3.6,3.35,4.3,1.5)
    box(head,"bronze",s*2.8,32.6,-4.48,1.9,2.9,.4)
    box(head,"bright",s*.95,32.7,-4.53,.65,4.5,.48)
    box(head,"gold",s*1.4,30.45,-3.9,1.5,.85,1.6)
    box(head,"eye",s*1.75,35.4,-4.02,2.7,.35,.35)

# Lamellar greaves and independent tassets.
for s, side in [(-1,"left"),(1,"right")]:
    x = 3*s
    leg = bone(side+"Leg","root",[x,15,0])
    box(leg,"black",x,11,0,5.3,8,5.5)
    box(leg,"gun",x,12,-2.4,4.7,5.5,2)
    box(leg,"steel",x+2*s,12,.2,1.7,5,5.6)
    shin = bone(side+"Shin",leg["name"],[x,8,0])
    box(shin,"gun",x,5,.3,5.4,7,5.6)
    box(shin,"steel",x,5,-2.7,4.4,6,1.5)
    box(shin,"gun",x,8,-3.2,5.3,3.5,1.5)
    box(shin,"edge",x,8.6,-3.95,4,.55,.4)
    ankle = bone(side+"Ankle",shin["name"],[x,2,0])
    boot = bone(side+"Boot",ankle["name"],[x,2,0])
    box(boot,"black",x,1.4,-1,5.7,2.8,8)
    box(boot,"gun",x,2,-3.7,5.8,1.6,3.3)
    box(boot,"bronze",x,3.3,0,5.65,.9,6.6)
    sash = bone(side+"Sash","body",[s*2,15,-4.1])
    box(sash,"cloth",s*2,10,-4.15,3.9,10,.95)
    box(sash,"hem",s*3.65,10,-4.56,.65,10,.55)
    box(sash,"shadow",s*1.4,5,-4,2.7,2,.9)

    # Right spear arm, left shield arm with oversize pauldron.
    x = s*8.8
    arm = bone(side+"Arm","body",[x,28,0])
    box(arm,"black",x,25,0,4.9,7.5,5)
    box(arm,"gun",x,27.6,0,6.4,5,7)
    box(arm,"steel",x,29.7,0,6.6,2.1,7.4)
    box(arm,"edge",x,30.8,0,4.8,.6,5)
    box(arm,"bronze",x,25.6,0,6.6,.85,7.3)
    if s < 0:
        box(arm,"gun",x-1.6,28,0,6.7,5.7,8.5)
        box(arm,"steel",x-1.6,30.85,0,5.7,1.4,7.8)
        box(arm,"bright",x-4,29.4,-4.3,1,1,.45)
    fore = bone(side+"Fore",arm["name"],[x,22,0])
    box(fore,"black",x,19.2,0,4.2,7.5,4.5)
    box(fore,"gold" if s<0 else "steel",x,19,0,5.1,5.3,5.5)
    for y in [17,21]:
        box(fore,"bronze",x,y,0,5.5,.9,5.9)
    box(fore,"gun",x,15.4,-.4,4.8,3.6,5)
    box(fore,"gold",x,15,-2.65,4.3,2.2,.9)

brace = bone("brace","leftFore",[-8.8,16,0])
bone("shieldGrip","brace",[-8.8,16,0])
shield = bone("shield","shieldGrip",[-8.8,16,0])
for w,h in [(2,12),(6,10),(10,6)]:
    box(shield,"gold",-11.9,17,0,1.6,h,w+2)
    box(shield,"gun",-12.3,17,0,1.3,h-.7,w+1.3)
box(shield,"bronze",-13.3,17,0,1.2,5,5)
box(shield,"bright",-14,17,0,.6,3,3)
box(shield,"eye",-14.4,17,0,.4,1.5,1.5)

bone("wrist","rightFore",[8.8,15,-.4])
bone("grip","wrist",[8.8,15,-.4])
spear = bone("spear","grip",[8.8,15,-.4])
box(spear,"shaft",8.8,15,-4,1.15,1.15,46)
for z in (-26,-21,-5,4,16,19):
    box(spear,"gold",8.8,15,z,1.65,1.65,1.1)
box(spear,"gun",8.8,15,20,1.5,1.5,3)
for i in range(4):
    box(spear,"blade",8.8,15,-27-i*2,1.15,4-i,2.2)
box(spear,"eye",8.8,15,-30,1.35,.65,8)
box(spear,"gold",8.8,15,-25.8,2,3,2)

# Five double-jointed panels ripple independently. Stagger their ragged edges.
box(body,"shadow",0,28,4,15,4,2)
for i in range(-2,3):
    x = i*3.78
    z = 4.45+(.6 if i%2==0 else 0)
    cape = bone("cape"+str(i),"body",[x,29,z])
    tail = bone("tail"+str(i),cape["name"],[x,17,z])
    mat = "cloth" if i%2==0 else "shadow"
    box(cape,mat,x,23,z,4.65,13,1)
    h = (11,13,14,12,10)[i+2]
    box(tail,mat,x,17-h/2,z,4.95,h,1)
    box(tail,"hem",x,17-h,z,4.95,.8,1.1)
    box(tail,mat,x-.55,16-h,z,2.35,2,1)

desc = dict(identifier="geometry.mandalore_spirit", texture_width=N, texture_height=N,
            visible_bounds_width=9, visible_bounds_height=8, visible_bounds_offset=[0,2,0])
geo = {"format_version":"1.12.0","minecraft:geometry":[dict(description=desc,bones=bones)]}
(ASSETS/"geo/entity/mandalore_spirit.geo.json").write_text(json.dumps(geo,separators=(',',':')).replace('},{"name"', '},\n{"name"')+'\n')
folder = ASSETS/"textures/entity"
img.save(folder/"mandalore_spirit.png")
spec.save(folder/"mandalore_spirit_s.png")
shine.save(folder/"mandalore_spirit_glowmask.png")
height = np.array(light, dtype=float)
ny,nx = np.gradient(height)
normal = np.stack([128-nx,128+ny,np.clip(240+(height-128),0,255),np.full_like(nx,255)],axis=2)
Image.fromarray(normal.astype('uint8')).save(folder/"mandalore_spirit_n.png")

crest = Image.new("RGBA",(35,35))
pen = ImageDraw.Draw(crest)
def shape(color, coords):
    for s in (1,-1):
        pen.polygon([(17+s*x,y) for x,y in coords],fill="#"+color)

shape("17111b",[(0,0),(10,0),(17,7),(17,24),(6,34),(0,34)])
shape("fbd588",[(0,1),(10,1),(16,7),(16,23),(5,33),(0,33)])
shape("681f32",[(0,3),(9,3),(14,8),(14,22),(5,31),(0,31)])
shape("161825",[(0,3),(6,3),(11,8),(11,21),(0,31)])
shape("cea24a",[(0,4),(5,4),(9,8),(9,13),(0,13)])
shape("ffe598",[(0,4),(2,5),(1,11),(8,12),(0,12)])
shape("d8a349",[(2,16),(9,15),(9,22),(2,28)])
shape("8d4b27",[(3,18),(8,17),(8,22),(4,24)])
shape("ffeb97",[(2,16),(3,17),(2,27)])
shape("91ffff",[(2,14),(7,14),(3,15)])
crest.save(ASSETS/"textures/gui/mandalore_crest.png")
