"""Night Line. Run python tools/gen_night_bazaar.py [export] [--mods PROFILE_MODS_FOLDER].

Each optional solid block travels with its local fallback in the NBT palette. No profile
assets are copied into the mod. Keep the original underworld/*.nbt as the save baseline.
"""
import math
from buildkit import nbt, blocks
from gen_night_fittings import MARKS
import sys
from pathlib import Path
from buildkit import Build, eye, show

MOD = 'pinnacleofpower:'
DARK, STEEL, GOLD, RIB, LIGHT, AMBER, ICE, PINK, CYAN, FIRE = [
    MOD + name for name in ('dark_panel', 'titanium_panel', 'gold_panel', 'corrugated_panel',
                            'deck_light', 'amber_windows', 'ice_windows', 'pink_sign', 'cyan_sign', 'orange_sign')]
COPPER = 'waxed_cut_copper'
TILE = 'polished_deepslate'
TREAD = 'polished_deepslate_slab'
BLACK = 'polished_blackstone'
CREAM = 'smooth_quartz'
DUCT = MOD+'air_duct[axis={}]'
ACCENTS = [COPPER, 'dark_prismarine', 'blue_concrete', 'red_concrete', 'purple_concrete']
SIGNS = [FIRE, CYAN, CYAN, FIRE, PINK]


BEACONS = [MOD+name+'_beacon' for name in MARKS]
PIPES = MOD+'coolant_bundle[axis={}]'
SPOOL = MOD+'flux_spool[axis={}]'
SCOPE, ROTOR, LANTERN, ROUTE = [MOD+s for s in ('dispatch_scope','exhaust_rotor','bazaar_lantern','route_lamp')]
FACTORY, PLATE, DEEP, BRASS, RED = ['ad_astra:'+s for s in
    ('steel_factory_block','encased_steel_block','ostrum_factory_block','desh_panel','calorite_panel')]
BAYS, PIER, CRATE, GRATE, BAR = ['star_wars_expansion:'+s for s in
    ('modern_bookshelf','modern_pillar','modern_crate','grid_metal_block','cantina_light')]
SAND, BASALT = 'swplanets:tatooine_stone','swplanets:mustafar_stone'
SUBSTITUTES = {FACTORY: RIB, PLATE: STEEL, DEEP: DARK, BRASS: COPPER, RED: 'red_terracotta',
               BAYS: MOD+'archive_light', PIER: RIB, CRATE: MOD+'worn_panel', GRATE: RIB, BAR: AMBER,
               SAND: 'smooth_sandstone', BASALT: 'polished_blackstone'}


def hall(b, i):
    # Keep light wells over the outer grid, solid roof only under the tower cores.
    trim = ACCENTS[i]
    b.fill(-24,0,3,23,0,42,TILE)
    for x in range(-24,24):
        if abs(x)<=19:
            b.fill(x,1,3,x,15,3,DARK)
            b.fill(x,1,42,x,15,42,DARK)
            b.fill(x,15,3,x,15,19,TILE)
            b.fill(x,15,29,x,15,42,TILE)
        for z in (15,30):
            b.set(x,0,z,trim)
        if abs(x)<=10:
            b.fill(x,0,4,x,0,12,BLACK)
    for x in (-17,17):
        for z in (16,29):
            b.fill(x-1,1,z-1,x+1,2,z+1,DARK)
            b.fill(x,2,z,x,12,z,PIER)
        for y in range(9,15):
            b.fill(x-1,y,16,x+1,y,16+y-9,DARK)
            b.fill(x-1,y,29,x+1,y,29-y+9,DARK)
        b.fill(x-1,14,3,x+1,15,42,DARK)


def rail(b):
    for x in range(-24,24):
        b.fill(x,0,19,x,0,26,DARK)
        for z in (21,24):
            b.set(x,0,z,ROUTE if x%9==0 else PLATE)
        for z in (20,25):
            b.set(x,0,z,CYAN if abs(x)<2 else GOLD if abs(x)<10 else BLACK)

    for z in (19,26):
        b.fill(-24,10,z,23,10,z,PIPES.format('x'))


