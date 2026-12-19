"""Build the spirit, wearable death mask, Sith relics and boss medallion. Requires Pillow and NumPy."""
from pathlib import Path
import json
import math
import random

import numpy as np
from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"
N = 256
rng = random.Random(1719)
palette = dict(iron="605355", black="251f29", shadow="100d18", bronze="a07758", rim="ebbc80",
               ivory="dbc69f", gold="c69b62", silk="812531", coat="3e303a", velvet="561728",
               soot="2e2532", eye="ffac21", core="fff8a2", fire="ff4721", ruby="b3172b")
metal = {"iron","black","bronze","rim","ivory","gold"}
hot = {"eye","core","fire","ruby"}
atlas = Image.new("RGB",(N,N),"#251f29")
spec = Image.new("RGBA",(N,N),(56,10,0,255))
glow = Image.new("RGBA",(N,N))
height = np.full((N,N),128.)
islands = {}
u = v = row = 0
bones = []
helm = []
holocron = []


def island(mat,w,h):
    global u,v,row
    w,h = max(1,round(2*w)),max(1,round(2*h))
    key = mat,w,h
    if key in islands:
        return islands[key]
    if u+w>N:
        u,v,row = 0,v+row,0
    assert v+h<=N, key
    rgb = bytes.fromhex(palette[mat])
    for y in range(h):
        for x in range(w):
            d = rng.uniform(-5,5)
            if mat in metal:
                d += 16*math.sin(3.8*x/w+.4)+5*math.sin(y*2.95)+rng.uniform(-4,4)
                if rng.random()<.04:
                    d += 31
                if min(w,h)>=5 and x in (1,w-2) and y in (1,h-2):
                    d += 32
            elif mat not in hot:
                d += 9*math.sin(10*x/w)-11*y/h+3*((x+y)%2)
            if min(w,h)>=3:
                d += 23 if not x or not y else -24 if x==w-1 or y==h-1 else 0
            at = u+x,v+y
            atlas.putpixel(at,tuple(int(max(0,min(255,c+d))) for c in rgb))
            spec.putpixel(at,(int((185 if mat in metal else 53)+d*.45),230 if mat in metal else 8,0,255))
            height[v+y,u+x] = 128+d*.85
            if mat in hot:
                glow.putpixel(at,(*rgb,255))
    tile = dict(uv=[u,v],uv_size=[w,h])
    islands[key] = tile
    row,u = max(row,h),u+w
    return tile


def bone(name,parent,x,y,z):
    b = dict(name=name,pivot=[-x,y,z],cubes=[])
    if parent:
        b["parent"] = parent
    bones.append(b)
    return b


def box(b,mat,x,y,z,w,h,d,roll=0,pitch=0):
    """Work in the baked rig axes. Bedrock stores X mirrored. Item angles must be multiples of 22.5."""
    uv = {k:island(mat,*wh) for k,wh in (("north",(w,h)),("south",(w,h)),("up",(w,d)),("down",(w,d)),
                                            ("west",(d,h)),("east",(d,h)))}
    if b is not None:
        start = [round(a-s/2,3) for a,s in zip((-x,y,z),(w,h,d))]
        cube = dict(origin=start,size=[w,h,d],uv=uv)
        if roll or pitch:
            cube.update(rotation=[-pitch,0,roll],pivot=[-x,y,z])
        b["cubes"].append(cube)
    if b is None or b is mask:
        pivot = [x+8, y-29 if b else y+8, z+8]
        start,end = [[round(a+sign*s/2,3) for a,s in zip(pivot,(w,h,d))] for sign in (-1,1)]
        el = {"from":start,"to":end,"faces":{}}
        if roll or pitch:
            assert abs(roll or pitch) in (22.5,45)
            el["rotation"] = dict(origin=pivot,axis="z" if roll else "x",angle=roll or pitch)
        for name,tile in uv.items():
            a,c = tile["uv"]
            i,j = tile["uv_size"]
            face = dict(texture="#plate",uv=[k*16/N for k in (a,c,a+i,c+j)])
            if mat in hot:
                face["forge_data"] = dict(block_light=15,sky_light=15)
            el["faces"][name] = face
        (helm if b else holocron).append(el)


