"""Bake a wrapped desert scout, material maps and staff choreography."""
import json
from pathlib import Path
from random import Random
from PIL import Image

assets = Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower"
name = "tusken_raider"
bones = []
rng = Random(91)
maps = [Image.new("RGBA",(128,128)) for _ in range(3)]
colors = ["ceb18b","f2dbb4","917055","563020","a34528","302123","cbbeb0","18131a","ae743d","786863"]
for i,color in enumerate(colors):
    u,v = i%2*64,i//2*24
    rgb = bytes.fromhex(color)
    metal = i in (6,9)
    for y in range(24):
        for x in range(64):
            row = (y+x//9)%5
            shade = rng.randrange(-10,11) + ([20,-9,0,-3,-22][row] if i<3 else 0)
            if metal: shade += [28,4,-25,12][x%4]
            maps[0].putpixel((u+x,v+y),tuple(max(0,min(255,c+shade)) for c in rgb)+(255,))
            maps[1].putpixel((u+x,v+y),(195,230,0,0) if metal else (46,10,0,0))
            maps[2].putpixel((u+x,v+y),(128,128+shade//2,235+min(0,shade),255))
for im,suffix in zip(maps,["","_s","_n"]):
    im.save(assets/f"textures/entity/{name}{suffix}.png")

def bone(n,parent,x,y,z):
    bones.append(dict(name=n,pivot=[x,y,z],cubes=[]))
    if parent: bones[-1]["parent"]=parent

def box(x,y,z,w,h,d,m,roll=0):
    cube=dict(origin=[x-w/2,y,z-d/2],size=[w,h,d],uv=[m%2*64,m//2*24])
    if roll: cube.update(pivot=[x,y+h/2,z],rotation=[0,0,roll])
    bones[-1]["cubes"].append(cube)

bone("root",None,0,0,0)
bone("body","root",0,12,0)
box(0,11,0,8,13,5,0)
box(0,12,0,9,3,6,3)
for i in (-3,0,3): box(i,12,-3,2,3,2,8)
for s in [-1,1]: box(0,14,-2.85+s*.12,2,11,1,3 if s==1 else 4,s*39)
box(0,18,-3.5,2,2,1,8)
box(0,18.5,-4,1,1,.4,6)
box(0,22,0,10,3,7,1)
bone("tail","body",0,23,3)
box(-2,12,3.5,3,12,1,2)
box(1,16,3.6,3,8,1,1)
bone("look","body",0,24,0)
bone("head","look",0,24,0)
box(0,24,0,8,8,8,2)
box(0,30,-.1,8.4,2.1,8.3,0)
box(0,25,-4,4,5,1,4)
box(0,24.5,-4.6,5,3,2,3)
box(0,25,-5.6,3,2,1,7)
box(0,27,-5,1,2,2,9)
for s in [-1,1]:
    box(s*2.35,28,-4.5,2,2,2,6)
    box(s*2.35,28.35,-5.6,1.3,1.3,1,7)
    box(s*3,25,-4,1,2,1,6)
    for z in (-2.6,2.6): box(s*3,31.9,z,1,1.5,1,6)
for s in [-1,1]:
    x=s*2.12
    side="right" if s==1 else "left"
    bone(side+"Leg","root",x,12,0)
    box(x,5,0,4,7,5,0)
    box(x,5,0,4.2,2,5.3,1)
    bone(side+"Shin",side+"Leg",x,6,0)
    box(x,1,0,3.9,5,4,1)
    bone(side+"Boot",side+"Shin",x,1.5,0)
    box(x,0,-.5,4.15,2,5.2,5)
    x=s*6.35
    bone(side+"Arm","body",x,23,0)
    box(x,17,0,4,7,5,2)
    box(s*5.5,21.5,0,4,2,5.2,0)
    box(x,17,0,4.4,2,5.4,1)
    bone(side+"Elbow",side+"Arm",x,17,0)
    box(x,12,0,3.9,5,4,0)
    box(x,12,0,4.2,2,4.2,1)
    box(x,10,0,3,2,3,3)

bone("gaffi","rightElbow",6.35,11,0)
box(6.35,10.4,-2,1.2,1.2,22,3)
box(6.35,10,-10,2,2,5,9)
box(6.35,9.5,-12,3,3,3,6)
box(6.35,10.5,-14,1,1,2,9)
box(6.35,8,-12,1,2,1,9)
box(6.35,10,8,2,2,3,8)
box(6.35,10.5,10,1,1,2,6)
desc=dict(identifier="geometry."+name,texture_width=128,texture_height=128,
          visible_bounds_width=5,visible_bounds_height=5,visible_bounds_offset=[0,1.5,0])
geo={"format_version":"1.12.0","minecraft:geometry":[dict(description=desc,bones=bones)]}
(assets/f"geo/entity/{name}.geo.json").write_text(json.dumps(geo,indent=2)+"\n")

clips={}
def clip(key,times,**tracks):
    channels={}
    for n,values in tracks.items():
        channel="position" if n=="root" else "rotation"
        channels[n]={channel:{str(t):v if isinstance(v,list) else [v,0,0] for t,v in zip(times,values,strict=True)}}
    clips[key]=dict(loop=key in ("idle","stride"),animation_length=times[-1],bones=channels)

clip("idle",[0,1.5,3],body=[2,-1,2],rightElbow=[-17,-23,-17],leftElbow=[-8,-12,-8],tail=[5,11,5])
clip("stride",[0,.18,.36,.54,.72],root=[0,[0,.65,0],0,[0,.65,0],0],
     rightLeg=[-36,0,36,0,-36],leftLeg=[36,0,-36,0,36],
     rightShin=[0,6,12,40,0],leftShin=[12,40,0,6,12],
     body=[[9,y,0] for y in [9,0,-9,0,9]],tail=[20,31,20,31,20],
     leftArm=[-35,0,35,0,-35],rightArm=[12,0,-12,0,12],rightElbow=[-28]*5)
clip("rally",[0,.22,.4,.57,.74,1.1],body=[0,-9,-4,-10,-5,0],head=[0,-22,-10,-24,-12,0],
     rightArm=[0,-154,-133,-160,-145,0],leftArm=[[0,0,0],[-120,0,-32],[-95,0,-38],[-134,0,-29],[-105,0,-36],[0,0,0]],
     rightElbow=[-15,-18,-20,-16,-21,-15],gaffi=[0,90,80,93,83,0],tail=[5,25,15,24,15,5])
clip("smash",[0,.28,.39,.5,.64,1],body=[[3,0,0],[-13,28,0],[-15,30,0],[23,-14,5],[25,-17,6],[3,0,0]],
     rightArm=[0,-144,-155,-92,-78,0],rightElbow=[-20,-38,-30,-16,-12,-20],
     gaffi=[0,62,68,94,79,0],leftArm=[0,-50,-48,41,34,0],tail=[5,12,17,43,36,5])
(assets/f"animations/entity/{name}.animation.json").write_text(json.dumps({"format_version":"1.8.0","animations":clips},indent=2)+"\n")
