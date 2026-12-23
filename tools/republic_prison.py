"""Republic Prison on Coruscant, local streets at y=0, cellblock at y=10.
Run python tools/republic_prison.py for BuildKit previews or append bake for the column plan.
"""
from math import atan2, hypot, pi
from pathlib import Path
import sys

from buildkit import Build, eye, render
from buildkit.critic import faults
from buildkit.build import parse
from buildkit import nbt
from buildkit.view import OUT
from buildkit.plan import write_plan


ROOT = Path(__file__).resolve().parents[1]
MOD = "pinnacleofpower:"
SHELL, RIB, DARK, BRASS, PALE, WARM, BLUE = (MOD+s for s in (
    "titanium_panel", "corrugated_panel", "dark_panel", "gold_panel", "pale_panel",
    "amber_windows", "ice_windows"))
LAMP, SLATE, TRIM = "sea_lantern", "polished_deepslate", "polished_andesite"
IRON, PANEL, ROTOR, GRATE = (MOD+s for s in ("court_iron", "dispatch_scope", "exhaust_rotor", "kamino_grate"))
SHADE, CAP = "polished_deepslate_slab[type=top]", "polished_andesite_slab"
b = Build("republic_prison")


def circle(radius):
    for x in range(-radius,radius+1):
        for z in range(-radius,radius+1):
            r = round(hypot(x,z))
            if r<=radius:
                yield x,z,r


def drum(cx,cz,profile,layer=None):
    """Turn a series of (y, outer radius, skin) sections into a continuous, hollow pressure hull."""
    last = None
    for y,r,skin in profile:
        if last:
            prev_y,prev_r = last
            for h in range(prev_y+1,y+1):
                radius = round(prev_r+(r-prev_r)*(h-prev_y)/(y-prev_y))
                below = round(prev_r+(r-prev_r)*(h-1-prev_y)/(y-prev_y))
                for u,v,d in circle(max(radius,below)):
                    if d>=min(radius,below)-1:
                        mat = layer(u,v,d,h,skin) if layer else skin
                        b.set(cx+u,h,cz+v,mat)
        last = y,r


def hull(u,v,r,y,skin):
    # One bank of cells behind each unbroken armour bay.
    lane = min(abs(u),abs(v))
    phi = atan2(v,u)/pi
    rib = abs((phi*8+.5)%1-.5)
    bay = abs((phi*16+.5)%1-.5)
    if 3<y<21 and r>=31:
        if rib<.07: return DARK if rib<.04 else BRASS
        if y in (6,13,14) and bay>.16: return WARM
    if 29<y<59:
        if y%6==0: return TRIM
        if .31<rib<.47: return RIB
        if rib<.08: return DARK if y%6 not in (2,3) else WARM
    if 85<y<109 and (lane<2 or abs(abs(u)-abs(v))<=1):
        return DARK if lane or y%8 else BRASS
    if 111<y<135:
        if rib<.11: return TRIM
        if bay<.1: return WARM if y%5==0 else IRON
    if 142<y<147: return WARM if bay>.12 else DARK
    if 149<y<157 and (rib<.06 or r in (19,37)): return DARK
    return skin


def landing_ring():
    # Triangular stabilisers curl below the saucer and rise through its outer rail.
    for x,z,r in circle(53):
        phi = atan2(z,x)/pi
        wedge = abs((phi*6+.5)%1-.5)
        if 12<=r<35 and wedge<.12:
            foot = 108+round((r-12)*1.43)
            height = min(142,117+round((r-12)*1.6))
            b.fill(x,foot,z,x,height,z,DARK if wedge>.07 else RIB)
            b.set(x,foot,z,BRASS)
            if wedge<.04 and r%4==1:
                b.fill(x,foot-6,z,x,foot-1,z,GRATE)
                b.set(x,foot-7,z,LAMP)
        if 33<=r<=53 and wedge<.075:
            lo = 130+abs(45-r) if r<=45 else 130+(r-45)*2
            hi = 151+max(0,6-abs(r-44)) if r<=48 else 156-(r-48)*2
            b.fill(x,lo,z,x,hi,z,TRIM if wedge<.035 else DARK)
            b.set(x,lo,z,BRASS)
            b.set(x,hi,z,SHELL)
            if wedge<.035 and 44<=r<=45:
                b.fill(x,hi,z,x,162,z,DARK)
                b.set(x,163,z,WARM)
        if 16<=r<=38 and wedge>.1 and abs(wedge-.33)<.03 and r%5==2:
            y = next(h for h in range(108,149) if b.get(x,h,z)!="air")
            b.fill(x,y-4-(x+z)%6,z,x,y,z,RIB)
    for side in (-1,1):
        b.fill(4*side,157,0,4*side,171,0,DARK)
        b.set(4*side,172,0,WARM)


