"""Mos Eisley Cantina — weathered Tatooine adobe cantina with recessed Bith bandstand, curved brass bar, vaulted dome, and shaded booths.
Run from worktree root with PYTHONPATH pointing to tools/ (where buildkit lives).
"""
from pathlib import Path
from math import hypot, pi, sin, cos
from buildkit import Build, eye, show, view, blocks

blocks.MOD = Path("src/main/resources/assets").resolve()
view.OUT = Path("build/buildkit").resolve()

b = Build("mos_eisley_cantina")
b.ground = 0

SUN = "pinnacleofpower:sunbaked_plaster"
SALT = "pinnacleofpower:saltworn_plaster"
SOOT = "pinnacleofpower:smoked_plaster"
IRON = "pinnacleofpower:court_iron"
RIB = "pinnacleofpower:fluted_bronze"
BOSS = "pinnacleofpower:bronze_medallion"
GRATE = "pinnacleofpower:pit_grille"
AMBER = "pinnacleofpower:court_lamp"
BLUE = "pinnacleofpower:watch_light"

MUD = "mud_bricks"
MUD_SLAB = "mud_brick_slab"
MUD_WALL = "mud_brick_wall"
SAND_SLAB = "smooth_sandstone_slab"
RED_SLAB = "cut_red_sandstone_slab"
PACKED = "packed_mud"
RUST = "waxed_exposed_cut_copper"
TEAL = "oxidized_cut_copper"
BRASS_SLAB = "waxed_cut_copper_slab"
DARK_LOG = "stripped_dark_oak_log"
DARK_SLAB = "dark_oak_slab"

f = b.fill
put = b.set
air = b.air


def wall_tone(x, y, z):
    """Weathered Tatooine plaster gradient: damp soot & mud at foot, warm sunbaked mid, sun-bleached crown."""
    n = sin(x * 0.61 + z * 0.43) + 0.5 * sin(z * 1.17 - x * 0.31)
    if y == 1:
        return MUD if (x + z) % 3 == 0 else SOOT
    if y == 2:
        return SOOT if n > 0.15 else SUN
    if y == 6:
        return SALT if n > -0.35 else SUN
    if y >= 7:
        return SALT
    return "terracotta" if (y == 3 and n > 0.85) else SUN


def outward_dir(x, z):
    """Cardinal direction pointing outward from center (0, 0)."""
    if abs(x) >= abs(z):
        return "east" if x >= 0 else "west"
    return "south" if z >= 0 else "north"


def inward_dir(x, z):
    if abs(x) >= abs(z):
        return "west" if x >= 0 else "east"
    return "north" if z >= 0 else "south"


def disk(cx, cz, y, r, mat, hole=0.0):
    ir = int(r) + 1
    for i in range(-ir, ir + 1):
        for j in range(-ir, ir + 1):
            d = hypot(i, j)
            if hole <= d <= r:
                val = mat(cx + i, y, cz + j) if callable(mat) else mat
                put(cx + i, y, cz + j, val)


# ------------------------------------------------------------------ 1. Main rounded octagonal adobe shell (x: -9..9, z: -10..10)
for i in range(-9, 10):
    for j in range(-10, 11):
        a, c = abs(i), abs(j)
        if a + c > 15:
            continue
        outer = (a == 9 or c == 10 or a + c == 15)
        # Floor: packed_mud across the main room (required at +8, 0, 0 for Gingar), with subtle masonry framing
        if outer:
            put(i, 0, j, MUD)
        elif a == 5 and c <= 5 or c == 5 and a <= 5:
            put(i, 0, j, MUD)
        elif (i + j) % 7 == 0 and abs(i) < 7 and abs(j) < 7 and not (i == 8 and j == 0):
            put(i, 0, j, SOOT)
        else:
            put(i, 0, j, PACKED)

        if outer:
            for y in range(1, 8):
                put(i, y, j, wall_tone(i, y, j))
            # Parapet cap with alternating iron brackets & adobe slab coping
            put(i, 8, j, IRON if (a + c) % 4 == 0 else MUD)
            if (a + c) % 2 == 0:
                put(i, 9, j, MUD_SLAB if (i + j) % 2 == 0 else SAND_SLAB)
            else:
                put(i, 9, j, MUD_WALL if (a + c) % 4 == 1 else RED_SLAB)
        else:
            # Open central vaulted dome ceiling (d < 6.4) so interior looks up into the sculpted dome!
            if hypot(i, j) >= 6.4:
                put(i, 8, j, SUN if (a + c) % 3 != 0 else SALT)

