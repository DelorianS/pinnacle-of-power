"""Geonosis: the Petranaki execution arena, cut into a rust-red massif. Run from the repository root:

    python tools/gen_geonosis.py preview [draft|good|final] [shot ...]   draw it with buildkit
    python tools/gen_geonosis.py bake                                     write the plan GeonosisColumn stamps into the world

x runs east, z south, y up. The sand floor's top block is y 0, which the world puts at GeonosisColumn.GROUND_Y.
The floor is an ellipse; everything round it is laid out on ellipses offset from it, so `d` (blocks out from the
floor's edge) and `s` (blocks along the floor's edge, measured on the ray through this column) are the two coordinates
every ring below is drawn in. Radial lines of equal `s` stay lined up from the podium to the arcade.

What people should remember: the sand floor in a bowl of stands, three execution pillars facing a stacked royal tower,
and a lip of rock leaning out over the northern stands with hive spires above it.
"""
import gzip, math, pathlib, struct, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from buildkit import Build, Mix, cloud, noise, orbit, render

ROOT = pathlib.Path(__file__).resolve().parents[1]
PLAN = ROOT/"src/main/resources/data/pinnacleofpower/geonosis_arena.plan.gz"
A, C = 34, 24              # floor semi-axes, east-west and north-south
REACH = 128                # plan covers |x|, |z| <= REACH
WALL = 7                   # top of the podium wall round the floor
LOWER = (3, 15)            # rows of the lower tier, d from..to
WALK = (15, 18)            # promenade between the tiers
UPPER = (18, 31)           # rows of the upper tier
BACK = (31, 34)            # arcade wall behind the upper tier
ARCADE_TOP = 45
NORTH, SOUTH = -math.pi/2, math.pi/2
TOWER = (0, -31)           # royal tower, in the northern stands
STAIRS_X = (9, 11)         # the two stair passages from the entrance tunnel up to the promenade, mirrored in x
PERIMETER = None           # length of the floor's edge, set below

# ------------------------------------------------------------------ palette
# Strata of the massif, one entry per block layer, bottom to top: thick rust bands with thin dark and pale ones between.
STRATA = (["terracotta"]*4+["orange_terracotta"]*3+["red_terracotta"]+["terracotta"]*2+["light_gray_terracotta"]+
          ["orange_terracotta"]*4+["brown_terracotta"]+["smooth_red_sandstone"]*2+["terracotta"]*3+["orange_terracotta"]*2+
          ["red_terracotta"]*2+["yellow_terracotta"]+["terracotta"]*3+["orange_terracotta"]*2)
# Desert varnish: dark streaks run down the cliffs from the ledges, each stratum darkens to its neighbour.
VARNISH = {"orange_terracotta": "terracotta", "terracotta": "brown_terracotta", "smooth_red_sandstone": "orange_terracotta",
           "white_terracotta": "light_gray_terracotta", "light_gray_terracotta": "terracotta", "red_terracotta": "brown_terracotta"}
SAND = Mix(sand=7, smooth_sandstone=2, sandstone=1, scale=6., jitter=.12, seed=11)
TRAMPLED = Mix(sand=4, smooth_sandstone=2, red_sand=2, scale=3., jitter=.25, seed=12)
CORE = "packed_mud"
SEAT, SEAT_BAND, RIB = "mud_brick_stairs", "spruce_stairs", "stripped_spruce_log[axis=y]"
TRIM = "smooth_red_sandstone"


def ang(a, b):
    """Signed difference of two angles, -pi..pi."""
    return (a-b+math.pi) % (2*math.pi)-math.pi


def ring_noise(th, scale, seed, radius=24.):
    """Smooth noise round the ring that meets itself again in the west."""
    return cloud(math.cos(th)*radius, 0, math.sin(th)*radius, scale, seed)


def smooth(t):
    t = max(0., min(1., t)); return t*t*(3-2*t)


# ------------------------------------------------------------------ ring coordinates

def offset(x, z):
    """Blocks out from the floor's edge along the family of ellipses with semi-axes A+d, C+d."""
    def f(d): return (x/(A+d))**2+(z/(C+d))**2-1
    lo, hi = -C+.01, 260.
    if f(lo) <= 0: return lo
    for _ in range(26):
        m = (lo+hi)/2
        if f(m) > 0: lo = m
        else: hi = m
    return (lo+hi)/2


def angle(x, z, d): return math.atan2(z/(C+d), x/(A+d))


_ARC = {}
def arc(th, d=0):
    """Blocks along ring d from its east end, going east, south, west, north (clockwise seen from above)."""
    k = max(0, int(round(d)))
    if k not in _ARC:
        a, c, n, t, run = A+k, C+k, 1440, [0.], 0.
        for i in range(n):
            u = (i+.5)/n*2*math.pi; run += math.hypot(a*math.sin(u), c*math.cos(u))*2*math.pi/n; t.append(run)
        _ARC[k] = t
    t = _ARC[k]; u = (th % (2*math.pi))/(2*math.pi)*1440; i = min(1439, int(u))
    return t[i]+(t[i+1]-t[i])*(u-i)


def point(th, d): return (A+d)*math.cos(th), (C+d)*math.sin(th)


def outward(x, z, d):
    """The cardinal direction that points away from the floor here."""
    nx, nz = x/(A+d)**2, z/(C+d)**2
    if abs(nx) > abs(nz): return "east" if nx > 0 else "west"
    return "south" if nz > 0 else "north"