root = bone("root",None,0,0,0)
chest = bone("chest","root",0,18,0)
mask = bone("mask","chest",0,32.5,0)
# The dark recess wraps the player's entire head. Successive courses round off the crown.
box(mask,"shadow",0,37,0,8.65,8.55,8.7)
box(mask,"iron",0,39.85,0,9.45,3.55,9.35)
box(mask,"bronze",0,41.72,0,8.1,1.25,8.3)
box(mask,"iron",0,42.5,.15,6.25,1,6.35)
box(mask,"bronze",0,43.3,.25,1.7,2.1,6.2)
box(mask,"rim",0,44.6,-.9,.85,1,2.6)
box(mask,"bronze",0,40.2,-4.57,1.25,4.55,.92)
box(mask,"gold",0,38.73,-4.95,1.95,1.95,.46,45)
box(mask,"shadow",0,39.13,-5.19,.72,.72,.15,45)
box(mask,"iron",0,35.3,4.35,8.9,6.3,.8)
box(mask,"bronze",0,35.4,4.8,1.25,6,.44)
box(mask,"ivory",0,34.75,-4.57,3.65,3.35,1.23)
box(mask,"ivory",0,36.12,-4.57,2.44,2.44,1.22,45)
box(mask,"gold",0,33.15,-4.41,2.8,1.2,1.4)
for i in (-1,0,1):
    box(mask,"shadow",i*.89,34.85,-5.22,.36,2.25 if i else 3,.2)
for s in (-1,1):
    box(mask,"iron",s*4.33,35.2,.8,1.24,6.85,7.75,s*22.5)
    box(mask,"bronze",s*4.43,37.1,-2.05,1.05,6.45,3.55)
    box(mask,"rim",s*5.04,39.85,-.7,.52,4.72,1.15,-s*22.5)
    box(mask,"gold",s*5.18,37.58,-.15,.69,3.18,1.05,-s*22.5)
    box(mask,"iron",s*2.27,39.2,-4.46,4.55,2.8,.95,s*22.5)
    box(mask,"rim",s*2.32,38.1,-4.99,4.54,.32,.36,s*22.5)
    box(mask,"bronze",s*3.01,35.28,-4.19,1.61,3.9,1.22,-s*45)
    box(mask,"gold",s*2.78,35.94,-4.75,3.25,.52,.44,s*22.5)
    box(mask,"eye",s*2.17,36.98,-4.68,2.48,.72,.53,s*22.5)
    box(mask,"core",s*2,36.92,-4.94,.8,.54,.28,s*22.5)

# Gorget, engraved breastplate, rib armour and the two nested diamonds of the dynasty.
box(chest,"velvet",0,25,0,11,15,6.7)
box(chest,"silk",0,31,0,7.8,3.5,6.8)
box(chest,"iron",0,28,0,13,7.55,7.75)
box(chest,"bronze",0,30.96,0,12.8,1.7,8.24)
box(chest,"gold",0,31.76,0,11.2,.46,8.6)
box(chest,"black",0,25.5,3.93,11,8.35,1.1)
for i in range(4):
    box(chest,"black",0,20.65+i*1.51,0,11+i*.42,1.72,7.43+i*.23,pitch=-8)
box(chest,"iron",0,27.3,-4,6.7,6,1.8)
box(chest,"bronze",0,26,-4.98,3,3,.5,45)
box(chest,"shadow",0,26,-5.26,1.98,1.98,.33,45)
box(chest,"fire",0,26,-5.5,1.1,1.1,.25,45)
box(root,"black",0,18,0,12,2.65,8.55)
box(root,"bronze",0,18,-4.55,4,2.5,.86)
box(root,"shadow",0,18,-5,2.9,1.53,.24)
box(root,"gold",0,18,-5.13,1,.99,.2,45)
for s in (-1,1):
    box(chest,"bronze",s*4.1,28,-4.54,1.18,7,1,s*17)
    box(chest,"rim",s*4.6,28,-5.04,.35,6.7,.4,s*17)
    for i in range(2):
        box(chest,"fire",s*(3.75+i*.23),28+i*.93,-5.1,.88,.33,.32,s*17)
    box(root,"iron",s*5,17.8,-3,2,3,3)
    box(chest,"bronze",s*3.65,28,4.45,1.15,8,.61,-s*27)

