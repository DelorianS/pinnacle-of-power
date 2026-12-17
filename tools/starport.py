"""Bake the supplied Java 1.16 save into a safe, reduced block silhouette and its port."""
import io
import sys
import zipfile
import zlib
from pathlib import Path

import numpy as np
from buildkit import Build, eye, show, nbt

OUT = Path(__file__).resolve().parents[1] / 'src/main/resources/data/pinnacleofpower/structures'
LIGHT = "sea_lantern"
EDGE = "polished_deepslate"
DECK = "smooth_stone"
FRAME = "polished_andesite"
ACCENT = "waxed_oxidized_copper"


def sections(path):
    with zipfile.ZipFile(path) as source:
        for name in source.namelist():
            if '/region/' not in name or not name.endswith('.mca'):
                continue
            d = source.read(name)
            for i in range(0, min(len(d), 4096), 4):
                start = int.from_bytes(d[i:i+3], "big") * 4096
                if not start:
                    continue
                size = int.from_bytes(d[start:start+4], "big")
                raw = zlib.decompress(d[start+5:start+4+size])
                if b'Palette' not in raw:
                    continue
                chunk = nbt.read(io.BytesIO(raw))['Level']
                for s in chunk.get("Sections", []):
                    if "Palette" in s:
                        yield chunk['xPos'], s['Y'], chunk['zPos'], [p["Name"][10:] for p in s["Palette"]], s['BlockStates']


def group(name):
    if name in ('air', 'void_air', 'cave_air', 'command_block', 'barrier'):
        return 0
    if name.startswith('red'):
        return 2
    if 'sea_lantern' in name or 'diamond' in name:
        return 4
    if 'quartz' in name or 'white' in name:
        return 5
    if 'black' in name or name.startswith('nether'):
        return 3
    if 'cyan' in name:
        return 7
    if 'basalt' in name:
        return 8
    if name.startswith('gray'):
        return 6
    if 'andesite' in name or name.startswith(('smooth', 'light_gray')):
        return 9
    return 1


