"""The Spice Mines of Kessel. Rim is y=0 (world 88), the haul road runs north from the pad.
Run python tools/gen_kessel.py preview or bake. See KESSEL.md.
"""
import math
import sys
from pathlib import Path

from buildkit import Build, Mix, eye, noise, render
from buildkit.view import OUT

ROOT = Path(__file__).resolve().parents[1]
MOD = "pinnacleofpower:"
IRON, PLATE, DUCT = (MOD+s for s in ("court_iron", "dark_panel", "corrugated_panel"))
GRATE, STRIPE, SPICE = (MOD+s for s in ("kamino_grate", "kamino_stripe", "spice_vein"))
EDGE, STEEL, SLAB = "deepslate_tiles", "polished_deepslate", "polished_deepslate_slab"
BRASS, VERDIGRIS = "waxed_exposed_cut_copper", "waxed_weathered_cut_copper"
LAMP, SIGNAL = "ochre_froglight", "shroomlight"
DIRT = Mix(packed_mud=6, brown_terracotta=2, scale=7, jitter=.06)
D = -35
b = Build("kessel")


def bowl():
    # Seven five-metre cuts with dark retaining bands, ring roads and ore chutes.
    for x in range(-59, 60):
        for z in range(-59, 60):
            r = math.hypot(x,z)
            if r > 59: continue
            tier = min(7, max(0, int((48-r)/4)+1 if r <= 48 else 0))
            y = -5*tier
            if y: b.air(x,y+1,z,x,0,z)
            b.set(x,y,z, DIRT if tier != 7 else "tuff")
            if 20 < r < 50:
                for k,mat in enumerate(("brown_terracotta", MOD+"rust_rock", "terracotta", "brown_terracotta", "gray_terracotta")):
                    b.set(x,y-1-k,z,mat)
                if r > 48-4*tier+3:
                    b.set(x,y,z,IRON)
            if 50 < r < 56:
                b.set(x,0,z,STEEL if 51<r<55 else IRON)


def derrick(x,z,h,reach):
    for i in (-2,2):
        for k in (-2,2):
            b.fill(x+i,1,z+k,x+i,h,z+k,STEEL)
    for y in range(1,h,6):
        b.ring(x-2,y,z-2,x+2,y,z+2,IRON)
    b.fill(x-4,h,z-3,x+4,h,z+3,PLATE)
    b.fill(x-3,h+1,z-2,x+3,h+4,z+2,DUCT)
    b.ring(x-3,h+2,z-2,x+3,h+3,z+2,MOD+"amber_windows")
    b.fill(x-4,h+5,z-3,x+4,h+5,z+3,IRON)
    b.fill(x,h+6,z,x,h+13,z,STEEL)
    b.fill(x,h+6,z,x+reach,h+7,z,BRASS)
    b.fill(x+reach,h+5,z,x+reach,-14,z,"chain")
    hook = x+reach
    b.fill(hook-2,-16,z-2,hook+2,-14,z+2,IRON)
    b.ring(hook-2,-15,z-2,hook+2,-15,z+2,STRIPE)
    b.fill(hook-1,-17,z-1,hook+1,-17,z+1,GRATE)
    b.set(hook,-13,z,SIGNAL)
    sign = 1 if reach>0 else -1
    b.fill(x-7*sign,h+6,z-1,x,h+8,z+1,STEEL)
    for i in range(abs(reach)+1):
        bx = x+i*sign
        b.set(bx,h+8,z,IRON)
        if i%4==0: b.set(bx,h+7,z,GRATE)
        if i%8==0: b.set(bx,h+5,z,LAMP)
        y=h+14-round(5*i/abs(reach))
        b.set(bx,y,z,STEEL)
        if i%5==0: b.fill(bx,h+9,z,bx,y,z,IRON)
        elif i%5==1: b.set(bx,y+1,z,SLAB)
    for i in range(1,h-4,6):
        for k in range(1,6):
            for t in (-2,2):
                u = k-3 if i%12==1 else 3-k
                b.set(x+t,i+k,z+u,BRASS)
                b.set(x+u,i+k,z+t,BRASS)
    b.fill(x,h+14,z,x,h+18,z,"iron_bars")
    b.set(x,h+19,z,SIGNAL)
    b.set(hook,h+9,z,SIGNAL)


