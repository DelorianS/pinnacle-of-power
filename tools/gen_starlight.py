"""The four crossings of the Starlight Chart. Feet at Y 97, arrivals from the south.
python tools/gen_starlight.py [bake] [site ...]
"""
from pathlib import Path
import math
import sys

from buildkit import Build, eye, show
from buildkit.plan import write_plan

DATA = Path(__file__).resolve().parents[1] / 'src/main/resources/data/pinnacleofpower'
STONE, TRIM, BLACK = 'polished_deepslate', 'deepslate_tiles', 'polished_blackstone'
GILT, WHITE, SEA = 'waxed_exposed_cut_copper', 'smooth_quartz', 'dark_prismarine'
SUN, ICE, ASH = 'ochre_froglight', 'sea_lantern', 'shroomlight'
STEEL, GRATE, HULL, RED = ('pinnacleofpower:'+x for x in ('court_iron','kamino_grate','dark_panel','kamino_stripe'))


def disc(b, x, y, z, radius, material, hole=0):
    n = math.ceil(radius)
    for i in range(-n, n+1):
        for k in range(-n, n+1):
            if hole <= math.hypot(i,k) <= radius:
                b.set(x+i,y,z+k,material)


def halo(b, z, height, radius, *bands):
    for x in range(-radius,radius+1):
        for y in range(-radius,radius+1):
            i = radius-round(math.hypot(x,y))
            if 0 <= i < len(bands) and bands[i]:
                b.set(x,y+height,z,bands[i])


def starlight_vault(b):
    # A single suspended astrolabe. Three small crowns feed its great eye.
    for y,r in [(-5,15),(-4,19),(-3,21),(-2,22),(-1,23),(0,23)]:
        disc(b,0,y,0,r,TRIM if y%2 else STONE)
    disc(b,0,0,0,22,SEA,18)
    disc(b,0,0,0,17,WHITE,15.6)
    b.fill(-4,-2,16,4,0,44,STONE)
    for x,z in [(-16,0),(16,0),(0,-16)]:
        disc(b,x,0,z,4,WHITE)
        disc(b,x,0,z,2,ICE)
    halo(b,-26,16,28,TRIM,GILT,STONE,ICE,BLACK)
    halo(b,-28,16,20,WHITE,SEA,GILT)
    halo(b,-26,16,12,GILT,ICE)
    for i in range(6):
        disc(b,0,16+i,-26,5-i,ICE)
        disc(b,0,16-i,-26,5-i,ICE)


    # Inlaid paths carry each colour back to the core.
    for i in range(1,44):
        for x in (-3,3):
            b.set(x,0,i,ICE if i%6==0 else GILT)
            if i<=20:
                b.set(x,0,-i,GILT)
                for side in (-i,i): b.set(side,0,x,GILT)
        if i>=22:
            for x in (-4,4): b.set(x,1,i,'deepslate_tile_slab')
    for r,mat in [(10,BLACK),(9,GILT),(8,SEA),(6,STONE),(4,WHITE),(3,ICE),(2,SEA),(1,SUN)]:
        disc(b,0,0,0,r,mat)
    for i in range(12):
        angle=i*math.pi/6
        x,z=round(22*math.sin(angle)),round(22*math.cos(angle))
        if z!=22:
            for y,r,mat in [(1,2,BLACK),(2,1.5,GILT),(3,1,SEA),(4,1,ICE),(5,1,SEA),(6,.5,GILT)]:
                disc(b,x,y,z,r,mat)
        for r in range(11,31):
            u,v=round(r*math.sin(angle)),16+round(r*math.cos(angle))
            b.fill(u,v,-29,u,v,-26,STONE if r%4 else GILT)
            b.set(u,v,-25,SUN if r%4==0 else BLACK)
    for x,z,mat in [(-16,0,'blue_stained_glass'),(16,0,'orange_stained_glass'),(0,-16,'magenta_stained_glass')]:
        for k in (-2,2):
            b.fill(x+k,1,z-2,x+k,5,z-2,mat)
            b.set(x+k,1,z-2,ICE)
            b.set(x+k,6,z-2,SUN)
    halo(b,-29,16,9,TRIM,SUN)


    # Prongs of the outer dial and a crescent cradle for the free-floating heart.
    for i in range(4):
        halo(b,-31-i,16,7,SEA if i%2 else GILT)
    for side in (-1,1):
        for z in (26,34,42):
            x=side*5
            b.fill(x,-3,z-1,x,2,z+1,TRIM)
            b.fill(x,3,z,x,4,z,ICE)
            b.set(x,5,z,'waxed_exposed_cut_copper_slab')
        for z in (-11,11):
            x=side*18
            for y in range(1,15):
                disc(b,x,y,z,1.5 if y<9 else .9,BLACK if y%4 else GILT)
                b.set(x-side,y,z,ICE if y%4 else GILT)
            b.set(x,15,z,SUN)
    for i in range(8):
        halo(b,-25-i,16,28,TRIM if i%2 else SEA)
    for i in range(24):
        a=i*math.pi/12
        x,y=round(28*math.sin(a)),16+round(28*math.cos(a))
        b.fill(x-1,y-1,-26,x+1,y+1,-24,GILT)
        b.set(x,y,-23,ICE)


