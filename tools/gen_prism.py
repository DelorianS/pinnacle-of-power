"""Prism Vigil. Run python tools/gen_prism.py to rebuild all six models and the LabPBR atlas."""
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
        if mat in ('kyber','aqua','frost','core'):
            f['forge_data']={'block_light':15}
        for face in pair.split():
            faces[face]=f
    result={'from':[round(x-a/2,4) for x,a in zip(center,size)],
            'to':[round(x+a/2,4) for x,a in zip(center,size)],'faces':faces}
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


def crown():
    p=[]
    for side in (-1,1):
        p += [part('gold',(8,6.4,8+side*5),(7.6,1.15,1.1)),
              part('gold',(8+side*5,6.4,8),(1.1,1.15,7.6)),
              part('frost',(8,6.38,8+side*5.57),(7.1,.34,.13),0)]
        for back in (-1,1):
            p.append(part('edge',(8+side*4.35,6.4,8+back*4.35),(1.24,1.33,2.42),-1,45*side*back,'y'))
        for i in range(3):
            h=3.8-i*.7
            p += [part('goldleaf',(8+side*5,6.35+h/2,5+i*3),(.8,h,1.35)),
                  part('engraved',(8+side*5,6.9+h/2,5+i*3),(1,h,1.18),2+i),
                  part('frost',(8+side*5,7+h,5+i*3),(.84,1.1,.84),0,45)]
        for i in (1,2):
            x=8+side*i*1.71
            p += [part('gold',(x,7.44,13),(1.36,3.1,1.3),-1,side*22.5),
                  part('enamel',(x-side*.36,8.5,13),(1.11,4.25-i*.82,1.06),5+i,side*22.5),
                  part('frost',(x,7.85,13.65),(.72,.72,.32),0,45)]
    p += [part('gold',(8,8.6,13),(1.1,5.4,1.15)),part('edge',(8,8.4,13.45),(3.1,3.1,.85),-1,45),
          part('enamel',(8,8.4,13.9),(2.57,2.57,.5),1,45),part('frost',(8,8.4,14.2),(1.7,1.7,.42),0,45),
          part('engraved',(8,11.1,13),(1.6,1.6,1.35),9,45),part('frost',(8,12.2,13),(.76,.76,.7),0,45)]
    return p


def wing(s):
    p=[]
    def add(m,x,y,z,w,h,d,t=-1,a=0):
        p.append(part(m,(8+s*x,y,z),(w,h,d),t,s*a))
    add('gold',.93,8,8,1.86,1.7,1)
    add('gold',3,9.45,8,5.5,1.25,1,-1,45)
    add('edge',5.91,11.7,8,3.21,.85,.92,-1,22.5)
    for i in range(5):
        x,y=2.4+i*1.02,5.15+i*1.32
        length=5.3-i*.54
        add('goldleaf',x,y+.32,8,1,length+.25,.68,-1,22.5)
        add('enamel',x+.1,y,8,.76,length,1,2+i,22.5)
        add('frost',x+.73-i*.12,y-length*.43,8,.55,1.24,1.03,0,22.5)
        add('engraved',x-.56,y+1.47,8,1,2.28,1.23,8+i,22.5)
        add('edge',x-.56,y+1.53,8,1.06,.3,1.3,-1,22.5)
    add('frost',3.16,9.68,8,.48,5.75,1.29,0,-45)
    add('enamel',6.64,12.31,8,2.7,.88,.75,1,45)
    add('frost',7.23,12.88,8,1.36,.32,.92,0,45)
    add('gold',1.35,7.65,8,1.83,1.83,1.42,-1,45)
    add('frost',1.35,7.65,8,1.23,1.23,1.52,0,45)
    return p


def wisp():
    # A small floating deep-space ray with a split, swept tail.
    p=[part('night',(8,8,9),(5.65,3.8,5.6)),part('gold',(8,8,8),(6.15,4.24,1.44)),
       part('engraved',(8,10,8.94),(4.58,1.35,4.55),1),part('gold',(8,10.6,8.94),(2.1,.64,2.1),-1,45,'y'),
       part('frost',(8,10.89,8.94),(1.46,.68,1.46),0,45,'y'),part('edge',(8,7,11.7),(1.3,.9,.78),-1,45)]
    for s in (-1,1):
        p += [part('frost',(8+s*1.53,8.36,11.84),(1,1.54,.36),0,-22.5*s),
              part('gold',(8+s*2.18,10.09,9.9),(1.15,2.33,1.53),-1,-22.5*s),
              part('enamel',(8+s*2.7,10.96,9.9),(.82,2.44,1.26),3,-22.5*s),
              part('goldleaf',(8+s*1.66,7.72,4.81),(1.48,.85,5),-1,-22.5*s,'y'),
              part('frost',(8+s*2.51,7.67,2.67),(1,.93,3.9),0,-22.5*s,'y')]
        for i in range(4):
            x=8+s*(3.1+i*1.02)
            p += [part('enamel',(x,8+i*.41,7.52-i*.55),(1.18,1.3,6-i*.8),4+i,-22.5*s,'y'),
                  part('edge',(x,8+i*.41,9.6-i*.93),(1.38,1.46,.75),-1,-22.5*s,'y'),
                  part('frost',(x,8+i*.41,8.46-i*.86),(1.21,1.36,.56),0,-22.5*s,'y')]
    return p


def write(id,parts,view,scale):
    display={'gui':dict(rotation=view,scale=[scale]*3)}
    for side in ('right','left'):
        display['firstperson_'+side+'hand']=dict(rotation=[0,-24,0],translation=[1,2,0],scale=[.61]*3)
        display['thirdperson_'+side+'hand']=dict(rotation=[0,30,0],translation=[0,2,1],scale=[.52]*3)
    data=dict(textures={'skin':'pinnacleofpower:item/prism','particle':'#skin'},display=display,elements=parts)
    (ROOT/f'models/item/{id}.json').write_text(json.dumps(data,separators=(',',':'))+'\n')


if __name__=='__main__':
    atlas()
    signs=(-1,1)
    write('prismatic_holocron',sum([octant(x,y,z) for x in signs for y in signs for z in signs],[]),[28,38,0],.9)
    write('prism_corner',octant(1,1,1),[28,38,0],1)
    write('prism_crown',crown(),[24,-20,0],1.07)
    write('prism_wings',wing(1)+wing(-1),[8,0,0],.97)
    write('prism_wing',wing(1),[8,0,0],1)
    write('prism_wisp',wisp(),[25,-25,0],1.06)