PERIMETER = arc(2*math.pi-1e-9)
COLS = {}
for x in range(-REACH, REACH+1):
    for z in range(-REACH, REACH+1):
        d = offset(x, z)
        if d < 95: th = angle(x, z, d); COLS[x, z] = (d, th, arc(th))


def along(s, at):
    """Signed blocks along the floor's edge from `at` to `s`."""
    return (s-at+PERIMETER/2) % PERIMETER-PERIMETER/2


# Gates through the podium, by position along the floor's edge: east and west are the great beast gates under ribbed
# hoods, south is the entrance tunnel, north the royal tower. Small barred gates fill the bays between.
GATE_E, GATE_S, GATE_W, GATE_N = 0, PERIMETER/4, PERIMETER/2, 3*PERIMETER/4
SMALL_GATES = [PERIMETER*k/16 for k in range(16) if k % 4]


def gate_width(s, y):
    """Half width of the opening at height y in the podium here, or 0. Pointed arches throughout."""
    for at, w, tall in ((GATE_E, 3.5, 6), (GATE_W, 3.5, 6), (GATE_S, 3.5, 3)):
        if abs(along(s, at)) < w+2:
            return w-(y-tall) if y > tall else w if y >= 1 else 0
    for at in SMALL_GATES:
        if abs(along(s, at)) < 3: return 1.5 if 1 <= y <= 4 else 1. if y == 5 else 0
    return 0


# ------------------------------------------------------------------ the massif

def crest(th):
    """Height of the rim. It climbs over the north, where the rock leans out over the stands."""
    north = math.exp(-(ang(th, NORTH)/.85)**2)
    peaks = 14*smooth((ring_noise(th, 3.5, 22, 40)-.55)/.3)
    return 52+10*(ring_noise(th, 9, 3)-.5)+20*north+peaks


def outer_edge(th): return 76+14*ring_noise(th, 11, 4)


def profile(u):
    """Height of the outer slope, 1 at the crest, as cliffs and ledges: crest plateau, cliff, ledge, cliff, talus."""
    if u < .28: return 1-.12*u/.28
    if u < .40: return .88-.30*smooth((u-.28)/.12)
    if u < .62: return .58-.1*(u-.40)/.22
    if u < .72: return .48-.30*smooth((u-.62)/.1)
    return .18*(1-smooth((u-.72)/.28))


_TOP = {}
def massif(x, z):
    """Top of the rock in this column, or None where there is none, the scree at its foot included."""
    if (x, z) in _TOP: return _TOP[x, z]
    d, th, _ = COLS.get((x, z), (999, 0, 0)); top = None
    if d >= BACK[1]-.5:
        hc, out = crest(th), outer_edge(th)
        rough = 6*(cloud(x, 0, z, 14, 8)-.5)+1.2*(cloud(x, 0, z, 3, 9)-.5)
        # Gullies notch the outer face; their floors run further in than the buttresses between them.
        g = 1-abs(2*ring_noise(th, 2.2, 21, 60)-1)
        gully = 9*smooth((g-.62)/.38)
        if d < 44:
            top = ARCADE_TOP+3+(hc-ARCADE_TOP-3)*smooth((d-BACK[1]+.5)/9)+rough*.7
        elif d+gully < out:
            u = (d+gully-44)/(out-44)+.05*(cloud(x, 0, z, 5, 10)-.5)
            top = hc*profile(u)+rough
        else:
            fade = 1-(d+gully-out)/10
            if fade > 0 and cloud(x, 0, z, 4, 13) > .64-.24*fade: top = 1+int(3*fade*cloud(x, 0, z, 2, 14))
        top = None if top is None or top < .5 or cleft(x, z) else int(round(top))
    _TOP[x, z] = top
    return top


CLEFT = C+48


def cleft(x, z):
    """The processional gorge into the south side, narrow at the portal and opening towards the plain."""
    if z < CLEFT: return False
    return abs(x) < 4.5+.42*(z-CLEFT)+2.4*(cloud(x, 0, z, 6, 24)-.5)*2*min(1, (z-CLEFT)/8)


def canopy(x, z):
    """The lip of rock leaning out over the northern stands: (bottom, top) or None."""
    d, th, _ = COLS.get((x, z), (999, 0, 0)); a = abs(ang(th, NORTH))
    if a > 1.05 or d > 50: return None
    edge = 9+15*(a/1.05)**2+6*(cloud(x, 0, z, 6, 15)-.5)*2
    if d < edge: return None
    reach = (d-edge)/max(1, 40-edge)                       # 0 at the lip, 1 where it is part of the massif
    bottom = 58+4*cloud(x, 0, z, 9, 16)+3*(cloud(x, 0, z, 3, 18)-.5)+3*(1-smooth(reach))-16*smooth((d-37)/9)
    top = bottom+3+10*smooth(reach*1.3)+2.5*cloud(x, 0, z, 5, 17)
    return int(round(bottom)), int(round(top))


def stratum(x, y, z):
    """Strata dip gently to the north-east and wander a little; varnish streaks darken some columns top to bottom."""
    warp = 4*cloud(x, 0, z, 46, 5)+1.6*cloud(x, 0, z, 9, 6)-.06*x+.04*z
    s = STRATA[int(round(y+warp)) % len(STRATA)]
    if cloud(x, y*.025, z, 1.4, 7) > .74 and cloud(x, y, z, 6, 19) > .45: s = VARNISH.get(s, s)
    return s