def bridge(b):
    for z in range(12,34):
        h=min(z-11,34-z,6)
        b.fill(-2,h,z,2,h,z,DARK if 18<=z<=27 else
               'polished_deepslate_stairs[facing='+('south' if z<18 else 'north')+']')
        for x in (-3,3):
            b.set(x,h,z,GOLD)
            b.set(x,h+1,z,'cyan_stained_glass')
            if z in (17,28): b.fill(x,1,z,x,h-1,z,STEEL)


def supply(b,x,z,h,metal=COPPER):
    """Clamped accumulator tanks and return line."""
    for y in range(1,h+1):
        rim=y in (1,h-1,h)
        b.fill(x-1,y,z-1,x+1,y,z+1,DARK if rim else metal)
        for a,d in ((0,2),(0,-2),(2,0),(-2,0)):
            b.set(x+a,y,z+d,STEEL if rim else RIB)
    b.set(x,3,z+2,SCOPE)
    b.set(x,2,z+2,MOD+'wall_monitor[facing=south]')
    b.fill(x,h+1,z,x,12,z,DUCT.format('y'))
    b.fill(x,12,z-3,x,12,z,DUCT.format('z'))
    b.fill(x+2,1,z+1,x+2,h,z+1,PIPES.format('y'))
    b.set(x+2,2,z+1,ROTOR)


def turbine(b,r,metal):
    """Face of a salvage thruster with a recessed, backlit rotor."""
    for a in range(-r,r+1):
        for h in range(-r,r+1):
            d=math.hypot(a,h)
            if d>r+.28: continue
            if d>r-.6:
                b.fill(a,h,-1,a,h,1,metal if a*h else STEEL)
                b.set(a,h,2,TREAD+'[type=top]' if h<0 else BLACK)
            elif d>1:
                b.set(a,h,0,LIGHT if abs(a)==abs(h) else RIB)
                if abs(a)!=abs(h):
                    b.set(a,h,1,BLACK if a*h else DUCT.format('y' if h else 'x'))
            else:
                b.fill(a,h,0,a,h,2,DARK)
    b.set(0,0,3,ROTOR)


