"""Mos Eisley cantina. Local origin is the band and patron spawn reference."""
from math import hypot
from pathlib import Path
from buildkit import Build, eye, show

b = Build("cantina")
pop = "pinnacleofpower:"
wall, trim, base = (pop+n for n in ("sunbaked_plaster", "saltworn_plaster", "smoked_plaster"))
brass, rib, lamp = (pop+n for n in ("sun_brass", "fluted_bronze", "amber_windows"))
tile, dark = "packed_mud", "dark_oak_planks"


def fitting(x, y, z, name, facing="north", style=None):
    variant = "" if style is None else f",style={style}"
    b.set(x, y, z, f"{pop}{name}[facing={facing}{variant}]")


# Clipped corners keep the market frontage and the workshop lane open.
for x in range(-10,10):
    for z in range(-13,14):
        r = max(x+4, 3-x, abs(z), abs(x)+abs(z)-7)
        if r > 13:
            continue
        b.set(x,0,z, pop+"bronze_inlay" if r==12 else tile)
        if r==13:
            b.fill(x,1,z,x,7,z,wall).fill(x,1,z,x,2,z,base)
            b.set(x,6,z,trim).set(x,9,z,"smooth_sandstone_slab")
        b.set(x,8,z,trim)
        d = hypot(x,z)
        if d<8:
            b.fill(x,9,z,x,9+int((64-d*d)**.5*.62),z,wall)


def portal(x, z, south):
    for i in range(-3,4):
        for j in (0,1):
            u,v = (x+i,z+j) if south else (x+j,z+i)
            h = 5-max(0,abs(i)-1)
            b.set(u,0,v,tile).fill(u,1,v,u,h,v,"air")
            b.fill(u,h+1,v,u,7,v,trim if j else base)
            if abs(i)==3:
                b.fill(u,1,v,u,4,v,rib).set(u,3,v,lamp)
            b.set(u,8,v,"smooth_sandstone_slab")


portal(9,0,False)
portal(0,12,True)
# Bounties.spawn uses the packed mud threshold to distinguish the room from its roof.
b.fill(8,0,-2,8,0,2,tile)
for z in (-2,2):
    b.set(10,6,z,pop+"bronze_medallion")
b.fill(10,7,-1,10,7,1,rib)

# Booth openings and lower vaults.
for s in (-1,1):
    for x in (-9,-2,2,8):
        b.fill(x,1,7*s,x,7,7*s,base)
        b.fill(x,1,8*s,x,7,11*s,wall)
    for x in range(-9,9):
        h = min(5, 2+min(abs(x-p) for p in (-9,-2,2,8)))
        b.fill(x,h+1,s*7,x,7,s*7,wall)
        b.fill(x,6,8*s,x,7,10*s,base)
    b.fill(-8,7,s*6,8,7,s*6,base)

# Illuminated horseshoe, open to the west for the bartender.
for x in range(-3,5):
    for z in range(-4,5):
        d = max(abs(z),x,x+abs(z)-2)
        if d>4:
            continue
        b.set(x,0,z,pop+"pit_grille" if d==3 else "polished_deepslate")
        b.set(x,6,z,base if d==4 else trim)
        if d==4:
            face = "east" if x>=abs(z) else "south" if z>0 else "north"
            fitting(x,1,z,"counter",face,0)
            b.set(x,0,z,"ochre_froglight")
            b.set(x,5,z,"dark_oak_slab[type=top]")
            if x==-3 or x==4 and abs(z)==2:
                b.set(x,7,z,"chain")
        if d==3:
            b.set(x,5,z,brass)
for s in (-1,1):
    face = "south" if s>0 else "north"
    for x in (-3,-1,2):
        fitting(x,1,s*5,"bar_stool","north" if s>0 else "south")
    for x in (-2,1):
        fitting(x,2,s*4,"countertop",face,(x+s)%5)
    for x in (-2,0,2):
        b.set(x,4,s*3,"lantern[hanging=true]")
    for z in (1,2):
        fitting(0,1,z*s,"worn_counter","east",z)
    b.set(0,2,2*s,"brewing_stand")
    b.set(-1,1,s*2,"barrel[facing=up]")
    b.fill(0,2,s,0,4,s,rib)
    b.set(0,3,s,"honey_block")
    b.fill(0,5,0,0,5,2*s,brass)
    fitting(5,1,s,"bar_stool","west")
    fitting(4,2,s,"countertop","east",1 if s>0 else 3)
    b.set(3,4,s,"lantern[hanging=true]")
b.fill(0,1,0,0,4,0,"ochre_froglight")
b.set(-1,2,-2,"potted_cactus")
b.set(-1,2,2,"flower_pot")

# Raised west stage with banks of resonators, monitors and downlights.
b.fill(-9,1,-4,-6,1,4,dark)
b.fill(-5,1,-2,-5,1,2,"dark_oak_stairs[facing=west]")
b.set(-7,2,2,"jukebox")
for z in range(-4,5):
    h = 6-abs(z)%3
    b.fill(-9,2,z,-9,h,z,rib if z%2 else "polished_basalt")
    b.set(-9,h+1,z,lamp)
    b.fill(-8,7,z,-6,7,z,base)
    if z%2==0:
        fitting(-7,6,z,"strip_light")
