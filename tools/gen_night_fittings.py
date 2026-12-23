"""Original Night Line fixtures. Run python tools/gen_night_fittings.py before gen_night_bazaar.py."""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

RES = Path(__file__).resolve().parents[1]/'src/main/resources'
ID = 'pinnacleofpower:'
ART = RES/'assets/pinnacleofpower'
MARKS = ['coupler', 'rootlight', 'skyport', 'noodle', 'curio']
COLORS = ['#ff9e36', '#74ffa0', '#46ebff', '#ff525b', '#e48bff']


def icon(i, d):
    def stroke(*points, width=3):
        d.line(points, 255, width, joint='curve')
    if i == 0:
        # A coil and its terminal lugs.
        stroke((11,32),(18,32),(22,20),(27,44),(32,20),(37,44),(42,20),(46,32),(53,32))
        for x in (12,52): d.ellipse((x-3,29,x+3,35),255)
    elif i == 1:
        stroke((32,51),(32,30),(19,19))
        stroke((32,39),(46,24))
        d.polygon([(32,32),(33,21),(28,16),(13,12),(16,25),(22,32)],outline=255,width=3)
        d.polygon([(32,41),(43,40),(50,32),(52,18),(39,21),(32,29)],outline=255,width=3)
    elif i == 2:
        d.ellipse((17,17,47,47),outline=255,width=3)
        stroke((9,36),(9,44),(22,43),(46,32),(55,23),(50,20))
        d.ellipse((31,23,36,28),fill=255)
    elif i == 3:
        d.arc((12,19,52,49),0,180,255,4)
        stroke((11,33),(53,33))
        stroke((24,51),(40,51))
        for x in (22,32,42): stroke((x,27),(x+2,22),(x-2,17),(x,12))
    else:
        stroke((32,10),(48,26),(32,53),(16,26),(32,10))
        stroke((32,11),(25,26),(32,51),(39,26),(32,11),width=2)
        stroke((16,26),(48,26),width=2)


