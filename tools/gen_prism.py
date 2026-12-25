"""Prism Vigil. Run python tools/gen_prism.py to rebuild the wish models and LabPBR atlas."""
import json
from pathlib import Path
import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
# Last three channels are LabPBR smoothness, F0/conductor and emission.
MATS = {
    'gold': (229,163,65,208,231,255), 'edge': (255,229,150,225,231,255),
    'goldleaf': (154,86,42,176,231,255), 'night': (20,28,53,142,14,255),
    'kyber': (18,168,219,201,24,174), 'aqua': (129,255,254,167,22,231),
    'frost': (248,254,255,201,14,184), 'enamel': (207,225,247,205,22,255),
    'engraved': (220,232,250,182,16,108), 'pearl': (254,248,215,201,16,255),
    'core': (36,105,147,211,25,112),
    'porcelain': (239,231,206,182,28,255), 'beskar': (141,154,166,211,230,255),
    'carbon': (37,42,54,85,14,255), 'lens': (220,239,255,249,26,203),
    'plasma': (255,255,255,240,18,252),
}


def atlas():
    rng = np.random.default_rng(1947)
    rgb = np.zeros((256,256,3),np.uint8)
    normal = np.full((256,256,4),[128,128,255,255],np.uint8)
    spec = np.zeros_like(normal)
    y,x = np.indices((64,64))
    u,v = x-31.5,y-31.5
    edge = np.minimum.reduce([x,y,63-x,63-y])
    for i,(key,values) in enumerate(MATS.items()):
        area = np.s_[i//4*64:i//4*64+64, i%4*64:i%4*64+64]
        shade = rng.normal(0,1.6,x.shape)
        height = np.minimum(edge/4,1)
        color = np.full((64,64,3),values[:3],float)
        if key in ('gold','edge','goldleaf','pearl'):
            shade += 18*np.cos(.18*x+.05*y) + rng.normal(0,4,(64,1))
            shade += 20*(edge==3) - 24*(edge==5) + 12*(edge==7)
            rivet = np.hypot(abs(u)-24,abs(v)-24)
            shade += 40*(rivet<2.2) - 55*(rivet<1.2)
        if key in ('kyber','core'):
            # Inlaid concentric diamonds and a compass rose repeat on each face of the cube.
            r = np.hypot(u,v)
            d = abs(u)+abs(v)
            a = np.arctan2(v,u)
            shade += 15*np.sin(.19*d) + 14*np.cos(8*a) - r*1.35
            lines = (abs(d-28)<1.2)|(abs(d-24)<.65)|(abs(r-13)<.85)|(abs(r-19)<.72)
            lines |= (np.cos(16*a)>.68)&(r>14)&(r<17)
            color[lines] = (97,235,255)
            color[(d<10)|(np.minimum(abs(u),abs(v))<1.2)] = (225,255,244)
            color[(abs(d-30)<.7)|(edge==4)] = (247,191,92)
            height -= lines*.16
        if key in ('enamel','engraved','frost'):
            shade += 20*np.cos(.13*(x+y)) + 10*np.sin(x*.33) - 26*(u>v)
            shade -= 33*((abs(u)+abs(v))%17<1.75)
            if key=='engraved':
                shade -= 48*(edge==6) + 36*(abs(u)<2) + 50*(np.hypot(u,v)%9<2)
        if key in ('porcelain','beskar','carbon'):
            # Lacquered armor, machined alloy and recessed vent grooves.
            shade += 14*np.cos(.12*x+.06*y)+rng.normal(0,3,(64,1))
            shade -= 36*(edge==3) + 16*(edge==5)
            shade += 17*(edge==4)
            if key=='beskar':
                shade += 34*np.cos(.24*x+.03*y)
                height -= .14*(edge==3)
            if key=='carbon':
                shade *= .45
                shade -= 14*(y%9<2)
                height -= .09*(y%9<2)
        if key=='lens':
            radius=np.hypot(u,v)
            shade = -np.minimum(radius*4,157)+38*np.cos(.49*radius)
            shade += 120*np.exp(-((u+10)**2+(v+12)**2)/53)
            height=np.clip(1-(radius/42)**2,0,1)
        if key=='plasma':
            shade=0
            height=np.ones_like(height)
        shade -= 36*(1-height)
        rgb[area] = np.clip(color+shade[:,:,None],0,255)
        dy,dx = np.gradient(height)
        normal[area] = np.stack([128-190*dx,128+190*dy,195+60*height,232+23*height],axis=2)
        spec[area] = (*values[3:5],0,values[5])
    for suffix,pixels in [('',rgb),('_n',normal),('_s',spec)]:
        Image.fromarray(pixels).save(ROOT/f'textures/item/prism{suffix}.png')


def part(mat,center,size,tint=-1,angle=0,axis='z',uv=None):
    tile=list(MATS).index(mat)
    u,v=tile%4*4,tile//4*4
    faces={}
    w,h,d=size
    for pair,dx,dy in [('north south',w,h),('east west',d,h),('up down',w,d)]:
        f={'texture':'#skin'}
        scale=3.95/max(dx,dy)
        rect=uv or [2-dx*scale/2,2-dy*scale/2,2+dx*scale/2,2+dy*scale/2]
        f['uv']=[round(z+(u if i%2==0 else v),4) for i,z in enumerate(rect)]
        if tint>=0:
            f['tintindex']=tint
        if mat in ('kyber','aqua','frost','core','lens','plasma'):
            f['forge_data']={'block_light':15}
        for face in pair.split():
            faces[face]=f
    result={'from':[round(x-a/2,4) for x,a in zip(center,size)],
            'to':[round(x+a/2,4) for x,a in zip(center,size)],'faces':faces}
    if mat in ('plasma','lens'):
        result['shade']=False
    if angle:
        result['rotation']=dict(origin=center,angle=angle,axis=axis)
    return result


def octant(x,y,z):
    # One interlocking corner of the luminous archive. The scene opens all eight separately.
    s=[x,y,z]
    parts=[part('core',[8+2.48*a for a in s],[4.94]*3)]
    for i in range(3):
        j,k=(i+1)%3,(i+2)%3
        def block(m,at,dims,rect=None):
            xyz=[8+at[(n-i)%3]*s[n] for n in range(3)]
            parts.append(part(m,xyz,[dims[(n-i)%3] for n in range(3)],uv=rect))
        # The outer edge of each cube face is a bronze frame with a pale gold return.
        left=s[0] if i!=0 else -s[2]
        up=s[1] if i!=1 else -s[2]
        def span(sign):
            return (2,3.96) if sign>0 else (.04,2)
        x0,x1=span(left*s[i] if i!=1 else left)
        y0,y1=span(-up if i!=1 else -up*s[i])
        block('kyber',(5.02,2.11,2.11),(.22,4.12,4.12),[x0,y0,x1,y1])
        block('gold',(4.65,4.65,2.05),(1.54,1.54,4.1))
        block('edge',(5.35,4.27,2.03),(.29,.32,4))
        block('goldleaf',(4.75,4.75,3.69),(1.61,1.61,.37))
        block('aqua',(5.15,.12,1.5),(.12,.19,2.96))
    parts.append(part('gold',[8+4.57*a for a in s],[2.04]*3))
    for i in range(3):
        parts.append(part('aqua',[8+(5.63 if i==n else 4.57)*a for n,a in enumerate(s)],
                          [.18 if i==n else .78 for n in range(3)]))
    return parts


def mask():
    """A Temple Guard's faceplate. Local +Z is forward and the neck is below the chin."""
    p=[]
    def add(m,x,y,z,w,h,d,t=-1,a=0,axis='z'):
        p.append(part(m,(8+x,y,z),(w,h,d),t,a,axis))

    add('carbon',0,8,7.3,13.75,13.15,1.9)
    add('porcelain',0,12.32,8.1,13.54,4.52,1.78)
    add('gold',0,14.5,8,13.36,.42,1.65)
    add('porcelain',0,14.87,8.05,10.78,.56,1.59)
    add('porcelain',0,5.08,8.08,11.42,6.75,1.82)
    add('carbon',0,9.33,8.74,12.64,2.94,1.28)
    for s in (-1,1):
        # Side catches wrap the temples. Two bisected plates form the recessed eye slit.
        add('beskar',s*6.85,9,6.18,.86,5.05,3.52)
        add('gold',s*7.14,9.3,6.06,.54,2.67,2.67,-1,45,'x')
        add('enamel',s*7.36,9.3,6.06,.34,1.93,1.93,2,45,'x')
        add('enamel',s*5.85,11.96,8.81,1.43,4.62,.73,3)
        add('gold',s*4.94,12.68,9.11,.38,3.64,.34)
        add('gold',s*3.41,10.72,9.44,6.7,1.69,.62,-1,s*22.5)
        add('porcelain',s*3.57,11.35,9.56,6.19,1.98,.68,-1,s*22.5)
        add('carbon',s*3.13,9.01,9.51,5.88,1.41,.61,-1,s*22.5)
        add('lens',s*3.12,9.02,9.83,4.32,.29,.17,0,s*22.5)
        add('porcelain',s*3.64,7.78,9.6,6.26,1.27,.68,-1,s*22.5)
        add('porcelain',s*5.27,5.74,8.69,2.57,6.85,1.47,-1,-s*22.5)
        add('gold',s*4.46,5.44,9.48,.59,6.89,.51,-1,-s*22.5)
        add('enamel',s*5.01,5.66,9.44,.62,6.87,.59,4,-s*22.5)
        add('enamel',s*3.22,4.21,9.03,1.56,5.63,.71,5,-s*22.5)
        add('porcelain',s*2.19,5.12,9.5,1.68,5.25,.98,-1,-s*22.5)
        add('gold',s*1.43,10.98,9.97,.47,7.37,.35,-1,-s*22.5)
        add('enamel',s*.99,11.95,10.04,.71,5.39,.31,6,-s*22.5)
        add('gold',s*1.24,4.55,10.03,.44,4.6,.69,-1,s*22.5)

    # Central keystone and the five slots of the voice filter.
    add('gold',0,13.66,9.69,2.42,2.42,1.49,-1,45)
    add('enamel',0,13.66,10.44,1.77,1.77,.44,1,45)
    add('plasma',0,13.66,10.69,.8,.8,.27,0,45)
    add('enamel',0,8.07,9.92,1.33,4.91,.72,7)
    add('gold',0,6.89,10.16,1.69,1.69,.64,-1,45)
    add('carbon',0,3.4,9.81,3.21,3.89,.98)
    for i in range(-2,3):
        add('beskar',i*.59,3.42,10.34,.25,3.08-.34*abs(i),.24)
    add('gold',0,1.65,9.71,3.54,.72,1.05)
    return p


def sabers(lit):
    """Crossed training sabers on a magnetic yoke. The worn version uses real blade effects."""
    p=[part('carbon',(8,4.43,6.43),(8.71,2.61,.93)),
       part('beskar',(8,4.43,7.06),(6.46,1.72,.62)),
       part('gold',(8,4.43,7.36),(2.31,2.31,.94),-1,45),
       part('enamel',(8,4.43,7.95),(1.82,1.82,.48),1,45),
       part('plasma',(8,4.43,8.21),(.77,.77,.16),0,45)]
    for s in (-1,1):
        # Distance measured along each blade from the intersection (8,8).
        def add(m,r,w,h,d,t=-1,z=0,x=0):
            pos=(8+s*(r+x)/2**.5,8+(r-x)/2**.5,8+s*.62+z)
            p.append(part(m,pos,(w,h,d),t,-s*45))
        add('beskar',-5.1,1.93,1.36,1.89,-1,-.37-s*.62)
        add('carbon',-6.05,1.46,5.93,1.52)
        add('enamel',-8.78,1.94,.73,1.86,2)
        add('beskar',-9.21,1.61,.32,1.56)
        add('gold',-8.29,1.78,.24,1.76)
        for i in range(4):
            add('beskar',-7.89+i*.49,1.58,.21,1.62)
        add('enamel',-5.37,1.74,1.42,1.74,3 if s>0 else 4)
        add('carbon',-5.17,.74,.93,.23,-1,.92)
        add('plasma',-5.04,.37,.42,.13,0,1.09)
        add('gold',-4.52,1.88,.33,1.89)
        add('beskar',-3.94,1.42,.94,1.47)
        add('carbon',-3.7,1.56,.23,1.6)
        add('enamel',-3.22,2,.69,2,5)
        add('gold',-2.88,2.09,.23,2.11)
        add('carbon',-2.64,1.4,.3,1.47)
        add('plasma',-2.55,1.19,.48,1.19,0)
        if lit:
            add('plasma',3.63,1.09,12.27,1.09,15)
            add('plasma',3.55,.55,12.18,1.12)
            add('plasma',9.8,.75,.31,.76,0)
    return p


def probe():
    """A repulsorlift probe with a central photoreceptor and three manipulator arms."""
    p=[]
    def add(m,x,y,z,w,h,d,t=-1,a=0,axis='z'):
        p.append(part(m,(8+x,y,z),(w,h,d),t,a,axis))
    # Three stepped octagonal hull sections.
    for m,y,w,h,t in [('carbon',7.33,7.28,1.37,-1),('enamel',8.28,10.75,.81,2),
                      ('carbon',9.96,10.4,2.67,-1),('beskar',11.5,9.44,.57,-1),
                      ('enamel',12,7.39,.75,3),('carbon',12.55,4.8,.43,-1)]:
        add(m,0,y,8,w,h,w*.412,t)
        add(m,0,y,8,w*.412,h-.02,w,t)
        for s in (-1,1):
            add(m,0,y,8,w,h-.04,w*.413,t,s*45,'y')
    for s in (-1,1):
        # Offset long-range antenna, armored side vanes, status lamps and pivot collars.
        h=2.94 if s<0 else 1.77
        add('carbon',s*2.67,12.42,7.8,.86,.91,.87)
        add('beskar',s*2.67,12.67+h*.5,7.8,.24,h,.24)
        add('plasma',s*2.67,12.63+h,7.8,.4,.4,.4,0)
        add('enamel',s*5.24,9.73,8,.64,2.25,3.43,4)
        add('beskar',s*5.52,9.78,8,.57,1.79,1.79,-1,45,'x')
        add('lens',s*5.89,9.78,8,.33,1.22,1.22,0,45,'x')
        add('beskar',s*3.46,10.08,11.89,2.78,1.94,.49,-1,s*45,'y')
        for j in (-1,0,1):
            add('plasma',s*(3.62+.43*j),10,12.09-.43*j,.34,.73,.29,0,s*45,'y')
        add('carbon',s*3.02,6.77,8,1.57,1.41,1.54)
        add('enamel',s*3.93,5.56,8,.87,3.38,1.15,5,s*45)
        add('beskar',s*5.02,4.34,8,1.67,1.68,1.58,-1,45)
        add('carbon',s*5.13,4.34,8.81,.96,.96,.25)
        add('carbon',s*4.57,3.02,8,.78,2.75,.91,-1,-s*22.5)
        add('enamel',s*4.04,1.88,8,.96,1.32,1.09,6,-s*22.5)
        add('beskar',s*3.55,1.02,8,.5,1.26,.62,-1,-s*45)
        add('beskar',s*4.41,1.02,8,.43,1.14,.64,-1,s*22.5)
    add('carbon',0,6.21,8,4.65,1.29,4.34)
    add('enamel',0,5.48,8,3.56,.56,3.59,7)
    add('plasma',0,5.15,8,2.86,.38,2.82,0)
    add('carbon',0,4.18,6.2,1.02,3.92,.96,-1,-22.5,'x')
    add('beskar',0,2.61,6.83,1.35,1.4,1.42)
    add('carbon',0,2.36,7.98,.77,.75,2.24)
    add('plasma',0,2.37,9.15,.51,.52,.32,0)
    # An octagonal steel bezel and a deep iris with a pinpoint reflection.
    for mat,w,z,depth,t in [('beskar',3.96,13.1,1.36,-1),('carbon',3.34,13.71,.92,-1),
                            ('enamel',2.75,14.18,.54,1),('lens',2.17,14.51,.47,15)]:
        for a in (0,45):
            add(mat,0,10.08,z,w,w*.416,depth,t,a)
            add(mat,0,10.08,z,w*.416,w,depth-.02,t,a)
    add('plasma',0,10.08,14.72,1.18,1.18,.23,0,45)
    add('plasma',-.32,10.41,14.85,.46,.46,.12)
    return p


def write(id,parts,view,scale):
    display={'gui':dict(rotation=view,scale=[scale]*3)}
    for side in ('right','left'):
        display['firstperson_'+side+'hand']=dict(rotation=[0,-24,0],translation=[1,2,0],scale=[.61]*3)
        display['thirdperson_'+side+'hand']=dict(rotation=[0,30,0],translation=[0,2,1],scale=[.52]*3)
    data=dict(textures={'skin':'pinnacleofpower:item/prism','particle':'#skin'},display=display,elements=parts)
    if id not in ('prismatic_holocron','prism_corner'):
        data['gui_light']='front'
    (ROOT/f'models/item/{id}.json').write_text(json.dumps(data,separators=(',',':'))+'\n')


if __name__=='__main__':
    atlas()
    signs=(-1,1)
    write('prismatic_holocron',sum([octant(x,y,z) for x in signs for y in signs for z in signs],[]),[28,38,0],.9)
    write('prism_corner',octant(1,1,1),[28,38,0],1)
    # Keep the registered item paths so saved stacks and worn rewards upgrade in place.
    write('prism_crown',mask(),[8,-15,0],.98)
    write('prism_wings',sabers(True),[0,0,0],1)
    write('prism_harness',sabers(False),[0,0,0],1)
    write('prism_wisp',probe(),[12,-20,0],.94)