# ------------------------------------------------------------------ the build

b = Build("petranaki_arena")
cells = b.cells


def put(x, y, z, what):
    if callable(what): what = what(x, y, z)
    if what: cells[x, y, z] = what


def carve(x, y, z): cells[x, y, z] = "air"


def free(x, y, z): return cells.get((x, y, z)) in (None, "air")


def stand_height(d):
    """The top block of the stands at ring d: the floor, the podium, the tiers, the arcade."""
    k = math.floor(d)
    if d < 0: return 0
    if k < LOWER[0]: return WALL
    if k < LOWER[1]: return 8+(k-LOWER[0])
    if k < WALK[1]: return 8+(LOWER[1]-1-LOWER[0])
    if k < UPPER[1]: return 22+(k-UPPER[0])
    return ARCADE_TOP


def floor():
    for (x, z), (d, th, s) in COLS.items():
        if d >= 0: continue
        worn = d > -2.5 or d > -4.5 and noise(x, 0, z, 3) < .5 or math.hypot(x, z+2) < 15 and cloud(x, 0, z, 4, 31) > .55
        put(x, 0, z, TRAMPLED if worn else SAND)
        for y in range(-4, 0): put(x, y, z, "sandstone" if y > -3 else "smooth_sandstone")


def podium():
    """The wall round the floor: dark plinth, rust body, an orange band and a cornice, pilasters standing proud every eight
    blocks, barred gates, and a walk behind a low rail on top."""
    for (x, z), (d, th, s) in COLS.items():
        if not -1 <= d < LOWER[0]: continue
        k, out = math.floor(d), outward(x, z, d)
        near_gate = any(gate_width(s, y) for y in (1, 3))
        if k == -1:
            if s % 8 < 1.6 and not near_gate:
                for y in range(1, WALL): put(x, y, z, "brown_terracotta" if y == 1 else TRIM)
                put(x, WALL, z, f"red_sandstone_stairs[facing={out},half=top]")
            continue
        for y in range(-4, WALL+1):
            if y < 1: put(x, y, z, "smooth_sandstone")
            elif k == 0: put(x, y, z, "brown_terracotta" if y == 1 else "orange_terracotta" if y == WALL-1 else "terracotta")
            else: put(x, y, z, CORE)
        if k == 0:
            put(x, WALL, z, TRIM)
            put(x, WALL+1, z, "red_sandstone_wall" if s % 8 < 1.6 else f"{TRIM}_slab")
        else: put(x, WALL, z, "cut_red_sandstone" if k == 1 else TRIM)


def gates():
    for (x, z), (d, th, s) in COLS.items():
        if not -1 <= d < 4: continue
        k = math.floor(d)
        for y in range(1, 12):
            w = gate_width(s, y)
            if w <= 0: continue
            u = abs(along(s, min((GATE_E, GATE_W, GATE_S, *SMALL_GATES), key=lambda g: abs(along(s, g)))))
            great = w > 2
            if u < w:
                if great or k <= 0: carve(x, y, z)
                elif k == 1: put(x, y, z, "iron_bars")
                elif k == 2: carve(x, y, z)
                else: put(x, y, z, "brown_terracotta" if y > 1 else "mud_bricks")
            elif u < w+1 and k == 0 and y <= WALL: put(x, y, z, TRIM if y > 1 else "brown_terracotta")
        # The great gates run through the stands under a barrel vault, then stop at a pair of doors in the dark.
        if any(abs(along(s, g)) < 3.6 for g in (GATE_E, GATE_W)) and 0 <= d < 9:
            for y in range(1, 7): carve(x, y, z)
            if d >= 8:
                for y in range(1, 7): put(x, y, z, "dark_oak_planks" if y < 6 else "brown_terracotta")


def hoods():
    """Over the east and west gates, a hood of arched ribs: each rib a block further out and a little lower and narrower
    than the one behind, so together they lean out over the sand like a visor. Ribs alternate dark and rust."""
    for side in (1, -1):
        cx = side*A
        for i in range(7):
            x = cx-side*(i-1)
            hw, top = 6.2-.35*i, 11.5-1.15*i
            for z in range(-8, 9):
                for y in range(1, 14):
                    e = (z/hw)**2+((y-.5)/top)**2
                    if .76 <= e <= 1.0 and (y > 4 or abs(z) > 3.6):
                        put(x, y, z, "orange_terracotta" if i % 2 == 0 else "terracotta" if e > .86 else "brown_terracotta")
                    elif e < .7 and i > 1 and y <= WALL+3 and not free(x, y, z) and abs(z) < 3.6: carve(x, y, z)
            if i == 6:     # the lowest rib ends in a dark lip of upside-down stairs
                for z in range(-3, 4):
                    yl = int(top*math.sqrt(max(0, 1-(z/hw)**2)))
                    put(x-side, yl, z, f"mud_brick_stairs[facing={'east' if side > 0 else 'west'},half=top]")