# Exterior tapered buttresses + sloped stair caps + horizontal stringcourse ledges (rich relief & partial blocks!)
buttress_pts = [
    (-10, -5), (-10, 0), (-10, 5),
    (10, -5), (10, 5),
    (-5, -11), (0, -11), (5, -11),
    (-5, 11), (5, 11),
    (-8, -8), (8, -8), (-8, 8), (8, 8),
    (-7, -9), (7, -9), (-7, 9), (7, 9),
]
for bx, bz in buttress_pts:
    put(bx, 0, bz, MUD)
    f(bx, 1, bz, bx, 2, bz, SOOT)
    put(bx, 3, bz, MUD)
    put(bx, 4, bz, RIB if (abs(bx) == 10 or abs(bz) == 11) else SUN)
    put(bx, 5, bz, SUN)
    # Sloped stair shoulder leaning cleanly into the cantina wall
    put(bx, 6, bz, f"mud_brick_stairs[facing={inward_dir(bx, bz)},half=bottom]")
    put(bx, 7, bz, MUD_WALL)
    put(bx, 8, bz, SAND_SLAB)

# Continuous horizontal corbel stringcourses on flat outer faces (y=3 & y=7)
for j in range(-4, 5):
    if j == 0:
        continue
    put(-10, 2, j, f"mud_brick_slab[type=top]")
    put(-10, 7, j, f"smooth_sandstone_stairs[facing=east,half=top]")
for i in range(-4, 5):
    if i == 0:
        continue
    put(i, 2, -11, f"mud_brick_slab[type=top]")
    put(i, 7, -11, f"smooth_sandstone_stairs[facing=south,half=top]")
for s in (-1, 1):
    for j in (s * 4, s * 6):
        put(10, 7, j, "smooth_sandstone_stairs[facing=west,half=top]")
        put(10, 2, j, "mud_brick_slab[type=top]")

# Deep recessed louvered slit windows on north & west walls (kept outside the west bandstand alcove!)
for j in (-6, -5, 5, 6):
    if abs(-9) + abs(j) <= 15:
        put(-9, 4, j, "tinted_glass")
        put(-9, 5, j, "tinted_glass")
        put(-10, 3, j, "mud_brick_stairs[facing=east,half=top]")
        put(-10, 6, j, "mud_brick_stairs[facing=east,half=bottom]")
        if abs(j) == 5:
            put(-10, 4, j, "spruce_trapdoor[facing=west,open=true]")
            put(-10, 5, j, "spruce_trapdoor[facing=west,open=true]")

for i in (-3, -2, 2, 3):
    put(i, 4, -10, "tinted_glass")
    put(i, 5, -10, "tinted_glass")
    put(i, 3, -11, "mud_brick_stairs[facing=south,half=top]")
    put(i, 6, -11, "mud_brick_stairs[facing=south,half=bottom]")
    if abs(i) == 3:
        put(i, 4, -11, "spruce_trapdoor[facing=north,open=true]")
        put(i, 5, -11, "spruce_trapdoor[facing=north,open=true]")

# Diagonal cornice slab accents on the chamfered corners for rich exterior silhouette
for sx in (-1, 1):
    for sz in (-1, 1):
        for k in range(1, 5):
            cx, cz = sx * (9 - k), sz * (6 + k)
            if abs(cx) + abs(cz) == 15:
                put(cx + sx, 2, cz, MUD_SLAB)
                put(cx + sx, 7, cz, SAND_SLAB)

