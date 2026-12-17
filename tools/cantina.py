"""Mos Eisley cantina. The east entrance is the bounty contact's spawn."""
from pathlib import Path
from math import hypot
from buildkit import Build, eye, show

b = Build("cantina")
wall, trim, base = "smooth_sandstone", "cut_sandstone", "mud_bricks"
brass, dark = "waxed_exposed_cut_copper", "dark_oak_planks"
lamp, tile = "ochre_froglight", "packed_mud"
verdigris = "waxed_oxidized_cut_copper"


def arch(x, z, front):
    def row(i, j):
        return (x+i,z+j) if front else (x+j,z+i)
    for i in range(-3,4):
        h = 5-max(0,abs(i)-1)
        for j in (0,1):
            u,v = row(i,j)
            if abs(i)<3:
                b.fill(u,1,v,u,h,v,"air")
            b.fill(u,h+1,v,u,6,v,trim if j else base)
            if abs(i)==3:
                b.fill(u,1,v,u,4,v,brass).set(u,3,v,lamp)
    for i in range(-4,5):
        u,v = row(i,1)
        b.set(u,7,v,"smooth_sandstone_slab")


for x in range(-9,10):
    for z in range(-10,11):
        r = max(abs(x)+1,abs(z),abs(x)+abs(z)-6)
        if r>10:
            continue
        b.set(x,0,z,brass if r==8 else tile)
        if r==10:
            b.fill(x,1,z,x,7,z,wall).fill(x,1,z,x,2,z,base)
            b.set(x,6,z,"terracotta").set(x,9,z,"smooth_sandstone_slab")
        b.set(x,8,z,trim)
        dist = hypot(x,z)
        if dist<7.3:
            b.fill(x,9,z,x,9+int((54-dist**2)**.5*.65),z,wall)

arch(9,0,False)
arch(0,10,True)
b.set(8,0,0,tile)
for y in (8,13):
    b.fill(9,y,0,14,y,0,brass)
for x in range(9,15):
    for y in range(9,13):
        b.set(x,y,0,brass if x==9 else verdigris if x in (10,14) or y in (9,12)
              else "cyan_concrete" if x==12 and y==11 else "sea_lantern")

# Horseshoe counter with an open service end.
for x in range(-3,4):
    for z in range(-3,4):
        d = abs(x)+abs(z)
        if (abs(z)==3 and x<2) or (x==3 and abs(z)<2) or (x==2 and d==4):
            b.set(x,1,z,dark).set(x,2,z,"waxed_exposed_cut_copper_slab")
            b.set(x,6,z,brass)
        if d<=2:
            b.set(x,0,z,"polished_deepslate")
for z in (-1,1):
    b.fill(0,1,z,0,6,z,brass).fill(0,3,z,0,5,z,"quartz_pillar")
b.fill(0,1,0,0,6,0,lamp)
for s in (-1,1):
    for x in (-5,4):
        b.fill(x-2,1,s*8,x+2,1,s*8,"mud_brick_stairs[facing="+("south" if s>0 else "north")+"]")
        b.fill(x-1,1,s*6,x+1,1,s*6,"dark_oak_slab[type=top]")
        b.fill(x,5,s*6,x,7,s*6,"chain").set(x,4,s*6,lamp)

# West bandstand.
b.fill(-8,1,-3,-6,1,3,dark)
b.fill(-5,1,-2,-5,1,2,"dark_oak_stairs[facing=west]")
b.set(-7,2,2,"jukebox")

# Pipe organ, stage lighting and speakers.
for z in range(-4,5):
    b.fill(-9,2,z,-9,6,z,dark)
    h = 6-abs(z)%3
    b.fill(-8,2,z,-8,h,z,"polished_basalt" if z%2 else "lightning_rod")
    b.set(-8,h+1,z,brass)
    if z%2==0:
        b.set(-9,4,z,lamp)
    if abs(z)==4:
        b.fill(-8,1,z,-7,4,z,base).fill(-7,2,z,-7,3,z,"note_block")
    b.set(-8,7,z,brass)
