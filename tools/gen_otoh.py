"""Otoh Gunga, in lake coordinates with absolute Y. Run python tools/gen_otoh.py [preview]."""
from math import atan2, cos, hypot, pi, sin, sqrt
from pathlib import Path
import sys
from buildkit import Build, eye, orbit, show, view
from buildkit.plan import write_plan

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'build/buildkit/otoh'
DATA = ROOT / 'src/main/resources/data/pinnacleofpower'
RIB, COPPER, AGED = 'dark_prismarine', 'waxed_cut_copper', 'waxed_exposed_cut_copper'
LAMP, PEARL, COLD = 'ochre_froglight', 'pearlescent_froglight', 'sea_lantern'
WOOD, DARK, BONE = 'stripped_mangrove_wood', 'stripped_dark_oak_wood', 'smooth_sandstone'
GLASS = 'white_stained_glass'
# Center X,Z, deck Y and radius. The city steps down from the Moonpool to the gardens.
PODS = {
    'council': (0, 0, 28, 21), 'moonpool': (0, -42, 36, 12),
    'market': (49, 0, 33, 15), 'garden': (-48, 0, 21, 15), 'school': (0, 50, 24, 14),
    'inn': (49, -34, 26, 10), 'pottery': (49, 39, 39, 10),
    'nursery': (-48, -40, 31, 11), 'kitchen': (-48, 35, 26, 9),
    'loom': (81, 0, 29, 9), 'baths': (-80, 0, 25, 8),
    'west': (-29, 50, 18, 8), 'east': (30, 50, 29, 8),
    'library': (0, 82, 32, 9), 'watch': (-27, -42, 32, 6), 'tea': (27, -42, 40, 7),
}


def disc(radius):
    n = int(radius)
    for x in range(-n, n+1):
        for z in range(-n, n+1):
            d = hypot(x, z)
            if d <= radius:
                yield x, z, d, atan2(x, z)


