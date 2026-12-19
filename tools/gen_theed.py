"""Author the fixed Theed plan. Run with tools/buildkit on PYTHONPATH.
python tools/gen_theed.py preview draws the gate and a canal block. Without arguments bake the game resource.
Heights are relative to the upper terrace paving at Y 123.
"""
from math import hypot, sqrt, atan2, sin, floor
from pathlib import Path
import sys, gzip
from buildkit import Build, eye, orbit, show, view

ROOT = Path(__file__).resolve().parents[1]
view.OUT = ROOT/'build/buildkit'
stone, cream, rose = 'cut_sandstone', 'smooth_sandstone', 'white_terracotta'
ivory, shaft, trim = 'smooth_quartz', 'quartz_pillar', 'smooth_quartz_slab'
clay, bronze, jade = 'terracotta', 'waxed_cut_copper', 'waxed_oxidized_cut_copper'
shadow, light = 'dark_prismarine', 'ochre_froglight'
green, blooms = 'azalea_leaves', 'flowering_azalea_leaves'


def dome(b, cx, y, cz, r, h, roof=jade):
    for dx in range(-r,r+1):
        for dz in range(-r,r+1):
            d=hypot(dx,dz)
            if d>r+.32: continue
            x,z=cx+dx,cz+dz
            height=h*sqrt(1-(d/(r+.38))**2)
            ribs=abs(sin(atan2(dx,dz)*4))*d<.85
            tile=shadow if ribs or d>=r-.45 else roof
            b.fill(x,y,z,x,y+int(height),z,tile)
            if height%1>.48: b.set(x,y+int(height)+1,z,tile+'_slab')
    b.set(cx,y+h+1,cz,bronze)
    b.set(cx,y+h+2,cz,'lightning_rod')


