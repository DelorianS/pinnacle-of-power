"""Rebuild Kun's lamellar armour, face, drapery, mirrored staff and GeckoLib clips."""
import json
import math
import random
from pathlib import Path
from PIL import Image

assets = Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower'
colors = dict(skin='b78175', cheek='965955', lips='673439', scar='88333f', locks='192033', crown='2b3045',
              cloth='271d35', folds='42314e', lining='692138', sash='963442', trim='ba6451', joint='1b1a2a',
              steel='535d73', plate='354464', edge='7789a9', black='293249', gold='ca9760', light='f5d68a',
              ruby='ff4933', sparks='ff9e42', ice='3cc3ff', core='ebffff', blue='4d70ff', bronze='9a6246')
metals='steel plate edge black bronze gold light'.split()
lit='sparks ruby ice core blue'.split()
rng=random.Random(408)
atlas=Image.new('RGB',(256,256),'#181327')
normal=Image.new('RGB',atlas.size,(128,128,255))
spec=Image.new('RGBA',atlas.size,(32,5,0,255))
glow=Image.new('RGBA',atlas.size)
patches={}
u=v=row=0
bones=[]


def uv(material,w,h):
    global u,v,row
    w,h=max(1,round(w*2)),max(1,round(h*2))
    key=material,w,h
    if key in patches:
        return patches[key]
    if u+w>256:
        u,v,row=0,v+row,0
    assert v+h<=256,key
    metal=material in metals
    hot=material in lit
    base=bytes.fromhex(colors[material])
    for y in range(h):
        brush=rng.uniform(-7,7) if metal else 0
        for x in range(w):
            pos=u+x,v+y
            rim=int(x==0)-int(x==w-1)
            bevel=int(y==0)-int(y==h-1)
            tone=rng.uniform(-6,6)+brush
            if metal:
                tone+=16*math.cos(x/w*7+3)+rim*13+bevel*24
                if rng.random()<.04 or (min(w,h)>6 and x in (1,w-2) and y in (1,h-2)):
                    tone+=32
            elif material in ('locks','crown'):
                tone+=6*math.sin(x*2)+11*math.cos(y/h*5)+4*math.cos(y+x)
            else:
                tone+=7*math.sin(x*1.31)-10*y/h+bevel*9
            rgb=tuple(max(0,min(255,round(c+(0 if hot else tone)))) for c in base)
            atlas.putpixel(pos,rgb)
            normal.putpixel(pos,(128-rim*28,128+bevel*28,235 if rim or bevel else 255))
            spec.putpixel(pos,(int(165+brush) if metal else 46,230 if metal else 10,0,230 if hot else 255))
            if hot:
                glow.putpixel(pos,(*rgb,255))
    patches[key]=dict(uv=[u,v],uv_size=[w,h])
    u+=w
    row=max(row,h)
    return patches[key]


def joint(name,parent,x,y,z=0):
    b=dict(name=name,pivot=[-x,y,z],cubes=[])
    if parent:
        b['parent']=parent
    bones.append(b)


def cube(mat,x,y,z,w,h,d,roll=0,pitch=0):
    # Work in the baked skeleton's coordinate frame. Gecko mirrors Bedrock X.
    faces={n:uv(mat,*sz) for n,sz in [('north',(w,h)),('south',(w,h)),('west',(d,h)),
                                      ('east',(d,h)),('up',(w,d)),('down',(w,d))]}
    cube=dict(origin=[round(c-dim*.5,3) for c,dim in zip((-x,y,z),(w,h,d))],size=[w,h,d],uv=faces)
    if roll or pitch:
        cube.update(pivot=[-x,y,z],rotation=[-pitch,0,roll])
    bones[-1]['cubes'].append(cube)


joint('root',None,0,0)
joint('hips','root',0,16)
cube('cloth',0,16,0,9,4,5)
cube('sash',0,17,0,10,2.8,6)
cube('joint',0,17,0,10.5,1.7,6.5)
cube('bronze',0,17,-3.44,2.4,2.4,.5,45)
cube('gold',0,17,-3.76,1.7,1.7,.22,45)
cube('ruby',0,17,-4,1,1,.35,45)
for side in [-1,1]:
    for i in range(3):
        cube('gold',side*(2.2+i),17,-3.36,.43,1.35,.4)
joint('body','hips',0,18)
cube('joint',0,23.2,0,9.4,11.4,5)
for i in range(4):
    y=19+i*1.42
    cube('black',0,y,-1,8.8+.35*i,2.1,4)
    for s in [-1,1]:
        cube('steel',s*2,y,-3.05,4.25,1.46,.8,s*13)