def foundry():
    for x,z,h,r in [(-31,-49,25,4),(-21,-56,33,3),(34,45,19,3),(-45,32,18,3),(53,-18,27,3)]:
        for i in range(-r,r+1):
            for k in range(-r,r+1):
                if math.hypot(i,k) > r+.25: continue
                for y in range(1,h+1):
                    b.set(x+i,y,z+k,IRON if y%7==1 else DUCT if y<h-4 else STEEL)
        for y in (2,h-5,h):
            for i in range(-r-1,r+2):
                for k in range(-r-1,r+2):
                    if r-.4 < math.hypot(i,k) <= r+1:
                        b.set(x+i,y,z+k,BRASS if y==h-5 else SLAB)
        b.set(x,h,z,"hay_block")
        b.set(x,h+1,z,"campfire[signal_fire=true]")
        for t in (-1,1):
            b.fill(x+t*r,1,z,x+t*r,h-3,z,VERDIGRIS)
            b.set(x+t*r,h-2,z,SIGNAL)
    derrick(52,6,24,-37)
    derrick(-49,-18,18,28)


def route():
    for x in range(-16,17):
        for z in range(46,96):
            r = math.hypot(x,z-79)
            if r <= 16:
                b.set(x,0,z,IRON if r>15 else STRIPE if 10<r<11.3 else PLATE)
            elif abs(x) <= 5:
                b.set(x,0,z,IRON if abs(x)==5 else GRATE if abs(x)==3 else STEEL)
    for z in range(-50,12):
        for x in range(-4,5):
            b.set(x,D,z, GRATE if abs(x)==3 else STEEL)
    for z in range(12,47):
        y = z-46
        for x in range(-5,6):
            b.fill(x,y-2,z,x,y-1,z,IRON)
            b.set(x,y,z,"polished_deepslate_stairs[facing=south]" if abs(x)<5 else IRON)
            if abs(x)==5: b.set(x,y+1,z,LAMP if z%6==0 else BRASS)


def galleries():
    for z in range(-51,-11):
        width = 9 if z < -38 else 6
        b.fill(-width-1,D,z,width+1,D+9,z,"deepslate")
        b.air(-width,D+1,z,width,D+7,z)
        if z%5==0:
            for s in (-1,1):
                x = width*s
                b.fill(x,D+1,z,x,D+6,z,IRON)
                b.set(x,D+3,z,LAMP)
            b.fill(-width,D+7,z,width,D+7,z,IRON)
    b.fill(-10,D,-52,10,D+9,-51,"deepslate")
    for side in (-1,1):
        f = b.frame(0,D,-31,"east" if side>0 else "west")
        f.fill(-6,0,6,6,7,17,STEEL)
        f.air(-5,1,7,5,6,16)
        f.air(-2,1,5,2,5,7)
        f.fill(-4,1,15,4,1,15,IRON)
        f.set(0,2,15,"redstone_block")
        f.fill(-3,6,12,3,6,12,LAMP)