def tiers():
    for (x, z), (d, th, s) in COLS.items():
        if not LOWER[0] <= d < BACK[1]: continue
        k, y = math.floor(d), stand_height(d)
        out = outward(x, z, d)
        for j in range(-4, y): put(x, j, z, CORE)
        if WALK[0] <= k < WALK[1]:
            put(x, y, z, TRIM if k != WALK[0]+1 or s % 6 > 1.2 else "cut_red_sandstone")
            continue
        aisle, rib = s % 46 < 2.2, s % 4.6 < 1
        if aisle: put(x, y-(1 if k >= UPPER[0] else 0), z, f"{TRIM}_stairs[facing={out}]")
        elif rib: put(x, y, z, RIB)
        else: put(x, y, z, f"{SEAT_BAND if k % 4 == 2 else SEAT}[facing={out}]")
        if aisle and k >= UPPER[0]: carve(x, y, z)
        if k == UPPER[0] and not aisle:          # the upper tier stands on a wall two blocks over the promenade
            for j in range(y-2, y): put(x, j, z, "terracotta" if j == y-1 else "brown_terracotta")
    # The aisle climbs from the promenade with one more step.
    for (x, z), (d, th, s) in COLS.items():
        if math.floor(d) == WALK[1]-1 and s % 46 < 2.2: put(x, stand_height(d)+1, z, f"{TRIM}_stairs[facing={outward(x, z, d)}]")


def arcade():
    """Back wall of the stands: pointed arches into a dark ambulatory, pilasters between them and a cornice."""
    for (x, z), (d, th, s) in COLS.items():
        if not BACK[0]-1 <= d < BACK[1]: continue
        k, out, inn = math.floor(d), outward(x, z, d), {"east": "west", "west": "east", "north": "south", "south": "north"}[outward(x, z, d)]
        bay = s % 9.2; mid = abs(bay-4.6)
        if k == BACK[0]-1:   # pilasters stand on the top row of seats
            if bay < 1.2:
                for y in range(stand_height(d)+1, ARCADE_TOP): put(x, y, z, "red_sandstone_wall" if y < ARCADE_TOP-1 else TRIM)
            continue
        for y in range(-4, ARCADE_TOP+1):
            face = k == BACK[0]
            put(x, y, z, CORE if not face else "brown_terracotta" if y < 36 else "terracotta" if y < ARCADE_TOP-2 else "orange_terracotta")
        if k == BACK[0]:
            put(x, ARCADE_TOP+1, z, f"red_sandstone_stairs[facing={out},half=top]")
            put(x, ARCADE_TOP-2, z, f"{TRIM}_stairs[facing={out},half=top]")
        # Arch: 3 wide to y 40, then pointed, two deep, with an ochre lamp at the back of every second bay.
        for y in range(35, 43):
            w = 1.6 if y <= 40 else 1.6-(y-40)*.7
            if mid < w and k < BACK[1]-1: carve(x, y, z)
        if k == BACK[1]-1 and mid < 1 and int(s/9.2) % 2 == 0: put(x, 38, z, "ochre_froglight")


def tunnel():
    """The way in from the south: a ribbed pointed vault from the plain to the sand, lamps every six blocks."""
    for z in range(C-1, REACH+1):
        d = COLS.get((0, z), (999,))[0]
        if massif(0, z) is None and d > 50: end = z; break
    else: end = REACH
    for z in range(C-2, end+1):
        rib = z % 4 == 0
        tall = 3 if COLS[0, z][0] < BACK[1] else 5    # low under the stands, lofty once inside the rock
        for x in range(-6, 7):
            for y in range(0, 11):
                w = 3.5 if y <= tall else 3.5-(y-tall)
                u = abs(x)
                if y == 0 and u < 3.5: put(x, 0, z, "cut_red_sandstone" if u < 1 else "smooth_red_sandstone")
                elif 0 < y and u < w: carve(x, y, z)
                elif 0 < y and u < w+1 and z > C+2:
                    put(x, y, z, "brown_terracotta" if rib else "mud_bricks" if (y+z) % 5 else "packed_mud")
        if z % 6 == 0 and z > C+2: put(0, tall+3, z, "lantern[hanging=true]")
        if rib and z > C+2:
            for x in (-3, 3): put(x, 1, z, "brown_terracotta"); put(x, 2, z, f"mud_brick_stairs[facing={'east' if x < 0 else 'west'},half=top]")
    # Portal at the head of the gorge: three pointed frames, each a block further out and a size larger, so the way in
    # flares like a throat. A slab hood caps the outermost.
    for i in range(4):
        z, grow = end+1+i, i*1.2
        for x in range(-12, 13):
            for y in range(1, 17):
                w = 3.5+grow if y <= 5+grow else 3.5+grow-(y-5-grow)*.9
                if w <= abs(x) < w+1.6 and w > -1:
                    put(x, y, z, "brown_terracotta" if i == 0 else TRIM if i % 2 else "orange_terracotta")
                elif abs(x) < w and i > 0: carve(x, y, z)
        top = int(5+grow+(3.5+grow)/.9)
        for x in range(-1, 2): put(x, top+1, z, f"{TRIM}_slab" if i < 3 else "red_sandstone_wall")
    for x in (-8, 8):
        for y in range(1, 13): put(x, y, end+4, "brown_terracotta" if y in (1, 6, 12) else TRIM)
        put(x, 13, end+4, "ochre_froglight"); put(x, 14, end+4, f"{TRIM}_slab")
    # A paved way runs out down the gorge between lamp posts.
    for z in range(end+1, REACH+1):
        for x in range(-3, 4):
            put(x, 0, z, "smooth_red_sandstone" if abs(x) < 2 else "cut_red_sandstone" if abs(x) == 2 else "mud_bricks")
        if z % 9 == 0 and z > end+6:
            for x in (-5, 5):
                put(x, 1, z, "mud_brick_wall"); put(x, 2, z, "mud_brick_wall"); put(x, 3, z, "lantern")
    return end


