"""Build the standalone court resident. Palette and rig authored independently of the optional expansion."""
import json
from pathlib import Path
from random import Random
from PIL import Image

assets=Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower'
rng=Random(811)
size=256
skin=Image.new('RGB',(size,size),(85,76,45))
bones=[]
u=v=row=0

def bone(name,pivot,parent='body'):
    global part
    part=dict(name=name,pivot=pivot,cubes=[])
    if parent: part['parent']=parent
    bones.append(part)

def box(at,dims,col,angle=None,rough=1):
    global u,v,row
    w,h,d=dims
    width=2*(w+d)
    height=d+h
    if u+width>size: u,v,row=0,v+row,0
    assert v+height<=size
    node={'origin':at,'size':dims,'uv':[u,v]}
    if angle:
        node['pivot']=[p+n*.5 for p,n in zip(at,dims)]
        node['rotation']=angle
    part['cubes'].append(node)
    for i in range(width):
        for j in range(height):
            light=9 if j<d else 3 if j==d else -11 if j==height-1 else 0
            spots=-14 if (i//3*73+j//2*139)%17==0 else 0
            k=int(rough*(light+spots+rng.randrange(-6,7)))
            skin.putpixel((u+i,v+j),tuple(min(255,max(0,a+k)) for a in col))
    u+=width
    row=max(row,height)

olive=(115,108,61)
back=(91,91,55)
fold=(143,119,67)
throat=(174,137,81)
belly=(189,152,97)
dark=(74,55,34)

bone('body',[0,0,0],None)
box([-17,0,-13],[34,12,26],back)
box([-16,8,-14],[32,12,27],olive)
box([-15,1,-15],[30,6,5],fold)
box([-14,7,-16],[28,8,5],belly)
box([-12,15,-15],[24,6,5],throat)
bone('tail',[-13,6,1])
box([-33,0,-10],[19,14,20],olive,[0,-8,0])
box([-32,1,-12],[17,6,4],fold,[0,-8,0])
box([-45,0,-9],[15,10,14],back,[0,14,0])
box([-53,.15,-12],[11,7,10],olive,[0,32,0])
box([-57,.2,-16],[7,4,8],fold,[0,40,0])
bone('torso',[0,17,0])
box([-14,17,-12],[28,11,23],olive)
box([-11,21,-13],[22,8,4],belly)
box([-12,26,-10],[24,9,19],olive)
box([-10,28,-12],[20,5,4],throat)
box([-9,33,-12],[18,3,4],fold)
bone('head',[0,33,-2],'torso')
box([-11,33,-11],[22,12,18],olive)
box([-9,43,-10],[18,6,16],olive)
box([-7,49,-8],[14,3,12],back)
box([-4,51,-6],[8,2,8],olive)
box([-9,36,-13],[18,5,6],fold)
box([-8,37,-13.2],[16,2,1],(44,24,19))
box([-8,39,-13.6],[16,1,2],throat)
for s in (-1,1):
    box([9*s-2,36,-11.5],[4,6,5],fold,[0,0,12*s])
    box([6*s-3,41,-11],[6,5,3],dark)
    box([6*s-2,42,-11.3],[4,3,2],(220,135,45),rough=.2)
    box([6*s-1,42,-11.6],[2,3,1],(39,21,12),rough=0)
    box([6*s-1,44,-11.8],[1,1,1],(255,211,107),rough=0)
    box([6*s-4,44.8,-12],[8,2,4],olive,[0,0,10*s])
    box([6*s-3,40.5,-12],[6,1,3],fold,[0,0,-6*s])
    box([s*2-1,40,-13],[2,1,1],dark)
box([-5,46,-10.2],[10,1,2],fold)
bone('jaw',[0,37,-7],'head')
box([-8,34,-13.5],[16,4,4],throat)
box([-6,33,-13],[12,2,4],fold)
for s in (-1,1):
    bone('arm'+str(s),[s*12,30,0],'torso')
    box([s*14-3,22,-9],[6,10,8],olive,[0,0,s*16])
    box([s*14-3,21,-15],[6,6,9],fold,[0,-s*12,0])
    box([s*12-3,20,-17],[6,5,5],olive)
    for k in (-2,0,2):
        box([s*12+k-1,18+abs(k)*.5,-18],[2,4,3],fold,[0,0,k*5])

def dump(path,content):
    f=assets/path
    f.parent.mkdir(parents=True,exist_ok=True)
    f.write_text(json.dumps(content,indent=2)+'\n')

desc=dict(identifier='geometry.jabba',texture_width=size,texture_height=size,
          visible_bounds_width=8,visible_bounds_height=5,visible_bounds_offset=[0,1.8,0])
dump('geo/entity/jabba.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=bones)]})
(assets/'textures/entity').mkdir(parents=True,exist_ok=True)
skin.save(assets/'textures/entity/jabba.png')

def loop(a,b,c):
    return dict(rotation={'0.0':a,'1.5':b,'3.0':c,'4.5':b,'6.0':a})
tracks={'torso':loop([0,0,0],[-1,0,0],[1,0,0]),
        'head':loop([0,-5,0],[1,0,1],[0,6,-1]),
        'tail':loop([0,-4,0],[0,0,0],[0,5,0]),
        'arm1':loop([0,0,0],[-9,7,0],[0,0,0]),
        'arm-1':loop([0,0,0],[0,0,0],[-5,-3,0]),
        'jaw':dict(position={'0.0':[0,0,0],'2.0':[0,0,0],'2.4':[0,-1,0],'3.0':[0,0,0],'6.0':[0,0,0]})}
dump('animations/entity/jabba.animation.json',dict(format_version='1.8.0',animations=dict(
    idle=dict(loop=True,animation_length=6,bones=tracks))))