def pod_bridges():
    for sx in (-1,1):
        for sz in (-1,1):
            for n in range(10,36):
                x,z = sx*n,sz*round(n*.75)
                for h in (62,84):
                    if h==62 and n<20: continue
                    floor = h - (n-12)//7 if h==84 else h
                    b.fill(x,floor,z-2,x,floor+3,z+2,DARK)
                    b.fill(x,floor+1,z-2,x,floor+1,z+2,TRIM if n%4==0 else WARM)
                    b.fill(x,floor+4,z-2,x,floor+4,z+2,SHELL)
                    b.fill(x,floor-1,z-1,x,floor-1,z+1,RIB)
        for h in (42,63):
            b.fill(25*sx,h,-1,43*sx,h+3,1,DARK)
            b.fill(25*sx,h+1,-1,43*sx,h+1,1,WARM)
            b.fill(25*sx,h+4,-2,43*sx,h+4,2,TRIM)


def gate():
    # Armoured transfer lobby. The public desk is on the street level.
    b.fill(-7,1,40,7,9,52,DARK)
    b.fill(-5,1,42,5,7,51,RIB)
    b.air(-5,1,43,5,6,53)
    b.fill(-4,3,42,4,5,42,BLUE)
    b.fill(-4,1,44,4,1,44,SLATE)
    for x in range(-5,6):
        for z in range(43,59):
            b.set(x,0,z,BRASS if abs(x)==5 else DARK if abs(x)==4 else SHELL)
        if abs(x)<5:
            b.fill(x,7,44,x,7,51,SHELL if x%3 else LAMP)
    b.set(0,1,44,PANEL)
    b.set(0,0,45,LAMP)
    for s in (-1,1):
        b.fill(5*s,1,45,5*s,5,45,MOD+"deck_light")
        b.fill(5*s,1,49,5*s,5,49,MOD+"deck_light")
        b.fill(4*s,5,45,4*s,5,49,SHADE)
        b.set(3*s,2,44,MOD+"wall_monitor[facing=south]")
        b.set(4*s,1,47,MOD+"steel_chair[facing="+("west" if s>0 else "east")+"]")
        b.fill(6*s,1,43,9*s,12,53,SLATE)
        for z in range(40,54):
            h=14+(53-z)//2
            b.fill(7*s,9,z,8*s,h,z,TRIM)
            b.fill(7*s,h+1,z,8*s,h+1,z,SHELL)
        b.fill(7*s,2,54,8*s,10,54,MOD+"temple_light")
        b.fill(6*s,1,54,6*s,10,54,BRASS)
        b.fill(4*s,1,55,4*s,2,55,DARK)
        b.set(4*s,3,55,WARM)
        b.set(4*s,4,55,CAP)
        b.fill(4*s,6,52,5*s,6,52,"polished_deepslate_stairs[facing=north,half=top]")
    b.fill(-6,7,51,6,10,52,TRIM)
    b.fill(-6,8,53,6,9,53,DARK)
    for i in range(-5,6):
        b.set(i,8,53,BRASS if abs(i)>2 else MOD+"deck_light")
        b.set(i,10,53,CAP)
    # A narrow raised escutcheon over the only gate in the drum.
    for x in range(-6,7):
        b.fill(x,29,27,x,60,28,DARK if abs(x)<5 else TRIM)
        b.fill(x,30,29,x,58,29,IRON if abs(x)<5 else RIB)
        for h in range(-5,6):
            d = hypot(x,h)
            if 4.5<=d<=5.3 or (d<4 and (abs(x-h)<=1 or abs(x+h)<=1 or x==0)):
                b.set(x,47+h,30,BRASS if d>3 else MOD+"temple_light")
        if abs(x)==4:
            b.fill(x,31,30,x,39,30,WARM)


