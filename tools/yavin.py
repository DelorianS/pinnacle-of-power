"""The Hollow Eye, a Massassi stepped temple on Yavin 4. Run python tools/yavin.py.

Coordinates measured from the boss axis. Base stones Y0 align with terrain.
The south stair goes from Z44 to Z25. Arena floor Y20, lodestone at Z14.
"""
from math import hypot, cos, atan2
from pathlib import Path

from buildkit import Build, Mix, eye, noise, show

OUT = Path(__file__).resolve().parents[1]/"src/main/resources/data/pinnacleofpower/structures/yavin/temple.nbt"
STONE = Mix(stone_bricks=7, cracked_stone_bricks=2, andesite=3, scale=4)
WET = Mix(mossy_stone_bricks=6, tuff=3, stone_bricks=4, scale=5)
DARK = "deepslate_tiles"
ASH = "polished_blackstone"
SAND = "polished_andesite"
BLOOD = "red_nether_bricks"
GLOW = "shroomlight"
COPPER = "waxed_cut_copper"
FIRE = "ochre_froglight"
MARK = "chiseled_polished_blackstone"
SIGNS = (-1,1)


def terraces(b):
    for t in range(4):
        r,y=36-t*4,t*5
        b.ring(-r,y,-r,r,y+4,r,WET if t<2 else STONE)
        b.ring(-r-1,y,-r-1,r+1,y+1,r+1,DARK)
        b.ring(-r-1,y+4,-r-1,r+1,y+4,r+1,ASH)
        for i in range(r-4,r+2):
            b.ring(-i,y+5,-i,i,y+5,i,SAND if i==r+1 else STONE)
        for facing in ("north","south","east","west"):
            f=b.frame(0,y,0,facing)
            for x in range(-r+4,r,8):
                f.fill(x-1,1,r+1,x+1,4,r+1,STONE)
                f.fill(x,1,r+2,x,3,r+2,ASH)
                f.set(x,3,r+2,MARK)
                f.set(x,4,r+2,"polished_blackstone_slab")
                for side in SIGNS:
                    f.set(x+side,2,r+2,"stone_brick_stairs[facing=north]")
                    f.set(x+side,4,r+2,"stone_brick_stairs[half=top,facing=north]")
                if x+5<r:
                    f.fill(x+3,3,r+1,x+5,3,r+1,"polished_blackstone_stairs[half=top,facing=north]")
                    f.fill(x+3,2,r+1,x+5,2,r+1,"mossy_stone_brick_slab")
                    f.set(x+4,3,r,GLOW)
        for i in SIGNS:
            for j in SIGNS:
                x,z=i*r,j*r
                b.fill(x-2,y,z-2,x+2,y+5,z+2,STONE)
                b.ring(x-3,y,z-3,x+3,y+1,z+3,DARK)
                b.ring(x-3,y+4,z-3,x+3,y+4,z+3,DARK)
                b.fill(x-2,y+6,z-2,x+2,y+6,z+2,"stone_brick_slab")
                b.set(x,y+6,z,GLOW).set(x,y+7,z,"polished_blackstone_slab")
    b.fill(-40,0,-40,40,0,-37,WET)
    for i in SIGNS:
        b.fill(i*40,0,-37,i*37,0,37,WET)
    b.fill(-8,0,37,8,0,48,WET)
    for y in range(1,21):
        z=45-y
        b.fill(-6,max(0,y-7),z,6,y-1,z,STONE)
        b.fill(-6,y,z,6,y,z,"stone_brick_stairs[facing=north]")
        for i in SIGNS:
            if y%5==0:
                b.set(i*4,y,z,"polished_andesite_stairs[facing=north]")
            b.set(i*5,y,z,"polished_blackstone_stairs[facing=north]")
            b.set(i*6,y,z,"red_nether_brick_stairs[facing=north]")
            b.fill(i*7,max(0,y-6),z,i*9,y,z,ASH)
            b.fill(i*7,y+1,z,i*9,y+1,z,SAND)
            b.set(i*8,y+2,z,"polished_blackstone_stairs[facing=north]")
            if y in (1,6,11,16,20):
                x=i*8
                b.fill(x,y+1,z,x,y+3,z,MARK)
                b.set(x,y+2,z,COPPER).set(x,y+4,z,GLOW)
                b.set(x,y+5,z,"polished_blackstone_slab")
    for side in SIGNS:
        # Low sentries at the stair's foot.
        x=11*side
        b.fill(x-2,0,40,x+2,1,44,WET).fill(x-1,2,41,x+1,6,43,ASH)
        b.fill(x-2,7,40,x+2,7,44,DARK)
        for z in (40,44):
            b.fill(x,2,z,x,6,z,BLOOD)
            for y in (3,5):
                b.set(x,y,z,GLOW)
        b.ring(x-2,8,40,x+2,8,44,"polished_blackstone_slab")
        b.fill(x-1,8,41,x+1,8,43,GLOW).set(x,9,42,FIRE)
        b.fill(4*side,0,45,4*side,0,48,ASH)
        b.fill(5*side,0,45,5*side,0,48,BLOOD)
        b.fill(6*side,0,45,6*side,0,48,SAND)