# ------------------------------------------------------------------ 2. Vaulted Smooth-Stepped Tatooine Adobe Dome + Comms Finial
# Calm sun-bleached Tatooine gradient (warm sunbaked base -> sun-bleached saltworn crown, zero jarring stripes!)
dome_rings = [
    (9, 7.6, 5.8, SUN, MUD_SLAB),
    (10, 6.9, 5.1, SUN, SAND_SLAB),
    (11, 6.0, 4.3, SUN, SAND_SLAB),
    (12, 5.0, 3.3, SALT, SAND_SLAB),
    (13, 3.9, 2.2, SALT, SAND_SLAB),
    (14, 2.6, 0.9, SALT, SAND_SLAB),
]
for y, r_out, r_in, body_mat, rim_slab in dome_rings:
    ir = int(r_out) + 2
    for i in range(-ir, ir + 1):
        for j in range(-ir, ir + 1):
            d = hypot(i, j)
            if r_in <= d <= r_out:
                put(i, y, j, body_mat)
            elif r_out < d <= r_out + 0.75:
                put(i, y, j, rim_slab)

# Fluted bronze meridian ribs + warm interior dome skylight ring
for a_deg in range(0, 360, 45):
    rad_a = a_deg * pi / 180.0
    for y, r in ((9, 7.4), (10, 6.7), (11, 5.8), (12, 4.8)):
        rx, rz = round(r * cos(rad_a)), round(r * sin(rad_a))
        put(rx, y, rz, RIB if y in (9, 11) else MUD)
    # Interior warm crown lamps lighting the vaulted ceiling
    lx, lz = round(4.6 * cos(rad_a)), round(4.6 * sin(rad_a))
    if a_deg % 90 == 0:
        put(lx, 10, lz, AMBER)

# Dome oculus crown & moisture/sensor mast
disk(0, 0, 14, 2.0, IRON, hole=0.9)
put(0, 14, 0, AMBER)
disk(0, 0, 15, 2.2, MUD_SLAB, hole=0.9)
put(0, 15, 0, IRON)
put(0, 16, 0, "iron_bars")
put(0, 17, 0, "lightning_rod")
# Rooftop exhaust cowl & moisture condenser pipes on north-west & north-east roof deck
f(-6, 9, -6, -5, 10, -5, IRON)
put(-6, 11, -6, GRATE)
put(-5, 11, -5, "lightning_rod")
f(5, 9, -6, 6, 10, -6, RUST)
put(5, 11, -6, MUD_SLAB)
put(6, 11, -6, "lightning_rod")

# ------------------------------------------------------------------ 3. Arched East Entrance Vestibule (x=9..11, z=-3..3)
# Invariants: x=4..11, z=0 clear floor y=0 & air y=1..2 (TatooineTests), packed_mud at (8, 0, 0) (Gingar!)
for dz in range(-2, 3):
    put(9, 0, dz, PACKED)
    put(10, 0, dz, MUD if abs(dz) == 2 else PACKED)
    put(11, 0, dz, MUD if abs(dz) == 2 else "smooth_sandstone")
    top = 5 if abs(dz) <= 1 else 4
    air(9, 1, dz, 11, top, dz)
for s in (-1, 1):
    f(9, 1, s * 3, 10, 6, s * 3, SOOT)
    put(10, 1, s * 3, MUD)
    put(10, 3, s * 3, AMBER)
    put(10, 5, s * 3, BOSS)
    f(11, 1, s * 3, 11, 5, s * 3, MUD)
    put(11, 4, s * 3, RIB)
    put(11, 6, s * 3, MUD_SLAB)
    # Grounded mud-brick wall jambs supporting crisp inverted arch brackets!
    jamb_dir = "south" if s > 0 else "north"
    f(11, 1, s * 2, 11, 3, s * 2, MUD_WALL)
    put(11, 4, s * 2, f"mud_brick_stairs[facing={jamb_dir},half=top]")
    put(10, 5, s * 2, f"mud_brick_stairs[facing={jamb_dir},half=top]")
    put(9, 5, s * 2, f"mud_brick_stairs[facing={jamb_dir},half=top]")
f(9, 6, -2, 11, 6, 2, IRON)
f(9, 7, -3, 10, 7, 3, SALT)
f(11, 7, -2, 11, 7, 2, SAND_SLAB)
put(11, 6, 0, BLUE)

# Iconic glowing teal-and-bronze Cantina Blade Sign jutting east over the spaceport lane
f(10, 8, -3, 14, 8, -3, IRON)
f(10, 13, -3, 14, 13, -3, IRON)
f(10, 9, -3, 10, 12, -3, RIB)
f(14, 9, -3, 14, 12, -3, RIB)
for x in range(11, 14):
    for y in range(9, 13):
        rim = (y in (9, 12))
        put(x, y, -3, TEAL if rim else ("cyan_concrete" if x == 12 and y == 11 else "sea_lantern"))