def exterior():
    # The stepped drum, the single lift shaft and the cantilevered landing ring.
    for x,z,r in circle(58):
        b.set(x,0,z,TRIM if r>52 else DARK)
    drum(0,0,[
        (0,52,DARK),(2,52,SLATE),(3,51,BRASS),(8,47,SHELL),(9,46,DARK),
        (10,44,TRIM),(16,42,SHELL),(17,41,DARK),(20,38,TRIM),(21,35,SHELL),
        (23,31,DARK),(24,30,BRASS),(27,27,TRIM),(29,27,DARK),
        (57,27,SHELL),(60,28,TRIM),(61,28,BRASS),(63,26,DARK),
        (66,25,SHELL),(68,22,TRIM),(70,21,DARK),(72,18,BRASS),
        (74,16,SHELL),(75,18,TRIM),(77,18,DARK),(79,16,SHELL),
        (80,17,BRASS),(82,17,DARK),(84,13,SHELL),(86,10,TRIM),
        (108,10,SHELL),(110,11,DARK),(112,11,BRASS),(116,16,TRIM),
        (124,22,RIB),(128,29,DARK),(132,33,TRIM),(134,36,SHELL),
        (136,38,DARK),(138,40,BRASS),(140,46,TRIM),(143,48,DARK),
        (146,49,SHELL),(148,49,TRIM),(149,47,DARK),(150,44,BRASS),
        (152,38,SHELL),(154,31,TRIM),(156,18,SHELL),(158,13,DARK),
        (160,8,SHELL),(162,4,TRIM),(164,3,DARK),(176,1,RIB),(180,0,LAMP)
    ],hull)
    landing_ring()
    pod_bridges()
    gate()
    for sign in (-1,1):
        for z in (-24,24):
            pod(sign*32,z,102,10)
        pod(sign*44,0,76,8)


def pod(x,z,tip,r):
    def band(u,v,d,y,skin):
        rib = min(abs(u),abs(v))
        if tip-15<=y<=tip-12: return DARK if rib==0 else BLUE
        if 36<=y<=tip-30 and rib<=1: return RIB if rib else DARK
        if y==26: return WARM
        return skin
    drum(x,z,[
        (8,r-2,DARK),(17,r,SHELL),(20,r,TRIM),(21,r-1,BRASS),
        (25,r-1,DARK),(28,r-3,TRIM),(31,r-3,SHELL),(34,r-2,DARK),
        (36,r-4,BRASS),(tip-31,r-4,TRIM),(tip-29,r-3,SHELL),
        (tip-27,r-3,DARK),(tip-24,r-4,BRASS),(tip-21,r-3,DARK),
        (tip-19,r-1,TRIM),(tip-15,r,SHELL),(tip-14,r,BRASS),
        (tip-12,r,DARK),(tip-10,r,SHELL),(tip-7,r-2,SHELL),
        (tip-6,r-2,TRIM),(tip-4,r-4,DARK),(tip-3,1,BRASS),(tip,0,LAMP)
    ],band)
    for dx in (-3,3):
        b.fill(x+dx,tip-7,z,x+dx,tip+4,z,RIB)
        b.set(x+dx,tip+5,z,WARM)


def cellblock():
    # Street and service galleries are separate volumes. Cells form an octagon
    # with a six-block pitch. Recess the amber lights behind the dark reveal.
    for x,z,r in circle(26):
        a,c=sorted((abs(x),abs(z)))
        outer = max(c,a+c-13)
        if outer>22: continue
        line = min(a,c-a)
        b.set(x,10,z,SLATE if r in (5,10,14) else BRASS if r==9 or line==0 and r>13
                       else DARK if r<6 or r>14 else TRIM)
        if r in (5,10,14) and line==1:
            b.set(x,10,z,LAMP)
        if r>=15:
            b.set(x,16,z,DARK if r<=16 else SLATE)
            b.set(x,15,z,BRASS if r==15 else RIB if line<=1 else SHADE)
        if outer==22:
            b.fill(x,11,z,x,21,z,DARK)
            b.set(x,15,z,BRASS)
        if r>=20:
            b.set(x,22,z,DARK)
        # Recessed, stacked bays from the second gallery to the crown.
        if r>=19:
            seam = abs((atan2(z,x)*12/pi+.5)%1-.5)
            for y in range(23,53):
                rise=(y-23)%6
                if rise==5 or seam>.39 or seam>.22 and rise in (0,4):
                    if r<=21: b.set(x,y,z,DARK if rise!=5 or r!=19 else SLATE)
                elif r==21:
                    b.set(x,y,z,WARM if rise in (1,2,3) else MOD+"temple_light")
                elif r==20:
                    if rise==0: b.set(x,y,z,BRASS)
                    if rise==1: b.set(x,y,z,"yellow_stained_glass")
                elif r==19 and rise==0:
                    b.set(x,y,z,CAP)
            if r==19: b.fill(x,53,z,x,57,z,DARK)
        y=58-r*r//58
        b.set(x,y,z,LAMP if r in (7,16) and line<=1 else BRASS if r%6==0 else DARK)
        b.set(x,y+1,z,SLATE)