def backed(b,i):
    # Service balconies, occupied windows and a double main with couplings.
    for x in range(-19,20):
        for h in (8,12):
            b.fill(x,h,1,x,h+1,1, RIB if x%6==0 else
                   (AMBER if (x//6+i+h//4)%3==0 else ICE if x%6==1 else MOD+'night_windows'))
            b.set(x,h-1,2,TREAD+'[type=top]')
        for h,z in ((11,3),(13,4)):
            b.set(x,h,z,PLATE if x%6==0 else (PIPES if h==11 else DUCT).format('x'))
        if x%6==0:
            b.fill(x,7,2,x,14,2,DARK)
            b.fill(x,14,1,x,14,6,STEEL)
            b.set(x,13,5,LIGHT)
            b.fill(x,10,3,x,10,4,'waxed_cut_copper_slab')
    for x in (-18,18):
        b.fill(x,1,1,x,13,1,DUCT.format('y'))
        for y in (1,5,8,12): b.set(x,y,1,STEEL)


def canopy(b,w,h,cloth,edge,depth):
    for x in range(-w,w+1):
        sag=1 if abs(x)<w-1 else 0
        for z in range(depth+1):
            y=h-sag+(depth-z)//3
            b.set(x,y,z,edge if abs(x) in (w,w-2) else cloth)
            if z==depth and x%3:
                b.set(x,y-1,z,edge if x%2 else cloth)
    for x in (-w,w):
        b.fill(x,1,depth,x,h,depth,DUCT.format('y'))
        b.set(x,1,depth,DARK)
        b.set(x,h+1,depth,STEEL)
        b.fill(x,1,0,x,h+depth//3,0,RIB)
    for x in range(1-w,w,3):
        b.set(x,h-2,depth-1,'ochre_froglight')


def display(b,w,style):
    for x in range(-w,w+1):
        b.set(x,1,0,MOD+f'counter[facing=south,style={(x+style)%4}]')
        if x%3:
            stock = ['lightning_rod[facing=up]', 'flowering_azalea', 'raw_gold_block',
                     MOD+'countertop[style=3,facing=south]', 'amethyst_cluster[facing=up]']
            if style==1: b.set(x,1,0,'moss_block')
            if style==4: b.set(x,1,0,'amethyst_block')
            b.set(x,2,0,stock[style] if abs(x)>=2 else MOD+f'countertop[style={(x+style)%5},facing=south]')


def stall(b,i):
    canopy(b,4,6,('orange_terracotta','warped_wart_block','yellow_terracotta','red_wool','purple_wool')[i],
           ('red_terracotta','green_terracotta','warped_planks','smooth_quartz','magenta_terracotta')[i],5)
    b.fill(-3,1,0,3,3,0,DARK)
    b.fill(-3,2,1,3,2,1,TREAD+'[type=top]')
    display(b.frame(0,0,4),3,i)
    for x in range(-3,4):
        b.set(x,3,1,[MOD+'equipment_case[facing=south]', 'melon','raw_gold_block',
                     'honeycomb_block','amethyst_block'][i] if x%2 else MOD+'wall_monitor[facing=south]')
    b.set(-3,4,2,BEACONS[i])
    b.set(4,1,4,CRATE)
    b.set(3,2,4,SCOPE)
    if i==0:
        b.fill(-3,2,1,3,2,1,GRATE)
        b.set(-2,2,4,ROTOR)
    elif i==1:
        for x in (-3,3):
            b.fill(x,4,2,x,5,2,'flowering_azalea_leaves[persistent=true]')
    elif i==2:
        b.fill(-3,3,1,3,3,1,BAYS)
        b.set(-2,2,4,MOD+'equipment_case[facing=south]')
        b.set(2,2,4,MOD+'equipment_case[facing=south]')
        b.fill(-3,5,5,3,5,5,BRASS)
        b.set(0,5,5,BEACONS[i])
    elif i==3:
        b.fill(-3,3,1,3,3,1,BAR)
        b.set(-2,2,4,'cauldron')
    else:
        b.fill(-3,3,1,3,3,1,BAYS)
        b.set(-2,2,4,'amethyst_cluster[facing=up]')


def workshop(b):
    # Ship breaker. Heavy engine hangs from a yellow overhead crane.
    b.fill(-8,12,7,8,12,9,'yellow_terracotta')
    for x in (-8,8):
        b.fill(x,1,7,x,13,8,FACTORY)
        for h in (2,6,10): b.fill(x,h,7,x,h,8,'yellow_concrete')
    for x in (-3,3): b.fill(x,8,8,x,11,8,'chain')
    turbine(b.frame(0,8,7),4,COPPER)
    supply(b,-13,7,8)
    for x in (5,6,-6,-4):
        b.set(x,1,10,MOD+'equipment_case[facing=south]' if abs(x)>4 else 'anvil')


def canopy_garden(b):
    canopy(b.frame(0,0,4),7,7,'cyan_wool','lime_terracotta',7)
    for x,z in ((-11,10),(9,8),(12,11),(-5,6),(5,6)):
        b.fill(x-1,1,z-1,x+1,1,z+1,'dark_prismarine')
        b.fill(x-1,2,z-1,x+1,2,z+1,'moss_block')
        h=5+abs(x)%4
        b.fill(x,3,z,x,h,z,'warped_stem')
        for a in (-1,0,1):
            b.fill(x+a,h,z-2,x+a,h,z+2,'flowering_azalea_leaves[persistent=true]')
            b.fill(x-2,h+1,z+a,x+2,h+1,z+a,'azalea_leaves[persistent=true]')
        b.set(x,h,z+1,'shroomlight')
        b.set(x+1,3,z,'flowering_azalea')
        b.set(x-1,3,z,'azalea')
    for x in range(-5,6):
        b.set(x,1,9,'moss_block')
        b.set(x,2,9,'azalea' if x%2 else 'flowering_azalea')
    b.air(-2,1,9,2,2,9)


def hub(b):
    # Holographic navigation globe in a stepped projector.
    for x in range(-6,7):
        for z in range(-4,7):
            d=math.hypot(x,z)
            if d<4.4 and z<3: b.set(x,1,7+z,STEEL if d>3.6 else LIGHT)
            if 5.3<d<6.3: b.set(x,0,7+z,GOLD if x*z else CYAN)
            for y in range(-4,5):
                r=math.hypot(d,y)
                if 3.35<r<=4.3:
                    b.set(x,y+8,z+7,'cyan_stained_glass' if (x+y+z)%5 else 'light_blue_stained_glass')
                if 4.7<d<6.1 and y==round(x/3): b.set(x,y+8,z+7,GOLD)
    b.fill(0,2,7,0,14,7,'light_blue_stained_glass')
    for y in (3,7,9,13): b.set(0,y,7,'sea_lantern')
    for x in (-10,10):
        b.fill(x,1,7,x,12,7,STEEL)
        b.fill(x,3,8,x,10,8,MOD+'archive_light')
        b.fill(x-1,1,9,x+1,1,9,DARK)
        b.set(x,2,9,MOD+'wall_monitor[facing=south]')


def diner(b):
    for x in range(-9,10):
        z=11-max(0,abs(x)-6)
        b.fill(x,5,4,x,5,z,CREAM)
        b.fill(x,6,4,x,6,z,'red_concrete')
        b.set(x,6,z+1,PINK if abs(x)<5 else 'red_concrete')
        b.set(x,5,z+1,'smooth_quartz_slab')
        if x%3==0: b.set(x,5,z-2,'ochre_froglight')
        if abs(x)<6 and x%2==0:
            b.set(x,1,9,MOD+'bar_stool[facing=north]')
    for x in (-7,7):
        b.fill(x,1,7,x,5,7,STEEL)
        b.fill(x,7,7,x,12,7,DUCT.format('y'))
    for x in (-12,12):
        for z in (7,12):
            for d in (-1,1):
                b.fill(x-1,1,z+d,x+1,1,z+d,'red_nether_brick_stairs[facing='+('north' if d<0 else 'south')+']')
            b.set(x,1,z,MOD+'pedestal_table[facing=south]')
            b.set(x,2,z,MOD+'countertop[style=3,facing=south]')
            b.fill(x,5,z,x,14,z,'chain')
            b.set(x,4,z,LANTERN)


def orbit(b):
    for x,z,w in ((-12,5,4),(10,6,5),(0,4,5)):
        canopy(b.frame(x,0,z),w,7 if x else 8,'purple_wool','magenta_terracotta',6)
        for dx in (-3,3):
            b.set(x+dx,1,z+4,BLACK)
            b.set(x+dx,2,z+4,'pearlescent_froglight')
            b.set(x+dx,3,z+4,'amethyst_cluster[facing=up]')
    for x in (-8,8,13,-11):
        b.fill(x,1,13,x,2,13,'amethyst_block')
        b.set(x,3,13,'amethyst_cluster[facing=up]')


def booth(b,i):
    if i!=2:
        display(b.frame(0,0,8),5,i)
        for x in range(-5,6):
            b.set(x,1,5,MOD+'counter[facing=south,style=1]')
            b.set(x,3,4,MOD+'wall_monitor[facing=south]' if x%3==0 else AMBER)
            if x%3==0: b.set(x,2,5,MOD+'countertop[style=2,facing=south]')
    (workshop,canopy_garden,hub,diner,orbit)[i](b)


def platform(b,i):
    # Match the two existing live station nameboards in NightTrainRenderer.
    for z,w in ((19,4),(26,5)):
        b.fill(-w,5,z,w,5,z,BLACK)
        b.fill(-w,6,z,w,6,z,TREAD)
        for x in (-w,w):
            b.fill(x,6,z,x,9,z,'chain')
            b.set(x,5,z,BEACONS[i])
        for x in (-13,13):
            b.fill(x,1,z,x,10,z,DUCT.format('y'))
            b.set(x,3,z,LIGHT)
        for x in range(-24,24):
            if x%8==0:
                b.set(x,10,z,COPPER)
                b.set(x,9,z,LANTERN)
            if abs(x)>=10:
                b.set(x,1,z,DARK if x%4==0 else 'cyan_stained_glass')
                b.set(x,2,z,TREAD)
    for x in (-17,17):
        for z in (16,29):
            b.fill(x,3,z-1,x,8,z-1,DUCT.format('y'))
            b.set(x,4,z-1,LIGHT)
            b.fill(x,3,z+1,x,9,z+1,COPPER)
            b.set(x,5,z+1,BEACONS[i])
    for x in (-10,10):
        b.fill(x-2,1,30,x+2,1,30,'polished_blackstone_stairs[facing=south]')
    for z in (22,23):
        b.fill(-24,0,z,23,0,z,FACTORY)


def arcade(b,i):
    backed(b.frame(0,0,3),i)
    backed(b.frame(0,0,42,'north'),i+1)
    back=b.frame(0,0,41,'north')
    for x,t in ((-12,i),(11,(i+2)%5)):
        if t==0:
            supply(back,x,4,7,'waxed_oxidized_copper')
        elif t==3:
            turbine(back.frame(x,6,3),4,STEEL)
        else:
            stall(back.frame(x,0,1),t)
    if i%2==0:
        stall(back.frame(0,0,2),i)
    else:
        supply(back,-2,4,5,RIB)
        supply(back,3,4,9)
    if i==0: stall(b.frame(13,0,5),0)
    if i in (1,2,4): supply(b,-16,6,8,ACCENTS[i])


def festoon(b,x0,x1,h,z):
    for x in range(x0,x1+1):
        y=h-round(2*math.sin(math.pi*(x-x0)/(x1-x0)))
        b.set(x,y,z,'chain[axis=x]')
        if x>x0 and y!=last:
            b.set(x,last,z,'chain')
        elif (x-x0)%4==2:
            b.set(x,y,z,'chain[axis=y]')
            b.set(x,y-1,z,'lantern[hanging=true]')
        last=y


def cabinet(b,x,z,light):
    for y in range(1,5):
        b.set(x,y,z,light if y in (2,3) else DARK)
    b.set(x,5,z,TREAD)


def details(b,i):
    # Vent stacks punctuate the south arcade. The two-block light pairs dispense street food.
    for x in (-16,16):
        b.fill(x,1,36,x,5,36,PIPES.format('y'))
        b.set(x,4,36,COPPER)
        b.set(x,6,36,RIB)
        b.fill(x,1,37,x,2,38,STEEL)
        b.set(x,2,37,MOD+'wall_monitor[facing=north]')
        b.fill(x,2,39,x,2,41,DUCT.format('z'))
        b.set(x,1,35,MOD+'equipment_case[facing=north]')
    for x,light in ((-7,CYAN),(7,FIRE if i%2 else PINK)):
        cabinet(b,x,36,light)
    for x in (-17,17):
        b.fill(x,10,6,x,10,15,DUCT.format('z'))
        b.fill(x,8,29,x,8,41,DUCT.format('z'))
        b.fill(x,9,29,x,9,41,COPPER)
    festoon(b,-17,17,8,33+i%3)
    if i in (1,4): festoon(b,-17,17,10,13)
    for x in range(-19,20):
        if abs(x)<=9:
            for z in (18,27):
                b.set(x,0,z,ROUTE if abs(x) in (3,4) else RIB)
        for z in (14,31):
            if x%6 in (0,1): b.set(x,0,z,AMBER)
        if x%6 and abs(x)>5:
            b.set(x,3,4,AMBER if i==3 else MOD+'night_windows')
    if i==3:
        for x in range(-9,10):
            for z in range(6,13): b.set(x,0,z,CREAM if (x+z)%2 else 'gray_concrete')
        b.fill(-4,4,5,4,4,5,RIB)
        for x in (-3,3): b.set(x,2,5,'cauldron')
    if i==2:
        # The arrival pad's south side stays open to the market.
        for x in (-2,2):
            b.fill(x,1,28,x,5,28,RIB)
            b.set(x,3,28,CYAN)
            b.fill(x,5,26,x,5,28,DARK)
        b.fill(-2,5,28,2,5,28,LIGHT)
        for x in (-1,0,1): b.set(x,0,27,GOLD)
    else:
        for x in (-4,4):
            b.set(x,3,5,BEACONS[i])
            b.set(x,4,5,DARK)
    # Service hoses rise up the piers and branch out into the freight galleries.
    for x in (-18,18):
        b.fill(x,3,16,x,12,16,PIPES.format('y'))
        b.fill(x,12,4,x,12,16,DUCT.format('z'))
        b.fill(x,6,29,x,6,40,DUCT.format('z'))
        for z in (9,16,29,39):
            b.set(x,12 if z<20 else 6,z,COPPER)


def square(i):
    """Through routes on all four faces. All three halls share the same corner plumbing."""
    b=Build(('compressor','exchange','nursery')[i])
    b.fill(-20,0,-20,20,0,20,TILE)
    b.fill(-19,14,-19,19,14,19,DARK)
    for x in range(-12,13,6):
        for z in range(-12,13,6):
            b.fill(x-1,13,z,x+1,13,z,AMBER if i==1 else LIGHT)
            b.fill(x-1,0,z,x+1,0,z,MOD+'deck_light' if x*z==0 else RIB)
    for j,direction in enumerate(('south','west','north','east')):
        f=b.frame(0,0,0,direction)
        f.fill(-16,0,-4,-4,0,-4,ACCENTS[i])
        f.fill(-16,0,-5,-5,0,-5,RIB)
        f.fill(-16,1,-16,-14,2,-14,DARK)
        f.fill(-15,2,-15,-15,13,-15,(FACTORY,BRASS,SAND)[i])
        f.fill(-14,3,-15,-14,10,-15,DUCT.format('y'))
        f.fill(-14,10,-15,14,10,-15,PIPES.format('x'))
        f.fill(-15,9,-14,15,9,-14,COPPER)
        f.fill(-15,13,-15,15,13,-15,STEEL)
        for x in (-11,0,11):
            f.fill(x,10,-15,x,12,-15,STEEL)
            f.set(x,9,-15,LIGHT)
            f.set(x,0,-8,LIGHT)
        if i==0:
            f.fill(-6,8,-15,6,8,-15,DUCT.format('x'))
            f.fill(-6,7,-15,6,7,-15,GRATE)
            for x in (-5,5):
                f.fill(x,1,-15,x,6,-15,SPOOL.format('y'))
                f.set(x,3,-15,ROTOR)
        if i!=0: festoon(f,-15,15,9,-14)
        cabinet(f,-15,-13,(PINK,FIRE,CYAN)[(i+j)%3])
        if i==0:
            supply(f,-9,-12,5+j,'waxed_oxidized_copper' if j%2 else COPPER)
            turbine(f.frame(10,5,-14),3,RIB)
            f.fill(9,1,-14,11,2,-14,BLACK)
        elif i==1:
            stall(f.frame(-9,0,-14),(j+3)%5)
            f.fill(7,1,-10,11,1,-10,DARK)
            f.set(10,2,-10,MOD+'equipment_case[facing=south]')
            f.set(7,2,-10,SCOPE)
            f.set(12,1,-10,CRATE)
            f.set(12,2,-10,CRATE)
            f.fill(11,2,-10,11,8,-10,DUCT.format('y'))
            f.fill(11,8,-14,11,8,-10,DUCT.format('z'))
        else:
            f.fill(-11,1,-11,-6,1,-6,SAND)
            f.fill(-10,1,-6,-7,1,-6,BRASS)
            f.fill(-10,2,-10,-7,2,-7,'moss_block')
            f.fill(-9,3,-9,-9,8,-9,'warped_stem')
            f.fill(-12,7,-10,-6,8,-8,'azalea_leaves[persistent=true]')
            f.fill(-10,8,-12,-8,9,-6,'flowering_azalea_leaves[persistent=true]')
            f.set(-9,7,-8,'shroomlight')
            for x in range(-10,-6): f.set(x,3,-7,'flowering_azalea' if x%2 else 'azalea')
            f.fill(6,1,-8,10,1,-8,'dark_oak_stairs[facing=north]')
    if i==0:
        supply(b,0,0,10)
        b.fill(0,12,-15,0,12,0,DUCT.format('z'))
    if i==2:
        b.fill(-2,1,-2,2,1,2,'dark_prismarine')
        b.set(0,2,0,'sea_lantern')
        b.fill(0,3,0,0,13,0,SPOOL.format('y'))
    return b


def buffer_stop(b,length):
    # The track ends three blocks beyond the last car. Walk behind the buffers into the grid.
    b.fill(-2,0,0,5,0,length,TILE)
    b.air(-2,1,0,5,4,length)
    b.fill(-1,1,0,4,2,0,DARK)
    for x in (-1,0,3,4):
        b.set(x,2,0,'red_concrete')
        b.set(x,2,-1,'red_stained_glass')
        b.set(x,3,0,FIRE)
    for x in (0,3):
        b.fill(x,1,-1,x,1,-2,DUCT.format('z'))
        b.set(x,1,-3,STEEL)
    for x in (-2,5):
        b.fill(x,1,0,x,10,0,DUCT.format('y'))
        b.set(x,4,0,LIGHT)
        b.air(x,9,1,x,10,length)
    b.fill(-2,10,0,5,10,0,STEEL)


def shopfront(b,i):
    # Stock and lighting are readable from the platform even while the vendor is behind the counter.
    for x in (-6,6):
        b.fill(x,1,4,x,5,4,PIER)
        b.set(x,3,5,BEACONS[i])
        b.fill(x,4,5,x,5,5,PIPES.format('y'))
    if i==0:
        # Recovered engine parts, energized winding rack and separate repair bays.
        for side in (-1,1):
            b.fill(side*9,1,7,side*9,5,7,SPOOL.format('y'))
            b.set(side*8,4,8,ROTOR)
            b.set(side*5,1,9,CRATE)
            b.set(side*5,2,9,ROTOR)
            b.set(side*2,2,8,SCOPE)
        b.fill(-4,4,4,4,4,4,GRATE)
        b.set(0,8,10,BEACONS[i])
    elif i==1:
        # Irrigation behind the planters and twin germination towers.
        for side in (-1,1):
            x=side*8
            b.fill(x,1,10,x,5,10,SPOOL.format('y'))
            b.set(x,2,10,SCOPE)
            b.set(x,6,10,BRASS)
            b.fill(side*3,0,10,side*5,0,10,SAND)
            b.set(side*4,2,9,'azalea')
            b.set(side*5,1,10,SAND)
            b.set(side*5,2,10,MOD+'equipment_case[facing=south]')
        b.fill(-6,5,5,6,5,5,PIPES.format('x'))
        b.set(0,6,11,BEACONS[i])
    elif i==2:
        # Arrivals desks under the instrument ring.
        for x in (-10,10):
            b.fill(x-1,1,9,x+1,1,9,PLATE)
            b.set(x,2,9,SCOPE)
            b.set(x,6,8,BEACONS[i])
        for x in range(-3,4):
            b.set(x,1,9,SCOPE if abs(x)==2 else DEEP)
        b.set(0,1,9,BEACONS[i])
        for x in (-2,2): b.set(x,4,28,SCOPE)
    elif i==3:
        # Banded lightbox, drink taps and a deep red enamel overhang.
        b.fill(-5,3,4,5,3,4,BAR)
        for x in range(-9,10):
            z=12-max(0,abs(x)-6)
            if abs(x)>4: b.set(x,6,z,RED)
            if abs(x)==4: b.set(x,6,z,BEACONS[i])
        for x in (-5,-2,2,5):
            b.set(x,2,5,SPOOL.format('y'))
            b.set(x,4,5,ROTOR)
        for x in (-7,7): b.fill(x,1,7,x,4,7,PIER)
    else:
        # Vaults of mineral samples under the three violet sails.
        for side in (-1,1):
            b.fill(side*7,1,4,side*13,4,4,BAYS)
            for x in (8,10,12):
                b.set(side*x,1,9,BASALT)
                b.set(side*x,2,9,BRASS if x==10 else 'amethyst_block')
                b.set(side*x,3,9,'amethyst_cluster[facing=up]')
            b.set(side*4,4,6,LANTERN)
            b.fill(side*4,5,6,side*4,8,6,'chain')
        b.set(0,7,10,BEACONS[i])


def line():
    b=Build('night_bazaar')
    for i in range(5):
        f=b.frame(i*48,0,0)
        hall(f,i)
        rail(f)
        arcade(f,i)
        booth(f,i)
        platform(f,i)
        details(f,i)
        shopfront(f,i)
    for x in (24,120):
        bridge(b.frame(x,0,0))
    buffer_stop(b.frame(-13,0,21,'west'),11)
    buffer_stop(b.frame(205,0,24,'east'),10)
    b.set(96,0,26,MOD+'transit_pad')
    return b


def views():
    shots={name:eye(i*48+5,1,19,at=(i*48,4,7),fov=90, fog=360)
           for i,name in enumerate(('relay','canopy','central','diner','orbit'))}
    shots['line']=eye(92,2,17,at=(62,5,24),fov=84,fog=260)
    shots['bridge']=eye(24,7,20,at=(0,3,23),fov=90,light='vanilla')
    shots['street']=eye(44,1,14,at=(16,4,8),fov=85)
    shots['arcade']=eye(101,1,29,at=(94,4,39),fov=96)
    shots['buffers']=eye(-4,1,20,at=(-13,3,23),fov=82)
    return shots


def export(b):
    # Extra data sits on palette entries, so lookup runs once per material instead of per column.
    root=Path(__file__).resolve().parents[1]/'src/main/resources/data/pinnacleofpower/structures/underworld/neon'
    path,_=b.save(root/(b.name+'.nbt'))
    tag=nbt.read(path)
    for entry in tag['palette']:
        if entry['Name'] in SUBSTITUTES:
            entry['ProfileBlock']=entry['Name']
            entry['Name']=SUBSTITUTES[entry['Name']]
            if ':' not in entry['Name']: entry['Name']='minecraft:'+entry['Name']
    nbt.write(path,tag)


if __name__=='__main__':
    mods=Path(sys.argv[sys.argv.index('--mods')+1]) if '--mods' in sys.argv else None
    jars=[p for p in mods.glob('*.jar') if p.name.startswith(('StarWarsExpansion','ad_astra-','swplanets-'))] if mods else []
    for jar in jars: blocks.add_jar(jar)
    for b in [line(),*(square(i) for i in range(3))]:
        main = b.name=='night_bazaar'
        assert b.bounds()==((-24,0,3,215,15,42) if main else (-20,0,-20,20,14,20))
        if 'export' in sys.argv: export(b)
        if not jars:
            b.cells={p:SUBSTITUTES.get(s,s) for p,s in b.cells.items()}
        shots=views() if main else {'walk':eye(1,1,18,at=(-6,4,-5)), 'aisle':eye(-17,1,1,at=(9,5,-7),light='vanilla')}
        show(b, shots=shots, size=(800,450), ground=-1, resource_jars=jars)
