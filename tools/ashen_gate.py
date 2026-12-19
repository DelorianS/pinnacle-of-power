"""Rebuild Moraband's Ashen Gate template. Pass --preview for BuildKit contact sheets."""
from pathlib import Path
from random import Random
import sys

from buildkit import Build, eye, show

MOD = "pinnacleofpower:"
DUST, SHALE, CINDER, CLAY, DARK, TRIM, RUNE, SUN, LAMP = (MOD + s for s in (
    "moraband_dust", "moraband_shale", "cinderstone", "sunbaked_ashlar", "tomb_basalt",
    "sith_frieze", "sith_runelight", "captive_sunlight", "sentinel_lamp"))
SIDES = (-1, 1)
SLAB = "polished_blackstone_slab"


def pyramid(b):
    # Broad battered plinth with a recessed portico. North is -Z.
    for y in range(1, 12):
        w = 20 - y // 5
        b.fill(-w, y, -38, w, y, -8, CINDER if y < 9 else DARK)
    b.fill(-20, 10, -39, 20, 11, -5, DARK)
    b.fill(-19, 12, -38, 19, 12, -6, TRIM)
    b.air(-14, 1, -12, 14, 9, -8)
    b.air(-3, 1, -19, 3, 8, -12)
    b.air(-10, 1, -33, 10, 9, -18)
    # Recessed portico and corbelled opening.
    for x in range(-18, 19):
        if abs(x) in (0, 5, 9, 13, 17):
            b.set(x, 10, -5, RUNE)
        b.set(x, 9, -5, SLAB+"[type=top]")
    for s in SIDES:
        guardian(b, s)
        for x in (13, 17):
            b.fill(s*(x-1), 1, -10, s*(x+1), 9, -7, DARK)
            b.fill(s*x, 2, -6, s*x, 8, -6, CINDER)
            b.set(s*x, 7, -6, RUNE)
            b.set(s*x, 8, -6, TRIM)
        for y in range(1, 10):
            w = 4 - max(0, y-6)
            b.fill(s*w, y, -17, s*(w+1), y, -12, DARK)
            b.set(s*w, y, -12, RUNE if y in (2, 7) else CINDER)
        for z in (-15, -10):
            b.set(s*3, 1, z, CINDER)
            b.set(s*3, 2, z, LAMP)

    # Two crests rise from a continuous cornice. Sunlight is trapped behind the cleft.
    for i in range(23):
        y = 13 + i
        w = 19 - max(0, i-4)
        front, rear = -6 - i//2, -38 + i//2
        gap = 2 if i < 13 else 1
        for s in SIDES:
            b.fill(s*gap, y, rear, s*w, y, front, CLAY)
            b.fill(s*w, y, rear, s*w, y, front, SHALE)
            b.fill(s*gap, y, rear, s*gap, y, front, CINDER)
            if i < 13:
                b.fill(s*(gap+1), y, front, s*(gap+1), y, front+1, SHALE)
            if i <= 10:
                x = s*(16-i//2)
                b.fill(x, y, front, x, y, front+1, CINDER)
        if i < 20:
            b.fill(1-gap, y, rear+4, gap-1, y, front-4, DARK)
            if i in (1, 5, 9, 13):
                b.set(0, y, front-4, RUNE)
        if 14 <= i <= 20:
            # A continuous diamond at the eye line, even from directly below.
            r = min(2, 3 - abs(17-i))
            b.fill(-r-1, y, -17, r+1, y, -13, DARK)
            b.fill(-r, y, -13, r, y, -13, SUN)
            if r == 2:
                b.set(0, y, -13, DARK)
        if i < 8:
            for z in (-35, -29, -23, -17, -11):
                if rear <= z <= front:
                    for s in SIDES:
                        b.fill(s*w, y, z, s*(w+1), y, z, CINDER)
    for s in SIDES:
        for z in range(-36, -8, 6):
            b.fill(s*19, 1, z-1, s*21, 9, z+1, DARK)
            b.fill(s*21, 2, z, s*21, 8, z, SHALE)
            b.set(s*21, 6, z, TRIM)
    # Rear pilasters and a sealed false door facing out towards the badlands.
    for x in range(-18, 19, 6):
        b.fill(x-1, 1, -39, x+1, 9, -38, DARK)
        b.fill(x, 3, -39, x, 7, -39, TRIM)
        b.set(x, 5, -39, RUNE)
    b.fill(-18, 8, -38, 18, 8, -38, TRIM)


def guardian(b, side):
    # Hood, slit visor, mantle and hands resting on an upright blade.
    x = side*7
    b.fill(x-2, 1, -10, x+2, 1, -4, DARK)
    b.fill(x-1, 2, -9, x+1, 9, -6, CINDER)
    for s in SIDES:
        b.fill(x+2*s, 2, -9, x+2*s, 6, -6, DARK)
        b.fill(x+2*s, 6, -8, x+2*s, 7, -5, SHALE)
        b.fill(x+s, 5, -6, x+s, 5, -4, SHALE)
        b.set(x+s, 8, -5, DARK)
        b.set(x+s, 7, -5, DARK)
        b.set(x+s, 6, -5, TRIM)
    b.fill(x-1, 9, -7, x+1, 9, -5, DARK)
    b.set(x, 8, -6, SUN)
    b.set(x, 8, -5, SLAB+"[type=top]")
    b.set(x, 7, -6, DARK)
    b.fill(x, 2, -4, x, 4, -4, "waxed_cut_copper")
    b.fill(x-1, 4, -4, x+1, 4, -4, TRIM)
    b.set(x, 5, -4, RUNE)


def crypt(b):
    # The aisle, four side niches, stepped vault and hanging lights.
    b.fill(-10, 0, -33, 10, 0, -18, DARK)
    b.fill(-3, 0, -33, 3, 0, -18, CINDER)
    b.fill(-10, 9, -33, 10, 9, -18, DARK)
    for s in SIDES:
        b.fill(s*3, 0, -32, s*3, 0, -18, TRIM)
        b.fill(s*10, 3, -33, s*10, 3, -18, TRIM)
        for z in (-32, -26, -20):
            for i in range(4):
                b.fill(s*(9-i), 8-i, z-1, s*10, 8, z+1, DARK)
            b.fill(s*8, 1, z-1, s*10, 7, z+1, DARK)
            b.fill(s*8, 2, z, s*8, 6, z, CLAY)
            b.set(s*8, 4, z, RUNE)
            b.fill(s*5, 7, z, s*5, 8, z, "chain[axis=y]")
            b.set(s*5, 6, z, "lantern[hanging=true]")
            b.fill(s*4, 8, z, s*7, 8, z, TRIM)
        for z in (-29, -23):
            b.fill(s*8, 1, z-1, s*10, 1, z+1, CLAY)
            b.set(s*8, 2, z, LAMP)
            b.fill(s*10, 2, z, s*10, 6, z, SUN)
            b.set(s*10, 4, z, RUNE)
        b.fill(s*4, 1, -33, s*5, 8, -32, DARK)
        b.fill(s*4, 3, -32, s*4, 7, -32, SHALE)
    for z in (-32, -26, -20):
        b.fill(-4, 8, z, 4, 8, z, CINDER)
        b.set(0, 8, z, RUNE)
    # Sarcophagus below an eclipse relief.
    b.fill(-3, 1, -33, 3, 8, -33, DARK)
    for x in range(-3, 4):
        for dy in range(-3, 4):
            r = x*x + dy*dy
            if 6 <= r <= 10 or (abs(x) == abs(dy) == 2):
                b.set(x, 5+dy, -33, SUN)
    b.fill(0, 3, -32, 0, 7, -32, SHALE)
    b.set(0, 5, -32, RUNE)
    b.fill(-1, 7, -33, 1, 7, -33, SUN)
    b.set(0, 7, -32, "air")
    b.fill(-3, 1, -30, 3, 1, -24, SLAB)
    b.fill(-2, 1, -29, 2, 1, -25, SHALE)
    b.fill(-1, 2, -28, 1, 2, -26, TRIM)
    b.fill(-1, 3, -28, 1, 3, -26, SLAB)
    b.fill(0, 3, -28, 0, 3, -26, DARK)
    b.set(0, 3, -27, RUNE)
    for x in (-2, 2):
        for z in (-29, -25):
            b.set(x, 2, z, LAMP)


def walls(b):
    for s in SIDES:
        for z in range(-7, 43):
            rib = (z + 6) % 12
            # A landslip sheared off the top of two bays. The final bay trails into scree.
            fallen = min(0, abs(z - (13 if s > 0 else 31)) - 6)
            height = (19 if rib <= 2 else 16) + fallen - max(0, z-37)*2
            for y in range(1, height+1):
                x = 14 + y//3
                if rib <= 2:
                    x -= 2
                    mat = DARK if rib == 1 else CINDER
                else:
                    mat = TRIM if y == 3 else DARK if y in (4, 13) else CLAY
                b.fill(s*x, y, z, s*24, y, z, mat)
                if rib == 1:
                    b.set(s*(x-1), y, z, TRIM if y in (4, 11, 17) else DARK)
                elif rib in (0, 2):
                    b.set(s*(x-1), y, z, SHALE)
                elif y in (5, 14):
                    b.set(s*(x-1), y, z, SLAB)
            if rib in (0, 1, 2):
                for i in range(4):
                    b.fill(s*(11-i), 1, z, s*12, 5-i, z, CINDER if rib == 1 else SHALE)
                if rib == 1:
                    b.set(s*8, 2, z, TRIM)
                    b.set(s*8, 3, z, LAMP)


def road(b):
    b.fill(-3, 0, -37, 3, 0, 44, CLAY)
    for s in SIDES:
        b.fill(s*3, 0, -37, s*3, 0, 44, DARK)
        for z in range(-4, 41, 7):
            b.set(s*3, 0, z, TRIM)
        for z in (0, 14, 28):
            b.fill(s*4, 0, z-1, s*12, 0, z+1, CINDER)
            b.set(s*5, 1, z, DARK)
            b.set(s*5, 2, z, LAMP)
        for n, z in enumerate((7, 21, 35)):
            x = s*6
            height = (9, 6, 4)[n] if s < 0 else (9, 7, 3)[n]
            b.fill(x-1, 1, z-1, x+1, 1, z+1, SLAB)
            b.fill(x, 1, z, x, height, z, DARK)
            b.set(x, 2, z, TRIM)
            b.set(x, height-1, z, RUNE)
            b.set(x, height+1, z, SLAB)
    # The three vision positions are fixed by Visions.Rite.ASH.
    for z in (0, 14, 28):
        for x in range(-4, 5):
            for dz in range(-4, 5):
                r = abs(x) + abs(dz)
                if r <= 4:
                    b.set(x, 0, z+dz, (RUNE, DARK, TRIM, DARK, CINDER)[r])
    b.set(0, 0, 0, "shroomlight")


def drifts(b):
    rng = Random(1425)
    # Half-buried causeway, loss of paving at the landing.
    for z in range(-5, 47):
        for x in range(-5, 6):
            if abs(x) + z//8 > 4 and rng.random() < .22:
                b.set(x, 0, z, DUST if z > 32 else SHALE)
    for s in SIDES:
        for _ in range(16):
            x, z = s*rng.randint(9, 15), rng.randint(-2, 47)
            size = rng.uniform(1.4, 4.3)
            for u in range(-4, 5):
                for v in range(-4, 5):
                    if z+v > 48 or abs(x+u) < 7:
                        continue
                    height = size - (u*u + v*v*.68)**.5 + rng.random()*.8
                    if height > 0:
                        b.set(x+u, 0, z+v, SHALE)
                    for y in range(1, int(height)+1):
                        if b.get(x+u, y, z+v) == "air":
                            b.set(x+u, y, z+v, CINDER if y == 1 and size > 3 else SHALE)
        for z in range(1, 46):
            x = rng.randint(4, 11)*s
            if (z > 4 or abs(x) > 4) and b.get(x, 1, z) == "air" and rng.random() < .4:
                b.set(x, 1, z, rng.choice([SLAB, "red_sandstone_slab", "nether_brick_slab"]))
    # Fallen top of the short obelisk.
    b.fill(7, 1, 33, 10, 1, 33, DARK)
    b.set(9, 1, 33, TRIM)


def gate():
    b = Build("ashen_gate")
    with b.scenery():
        b.fill(-24, 0, -40, 24, 0, 48, DUST)
    pyramid(b)
    walls(b)
    road(b)
    crypt(b)
    drifts(b)
    return b


if __name__ == "__main__":
    build = gate()
    target = Path(__file__).resolve().parents[1] / "src/main/resources/data/pinnacleofpower/structures/ashen_gate.nbt"
    if "--preview" in sys.argv:
        show(build, shots={
            "landing": eye(0, 1, 40, at=(0, 10, -12), fov=99),
            "gate": eye(-6, 2, 17, at=(0, 11, -9), fov=107),
            "tomb": eye(-3, 2, -20, at=(0, 3, -29), fov=101),
            "guardian": eye(2, 1, 4, at=(6, 4, -6), fov=85),
            "plaza": eye(0, 4, -7, at=(1, 1, 15), fov=93),
            "overlook": eye(-38, 47, 50, at=(0, 13, -3), fov=76),
        }, size=(800, 450), sun=(63, 34), light="vanilla" if "--vanilla" in sys.argv else None)
    else:
        _, lo = build.save(target)
        assert lo == [-24, 0, -40]