def watchtower():
    # A suspended guard station with a luminous turbine beneath the observation floor.
    for x,z,r in circle(8):
        a,c=sorted((abs(x),abs(z)))
        if r<=4:
            b.set(x,11,z,BRASS if r==4 else DARK)
            b.set(x,12,z,"verdant_froglight" if r==3 else DARK)
            b.set(x,13,z,DARK if r<4 else "cyan_stained_glass")
            b.set(x,14,z,LAMP if r==4 and a==0 else SLATE)
        if r<=5:
            b.set(x,15,z,DARK)
        if r<=7:
            b.set(x,16,z,SHELL if r==7 else GRATE if r==6 else DARK)
            if r==7 and abs(x)>2: b.set(x,17,z,"iron_bars")
            if r==6 and c==a: b.set(x,16,z,LAMP)
        if r<=3:
            b.fill(x,17,z,x,53,z,RIB if a==0 else DARK)
            b.fill(x,18,z,x,19,z,MOD+"archive_light")
        if r<=5:
            b.set(x,21,z,LAMP if r==4 and a==1 else SLATE)
            b.fill(x,22,z,x,56,z,DARK)
            for y in (23,28,39,46,53):
                b.set(x,y,z,BRASS if y==28 else GRATE)
                if a==0: b.fill(x,y+1,z,x,y+3,z,MOD+"deck_light")
        if r<=7:
            for y in (24,41):
                b.set(x,y,z,SLATE)
                b.set(x,y+1,z,BLUE if a else DARK)
                b.set(x,y+2,z,BLUE if a else DARK)
                b.set(x,y+3,z,SLATE)
        if r==8 and x==0:
            b.fill(x,28,z,x,54,z,"chain")
    for direction in ("south","north"):
        f=b.frame(0,10,0,direction)
        f.fill(-2,6,6,2,6,15,GRATE)
        for side in (-2,2):
            f.fill(side,6,7,side,6,15,BRASS)
            f.fill(side,7,7,side,7,14,"iron_bars")
            for z in (7,11,14):
                f.set(side,6,z,LAMP)
        # Two flights arrive on opposite sides of the gallery.
        for i in range(6):
            f.fill(10,1+i,-3-i,12,1+i,-3-i,"polished_andesite_stairs[facing=north]")
            f.fill(10,i,-3-i,12,i,-3-i,DARK)
            for x in (9,13):
                f.fill(x,1,-3-i,x,i+1,-3-i,DARK)
                f.set(x,i+2,-3-i,LAMP if i in (0,5) else CAP)
        f.fill(9,6,-9,13,6,-13,GRATE)
        f.fill(9,5,-9,13,5,-13,DARK)
        f.fill(9,7,-9,9,7,-12,"iron_bars")


def cells():
    for heading in ("south","north","east","west"):
        for floor in (10,16):
            f=b.frame(0,floor,0,heading)
            for i in range(12,20):
                # Recessed cells on the diagonals with a door facing the yard.
                f.fill(i,1,19,i,5,19,RIB)
                f.fill(19,1,i,19,5,i,RIB)
                f.fill(i,1,12,i,4,12,DARK)
                f.fill(12,1,i,12,4,i,DARK)
                f.set(i,5,12,BRASS)
                f.set(12,5,i,BRASS)
            f.air(12,1,12,13,3,13)
            for i in range(14,18):
                f.fill(i,2,12,i,3,12,"iron_bars")
                f.fill(12,2,i,12,3,i,"iron_bars")
                f.fill(i,2,19,i,3,19,WARM)
                f.fill(19,2,i,19,3,i,WARM)
            f.fill(13,5,13,18,5,18,RIB)
            f.fill(14,5,15,16,5,15,"ochre_froglight")
            f.fill(14,0,14,16,0,16,TRIM)
            # Stacked sleeping pallets and a recessed locker opposite.
            for h in (1,3):
                f.fill(18,h,13,18,h,15,"smooth_quartz_slab[type=top]")
                f.set(18,h+1,13,"white_carpet")
                f.fill(18,h+1,14,18,h+1,15,"orange_carpet")
            f.fill(18,1,16,18,4,16,RIB)
            f.fill(13,1,18,15,1,18,MOD+"worn_counter[facing=north]")
            f.set(13,2,18,MOD+"equipment_case[facing=north]")
            f.set(15,2,18,MOD+"wall_monitor[facing=north]")
            f.set(15,1,17,MOD+"steel_chair[facing=south]")
            f.fill(16,1,18,17,4,18,DARK)
            f.fill(17,1,17,18,4,17,DARK)
            f.set(16,2,18,ROTOR)
            f.set(17,3,17,MOD+"deck_light")


