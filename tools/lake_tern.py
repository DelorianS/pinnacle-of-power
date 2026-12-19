"""Naboo lake tern. Painted box UVs and two-stage folding flight feathers."""
import json
from random import Random
from pathlib import Path
from PIL import Image
assets=Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower'
rng=Random(773)
atlas=Image.new('RGB',(128,128),(36,51,69))
bones=[]
u=v=row=0
def bone(name,pivot,parent='breast'):
    global group
    group=dict(name=name,pivot=pivot,cubes=[])
    if parent: group['parent']=parent
    bones.append(group)
def cube(origin,size,col,angle=0):
    global u,v,row
    x,y,z=size
    w,h=2*(x+z),y+z
    if u+w>128: u,v,row=0,v+row,0
    assert v+h<=128
    part=dict(origin=origin,size=size,uv=[u,v])
    if angle:
        part['pivot']=[a+b*.5 for a,b in zip(origin,size)]
        part['rotation']=[0,angle,0]
    group['cubes'].append(part)
    for i in range(w):
        for k in range(h):
            d=rng.randrange(-6,7)+(8 if k<z else -6)-((i+2*k)%5)*2
            atlas.putpixel((i+u,k+v),tuple(min(255,max(0,c+d)) for c in col))
    u+=w
    row=max(row,h)
cream=(242,234,203)
jade=(49,139,144)
slate=(42,62,84)
gold=(255,163,56)
bone('breast',[0,5,0],None)
cube([-2,3,-4],[4,4,9],cream)
cube([-2,6.5,-3],[4,1,8],jade)
cube([-1.5,4,5],[3,2,3],slate)
bone('head',[0,6,-3])
cube([-2,5,-7],[4,3,4],cream)
cube([-2,7,-7.1],[4,2,5],slate)
cube([-1,5.7,-10],[2,1,3],gold)
cube([-.5,5.6,-12],[1,1,2],(202,108,35))
for s,side in [(-1,'left'),(1,'right')]:
    cube([s*2-.5,6.8,-6.5],[1,1,1],(20,18,19))
    cube([s*2-.5,7.9,-6.6],[1,1,2],gold)
    bone(side,[s*1.7,6,0])
    cube([s*5-3.5,5,-3],[7,2,6],cream)
    cube([s*5-3.5,6.7,-3],[7,1,5],jade)
    cube([s*5-3.5,5.5,2.8],[7,1,2],slate)
    bone(side+'_tip',[s*8,6,0],side)
    cube([s*11-3,5.5,-2],[6,1,6],cream)
    cube([s*11-3,6.35,-2],[6,1,2],jade)
    for k in range(3):
        cube([s*(14+k*2)-1,5.55,k*1.4-1],[2,1,6-k],slate if k else jade,-s*12)
    bone(side+'_tail',[s,5,7])
    cube([s*1.7-1,4.5,7],[2,1,7],cream,-s*13)
def write(path,data):
    (assets/path).write_text(json.dumps(data,indent=2)+'\n')
atlas.save(assets/'textures/entity/lake_tern.png')
desc=dict(identifier='geometry.lake_tern',texture_width=128,texture_height=128,
          visible_bounds_width=4,visible_bounds_height=4,visible_bounds_offset=[0,.5,0])
write('geo/entity/lake_tern.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=bones)]})
tracks={}
for s,side in [(-1,'left'),(1,'right')]:
    for suffix,angles in [('',[12,42,-26,44,-29,31,-23,9,12]),('_tip',[7,12,-40,8,-42,11,-34,4,7]),
                          ('_tail',[0,4,0,5,0,5,0,2,0])]:
        tracks[side+suffix]=dict(rotation={str(t):[0,0,s*a] for t,a in zip([0,.21,.44,.7,.94,1.2,1.43,1.79,3.6],angles)})
tracks['head']=dict(rotation={'0.0':[0,0,0],'1.8':[8,-9,0],'2.7':[13,12,0],'3.6':[0,0,0]})
tracks['breast']=dict(position={'0.0':[0,0,0],'0.45':[0,.6,0],'0.7':[0,-.35,0],'0.95':[0,.6,0],'1.2':[0,-.35,0],'1.45':[0,.5,0],'1.9':[0,0,0],'3.6':[0,0,0]})
write('animations/entity/lake_tern.animation.json',dict(format_version='1.8.0',animations=dict(
    flight=dict(loop=True,animation_length=3.6,bones=tracks))))