put(12, 14, -3, MUD_SLAB)

# ------------------------------------------------------------------ 4. Arched South Entrance Vestibule (z=10..11, x=-2..2)
for dx in range(-2, 3):
    put(dx, 0, 10, PACKED)
    put(dx, 0, 11, MUD if abs(dx) == 2 else "smooth_sandstone")
    top = 5 if abs(dx) <= 1 else 4
    air(dx, 1, 10, dx, top, 11)
for s in (-1, 1):
    f(s * 3, 1, 10, s * 3, 6, 11, SOOT)
    put(s * 3, 3, 11, AMBER)
    put(s * 3, 5, 11, RIB)
    put(s * 3, 7, 11, MUD_SLAB)
    jamb_dir = "east" if s > 0 else "west"
    f(s * 2, 1, 11, s * 2, 3, 11, MUD_WALL)
    put(s * 2, 4, 11, f"mud_brick_stairs[facing={jamb_dir},half=top]")
    put(s * 2, 5, 10, f"mud_brick_stairs[facing={jamb_dir},half=top]")
f(-2, 6, 10, 2, 6, 11, IRON)
f(-2, 7, 11, 2, 7, 11, SAND_SLAB)
put(0, 6, 11, BLUE)

# ------------------------------------------------------------------ 5. INTERIOR: Perimeter Ceiling Ribs & Structural Arches
for x in (-6, 5):
    f(x, 7, -7, x, 7, 7, MUD)
    put(x, 7, 0, RIB)
for z in (-6, 6):
    f(-6, 7, z, 6, 7, z, MUD)
    put(0, 7, z, RIB)

# ------------------------------------------------------------------ 6. WEST BANDSTAND ALCOVE (Modal Nodes Stage! x=-8..-6, z=-4..4)
for x in (-8, -7, -6):
    for z in range(-4, 5):
        if x == -6 and abs(z) == 4:
            continue
        put(x, 1, z, MUD if x == -6 else SOOT)
        if x == -6 and abs(z) <= 2:
            put(x, 1, z, RIB)
# Step up onto bandstand from east floor
for z in (-2, -1, 0, 1, 2):
    put(-5, 1, z, "mud_brick_slab[type=bottom]")
# Acoustic fluted-bronze backdrop wall & warm stage spotlights on west wall (x=-9)
for z in (-3, -1, 1, 3):
    f(-9, 2, z, -9, 6, z, RIB)
for z in (-2, 0, 2):
    put(-9, 5, z, AMBER)
    put(-9, 3, z, BOSS)
# Framing stage arch pillars & overhead warm/blue stage lights
for s in (-1, 1):
    f(-6, 1, s * 4, -6, 6, s * 4, IRON)
    put(-6, 4, s * 4, AMBER)
    jamb_dir = "south" if s > 0 else "north"
    put(-6, 6, s * 3, f"mud_brick_stairs[facing={jamb_dir},half=top]")
put(-6, 7, 0, BLUE)
put(-7, 7, -2, AMBER)
put(-7, 7, 2, AMBER)
# Stage Jukebox tucked at north end of bandstand (inserting a disc pauses the band!)
put(-7, 2, -4, "jukebox")
put(-7, 2, 4, "decorated_pot")

# ------------------------------------------------------------------ 7. ICONIC CENTRAL U-SHAPED CANTINA BAR (x=-2..3, z=-3..3)
for x in range(-2, 4):
    for s in (-1, 1):
        put(x, 1, s * 3, DARK_LOG)
        put(x, 2, s * 3, BRASS_SLAB)
for z in range(-2, 3):
    put(-2, 1, z, DARK_LOG)
    put(-2, 2, z, BRASS_SLAB)
put(3, 1, 2, DARK_LOG)
put(3, 2, 2, BRASS_SLAB)
put(3, 1, -2, DARK_LOG)
put(3, 2, -2, BRASS_SLAB)