def offices():
    # The four services have different counters, signage and task equipment.
    for direction,colour in (("north","orange"),("east","yellow"),("west","light_blue"),("south","lime")):
        f=b.frame(0,10,0,direction)
        accent=colour+"_concrete"
        f.fill(-8,1,21,8,5,21,RIB)
        f.fill(-8,4,20,8,4,20,DARK)
        f.fill(-8,3,21,8,3,21,accent)
        f.fill(-7,1,20,7,1,20,MOD+"worn_counter[facing=north,style=2]")
        f.fill(-1,0,20,1,0,20,accent)
        f.set(0,1,20,PANEL)
        f.set(0,0,19,LAMP)
        f.set(0,2,21,MOD+"wall_monitor[facing=north]")
        for i in (-8,8):
            f.fill(i,1,16,i,5,20,DARK)
            f.fill(i,2,16,i,4,16,MOD+"deck_light")
            f.fill(i,1,15,i,4,15,accent)
        for i in (-5,0,5):
            f.fill(i-1,5,16,i+1,5,16,LAMP)
            f.fill(i-1,5,19,i+1,5,19,LAMP)
        for side in (-1,1):
            f.fill(side*7,0,14,side*7,0,19,accent)
            f.fill(side,2,21,side,3,21,MOD+"deck_light")
            f.set(side,1,20,accent)
        if direction=="north":
            for side in (-1,1):
                f.fill(5*side,1,14,5*side,1,17,MOD+"counter[facing=north,style=1]")
                for z in (14,16):
                    f.set(4*side,1,z,MOD+"steel_chair[facing="+("east" if side==1 else "west")+"]")
                    f.set(6*side,1,z,MOD+"steel_chair[facing="+("west" if side==1 else "east")+"]")
                    f.set(5*side,2,z,MOD+"countertop[facing=north,style=1]")
                f.set(6*side,2,20,"water_cauldron[level=3]")
                f.set(4*side,2,20,MOD+"countertop[facing=north,style=2]")
                f.set(2*side,3,21,MOD+"noodle_beacon")
        elif direction=="east":
            for side in (-1,1):
                f.fill(6*side,1,16,6*side,3,18,GRATE)
                f.fill(6*side,2,16,6*side,2,18,MOD+"flux_spool[axis=z]")
                f.set(5*side,1,17,MOD+"equipment_case[facing=north]")
                f.set(5*side,2,20,ROTOR)
                f.set(2*side,3,21,MOD+"coupler_beacon")
            for x,colour in ((3,"orange"),(0,"cyan"),(-3,"pink")):
                f.set(x,0,16,colour+"_concrete")
                f.set(x,0,15,LAMP)
                f.set(x,0,17,LAMP)
        elif direction=="west":
            for side in (-1,1):
                f.fill(5*side,1,15,6*side,1,17,"smooth_quartz_slab[type=top]")
                f.fill(5*side,2,17,6*side,2,17,"white_carpet")
                f.fill(5*side,2,15,6*side,2,16,"light_blue_carpet")
                f.fill(5*side,1,18,6*side,3,18,PALE)
                f.set(6*side,2,17,MOD+"wall_monitor[facing=north]")
                f.set(2*side,2,20,MOD+"bell_lamp[facing=north]")
            f.fill(-1,2,21,1,2,21,PALE)
            f.fill(0,1,21,0,3,21,PALE)
            f.set(0,2,21,LAMP)
        else:
            for x in (-7,-6,-3,-2,2,5,6):
                f.fill(x,1,20,x,3,20,SHELL)
                f.set(x,2,20,ROTOR)
            for z in range(15,18):
                f.set(5,1,z,"water_cauldron[level=3]")
                f.set(6,1,z,MOD+"worn_counter[facing=west]")
                f.set(6,2,z,"white_carpet")
            f.fill(-6,1,17,-3,2,17,RIB)
            f.fill(-6,3,17,-3,3,17,MOD+"air_duct[axis=x]")
            f.set(-6,2,17,ROTOR)
            f.set(-3,2,17,ROTOR)