cube('plate',0,26.5,0,11,5,6.5)
for s in [-1,1]:
    cube('black',s*2.6,25.75,-3,5.25,3,1,s*15)
    cube('edge',s*2.6,25,-3.55,5.3,.43,.48,s*15)
    cube('cloth',s*4.65,22.9,-2.7,1.7,9.8,1.5,-s*8)
    cube('lining',s*4.13,22.8,-3.48,.58,9.7,.49,-s*8)
    cube('gold',s*4.9,27.5,-3.8,2,2,.8,45)
    cube('steel',s*4.9,27.5,-4.24,1.38,1.38,.4,45)
    cube('ice',s*4.9,27.5,-4.5,.7,.7,.24,45)
cube('joint',0,29.3,0,6.2,2.4,5.6)
cube('steel',0,28.5,.3,8,2,6)
for i in range(-4,5):
    cube('light' if i%2==0 else 'gold',i*.82,27.22+.064*i*i,-3.86,.68,2.22,.62,i*5)
cube('gold',0,24.9,-3.62,1.5,1.5,.5,45)
cube('ruby',0,24.9,-4,1,1,.36,45)
# Slicked-back hair, ponytail and the red forked brand.
joint('head','body',0,30)
cube('skin',0,33.4,-.36,7.35,7.5,6.9)
cube('cheek',0,33.1,-3.82,.98,1.4,.45)
cube('lips',0,31.27,-3.83,2.55,.4,.25)
cube('scar',0,35.72,-3.86,.64,1.76,.24)
cube('locks',0,36.91,.1,8.14,2.17,7.96)
cube('crown',0,37.94,.7,6.42,.72,6.7)
cube('locks',0,34.54,2.86,8,6.4,2.84)
for s in [-1,1]:
    cube('locks',3.69*s,35.6,.45,.9,4.35,6.92)
    cube('locks',3.5*s,35.41,-2.87,.81,2.57,1.24,s*9)
    cube('skin',3.81*s,33.16,.14,.7,1.65,1.35)
    cube('joint',s*1.95,33.72,-3.9,2.36,1.08,.3)
    cube('ruby',s*1.95,33.56,-4.05,1.9,.55,.24)
    cube('sparks',s*1.69,33.5,-4.21,.55,.63,.15)
    cube('locks',s*1.94,34.28,-4.04,2.52,.54,.45,16*s)
    cube('scar',s*.59,35.46,-3.87,.4,1.6,.25,-38*s)
    cube('locks',s*1.45,36.2,-3.73,3.37,.8,1.02,10*s)
cube('locks',0,36,4.47,3.22,2.62,2.35)
cube('gold',0,36,5.35,2.97,2.63,1.13)
joint('tail','head',0,36,5.85)
cube('crown',0,33,6.43,2.63,7.75,2.35,pitch=-11)
cube('locks',0,28.95,7.2,1.85,3.36,1.6)

for s,side in ((1,'r'),(-1,'l')):
    # Hinged shoulder lames ride above the humerus when he lifts his arm.
    x=s*7
    joint('pauldron_'+side,'body',x,28)
    for j in range(4):
        y=28.8-j*1.28
        cube('plate' if j%2 else 'black',x+s*j*.42,y,0,5.4,1.85,7.3-j*.15,-s*21)
        cube('edge',x+s*(j*.42-.16),y-.79,0,5.56,.39,7.46-j*.15,-s*21)
    joint('upper_'+side,'body',x,27)
    cube('cloth',x,23.5,0,4.4,8.1,4.4)
    cube('black',x,21.25,0,4.8,1.36,4.8)
    joint('lower_'+side,'upper_'+side,x,20.5)
    cube('plate',x,17.97,0,4.53,5.85,4.49)
    cube('steel',x+s*1.9,18,0,1.22,5.74,5.12)
    for j in range(3):
        cube('gold',x+s*2.58,16+j*1.9,0,.45,.61,.61,0,45)
    cube('black',x,19.72,0,5.42,1.18,5.13)
    cube('gold',x,15.5,0,4.93,.53,4.84)
    joint('palm_'+side,'lower_'+side,x,14)
    cube('cloth',x,14.55,0,3.6,3.43,3.8)
    for i in (-1,0,1):
        cube('folds',x+i*1.23,13.47,-1.33,1.02,1.74,1.66)
    cube('cloth',x-s*1.7,14.47,-.85,1.4,1.72,1.8)

    x=s*2.58
    joint('leg_'+side,'hips',x,15)
    cube('folds',x,12.27,0,4.86,6.87,4.96)
    cube('plate',x,9,-2.07,5,3.59,2.78)
    cube('edge',x,9.39,-3.61,2.08,2.08,.44,45)
    joint('shin_'+side,'leg_'+side,x,8.72)
    cube('black',x,5.18,0,4.34,7.65,4.81)
    cube('steel',x,5.44,-2.27,2.92,5.79,.69)
    cube('bronze',x,3.17,0,4.61,.64,4.91)
    cube('joint',x,1.63,-.8,4.8,2.42,6.45)
    cube('steel',x,1.84,-3.27,4.68,1.82,2.08)
    joint('tabard_'+side,'hips',s*2.15,16,-3.2)
    cube('folds',s*2.15,9.4,-3.2,4,13,.75)
    cube('bronze',s*4,9.4,-3.6,.24,13,.28)
    cube('gold',s*2.15,3.88,-3.6,4,.57,.3)
    cube('sash',s*2.15,5.99,-3.64,1.72,1.72,.33,45)
    cube('light',s*2.15,5.99,-3.86,.85,.85,.2,45)