def stair_passages(end):
    """Side corridors off the tunnel lead to two stairways that climb under the stands to the promenade."""
    zc = min(end-6, 66)
    for side in (1, -1):
        for x in range(3*side, (STAIRS_X[1]+1)*side, side):
            for z in range(zc, zc+3):
                for y in range(1, 5): carve(x, y, z)
                put(x, 0, z, "smooth_red_sandstone")
        put(7*side, 4, zc+1, "lantern[hanging=true]")
        top = 19
        for i in range(0, 60):
            z = zc-1-i; y = 1+i
            for x in range(STAIRS_X[0]*side, (STAIRS_X[1]+1)*side, side):
                if y <= top:
                    put(x, y, z, "smooth_red_sandstone_stairs[facing=north]")
                    for j in range(y+1, y+5): carve(x, j, z)
                else:
                    put(x, top, z, TRIM)
                    for j in range(top+1, top+5): carve(x, j, z)
            if y % 5 == 0 and y <= top: put(10*side, y+4, z, "lantern[hanging=true]")
            if COLS[STAIRS_X[0]*side, z][0] < WALK[1]-.2: break


def tower():
    """The royal tower: stacked drums and flared rims, an open loggia at the height of the promenade for the royal box,
    a ribbed needle on top. Fluted in two tones, one rib every 30 degrees."""
    cx, cz = TOWER
    plan = [  # (y from, y to, radius, kind)
        (-4, 0, 8.2, "base"), (1, 7, 7.6, "drum"), (8, 8, 8.8, "rim"), (9, 18, 6.6, "drum"), (19, 19, 10.2, "floor"),
        (20, 25, 2.2, "core"), (26, 26, 10.4, "rim"), (27, 27, 9.4, "rim"), (28, 33, 5.6, "drum"), (34, 34, 7.2, "rim"),
        (35, 40, 4.6, "drum"), (41, 41, 5.8, "rim"), (42, 47, 3.6, "drum"), (48, 48, 4.4, "rim"), (49, 52, 2.6, "drum"),
    ]
    for y0, y1, r, kind in plan:
        for x in range(cx-11, cx+12):
            for z in range(cz-11, cz+12):
                q = math.hypot(x-cx, z-cz)
                if q > r: continue
                flute = math.degrees(math.atan2(z-cz, x-cx)) % 30 < 10
                for y in range(y0, y1+1):
                    if kind == "base": put(x, y, z, "brown_terracotta")
                    elif kind in ("rim", "floor"):
                        edge = q > r-1
                        put(x, y, z, f"{TRIM}_slab[type=top]" if edge and kind == "rim" else TRIM if kind == "rim" or edge else "cut_red_sandstone")
                    elif kind == "core": put(x, y, z, "brown_terracotta" if y in (20, 25) else "orange_terracotta" if flute else "terracotta")
                    else:
                        skin = q > r-1.2
                        put(x, y, z, ("brown_terracotta" if y == y0 else "orange_terracotta" if flute else "terracotta") if skin else CORE)
        # Upside-down stairs under every rim, facing out, as brackets.
        if kind in ("rim", "floor"):
            for x in range(cx-12, cx+13):
                for z in range(cz-12, cz+13):
                    q = math.hypot(x-cx, z-cz)
                    if r-1.6 < q <= r-.6 and free(x, y0-1, z):
                        f = outward_from(x-cx, z-cz); put(x, y0-1, z, f"red_sandstone_stairs[facing={opp(f)},half=top]")
    # Loggia: open hall on the royal box floor between columns, parapet facing the arena, lamps from the canopy.
    for x in range(cx-11, cx+12):
        for z in range(cz-11, cz+12):
            q = math.hypot(x-cx, z-cz)
            for y in range(20, 26):
                if 2.2 < q <= 10.2 and not (q > 9 and (math.degrees(math.atan2(z-cz, x-cx))+22.5) % 45 < 9): carve(x, y, z)
            if 9.2 < q <= 10.2 and z > cz-6: put(x, 20, z, "red_sandstone_wall")
            if 9 < q <= 10.2 and (math.degrees(math.atan2(z-cz, x-cx))+22.5) % 45 < 9:
                for y in range(20, 26): put(x, y, z, "brown_terracotta" if y in (20, 25) else TRIM)
            if abs(q-6.5) < .5 and math.degrees(math.atan2(z-cz, x-cx)) % 60 < 8: put(x, 25, z, "chain[axis=y]"); put(x, 24, z, "lantern[hanging=true]")
    # Thrones look south over the floor, on a dais.
    for x in (cx-2, cx, cx+2): put(x, 20, cz+4, f"{TRIM}_stairs[facing=north]"); put(x, 20, cz+5, "orange_carpet")
    for x in (cx-1, cx+1): put(x, 20, cz+4, "red_sandstone_wall"); put(x, 21, cz+4, "lantern")
    # Doorway from the floor under the box, and windows round the drums.
    for x in range(cx-1, cx+2):
        for y in range(1, 5): carve(x, y, cz+7); carve(x, y, cz+6); put(x, y, cz+5, "iron_bars")
        put(x, 5, cz+7, "red_sandstone_stairs[facing=north,half=top]" if x == cx else TRIM)
    for y0, y1, r in ((11, 15, 6.6), (30, 32, 5.6), (36, 39, 4.6), (43, 46, 3.6)):
        for a in range(0, 360, 45 if r > 4 else 90):
            wx, wz = cx+round((r-.6)*math.cos(math.radians(a+15))), cz+round((r-.6)*math.sin(math.radians(a+15)))
            for y in range(y0, y1+1): put(wx, y, wz, "brown_terracotta" if y in (y0, y1) else "orange_stained_glass")
    spire(cx, 53, cz, 16, 2.4, seed=7, bulbs=4, tip="lightning_rod")


