"""Jabba's court. Run from the repo root with tools/buildkit on PYTHONPATH, after court_tiles.py."""
from pathlib import Path
from math import hypot, atan2, pi, sin
from buildkit import Build, eye, orbit, show, view, blocks
blocks.MOD = Path('src/main/resources/assets').resolve()
view.OUT = Path('build/buildkit').resolve()
b = Build('desert_court')
sun,salt,soot,iron,rib,boss,grate,amber,blue = [
    'pinnacleofpower:'+n for n in ('sunbaked_plaster','saltworn_plaster','smoked_plaster',
    'court_iron','fluted_bronze','bronze_medallion','pit_grille','court_lamp','watch_light')]
mud,black,brick,brown='mud_bricks','polished_blackstone','deepslate_bricks','brown_terracotta'
red='red_terracotta'
f=b.fill
put=b.set
air=b.air
def disk(x,z,y,r,mat,hole=0):
    for i in range(-int(r),int(r)+1):
        for j in range(-int(r),int(r)+1):
            if hole<=hypot(i,j)<=r:
                put(x+i,y,z+j,mat)

def tower(x,z,r,h):
    # A massive buttressed drum under an overhanging gallery with scalloped eaves.
    main=x==0
    for i in range(-r-4,r+5):
        for j in range(-r-4,r+5):
            d=hypot(i,j)
            if d>r+3.6: continue
            angle=atan2(i,j)
            n=round(2*pi*r/4)
            step=round(angle*n/(2*pi))
            offset=abs(angle*n/(2*pi)-step)
            X,Z=x+i,z+j
            if d<=r+1:
                put(X,0,Z,mud)
            if r-3<=d<=r+.5:
                for y in range(1,h+1):
                    tone=sun
                    if y<=3: tone=brick if y==1 else soot
                    elif y==4 or y==h-3: tone=salt
                    elif y in (h-1,h): tone=iron
                    elif y==h-2: tone=brown
                    elif y in (h//2,h//2+4) and (step%3 or main): tone=salt
                    elif y<h-4 and (y<7+2*sin(i*.77+j*.4)+sin(j*1.4) or
                                        (y+h//3+step*7)%19<2 and (step%4==1)):
                        tone='terracotta'
                    put(X,y,Z,tone)
            if r+.45<d<=r+1.65 and offset<.18:
                f(X,1,Z,X,h-2,Z,soot if step%4==0 else brown)
                for y in (3,h//2,h-3): put(X,y,Z,rib)
                if h>20: f(X,10,Z,X,18,Z,rib)
                put(X,h-2,Z,'mud_brick_slab')
            if r+.3<d<=r+1.05:
                put(X,3,Z,'mud_brick_slab[type=top]')
                put(X,h-4,Z,'cut_red_sandstone_slab[type=top]')
            if r-2.4<=d<=r+1.75:
                put(X,h,Z,mud)
                put(X,h+1,Z,iron)
            if r-1.1<=d<r+.5:
                for y in (h+2,h+3):
                    put(X,y,Z,rib if offset<.14 else blue if y==h+2 and offset>.30 and step%2==0 else 'black_stained_glass')
            if r<d<=r+2.85 and offset<.15:
                f(X,h+1,Z,X,h+4,Z,iron)
                put(X,h+1,Z,rib)
            if r-2.5<=d<=r+3.4:
                put(X,h+4,Z,brown)
                put(X,h+5,Z,salt)
                if d>=r+2.55: put(X,h+4,Z,'mud_brick_slab[type=top]')
                if offset<.12 and d>r+1.9: put(X,h+5,Z,rib)
    # Each smaller drum has a different roof pitch and antenna.
    cap=[r+2.5,r+.8,r-.3,r-1,r-2,r-4,r-7,r-10,r-14,3] if main else [r+2,r+.8,r,r-1,r-3,1]
    for i,rad in enumerate(cap):
        disk(x,z,h+6+i,rad,sun if i!=1 else brown,max(0,rad-5.2))
    if main:
        disk(x,z,h+16,3.2,iron)
        disk(x,z,h+17,2.3,'cut_red_sandstone_slab')
    else:
        f(x,h+12,z,x,h+13,z,'iron_bars')
        put(x,h+14,z,'lightning_rod')

tower(0,0,19,18)
tower(23,-10,7,27)
tower(22,9,6,12)
tower(-21,-9,6,16)
# The shaded entry is offset from the two guard stations.
for z in range(15,25):
    w=9-(z-15)//3
    f(-w,0,z,w,9-(z-15)//4,z,soot)
    f(-w,0,z,w,0,z,black)
    for dx,top in ((4,4),(3,5),(2,6)):
        air(-dx,1,z,dx,top,z)
    if z in (16,20,24):
        for s in (-1,1):
            f(4*s,1,z,4*s,4,z,rib)
            put(3*s,5,z,iron)
            put(4*s,3,z,amber if z!=20 else boss)
            put(2*s,6,z,iron)
        f(-1,6,z,1,6,z,iron)
    f(-2,0,z,2,0,z,grate if z in (16,23) else iron)
for s in (-1,1):
    f(s*5,1,24,s*6,7,25,brown)
    f(s*5,1,26,s*5,6,26,rib)
    put(s*5,5,26,amber)
    f(s*5,7,25,s*6,7,26,'mud_brick_slab')
f(-4,7,25,4,7,25,rib)
f(-4,8,24,4,8,25,'mud_brick_slab')
put(0,7,25,boss)
for z in range(25,30):
    f(-4,0,z,4,0,z,mud if z%2 else brown)
# Bounds include the eroded sandstone terrace, not a rectangular foundation.
for x in range(-34,35):
    for z in range(-29,30):
        if (x,0,z) in b.cells: continue
        d=min(hypot(x,z)-20,hypot(x-23,z+10)-8,hypot(x-22,z-9)-7,hypot(x+21,z+9)-7)
        if d<2+sin(x*.63)*1.3+sin(z*.5):
            put(x,0,z,'red_sandstone' if d<.5 else 'sandstone')
            if d<1.2 and z<15 and d>.5: put(x,1,z,'cut_red_sandstone_slab')
# Footings and buried bounds fix the origin for world generation.
f(-34,-4,-1,34,-4,1,'sandstone')
f(-1,-4,-29,1,-4,29,'sandstone')
disk(0,0,-1,18,brick)
disk(0,0,-2,17,brick)
disk(0,0,-3,16,brick)
disk(0,0,-4,16,black)
for s in (-1,1):
    for i in range(3):
        f(s*(7+i),1,20-i,s*(7+i),6-i,24-i,soot)
        f(s*(7+i),6-i,20-i,s*(7+i),6-i,24-i,'mud_brick_slab')
    f(s*6,1,26,s*6,4,26,iron)
    put(s*6,5,26,'mud_brick_slab')
    f(s*4,1,25,s*4,3,25,iron)
    put(s*3,4,25,'polished_blackstone_slab[type=top]')
    put(s*2,5,25,'polished_blackstone_slab[type=top]')
    put(s*3,6,25,rib)
    for z in (19,22):
        put(s*4,1,z,iron)
        put(s*4,2,z,'lantern')
    f(s*4,1,27,s*4,1,28,'mud_brick_slab')
    f(s*9,4,17,s*9,11,17,rib)
    put(s*9,7,17,amber)
f(-2,6,25,2,6,25,iron)
# A sunken court with a low overhead ring and daylit shafts cut through to the dome.
for x in range(-16,17):
    for z in range(-16,17):
        d=hypot(x,z)
        if d>16.1: continue
        if z<15: put(x,0,z,brown if int(d)%5==0 else 'gray_terracotta')
        if z<15:
            put(x,10,z,soot if d<12 else brown)
            put(x,11,z,mud)
        if 14.8<d<=16 and z<12:
            f(x,1,z,x,9,z,soot if x%3 else brown)
            put(x,1,z,iron)
            put(x,6,z,rib)
        if 10<d<11.5 and z<13: put(x,9,z,mud)
for z in range(-4,16):
    for s in (-1,1):
        put(3*s,0,z,iron if z%4 else boss)
        if z>5: put(4*s,0,z,mud)
for z in (-6,3):
    # Leaded skylights, set into a pair of wells.
    for y in range(10,34):
        disk(0,z,y,2.45,iron if y in (10,11,27,31) else brown,1.65)
        disk(0,z,y,1.65,'air')
    disk(0,z,32,1.65,'light_blue_stained_glass')
    disk(0,z,33,1.65,'air')
    for a in (-1,1):
        for d in (-1,1): put(a,10,z+d,blue)
    for y,r in ((10,3.9),(9,3.45),(8,2.9)):
        disk(0,z,y,r,iron if y!=9 else rib,r-1)
    disk(0,z,7,2.9,'polished_blackstone_slab[type=top]',2.2)
# The recessed grille looks into a lit service tunnel under the throne.
air(-2,-3,-12,2,-1,6)
f(-3,-4,-12,3,-4,6,iron)
for s in (-1,1):
    f(s*3,-3,-12,s*3,-1,6,soot)
    for z in (-10,-4,2,5): put(s*3,-2,z,amber)
for x in range(-2,3):
    for z in range(0,6):
        put(x,0,z,grate if x%2 or z%3==0 else 'black_stained_glass')
f(-2,0,-3,2,0,-1,iron)
for x in (-2,0,2): put(x,0,-2,boss)
# Shaped arches are thick enough to read in profile.
def portal(cx,cz,width,top,turned=False):
    def pillar(u,y,v,yy,mat):
        x,z=(cx+v,cz+u) if turned else (cx+u,cz+v)
        f(x,y,z,x,yy,z,mat)
    for u in range(-width-1,width+2):
        height=top-max(0,abs(u)-(width-4))
        if abs(u)>=width: height=0
        for t in (-1,0,1):
            pillar(u,height+1,t,10,brown if t==0 else soot)
            if height: pillar(u,height+1,t,height+1,mud if t!=0 else iron)
        if height and abs(u)>width-4:
            for t in (-1,1): pillar(u,height,t,height,'mud_brick_slab[type=top]')
    for s in (-1,1):
        for t in (-1,1):
            pillar(s*width,1,t,4,rib)
            pillar(s*width,4,t,4,boss)
            pillar(s*(width+1),3,t,3,amber)
portal(0,-4,7,7)
portal(0,12,6,6)
for s in (-1,1):
    portal(10*s,3,5,6,True)
    portal(10*s,-7,4,5,True)
    for z in (-2,8):
        f(8*s,1,z,9*s,9,z,soot)
        f(8*s,1,z,8*s,6,z,rib)
        put(8*s,3,z,amber)
        put(8*s,5,z,boss)
    # Rising steps into the side galleries
    for z in range(0,7):
        put(s*10,1,z,'mud_brick_stairs[facing='+('east' if s>0 else 'west')+']')
        f(s*11,1,z,s*15,1,z,mud)
# Broad bronze repulsor platform. Keep a clear pad for the large animated Hutt.
f(-5,1,-9,5,1,-5,iron)
f(-4,1,-8,4,1,-6,mud)
for x in range(-5,6):
    put(x,1,-5,boss if x%2==0 else iron)
    put(x,1,-4,'polished_blackstone_slab')
    if abs(x)==5: f(x,2,-9,x,2,-6,'polished_blackstone_slab')
for x in (-4,4):
    f(x,2,-9,x,3,-9,rib)
    put(x,4,-9,amber)
# shadowed niche with fan ribs, brass gas fittings, smoking brazier
for x in range(-6,7):
    z=-11+abs(x)//3
    f(x,1,z,x,9,z,soot)
    h=8-max(0,abs(x)-2)
    f(x,h,z+1,x,9,z+1,brown)
    if abs(x)<4: f(x,1,z+1,x,5,z+1,rib if x%2 else iron)
    put(x,h,z+1,iron)
f(-5,2,-7,-5,4,-7,rib)
put(-5,5,-7,'soul_lantern')
put(4,2,-7,'cauldron')
put(4,3,-7,'lightning_rod')
put(3,2,-7,'lantern')
# Criminal records vault behind the dais, with stairs down to the grille.
# access from the side to avoid the back of the dais
air(-7,-3,-13,-1,-1,-11)
air(-10,1,-13,-6,4,-10)
for i in range(4):
    x=-9+i
    air(x,-i,-12,x,2,-11)
    f(x,-i,-12,x,-i,-11,'deepslate_brick_stairs[facing=west]')
put(-5,-2,-13,amber)
for x in (4,6,8):
    f(x,1,-12,x,4,-12,iron)
    put(x,2,-12,boss)
put(6,3,-12,amber)
# Sunken pipes and a boiler station in the west tower
for x,z,r in ((-21,-9,4),(23,-10,5),(22,9,4)):
    for y in range(1,8): disk(x,z,y,r,'air')
    disk(x,z,8,r+1,soot)
    disk(x,z,0,r,iron)
    disk(x,z,0,r-1,grate)
    for s in (-1,1):
        f(x+s*r,1,z,x+s*r,6,z,rib)
        put(x+s*r,3,z,amber)
    f(x-2,7,z,x+2,7,z,iron)
    put(x,7,z,blue)
for s in (-1,1):
    f(s*13,0,-9,s*21,0,-7,black)
    air(s*12,1,-9,s*21,4,-7)
    f(s*12,5,-9,s*21,5,-7,soot)
    for x in (14,17):
        f(s*x,1,-10,s*x,4,-10,rib)
        put(s*x,3,-10,amber)
        f(s*x,4,-9,s*x,4,-7,iron)
for x in (-23,-21,-19):
    f(x,1,-12,x,5,-12,rib)
    put(x,3,-12,amber)
    put(x,1,-11,'blast_furnace[facing=south]')
    put(x,2,-11,grate)
    f(x,3,-11,x,7,-11,iron)
f(-22,1,-8,-20,1,-8,red)
f(-22,2,-8,-20,2,-8,'polished_blackstone_slab')
put(-21,1,-8,boss)
# A sealed prisoner bay in the eastern tower
for x in range(20,27):
    f(x,1,-12,x,5,-12,'iron_bars')
    put(x,6,-12,iron)
f(21,1,-13,24,1,-13,'smooth_stone_slab')
put(23,3,-14,blue)
# Passage from the east lounge to the musicians' annex
f(14,1,5,22,1,7,mud)
air(14,2,5,22,5,7)
f(14,6,5,22,6,7,brown)
for x in (16,19):
    f(x,2,4,x,5,4,rib)
    put(x,3,4,amber)
f(20,1,11,24,1,11,'note_block')
for x in (20,24):
    f(x,2,11,x,4,11,grate)
    put(x,3,11,boss)
put(22,2,11,'jukebox')
# Lounge, serving niches and communal tables
for z in (1,5):
    f(-14,2,z,-12,2,z,'dark_oak_stairs[facing='+('north' if z==1 else 'south')+']')
    f(-14,2,z+1,-13,2,z+1,'dark_oak_slab[type=top]')
    put(-13,3,z+1,'lantern')
f(13,2,0,13,2,4,iron)
f(13,3,0,13,3,4,'dark_oak_slab')
for z in (0,2,4):
    put(13,2,z,boss)
    put(15,3,z,amber)
    put(15,4,z,rib)
    put(15,2,z,'barrel[facing=west]')
for s in (-1,1):
    f(6*s,1,1,6*s,1,5,'dark_oak_stairs[facing='+('east' if s>0 else 'west')+']')
    for z in (1,4):
        put(s*5,1,z,'dark_oak_slab[type=top]')
        put(s*5,2,z,'lantern' if z==4 else 'flower_pot')
    f(s*7,1,10,s*8,2,10,iron)
    put(s*7,3,10,'lantern')
# Slotted shooting galleries, bypass rails and service lines interrupt the exposed masonry.
for x,z,r,h in ((0,0,19,18),(23,-10,7,27),(22,9,6,12),(-21,-9,6,16)):
    for dx,dz in ((0,-1),(1,0),(-1,0),(0,1)):
        if not x and dz==1: continue
        for offset in (-2,2):
            u=x+dx*r+offset*dz
            v=z+dz*r+offset*dx
            for y in (6,h-7):
                if y<5: continue
                f(u,y,v,u,y+2,v,iron)
                put(u,y+1,v,grate)
                put(u+dx,y-1,v+dz,'mud_brick_slab[type=top]')
                put(u+dx,y+3,v+dz,'mud_brick_slab')
                if v+dz>13: put(u,y+1,v,blue)
    if h>20:
        f(x+r,6,z-1,x+r,23,z-1,rib)
        f(x+r+1,6,z-1,x+r+1,23,z-1,iron)
        for y in (7,12,17,22): put(x+r+1,y,z-1,boss)
# Arch soffits and conduits across the promenade
for s in (-1,1):
    for z in (0,6):
        f(3*s,9,z,8*s,9,z,iron)
        f(5*s,8,z,8*s,8,z,rib)
        f(7*s,7,z,8*s,7,z,brown)
        put(7*s,6,z,'mud_brick_slab[type=top]')
    f(6*s,8,1,6*s,8,5,rib)
    f(7*s,6,-1,7*s,6,7,iron)
    for z in (0,3,6):
        put(7*s,6,z,boss)
    for z in (-8,4):
        f(12*s,6,z,14*s,6,z,rib)
        put(12*s,5,z,'chain')
        put(12*s,4,z,'soul_lantern[hanging=true]')
    f(s*3,5,16,s*3,5,24,iron)
    for z in (17,19,22):
        put(s*3,5,z,rib)
    # Slit lamps behind the upper transoms, above patterned fabric.
    f(s*5,3,-9,s*5,6,-9,'red_nether_bricks')
    put(s*5,4,-9,boss)
    f(s*3,5,-9,s*3,6,-9,blue)
    f(s*2,6,-9,s*2,6,-9,iron)
    put(s*2,5,-9,'soul_lantern[hanging=true]')
# Asymmetric seat furniture and a drink service beside the throne
put(-4,2,-7,'dark_oak_slab[type=top]')
put(-4,3,-7,'flower_pot')
put(-4,2,-5,'cauldron')
put(4,2,-6,boss)
put(4,3,-6,'brewing_stand')
for x,z in ((6,-7),(-6,-8),(-9,10),(14,3),(-20,-7)):
    put(x,1,z,'barrel[facing=up]')
    put(x,2,z,'lantern')
for z in (12,15):
    for x in (-2,2):
        put(x,0,z,grate)
# Industrial ductwork, steam risers, musical stage and lower service door
f(-24,5,-11,-19,5,-11,rib)
f(-21,5,-11,-21,5,-6,iron)
put(-21,5,-7,amber)
for x in (-22,-20): put(x,2,-8,'red_terracotta')
f(21,1,9,23,1,10,'dark_oak_slab')
put(22,7,8,amber)
f(15,2,7,15,3,7,grate)
for z in (-8,-5):
    for s in (-1,1):
        if z==-5: f(14*s,1,z,14*s,3,z,iron)
        else: put(s*15,4,z,amber)
# Lookout reached from the west booths. Preserve both shafts through the roof.
for y in range(33,36):
    disk(0,3,y,1.65,'air')
disk(0,3,35,2.45,iron,1.65)
for x in range(-17,18):
    for z in range(-17,18):
        d=hypot(x,z)
        if d>17.6 or min(hypot(x,z-3),hypot(x,z+6))<=2.45: continue
        put(x,19,z,iron if 12<d<14 or abs(x)==6 else brick if d<10 else mud)
        if 9.2<d<=10.3 and abs(x)>2 and abs(z)>2:
            put(x,20,z,'mud_brick_slab')
for s in (-1,1):
    for x,z in ((6,11),(11,6),(6,-11),(11,-6),(5,0)):
        f(s*x,20,z,s*x,23,z,rib)
        put(s*x,21,z,amber)
        put(s*x,23,z,iron)
    for z in (-15,15):
        f(s*2,20,z,s*5,20,z,iron)
        put(s*2,21,z,'lightning_rod')
        put(s*4,21,z,'polished_blackstone_slab')
        put(s*5,20,z,blue)
    for z in (-5,6):
        put(s*14,20,z,'barrel[facing=up]')
        put(s*14,21,z,'lantern')
f(-14,2,3,-14,20,3,rib)
f(-13,2,3,-13,20,3,'ladder[facing=east]')
# Crown of the tall watchtower and alternating bands across its exposed flanks.
for y in (9,16,22):
    for i in range(-7,8):
        for j in range(-7,8):
            if 6.6<hypot(i,j)<=7.6 and i>0:
                put(23+i,y,-10+j,rib if y==16 else salt)
# The rail of the small bandstand and stepped sides of the gate.
for s in (-1,1):
    f(22+s*2,1,10,22+s*2,1,10,iron)
    put(22+s*2,2,10,'soul_lantern')
    for z in (20,22,24):
        x=s*(9-(z-20)//2)
        f(x,1,z,x,6-(z-20)//2,z,rib)
        put(x,3,z,boss)
        put(x,7-(z-20)//2,z,'mud_brick_slab')
# Service ribs frame the lower passage and emergency pump.
for s in (-1,1):
    for z in (-9,-6,-2,4):
        f(s*2,-3,z,s*2,-1,z,rib)
        put(s*2,-2,z,iron)
        put(s,-1,z,'polished_blackstone_slab[type=top]')
    f(s*2,-3,-5,s*2,-3,3,'mud_brick_slab')
    put(s*2,-3,5,'barrel[facing=up]')
    put(s*2,-2,5,'lantern')
f(-1,-3,6,1,-1,6,grate)
put(0,-2,6,boss)
put(1,-2,6,blue)
if __name__=='__main__':
    shots={'skyline':eye(33,5,74,at=(3,16,0),fov=64),'gate':eye(-16,1,64,at=(2,16,0),fov=68),
           'hall':eye(0,1,9,at=(0,3,-6),fov=90),'dais':eye(-6,1,1,at=(1,3,-6),fov=92),
           'vault':eye(11,1,-8,at=(22,2,-8)), 'lounge':eye(-7,1,3,at=(10,3,3)),
           'boiler':eye(-18,1,-9,at=(-21,2,-11)), 'portico':eye(0,1,23,at=(0,2,0)),
           'annex':eye(19,2,7,at=(22,2,11)), 'cells':eye(22,1,-7,at=(23,2,-12)),
           'undercroft':eye(0,-3,-10,at=(0,-3,2)), 'lookout':eye(-11,20,3,at=(2,21,-11)), 'club':eye(10,2,3,at=(14,3,2))}
    print(b.bounds())
    show(b,shots=shots,quality="good",size=(896,504),sun=(30,52),biome=("E4C289","A79568"))
    folder=view.OUT/b.name
    view.render(folder/'desert_court.nbt',dict(list(shots.items())[:2]),folder,b.bounds()[:3],
                quality="good",size=(1280,720),ground=0,sun=(30,52),biome=("E4C289","A79568"),sheet=False)
