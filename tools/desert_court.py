"""The desert court. Run from the repo root with tools/buildkit on PYTHONPATH."""
from pathlib import Path
from math import hypot
from buildkit import Build, eye, orbit, show, view

view.OUT = Path('build/buildkit').resolve()
b = Build('desert_court')
wall, trim, base = 'smooth_sandstone','cut_sandstone','mud_bricks'
copper, dark, glow = 'waxed_exposed_cut_copper','polished_blackstone','ochre_froglight'
rust, blue = 'terracotta','oxidized_cut_copper'
def disk(x,z,y,r,block,hole=0):
    for i in range(-int(r),int(r)+1):
        for j in range(-int(r),int(r)+1):
            if hole<=hypot(i,j)<=r:
                b.set(x+i,y,z+j,block)

b.fill(-21,0,-16,21,0,16,'sandstone')
for y in range(12):
    disk(0,0,y,13.5 if y in (0,1,8,10) else 12.75,
         base if y<2 else rust if y in (8,10) else trim if y in (2,7) else wall,11 if y else 0)
for y,r in enumerate([13.4,12.5,11.5,10,8.5,6,3.5],12):
    disk(0,0,y,r,copper if y in (12,17) else trim if y==18 else wall,max(0,r-3.65))
disk(0,0,18,2.5,'yellow_stained_glass')
for x,z,r,h in [(-14,-5,5,23),(14,-1,5,13),(9,-10,3,17),(-11,7,3,10)]:
    for y in range(h):
        band=y in (1,h-7,h-5,h-2)
        disk(x,z,y,r+(.9 if band else 0),rust if band else base if y<3 else
             'gray_stained_glass' if y in (h-4,h-3) else trim if y%5==0 else wall)
    for i in range(4):
        disk(x,z,h+i,r*(1-i*.22),copper if i==0 else wall)
    b.fill(x,h+4,z,x,h+5,z,'iron_bars')
    b.set(x,h+6,z,'lightning_rod')
    for dx,dz in ((0,1),(0,-1),(1,0),(-1,0)):
        b.fill(x+dx*r,h-5,z+dz*r,x+dx*r,h-2,z+dz*r,base)
        b.set(x+dx*r,h-3,z+dz*r,glow)
    disk(x,z,h+1,r+.65,'cut_sandstone_slab',r+.1)
b.fill(-5,1,10,5,7,14,trim)
b.fill(-4,1,10,4,6,15,rust)
for w,y in [(3,4),(2,5),(1,6)]:
    b.air(-w,1,9,w,y,16)
b.fill(-5,7,14,5,7,15,copper)
b.fill(-3,0,10,3,0,16,trim)
for x in (-4,4):
    b.fill(x,1,15,x,4,15,base)
    b.set(x,5,15,glow)
# Vaulted portico and viewing slits
for x in (-6,-3,0,3,6):
    for dz in ([-1,1] if abs(x)==6 else [-1]):
        z=dz*(10 if abs(x)==6 else 11)
        b.fill(x,4,z-dz,x,6,z+dz, 'gray_stained_glass')
        b.set(x,3,z+dz*2,'mud_brick_slab')
        b.set(x,7,z+dz*2,'mud_brick_slab[type=top]')
for s in (-1,1):
    for z in (-4,0,4):
        b.fill(s*11,3,z,s*12,6,z,'gray_stained_glass')
    b.fill(s*4,1,16,s*4,4,16,'mud_brick_wall')
    b.set(s*4,5,16,'cut_sandstone_slab')
    for x,z in ((6,6),(8,0),(6,-6)):
        x*=s
        b.fill(x,1,z,x,9,z,base)
        for y in (1,7,9): disk(x,z,y,1.2,copper)
        for y in (2,6): b.set(x,y,z,glow)
        b.set(x,8,z,blue)
        b.fill(x,10,z,x,13,z,trim)
    b.fill(s*3,0,-3,s*3,0,14,copper)
    for z in range(-2,15,4): b.set(s*3,0,z,glow)
    b.fill(s*3,1,10,s*3,4,10,blue)
    b.set(s*3,4,10,glow)