def fittings():
    # Collar relays in two opposing booths. West holds the drives, east holds the monitors.
    for side in (-1,1):
        f = b.frame(0,D,-31,"east" if side>0 else "west")
        for i in (-1,1):
            f.fill(i*3,1,6,i*3,5,6,BRASS)
            f.set(i*3,3,6,SIGNAL)
            f.fill(i*4,1,14,i*4,6,14,DUCT)
            f.fill(i*5,1,8,i*5,1,14,IRON)
            f.fill(i*5,4,8,i*5,4,14,VERDIGRIS)
            f.fill(i*5,5,8,i*5,5,14,MOD+"air_duct[axis=z]")
            for k in (9,12):
                f.set(i*4,1,k,GRATE)
                f.set(i*4,2,k,MOD+"equipment_case" if side<0 else MOD+"wall_monitor")
            f.set(i*2,2,15,GRATE)
            f.set(i*3,2,15,DUCT)
            f.set(i*2,1,12,MOD+"steel_chair[facing=south]")
            f.fill(i*2,3,16,i*3,4,16,MOD+"amber_windows" if side<0 else "cyan_stained_glass")
            f.fill(i*2,3,17,i*3,4,17,LAMP)
            f.fill(i,6,12,i*4,6,12,IRON)
            f.fill(i,0,7,i,0,14,STRIPE)
        f.set(0,2,15,MOD+"shift_lock")
        f.fill(-1,5,16,1,5,16,GRATE)
        f.fill(0,6,7,0,6,11,MOD+"air_duct[axis=z]")
    # Deep amber deposits track fractures across the working face.
    for x in range(-9,10):
        for h in range(1,8):
            vein = round(3.5+1.6*math.sin(x*.6))
            b.set(x,D+h,-51,SPICE if abs(vein-h) <= 1 else "smooth_basalt")
            if abs(x) in (0,5) and h in (1,2,3): b.set(x,D+h,-51,SPICE)
            elif h<6 and noise(x,h,17)<.35: b.set(x,D+h,-51,"deepslate")
            if h>4 and noise(x,0,0)<.45: b.set(x,D+h,-50,"tuff")
    for s in (-1,1):
        b.fill(8*s,D+1,-49,8*s,D+1,-41,IRON)
        for z in (-49,-46,-43):
            b.set(8*s,D+2,z,MOD+"spice_case")
        b.fill(4*s,D+6,-49,4*s,D+6,-17,MOD+"air_duct[axis=z]")
        for z in range(-47,-16,10):
            b.fill(4*s,D+4,z,4*s,D+5,z,"chain")
            b.set(4*s,D+3,z,"lantern[hanging=true]")
        # Broad shoulders and a ribbed hood over the adit.
        b.fill(6*s,D,-12,9*s,D+9,-10,IRON)
        b.fill(7*s,D+1,-9,8*s,D+7,-9,DUCT)
        b.fill(6*s,D+2,-9,6*s,D+6,-9,STRIPE)
        b.fill(5*s,D+6,-12,5*s,D+8,-10,BRASS)
        b.fill(4*s,D+7,-12,4*s,D+8,-10,BRASS)
        b.fill(7*s,D+3,-8,7*s,D+4,-8,LAMP)
        for z in range(-5,10,5):
            b.set(5*s,D+1,z,IRON)
            b.set(5*s,D+2,z,SIGNAL)
        for z in (-20,-22,-36):
            b.set(5*s,D+1,z,MOD+"equipment_case")
    b.fill(-10,D+9,-12,10,D+9,-9,STEEL)
    b.fill(-9,D+10,-11,9,D+10,-9,SLAB)
    b.fill(-5,D+8,-12,5,D+8,-10,IRON)
    b.fill(-3,D+8,-9,3,D+8,-9,GRATE)
    for x in (-2,0,2): b.set(x,D+8,-9,SIGNAL)