for s in (-1,1):
    b.fill(-6,6,s*4,-6,7,s*4,"chain").set(-6,5,s*4,"lantern[hanging=true]")
    b.set(-6,2,s*3,"note_block")
    # Ventilation and arches separating the booths.
    b.fill(-8,7,4*s,8,7,4*s,base)
    for x in (-8,-2,2,8):
        b.fill(x,1,5*s,x,6,5*s,base)
        b.fill(x,3,5*s,x,5,5*s,"terracotta")
        b.set(x,6,4*s,"mud_brick_stairs[facing="+("south" if s==1 else "north")+",half=top]")
        b.fill(x,6,5*s,x,6,8*s,base)
    for x in (-5,5):
        b.fill(x-1,2,9*s,x+1,4,9*s,"red_terracotta")
        b.fill(x-2,5,9*s,x+2,5,9*s,brass)
        b.fill(x-1,3,9*s,x+1,3,9*s,"orange_stained_glass")
        b.set(x,3,10*s,lamp)
        b.fill(x-1,1,7*s,x+1,1,7*s,"red_carpet")
        b.set(x,2,6*s,"candle[candles=3,lit=true]")
    for x in (-3,0):
        b.set(x,1,4*s,"acacia_slab")
    for x in (-3,1):
        b.set(x,7,3*s,"chain").set(x,5,3*s,"dark_oak_slab[type=top]")
    b.fill(-2,6,2*s,1,6,2*s,brass)
    b.set(3,7,s,"chain")
    b.fill(7,2,5*s,7,5,5*s,"bookshelf")
    b.set(7,1,5*s,dark)
    b.fill(9,2,5*s,9,5,5*s,"terracotta")
    b.fill(9,3,5*s,9,4,5*s,"orange_stained_glass")
    b.fill(8,2,5*s,8,5,5*s,base)
    b.set(8,1,5*s,base)
    b.fill(9,7,4*s,9,7,6*s,brass)
    b.fill(10,1,6*s,10,5,6*s,trim)
    b.fill(10,6,4*s,10,6,6*s,"smooth_sandstone_slab")
    b.fill(-4,7,s,4,7,s,"polished_basalt[axis=x]")
    for x in (-7,7):
        b.fill(x,1,8*s,x,5,8*s,trim)
        b.fill(x,3,8*s,x,4,8*s,brass)
    b.fill(-9,1,s*6,-9,6,s*6,trim)
    for x in (-5,5):
        b.fill(x-1,6,s*10,x+1,6,s*10,brass)
        b.fill(x-1,4,s*10,x+1,4,s*10,"brown_stained_glass")
    b.fill(0,3,s,0,5,s,"light_gray_stained_glass")
b.fill(-9,7,-6,-9,7,6,base)
b.fill(0,2,0,0,4,0,"orange_stained_glass")
b.fill(0,1,-2,0,1,2,dark)
for z in (-2,2):
    b.set(0,2,z,"brewing_stand")
    b.set(-1,1,z,"barrel[facing=up]")
    b.set(-1,2,z,"flower_pot")
b.fill(2,6,-1,2,6,1,brass)

# Roof condensers, recessed intake slots and shaded street benches.
for x in (-6,-2,2,6):
    b.fill(x,1,-10,x,5,-10,"terracotta")
    b.fill(x,2,-10,x,4,-10,brass)
for s in (-1,1):
    b.fill(10,0,s*6,10,0,s*6,trim)
    b.fill(10,1,s*4,10,1,s*5,"smooth_sandstone_stairs[facing=west]")
    b.fill(10,5,s*4,10,5,s*5,"smooth_sandstone_stairs[half=top,facing=west]")
    b.fill(4*s,1,10,6*s,1,10,"terracotta")
    b.fill(4*s,4,11,6*s,4,11,"smooth_sandstone_slab[type=top]")
    b.fill(4*s,5,11,6*s,5,11,"waxed_exposed_cut_copper_stairs[facing=north]")
    b.fill(4*s,1,11,6*s,1,11,"smooth_sandstone_stairs[facing=north]")
    b.fill(4*s,0,11,6*s,0,11,trim)
    b.fill(3*s,9,8,5*s,10,8,brass)
    b.set(4*s,10,8,"polished_basalt[axis=z]")
    b.fill(3*s,11,8,5*s,11,8,"smooth_sandstone_slab")
    b.fill(10,0,3*s,10,0,-3*s,trim)
    b.set(4,1,s,"mud_brick_slab")
    b.set(2,5,s,"lantern[hanging=true]")
    b.fill(-4,1,8*s,-3,1,8*s,"mud_brick_stairs[facing="+("north" if s<0 else "south")+"]")
b.fill(7,9,-5,7,12,-5,base).set(7,13,-5,brass)
b.fill(7,9,-3,7,10,-3,base).set(7,11,-3,brass)
b.fill(6,10,-5,6,10,-3,"polished_basalt[axis=z]")
b.set(6,10,-4,brass)
b.set(6,1,-7,"red_carpet")
b.set(1,1,-1,"barrel[facing=up]").set(1,2,-1,"potted_cactus")
b.set(-3,1,-6,"barrel[facing=up]").set(-3,2,-6,"potted_dead_bush")

out = Path(__file__).resolve().parents[1]/"src/main/resources/data/pinnacleofpower/structures/cantina.nbt"
print(b.save(out),b.bounds())
show(b,shots={"street":eye(26,9,16,at=(0,5,0),fov=74),
              "door":eye(8.4,2.65,.6,at=(-2,3,0),fov=92),
              "stage":eye(-4,2.7,-5,at=(-6,3,1),fov=86),
              "booth":eye(3,2.6,4,at=(5,2,8),fov=93)},size=(840,473),ground=-1)