# Floating vestments are split at the hip. The hems and tails respond separately to a turn.
box(root,"soot",0,12.1,0,11.6,10.2,7.95)
for i in range(5):
    x=(i-2)*3.36
    z=3.8-.54*abs(i-2)
    panel=bone("panel"+str(i),"root",x,17,z)
    hem=bone("hem"+str(i),panel["name"],x,9,z)
    mat="velvet" if i in (1,3) else "coat"
    box(panel,mat,x,13,z,4.05,8.8,1.34)
    h=(5,7,8,6,5)[i]
    box(hem,mat,x,9-h/2,z,4.22,h+.55,1.3)
    box(hem,"bronze",x,9-h,z,4.28,.4,1.37)
    box(hem,"soot",x-.6,8.4-h,z,2.3,1.85,1.26)
for s,side in ((1,"right"),(-1,"left")):
    sash=bone(side+"Sash","root",s*4.7,17,-2.5)
    box(sash,"coat",s*4.78,10,-2,4.7,14.6,5)
    box(sash,"bronze",s*6.81,10,-4.59,.44,14.25,.54)
    box(sash,"bronze",s*4.68,3.3,-4.57,4.67,.45,.54)
    x=s*8.4
    arm=bone(side+"Arm","chest",x,30,0)
    plate=bone(side+"Plate","chest",s*6,30,0)
    fore=bone(side+"Fore",arm["name"],x,23,0)
    hand=bone(side+"Hand",fore["name"],x,16,0)
    digits=bone(side+"Claw",hand["name"],x,13.8,0)
    box(arm,"silk",x,26.4,0,4.43,8.9,4.9)
    box(plate,"iron",x,30,0,6.5,3.6,7.9,s*21)
    box(plate,"bronze",x,31.48,0,6.92,.78,8.2,s*21)
    box(plate,"rim",x+s*2.91,32.6,0,.74,2.6,8.1,s*21)
    box(arm,"bronze",x+s*1.87,26.7,0,1.75,5.75,5.79,s*9)
    box(arm,"gold",x+s*2.2,24.45,0,1.85,.48,6,s*9)
    box(fore,"black",x,19.7,0,4.34,7.75,4.82)
    for k in range(3):
        box(fore,"bronze",x,17+k*2.13,0,4.63+k*.24,1.86,5+k*.27,pitch=-6)
    box(fore,"iron",x+s*2.2,19.67,0,1.45,6.83,3.55)
    box(fore,"fire",x+s*2.96,19.78,0,.24,3,.62)
    box(hand,"black",x,14.85,0,3.96,3.2,3.5)
    box(hand,"gold",x+s*1.7,14.9,0,1.04,2.5,2.7)
    box(hand,"black",x-s*1.41,13.83,-1.7,1.5,2.53,1.35,s*19)
    for k in (-1,0,1):
        box(digits,"black",x+k*1.34,12.39,0,1.12,3.27,1.62,k*9)
        box(digits,"bronze",x+k*1.51,10.95,-.29,.94,1.24,1.45,k*9,24)

tabard=bone("tabard","root",0,17,-4.35)
box(tabard,"velvet",0,9.7,-4.32,5.3,14.95,1.18)
for s in (-1,1):
    box(tabard,"gold",s*2.48,9.72,-4.98,.28,14.72,.26)
    for k in (1,-1):
        box(tabard,"bronze",s,9+k*1.71,-5,.38,4.12,.26,s*k*30)
box(tabard,"ruby",0,9,-5.1,1.35,1.35,.25,45)

# Obsidian pyramid with polished brass step edges and a glowing triangular lattice.
for i in range(7):
    w=13-1.83*i
    y=-5.23+1.78*i
    box(None,"shadow",0,y,0,w,1.84,w)
    box(None,"gold",0,y-.69,0,w+.17,.43,w+.17)
    for s in (-1,1):
        box(None,"ruby",0,y+.23,s*w/2,w-.52,1.1,.17)
        box(None,"ruby",s*w/2,y+.23,0,.17,1.1,w-.52)
        for t in (-1,1):
            box(None,"rim",s*(w-.55)/2,y+.28,t*(w-.55)/2,.94,1.57,.94)
        if i<6:
            box(None,"fire",0,y+.23,s*w/2,.72,1.12,.4)
            box(None,"fire",s*w/2,y+.23,0,.4,1.12,.72)