def tython(b):
    # A storm-split mesa and the last standing lintel of the warblade sanctuary.
    for x in range(-30,31):
        for z in range(-32,41):
            r = math.hypot(x,z*.82)
            if r < 25+2*math.cos(x/3)+2*math.sin(z/5):
                b.fill(x,-max(3,round((31-r)*.7)),z,x,-1,z,'tuff')
                b.set(x,0,z,'moss_block' if r>17 else 'stone_bricks')
    for x in (-14,-7,7,14):
        for z in (-14,0,14):
            h = 11 if z==-14 else 4+(z+x)%5
            b.fill(x-1,1,z-1,x+1,h,z+1,'stone_bricks')
    b.fill(-15,12,-15,15,14,-13,'mossy_stone_bricks')


    for r,mat in [(15,STONE),(14,'cracked_stone_bricks'),(13,'stone_bricks'),(10,'mossy_stone_bricks'),(7,SEA),(6,STONE),(5,'andesite'),(2,SEA),(1,ICE)]:
        disc(b,0,0,0,r,mat)
    for x in (-14,-7,7,14):
        for z in (-14,0,14):
            h = 11 if z==-14 else 4+(z+x)%5
            b.fill(x-2,1,z-2,x+2,1,z+2,'mossy_stone_bricks')
            for y in (2,h-1):
                b.fill(x-1,y,z-1,x+1,y,z+1,'chiseled_stone_bricks')
            for k in (-1,1):
                b.fill(x,3,z+k,x,h-2,z+k,SEA)
                b.set(x,3,z+k,ICE)
            b.fill(x-1,h+1,z-1,x+1,h+1,z+1,'mossy_stone_brick_slab')
    for i in range(-15,16):
        b.set(i,13,-12,SEA if i%7 else SUN)
        b.set(i,15,-14,'stone_brick_slab')
        if abs(i)<=6:
            for y in range(9+round(math.sqrt(36-i*i)),16):
                b.fill(i,y,-15,i,y,-13,SEA)
    for x in (-10,10):
        disc(b,x,0,6,2,SEA)
        disc(b,x,0,6,1,ICE)


    # Cliffs beyond the ravine. Leave the middle clear for the duel.
    for x,z,r,h in [(-29,-23,8,18),(-16,-31,6,21),(-8,-39,7,13),(24,-29,8,14),(30,-19,6,26),(34,8,8,16),(-34,4,7,10)]:
        for y in range(-17,h):
            disc(b,x,y,z,r*(1-y/(h+13)), 'moss_block' if y==h-1 else 'tuff' if y<2 else 'andesite')
    for x,z in [(-18,13),(13,-17),(21,6),(-18,-8),(-4,-19)]:
        for i in range(6):
            b.fill(x+i,1,z,x+i,1+(i*3)%4,z,'mossy_cobblestone')
            if i%2: b.set(x+i,2+(i*3)%4,z,'mossy_cobblestone_slab')
    b.air(-11,12,-15,-9,15,-12)
    for x in (-13,-7,2,7,13):
        b.fill(x,10-(x%4),-16,x,13,-16,'oak_leaves[persistent=true,distance=7]')
    for x in (-8,8):
        b.fill(x,1,-4,x,2,-4,'chiseled_stone_bricks')
        b.set(x,3,-4,'stone_brick_slab')