def yard():
    # Caged transfer gate, cool lights visible from the bottom of the stairs.
    for side in (-1,1):
        x = side*5
        b.fill(x,1,54,x+2*side,8,57,STEEL)
        b.fill(x,1,54,x,7,54,VERDIGRIS)
        b.fill(x,2,53,x,5,53,"sea_lantern")
        b.fill(x,2,58,x,5,58,GRATE)
        b.fill(x,6,53,x,6,58,IRON)
        b.fill(x+side,1,53,x+side,7,53,IRON)
        for z in (50,60,63):
            b.set(x,1,z,IRON)
            b.set(x,2,z,"soul_lantern")
        for i in range(4):
            b.set(side*(10+i),1,56,MOD+"equipment_case")
            b.fill(side*(10+i),1,54,side*(10+i),1+i%2,55,DUCT)
        for z in range(-9,10):
            xx = round(math.sqrt(225-z*z))*side
            if z%4 == 0: b.set(xx,0,79+z,"sea_lantern")
        # A pair of descending pipe runs, broken by flanged pump houses.
        for i in range(33):
            x=side*(50-i)
            y=-5*max(0,(48-abs(x))//4+1)
            for z in (-5,-3):
                b.fill(x,y+1,z,x,min(0,y+5)+1,z,BRASS if z==-3 else VERDIGRIS)
                if i%4==1: b.set(x,y+1,z,IRON)
        b.fill(side*9,D+1,-6,side*16,D+3,-1,IRON)
        b.fill(side*10,D+2,-6,side*15,D+2,-1,GRATE)
        b.fill(side*11,D+4,-5,side*14,D+5,-2,DUCT)
        for z in (-5,-2):
            b.set(side*10,D+4,z,SIGNAL)
    b.fill(-8,8,53,8,8,58,IRON)
    b.fill(-7,9,54,7,9,57,SLAB)
    b.fill(-4,7,54,4,7,57,GRATE)
    b.fill(-3,7,53,3,7,53,"sea_lantern")
    b.fill(-3,0,54,3,0,57,VERDIGRIS)
    for z in (54,57):
        for x in (-3,0,3): b.set(x,0,z,"sea_lantern")
    # Radial sills around the ring road and lit service stations on the benches.
    for i in range(24):
        if i==6: continue
        a=i*math.pi/12
        for r in range(49,59):
            x,z=round(r*math.cos(a)),round(r*math.sin(a))
            b.set(x,0,z,BRASS if i%2 else GRATE)
        for tier in (0,2,4,6):
            if i%3!=1 and tier: continue
            r=49-4*tier
            x,z=round(r*math.cos(a)),round(r*math.sin(a))
            if abs(x)<10: continue
            y=-5*tier
            b.fill(x,y+1,z,x,y+2,z,IRON)
            b.set(x,y+3,z,LAMP if tier==0 else SIGNAL)
            b.set(x,y+4,z,SLAB)


def assemble():
    bowl()
    foundry()
    galleries()
    route()
    fittings()
    yard()


SHOTS = {
    "arrival": eye(0,56,79,at=(0,-9,-5),fov=94),
    "gate": eye(0,1,70,at=(0,4,55),fov=91),
    "east": eye(6,D+1,-31,at=(15,D+2,-31),fov=97),
    "plain": eye(-1,D+1,-22,at=(0,D+3,-49),fov=83,light="vanilla"),
    "cut": eye(-42,45,36,at=(6,-12,-5),fov=84),
    "rim": eye(2,1,49,at=(0,1,-19),fov=89),
    "mouth": eye(2,D+1,7,at=(0,D+5,-17),fov=86),
    "west": eye(-6,D+1,-31,at=(-15,D+2,-31),fov=97),
    "face": eye(2,D+1,-39,at=(0,D+3,-50),fov=91),
}


def preview():
    # Remove explicit excavation air only for drawing.
    model = Build(b.name)
    model.cells = {p:v for p,v in b.cells.items() if v!="air"}
    from buildkit import critique
    room = Build("lockhouse")
    room.cells = {(x,y-D,z):v for (x,y,z),v in model.cells.items() if -17<=x<=-6 and -37<=z<=-25 and y<=D+7}
    critique(room)
    path, lo = model.save(OUT/b.name/"kessel.nbt")
    render(path, SHOTS, OUT/b.name, lo, size=(768,432), sun=(242,18), ground=D-1)


if __name__ == "__main__":
    assemble()
    if "bake" in sys.argv:
        from buildkit.plan import write_plan
        write_plan(b, ROOT/"src/main/resources/data/pinnacleofpower/kessel.plan.gz")
    else:
        preview()