box(None,"core",0,6.45,0,1.3,1.3,1.3)

def write(path,data):
    (ASSETS/path).write_text(json.dumps(data,separators=(',',':')).replace('},{"name"', '},\n{"name"').replace('},{"from"', '},\n{"from"')+'\n')

desc=dict(identifier="geometry.bane_spirit",texture_width=N,texture_height=N,
          visible_bounds_width=7,visible_bounds_height=7,visible_bounds_offset=[0,2,0])
write("geo/entity/bane_spirit.geo.json",{"format_version":"1.12.0","minecraft:geometry":[dict(description=desc,bones=bones)]})
for name,elements in (("bane_helmet",helm),("sith_holocron",holocron)):
    def view(scale,angle=0):
        return dict(rotation=[16,angle,0],scale=[scale]*3)
    write("models/item/"+name+".json",dict(textures=dict(plate="pinnacleofpower:entity/bane_spirit",particle="#plate"),
        elements=elements,display=dict(gui=view(.95,151),ground=view(.55),fixed=view(.92,180),
        firstperson_righthand=view(.62,152),firstperson_lefthand=view(.62,152),
        thirdperson_righthand=view(.48),thirdperson_lefthand=view(.48))))
folder=ASSETS/"textures/entity"
atlas.save(folder/"bane_spirit.png")
spec.save(folder/"bane_spirit_s.png")
glow.save(folder/"bane_spirit_glowmask.png")
dy,dx=np.gradient(height)
normal=np.stack([128-dx,128+dy,240+height-128,np.full_like(dx,255)],axis=2)
Image.fromarray(normal.clip(0,255).astype('uint8')).save(folder/"bane_spirit_n.png")


def icon(size):
    global img,pen
    img=Image.new("RGBA",(size,size))
    pen=ImageDraw.Draw(img)


def symmetric(color,*points):
    for s in (-1,1):
        pen.polygon([(img.width//2+x*s,y) for x,y in points],fill="#"+color)


icon(35)
symmetric("ffb85e",(0,0),(4,3),(9,5),(15,10),(16,6),(15,27),(10,25),(4,33),(0,34))
symmetric("421b26",(0,2),(9,6),(14,12),(14,24),(10,22),(3,32),(0,33))
symmetric("b4815d",(0,2),(2,5),(8,7),(12,12),(11,14),(5,14),(0,17))
symmetric("f8cb8b",(0,3),(1,8),(0,16))
symmetric("20151e",(0,19),(11,14),(9,21),(7,24),(0,30))
symmetric("ff6a14",(2,19),(9,16),(7,20),(3,21))
symmetric("fffbb0",(3,19),(7,18),(6,19))
symmetric("eed09d",(0,20),(6,25),(3,31),(0,32))
symmetric("31202a",(2,24),(3,25),(2,29))
pen.line((17,23,17,30),fill="#352432")
img.save(ASSETS/"textures/gui/bane_crest.png")

icon(32)
symmetric("220e27",(0,3),(5,13),(12,5),(10,14),(14,11),(13,23),(8,29),(0,32))
symmetric("832040",(0,9),(5,17),(10,11),(8,20),(12,16),(10,25),(5,29),(0,30))
symmetric("ed4035",(0,10),(3,18),(7,16),(6,22),(9,20),(5,27),(0,29))
symmetric("ffa239",(0,13),(3,21),(5,21),(3,26),(0,28))
symmetric("fff4af",(0,16),(2,23),(0,26))
symmetric("43152b",(0,18),(1,23),(0,24))
for x,y in [(11,5),(22,7),(3,7),(28,2),(1,13),(30,18),(16,1)]:
    pen.rectangle((x,y,x+1,y+1),fill="#ff843b")
img.save(ASSETS/"textures/item/dark_essence.png")
write("models/item/dark_essence.json",dict(parent="minecraft:item/generated",textures=dict(layer0="pinnacleofpower:item/dark_essence")))