def atlas():
    rng = np.random.default_rng(5738)
    y,x = np.indices((64,64))
    rim = np.minimum.reduce([x,y,63-x,63-y])
    rgb = np.zeros((256,256,3))
    spec = np.zeros((256,256,4))
    for k in range(16):
        metal = [(40,51,64),(136,150,155),(158,82,44),(71,79,83)][k%4]
        a = np.full((64,64,3),metal,float)
        a += (rng.normal(0,3,(64,64)) + rng.normal(0,3,(64,1)) + 13*np.cos(x/9))[...,None]
        a[rim==0] *= .35
        a[rim==1] += 30
        for u in (5,58):
            for v in (5,58):
                a[(x-u)**2+(y-v)**2<=5] *= .3
                a[(x-u)**2+(y-v+1)**2<=2] += 62
        lum = np.zeros((64,64))
        if k in (4,5):
            a[:] = (77,214,251) if k==4 else (255,166,60)
            a += (36*np.cos((x-32)/20)+25*(y%12<9))[...,None]
            lum[:] = 210
        if k==6:
            r = np.hypot(x-31.5,y-31.5)
            phi = np.arctan2(y-31.5,x-31.5)
            a[r<30] = [20,24,30]
            a[(r>26)&(r<28)] = [216,126,58]
            blades = ((phi*5/np.pi+r*.018)%1)
            fan = (r<25)&(blades<.72)
            a[fan] = (54+88*blades[fan,None])*np.array([.88,.95,1])
            a[r<10] = [26,35,41]
            a[r<6] = [254,162,56]
            lum[r<6] = 185
        if k==7:
            a[rim>3] = [7,27,42]
            a[(rim>4)&((x%8==0)|(y%8==0))] = [12,55,70]
            r = np.hypot(x-26,y-29)
            for radius in (7,13,19):
                a[abs(r-radius)<.7] = [60,177,193]
            for u,v in ((26,29),(33,40),(9,23),(45,32),(39,29)):
                star = (x-u)**2+(y-v)**2<=4
                a[star] = [177,255,254]
                lum[star] = 240
            for v in range(9,52,5):
                a[v:v+2,51:58] = [251,184,78] if v%2 else [59,208,249]
            lum[rim>3] = np.maximum(85,lum[rim>3])
        if 8<=k<=12:
            mask = Image.new('L',(64,64))
            d = ImageDraw.Draw(mask)
            icon(k-8,d)
            d.rounded_rectangle((3,3,60,60),radius=9,outline=195,width=2)
            color = np.array(list(bytes.fromhex(COLORS[k-8][1:])))
            glow = np.asarray(mask.filter(ImageFilter.GaussianBlur(3)))/255.
            a = [6,12,21]+(glow*.78+np.asarray(mask)/255.)[...,None]*color
            lum = np.asarray(mask)*.84+glow*28
        if k==13:
            a[rim>3] = [23,29,39]
            belt=(y>20)&(y<43)&(rim>4)
            a[belt&((x+y//2)%20<10)] = [224,148,42]
            for v in (9,50):
                a[v:v+4,8:56]=[151,225,245]
                lum[v:v+4,8:56]=174
        if k==14:
            for v in range(7,56,8):
                a[v:v+6,7:57] = [15,22,28]
                a[v:v+1,7:57] = [162,169,170]
                a[v+3:v+5,10:54] = [185,84,35]
                lum[v+3:v+5,10:54] = 100
        if k==15:
            for u in range(7,56,10):
                a[7:58,u:u+5]=[41,23,20]
                a[7:58,u:u+1]=[230,160,94]
        sl = np.s_[64*(k//4):64*(k//4+1),64*(k%4):64*(k%4+1)]
        rgb[sl] = np.clip(a,0,255)
        spec[sl] = [179 if k<4 else 146, 245 if k<4 else 46, 0, 255]
        spec[sl][lum>0,3] = np.minimum(254,lum[lum>0])
    dy,dx = np.gradient(rgb.mean(-1))
    normal = np.stack([128-.55*dx,128-.55*dy,224+.15*rgb.mean(-1),np.full_like(dx,255)],axis=-1)
    for suffix,data in (('',rgb),('_n',normal),('_s',spec)):
        Image.fromarray(np.clip(data,0,255).astype('uint8')).save(ART/f'textures/block/night_fittings{suffix}.png')


def box(a,b,side,cap=None):
    def face(tile):
        u,v=4*(tile%4),4*(tile//4)
        return {'texture':'#skin','uv':[u,v,u+4,v+4]}
    return {'from':a,'to':b,'faces':{f:face(cap if cap is not None and f in ('up','down') else side)
            for f in ('north','west','east','south','up','down')}}


def write(path,obj):
    path.parent.mkdir(exist_ok=True,parents=True)
    path.write_text(json.dumps(obj,indent=1)+'\n')


def fixture(name, parts, pillar=False):
    model = ID+'block/night/'+name
    skin = ID+'block/night_fittings'
    write(ART/f'models/block/night/{name}.json', {'parent':'minecraft:block/block','textures':{'particle':skin,'skin':skin},'elements':parts})
    variants = {'':{'model':model}}
    if pillar:
        variants = {'axis=y':{'model':model},'axis=z':{'model':model,'x':90},'axis=x':{'model':model,'x':90,'y':90}}
    write(ART/f'blockstates/{name}.json',{'variants':variants})
    write(ART/f'models/item/{name}.json',{'parent':model})
    loot = RES/'data/pinnacleofpower/loot_tables/blocks'
    write(loot/f'{name}.json',json.loads((loot/'air_duct.json').read_text().replace('air_duct',name)))


def fittings():
    for i,name in enumerate(MARKS):
        fixture(name+'_beacon',[box((1,1,1),(15,15,15),8+i,0),
            box((0,0,0),(16,1,16),2,0),box((0,15,0),(16,16,16),2,0)])
    fixture('route_lamp',[box((0,0,0),(16,16,16),3,13)])
    fixture('dispatch_scope',[box((0,0,0),(16,2,16),2),box((1,2,1),(15,14,15),7,0),
                              box((0,14,0),(16,16,16),1,7)])
    fixture('exhaust_rotor',[box((0,0,0),(16,16,16),6,14)])
    fixture('coolant_bundle',[box((1,0,2),(8,16,9),2),box((8,0,2),(15,16,9),1),
                              box((2,0,9),(7,16,14),1),box((9,0,9),(14,16,14),15),
                              box((0,3,1),(16,5,15),0),box((0,11,1),(16,13,15),0)],True)
    fixture('flux_spool',[box((3,1,3),(13,15,13),4)]+
            [box((1,y,1),(15,y+2,15),2 if y in (0,14) else 0,3) for y in (0,4,7,10,14)],True)
    fixture('bazaar_lantern',[box((3,2,3),(13,13,13),5),box((2,0,2),(14,2,14),2,5),
              box((1,13,1),(15,15,15),15,0),box((5,15,5),(11,16,11),0)]+
              [box((x,2,z),(x+2,13,z+2),0) for x in (2,12) for z in (2,12)])


if __name__=='__main__':
    atlas()
    fittings()