def vent():
    # A double bend behind the laundry baffles conceals the service grate.
    route=set()
    for x0,z0,x1,z1 in [(-5,20,-4,26),(-5,25,6,26),(5,25,6,31),(-2,30,6,31),(-2,30,-1,33)]:
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                route.add((x,z))
    for x,z in sorted(route):
        b.set(x,10,z,GRATE)
        b.set(x,13,z,"ochre_froglight" if (x+z)%7==0 else RIB)
        b.air(x,11,z,x,12,z)
        for u,v in ((1,0),(-1,0),(0,-1),(0,1)):
            if (x+u,z+v) not in route and z+v>=20:
                b.set(x+u,10,z+v,DARK)
                b.set(x+u,13,z+v,DARK)
                b.set(x+u,11,z+v,SLATE)
                b.set(x+u,12,z+v,MOD+"air_duct[axis="+("z" if u else "x")+"]")
    b.set(-2,12,34,ROTOR)
    b.set(-2,11,34,MOD+"temple_light")


def gallery():
    # A continuous rail on the guard platform. Fill the corners of a raster circle
    # so the bars connect around diagonal cuts without gaps.
    for heading in ("north","east","south","west"):
        f=b.frame(0,16,0,heading)
        for side in (-1,1):
            for x,z in [(3,7),(4,6),(5,6),(6,5)]:
                f.set(side*x,0,z,SHELL)
                f.set(side*x,1,z,"iron_bars")
            f.set(side*5,1,5,GRATE)
            f.set(side*3,1,7,RIB)
            f.set(side*6,1,3,RIB)
            # The gallery has observation ports over each duty station.
            f.fill(side*9,1,20,side*10,5,21,RIB)
            f.fill(side*9,1,19,side*9,5,19,DARK)
            f.fill(side*9,2,19,side*9,4,19,MOD+"deck_light")
            f.fill(side*7,1,21,side*8,4,21,SLATE)
            f.fill(side*6,1,21,side*2,4,21,BRASS)
            f.fill(side*6,2,21,side*2,4,21,WARM)
            f.fill(side*6,2,20,side*2,4,20,"iron_bars")
            f.fill(side*6,1,20,side*2,1,20,TRIM)
            f.fill(side*7,5,20,side*1,5,20,DARK)
            f.set(side*7,1,18,MOD+"equipment_case[facing=north]")
            f.set(side*6,0,16,LAMP)
            f.fill(side*3,1,15,side*6,1,15,"iron_bars")
            f.set(side*7,1,15,RIB)
            f.fill(side*8,1,14,side*9,1,14,"iron_bars")
            f.set(side*7,1,14,DARK)
            f.fill(side*10,1,13,side*10,1,14,DARK)
            if heading in ("east","west"):
                f.fill(-2,1,15,2,1,15,"iron_bars")
        f.fill(-1,1,21,1,4,21,RIB)
        f.fill(0,2,21,0,3,21,ROTOR)
        f.fill(-1,4,20,1,4,20,BRASS)
        f.fill(-1,5,19,1,5,19,RIB)
        f.fill(-1,5,18,1,5,18,"ochre_froglight")
    # Leave both stairs' landings clear, with a rail between the arrivals.
    for heading in ("north","south"):
        f=b.frame(0,16,0,heading)
        f.air(10,1,-10,12,1,-9)
        f.set(13,1,-10,DARK)
        f.set(9,1,-10,DARK)


def interior():
    cellblock()
    watchtower()
    gallery()
    cells()
    offices()
    vent()