def shell(b, r):
    # Carve a single sealed ellipsoid. A cell on a change of slope owns the
    # entire exposed riser, even when two adjacent rings differ by several blocks.
    h, depth = round(.9*r)+2, round(.65*r)+1
    bays = 12 if r >= 14 else 8 if r >= 9 else 6
    def ends(d):
        f = sqrt(max(0, 1-(d/(r+.46))**2))
        return round(2-depth*f), round(2+h*f)
    for x, z, d, a in disc(r+.45):
        lo, hi = ends(d)
        outer = max(hypot(abs(x)+1, z), hypot(x, abs(z)+1))
        near, far = ends(outer)
        for y in range(lo, hi+1):
            t = (y-2)/(h if y>=2 else depth)
            edge = y <= max(lo,near-1) or y >= min(hi,far+1) or outer>r+.45
            if not edge:
                b.set(x,y,z,'air' if y>0 else 'water')
                continue
            s = a*bays/(2*pi)
            arc = abs(s - round(s))
            rib = abs(arc - .25*sin(abs(t)*pi)) * 2*pi*max(d,1)/bays < (.78 if r>=12 else .62)
            mat = GLASS if y>0 else 'pink_stained_glass'
            if rib: mat = RIB
            if y in (-1,0): mat = COPPER if y==0 else RIB
            if d<r*.3: mat = LAMP if d>r*.21 else COPPER
            b.set(x,y,z,mat)
        if lo<=0 and hi>0:
            b.set(x,0,z,WOOD if d<r-1 else COPPER)
    for x,z,d,a in disc(r+1.5):
        if d<r-.5: continue
        b.set(x,0,z,COPPER if d<=r+.7 else RIB)
        b.set(x,-1,z,LAMP if abs(sin(a*bays))<.38 else AGED)


    # Stepped oculus, luminous lip and a suspended seal under the water-filled hull.
    for sign, y in ((1, 2+h), (-1, 2-depth)):
        for x,z,d,a in disc(r*.3+.5):
            if d > r*.23:
                b.set(x,y,z,COPPER)
                b.set(x,y+sign,z,RIB+'_slab[waterlogged=true'+(',type=top' if sign<0 else '')+']')
            elif d>r*.23-1:
                b.set(x,y,z,LAMP)
            else:
                b.set(x,y,z,'orange_stained_glass')
        b.set(0,y,0,RIB)
        b.set(0,y+sign,0,LAMP)
        b.set(0,y+2*sign,0,COPPER)
        b.set(0,y+3*sign,0,'lightning_rod[waterlogged=true,facing='+('up' if sign>0 else 'down')+']')
    # A flower of pale inlay flows into the four causeways. Glazed petals look into the hull.
    for x,z,d,a in disc(r-1):
        edge = abs(d - r*(.52+.19*cos(4*a)))
        mat = 'mangrove_planks'
        if d < r*.29 or d>r-3: mat = DARK
        if edge < 1.5 or abs(d-r*.3)<.7: mat = COPPER
        if edge < .55 or abs(d-r*.3)<.4: mat = BONE
        if abs(sin(4*a))*d<1.9 and d>r*.38 and d<r*.76: mat = AGED
        if abs(sin(4*a))*d<1.5 and d>r*.44 and d<r*.69: mat = LAMP
        if min(abs(x),abs(z))<2 and d>=r*.3: mat = 'stripped_acacia_wood'
        if d<r*.21: mat = 'light_blue_stained_glass'
        if d<=1: mat = PEARL
        if r-3.4<d<r-2 and abs(sin(a*bays/2))*d<2.5: mat = LAMP
        b.set(x,0,z,mat)
    # Lamps on concentric rings hang at different lengths to suggest a jellyfish bell.
    for i in range(bays):
        a = 2*pi*(i+.5)/bays
        x,z = round(r*.64*sin(a)),round(r*.64*cos(a))
        y = ends(hypot(x,z))[1]
        tip = min(y-2, 5 + i%2 + r//7)
        b.fill(x,tip,z,x,y-1,z,'chain')
        b.set(x,y-1,z,COPPER)
        b.set(x,tip,z,'lantern[hanging=true]')
        if r>=12:
            b.set(x,tip+1,z,PEARL if i%2 else LAMP)
            b.set(x,tip+2,z,RIB+'_slab[type=top]')


def council(b):
    # A central pearl levitates between the scalloped dais and an inverted crown.
    for x,z,d,a in disc(6.7):
        if d<4.6:
            b.set(x,1,z,RIB if d>3.5 else 'waxed_oxidized_cut_copper')
            if d<3.3: b.set(x,2,z,BONE if d<2.6 else LAMP)
            if d<2: b.set(x,3,z,COPPER)
        elif d<5.5: b.set(x,1,z,'dark_prismarine_slab')
        elif d<6.4: b.set(x,0,z,AGED)
    for y in range(4,10):
        for x,z,d,a in disc(sqrt(7.2-(y-6.5)**2)):
            b.set(x,y,z,PEARL if d<1.6 else 'pink_stained_glass')
    for x,z,d,a in disc(7):
        if 5.2<d<6.8:
            b.set(x,15,z,COPPER)
            b.set(x,14,z,LAMP if abs(sin(6*a))<.44 else RIB+'_slab[type=top]')
        if 2.8<d<4.35:
            b.set(x,13,z,AGED)
            b.set(x,12,z,PEARL if abs(sin(4*a))<.5 else COPPER+'_slab[type=top]')
    for facing in ('north','east','south','west'):
        f = b.frame(0,0,0,facing)
        f.fill(0,16,6,0,22,6,'chain')
        f.fill(0,14,4,0,22,4,'chain')
        for sign in (-1,1):
            # Curved benches with lecterns at the ends flank the public floor.
            for x in range(4,12):
                z = round(sqrt(13**2-x*x))
                f.set(sign*x,1,z,'mangrove_stairs[facing=south]')
                f.set(sign*x,1,z+1,RIB)
                f.set(sign*x,2,z+1,'waxed_cut_copper_slab')
            f.set(sign*4,1,10,'lectern[facing=north]')
            for x,z in [(5,16),(11,12)]:
                f.set(sign*x,1,z,COPPER)
                f.fill(sign*x,2,z,sign*x,4,z,'dark_prismarine')
                f.set(sign*x,5,z,LAMP)
                f.set(sign*x,6,z,'waxed_cut_copper_slab')
                f.set(sign*x,2,z+1,'flowering_azalea_leaves')
                f.set(sign*x,1,z+1,'moss_block')
            for z in (6,7,8):
                f.set(sign*16,1,z,'moss_block')
                f.set(sign*16,2,z,'flowering_azalea' if z%2 else 'azalea')
            f.set(sign*16,3,7,'flowering_azalea_leaves')


def pavilion(f, colour, stock):
    # A swooping striped canopy, lantern brackets and a stocked counter.
    for x in range(-3,4):
        height = 5 - abs(x)//2
        f.fill(x,height,-1,x,height,2,(colour if x%2 else 'white')+'_wool')
        f.set(x,height-1,2,'mangrove_slab[type=top]')
        if abs(x)==3:
            f.fill(x,1,0,x,3,0,'mangrove_fence')
            f.set(x,3,1,COPPER)
            f.set(x,2,1,'lantern[hanging=true]')
        else:
            f.set(x,1,1,'barrel[facing=south]' if x%2 else WOOD)
            f.set(x,1,-1,'mangrove_planks')
            f.set(x,2,-1,stock[(x+2)%len(stock)])
            if x%2==0: f.set(x,2,1,stock[(x+3)%len(stock)])


def planter(f, x, z, tall=True):
    f.set(x,1,z,'moss_block')
    if not tall:
        f.set(x,2,z,'flowering_azalea')
        return
    f.fill(x,2,z,x,4,z,'stripped_mangrove_log')
    for i,k,d,a in disc(1.5):
        f.set(x+i,5-int(d),z+k,'flowering_azalea_leaves' if (i+k)%2 else 'azalea_leaves')
    f.set(x,4,z+1,LAMP)


def chamber(b, role, r):
    if role == 'council':
        council(b)
        return
    if role in ('garden','nursery'):
        # Four tanks of living kelp. Keep their walls away from the walking lanes.
        for face in ('north','east','south','west'):
            f = b.frame(0,0,0,face)
            u = 6 if r>12 else 5
            for x,z,d,a in disc(3.5 if r>12 else 2.6):
                mx,mz = x+u, z+u
                f.set(mx,1,mz,COLD if d<1.5 else RIB)
                if d > (2.3 if r>12 else 1.4):
                    f.fill(mx,2,mz,mx,6,mz,'light_blue_stained_glass')
                    f.set(mx,7,mz,COPPER+'_slab')
                else:
                    f.fill(mx,2,mz,mx,6,mz,'water')
                    if (x-z)%2==0:
                        h = 3+(x+2*z)%4
                        f.fill(mx,2,mz,mx,h-1,mz,'kelp_plant')
                        f.set(mx,h,mz,'kelp[age=25]')
                    else:
                        f.set(mx,2,mz,('brain' if z%2 else 'bubble')+'_coral_block')
                        f.set(mx,3,mz,'sea_pickle[pickles=3]')
            if r>12:
                planter(f, 11, 5)
                planter(f, 5, 10, False)
        return
    if role == 'market':
        for face,cloth,goods in (
                ('north','orange',[LAMP,'potted_crimson_fungus','lantern','potted_azure_bluet']),
                ('east','cyan',['melon','sea_pickle[waterlogged=false,pickles=3]','pumpkin','flower_pot']),
                ('south','purple',['amethyst_block',PEARL,'potted_allium','lantern']),
                ('west','red',['blue_glazed_terracotta','potted_cactus','flower_pot','potted_bamboo'])):
            f = b.frame(0,0,0,face)
            pavilion(f.frame(7,0,8,'north'), cloth, goods)
            planter(f,-5,10)
        return
    if role == 'moonpool':
        for face in ('north','south','east','west'):
            f = b.frame(0,0,0,face)
            planter(f, 6, 6)
            f.fill(4,1,7,5,1,7,'dark_prismarine_stairs[facing=south]')
            f.set(7,1,5,'barrel')
            f.set(7,2,5,'lantern')
        return
    if role in ('school','library'):
        for face in ('north','east','south','west'):
            f = b.frame(0,0,0,face)
            k = 9 if role=='school' else 5
            for x in range(3,k):
                z = k+1-max(0,x-4)//2
                f.fill(x,1,z,x,3,z,'bookshelf')
                f.set(x,4,z,LAMP if x%3==0 else 'dark_oak_slab')
                f.set(x,1,z-2,'cartography_table' if x%2 else 'lectern[facing=south]')
            if role=='school':
                planter(f, 10, 4)
                for x in (-1,0,1):
                    f.set(x,1,6,'mangrove_stairs[facing=south]')
                    f.set(x,1,4,'dark_oak_slab[type=top]')
                f.set(0,2,4,'lantern')
        return
    # Smaller bubbles have workshops, tea rooms, guest quarters and lookout seats.
    craft = {'pottery': ['flower_pot','furnace','brick_slab','clay'],
             'kitchen': ['smoker','barrel','cauldron','crafting_table'],
             'loom': ['loom','barrel','loom','red_wool'],
             'baths': ['water_cauldron[level=3]','prismarine_bricks','water_cauldron[level=3]','sea_lantern'],
             'watch': ['cartography_table','barrel','bookshelf','lectern'],
             'inn': ['barrel','bookshelf','bookshelf','barrel'],
             'tea': ['smoker','barrel','barrel','cauldron']}
    for face in ('north','south'):
        f = b.frame(0,0,0,face)
        k = r-3
        # Leave a cross free in every chamber, including the through-rooms.
        for x in (-1,1):
            f.set(x*3,1,k,craft.get(role,['barrel']*4)[x+1])
            f.set(x*4,1,k-1,craft.get(role,['barrel']*4)[x+2])
            f.set(x*3,2,k,'lantern' if f.get(x*3,1,k) in ('barrel','bookshelf','loom','smoker') else 'air')
        if r>=8:
            planter(f,4,3,False)
            f.set(-3,1,2,'mangrove_stairs[facing=north]')
            f.set(-3,1,4,'mangrove_stairs[facing=south]')
            f.set(-3,1,3,'dark_oak_slab[type=top]')
            f.set(-3,2,3,'potted_blue_orchid' if face=='north' else 'lantern')
        if role in ('inn','east','west'):
            f.fill(3,1,1,5,1,1,'cyan_wool')
            f.set(5,2,1,'white_carpet')
            f.set(6,1,1,WOOD)
            f.set(6,2,1,PEARL)


def tube(b, start, end):
    x,z,y,r = PODS[start]
    X,Z,Y,R = PODS[end]
    face = 'east' if X>x else 'west' if X<x else 'south' if Z>z else 'north'
    assert x==X or z==Z
    f = b.frame(x,y,z,face)
    n = abs(X-x)+abs(Z-z)
    gap = n-r-R
    assert gap>=abs(Y-y)
    def level(i):
        return round((Y-y)*max(0,min(1,(i-r)/gap)))
    for i in range(r-2,n-R+3):
        h = level(i)
        ring = (i-r)%5==0 or i in (r-2,n-R+2)
        for u in range(-3,4):
            a = abs(u)
            top = h+6-(a>=2)
            frame = RIB if ring else GLASS
            f.set(u,h,i,WOOD if a<2 else COPPER if a==2 else RIB)
            if a==3:
                f.fill(u,h+1,i,u,top,i,frame)
                f.set(u,h+1,i,LAMP if ring else AGED)
            else:
                f.fill(u,h+1,i,u,top-1,i,'air')
                f.set(u,top,i,LAMP if ring and a==0 else frame)
                if a==2 and ring:
                    f.set(u,h+4,i,'waxed_cut_copper_stairs[half=top,facing='+('east' if u>0 else 'west')+']')
                if level(i+1)>h or level(i-1)>h:
                    f.set(u,h+1,i,('mangrove' if a<2 else 'waxed_cut_copper')+
                          '_stairs[facing='+('south' if level(i+1)>h else 'north')+']')


GATE = 'pinnacleofpower:bubble_gate'


def landing(b):
    # The Moonpool faces Theed. Swim straight through its illuminated arch.
    f = b.frame(0,36,-54,'north')
    for x in range(-5,6):
        a = abs(x)
        for z in range(-2,2):
            f.set(x,0,z,COPPER if a>=3 else LAMP if a==2 else RIB)
            f.fill(x,1,z,x,6,z,RIB)
            if a<=3:
                h = 5-max(0,a-1)
                f.fill(x,1,z,x,h,z,GATE if z==0 else 'air' if z<0 else 'water')
                f.set(x,h+1,z,LAMP if z==1 else COPPER)
            elif a==4:
                f.fill(x,1,z,x,4,z,LAMP if z==1 else COPPER)
    for a in (-1,1):
        for i in range(1,6):
            x,z = a*(4+i//2),i+1
            f.fill(-abs(x),0,z,abs(x),0,z,RIB)
            f.set(x,1,z,COPPER)
            f.set(x,2,z,LAMP)
    # A floating lily-shaped buoy and two beaded guide lines frame the descent.
    for x,z,d,a in disc(7):
        if 4<d<=5.6+.95*cos(6*a):
            b.set(x,62,z-58,RIB)
            b.set(x,63,z-58,LAMP if abs(sin(3*a))<.25 else COPPER+'_slab')
    for x in (-5,5):
        b.fill(x,37,-58,x,62,-58,'chain[waterlogged=true]')
        for y in range(39,63,5):
            b.set(x,y,-58,COLD)
        b.fill(x,63,-58,x,66,-58,RIB)
        b.set(x,67,-58,LAMP)
        b.set(x,68,-58,'lightning_rod')


def reef(city):
    # Great sea fans grow in the gaps between districts. The spreading feet
    # reach below the lowest possible lake bed. Never overwrite a city block.
    for i,(x,z,h,face) in enumerate((
            (-23,-23,22,'north'), (27,-22,18,'west'), (19,30,14,'north'), (-30,17,17,'east'),
            (68,-28,29,'west'), (-72,-40,25,'east'), (25,-64,24,'north'), (-28,-59,30,'south'),
            (72,27,24,'east'), (-70,43,26,'west'), (46,65,29,'south'), (-33,69,24,'north'),
            (60,54,18,'east'), (-84,-22,19,'north'), (-14,74,14,'west'))):
        f = city.frame(x,0,z,face)
        coral = ('bubble','tube','brain','fire')[i%4]
        def grow(u,y,w,s):
            assert f.get(u,y,w) in ('air','prismarine','dark_prismarine','tuff',COLD,
                                    coral+'_coral_block',coral+'_coral_fan'), (x,z,u,y,w)
            f.set(u,y,w,s)
        for u,w,d,a in disc(4.3):
            top = round((h-7)*max(0,1-d/4.8)**1.6)
            for y in range(-12,top+1):
                grow(u,y,w,'tuff' if y<2 else 'dark_prismarine' if y<h//3 else 'prismarine')
        # Branch pairs climb outwards along the current. Flat coral fans cap the tips.
        for y in range(h-7,h+1):
            grow(0,y,0,coral+'_coral_block')
        for sign in (-1,1):
            for j in range(3):
                tip = 7-2*j
                for u in range(1,tip+1):
                    y = h-8+2*j+u//2+(sign==1)
                    w = (u//3)*sign
                    grow(sign*(u-1),y,w,coral+'_coral_block')
                    grow(sign*u,y,w,coral+'_coral_block')
                    if u%3==0: grow(sign*u,y,w-sign,coral+'_coral_block')
                    if u==tip:
                        grow(sign*u,y+1,w,COLD)
                        grow(sign*u,y+2,w,coral+'_coral_fan')
        grow(0,h+1,0,COLD)
        grow(0,h+2,0,coral+'_coral_fan')


def assemble():
    city = Build('otoh')
    for role,(x,z,y,r) in PODS.items():
        room = city.frame(x,y,z)
        shell(room,r)
        chamber(room,role,r)
    for center, satellites in (
            ('council','moonpool market garden school'), ('moonpool','watch tea'),
            ('market','inn pottery loom'), ('garden','nursery kitchen baths'),
            ('school','east west library')):
        for end in satellites.split():
            tube(city, center, end)
    landing(city)
    reef(city)
    return city


def validate(b):
    # Unlike dry builds, all air must be explicit. Test against six-sided water,
    # including vertical risers in the bridge roofs, before compressing the plan.
    leaks = []
    for (x,y,z),s in b.cells.items():
        if s!='air': continue
        for p in ((x-1,y,z),(x+1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z-1),(x,y,z+1)):
            if b.cells.get(p,'water')=='water' and not (p[1]<y and p in b.cells):
                leaks.append(((x,y,z),p))
    assert not leaks, (len(leaks),leaks[:20])
    # Follow three-block-high pedestrian paths over the stairs to every district.
    def step(x,y,z):
        return (b.get(x,y-1,z) not in ('air','water') and
                all(b.cells.get((x,y+i,z))=='air' for i in range(3)))
    seen = set()
    queue = [(0,37,-53)]
    while queue:
        p = queue.pop()
        if p in seen or not step(*p): continue
        seen.add(p)
        x,y,z = p
        for i,j in ((1,0),(-1,0),(0,1),(0,-1)):
            for dy in (-1,0,1):
                queue.append((x+i,y+dy,z+j))
    residents = []
    for role,(x,z,y,r) in PODS.items():
        points = [(-2,-4),(2,3)] if r>=10 else [(0,2)]
        if role=='council': points = [(-2,-10),(3,-12),(-8,2),(9,-3),(1,10),(6,8)]
        if role=='moonpool': points = [(-3,-4),(2,-3),(0,5)]
        if role=='market': points = [(1,6),(6,1),(-7,-2),(-1,-6)]
        for dx,dz in points:
            p = x+dx,y+1,z+dz
            assert p in seen, (role,'unreachable',p,b.get(*p))
            residents.append(p)
    print(len(seen),'walkable blocks,',len(residents),'residents')
    return residents


def bake(b):
    import struct
    locals_ = validate(b)
    # Pick a sparse set of actual exterior lights for the client's bloom pass.
    lamps = []
    for (x,y,z),s in sorted(b.cells.items()):
        if s!=LAMP or y>62: continue
        if all((x+i,y+j,z+k) in b.cells for i,j,k in ((1,0,0),(-1,0,0),(0,0,1),(0,0,-1),(0,1,0),(0,-1,0))):
            continue
        if all((x-i)**2 + (y-j)**2 + (z-k)**2 >= 36 for i,j,k in lamps):
            lamps.append((x,y,z))
    print(len(lamps),'lamp anchors')
    with (DATA/'otoh.points').open('wb') as out:
        for points in (lamps,locals_):
            out.write(struct.pack('>H',len(points)))
            for p in points: out.write(struct.pack('>bbb',*p))
    # ColumnPlan elides air above the datum. Place that datum at the lake surface.
    plan = Build('otoh')
    plan.cells = {(x,y-62,z):s for (x,y,z),s in b.cells.items()}
    write_plan(plan,DATA/'otoh.plan.gz')


def preview(b):
    # Air and hull water are implicit in the preview. Export the entire lit skyline
    # without flood-filling several million cells of open lake in the room critic.
    from buildkit import nbt
    OUT.mkdir(parents=True,exist_ok=True)
    bounds = b.bounds()
    lo = bounds[:3]
    blocks, palette, ids = [], [], {}
    for p,s in b.solve().items():
        if s in ('air','water'): continue
        if s not in ids:
            from buildkit.build import parse
            name,props = parse(s)
            ids[s] = len(palette)
            palette.append({'Name': name if ':' in name else 'minecraft:'+name, 'Properties': props})
        blocks.append({'pos':[v-a for v,a in zip(p,lo)],'state':ids[s]})
    path = OUT/'city.nbt'
    nbt.write(path,{'size':[v-a+1 for v,a in zip(bounds[3:],lo)],'palette':palette,
                    'blocks':blocks,'entities':[],'DataVersion':3465})
    view.render(path, {
        'through the reef': eye(60,28,-102,at=(0,24,0),fov=65,day=.2,fog=350),
        'the shallows': {**orbit(bounds,213,22), 'light':'vanilla'},
        'moonpool': eye(0,41,-72,at=(0,38,-54),fov=75),
        'council': eye(-4,29,-16,at=(0,34,2)),
        'market': eye(49,34,-3,at=(56,36,8)),
        'farm': eye(-48,22,-10,at=(-45,24,0)),
        'school': eye(0,25,43,at=(6,26,55)),
        'bridge': eye(0,35,-28,at=(0,30,-17)),
        'reef': eye(-39,17,-39,at=(-21,17,-21),day=.25)
    },OUT,lo,size=(704,396))
    # Also run the critic and the placement verifier on a complete enclosed room.
    hall = Build('otoh_council')
    shell(hall,21)
    council(hall)
    show(hall, shots={'rise': orbit(hall.bounds(), 207, 8), 'aisle': eye(1,1,-15,at=(0,6,3))},
         size=(704,396))


if __name__=='__main__':
    city = assemble()
    if 'preview' in sys.argv:
        preview(city)
    else:
        bake(city)