def sanctum(b):
    # At the north end a second, steeper temple rises from the jungle.
    # The scarlet seam splits around a sunken eye, above the closed tomb.
    for y in range(6,45):
        dy=max(0,y-21)
        w=15-dy//2
        z=-20-dy//3
        back=-35+dy//5
        if y<21:
            b.fill(-w,y,back,w,y,min(-25,-36+4*(y//5)+1),DARK if y%5==1 else WET)
            for x in range(-15,16,5):
                b.set(x,y,back-1,MARK if y%5==0 else ASH)
            continue
        b.fill(-w,y,back,w,y,z,ASH if dy%5 in (0,4) else STONE)
        for x in range(-w,w+1):
            if abs(x)>=w-1:
                b.fill(x,y,back-1,x,y,z+1,ASH if abs(x)==w else COPPER)
            if x%5==0:
                b.set(x,y,back-1,DARK if dy%5 else MARK)
        for i in SIGNS:
            # Carve the return walls as well – inbound ships may pass behind the shrine.
            for depth in range(back+2,z,4):
                b.set(i*w,y,depth,MARK if dy%4 else COPPER)
            if dy<=17:
                b.set(i*4,y,back-1,BLOOD if dy%3 else GLOW)
        b.fill(-3,y,z,3,y,min(-20,z+1),DARK)
        for i in SIGNS:
            b.set(i*3,y,z+1,BLOOD)
            b.set(2*i,y,z+1,COPPER if dy%5==0 else ASH)
            b.set(i*(w-2),y,z+1,DARK if dy%3 else GLOW)
    for x in range(-10,11):
        for y in range(21,43):
            dy=y-33
            a=abs(x)
            d=abs(dy)+a
            if d<=10:
                block=MARK if d==10 else COPPER if d==9 else DARK
                if d<9 and abs(dy)*2+a<=8: block=BLOOD
                if abs(dy)*2+a<=6: block=GLOW
                if d<4 and a<=1: block=ASH
                if not x and abs(dy)<2: block=FIRE
                b.fill(x,y,-21-(y-21)//3,x,y,-20,block)
            if y<=27 and a+max(0,y-25)<=4:
                b.fill(x,y,-22,x,y,-20,MARK if a+max(0,y-25)==4 else DARK)
                if a==0 and y<27: b.set(x,y,-20,BLOOD)
                if a==2 and y in (23,25): b.set(x,y,-20,GLOW)
    for side in SIGNS:
        for x in (7,10):
            for y in range(21,27):
                b.fill(x*side,y,-22,x*side,y,-19,DARK)
                b.set(x*side,y,-19,MARK if y%2 else GLOW)
        b.fill(6*side,27,-21,11*side,27,-19,ASH)
        b.fill(6*side,28,-20,11*side,28,-19,"polished_blackstone_slab")
        b.fill(8*side,21,-19,9*side,21,-19,"polished_blackstone_stairs[facing=north]")
        b.fill(8*side,26,-19,9*side,26,-19,"polished_blackstone_stairs[facing=north,half=top]")
        b.fill(8*side,22,-20,9*side,25,-20,BLOOD)
    for y in range(7,43):
        depth=-36+max(0,y-21)//5
        b.fill(-1,y,depth-1,1,y,depth,ASH if y%4 else MARK)
        b.set(0,y,depth-1,GLOW if y%4==0 else BLOOD)
    b.fill(-4,45,-32,4,45,-26,DARK)
    b.fill(-3,46,-31,3,46,-27,"polished_blackstone_slab")
    for sx in SIGNS:
        for z in (-20,20):
            obelisk(b,sx*20,z,14 if z<0 else 10)


def obelisk(b,x,z,h):
    # Narrow, rune-lit lanterns with gold collars and splayed feet.
    for y in range(h):
        r=3 if y<2 else 2 if y<5 or y==h-2 else 1
        b.fill(x-r,21+y,z-r,x+r,21+y,z+r,ASH if y%4 else DARK)
        for facing in ("north","south","east","west"):
            f=b.frame(x,21+y,z,facing)
            f.set(0,0,r,BLOOD if y%3 else GLOW)
            if 2<=y<=4:
                f.set(-1,0,r,SAND).set(1,0,r,SAND)
            if y==h-2 or y==1:
                f.fill(-r+1,0,r,r-1,0,r,COPPER)
            if y>=h-1:
                f.set(0,0,r,FIRE)
            if y==h-2:
                for i in SIGNS:
                    f.set(2*i,-1,1,"polished_blackstone_stairs[half=top,facing=north]")
                    f.set(2*i,1,2,"polished_blackstone_wall")
    b.fill(x-1,21+h,z-1,x+1,21+h,z+1,DARK)
    b.set(x,22+h,z,MARK)


def mosaic(x,z):
    r=hypot(x,z)
    spoke=cos(8*atan2(z,x))
    near,far=sorted((abs(x),abs(z)))
    if r<1.6: return MARK
    if r<2.4: return FIRE
    if r<4.5: return BLOOD if spoke>0 else DARK
    if r<5.4: return COPPER
    if r<6.5: return ASH
    if r<12.5 and spoke>(r-7)*.28-.56:
        return SAND if spoke>.93 else ASH if r<10 else MARK
    if abs(r-12)<.7: return DARK
    if abs(r-13)<.48 and spoke<-.68: return GLOW
    if abs(r-17)<.55: return COPPER
    if abs(r-18)<.6: return DARK
    if near<2 and far in (14,15,16):
        return MARK if near==1 else GLOW
    if near==far and near in (10,11): return GLOW
    if r>=20 and (far%4==0 or near%4==0): return DARK
    return None


def court(b):
    b.fill(-24,19,-24,24,19,24,DARK)
    b.fill(-24,20,-24,24,20,24,STONE)
    for x in range(-24,25):
        for z in range(-24,25):
            b.set(x,20,z,mosaic(x,z))
    # A single pale stone sits in a copper diamond at the top of the procession.
    for x in range(-2,3):
        for z in range(12,17):
            distance=abs(x)+abs(z-14)
            if distance==1: b.set(x,20,z,ASH)
            if distance==2: b.set(x,20,z,GLOW if x==0 else COPPER)
    b.set(0,20,14,"lodestone")
    for facing in ("north","south","east","west"):
        f=b.frame(0,21,0,facing)
        for x in range(-23,24):
            if facing=="south" and abs(x)<=7: continue
            f.set(x,0,24,DARK)
            f.set(x,1,24,"polished_blackstone_slab")
            if x%5==0:
                f.set(x,0,24,MARK).set(x,1,24,GLOW).set(x,2,24,"polished_blackstone_slab")


def canopy(b):
    # Break the rhythm of the four terraces with windblown leaves trailing from the lip.
    for index,facing in enumerate(("south","west","east","north")):
        f=b.frame(0,0,0,facing)
        for tier in range(4):
            r,y=37-4*tier,5+5*tier
            for x in range(-r+3,r-2):
                if facing=="south" and abs(x)<11 or facing=="north" and abs(x)<17:
                    continue
                if noise(x//6,index,tier)<.38 or noise(x,index,tier)<.18:
                    continue
                n=noise(tier,x,index)
                f.fill(x,y+1,r-1,x,y+1,r+1,"jungle_leaves")
                f.fill(x,y-int(5*n),r+2,x,y+1,r+2,"jungle_leaves")
                f.set(x,y,r+1,"moss_block")
                if n>.65:
                    f.set(x,y+2,r,"flowering_azalea_leaves")



def supports(b):
    # Filled piers tie the combat dais to the ground. Floor inlays light the hollow core.
    for x in range(-30,31,10):
        for z in range(-30,31,10):
            if abs(x)<=20 and abs(z)<=20:
                b.fill(x-1,0,z-1,x+1,18,z+1,DARK)
                b.ring(x-1,2,z-1,x+1,2,z+1,GLOW)
            if b.get(x,1,z)=="air":
                b.set(x,0,z,GLOW)


def temple():
    b=Build("yavin")
    terraces(b)
    court(b)
    sanctum(b)
    canopy(b)
    supports(b)
    return b


if __name__=="__main__":
    b=temple()
    assert b.bounds()==(-40,0,-40,40,46,48)
    assert b.get(0,20,14)=="lodestone" and b.get(0,20,0)==MARK
    assert all(x*x+z*z>19**2 or y<=20 for x,y,z in b.cells)
    assert all(b.get(x,20,z)!="air" for x in range(-19,20) for z in range(-19,20))
    for y in range(1,21):
        for x in range(-4,5):
            assert "stairs[facing=north]" in b.get(x,y,45-y)
            assert b.get(x,y+1,45-y)==b.get(x,y+2,45-y)=="air"
    print(b.bounds(),len(b.cells),flush=True)
    print(b.save(OUT),flush=True)
    show(b,shots={
        "arrival":eye(-58,52,103,at=(0,13,0),fov=65),
        "summit":eye(0,21,16,at=(0,29,-19),fov=84),
        "stair":eye(5,2,54,at=(0,12,30),fov=88),
        "eye":eye(0,84,5,at=(0,20,0),fov=73),
        "back":eye(55,39,-93,at=(0,16,0),fov=82),
        "summon":eye(0,21,18,at=(0,20,14),fov=78),
        "vanilla":eye(-9,21,4,at=(8,28,-21),fov=88,light="vanilla"),
    },size=(896,504),ground=-1,biome=("5F9530","468331"))
