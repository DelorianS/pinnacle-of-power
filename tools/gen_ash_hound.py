"""Build the Moraband ash hound and its gait. Run from repository root."""
from pathlib import Path
from PIL import Image
import json, random

root = Path("src/main/resources/assets/pinnacleofpower")
rng = random.Random(232)
tex = Image.new("RGB",(128,128))
for y in range(128):
    for x in range(128):
        base=[(61,43,51),(129,60,44),(33,25,34),(198,154,104),
              (242,98,15),(255,222,101),(103,83,76),(19,13,20)][(y//32)*2+x//64]
        grain=rng.randrange(-10,11)+(9 if (x-y//3)%5==0 else -3)+(4-y%8)
        tex.putpixel((x,y),tuple(max(0,min(255,v+grain)) for v in base))
tex.save(root/"textures/entity/ash_hound.png")
bones=[]
def bone(name,parent,pivot):
    b=dict(name=name,pivot=pivot,cubes=[])
    if parent: b['parent']=parent
    bones.append(b)
def box(x,y,z,w,h,d,m=0,tilt=0):
    c=dict(origin=[x-w/2,y,z-d/2],size=[w,h,d],uv=[64*(m%2),32*(m//2)])
    if tilt: c.update(rotation=[tilt,0,0],pivot=[x,y,z])
    bones[-1]['cubes'].append(c)

bone("root",None,[0,0,0])
bone("chest","root",[0,12,0])
box(0,8,1,10,9,20)
box(0,7,-5,12,12,10,1)
box(0,11,-9,10,9,7,2)
for i in range(5):
    box(0,17-i,-7+i*3,3,7-i,3,6,32)
    for s in (-1,1):
        box(s*4,15-i*.5,-6+i*3,2,6-i*.6,3,2,38)
bone("look","chest",[0,15,-9])
box(0,11,-13,10,9,8,0)
box(0,10,-18,7,5,6,1)
box(0,12,-21,6,3,2,7)
box(0,10,-17,8,2,7,7)
for s in (-1,1):
    box(3.5*s,18,-11,3,5,3,2,24)
    box(4*s,22,-9,2,3,2,2,30)
    box(s*4,15,-17,2,2,1,4)
    box(s*3.5,15,-17.5,1,1,1,5)
    box(s*3.5,17,-16,4,2,4,2)
    box(s*5,12,-13,2,4,6,1)
    box(s*4,9,-19,1,5,2,3,-12)
bone("jaw","look",[0,11,-15])
box(0,8.5,-17,6,2,7,2)
for s in (-1,1): box(s*2.5,10,-20,1,2,1,3)
bone("tail","chest",[0,14,10])
box(0,11,14,4,5,10,0)
box(0,9,20,3,4,6,1)
box(0,8,23,2,3,3,3)
stride={}
def wave(a,axis=0):
    return {"rotation":{str(t):[v if i==axis else 0 for i in range(3)] for t,v in [(0,a),(.32,-a),(.64,a)]}}
for s in (-1,1):
    for front in (True,False):
        name=("fore" if front else "hind")+("_r" if s>0 else "_l")
        x=s*4
        z=-6 if front else 7
        bone(name,"root",[x,12,z])
        box(x,6,z,5,9,6,0 if front else 1)
        bone(name+"_shin",name,[x,7,z])
        box(x,2,z+1,3,6,4,2)
        bone(name+"_paw",name+"_shin",[x,2.5,z])
        box(x,0,z,4,3,6,2)
        for toe in (-1,1): box(x+toe,0,z-3,1,1,2,3)
        stride[name]=wave(27*s*(1 if front else -1))
        stride[name+"_shin"]=wave(-12*s*(1 if front else -1))
stride.update(tail=wave(17,1),chest=wave(3))
geo={"format_version":"1.12.0","minecraft:geometry":[{"description":dict(identifier="geometry.ash_hound",texture_width=128,texture_height=128,visible_bounds_width=4,visible_bounds_height=3,visible_bounds_offset=[0,1,0]),"bones":bones}]}
clips={"stride":dict(loop=True,animation_length=.64,bones=stride),
       "idle":dict(loop=True,animation_length=2,bones={"chest":{"rotation":{"0":[1,0,0],"1":[-2,0,0],"2":[1,0,0]}},"tail":{"rotation":{"0":[0,-14,0],"1":[0,14,0],"2":[0,-14,0]}}}),
       "snap":dict(loop=False,animation_length=.5,bones={"jaw":{"rotation":{"0":[0,0,0],".18":[38,0,0],".32":[0,0,0]}},"chest":{"rotation":{"0":[0,0,0],".2":[-12,0,0],".5":[0,0,0]}}})}
for path,data in [("geo/entity/ash_hound.geo.json",geo),("animations/entity/ash_hound.animation.json",{"format_version":"1.8.0","animations":clips})]:
    (root/path).write_text(json.dumps(data,indent=2)+"\n")