# Raised audience platform, carved seat, gilt textile behind the broker
disk(0,0,0,10.8,trim)
disk(0,0,0,5.4,dark)
disk(0,0,0,4.6,copper)
disk(0,0,0,3.7,base)
b.fill(-2,0,-5,2,0,14,'red_terracotta')
for x in (-2,2):
    b.fill(x,0,-5,x,0,14,'orange_terracotta')
    for z in range(-4,15,3): b.set(x,0,z,'yellow_terracotta' if z%2 else glow)
b.fill(-5,1,-9,5,1,-5,base)
b.fill(-3,1,-4,3,1,-4,'mud_brick_stairs[facing=north]')
b.fill(-4,1,-10,4,8,-10,dark)
b.fill(-3,2,-9,3,8,-9,'red_terracotta')
for x in range(-3,4):
    b.fill(x,8-abs(x),-8,x,8-abs(x),-8,'gold_block')
    b.set(x,7-abs(x),-8,glow if abs(x)==2 else copper)
b.fill(-2,2,-8,2,2,-7,'polished_blackstone_slab')
for s in (-1,1):
    b.fill(s*4,2,-8,s*4,6,-8,copper)
    b.fill(s*4,3,-7,s*4,5,-7,glow)
    b.set(s*4,2,-5,blue)
    b.set(s*4,3,-5,'lantern')
# Low booths, archive and ledgers
for z in (-4,2):
    b.fill(-8,1,z,-5,1,z,'spruce_stairs[facing=north]')
    b.fill(-8,1,z+2,-5,1,z+2,'spruce_stairs[facing=south]')
    b.fill(-7,1,z+1,-6,1,z+1,'dark_oak_slab[type=top]')
    b.set(-6,2,z+1,'lantern')
b.fill(7,1,-4,7,3,-2,'bookshelf')
b.fill(5,1,-4,5,1,2,blue)
b.set(5,2,-2,'lantern')
b.set(5,2,1,'lantern')
b.fill(8,1,3,8,2,5,'chiseled_sandstone')
disk(0,0,12,5.4,copper,4.1)
for x,z in ((5,0),(-5,0),(0,5),(0,-5)):
    b.fill(x,13,z,x,16,z,'chain')
    b.set(x,11,z,'lantern[hanging=true]')
for x,z in ((4,2),(-4,2),(-2,4),(2,4),(-4,-2),(4,-2),(-2,-4),(2,-4)):
    b.set(x,12,z,glow)
# Copper banded shade and utility niches
for s in (-1,1):
    b.fill(5*s,2,15,5*s,6,15,'cut_sandstone')
    for y in (1,4,6): b.set(5*s,y,16,'cut_sandstone_slab')
    b.fill(2*s,6,15,4*s,6,15,'mud_brick_slab[type=top]')
    b.fill(3*s,5,15,3*s,5,15,'mud_brick_slab[type=top]')
    b.fill(2*s,8,14,5*s,8,14,'sandstone_wall')
    for x,z in ((8,10),(10,8),(12,5)):
        b.fill(s*x,1,z,s*x,6,z,trim)
        b.set(s*x,7,z,'cut_sandstone_slab')
    b.fill(s*6,1,-6,s*6,2,-6,base)
    b.fill(s*5,2,13,s*5,6,13,rust)
b.fill(-2,7,15,2,7,15,blue)
b.set(0,7,15,'chiseled_sandstone')
b.fill(-1,4,-8,1,4,-8,copper)
b.set(0,5,-8,blue)
b.set(0,3,-8,blue)
b.fill(-2,1,-10,2,1,-9,base)
b.fill(7,4,-4,7,4,-2,'dark_oak_slab')
b.fill(5,2,-4,5,2,-3,'spruce_slab')
b.set(5,2,0,'lectern[facing=west]')
# COURT
shots={'approach':orbit(b.bounds(),153,11), 'gate':eye(1,1,38,at=(0,8,0),fov=68),
       'hall':eye(0,1,9,at=(0,3,-6),fov=90),'dais':eye(-6,1,1,at=(1,3,-6),fov=88)}
print(b.bounds())
show(b,shots=shots,quality="good",size=(800,450))