def destroyer(path):
    # A six-block sample retains the twin spires, broadside notches and staggered engines.
    # Only the palette class is used. No entities, logic, block NBT or player data.
    grid = np.zeros((69, 33, 155, 10), dtype=np.int16)
    for x, y, z, names, data in sections(path):
        bits = max(4, (len(names)-1).bit_length())
        words = np.array(data, dtype=np.int64).view(np.uint64)
        shifts = np.arange(0, 64//bits*bits, bits, dtype=np.uint64)
        a = ((words[:, None] >> shifts) & ((1 << bits)-1)).flatten()[:4096]
        g = np.array([group(n) for n in names])[a]
        k = np.where(g > 0)[0]
        np.add.at(grid, ((z*16+(k//16)%16+396)//6, (y*16+k//256-9)//6,
                         (x*16+k%16+372)//6, g[k]), 1)
    weights = [0, 1, 6, 2, 7, 4, 1, 1, 2, 1.2]
    palette = [None, DECK, 'red_concrete', EDGE, LIGHT, 'smooth_quartz', 'gray_concrete',
               'cyan_terracotta', 'polished_basalt', FRAME]
    b = Build('docked_venator')
    for x, y, z in np.argwhere(grid.sum(axis=3) >= 6).tolist():
        b.set(x-34, y, z-77, palette[np.argmax(grid[x,y,z]*weights)])
    # Attach retractable gear to the belly rather than to the permanent strip.
    for z, span in [(-51, 5), (-22, 9), (4, 13), (33, 14), (53, 11)]:
        for x in (-span, span):
            for dx in range(-2,3):
                for dz in range(-3,4):
                    if abs(dx)+abs(dz)>4:
                        continue
                    b.set(x+dx,-3,z+dz,EDGE)
                    if abs(dx)<2 and abs(dz)<3:
                        y = -2
                        while y < 9 and (x+dx,y,z+dz) not in b.cells:
                            b.set(x+dx,y,z+dz,FRAME if y in (-2,1) else EDGE)
                            y += 1
            b.fill(x-1,-2,z-3,x+1,-2,z-3,'yellow_terracotta')
    # Fold-out boarding stairs and a recessed illuminated hatch on the starboard side.
    for x in range(23,32):
        y = 32-x-4  # ship coordinates are four blocks above the runway datum
        for z in range(-1,2):
            for v in range(y+1,y+4):
                b.cells.pop((x,v,z),None)
        b.fill(x,y,-1,x,y,1,'polished_deepslate_stairs[facing=west]')
        for z in (-2,2):
            b.set(x,y,z,FRAME)
            b.set(x,y+1,z,LIGHT if x%3==0 else EDGE)
    b.fill(21,5,-2,22,5,2,EDGE)
    b.fill(21,6,-1,22,9,1,EDGE)
    b.fill(22,9,-1,22,9,1,LIGHT)
    return b


def port():
    b = Build('starport')
    for z in range(-81,82):
        for x in range(-37,38):
            if abs(z)+abs(x)>108:
                continue
            mat = FRAME if abs(x)>31 else 'gray_concrete'
            if abs(x) in (1,29) or abs(x)==34 and z%9<6:
                mat = 'yellow_terracotta'
            if abs(x)==30 and z%6==0:
                mat = LIGHT
            b.set(x,0,z,mat)
    for z in (-42,-14,14,42):
        for x in (53,81):
            for i in range(-14,15):
                for j in range(-14,15):
                    d = max(abs(i),abs(j),round((abs(i)+abs(j))*.71))
                    if d > 14:
                        continue
                    mat = DECK if d<=11 else FRAME
                    if d==11:
                        mat = ACCENT if abs(i*j)>9 else LIGHT
                    if d==13:
                        mat = EDGE
                    b.set(x+i,0,z+j,mat)
    b.fill(34,0,-56,41,0,56,FRAME)
    b.fill(39,0,-2,93,0,2,FRAME)
    for z in range(-78,79):
        for s in (-1,1):
            x = s*36
            b.set(x,-1,z,EDGE)
            if z%12 in range(4,9):
                b.set(x,1,z,'polished_deepslate_slab')
            if z%12==6:
                b.set(x,1,z,FRAME).set(x,2,z,LIGHT)
            if abs(z)%18 in (5,6,7):
                for i in range(2,26):
                    b.set(s*i,0,z,'cyan_terracotta' if i%5 else FRAME)
            if abs(z)%18==9:
                for i in range(5):
                    b.set(s*(23+i),0,z+i,'smooth_quartz')
        if abs(z)%9==4:
            b.fill(-35,-1,z,35,-1,z,EDGE)
    digits = ['bc','abged','abgcd','fgbc','afgcd','afgecd','abc','abcdefg']
    for i in range(8):
        x = (53,81)[i//4]
        z = (i%4)*28-42
        for a in range(-14,15):
            for c in range(-14,15):
                if (x+a,0,z+c) not in b.cells and abs(z+c)<54 and x+a<93:
                    b.set(x+a,0,z+c,EDGE)
                if max(abs(a),abs(c))==13:
                    b.set(x+a,-1,z+c,EDGE)
        for k, label in enumerate('abcdefg'):
            if label not in digits[i]:
                continue
            if k in (0,3,6):
                v = z+{0:-4,3:4,6:0}[k]
                b.fill(x-2,0,v,x+2,0,v,'cyan_terracotta')
            else:
                u = x+(2 if k<3 else -2)
                v = z+(-2 if k in (1,5) else 2)
                b.fill(u,0,v-1,u,0,v+1,'cyan_terracotta')
    for x in (40,67,94):
        for z in range(-56,57,28):
            if z==0:
                continue
            b.fill(x-1,0,z-1,x+1,1,z+1,EDGE)
            b.fill(x,2,z,x,5,z,FRAME)
            b.fill(x-1,5,z,x+1,5,z,ACCENT)
            b.fill(x-1,6,z,x+1,6,z,LIGHT)
            b.fill(x-1,7,z,x+1,7,z,'polished_deepslate_slab')
    # Blue transfer gate and opposing amber airlock.
    b.fill(31,0,-4,43,0,4,EDGE)
    for x in (32,40):
        mat = 'yellow_terracotta' if x==32 else ACCENT
        for z in (-3,3):
            b.fill(x-1,1,z,x+1,4,z,FRAME)
            b.fill(x,1,z,x,4,z,mat)
            b.set(x+(1 if x==32 else -1),3,z,LIGHT)
        b.fill(x if x==32 else x-1,5,-3,x+1,5,3,mat)
        b.fill(x,0,-2,x,0,2,LIGHT)
        b.fill(x if x==32 else x-1,6,-2,x+1,6,2,'polished_deepslate_slab')
    for x in (-26, 0, 26, 53, 81):
        for z in ((-63,-21,21,63) if x<40 else (-42,-14,14,42)):
            b.fill(x-5,-2,z-5,x+5,-1,z+5,EDGE)
            b.fill(x-3,-4,z-3,x+3,-3,z+3,FRAME)
            b.fill(x-2,-6,z-2,x+2,-5,z+2,EDGE)
            b.fill(x-2,-7,z-2,x+2,-7,z+2,ACCENT)
    for z in range(-56,57):
        for x in range(39,96):
            if (x,0,z) not in b.cells:
                b.set(x,0,z,FRAME)
        if z%4==0:
            b.fill(37,-1,z,95,-1,z,EDGE)
        b.set(95,1,z,LIGHT if z%9==0 else 'polished_deepslate_slab')
    for z in (-56,56):
        b.fill(42,1,z,65,1,z,'polished_deepslate_slab')
        b.fill(69,1,z,92,1,z,'polished_deepslate_slab')
    for x in (40,67):
        for z in (-28,28):
            for i in (-1,1):
                b.fill(x+2*i,1,z-1,x+2*i,1,z+1,ACCENT)
                b.set(x+2*i,2,z,'smooth_stone_slab')
            b.fill(x-1,2,z,x+1,2,z,FRAME)
    return b


def main():
    ship = destroyer(sys.argv[1])
    dock = port()
    print(ship.bounds(), dock.bounds(), len(ship.cells), len(dock.cells))
    ship.save(OUT/"docked_venator.nbt")
    dock.save(OUT/"starport.nbt")
    for (x,y,z), mat in ship.cells.items():
        assert (x,y+4,z) not in dock.cells, (x,y+4,z)
        dock.set(x,y+4,z,mat)
    show(dock, shots={'arrival':eye(147,121,-101,at=(25,5,0),fov=57,fog=880,sun_yaw=-65),
                      'access':eye(38,3,-7,at=(25,5,0),fov=76,light='vanilla'),
                      'engines':eye(-30,34,133,at=(0,10,34),fov=64,day=.18,fog=480),
                      'bays':eye(80,11,36,at=(49,2,-4),fov=80,fog=500)},size=(960,540))


if __name__ == '__main__':
    main()