def mustafar(b):
    # A casting floor strung across a molten trench between vertical furnaces.
    b.fill(-37,-6,-36,37,-6,40,'magma_block')
    b.fill(-4,-2,-25,4,0,35,STEEL)
    for x in (-16,0,16):
        r = 12 if x==0 else 6
        for y in range(-5,1):
            disc(b,x,y,0,r,BLACK if y<0 else STONE)
    b.fill(-18,-2,-3,18,0,3,STEEL)
    for x in (-23,23):
        for z in (-19,19):
            for y in range(-6,22):
                disc(b,x,y,z,7 if y%6 else 8,TRIM)


    for x in (-23,23):
        for z in (-19,19):
            for y in range(-5,22):
                for k in range(8):
                    i,j=round(7*math.sin(k*math.pi/4)),round(7*math.cos(k*math.pi/4))
                    if y%6: b.set(x+i,y,z+j,ASH if y%6!=3 else RED)
            disc(b,x,21,z,6,ASH)
            for k in (-2,2):
                b.fill(x+k,22,z,x+k,29+k,z,STEEL)
                b.set(x+k,30+k,z,ASH)
    for z in range(-25,36):
        for x in (-4,4):
            b.set(x,0,z,ASH if z%4==0 else GILT)
    disc(b,0,0,0,10,GILT,9)
    disc(b,0,0,0,5,GRATE,3)
    for x in (-16,16):
        disc(b,x,0,0,4,RED,3)
        disc(b,x,0,0,2,ASH)
        b.fill(x-2,1,-4,x+2,3,-3,STEEL)
        b.fill(x-1,2,-3,x+1,2,-3,ASH)
        for z in range(-25,36):
            b.fill(x,-5,z,x+(1 if x>0 else -1),-5,z,ASH)


    for x in (-23,23):
        b.fill(x-1,14,-19,x+1,15,19,STEEL)
        for z in range(-12,13,4):
            b.fill(x,11,z,x,18,z,BLACK)
            b.set(x,10,z,ASH)
        for k in range(2):
            i=10*(1 if x>0 else -1)
            z=15+k*12
            b.fill(i,-5,z-1,i,6+k*3,z+1,TRIM)
            b.fill(i,7+k*3,z-1,i,7+k*3,z+1,ASH)
            b.fill(i,5,z,i//2,5,z,GRATE)
    b.fill(-23,12,-20,23,14,-18,BLACK)
    b.fill(-19,13,-17,19,13,-17,RED)
    for x in range(-12,13,6):
        b.fill(x,7,-19,x,14,-19,STEEL)
        b.fill(x-1,6,-19,x+1,6,-19,ASH)
    for x in (-4,4):
        for z in range(12,35): b.set(x,1,z,'polished_blackstone_slab')


def eclipse(b):
    # The reactor window and exposed launch bays on the siege deck.
    b.fill(-20,-2,-24,20,0,32,STEEL)
    b.fill(-21,15,-24,21,16,32,HULL)
    for z in range(-23,33,9):
        b.fill(-21,13,z-1,21,15,z+1,STEEL)
        for x in (-19,19):
            b.fill(x-1,1,z-1,x+1,14,z+1,HULL)
    for z in (-24,32):
        b.fill(-20,1,z,20,14,z,STEEL)
    halo(b,-23,7,7,BLACK,ASH,HULL,TRIM,ICE)


    for z in range(-23,33,9):
        for side in (-1,1):
            x=side*17
            b.fill(x,1,z-1,x,13,z+1,STEEL)
            b.fill(x,3,z,x,10,z,ICE)
            for k in range(5):
                b.fill(x-k*side,9+k,z-1,x-k*side,13,z+1,HULL)
                b.set(x-k*side,9+k,z,ICE)
            b.fill(3*side,13,z,11*side,13,z,ICE)
    for z in range(-23,32):
        for x in (-14,-10,-3,3,10,14):
            b.set(x,0,z,ICE if z%5==0 else WHITE if abs(x)==10 else RED)
        for x in (-19,19):
            b.set(x,1,z,STEEL)
    for x in (-12,12):
        for z in (-15,4,20):
            b.fill(x-1,1,z-1,x+1,2,z+1,GRATE)
            b.ring(x-1,1,z-1,x+1,1,z+1,RED)
    for z in (-9,12):
        disc(b,0,0,z,4,WHITE,3)
        disc(b,0,0,z,2,GRATE)
    b.fill(-1,2,-23,1,9,-23,SUN)


    # Armoured launch shutters, reactor pipes and open gunwales.
    for x in (-15,-9,9,15):
        for z in (-24,32):
            b.fill(x-1,1,z-1,x+1,12,z+1,HULL)
            b.fill(x,3,z-2,x,10,z+2,RED)
            b.fill(x,5,z-2,x,8,z+2,ASH)
        b.fill(x,16,-23,x,17,31,GRATE)
    for side in (-1,1):
        for z in range(-22,32):
            b.set(18*side,1,z,'polished_deepslate_slab')
            b.set(20*side,2,z,RED if z%4 else ICE)
        for z in (-17,-3,11,25):
            x=6*side
            b.fill(x-1,1,z,x+1,1,z+1,STEEL)
            b.fill(x-1,2,z,x+1,2,z,GRATE)
            b.set(x,2,z+1,ICE)
        b.fill(side*5,2,31,side*5,10,31,ICE)
    b.fill(-4,1,31,4,9,31,GRATE)
    b.fill(-3,1,30,3,7,30,HULL)


if __name__ == '__main__':
    for site in (starlight_vault,tython,mustafar,eclipse):
        if set(sys.argv[1:])-{'bake'} and site.__name__ not in sys.argv: continue
        b = Build(site.__name__)
        site(b)
        # Match StorySite.REACH before writing a plan or launching a client.
        if any(max(abs(x),abs(z)) > 56 for x,_,z in b.cells):
            raise ValueError(f"{b.name} exceeds the story generator bounds")
        if 'bake' in sys.argv:
            write_plan(b, DATA/(b.name+'.plan.gz'))
        else:
            vault = site == starlight_vault
            show(b,shots={
                "arrival": eye(0,1,41 if vault else 25,at=(0,12 if vault else 5,-12),fov=88),
                "floor": eye(-9,1,7,at=(5,5,-5),fov=93,light='vanilla'),
                "wide": eye(43,41,48,at=(0,3,0),fov=72),
                "cross": eye(10,6,-10,at=(-6,4,5),fov=88)
            },size=(640,360),sun=(236,27))