# A split train with a crimson lining, stepped trim and gold kite embroidery.
for i in range(-2,3):
    x=i*3.56
    z=4.31-abs(i)*.5
    joint('cape'+str(i),'body',x,28,z)
    # Heirloom sigil inlaid across the five mantle gores.
    if i==0:
        cube('bronze',x,20.3,z+.64,2.7,2.7,.25,45)
        cube('gold',x,20.3,z+.79,1.9,1.9,.25,45)
        cube('ruby',x,20.3,z+.95,1.17,1.17,.15,45)
        cube('gold',x,17.96,z+.62,.48,2.84,.24)
    else:
        sign=1 if i>0 else -1
        cube('bronze',x,20.3+abs(i)*1.32,z+.62,4.01,.55,.22,20*sign)
        cube('trim',x,18.3+abs(i)*1.32,z+.63,3.9,.37,.28,20*sign)
    for part in range(2):
        if part:
            joint('hem'+str(i),'cape'+str(i),x,16,z)
        y=22-12*part
        cube('cloth' if i%2 else 'folds',x,y,z,4.7,12.5,1.05)
        cube('lining',x,y,z-.55,4.65,12.39,.36)
        if abs(i)==2:
            cube('trim',x+i*.95,y,z,.66,12.57,1.24)
    if i==0:
        cube('gold',x,13.53,z+.62,.48,4.84,.24)
        cube('trim',x,10.51,z+.66,1.57,1.57,.25,45)
    cube('bronze',x,5,z,4.4,.58,1.19)
    cube('gold',x,7.2,z+.6,1.64,1.64,.25,45)

# The wrist counter-rotates against the elbow; both blades stay on one rigid shaft.
joint('pivot','palm_r',7,14)
joint('staff','pivot',7,14)
cube('black',7,14,0,14,1.84,1.84)
for s in (-1,1):
    for j in range(4):
        cube('steel',7+s*(2.43+j*.87),14,0,.32,2.02,2.02)
    cube('gold',7+5.76*s,14,0,.64,2.5,2.5)
    cube('plate',7+6.77*s,14,0,1.42,2.76,2.76)
    cube('ice',7+7.53*s,14,0,.33,2.42,2.42)
    cube('ice',7+19.6*s,14,0,24,1.37,1.37)
    cube('core',7+19.66*s,14,0,24.24,1.49,1)
    cube('core',7+19.66*s,14,0,24.24,1,1.49)
    cube('ice',7+31.8*s,14,0,.62,1.08,1.08)

desc=dict(identifier='geometry.exar_kun',texture_width=256,texture_height=256,
          visible_bounds_width=7,visible_bounds_height=7,visible_bounds_offset=[0,1.4,0])
