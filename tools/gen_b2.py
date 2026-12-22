"""Rebuild the B2 plates, articulated rig, paired material maps and GeckoLib stance loops."""
from pathlib import Path
import json
import random
from PIL import Image

assets = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
tex = assets / 'textures/entity'
rng = random.Random(2202)
palette = dict(steel='748498', plate='97a5b6', edge='bbc5cf', dark='384450', joint='222a35',
               cavity='10151c', red='ff3721', sensor='ffbc69', stripe='962e29')
diffuse = Image.new('RGB',(256,256),'#303742')
spec = Image.new('RGBA',diffuse.size,(0,0,0,255))
normal = Image.new('RGB',diffuse.size,(128,128,255))
glow = Image.new('RGBA',diffuse.size)
bones = []
islands = {}
u = v = row = 1


def island(w,h,d,material):
    global u,v,row
    key = w,h,d,material
    if key in islands:
        return islands[key]
    if u+2*(w+d)+1 >= 256:
        u,v,row = 1,v+row+2,1
    assert v+h+d < 256
    islands[key] = [u,v]
    color = bytes.fromhex(palette[material])
    lit = material in ('red','sensor')
    metal = material not in ('cavity','joint','stripe') and not lit
    for x0,y0,dx,dy in [(d,0,w,d),(d+w,0,w,d),(0,d,d,h),(d,d,w,h),(d+w,d,d,h),(2*d+w,d,w,h)]:
        for y in range(dy):
            grain = rng.randint(-5,5)
            for x in range(dx):
                xy = u+x+x0,v+y+y0
                bevel = (y==0)-(y==dy-1)
                rim = (x==0)-(x==dx-1)
                wear = rng.random()<.13 and (rim or bevel)
                light = 0 if lit else grain+rng.randint(-7,7)+bevel*17+rim*10+wear*32
                diffuse.putpixel(xy,tuple(max(0,min(255,c+light)) for c in color))
                spec.putpixel(xy,(165+grain if metal else 55,230 if metal else 8,0,230 if lit else 255))
                normal.putpixel(xy,(128-rim*29,128+bevel*29,235 if rim or bevel else 255))
                if lit:
                    glow.putpixel(xy,(*color,255))
    u += 2*(w+d)+2
    row = max(row,h+d)
    return islands[key]


def bone(name,parent,x,y,z=0):
    b = dict(name=name,pivot=[x,y,z],cubes=[])
    if parent:
        b['parent'] = parent
    bones.append(b)


def box(x,y,z,w,h,d,mat='steel',roll=0):
    c = dict(origin=[x-w/2,y,z-d/2],size=[w,h,d],uv=island(w,h,d,mat))
    if roll:
        c.update(pivot=[x,y+h/2,z],rotation=[0,0,roll])
    bones[-1]['cubes'].append(c)