for s in (-1,1):
    b.fill(-8,2,4*s,-6,4,4*s,base)
    b.fill(-6,2,4*s,-6,3,4*s,"note_block")
    b.set(-6,4,4*s,pop+"bronze_medallion")
    b.fill(-6,5,4*s,-6,6,4*s,"chain")
    for x in (-5,5):
        face = "north" if s>0 else "south"
        b.fill(x-2,0,s*8,x+2,0,s*11,pop+"oxblood_tile")
        b.fill(x-1,1,s*12,x+1,1,s*12,"mud_brick_stairs[facing="+("south" if s>0 else "north")+"]")
        b.fill(x-1,3,s*13,x+1,3,s*13,lamp)
        b.fill(x-1,4,s*12,x+1,4,s*12,"dark_oak_slab[type=top]")
        for side in (-1,1):
            for z in (9,10,11):
                fitting(x+side*2,1,s*z,"bespin_shell_chair","west" if side>0 else "east")
        fitting(x,1,s*10,"pedestal_table")
        fitting(x,2,s*10,"countertop",face,4 if x*s>0 else 1)
        b.set(x,5,s*10,"chain").set(x,4,s*10,"lantern[hanging=true]")
    for x in (-9,-2,2,8):
        b.fill(x,1,s*7,x,3,s*7,rib).set(x,3,s*7,pop+"bronze_medallion")

# Projecting enamel sign, vent stacks and recessed service grilles.
for x in range(9,15):
    for y in range(8,14):
        b.set(x,y,0,brass if x==9 or y in (8,13) else
              "waxed_oxidized_cut_copper" if x in (10,14) or y in (9,12)
              else "cyan_concrete" if x==12 else lamp)
for s in (-1,1):
    for x in (-5,5):
        if s<0:
            b.fill(x-1,4,14*s,x+1,4,14*s,"smooth_sandstone_slab[type=top]")
            b.fill(x-1,1,14*s,x+1,1,14*s,"smooth_sandstone_stairs[facing=south]")
            b.fill(x-1,0,14*s,x+1,0,14*s,trim)
        b.fill(x-1,9,9*s,x+1,10,9*s,rib)
        b.set(x,10,9*s,pop+"pit_grille")
        b.fill(x-1,11,9*s,x+1,11,9*s,"smooth_sandstone_slab")
    for x in (-10,9):
        for z in (5,8):
            b.fill(x,1,s*z,x,6,s*z,trim)
            b.fill(x,3,s*z,x,4,s*z,rib)
        b.fill(x,3,s*6,x,4,s*7,pop+"pit_grille")
    b.fill(-10,1,2*s,-10,7,2*s,rib)
    b.fill(-10,3,2*s,-10,4,2*s,lamp)
for z,h in ((-5,13),(-3,11)):
    b.fill(7,9,z,7,h-1,z,base).set(7,h,z,brass)

# Back bar and overhead service pipes.
for x in (-1,1):
    b.fill(x,3,0,x,5,0,pop+"air_duct[axis=y]")
    b.set(x,2,0,brass).set(x,1,0,rib)
    b.fill(x,2,-13,x,5,-13,rib)
    b.set(x,3,-13,lamp)
b.fill(0,1,-12,0,2,-12,"barrel[facing=south]")
for x in (-1,1):
    fitting(x,1,-12,"worn_counter","south",1)
    fitting(x,2,-12,"countertop","south",x+2)

# Side rails, service drops and scalloped trim along the arcade.
for s in (-1,1):
    for x in (-5,0,5):
        b.fill(x-1,6,s*7,x+1,6,s*7,base)
        b.fill(x-1,6,s*6,x+1,6,s*6,"mud_brick_slab[type=top]")
    b.fill(-3,5,2*s,2,5,2*s,pop+"air_duct[axis=x]")
    for x in (-2,2):
        b.set(x,4,2*s,"chain")
        b.set(x,3,2*s,"lantern[hanging=true]")
    for x in (-5,5):
        b.fill(x-1,5,13*s,x+1,5,13*s,rib)
        b.fill(x-1,6,13*s,x+1,6,13*s,trim)
    b.set(2*s,6,13,pop+"bronze_medallion")
    fitting(s,3,9,"wall_monitor","west" if s>0 else "east")
    b.fill(9,5,5*s,9,5,8*s,"smooth_sandstone_stairs[facing=west,half=top]")
    b.fill(9,2,5*s,9,2,8*s,"smooth_sandstone_stairs[facing=west]")

out = Path(__file__).resolve().parents[1]/"src/main/resources/data/pinnacleofpower/structures/cantina.nbt"
print(b.save(out),b.bounds())
show(b,shots={"street":eye(27,10,21,at=(0,5,0),fov=77),
              "door":eye(9,1,0,at=(-2,2.4,0),fov=88),
              "stage":eye(-2,1,-6,at=(-7,2.8,0),fov=88),
              "booth":eye(4,1,6,at=(5,2,10),fov=90),
              "bar":eye(6,1,-5,at=(0,2.6,0),fov=84),
              "aisle":eye(0,1,12,at=(0,2,0),fov=84,light="vanilla")},size=(840,473),ground=-1)