def validate():
    # Validate routes against the same coordinates the Java interactions use.
    # Keep both blocks of headroom and avoid assuming jumps over the furniture.
    def routes(start):
        visited={start}
        queue=[start]
        for x,y,z in queue:
            for u,v in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
                h=y+int(b.get(u,y,v).startswith("polished_andesite_stairs"))
                if (u,h,v) in visited or b.get(u,h,v)!="air" or b.get(u,h+1,v)!="air": continue
                if b.get(u,h-1,v)=="air": continue
                visited.add((u,h,v))
                queue.append((u,h,v))
        return visited

    yard=routes((0,11,11))
    for x,z in ((-6,0),(6,0),(-15,14),(15,-14),(-19,3),(19,3),(3,-19),(3,19)):
        assert (x,11,z) in yard and b.get(x,13,z)=="air", ("crew post",x,z)
    for x in (-15,15):
        for z in (-15,15):
            assert (x,11,z) in yard and (x,17,z) in yard, ("cell",x,z)
    for x,z in ((0,1),(0,-1),(-1,0),(1,0)):
        assert (x*19,11,z*19) in yard and b.get(x*20,11,z*20)==PANEL, ("service",x,z)
    for z,colour in ((-3,"orange"),(0,"cyan"),(3,"pink")):
        assert (16,11,z) in yard and b.get(16,10,z)==colour+"_concrete", ("pad",z)
    assert all((0,17,z) in yard for z in (-10,10)), "guard bridge"
    assert (-2,11,33) in yard and b.get(-2,12,34)==ROTOR, "exhaust"
    assert (0,1,45) in routes((0,1,58)) and b.get(0,1,44)==PANEL, "public desk"


def preview():
    broken=faults(b)
    if broken: raise ValueError(broken[:10])
    # A sparse NBT keeps the large hollow hull out of the preview's air palette.
    folder = OUT/b.name
    folder.mkdir(parents=True,exist_ok=True)
    path = folder/(b.name+".nbtz")
    x0,y0,z0,x1,y1,z1 = b.bounds()
    palette, index, blocks = [],{},[]
    for (x,y,z),state in b.solve().items():
        if state=="air": continue
        if state not in index:
            name,props=parse(state)
            index[state]=len(palette)
            palette.append({"Name":name if ":" in name else "minecraft:"+name,"Properties":props})
        blocks.append({"pos":[x-x0,y-y0,z-z0],"state":index[state]})
    nbt.write(path,{"size":[x1-x0+1,y1-y0+1,z1-z0+1],"palette":palette,"blocks":blocks,
                    "entities":[],"DataVersion":3465})
    # BuildKit places previews at world y=200. Verify each half below the
    # 320-block height limit, leaving the 181-block model intact for rendering.
    for label,start,stop in (("base",0,94),("crown",94,y1+1)):
        body = [{"pos":[x,y-start,z],"state":c["state"]} for c in blocks
                for x,y,z in [c["pos"]] if start<=y<stop]
        nbt.write(folder/("prison_"+label+".nbt"),{"size":[x1-x0+1,stop-start,z1-z0+1],
                  "palette":palette,"blocks":body,"entities":[],"DataVersion":3465})
    render(path,{
        "south":eye(0,40,187,at=(0,82,0),fov=78,fog=1000),
        "approach":eye(62,13,150,at=(0,74,0),fov=86,fog=1000),
        "landing":eye(-85,177,-155,at=(0,79,0),fov=78,fog=1000),
        "gate":eye(2,1,60,at=(0,6,41),fov=83),
        "yard":eye(11,11,8,at=(0,20,0),fov=98),
        "intake":eye(15,11,-15,at=(0,15,0),fov=95),
        "mess":eye(-3,11,-10,at=(1,12,-20),fov=91),
        "laundry":eye(5,11,10,at=(1,12,20),fov=91),
        "clinic":eye(-12,11,-3,at=(-19,12,2),fov=96),
        "workshop":eye(10,11,2,at=(20,12,0),fov=93),
        "gallery":eye(-7,17,-13,at=(3,24,4),fov=98),
        "cell":eye(13,11,13,at=(17,12,17),fov=103),
        "vent":eye(-5,11,25,at=(6,12,26),fov=85),
        "plain":eye(11,11,7,at=(0,20,0),fov=101,light="vanilla"),
        "plan":eye(0,50,0,at=(0,10,0),fov=89,clip=[-24,10,-24,24,13,35]),
    },folder,(x0,y0,z0),size=(800,640),sun=(228,37),ground=-1)


if __name__=="__main__":
    exterior()
    interior()
    validate()
    if "bake" in sys.argv:
        write_plan(b,ROOT/"src/main/resources/data/pinnacleofpower/republic_prison.plan.gz")
    else:
        preview()
