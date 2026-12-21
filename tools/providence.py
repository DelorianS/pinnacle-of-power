"""Providence at the pier, +Z forward. Datum and hatch are shared by all carrier berths."""
from pathlib import Path
from buildkit import Build, orbit, show
import numpy as np

b = Build("docked_providence")
steel, plate, dark = "polished_andesite", "light_gray_concrete", "gray_concrete"
blue, gold, lamp = "blue_concrete", "yellow_terracotta", "sea_lantern"
rim, void = "polished_deepslate", "black_concrete"
# Bow narrows to the ram. Recess the waist between the launch bays and the armoured prow.
stations = [(-71,6,4),(-66,13,7),(-54,18,9),(-42,20,10),(-21,20,10),
            (-12,18,9),(0,15,7),(21,14,7),(33,16,8),(54,16,8),(65,12,6),(72,6,3),(77,2,1)]
for z in range(-71,78):
    w,h = [np.interp(z,*zip(*[(s[0],s[i]) for s in stations])) for i in (1,2)]
    for y in range(-10,11):
        for x in range(-20,21):
            if (abs(x)/w)**2.45 + (abs(y)/h)**2.45 > 1: continue
            m = plate if y>0 else steel
            if abs(y)<=1: m = rim
            if z>35 and y>2: m=dark
            if z in (-36,-35,-31,-30,-26,-25,12,13,16) and abs(y)>2: m=blue
            b.set(x,12+y,z,m)

# Raked dorsal neck and hammerhead conning station.
b.fill(-6,19,-55,6,22,-9,dark)
for y in range(22,35):
    z=-44-(y-22)//2
    b.fill(-2,y,z-3,2,y,z+3,steel)
b.fill(-6,34,-54,6,35,-45,rim)
b.fill(-5,36,-53,5,36,-46,plate)

# Keep the hull hollow. A sealed skin is sufficient for the starport's placement cursor.
for x,y,z in list(b.cells):
    if -52<z<-17 and 10<=y<=14 and abs(x)>16:
        b.cells.pop((x,y,z))
    elif y==12 and z%5 in (0,1) and abs(x)>5:
        b.set(x,y,z,lamp)
    elif 37<=z<=40 and y>=15:
        b.set(x,y,z,gold if z!=39 else blue)
for s in (-1,1):
    for z in range(-51,-17):
        b.fill(16*s,10,z,16*s,14,z,void)
        for y in (9,15):
            b.fill(16*s,y,z,20*s,y,z,steel)
            b.set(20*s,y,z,lamp if z%8==0 else rim)
        if z in (-51,-36,-34,-18):
            b.fill(17*s,10,z,20*s,14,z,rim)
        if z%5==0:
            b.set(s*17,10,z,"cyan_concrete")
            b.set(s*17,14,z,steel)
    for z in range(-53,-9):
        b.set(s*6,21,z,lamp if z%6<2 else rim)
    for z in range(-53,-45):
        b.set(s*6,35,z,lamp if z%3 else dark)
    for z in (19,29,45,55):
        b.fill(6*s,18,z-1,9*s,20,z+1,steel)
        b.fill(7*s,21,z,8*s,21,z+3,rim)
    for z in (-39,-16,28,48):
        b.fill(3*s,18,z,3*s,24,z,rim)
        b.set(3*s,25,z,lamp)
    for z in (-48,-18,11,46):
        b.fill(s*7-2,1,z-3,s*7+2,1,z+3,rim)
        b.fill(s*7-1,2,z-1,s*7+1,9,z+1,steel)
        b.fill(s*7-1,2,z-2,s*7+1,2,z+2,gold)

for axis in (-9,0,9):
    for z in range(-77,-61):
        radius = 4 if z<-73 or z>=-68 else 3
        for x in range(-4,5):
            for y in range(-4,5):
                r = x*x+y*y
                if r>radius**2+1: continue
                m = dark if z%4 else steel
                if z<-74: m = rim if r>=10 else lamp if r>=5 else "cyan_concrete"
                b.set(axis+x,12+y,z,m)

# Universal hatch threshold is (23,9,0). Leave three clear cells over every step.
b.fill(13,9,-2,22,13,2,rim)
b.fill(22,10,-1,22,12,1,void)
b.fill(22,13,-1,22,13,1,lamp)
for x in range(23,32):
    y = 32-x
    b.fill(x,y,-1,x,y,1,"polished_deepslate_stairs[facing=west]")
    for z in (-2,2):
        b.set(x,y,z,steel)
        b.set(x,y+1,z,lamp if x%3==0 else gold)
# Spine, sensor vanes and the striped collar behind the bow.
for s in (-1,1):
    for z in (-38,-31,-24,-17):
        b.fill(4*s,22,z,5*s,23,z+2,steel)
    b.fill(4*s,34,-51,5*s,36,-49,blue)
    for z in (43,47,51):
        b.fill(2*s,19,z,4*s,20,z+1,rim)
    b.fill(10*s,17,-66,11*s,18,-57,dark)
    b.fill(10*s,18,-64,11*s,19,-62,blue)
b.fill(-1,36,-50,1,37,-49,dark)
solid = set(b.cells)
for x,y,z in solid:
    if all(p in solid for p in ((x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1))):
        del b.cells[x,y,z]

# Light the inside of the sealed exterior without placing light sources on its outer plating.
skin = set(b.cells)
for x,y,z in solid - skin:
    if x%6==0 and z%6==0 and ((x,y-1,z) in skin or (x,y+1,z) in skin):
        b.set(x,y,z,lamp)

def render():
    box=(-20,0,-77,20,37,77)
    shots={"beam":orbit(box,-90,6), "bow":orbit(box,-138,21),
                  "stern":orbit(box,48,14),"top":orbit(box,106,52)}
    for shot in shots.values(): shot["fog"]=2000
    show(b,shots=shots,size=(960,500))

if __name__=="__main__":
    render()
    from buildkit import nbt
    root = Path(__file__).resolve().parents[1]
    data = nbt.read(root/"build/buildkit/docked_providence/docked_providence.nbt")
    assert tuple(b.bounds()[:3]) == (-20,1,-77)
    data["blocks"] = [cell for cell in data["blocks"] if data["palette"][cell["state"]]["Name"]!="minecraft:air"]
    nbt.write(root/"src/main/resources/data/pinnacleofpower/structures/docked_providence.nbt",data)