geo={'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=bones)]}
(assets/'geo/entity/exar_kun.geo.json').write_text(json.dumps(geo,separators=(',',':'))+'\n')
for img,suffix in [(atlas,''),(normal,'_n'),(spec,'_s'),(glow,'_glowmask')]:
    img.save(assets/f'textures/entity/exar_kun{suffix}.png')

# Poses in combat ticks. Aim is the absolute yaw and bank of the blade.
# The elbow swings around X. The wrist removes the bend and the grip takes out
# the chest turn. That makes the emitters trace one unbroken, rigid path.
def pose(height=1.4, yaw=10, arm=(6,62), aim=(1,18), off=(5,23,18),
         wind=13, drift=0, gaze=0, stride=8, advance=0):
    frame={'root':[0,height,-advance]}
    def rot(name,x=0,y=0,z=0):
        frame[name]=[-x,-y,z]
    rot('hips')
    rot('body',0,yaw)
    rot('head',gaze,-yaw*.83,drift*.1)
    rot('tail',-wind*.8-gaze*.74,yaw*.4,-drift)
    rot('upper_r',arm[0])
    rot('lower_r',arm[1])
    rot('palm_r',-sum(arm))
    rot('pivot',0,aim[0]-yaw)
    rot('staff',0,0,aim[1])
    rot('upper_l',off[0],0,-off[2]*max(-1,min(1,(86-off[0])/28)))
    rot('lower_l',off[1])
    rot('palm_l',-off[1]*.23)
    for s,side in ((1,'r'),(-1,'l')):
        pitch=arm[0] if s==1 else off[0]
        spread=0 if s==1 else off[2]
        rot('pauldron_'+side,pitch*.13,0,s*min(60,spread*.69+max(0,pitch-43)*.35))
        knee=5+abs(stride)*.65+wind*.18
        rot('leg_'+side,s*stride+8-wind*.42,-yaw*.32,s*8+drift*.16)
        rot('shin_'+side,-knee)
        rot('tabard_'+side,max(5,s*stride+7-wind*.38),-yaw*.17,s*9+drift*.25)
    for i in range(-2,3):
        rot('cape'+str(i),-wind-1.6*(i%2),-yaw*.55,i*3+drift*.32)
        rot('hem'+str(i),-wind*.32+(i%2)*2,-yaw*.24,i*2+drift*.48)
    assert set(frame)=={b['name'] for b in bones}
    return frame


clips={}
def clip(name,*keys):
    assert keys[0][0]==0 and all(a[0]<b[0] for a,b in zip(keys,keys[1:]))
    tracks={}
    for bone in keys[0][1]:
        data={}
        for i,(t,frame) in enumerate(keys):
            if 0<i<len(keys)-1 and keys[i-1][1][bone]==frame[bone]==keys[i+1][1][bone]:
                continue
            data[str(t/20)]=[round(v,3) for v in frame[bone]]
        tracks[bone]={'position' if bone=='root' else 'rotation':data}
    clips['animation.exar_kun.'+name]=dict(animation_length=keys[-1][0]/20,bones=tracks,loop=name in ('idle','walk'))


rest=pose()
draw=(16,77,18)
wide=(-24,29,60)
palm=(83,7,9)
gather=(53,65,34)
invoke=(149,14,38)
clip('idle',(0,rest),(19,pose(2.3,14,(9,65),(6,21),(-2,36,21),17,2,-4)),
     (42,pose(1.2,7,(4,61),(-3,15),(1,24,16),12,-1,1)),(60,rest))
clip('walk',(0,pose(1.1,22,(16,53),(5,21),(-19,32,21),32,4,-3,20)),
     (15,pose(1.7,12,(10,62),(-5,26),(-9,21,23),38,-1,-6,12)),
     (30,pose(2.2,8,(6,68),(-2,20),(-15,27,25),36,-4,-2,6)),
     (45,pose(2.1,16,(11,63),(10,15),(-22,22,23),33,1,-1,15)),
     (60,pose(1.1,22,(16,53),(5,21),(-19,32,21),32,4,-3,20)))

# Gather out of the stone, lock eyes with the player, then spread both arms.
clip('rise',(0,pose(-18,0,(0,51),(0,0),draw,4,0,-42,1)),
     (11,pose(-3,0,(4,74),(0,3),draw,6,1,-37,1)),
     (16,pose(2,12,(8,80),(12,9),gather,9,2,-9,2)),
     (23,pose(6,16,(49,62),(15,38),invoke,32,6,15,5)),
     (27,pose(5.7,15,(54,57),(9,42),invoke,39,3,9,7)),
     (34,pose(1,8,(14,58),(-4,13),wide,24,-4,-3,8)),(40,rest))

# The leading blade meets at 11. He checks the first cut against the opposite
# shoulder and reverses the staff through a lower diagonal on tick 22.
clip('sweep',(0,rest),
     (5,pose(1,-34,(14,82),(-16,29),draw,16,-6,0,15)),
     (8,pose(2,-46,(58,54),(-39,31),draw,23,-11,2,21)),
     (10,pose(1,-15,(72,26),(-62,21),wide,28,-12,-6,16,2)),
     (11,pose(0,2,(75,12),(-83,11),wide,32,-17,-7,10,4)),
     (13,pose(.2,29,(65,11),(-145,-5),wide,36,-21,-6,4,4)),
     (16,pose(1.5,54,(28,36),(-184,-12),(-5,72,54),24,-7,3,-12,1)),
     (19,pose(2,49,(18,40),(-171,9),(-8,84,44),20,4,3,-19)),
     (21,pose(1,21,(38,23),(-124,19),draw,35,8,-3,-13,2)),
     (22,pose(.7,0,(49,8),(-87,13),draw,38,15,-4,2,4)),
     (24,pose(.5,-38,(78,22),(-41,-13),palm,42,22,-1,12,4)),
     (27,pose(2,-54,(62,41),(-19,-24),palm,30,12,1,18,1)),
     (31,pose(2.1,-9,(14,52),(6,9),(-6,31,29),18,-2,2,11)),(34,rest))
# A recoil just before the thrust lets the tip read even at sprint speed.
clip('rush',(0,rest),(7,pose(.6,-19,(3,74),(-26,16),palm,18,-9,-7,13)),
     (12,pose(.3,-34,(-6,72),(-59,7),palm,11,-3,-10,23,-2)),
     (14,pose(1,8,(61,21),(-85,2),wide,45,9,-2,19,2)),
     (16,pose(1,11,(74,12),(-88,1),(-38,18,22),55,5,-4,17,3)),
     (20,pose(1,9,(75,9),(-88,3),(-46,13,15),59,1,-5,12,3)),
     (23,pose(0,16,(41,32),(-55,16),(-23,53,34),36,-5,-8,7,1)),
     (27,pose(2,15,(14,45),(-12,8),wide,18,-6,-1,5)),(32,rest))

clip('storm',(0,rest),(8,pose(2,-12,(0,69),(-15,18),draw,15,4,-9)),
     (16,pose(4,-25,(-15,62),(-36,23),invoke,32,7,17,10)),
     (21,pose(5,-26,(-16,56),(-42,19),invoke,35,9,9,14)),
     (24,pose(4,-23,(-11,62),(-34,17),gather,26,4,-1,12)),
     (26,pose(1,-31,(-24,66),(-34,16),(88,4,6),43,-12,-9,19,3)),
     (28,pose(2,-28,(-12,59),(-32,21),(97,5,9),51,-11,-2,16,1)),
     (34,pose(3,-16,(-7,64),(-17,23),palm,29,-4,-1,11)),
     (39,pose(1.1,6,(9,65),(6,21),(-3,46,34),17,2,-4)),(42,rest))

clip('nova',(0,rest),(8,pose(.5,23,(8,80),(19,13),draw,10,5,-17,7)),
     (15,pose(6,6,(96,36),(0,37),gather,42,4,16,12)),
     (19,pose(9,-15,(145,21),(-18,84),invoke,50,-8,34,14)),
     (21,pose(9,-17,(154,12),(-21,86),invoke,54,-11,29,16)),
     (23,pose(5,-5,(86,16),(-18,39),wide,65,-4,-2,14,2)),
     (24,pose(-2,2,(18,13),(0,4),(-28,31,55),56,8,-35,15,3)),
     (26,pose(-1,4,(16,10),(1,0),wide,36,6,-31,17,3)),
     (29,pose(-.5,7,(21,16),(-1,4),wide,18,3,-23,16,2)),
     (33,pose(1,12,(12,45),(4,15),(-7,36,30),10,0,-2)),(42,rest))

clip('ascend',(0,rest),(7,pose(0,21,(0,83),(12,22),draw,11,6,-25,2)),
     (13,pose(3,19,(13,79),(7,31),gather,21,5,-22,1)),
     (17,pose(7,8,(82,37),(14,54),invoke,48,10,25,9)),
     (21,pose(7,2,(95,25),(12,62),invoke,53,8,31,12)),
     (25,pose(6,0,(77,22),(6,51),invoke,48,2,9,14)),
     (32,pose(1,8,(4,60),(5,11),wide,16,-3,-3,8)),(36,rest))
clip('fall',(0,rest),(4,pose(3,-12,(16,65),(-3,13),wide,39,-4,25,5)),
     (9,pose(.5,-4,(9,44),(0,5),draw,13,0,-19,2)),
     (13,pose(-6,4,(2,31),(4,4),draw,19,-2,-42,4)),
     (20,pose(-31,9,(-4,18),(4,3),gather,53,9,-42,2)))
(assets/'animations/entity/exar_kun.animation.json').write_text(
    json.dumps(dict(format_version='1.8.0',animations=clips),separators=(',',':'))+'\n')