def outward_from(dx, dz):
    if abs(dx) > abs(dz): return "east" if dx > 0 else "west"
    return "south" if dz > 0 else "north"


def opp(f): return {"east": "west", "west": "east", "north": "south", "south": "north"}[f]


def spire(cx, base, cz, height, r0, seed=1, bulbs=5, tip="pointed", hollow=False):
    """A Geonosian hive spire: stacked swellings tapering to a needle. Dark rings at the waists, a few nest holes."""
    phase = noise(seed, 1, 2)
    for i in range(height):
        t = i/height; y = base+i
        swell = math.sin(math.pi*((t*bulbs+phase) % 1))**2
        r = r0*(1-t)**.8*(.78+.36*swell)+.15
        lean = (math.sin(seed)*t*t*2.2, math.cos(seed)*t*t*2.2)
        waist = swell < .2
        for x in range(int(cx-r-3), int(cx+r+4)):
            for z in range(int(cz-r-3), int(cz+r+4)):
                q = math.hypot(x-cx-lean[0], z-cz-lean[1])
                if q > r: continue
                if hollow and q < r-1.5: continue
                if q > r-1 and noise(x, y, z, seed) < .035 and r > 2.2 and 3 < i < height-6: carve(x, y, z); continue
                put(x, y, z, "brown_terracotta" if waist else "terracotta" if noise(x, y//3, z, seed+1) < .3 else
                    "orange_terracotta" if (t*bulbs+phase) % 1 < .6 else "red_terracotta")
    tx, tz = round(cx+math.sin(seed)*2.2), round(cz+math.cos(seed)*2.2)
    top = base+height
    if tip == "pointed":
        put(tx, top, tz, "pointed_dripstone[thickness=frustum,vertical_direction=up]")
        put(tx, top+1, tz, "pointed_dripstone[thickness=tip,vertical_direction=up]")
    else:
        put(tx, top, tz, "red_sandstone_wall"); put(tx, top+1, tz, tip)


def pillars():
    """Three execution pillars facing the royal box: dark plinth, a slender fluted shaft with two collars, a swollen head
    pierced through, and a point."""
    for px in (-9, 0, 9):
        pz = -1
        for y in range(1, 22):
            for dx in (-2, -1, 0, 1, 2):
                for dz in (-2, -1, 0, 1, 2):
                    x, z, q = px+dx, pz+dz, math.hypot(dx, dz)
                    plinth, collar, head = y <= 2, y in (7, 12), 15 <= y <= 18
                    if plinth and q <= 1.5: put(x, y, z, "brown_terracotta")
                    elif plinth and q <= 2 and y == 1: put(x, y, z, f"mud_brick_stairs[facing={outward_from(-dx, -dz)}]")
                    elif (collar or head) and q <= 1.5:
                        if head and y in (16, 17) and dx == 0: carve(x, y, z)
                        else: put(x, y, z, "brown_terracotta" if collar or y == 18 else "orange_terracotta")
                    elif q == 0: put(x, y, z, TRIM if y < 19 else "orange_terracotta")
                    elif q == 1 and y < 15: put(x, y, z, "orange_terracotta" if (y+dx+dz) % 4 else TRIM)
                    elif q < 1.5 and y < 15: put(x, y, z, "red_sandstone_wall")
                    elif q == 1 and y == 19: put(x, y, z, f"{TRIM}_stairs[facing={outward_from(-dx, -dz)}]")
        put(px, 20, pz, "red_sandstone_wall"); put(px, 21, pz, "lightning_rod")
        for y in (3,): put(px, y, pz+2, f"{TRIM}_stairs[facing=north]")
        put(px-2, 9, pz, "chain[axis=x]"); put(px+2, 9, pz, "chain[axis=x]")


def bollards():
    """Domed posts round the floor, two by two, with a lamp under the dome."""
    for th in (.45, 1.0, 2.15, 2.7, -.45, -1.0, -2.15, -2.7):
        bx, bz = point(th, -5)
        bx, bz = int(round(bx)), int(round(bz))
        for x in (bx, bx+1):
            for z in (bz, bz+1):
                put(x, 1, z, "brown_terracotta"); put(x, 2, z, TRIM); put(x, 3, z, "orange_terracotta")
                fx = "east" if x == bx else "west"; fz = "south" if z == bz else "north"
                put(x, 4, z, f"{TRIM}_stairs[facing={fx if (x+z) % 2 else fz}]")


def pylons():
    """Slender lamp pylons along the promenade, each with a glowing lantern head."""
    for k in range(18):
        s = PERIMETER*(k+.5)/18
        th = next(t for t in (i*math.pi/720 for i in range(1440)) if arc(t) >= s)
        if abs(ang(th, NORTH)) < .45 or abs(ang(th, SOUTH)) < .5: continue
        px, pz = (int(round(v)) for v in point(th, 16.5))
        y0 = stand_height(16.5)+1
        for x in range(px-1, px+2):
            for z in range(pz-1, pz+2):
                put(x, y0, z, "brown_terracotta" if (x, z) != (px, pz) else TRIM)
        for y in range(y0+1, y0+14):
            put(px, y, pz, TRIM if y % 4 else "brown_terracotta")
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if y < y0+3: put(px+dx, y, pz+dz, f"{TRIM}_stairs[facing={outward_from(-dx, -dz)}]" if y == y0+2 else "brown_terracotta")
        h = y0+14
        for x in range(px-1, px+2):
            for z in range(pz-1, pz+2):
                corner = x != px and z != pz
                put(x, h, z, "brown_terracotta"); put(x, h+3, z, f"{TRIM}_slab" if corner else TRIM)
                for y in (h+1, h+2):
                    if corner: put(x, y, z, "orange_terracotta")
                    elif (x, z) == (px, pz): put(x, y, z, "ochre_froglight")
                    else: carve(x, y, z)
        put(px, h+4, pz, "red_sandstone_wall"); put(px, h+5, pz, "end_rod[facing=up]")


def rock():
    """Massif cells. Every one goes in the plan; `visible` thins them to the skin for the picture."""
    for (x, z) in COLS:
        top = massif(x, z)
        if top is not None:
            for y in range(-4, top+1):
                if (x, y, z) not in cells: put(x, y, z, "red_sand" if y == top and flat(x, z) and cloud(x, 0, z, 5, 23) > .4 else stratum(x, y, z))
        cap = canopy(x, z)
        if cap:
            for y in range(cap[0], cap[1]+1):
                if (x, y, z) not in cells: put(x, y, z, "red_sand" if y == cap[1] and noise(x, 0, z, 2) < .4 else stratum(x, y, z))
            # Rock teeth hang from the underside.
            n = noise(x, 1, z, 40)
            if n < .09 and free(x, cap[0]-1, z):
                drops = ["pointed_dripstone[thickness=tip,vertical_direction=down]"]
                if n < .05: drops.insert(0, "pointed_dripstone[thickness=frustum,vertical_direction=down]")
                if n < .02: drops.insert(0, "pointed_dripstone[thickness=base,vertical_direction=down]")
                for i, s in enumerate(drops): put(x, cap[0]-1-i, z, s)


def flat(x, z):
    t = massif(x, z)
    return all(massif(x+i, z+j) is not None and abs(massif(x+i, z+j)-t) <= 1 for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def spires():
    """Hive spires on the crest: a tall cluster over the north, single ones round the rest of the rim."""
    for th, dd, h, r, bulbs in ((-1.95, 52, 50, 6.5, 5), (-1.35, 50, 72, 8, 7), (-1.05, 56, 36, 5, 4), (-.55, 50, 30, 5, 4),
                                (.45, 52, 34, 5.5, 4), (2.75, 50, 40, 6, 5), (2.35, 56, 26, 4.5, 3), (-2.6, 50, 32, 5, 4)):
        x, z = (int(round(v)) for v in point(th, dd))
        base = (massif(x, z) or 30)-3
        spire(x, base, z, h, r, seed=int(th*100), bulbs=bulbs, hollow=r > 6)


def needles():
    """Detached hoodoos and needles standing in the scree round the foot of the massif."""
    for i in range(26):
        th = i*2*math.pi/26+.2*noise(i, 0, 0, 50)
        if abs(ang(th, SOUTH)) < .3: continue
        dd = outer_edge(th)+2+14*noise(i, 1, 0, 51)
        x, z = (int(round(v)) for v in point(th, dd))
        if max(abs(x), abs(z)) > REACH-6: continue
        spire(x, (massif(x, z) or 0)-1, z, 10+int(20*noise(i, 2, 0, 52)), 1.6+2*noise(i, 3, 0, 53), seed=i+300, bulbs=2+i % 3)


def assemble():
    floor(); podium(); tiers(); arcade(); gates(); hoods()
    end = tunnel(); stair_passages(end)
    tower(); rock(); spires(); needles(); pillars(); bollards(); pylons()
    print("tunnel ends at z", end)
    return b


# ------------------------------------------------------------------ output

OPEN = ("_wall", "_slab", "_stairs", "fence", "bars", "dripstone", "rod", "chain", "lantern", "glass", "carpet")


def visible(full):
    """Drop cells buried on all six sides, so the renderer only reads the skin."""
    solid = {p for p, s in full.items() if s != "air" and not any(k in s for k in OPEN)}
    keep = {}
    for p, s in full.items():
        x, y, z = p
        if p in solid and all(q in solid for q in ((x+1, y, z), (x-1, y, z), (x, y+1, z), (x, y-1, z), (x, y, z+1), (x, y, z-1))): continue
        keep[p] = s
    return keep


SHOTS = {
    "overview": dict(pos=[170, 160, 270], yaw=148, pitch=27, fov=50, fog=1200),
    "north rim": dict(pos=[-40, 70, 150], yaw=195, pitch=-12, fov=70, fog=700),
    "floor": dict(pos=[8, 2.6, 18], yaw=170, pitch=8, fov=88, fog=600),
    "gate": dict(pos=[10, 3.6, 3], yaw=-100, pitch=4, fov=75, fog=600),
    "stands": dict(pos=[28, 24.6, 30], yaw=140, pitch=-4, fov=85, fog=600),
    "royal box": dict(pos=[0.5, 21.6, -26], yaw=0, pitch=12, fov=90, fog=600),
    "floor plain": dict(pos=[8, 2.6, 18], yaw=170, pitch=8, fov=88, light="vanilla"),
    "approach": dict(pos=[6, 9, 150], yaw=175, pitch=4, fov=70, fog=900),
    "stands plain": dict(pos=[28, 24.6, 30], yaw=140, pitch=-4, fov=85, light="vanilla"),
    "tunnel": dict(pos=[0, 2.6, 70], yaw=180, pitch=2, fov=80, fog=600),
    "stairway": dict(pos=[10.5, 8.6, 60.5], yaw=180, pitch=-14, fov=85, fog=600),
}


def preview(quality="draft", only=()):
    assemble()
    view = Build("petranaki_arena"); view.cells = {p: s for p, s in visible(cells).items() if s != "air"}
    folder = ROOT/"build/buildkit/petranaki_arena"
    path, lo = view.save(folder/"petranaki_arena.nbt")
    print(len(cells), "cells,", len(view.cells), "drawn")
    shots = {k: v for k, v in SHOTS.items() if not only or k.split()[0] in only}
    render(path, shots, folder, lo, quality=quality, sun=(205, 46), ground=-1, biome=("B58A5A", "9C7B4F"))


def bake():
    assemble(); solved = b.solve()
    columns = {}
    for (x, y, z), s in solved.items():
        if s == "air" and y > 0: continue
        columns.setdefault((x, z), {})[y] = s
    states = sorted({s for col in columns.values() for s in col.values()})
    index = {s: i for i, s in enumerate(states)}
    with PLAN.open("wb") as out, gzip.GzipFile(fileobj=out, mode="wb", mtime=0) as stream:
        def w(fmt, *v): stream.write(struct.pack(">"+fmt, *v))
        w("H", len(states))
        for s in states:
            name = s if ":" in s else "minecraft:"+s
            w("H", len(name)); stream.write(name.encode("ascii"))
        w("i", len(columns))
        for (x, z), col in sorted(columns.items()):
            runs = []
            for y in sorted(col):
                if runs and runs[-1][0]+runs[-1][1] == y and runs[-1][2] == col[y]: runs[-1][1] += 1
                else: runs.append([y, 1, col[y]])
            w("hhH", x, z, len(runs))
            for y, n, s in runs: w("hHH", y, n, index[s])
    print(len(solved), "cells,", len(columns), "columns,", len(states), "states ->", PLAN)


def globe():
    """The planet as the galaxy chart and the orbital sky show it: rust bands, dark mesas, pale crater rims."""
    import json
    from PIL import Image
    assets = ROOT/"src/main/resources/assets/pinnacleofpower"
    def mix(a, b, t): t = min(1, max(0, t)); return tuple(u+t*(v-u) for u, v in zip(a, b))
    def ground(x, y, z):
        lat = y+.06*math.sin(9*x+2*z)+.025*math.sin(23*x-7*y)
        band = math.sin(lat*11+1.3*math.sin(5*x))*.5+.5
        c = mix((150, 70, 34), (214, 132, 68), band)
        mesa = cloud(x*60+90, y*60, z*60, 9, 4)
        c = mix(c, (92, 46, 30), smooth((mesa-.62)/.12))
        for cx, cy, r in ((-.32, .18, .16), (.41, -.28, .11), (.12, .52, .08), (-.05, -.55, .13), (.55, .3, .07)):
            q = math.hypot(x-cx, y-cy)/r
            if q < 1.25: c = mix(c, (236, 176, 112) if q > .85 else (120, 58, 32), .55*(1-abs(q-1)*2.2) if q > .85 else .35)
        haze = cloud(x*40, y*40, z*40, 5, 9)
        return mix(c, (232, 168, 104), .25*haze)
    n = 192; img = Image.new("RGBA", (n, n))
    for j in range(n):
        for i in range(n):
            x, y = (2*i+1-n)/(n-2), (2*j+1-n)/(n-2)
            if x*x+y*y >= 1: continue
            z = math.sqrt(1-x*x-y*y)
            sun = min(1, max(0, -.59*x-.43*y+.52*z+.19))
            c = mix((30, 12, 8), ground(x, y, z), .1+.9*sun)
            c = mix(c, (255, 170, 96), (1-z)**6)
            img.putpixel((i, j), tuple(min(255, round(v/6)*6) for v in c)+(255,))
    img.save(assets/"textures/environment/geonosis.png")
    folder = assets/"planet_renderers"
    sky = json.loads((folder/"naboo_orbit.json").read_text().replace("naboo", "geonosis"))
    sky["sky_renderables"][1]["back_light_color"] = int.from_bytes(bytes((255, 255, 150, 80)), "big", signed=True)
    (folder/"geonosis_orbit.json").write_text(json.dumps(sky, indent=2)+"\n")
    print("globe and orbital sky written")


if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] == "bake": bake()
    elif len(sys.argv) > 1 and sys.argv[1] == "globe": globe()
    else: preview(sys.argv[2] if len(sys.argv) > 2 else "draft", sys.argv[3:])
