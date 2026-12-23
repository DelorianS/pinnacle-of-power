"""Mos Eisley outer districts. Rebuild the town's reusable modules with python tools/eisley.py."""
from math import hypot, sqrt
from pathlib import Path
from buildkit import Build, eye, show

OUT = Path(__file__).resolve().parents[1]/"src/main/resources/data/pinnacleofpower/structures/eisley"
P = "pinnacleofpower:"
sun, salt, base, iron, rib, grille, light, watch, brass = (P+n for n in (
    "sunbaked_plaster", "saltworn_plaster", "smoked_plaster", "court_iron", "fluted_bronze",
    "pit_grille", "court_lamp", "watch_light", "bronze_medallion"))
cut, slab = "cut_sandstone", "smooth_sandstone_slab"


def dome(b, x, y, z, radius):
    for i in range(-radius, radius+1):
        for j in range(-radius, radius+1):
            if hypot(i,j) > radius+.25:
                continue
            h = int(.73*sqrt((radius+.25)**2-i*i-j*j))
            b.fill(x+i,y,z+j,x+i,y+h,z+j,salt)
    b.set(x,y+int((radius+.25)*.73)+1,z,brass)


def shop(kind):
    b = Build(kind)
    h = dict(lodge=6, dyehouse=5, garage=7, tea=5)[kind]
    b.fill(-6,0,-5,6,0,5,"packed_mud")
    b.ring(-6,1,-5,6,h,5,sun).ring(-6,1,-5,6,1,5,base)
    b.fill(-6,h,-5,6,h,5,salt).ring(-6,h+1,-5,6,h+1,5,slab)
    b.air(-2,1,5,2,4,5)
    if kind != "garage":
        dome(b, -2 if kind!="tea" else 2,h+1,-1,4 if kind!="dyehouse" else 3)
    sail = dict(lodge="red", tea="cyan", garage="brown", dyehouse="orange")[kind]
    for side in (-1,1):
        # Buttresses, screened side windows, threshold and a sheltered bench.
        for z in (-4,0,4):
            x=side*7
            b.fill(x,1,z,x,h-2,z,base).set(x,h-1,z,slab)
            b.set(x,2,z,rib)
        for z in (-2,2):
            b.fill(side*6,2,z-1,side*6,3,z,"gray_stained_glass")
            b.set(side*6,3,z,grille)
            b.fill(side*7,1,z-1,side*7,1,z+1,slab)
        x=side*3
        b.fill(x,1,6,x,4,6,salt).set(x,3,6,light)
        b.set(x,1,6,base).set(x,5,6,brass)
        b.fill(x,2,-5,x+side,3,-5,grille)
        b.fill(x,1,-6,x+side,1,-6,slab)
        b.fill(x,1,8,x,4,8,"stripped_mangrove_log[axis=y]").set(x,5,8,iron)
        b.set(2*side,4,5,"smooth_sandstone_stairs[half=top,facing="+("east" if side==1 else "west")+"]")
        b.fill(4*side,2,5,5*side,3,5,"gray_stained_glass")
        b.fill(4*side,1,6,5*side,1,6,"mud_brick_stairs[facing=north]")
        b.fill(3*side,h-1,-4,3*side,h-1,4,"stripped_acacia_log[axis=z]")
        b.set(3*side,h-2,0,light)
        if kind=="garage":
            b.fill(3*side,1,5,3*side,4,6,"air").set(2*side,4,5,"air")
            b.fill(side*5,1,6,side*5,6,6,iron).fill(5*side,3,6,5*side,4,6,light)
            b.fill(6*side,h+1,-4,6*side,h+1,4,rib)
            b.fill(5*side,h+1,0,5*side,h+3,0,iron).set(5*side,h+4,0,"mud_brick_slab")
        if kind=="tea":
            b.fill(side*6,1,8,side*6,4,8,rib)
            b.fill(side*4,5,6,side*6,5,8,"cyan_wool")
            b.fill(side*4,1,8,side*5,1,8,"mangrove_stairs[facing=south]")
            b.set(5*side,1,7,"dark_oak_slab[type=top]").set(5*side,2,7,"flower_pot")
        if kind=="dyehouse":
            b.fill(side*6,1,5,side*6,7,5,salt)
            b.set(side*6,6,5,brass).set(side*6,8,5,slab)
            b.fill(4,6,-3,5,7,1,base).fill(4,8,-3,5,8,1,grille)
    for x in range(-4,5):
        b.fill(x,5,6,x,5,8,("white" if abs(x)==3 else sail)+"_wool")
        b.set(x,4,8,"mud_brick_slab[type=top]" if x%2 else "smooth_sandstone_slab[type=top]")
    if kind=="garage":
        b.fill(-3,5,6,3,5,8,rib).fill(-2,4,8,2,4,8,"air")
        b.fill(-1,5,8,1,5,8,light)
    b.fill(-1,1,-6,1,h,-6,rib).fill(-1,2,-6,1,3,-6,iron)
    b.fill(-1,h+1,-5,1,h+1,-3,grille)
    b.set(0,h+2,-4,"lightning_rod")
    b.fill(-2,0,5,2,0,8,cut)
    # Open-front businesses. The aisle in the middle continues all the way to the back counter.
    b.fill(-4,1,-4,4,1,-4,"mud_bricks").fill(-4,2,-4,4,2,-4,"dark_oak_slab")
    b.fill(-1,2,-5,1,3,-5,light)
    if kind=="garage":
        for x in (-4,0,4):
            b.fill(x,h,-4,x,h,4,rib).fill(x-1,h,-4,x-1,h,4,"light_blue_stained_glass")
        for x in (-3,3):
            b.fill(x,0,-3,x,0,4,grille)
            b.set(x,1,0,"anvil").set(x,1,-2,"smithing_table")
            b.fill(x,3,0,x,h-1,0,"chain").set(x,2,0,"grindstone[face=ceiling]")
        b.fill(-5,1,2,-4,2,3,"barrel[facing=east]")
    elif kind=="dyehouse":
        for i,colour in enumerate(["red","yellow","orange","cyan"]):
            b.fill(-5,1,i-2,-4,1+i%3,i-2,colour+"_wool")
            b.set(5,1,i-2,"water_cauldron[level=3]")
        b.set(4,1,2,"loom").set(-4,1,2,"loom")
    else:
        b.fill(-2,1,-2,2,1,3,sail+"_carpet")
        for side in (-1,1):
            x=side*5
            b.fill(x,1,-2,x,1,2,"mangrove_stairs[facing="+("east" if side==1 else "west")+"]")
            for z in (-1,2):
                b.set(side*3,1,z,"dark_oak_slab[type=top]").set(side*3,2,z,"flower_pot")
        if kind=="tea":
            b.set(3,2,-4,"smoker").set(-3,2,-4,"cauldron")
        else:
            b.fill(-4,3,-5,-2,4,-5,"bookshelf").set(4,1,3,"cartography_table")
    return b