bone('root',None,0,0)
bone('pelvis','root',0,16)
box(0,14.7,0,8,3,4,'dark')
box(0,14,-1,4,4,4)
box(0,14.5,-3,2,2,1,'joint')
bone('torso','pelvis',0,17)
box(0,16,0,6,9,5,'joint')
for i in range(5):
    box(0,17+i*1.38,0,7+i//2,1,6,'dark')
box(0,23,0,10,8,7,'steel')
box(0,25,0,14,7,8,'steel')
box(0,27,0,17,4,7,'plate')
box(0,31,0,12,2,6,'plate')
box(0,32,0,8,2,5)
box(0,23,-3.5,6,2,2,'dark')
box(0,24,-4,5,3,2,'steel')
for s in [-1,1]:
    box(s*6,25,-.15,4,7,7,'plate',-s*18)
    box(s*4.1,24,-3.55,3,6,2,'steel',-s*28)
    box(s*4,28.2,-4.05,6,4,2,'plate',-s*13)
    box(s*4,25,3.7,5,6,2,'dark')
    for j in range(3):
        box(s*4,26+j*1.5,4.75,4,1,1,'joint')
box(5.3,30,-5.14,2,1,1,'stripe')
box(5.8,30,-5.28,1,1,1,'red')
bone('head','torso',0,32,-3)
box(0,30,-3.65,4,5,4,'steel')
box(0,34.5,-3.65,3,1,3,'plate')
box(0,28.5,-5.4,3,5,2,'dark')
box(0,29,-6.2,2,3,1,'joint')
box(0,32.4,-5.95,4,1,1,'cavity')
box(0,32.4,-6.08,2,1,1,'red')
box(0,32.4,-6.15,1,1,1,'sensor')

# Bedrock negative X is the actor's right in the exported rig.
for s,side in [(-1,'r'),(1,'l')]:
    x = 10*s
    bone('arm_'+side,'torso',x,29)
    box(x,26,0,5,6,6,'dark')
    box(x,27,0,6,5,5,'steel')
    box(x,31,0,4,2,4,'plate')
    box(x+2.65*s,27,0,1,4,4,'dark')
    box(x+3*s,28,0,1,2,2,'steel')
    box(x,21,0,3,6,3,'joint')
    box(x+s,22,-1,2,5,2,'steel')
    box(x-s,22,1,1,5,1,'edge')
    bone('forearm_'+side,'arm_'+side,x,21)
    box(x,19,0,4,4,4,'joint')
    box(x,13,0,4,7,5)
    box(x+s,14,0,3,6,4,'plate')
    box(x,12,0,4,2,4,'dark')
    if side=='r':
        for z in (-1.25,1.25):
            box(x+s*2.1,9,z,2,9,2,'dark')
            box(x+s*2.1,7.4,z,2,2,2,'joint')
            box(x+s*2.1,7.18,z,1,1,1,'red')
    bone('hand_'+side,'forearm_'+side,x,12)
    box(x,10,0,3,3,3,'joint')
    box(x,8.5,0,3,3,4,'steel')
    for z in (-1.5,0,1.5):
        box(x-s*.45,7.4,z,3,2,1,'dark',s*12)
    box(x-s*1.55,9,-1,1,2,2,'joint')
    x = 3*s
    bone('thigh_'+side,'pelvis',x,16)
    box(x,14,0,4,4,4,'joint')
    box(x,9,0,3,6,3,'dark')
    box(x+s,10,0,2,5,4,'steel')
    box(x,10,-1.25,2,5,1,'plate')
    bone('shin_'+side,'thigh_'+side,x,9)
    box(x,7,0,4,4,4,'joint')
    box(x,7,-1.65,3,4,2)
    box(x+1.75*s,8,0,1,2,2,'edge')
    box(x,2,0,2,6,3,'dark')
    box(x,4,-1,3,4,2,'steel')
    box(x,2,-1,2,3,1,'plate')
    box(x,2,1.4,1,5,1,'edge')
    bone('foot_'+side,'shin_'+side,x,2)
    box(x,0,-1,4,1,6,'joint')
    box(x,1,-.75,4,2,5,'steel')
    box(x,1,-3,4,1,3,'plate')

desc = dict(identifier='geometry.b2',texture_width=256,texture_height=256,
            visible_bounds_width=4,visible_bounds_height=4,visible_bounds_offset=[0,1.4,0])
geo = {'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=bones)]}
(assets/'geo/entity/b2.geo.json').write_text(json.dumps(geo,indent=2)+'\n')
for img,suffix in [(diffuse,''),(normal,'_n'),(spec,'_s'),(glow,'_glowmask')]:
    img.save(tex/('b2'+suffix+'.png'))


def keys(frames):
    return {str(t):{'vector':value,'easing':'easeInOutSine'} for t,value in frames}


idle = {'arm_r':{'rotation':[-6,0,5]}, 'forearm_r':{'rotation':[-13,0,0]},
        'arm_l':{'rotation':[5,0,-5]}, 'forearm_l':{'rotation':[-22,0,0]},
        'torso':{'rotation':keys([(0,[0,-2,0]),(1,[1,2,0]),(2,[0,-2,0])])},
        'head':{'rotation':keys([(0,[0,8,0]),(.7,[0,8,0]),(1,[3,-12,0]),(1.7,[3,-12,0]),(2,[0,8,0])])}}
brace = {'head':{'rotation':[0,0,0]}, 'arm_r':{'rotation':[-76,0,0]}, 'forearm_r':{'rotation':[-14,0,0]},
         'arm_l':{'rotation':[12,0,-8]}, 'forearm_l':{'rotation':[-34,0,0]},
         'torso':{'rotation':keys([(0,[0,0,0]),(.5,[2,0,0]),(1,[0,0,0])])}}
clips = {'animation.b2.'+name:dict(loop=True,animation_length=length,bones=pose)
         for name,length,pose in [('idle',2,idle),('brace',1,brace)]}
(assets/'animations/entity/b2.animation.json').write_text(json.dumps(dict(format_version='1.8.0',animations=clips),indent=2)+'\n')