# Glowing brass drink dispenser center island (x=0..1, z=-1..1) — iconic Mos Eisley cantina pipes!
f(0, 1, -1, 1, 1, 1, GRATE)
for z in (-1, 1):
    f(0, 2, z, 0, 5, z, "honey_block")
    put(0, 6, z, IRON)
    f(1, 2, z, 1, 4, z, RIB)
    put(1, 5, z, AMBER)
    put(1, 6, z, IRON)
put(0, 2, 0, AMBER)
put(0, 3, 0, "brewing_stand")
put(1, 2, 0, "cauldron")
# Bar glassware & taps along the brass counter
put(-1, 2, -3, "brewing_stand")
put(2, 2, -3, "lantern")
put(0, 2, 3, "flower_pot")
put(2, 2, 3, "lantern")
# Hanging overhead brass bar canopy (y=6), anchored cleanly upward to the dome rim via chains
f(-2, 6, -3, 3, 6, -3, IRON)
f(-2, 6, 3, 3, 6, 3, IRON)
f(-2, 6, -2, -2, 6, 2, IRON)
f(0, 6, -2, 1, 6, 2, IRON)
for x in (-2, 3):
    for z in (-3, 3):
        put(x, 5, z, "lantern[hanging=true]")
# Barstools along north & south counter edges
for x in (-1, 1, 3):
    put(x, 1, -4, "acacia_slab[type=bottom]")
    put(x, 1, 4, "acacia_slab[type=bottom]")

# ------------------------------------------------------------------ 8. SHADED BOOTH ALCOVES (North z=-9..-6 & South z=6..9)
for s in (-1, 1):
    for bx in (-3, 3):
        for side in (-2, 2):
            f(bx + side, 1, s * 9, bx + side, 6, s * 9, MUD)
            f(bx + side, 1, s * 8, bx + side, 4, s * 8, SOOT)
            put(bx + side, 5, s * 8, f"mud_brick_stairs[facing={'north' if s < 0 else 'south'},half=top]")
            put(bx + side, 6, s * 8, MUD_WALL)
        # Wraparound cushioned seating
        for dx in (-1, 0, 1):
            put(bx + dx, 1, s * 9, f"mud_brick_stairs[facing={'north' if s < 0 else 'south'}]")
            put(bx + dx, 1, s * 7, "red_carpet")
        # Grounded dark oak booth table pedestal + candles sitting flush on top!
        put(bx, 1, s * 8, DARK_LOG)
        put(bx, 2, s * 8, "candle[candles=2,lit=true]")
        # Chain anchored all the way up to solid y=8 ceiling (zero floating blocks!)
        f(bx, 5, s * 8, bx, 7, s * 8, "chain")
        put(bx, 4, s * 8, "lantern[hanging=true]")
        # Warm wall sconce inside booth arch
        put(bx, 3, s * 10, AMBER)

# Decorative barrels, amphorae, and subtle corner storage near east entrance flanks (clear of z=0 walkway!)
put(7, 1, -4, "barrel[facing=up]")
put(7, 2, -4, "lantern")
put(7, 1, -5, "decorated_pot")
put(7, 1, 4, "barrel[facing=up]")
put(7, 1, 5, "barrel[facing=up]")
put(7, 2, 4, "decorated_pot")

# ------------------------------------------------------------------ 9. Scenery apron for preview renders only
with b.scenery():
    for i in range(-15, 16):
        for j in range(-15, 16):
            if b.get(i, 0, j) is None:
                put(i, 0, j, "sand")

nbt_out = Path("src/main/resources/data/pinnacleofpower/structures/mos_eisley_cantina.nbt")
nbt_out.parent.mkdir(parents=True, exist_ok=True)
b.save(nbt_out)
print(f"Saved {nbt_out} ({len(b.cells)} blocks, bounds={b.bounds()})")

show(
    b,
    quality="good",
    sun=(35, 42),
    ground=0,
    extra={
        "entry": eye(16, 4.5, 4, at=(7, 3.5, -1), fov=58),
        "bar": eye(7, 3.2, 1.5, at=(-2, 2.4, 0), fov=65),
        "bandstand": eye(0.5, 3.2, 4.0, at=(-7.5, 2.6, 0), fov=62),
        "booths": eye(-1, 3.2, 2.5, at=(3, 2.2, 8), fov=65),
    },
)