def berth():
    b=Build("freight")
    for x in range(-20,21):
        for z in range(-20,21):
            r=hypot(x,z)
            if r>20.5:
                continue
            if r<15.5:
                line = r>=14 or 10<r<11 or (abs(x)<=1 or abs(z)<=1) and r<=10
                b.set(x,-4,z,"yellow_terracotta" if line else "smooth_stone")
                b.fill(x,-3,z,x,0,z,"air")
                if 12<r<14 and min(abs(x),abs(z))==3:
                    b.set(x,-4,z,light)
            else:
                top = 3 if r<17 else 2 if r<19 else 1
                b.fill(x,-4,z,x,top,z,sun).set(x,top,z,salt)
                if r<16.8:
                    b.set(x,-3,z,iron).set(x,0,z,rib).set(x,2,z,cut)
                    if min(abs(x),abs(z))%5==0:
                        b.set(x,-1,z,light)
    for direction in ("south","east","west","north"):
        f=b.frame(0,0,0,direction)
        for j in range(13,21):
            f.air(-3,-3,j,3,3,j)
            floor=min(0,j-17)
            f.fill(-3,-4,j,3,floor,j,base)
            if j<17:
                f.fill(-3,floor+1,j,3,floor+1,j,"smooth_sandstone_stairs[facing=south]")
            else:
                f.fill(-3,0,j,3,0,j,cut)
        for x in (-4,4):
            f.fill(x-1,-3,15,x+1,4,16,iron).fill(x,1,15,x,4,16,rib)
            f.fill(x-1,5,15,x+1,5,16,slab).set(x,3,15,light).set(x,3,16,light)
            f.fill(x,1,17,x,3,19,base).set(x,2,19,light)
        f.fill(-2,-3,12,2,0,12,"air")
        f.fill(9,-3,9,10,-2,10,"barrel[facing=north]")
        f.set(9,-1,9,watch)
    return b


