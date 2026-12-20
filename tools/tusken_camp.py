"""Three hide lodges around the signal fire. Coordinates relative to hearth."""
from buildkit import Build, show, eye, orbit

b = Build("tusken_camp")
with b.scenery():
    b.fill(-16,-1,-16,16,-1,16,"sandstone")
    b.fill(-16,0,-16,16,0,16,"sand")

def lodge(cx,cz,face,r):
    f = b.frame(cx,0,cz,face)
    for y in range(1,r+4):
        radius = r-max(0,y-3)
        for x in range(-radius,radius+1):
            for z in range(-radius,radius+1):
                a,d = sorted((abs(x),abs(z)))
                if a+d>radius*2-radius//2 or (d<radius-(y>=3) and a+d<radius*2-radius//2-2*(y>=3)):
                    continue
                if abs(x)<=1 and z==r and y<=3:
                    continue
                f.set(x,y,z, "packed_mud" if y<3 else "brown_wool" if y==3 else "terracotta" if y==4 else {0:"red_terracotta",10:"brown_terracotta",-10:"terracotta"}[cx])
    for x,z in [(r,0),(-r,0),(0,-r),(r-1,-r+1),(-r+1,-r+1)]:
        f.post(x,z,1,4,"stripped_dark_oak_log")
        f.set(x,5,z,"dark_oak_fence")
    f.fill(0,r+4,0,0,r+5,0,"dark_oak_fence")
    f.set(0,r+6,0,"skeleton_skull")
    f.rug(-2,-2,2,1,1,"orange","brown")
    f.set(0,1,-r+1,"barrel")
    f.set(0,2,-r+1,"lantern")
    for x in (-2,2):
        f.set(x,1,-r+1, {0:"loom",10:"smoker",-10:"fletching_table"}[cx])
        f.set(x,1,0,"spruce_stairs[facing="+("east" if x>0 else "west")+"]")
    for x in (-2,2):
        f.post(x,r+1,1,4,"stripped_spruce_log")
    f.fill(-2,4,r+1,2,4,r+1,"spruce_slab")
    f.set(0,4,r+1,"dark_oak_planks")
    f.set(0,3,r+1,"lantern[hanging=true]")

lodge(0,-9,"south",5)
lodge(-10,2,"east",4)
lodge(10,2,"west",4)
b.set(0,1,0,"campfire")
for side in (-1,1):
    f = b.frame(side*10,0,11,"south")
    for x in range(-5,6):
        for z in range(-3,4):
            if abs(x)==5 or abs(z)==3:
                if z==-3 and abs(x)<=1: continue
                if abs(x)==5 and abs(z)==3:
                    f.post(x,z,1,2,"stripped_spruce_log")
                else:
                    f.set(x,1,z,"dark_oak_fence")
    f.set(0,1,2,"water_cauldron[level=3]")
    f.fill(-4,1,1,-3,1,2,"hay_block")
    b.post(side*3,10,1,5,"stripped_dark_oak_log")
    b.set(side*3,6,10,"lantern")
    b.set(side*2,1,0,"spruce_stairs[facing="+("east" if side>0 else "west")+"]")
    b.fill(side*3,5,9,side,5,9,"dark_oak_log[axis=x]")
    b.set(side*3,5,9,"dark_oak_log[axis=z]")
    b.set(side,4,9,"lantern[hanging=true]")
    b.fill(side*2,3,9,side*2,4,9,"red_wool")
    b.set(side*2,2,9,"orange_wool")
    for i in range(3):
        b.set(side*(5+i),1,-4,"barrel[facing=up]")
    b.set(side*6,2,-4,"hay_block")
for z in range(2,17):
    for x in range(-1,2):
        if (x+z*3)%7: b.set(x,0,z,"sandstone" if (x+z)%4 else "packed_mud")
b.set(0,0,0,"hay_block")
b.save("src/main/resources/data/pinnacleofpower/structures/tusken_camp.nbt")
show(b,quality="good",ground=0,shots={"gate":eye(1,1,14,at=(0,3,-5)), "sky":orbit((-16,0,-16,16,9,16),205,33), "kitchen":eye(7,1,2,at=(12,2,2)), "workshop":eye(-7,1,2,at=(-12,2,2)), "hall":eye(0,1,-5,at=(0,2,-11))})