def gate(b):
    # A massive paired abutment frames the outbound view to the lake.
    for x in range(-12,13):
        a=abs(x)
        spring=[15,15,14,14,13,12,10,8][a] if a<8 else 1
        for z in range(-3,4):
            for y in range(spring,20):
                m=rose if y<17 else cream
                if y in (17,19): m=stone
                if y<spring+2 and a<8: m=ivory
                if a>=8 and y<=3: m='mud_bricks' if y==1 else stone
                b.set(x,y,z,m)
        for s in (-1,1):
            if a<8:
                b.fill(x,spring,s*4,x,spring+1,s*4,ivory)
            if a in (8,12):
                b.fill(x,1,s*4,x,15,s*4,shaft)
            if a>=8:
                for y in (1,2,8,16): b.set(x,y,s*4,stone)
        b.fill(x,20,-4,x,20,4,ivory)
        b.fill(x,21,-3,x,21,3,cream)
    for sign in (-1,1):
        for s in (-1,1):
            x=sign*10
            b.fill(x,9,3*s,x,15,3*s,shadow)
            b.fill(x,10,3*s,x,13,3*s,light)
            for u in (-1,1):
                b.fill(x+u,9,4*s,x+u,13,4*s,'sandstone_wall')
                b.set(x+u,14,4*s,trim+'[type=top]')
            b.set(x,14,4*s,bronze)
            b.set(x,15,4*s,'chiseled_quartz_block')
            b.fill(x-2,8,5*s,x+2,8,5*s,trim)
            for u,length in enumerate([6,3,2,4,2] if sign*s>0 else [2,1,4,2,5]):
                b.fill(x-2+u,8-length,5*s,x-2+u,7,5*s,green)
                b.set(x-2+u,7,5*s,blooms)
            for z in (-2,2):
                b.fill(sign*13,1,z,sign*13,16,z,shaft)
                b.set(sign*13,17,z,trim)
        for y in (3,8,15,19):
            b.fill(sign*13,y,-3,sign*13,y,3,trim+'[type=top]')
        for y in range(5,15):
            b.set(sign*12,y,0,light if y in (6,11) else shadow)
        for z in (-1,1):
            b.fill(sign*13,9,z,sign*13,14,z,'sandstone_wall')
        for x in range(-12,13):
            b.set(x,18,sign*4,bronze if x%3==0 else 'smooth_sandstone_slab[type=top]')
            b.set(x,21,sign*4,trim)
            if abs(x)<=5:
                for y in range(22,25-abs(x)//2):
                    b.set(x,y,sign*3,stone)
                    b.set(x,y+1,sign*3,trim)
        for x in (-6,-4,-2,2,4,6):
            y={6:10,4:13,2:14}[abs(x)]
            b.set(x,y-1,4*sign,'quartz_stairs[half=top,facing='+('west' if x<0 else 'east')+']')
        for y,w in ((15,0),(16,1),(17,2),(18,1),(19,0)):
            b.fill(-w,y,5*sign,w,y,5*sign,ivory)
        b.set(0,17,5*sign,bronze)
        b.set(0,17,6*sign,'chiseled_quartz_block')
    for x in (-10,10):
        dome(b,x,22,0,3,3)


def villa(b,hue,h,roof):
    b.fill(-8,0,-8,8,0,8,'birch_planks')
    b.ring(-8,1,-8,8,h,8,hue)
    for side in ('east','west','north','south'):
        f=b.frame(0,0,0,side)
        for x in (-8,-3,3,8):
            f.fill(x,1,9,x,h,9,shaft)
        for x in (-5,0,5):
            for y in range(2,h-2,6):
                f.fill(x-1,y,8,x+1,y+2,8,'cyan_stained_glass')
        if side in ('north','south'): f.fill(-1,1,8,1,4,8,'air')
        for y in range(1,h-2,6):
            for x in (-5,0,5):
                for u in (-1,1):
                    f.set(x+u,y+3,9,'smooth_sandstone_stairs[half=top,facing='+('west' if u<0 else 'east')+']')
                    f.set(x+2*u,y+2,9,'dark_oak_trapdoor[open=true,facing=south]')
                f.set(x,y+4,9,'chiseled_sandstone')
                if x or y>1 or side in ('east','west'):
                    f.fill(x-1,y,9,x+1,y,9,trim)
            f.fill(-8,y+5,9,8,y+5,9,'smooth_sandstone_slab[type=top]')
            for x in (-8,-3,3,8):
                f.set(x,y,9,stone)
                f.set(x,y+4,9,stone)
        if side=='south':
            f.fill(-3,6,10,3,6,10,stone)
            f.fill(-3,7,10,3,7,10,'birch_fence')
            for x in (-3,3):
                f.set(x,7,10,blooms)
                f.set(x,8,10,green)
        if side=='south':
            for x in range(-4,5):
                color='orange' if hue==rose else 'cyan'
                f.fill(x,5,10,x,5,11,('white' if x%2 else color)+'_wool')
                f.set(x,4,12,('white' if x%2 else color)+'_wool')
            for x in (-4,4):
                f.fill(x,1,12,x,4,12,'dark_oak_fence')
        else:
            for x in (-5,5):
                f.fill(x-1,1,9,x+1,1,9,green)
                f.set(x,2,9,blooms)
    b.fill(-7,1,-7,-4,1,-7,'bookshelf')
    b.fill(-7,6,-7,7,6,7,'spruce_planks')
    for i in range(6):
        b.set(-6,i+1,i-4,'spruce_stairs[facing=south]')
        b.set(-6,6,i-4,'air' if i<5 else 'spruce_stairs[facing=south]')
        if i: b.fill(-6,1,i-4,-6,i,i-4,'spruce_planks')
    for y in (1,7):
        b.fill(-2,y,-4,2,y,4,'cyan_carpet' if hue==rose else 'red_carpet')
        for x in (-4,4):
            for z in (-4,4):
                b.fill(x,y+3,z,x,(6 if y==1 else h)-1,z,'chain')
                b.set(x,y+2,z,'lantern[hanging=true]')
        b.fill(7,y,-3,7,y+2,3,'bookshelf')
        b.fill(4,y,-2,4,y,2,'spruce_planks')
        b.set(4,y+1,2,'lantern')
        for z in (-2,0,2):
            b.set(3,y,z,'spruce_stairs[facing=west]')
        b.fill(-4,y,2,-3,y,4,'oak_slab[type=top]')
        b.set(-3,y+1,3,'lantern')
        b.fill(-4,y,5,-3,y,5,'spruce_stairs[facing=south]')
    b.fill(-9,h,-9,9,h,9,stone)
    b.fill(-9,h+1,-9,9,h+1,9,trim)
    if roof=='brick':
        for i in range(7):
            r=9-i
            b.fill(-r,h+1+i//2,-r,r,h+1+i//2,r,'bricks' if i%2 else 'brick_slab')
        b.fill(-3,h+4,-3,3,h+4,3,'brick_slab')
        b.fill(5,h+1,-4,6,h+5,-3,'mud_bricks')
        b.fill(5,h+6,-4,6,h+6,-3,trim)
    else:
        dome(b,0,h+1,0,8,5,roof)
    for x in (-5,5):
        b.fill(x-1,7,9,x+1,7,9,green)
        b.set(x+1,8,9,blooms)
        for y in (2,8):
            b.fill(x-1,y+2,7,x+1,y+2,7,'spruce_slab[type=top]')
    b.fill(-3,1,-6,-3,2,-6,'bookshelf')
    b.fill(-5,1,-6,-4,1,-6,'birch_slab[type=top]')


def preview():
    for name in ('solleu_gate','dyers_house','tile_house'):
        b=Build(name)
        if name=='solleu_gate': gate(b)
        elif name=='tile_house': villa(b,clay,12,'brick')
        else: villa(b,rose,12,jade)
        b.land(-17,-14,17,15,top=cream,depth=0)
        show(b,shots={'front':orbit(b.bounds(False),180,5),'side':orbit(b.bounds(False),213,22),
                      'walk':eye(0,1,5,at=(0,4,-5)), 'high':eye(-4,7,5,at=(3,9,-4))},quality='draft')


def tree(b,x,z,h=8):
    b.set(x,0,z,'rooted_dirt')
    for y in range(3,h+2):
        r=0 if y>h else 1 if y>=h-1 or y==3 else 2
        for i in range(-r,r+1):
            for j in range(-r,r+1):
                if abs(i)+abs(j)<=r+1:
                    b.set(x+i,y,z+j,'oak_leaves' if y>4 else green)
    b.fill(x,1,z,x,h-2,z,'stripped_dark_oak_log')
    for i,j in ((0,1),(1,0),(-1,0),(0,-1)):
        b.set(x+i,1,z+j,blooms if i else green)


def lamp(b,x,z):
    b.set(x,1,z,shadow)
    b.fill(x,2,z,x,4,z,'dark_oak_fence')
    b.set(x,5,z,light)
    b.set(x,6,z,'dark_prismarine_slab')


def bell(b,h):
    b.fill(-4,0,-4,4,0,4,cream)
    b.ring(-4,1,-4,4,h,4,clay)
    for face in ('north','east','west','south'):
        f=b.frame(0,0,0,face)
        for x in (-4,4):
            f.fill(x,1,5,x,h,5,'polished_granite')
            f.fill(x,h-4,5,x,h,5,shaft)
        for y in range(2,h-5,6):
            f.fill(-4,y-1,5,4,y-1,5,'brick_slab')
            for x in (-2,2):
                f.fill(x,y,4,x,y+2,4,'gray_stained_glass')
                f.set(x,y+3,5,'smooth_sandstone_slab[type=top]')
                f.set(x,y+1,4,light)
                f.set(x,y+1,3,'dark_oak_trapdoor[open=true,facing=north]')
        f.fill(-4,h-5,5,4,h-5,5,stone)
        f.fill(-3,h-4,4,3,h-1,4,'air')
        for x in (-2,2): f.fill(x,h-4,4,x,h-1,4,shaft)
        f.set(0,h-1,4,stone)
        f.fill(-1,1,4,1,4,4,'air')
    b.fill(-4,h-5,-4,4,h-5,4,stone)
    b.fill(-5,h,-5,5,h,5,ivory)
    b.fill(-1,h-3,-1,1,h-1,1,light)
    for x in range(-3,4):
        for z in range(-3,4):
            d=abs(x)+abs(z)
            b.set(x,0,z,light if d==0 else jade if d==2 else ivory if d<2 else stone)
            if abs(x)==abs(z)==3:
                b.fill(x,1,z,x,h-6,z,shaft)
                b.set(x,1,z,bronze)
            elif abs(x)==abs(z)==2:
                b.set(x,1,z,green)
                b.set(x,2,z,blooms)
    for y in range(6,h-5,6):
        b.ring(-3,y,-3,3,y,3,'stripped_spruce_log')
        b.ring(-2,y,-2,2,y,2,'spruce_slab[type=top]')
    b.fill(0,5,0,0,h-6,0,'chain')
    b.set(0,4,0,'lantern[hanging=true]')
    dome(b,0,h+1,0,5,6)


def garden(b,x,z):
    for i in range(-8,9):
        for j in range(-8,9):
            d=hypot(i,j)
            if d<=3.6:
                b.set(x+i,0,z+j,'sea_lantern' if d<1.6 else 'prismarine_bricks')
                b.set(x+i,1,z+j,'water' if d<2.7 else ivory)
            if min(abs(i),abs(j))>=4:
                b.set(x+i,0,z+j,'moss_block')
                if min(abs(i),abs(j))==4: b.set(x+i,1,z+j,green)
                elif (i+2*j)%4==0: b.set(x+i,1,z+j,'pink_tulip' if j>0 else 'poppy')
    b.fill(x,1,z,x,3,z,shaft)
    b.set(x,4,z,'water')
    for u,v in ((-6,-6),(6,6),(-6,6),(6,-6)): tree(b,x+u,z+v,8+u//3)


def basilica(b):
    # Musicians' court at the head of the promenade, with a vaulted shell behind the portico.
    for x in range(-20,21):
        for z in range(-20,21):
            d=hypot(x,z)
            if d<=19:
                b.fill(x,0,z,x,3,z,stone)
                b.set(x,3,z,ivory if int(d)%5==0 else cream)
            if 16.8<=d<=18.6 and not (abs(x)<6 and z>0):
                b.fill(x,4,z,x,17,z,rose)
                if abs(sin(atan2(z,x)*12))<.55:
                    b.fill(x,7,z,x,14,z,'light_gray_stained_glass')
                    b.set(x,6,z,light)
            if 18.6<d<=20:
                if abs(sin(atan2(z,x)*12))>.74 and (abs(x)>6 or z<0):
                    b.fill(x,1,z,x,17,z,shaft)
                b.set(x,18,z,stone)
                b.set(x,19,z,trim)
    dome(b,0,18,0,19,10,'waxed_weathered_cut_copper')
    b.fill(-12,0,14,12,3,24,cream)
    for i in range(6):
        b.fill(-10,0,30-i,10,i//2,30-i,ivory)
        b.fill(-10,1+i//2,30-i,10,1+i//2,30-i,trim if i%2==0 else ivory)
    for x in (-11,-7,-4,4,7,11):
        b.fill(x,4,22,x,16,22,shaft)
        for y in (4,16): b.fill(x-1,y,21,x+1,y,23,stone)
    for x in range(-13,14):
        h=22-abs(x)//3
        b.fill(x,17,14,x,h,23,rose)
        b.fill(x,17,24,x,17,24,stone)
        b.fill(x,h+1,14,x,h+1,24,ivory)
        b.set(x,h+2,24,'dark_prismarine_slab')
        if x%3==0: b.set(x,18,23,light)
    for i in range(-3,4):
        b.fill(-9,4,i*2-3,-4,4,i*2-3,'dark_oak_stairs[facing=south]')
        b.fill(4,4,i*2-3,9,4,i*2-3,'dark_oak_stairs[facing=south]')
    b.fill(-8,4,-15,8,4,-11,'dark_oak_planks')
    for x in range(-6,7):
        b.fill(x,5,-14,x,8+abs(x),-14,shaft if x%2 else bronze)
        b.set(x,5,-11,light if x%4==0 else 'dark_oak_slab')
    for x in (-3,3):
        b.fill(x,15,0,x,28,0,'chain')
        b.fill(x-1,14,-1,x+1,14,1,light)


def skiff(b, colour):
    for z in range(-5,6):
        a=abs(z)
        b.set(0,-1,z,'dark_oak_planks')
        if a>=4:
            b.set(0,0,z,'dark_oak_planks')
            if a==5: b.set(0,1,z,'dark_oak_slab')
        else:
            b.set(0,0,z,'spruce_slab' if z in (-2,1,3) else 'air')
            for x in (-1,1):
                b.set(x,-1,z,'dark_oak_planks')
                b.set(x,0,z,'dark_oak_slab')
                if z in (-3,0):
                    b.fill(x,1,z,x,2,z,'dark_oak_fence')
    for z in range(-3,1):
        b.fill(-1,3,z,1,3,z,colour if z%2 else 'white_wool')
    b.set(0,1,4,'lantern')


def market(b, colour):
    for x in range(-3,4):
        for z in range(-2,3):
            b.set(x,5 if abs(z)<2 else 4,z,colour if x%2 else 'white_wool')
    for x in (-3,3):
        for z in (-2,2):
            b.fill(x,1,z,x,3,z,'dark_oak_fence')
        b.set(x,3,0,'lantern[hanging=true]')
        b.set(x,4,0,'chain')
    b.fill(-2,1,2,2,1,2,'stripped_spruce_log[axis=x]')
    b.set(-2,2,2,'melon')
    b.set(-1,2,2,'pumpkin')
    b.set(2,2,2,'lantern')
    b.fill(-2,1,-2,-1,1,-2,'hay_block')


def promenade(b):
    # Gilded rays within a double border lead from the palace to the music steps.
    for z in range(-87,-35):
        for x in range(-6,7):
            a=abs(x)
            if a==6: b.set(x,0,z,shadow)
            if a==5: b.set(x,0,z,ivory)
            d=a+abs((z+7)%14-7)
            if d in (2,3,4):
                b.set(x,0,z,stone if d==3 else ivory)
            if d==0: b.set(x,0,z,bronze)
    for s in (-1,1):
        for z in (-75,-63,-50):
            x=s*9
            b.fill(x,1,z-2,x,1,z+2,green)
            b.fill(x-s,1,z-1,x-s,1,z+1,'spruce_stairs[facing='+('east' if s>0 else 'west')+']')
            for j in (-2,2):
                b.set(x,2,z+j,blooms)
                b.set(x-s,1,z+j,trim)
        for z in (-78,-49):
            b.fill(s*12,1,z,s*12,11,z,'dark_oak_fence')
            b.set(s*12,12,z,bronze)
            b.fill(s*12,11,z+1,s*12,11,z+4,'dark_oak_fence')
            for j in range(1,5):
                b.fill(s*12,5+abs(2-j),z+j,s*12,10,z+j,'cyan_wool' if j in (2,3) else 'blue_wool')
                b.set(s*12,6+abs(2-j),z+j,'yellow_wool')
        for a,z,colour in ((27,-78,'cyan_wool'),(28,-95,'red_wool'),(29,-110,'yellow_wool'),
                           (55,-21,'orange_wool'),(68,-109,'red_wool'),(81,-106,'cyan_wool'),
                           (119,-72,'yellow_wool')):
            market(b.frame(s*a,0,z,'east' if s<0 else 'west'),colour)
        for a,z in ((71,-121),(84,-97),(119,-60),(122,19),(27,-130),(34,-133),(128,-62),(36,-32),(34,-41)):
            tree(b,s*a,z,9+(a%4))
        for z in (-26,-54,-82):
            for a in (86,90):
                if (z==-54)==(a==90): continue
                skiff(b.frame(s*a,0,z), 'red_wool' if s==1 else 'cyan_wool')
        for z in (-72,-43,-15,11):
            for a in range(84,93):
                x=s*a
                for j in range(-2,3):
                    b.set(x,1,z+j,trim if a in (84,92) else stone)
                    if abs(j)==2 and 84<a<92:
                        b.set(x,2,z+j,trim if a%2 else 'sandstone_wall')
                        if a==88: b.set(x,3,z+j,'lantern')
        # Orchards close the hard line between the city edge and the hills.
        for a,z in ((62,-131),(52,-136),(72,-125),(94,-109),(101,-101),(109,-97),(117,-86),
                    (22,-142),(11,-147),(135,-58),(141,-46),(144,-21),(145,1),(143,18)):
            tree(b,s*a,z,8+(a%5))
    for x in (-10,10):
        for z in (-12,1):
            b.fill(x,1,z,x,2,z,stone)
            b.fill(x,3,z,x,7,z,shaft)
            b.set(x,8,z,light)
            b.set(x,9,z,trim)
            for i in (-1,1):
                b.set(x+i,1,z,green)
                b.set(x,1,z+i,blooms)
    for z in (-24,12):
        for x in (-8,8):
            b.fill(x-2,1,z,x+2,1,z,'dark_oak_stairs[facing='+('south' if z>0 else 'north')+']')
            for i in (-3,3):
                b.set(x+i,1,z,bronze)
                b.set(x+i,2,z,'lantern')


def assemble():
    b=Build('upper_theed')
    def place(shape,x,z,*args):
        piece=Build(shape.__name__)
        shape(piece,*args)
        for (i,y,j),mat in piece.cells.items():
            b.set(x+i,y,z+j,mat)

    # Bridge foundations go down into the lake rather than hovering above the gorge.
    for sign in (-1,1):
        for a in range(7,14):
            for z in range(70,79):
                if a==13 and z in (70,78): continue
                b.fill(sign*a,-67,z,sign*a,-48,z,'mud_bricks')
                b.fill(sign*a,-47,z,sign*a,0,z,stone if a in (8,12) else cream)
                for y in (-47,-16,-4,0): b.set(sign*a,y,z,ivory)
        for z in (34,51,68,81):
            tree(b,sign*6,z,7 if z!=51 else 9)
        for z in (38,55,84): lamp(b,sign*6,z)
    place(gate,0,74)

    # Paved streets stop outside entire parcels. No building is cropped by this outline.
    for x in range(-144,145):
        for z in range(-142,31):
            a=abs(x)
            if hypot(x,z+6)>148 or (z>-40 and a<56) or (a>50 and z>24): continue
            tile=cream
            if a in (7,10,55,83,93,120) or z in (-44,-16,-74,-100): tile=stone
            elif a in (8,54) or z in (-43,-15,-73): tile=ivory
            elif a>135 or z< -133: tile='grass_block'
            b.set(x,0,z,tile)

    for sign in (-1,1):
        def lot(x,z,kind):
            x*=sign
            if kind=='g': garden(b,x,z)
            elif kind=='t': place(bell,x,z,24 if x+z>0 else 30)
            else:
                wall,roof,height={'c':(clay,'brick',12),'w':(cream,jade,12),'p':(rose,'waxed_weathered_cut_copper',12),
                                  'r':(rose,'brick',12),'s':(stone,shadow,12),'l':(cream,'brick',12)}[kind]
                place(villa,x,z,wall,height,roof)
        rows=[
            (69,[-94,-66,-36,-7,17],'twpgc' if sign>0 else 'crstw'),
            (106,[-82,-55,-28,0,23],'rpctw' if sign>0 else 'tgslr'),
            (131,[-49,-22,6],'gtp' if sign>0 else 'wct'),
            (40,[-117,-88,-58],'crw' if sign>0 else 'pst'),
            (21,[-60],'t' if sign>0 else 'g')]
        for x,zs,kinds in rows:
            for z,key in zip(zs,kinds): lot(x,z,key)
        for z in range(-90,22):
            cross=any(abs(z-j)<=2 for j in (-72,-43,-15,11))
            for a in range(84,93):
                x=sign*a
                b.set(x,-3,z,'prismarine_bricks')
                if a in (84,92) or z in (-90,21):
                    b.fill(x,-2,z,x,0,z,stone)
                    if not cross: b.set(x,1,z,trim)
                else:
                    b.fill(x,-2,z,x,-1,z,'water')
                    b.set(x,0,z,ivory if cross else 'air')
                    if cross and z in (-74,-70,-45,-41,-17,-13,9,13): b.set(x,1,z,trim)
        for z in (-86,-60,-32,-6,18):
            tree(b,sign*81,z)
            tree(b,sign*95,z+2,7)
        for z in (-76,-69,-47,-39,-19,-11,7,15):
            lamp(b,sign*83,z)
            lamp(b,sign*93,z)
        for z in (-82,-69,-57,-44,-36):
            tree(b,sign*10,z,8+z%3)
            lamp(b,sign*7,z+3)
        for z in (-126,-110,-92,-77,-64,-51):
            tree(b,sign*54,z)
        for z in (-40,-21,0,17): tree(b,sign*119,z)
    place(basilica,0,-118)
    promenade(b)
    return b


def bake():
    import struct
    cells=assemble().solve()
    states=sorted(set(cells.values()))
    index={s:i for i,s in enumerate(states)}
    path=ROOT/'src/main/resources/data/pinnacleofpower/theed.plan.gz'
    with path.open('wb') as out, gzip.GzipFile(fileobj=out,mode='wb',mtime=0) as stream:
        def put(fmt,*values): stream.write(struct.pack('>'+fmt,*values))
        put('H',len(states))
        for state in states:
            put('H',len(state))
            stream.write(state.encode('ascii'))
        put('i',len(cells))
        for (x,y,z),state in sorted(cells.items()):
            put('hbhH',x,y,z,index[state])
    print(len(cells),'blocks;',len(states),'states')


if __name__=='__main__':
    if 'preview' in sys.argv: preview()
    else: bake()