def cistern():
    b=Build("cistern")
    for x in range(-8,9):
        for z in range(-8,9):
            r=hypot(x,z)
            if r>8.5:
                continue
            b.set(x,0,z,cut)
            if 6.5<r<=7.5:
                b.fill(x,1,z,x,6,z,sun)
            b.set(x,7,z,salt)
            if r<=4.5:
                b.fill(x,8,z,x,17,z,sun)
            if r<=6.5:
                b.fill(x,18,z,x,22,z,base)
    dome(b,0,23,0,6)
    b.air(-2,1,5,2,4,8)
    for direction in ("south","east","west","north"):
        f=b.frame(0,0,0,direction)
        f.fill(-1,9,4,1,16,4,grille).fill(0,10,4,0,15,4,light)
        f.fill(-2,19,6,2,21,6,iron).fill(-1,20,6,1,20,6,watch)
        f.fill(-1,1,6,1,3,8,"air")
        for x in (-3,3):
            f.fill(x,1,7,x,5,7,base).set(x,4,7,light)
            f.fill(x,8,3,x,17,3,rib)
            f.fill(x,18,5,x,22,5,salt)
            f.set(x,8,7,slab)
    for y,r in ((8,6),(17,5),(18,6),(22,6)):
        for x in range(-r,r+1):
            for z in range(-r,r+1):
                if r-.5<hypot(x,z)<r+.5:
                    b.set(x,y,z,rib)
    b.ring(-2,1,-2,2,1,2,cut).fill(-1,1,-1,1,1,1,"water[level=0]")
    b.fill(0,1,0,0,6,0,rib).set(0,4,0,light)
    for x in (-3,3):
        for z in (-3,3):
            b.set(x,1,z,"water_cauldron[level=3]").set(x,6,z,light)
    return b


def souk():
    b=Build("souk")
    b.fill(-13,0,-7,13,0,7,cut)
    for s in (-1,1):
        for x in (-12,-4,4,12):
            b.fill(x-1,1,s*6,x+1,6,s*6,sun)
            b.fill(x-1,1,s*6,x+1,2,s*6,base)
            b.fill(x,1,s*7,x,7,s*7,rib).set(x,4,s*7,light)
            b.fill(x,6,-6,x,6,6,"stripped_acacia_log[axis=z]")
        b.fill(-13,7,s*6,13,7,s*6,salt)
        for x in (-8,0,8):
            b.fill(x-2,6,6*s,x+2,6,6*s,salt)
            for side in (-1,1):
                b.set(x+side*2,5,6*s,"smooth_sandstone_stairs[half=top,facing="+("east" if side>0 else "west")+"]")
            if x:
                b.fill(x-2,1,s*4,x+2,1,s*4,base)
                b.fill(x-2,2,s*4,x+2,2,s*4,"dark_oak_slab")
                b.set(x,2,s*4,"barrel[facing=up]").set(x,3,s*4,"flower_pot")
                b.fill(x-1,1,s*7,x+1,1,s*7,grille)
                b.set(x,2,s*7,"barrel")
            b.set(x,5,s*3,light).fill(x,6,s*3,x,7,s*3,"chain")
    for x in range(-13,14):
        for z in range(-6,7):
            if abs(x)%8==4:
                b.set(x,8,z,rib)
            elif abs(x)%8!=3:
                colour = "white" if abs(z)==4 else "cyan" if abs(x)<4 else "orange"
                b.set(x,8+abs(z)//3,z,colour+"_wool")
    for x in (-12,-4,4,12):
        b.fill(x,7,-6,x,7,6,rib)
    for z in (-6,6):
        b.fill(-13,8,z,13,9,z,salt).fill(-13,10,z,13,10,z,slab)
        for x in (-12,-4,4,12):
            b.fill(x,8,z,x,10,z,rib).set(x,11,z,slab)
        for x in (-8,0,8):
            b.fill(x-2,8,z,x+2,8,z,grille).set(x,8,z,light)
            b.fill(x-2,9,z,x+2,9,z,"cyan_wool" if x==0 else "orange_wool")
    return b


if __name__ == "__main__":
    for b in (shop("lodge"),shop("tea"),shop("dyehouse"),shop("garage"),berth(),cistern(),souk()):
        print(b.save(OUT/(b.name+".nbt")), b.bounds())
        big = b.name in ("freight", "cistern")
        show(b, shots={"approach":eye(21,18,43,at=(0,11 if b.name=="cistern" else 0,0),fov=76) if big
                                      else eye(12,6,20,at=(0,4,0),fov=82),
                       "roof":eye(-20,37,-26,at=(0,6,0),fov=72) if big else eye(-15,19,-14,at=(0,4,0),fov=71),
                       "inside":eye(1,-3 if b.name=="freight" else 1,4,at=(-2,2,-3),fov=98),
                       "street":eye(-10,1,25,at=(1,4,2),fov=82,light="vanilla")},
             size=(680,382),ground=-5 if b.name=="freight" else -1)
