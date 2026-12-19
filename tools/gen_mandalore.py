"""The Taung oath court. The stone mask watches challengers from the north."""
from math import hypot, sqrt
from pathlib import Path
from PIL import Image
from buildkit import Build, cloud, eye, show

b = Build("mandalore_court")
tile, rim, steel = "deepslate_tiles", "polished_deepslate", "polished_andesite"
gold, light, red = "yellow_terracotta", "ochre_froglight", "red_concrete"
for x in range(-24, 25):
    for z in range(-24, 49):
        d = round(hypot(x, z))
        stone = steel if d < 17 or (z >= 0 and abs(x) < 5) else rim
        b.set(x, 0, z, gold if d == 16 else stone)
        if 20 <= d <= 21 and (z < 0 or abs(x) > 6):
            b.fill(x, 1, z, x, 2, z, tile)

# Stepped brow, visor and cheek plates.
for y, width in enumerate([8]*4 + [7]*7 + [6, 5, 3], 1):
    b.fill(-width, y, -23, width, y, -19, tile)
    for x in range(1-width, width):
        if y >= 3 and y != 9 and (x or y > 9):
            b.set(x, y, -18, gold)
for s in (-1, 1):
    for x, z, h in [(11,-17,19), (18,-10,12), (18,10,12), (9,19,9)]:
        b.fill(x*s-1, 1, z-1, x*s+1, h, z+1, rim)
        b.fill(x*s-1, 5, z+2, x*s+1, h-1, z+2, red)

# A hammered ridge down each cheek and a dark recessed T.
for s in (-1, 1):
    for x in range(1, 7):
        b.fill(x*s, 9, -18, x*s, 9, -18, "black_concrete")
        b.set(x*s, 10, -17, "cut_copper")
        b.set(x*s, 3+abs(4-x), -17, "cut_copper")
        b.set(x*s, 1, -17, steel)
    for y in range(3, 9):
        b.set(2*s, y, -17, gold)
        b.set(s, y, -17, "cut_copper")
    for x, z, h in [(11,-17,19), (18,-10,12), (18,10,12), (9,19,9)]:
        b.fill(x*s-2, h, z-2, x*s+2, h, z+2, tile)
        b.fill(x*s-1, h+1, z-1, x*s+1, h+1, z+1, "polished_andesite_slab")
        b.fill(x*s-1, h-1, z+2, x*s+1, h-1, z+2, gold)
        b.set(x*s, 4, z+2, red)
        b.fill(x*s, 1, z-2, x*s, h-1, z-2, "smooth_basalt")
        for side in [-1,1]:
            b.fill(x*s+side*2, 1, z, x*s+side*2, h-1, z, "deepslate_tile_wall")
            b.set(x*s+side*2, h, z, light)
    for x in (3, 7):
        b.fill(x*s, 1, -24, x*s, 11, -24, "smooth_basalt")
    for y in (3, 8):
        b.fill(-7, y, -24, 7, y, -24, steel)
b.fill(0, 3, -18, 0, 9, -18, "black_concrete")
b.set(0, 12, -17, light)
b.set(0, 11, -17, "cut_copper")
for x in range(-19,20):
    for z in range(-19,20):
        r = round(hypot(x, z))
        if r in (6, 14, 18):
            b.set(x, 0, z, rim)
        if min(abs(x),abs(z)) == 0 and r < 15:
            b.set(x, 0, z, "smooth_stone")
for cx, cz in [(-13,0), (13,0), (0,-13), (0,0)]:
    for x in range(-3,4):
        for z in range(-3,4):
            d = abs(x)+abs(z)
            if d < 4:
                b.set(cx+x, 0, cz+z, [light, gold, tile, gold][d])

# Split standards show their colours from inside the ring too.
for s in (-1, 1):
    for x, z, h in [(11,-17,19), (18,-10,12), (18,10,12), (9,19,9)]:
        for face in [-2, 2]:
            for offset in (-1, 0, 1):
                b.fill(x*s+offset, 5, z+face, x*s+offset, h-2, z+face, red)
                b.set(x*s+offset, h-3-(offset == 0), z+face, gold)
            b.set(x*s, 4, z+face, gold)
            b.set(x*s, 3, z+face, light)
        b.fill(x*s-1, h+2, z, x*s+1, h+2, z, "deepslate_tile_slab")
        b.fill(x*s-1, h+1, z, x*s+1, h+1, z, rim)
    for y in range(6, 14):
        b.set(s*(1+(y//11)), y, -24, steel)
    for x in range(1, 6):
        b.set(x*s, 9, -18, "black_concrete")
        b.set(x*s, 8, -17, "cut_copper")
    for z in range(18, 49):
        b.set(5*s, 0, z, light if z % 5 == 0 else "cut_copper")
        b.set(4*s, 0, z, tile)
    for z in (25, 31, 45):
        x = 8*s
        b.fill(x-1, 1, z-1, x+1, 1, z+1, tile)
        b.fill(x, 2, z, x, 3, z, "chiseled_deepslate")
        b.set(x, 4, z, light)
        b.set(x, 5, z, "deepslate_tile_slab")
    for z in (-15, 15):
        x = s*14
        b.fill(x-1, 1, z-1, x+1, 2, z+1, tile)
        b.set(x, 3, z, light)
        for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)]:
            b.set(x+dx, 3, z+dz, "deepslate_tile_wall")
for x in range(-22, 23):
    for z in range(-22, 23):
        if round(hypot(x,z)) == 21 and (z < 0 or abs(x) > 6):
            if b.get(x, 3, z) == "air":
                b.set(x, 3, z, "polished_andesite_slab")

def globe():
    """The pale, scarred highlands seen from orbit and from the navigation console."""
    img = Image.new("RGBA", (192, 192))
    for j in range(192):
        for i in range(192):
            x, y = (i-95.5)/95, (j-95.5)/95
            if x*x+y*y >= 1:
                continue
            z = sqrt(1-x*x-y*y)
            strata = cloud(30*x, 31*y, 35*z, 7, 19)
            terrain = [(47,77,90),(99,122,133),(137,144,151),(182,173,148),(192,197,181),(227,217,200)]
            c = terrain[max(0,min(5,int(13*strata+abs(y)*2-4)))]
            clouds = min(1,max(0,(cloud(24*x+7*y, 113*y, 60*z, 8, 1)-.5)*3))
            sun = min(1,max(.08,.19-.6*x-.5*y+.55*z))
            pixel = tuple(min(255,int((v*(1-clouds)+239*clouds)*sun + edge*(1-z)**6))
                          for v,edge in zip(c,(82,173,225)))
            img.putpixel((i,j),pixel+(255,))
    img.save(Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower/textures/environment/mandalore.png")


if __name__ == "__main__":
    globe()
    show(b, shots={"approach":eye(.5, 2.6, 20, at=(0, 6, -14), fov=78),
                   "court":eye(16, 22, 27, at=(0, 1, 0), fov=80)},
         size=(640, 360), quality="draft")
