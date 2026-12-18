"""Place blocks by name. Stairs corners, fences, panes and walls connect themselves when the build is saved."""
import contextlib, math, pathlib
from . import blocks as B, nbt

DIRS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
RING = ["north", "east", "south", "west"]
def opposite(d): return {"up": "down", "down": "up"}.get(d) or RING[(RING.index(d)+2) % 4]
def cw(d): return RING[(RING.index(d)+1) % 4]
def ccw(d): return RING[(RING.index(d)-1) % 4]


def parse(s):
    """'cherry_stairs[facing=north,half=top]' -> ('cherry_stairs', {...})"""
    if "[" not in s: return B.short(s), {}
    n, p = s[:-1].split("[")
    return B.short(n), dict(kv.split("=") for kv in p.split(",") if kv)


def text(n, p): return n+("["+",".join(f"{k}={v}" for k, v in sorted(p.items()))+"]" if p else "")


def spin(s, n):
    """Turn a state n quarter turns clockwise seen from above."""
    if not n % 4 or "[" not in s: return s
    name, p = parse(s); q = dict(p)
    if p.get("facing") in RING: q["facing"] = RING[(RING.index(p["facing"])+n) % 4]
    if n % 2 and p.get("axis") in ("x", "z"): q["axis"] = "z" if p["axis"] == "x" else "x"
    if "rotation" in p: q["rotation"] = str((int(p["rotation"])+4*n) % 16)
    for d in RING:
        if d in p: q.pop(d, None)
    for d in RING:
        if d in p: q[RING[(RING.index(d)+n) % 4]] = p[d]
    return text(name, q)


# ---------------------------------------------------------------- paint: what block goes at x, y, z

def noise(x, y, z, seed=0):
    seed = int(seed)
    h = (int(x)*374761393 + int(y)*668265263 + int(z)*1103515245 + seed*974711) & 0xffffffff
    h = ((h ^ h >> 13)*1274126177) & 0xffffffff
    return ((h ^ h >> 16) & 0xffff)/65535


def cloud(x, y, z, scale, seed=0):
    x, y, z = x/scale, y/scale, z/scale
    a, b, c = math.floor(x), math.floor(y), math.floor(z); t = 0
    for i in (0, 1):
        for j in (0, 1):
            for k in (0, 1):
                w = 1
                for f, o in ((x-a, i), (y-b, j), (z-c, k)): f = f*f*(3-2*f); w *= f if o else 1-f
                t += w*noise(a+i, b+j, c+k, seed)
    return t


class Mix:
    """Patches of related blocks. Mix(stone_bricks=6, cracked_stone_bricks=1, andesite=2). List them in colour order.
    scale is the patch size in blocks; jitter breaks patch edges up. Random speckle looks like static, patches look like wear."""
    def __init__(self, weights=None, scale=3., jitter=.25, seed=0, **more):
        self.w = {**(weights or {}), **more}; self.scale, self.jitter, self.seed = scale, jitter, seed
        self.total = sum(self.w.values())
    def __call__(self, x, y, z):
        v = cloud(x, y, z, self.scale, self.seed); v = min(1, max(0, (v-.5)*1.7+.5))  # spread the middle-heavy noise
        v = v*(1-self.jitter)+noise(x, y, z, self.seed+9)*self.jitter
        t = v*self.total
        for b, w in self.w.items():
            t -= w
            if t <= 0: return b
        return b


class Fade:
    """Walks through blocks from y0 to y1, with a ragged edge between steps. Keep `blocks` in colour order (blocks.gradient)."""
    def __init__(self, blocks, y0, y1, ragged=.8, axis="y", seed=0):
        self.b, self.y0, self.y1, self.r, self.axis, self.seed = blocks, y0, y1, ragged, "xyz".index(axis), seed
    def __call__(self, x, y, z):
        t = ((x, y, z)[self.axis]-self.y0+.5)/(self.y1-self.y0+1)*len(self.b)
        t += (cloud(x, y, z, 2.2, self.seed)*.6+noise(x, y, z, self.seed+5)*.4-.5)*self.r
        b = self.b[max(0, min(len(self.b)-1, math.floor(t)))]
        return b(x, y, z) if callable(b) else b


# ---------------------------------------------------------------- drawing operations, shared by the build and its turned frames

class Ops:
    """Local axes of a frame: x runs right along the wall as you face it, y up, z out of the wall towards you.
    So 'facing=south' always means 'towards the viewer' and prefabs work on any side of a building."""

    def fill(self, x0, y0, z0, x1, y1, z1, what):
        for x in range(min(x0, x1), max(x0, x1)+1):
            for y in range(min(y0, y1), max(y0, y1)+1):
                for z in range(min(z0, z1), max(z0, z1)+1): self.set(x, y, z, what)
        return self

    def ring(self, x0, y0, z0, x1, y1, z1, what):
        """Four walls without floor or ceiling."""
        self.fill(x0, y0, z0, x1, y1, z0, what); self.fill(x0, y0, z1, x1, y1, z1, what)
        self.fill(x0, y0, z0, x0, y1, z1, what); return self.fill(x1, y0, z0, x1, y1, z1, what)

    def frame(self, x, y, z, facing="south"):
        """Local coordinates with their origin here and z pointing towards `facing`."""
        return Frame(self, x, y, z, (RING.index(facing)-2) % 4)

    def air(self, x0, y0, z0, x1, y1, z1): return self.fill(x0, y0, z0, x1, y1, z1, "air")

    def row(self, x, y, z, *what):
        for i, w in enumerate(what):
            if w: self.set(x+i, y, z, w)
        return self

    # structure ------------------------------------------------------

    def post(self, x, z, y0, y1, log, foot=None, head=None):
        self.fill(x, y0, z, x, y1, z, log if callable(log) or "[" in log else log+"[axis=y]")
        if foot: self.set(x, y0, z, foot)
        if head: self.set(x, y1, z, head)
        return self

    def beam(self, x0, x1, y, z, log): return self.fill(x0, y, z, x1, y, z, log+"[axis=x]")

    def roof(self, x0, x1, z0, z1, y, top, under=None, pitch="slab", overhang=1, eave=1, rim=None, ridge=None, gable=None):
        """Gable roof. The ridge runs along z, so the triangle faces the viewer. x0..x1, z0..z1 are the walls, y the first course
        above them at the wall line. `top` names a block with stairs and slabs.
        pitch: 'slab' rises half a block per block, 'stairs' a whole one, 'swoop' starts shallow and steepens, or a list of
        heights in half blocks from the eave inwards. `under` lines it one course lower and one block in, which is what gives a
        thin roof its shadow line. `rim` recolours the front and back edge, `gable` fills the triangle above the walls."""
        a, b, n = x0-eave, x1+eave, (x1-x0+1+2*eave+1)//2
        if isinstance(pitch, str):
            h = [{"slab": i, "stairs": 2*i, "swoop": sum(1 if k < n*.4 else 2 for k in range(i))}[pitch] for i in range(n)]
        else: h = [pitch[min(i, len(pitch)-1)]+2*max(0, i-len(pitch)+1) for i in range(n)]
        drop = h[min(eave, n-1)]                                # the wall line keeps height y
        for z in range(z0-overhang, z1+overhang+1):
            edge = z in (z0-overhang, z1+overhang)
            for i in range(n):
                q = h[i]-drop; cy = y+q//2; rise = (h[i+1]-h[i]) if i+1 < n else 0
                for x, f in {(a+i, "east"), (b-i, "west")}:
                    skin = rim if edge and rim else top(x, cy, z) if callable(top) else top
                    stairs, slab = B.form(skin, "stairs"), B.form(skin, "slab")
                    if a+i == b-i or (i == n-1 and ridge): self.set(x, cy, z, (B.form(ridge or skin, "slab"))+f"[type={'top' if q%2 else 'bottom'}]")
                    elif rise >= 2 and q % 2 == 0: self.set(x, cy, z, f"{stairs}[facing={f},half=bottom]")
                    else: self.set(x, cy, z, f"{slab}[type={'top' if q%2 else 'bottom'}]")
                    if rise > 2: self.fill(x, cy+1, z, x, cy+rise//2-1, z, skin)
                    if under and not (edge and i == 0) and i > 0:
                        u = under(x, cy-1, z) if callable(under) else under
                        if edge and B.form(u, "stairs"): self.set(x, cy-1, z, f"{B.form(u,'stairs')}[facing={f},half=top]")
                        else: self.set(x, cy-1, z, u)
                    if gable and z in (z0, z1) and x0 <= x <= x1:
                        self.fill(x, y-1, z, x, cy-(2 if under and i > 0 else 1), z, gable)
        return self

    def stairway(self, x0, x1, y, z, count, block, side=None, cap=None, every=2, solid=None):
        """Steps climbing away from the viewer, starting at y on row z. `side` adds stepped cheek walls that change height every
        `every` steps; `cap` is the slab or block on top of them."""
        st = B.form(block, "stairs")
        for i in range(count):
            for x in range(x0, x1+1):
                self.set(x, y+i, z-i, f"{st}[facing=north,half=bottom]")
                if i: self.fill(x, y, z-i, x, y+i-1, z-i, solid or block)
            if side:
                k = i//every*every
                for x in (x0-1, x1+1):
                    self.fill(x, y, z-i, x, y+k, z-i, side)
                    if cap: self.set(x, y+k+1, z-i, cap)
        return self

    def arch(self, x0, x1, y, z, block):
        """Upside-down stairs in the top corners of an opening whose highest free row is y."""
        st = B.form(block, "stairs")
        self.set(x0, y, z, f"{st}[facing=west,half=top]"); return self.set(x1, y, z, f"{st}[facing=east,half=top]")

    # openings -------------------------------------------------------

    def window(self, x, y, w, h, glass="glass_pane", sill=None, lintel=None, shutters=None, box=None, depth=0):
        """Opening with its corner at x, y on wall row z=0. Glass sits `depth` behind the face. `sill` and `lintel` name blocks whose
        stairs and slabs stick out at z=1; `shutters` is a trapdoor; `box` is (trapdoor, [plants])."""
        self.air(x, y, -depth, x+w-1, y+h-1, 0); self.fill(x, y, -depth, x+w-1, y+h-1, -depth, glass)
        if sill:
            for i in range(x, x+w): self.set(i, y-1, 1, f"{B.form(sill,'stairs')}[facing=north,half=top]")
        if lintel:
            for i in range(x-1, x+w+1): self.set(i, y+h, 1, f"{B.form(lintel,'slab')}[type=bottom]")
        if shutters:
            for j in range(h):
                self.set(x-1, y+j, 1, f"{shutters}[facing=south,open=true,half=bottom]")
                self.set(x+w, y+j, 1, f"{shutters}[facing=south,open=true,half=bottom]")
        if box: self.planter(x, y-1, 1, w, *box)
        return self

    def planter(self, x, y, z, w, trapdoor, plants, soil="rooted_dirt", shelf=None):
        """Soil boxed in by open trapdoors, with plants on top. z is the soil row."""
        for i in range(w):
            self.set(x+i, y, z, soil); self.set(x+i, y, z+1, f"{trapdoor}[facing=south,open=true,half=bottom]")
            p = plants[i % len(plants)]
            if p: self.set(x+i, y+1, z, p)
            if shelf: self.set(x+i, y-1, z, f"{B.form(shelf,'stairs')}[facing=north,half=top]")
        self.set(x-1, y, z, f"{trapdoor}[facing=west,open=true,half=bottom]")
        return self.set(x+w, y, z, f"{trapdoor}[facing=east,open=true,half=bottom]")

    def door(self, x, y, z, wood, facing="south", hinge="left", open=False):
        """facing is the way out, towards the person arriving."""
        for half, dy in (("lower", 0), ("upper", 1)):
            self.set(x, y+dy, z, f"{wood}_door[facing={opposite(facing)},half={half},hinge={hinge},open={str(open).lower()}]")
        return self

    def lamp(self, x, y, z, drop=1, kind="lantern"):
        """Lantern hanging `drop` chain links below the block above y."""
        for i in range(drop): self.set(x, y-i, z, "chain[axis=y]")
        return self.set(x, y-drop, z, f"{kind}[hanging=true]")

    # furniture: origin on the floor, back to the wall at z=-1, front towards the viewer -----------

    def bed(self, x, y, z, colour, facing="north"):
        """facing points from the foot to the pillow; x, z is the foot."""
        dx, _, dz = DIRS[facing]
        self.set(x, y, z, f"{colour}_bed[facing={facing},part=foot]"); return self.set(x+dx, y, z+dz, f"{colour}_bed[facing={facing},part=head]")

    def chair(self, x, y, z, wood, facing="south", arms=None):
        """Stair seat facing `facing`, with sign or trapdoor arms."""
        self.set(x, y, z, f"{wood}_stairs[facing={opposite(facing)},half=bottom]")
        if arms:
            for d in (cw(facing), ccw(facing)):
                dx, _, dz = DIRS[d]; self.set(x+dx, y, z+dz, f"{arms}[facing={d},open=true,half=bottom]")
        return self

    def table(self, x0, z0, x1, z1, y, wood, top=None, leg=None):
        """Thin top on corner legs: trapdoors by default, carpet or pressure plates if `top` says so."""
        for x in range(x0, x1+1):
            for z in range(z0, z1+1):
                corner = x in (x0, x1) and z in (z0, z1)
                self.set(x, y, z, (leg or f"{wood}_fence") if corner else f"{wood}_slab[type=top]")
                if corner: self.set(x, y+1, z, top or f"{wood}_pressure_plate")
        return self

    def counter(self, x0, x1, y, z, body, top, units=(), splash=None):
        """Kitchen run. `units` replaces cells: {offset: block}. `top` is a slab-shaped worktop set on the row above only over units
        that are low, so by default the worktop is the upside-down stair's own flat face."""
        units = dict(units)
        for i, x in enumerate(range(x0, x1+1)):
            self.set(x, y, z, units.get(i) or (body if i % 2 else f"{B.form(top,'stairs')}[facing=north,half=top]"))
            if splash: self.set(x, y+1, z-1, splash)
        return self

    def shelf(self, x0, x1, y, z, trapdoor, things=()):
        """Trapdoor shelf on the wall behind, with things standing on it."""
        for i, x in enumerate(range(x0, x1+1)):
            self.set(x, y, z, f"{trapdoor}[facing=south,open=false,half=top]")
            if i < len(things) and things[i]: self.set(x, y+1, z, things[i])
        return self

    def fireplace(self, x, y, z, stone, mantel, height=4, flue=None):
        """Three wide. Hearth in the middle, mantel shelf above, chimney breast narrowing as it climbs."""
        st, sl = B.form(stone, "stairs"), B.form(stone, "slab")
        self.fill(x-1, y, z-1, x+1, y+2, z-1, stone)
        self.set(x-1, y, z, stone); self.set(x+1, y, z, stone)
        self.set(x-1, y+1, z, f"{st}[facing=west,half=top]"); self.set(x+1, y+1, z, f"{st}[facing=east,half=top]")
        self.set(x, y, z, "campfire[lit=true,facing=south]"); self.set(x, y+1, z, "air")
        for i in (-1, 0, 1): self.set(x+i, y+2, z, f"{mantel}_slab[type=bottom]" if i else f"{mantel}_planks")
        self.set(x-1, y, z+1, f"{sl}[type=bottom]"); self.set(x, y, z+1, f"{sl}[type=bottom]"); self.set(x+1, y, z+1, f"{sl}[type=bottom]")
        for j in range(3, height): self.set(x, y+j, z, flue or stone)
        return self

    def rug(self, x0, z0, x1, z1, y, middle, border=None):
        self.fill(x0, y, z0, x1, y, z1, (border or middle)+"_carpet")
        if border: self.fill(x0+1, y, z0+1, x1-1, y, z1-1, middle+"_carpet")
        return self

    def beams(self, x0, x1, z0, z1, y, log, step=3, along="z"):
        """Ceiling joists every `step` blocks."""
        if along == "z":
            for x in range(x0, x1+1, step): self.fill(x, y, z0, x, y, z1, log+"[axis=z]")
        else:
            for z in range(z0, z1+1, step): self.fill(x0, y, z, x1, y, z, log+"[axis=x]")
        return self

    def blob(self, x, y, z, rx, ry, rz, what, ragged=.35, seed=1):
        """Rough ellipsoid of leaves or rock, only where nothing stands."""
        for i in range(-math.ceil(rx), math.ceil(rx)+1):
            for j in range(-math.ceil(ry), math.ceil(ry)+1):
                for k in range(-math.ceil(rz), math.ceil(rz)+1):
                    if (i/rx)**2+(j/ry)**2+(k/rz)**2 <= 1-ragged*noise(x+i, y+j, z+k, seed) and self.get(x+i, y+j, z+k) == "air": self.set(x+i, y+j, z+k, what)
        return self

    def tall(self, x, y, z, plant):
        self.set(x, y, z, plant+"[half=lower]"); return self.set(x, y+1, z, plant+"[half=upper]")


class Frame(Ops):
    def __init__(self, parent, x, y, z, n): self.parent, self.o, self.n = parent, (x, y, z), n
    def _out(self, x, z):
        for _ in range(self.n): x, z = -z, x
        return x, z
    def set(self, x, y, z, what):
        a, c = self._out(x, z)
        if callable(what): what = what(self.o[0]+a, self.o[1]+y, self.o[2]+c)
        if what: self.parent.set(self.o[0]+a, self.o[1]+y, self.o[2]+c, spin(what, self.n))
        return self
    def get(self, x, y, z):
        a, c = self._out(x, z); return spin(self.parent.get(self.o[0]+a, self.o[1]+y, self.o[2]+c), -self.n)


# ---------------------------------------------------------------- the build

PLANTS = ("sapling", "tulip", "poppy", "dandelion", "orchid", "allium", "bluet", "daisy", "cornflower", "lily_of", "grass", "fern", "petals", "torchflower",
          "wither_rose", "rose_bush", "peony", "lilac", "sunflower", "dead_bush", "azalea", "propagule")


class Build(Ops):
    """x east, y up, z south. Any integer coordinates are fine; saving shifts the build to start at 0."""

    def __init__(self, name): self.name, self.cells, self.terrain, self.ground, self._scenery = name, {}, set(), 0, False

    def set(self, x, y, z, what):
        if callable(what): what = what(x, y, z)
        if what:
            self.cells[x, y, z] = B.short(what)
            self.terrain.add((x, y, z)) if self._scenery else self.terrain.discard((x, y, z))
        return self

    @contextlib.contextmanager
    def scenery(self):
        """Trees, rocks and paths set inside this count as surroundings: drawn and saved, but not framed or judged."""
        self._scenery = True
        try: yield self
        finally: self._scenery = False
    def get(self, x, y, z): return self.cells.get((x, y, z), "air")
    def name_at(self, p): return self.cells.get(p, "air").split("[")[0]
    def erase(self, x, y, z): self.cells.pop((x, y, z), None); return self

    def land(self, x0, z0, x1, z1, height=0, top="grass_block", depth=3, soil="dirt"):
        """Ground around the build, only where nothing stands yet. height is a number or a function of x, z. Terrain is left out of
        the critic's measurements. `ground` is the y people walk on."""
        for x in range(x0, x1+1):
            for z in range(z0, z1+1):
                h = height(x, z) if callable(height) else height
                for y in range(h-depth, h+1):
                    if (x, y, z) not in self.cells:
                        t = top if y == h else soil
                        self.cells[x, y, z] = t(x, y, z) if callable(t) else t; self.terrain.add((x, y, z))
        return self

    def meadow(self, plants, density=.12, seed=3, scale=4.):
        """Plants in drifts on open grass. Plants is a Mix or a list."""
        for (x, y, z) in list(self.terrain):
            if self.name_at((x, y, z)) == "grass_block" and (x, y+1, z) not in self.cells:
                if noise(x, y, z, seed) < density*2.4*max(0, cloud(x, 0, z, scale, seed)*2-.6):
                    p = plants(x, y, z) if callable(plants) else plants[int(noise(x, y, z, seed+1)*len(plants)) % len(plants)]
                    self.cells[x, y+1, z] = p; self.terrain.add((x, y+1, z))
        return self

    def bounds(self, terrain=True):
        c = [p for p, s in self.cells.items() if s != "air" and (terrain or p not in self.terrain)]
        return tuple(min(p[i] for p in c) for i in range(3))+tuple(max(p[i] for p in c) for i in range(3))

    # connections ----------------------------------------------------

    def solve(self):
        """Every cell with its final state, the way the game would settle it."""
        out = {}
        P = {p: parse(s) for p, s in self.cells.items()}
        def at(p, d): v = DIRS[d]; return P.get((p[0]+v[0], p[1]+v[1], p[2]+v[2]), ("air", {}))
        def stair(s): return s[0].endswith("_stairs")
        def sturdy(s, side):
            """Does this block give a full face on `side`?"""
            n, q = s
            if n.endswith("_stairs"): return q.get("facing") == side or side == ("up" if q.get("half") == "top" else "down")
            if n.endswith("_slab"): return q.get("type") == "double" or side == ("up" if q.get("type") == "top" else "down")
            if n == "composter": return side != "up"
            return B.cube(n) and "leaves" not in n and not n.endswith("shulker_box")
        def link(n): return n == "composter" or B.solid(n) and not any(k in n for k in ("pumpkin", "melon", "barrier"))
        def shape(p, q):
            f, half = q["facing"], q.get("half", "bottom")
            def free(d): o = at(p, d); return not (stair(o) and o[1].get("facing") == f and o[1].get("half", "bottom") == half)
            o = at(p, f)
            if stair(o) and o[1].get("half", "bottom") == half:
                g = o[1]["facing"]
                if g not in (f, opposite(f)) and free(opposite(g)): return "outer_left" if g == ccw(f) else "outer_right"
            o = at(p, opposite(f))
            if stair(o) and o[1].get("half", "bottom") == half:
                g = o[1]["facing"]
                if g not in (f, opposite(f)) and free(g): return "inner_left" if g == ccw(f) else "inner_right"
            return "straight"
        done = {}  # finished walls; each looks at the one above
        for p, (n, q) in sorted(P.items(), key=lambda e: -e[0][1]):
            q = dict(q)
            if n.endswith("_stairs"): q.setdefault("facing", "north"); q.setdefault("half", "bottom"); P[p] = (n, q); q["shape"] = shape(p, q)
            elif n.endswith("_slab"): q.setdefault("type", "bottom")
            elif n.endswith("leaves"): q["persistent"] = "true"
            elif n.endswith("_fence") or n.endswith("_pane") or n == "iron_bars":
                for d in RING:
                    m, r = at(p, d)
                    if n.endswith("_fence"):
                        same = m.endswith("_fence") and (m == "nether_brick_fence") == (n == "nether_brick_fence")
                        gate = m.endswith("_fence_gate") and r.get("facing", "north") not in (d, opposite(d))
                    else: same, gate = m.endswith("_pane") or m == "iron_bars" or m.endswith("_wall"), False
                    q[d] = str(bool(same or gate or ((link(m) or m.endswith(("_stairs", "_slab"))) and sturdy((m, r), opposite(d))) or (not n.endswith("_fence") and m.endswith("glass")))).lower()
            elif n.endswith("_wall"):
                over = at(p, "up"); am = over[0]; top = done.get((p[0], p[1]+1, p[2]), {}); covers = sturdy(over, "down")
                for d in RING:
                    m, r = at(p, d)
                    on = m.endswith("_wall") or m.endswith("_pane") or m == "iron_bars" or (m.endswith("_fence_gate") and r.get("facing", "north") not in (d, opposite(d))) \
                        or ((link(m) or m.endswith(("_stairs", "_slab"))) and sturdy((m, r), opposite(d)))
                    q[d] = ("tall" if covers or top.get(d, "none") != "none" else "low") if on else "none"
                v = [q[d] for d in RING]; on = [x != "none" for x in v]
                if top.get("up") == "true" or not any(on) or on[0] != on[2] or on[1] != on[3]: post = True
                elif v[0] == v[2] == "tall" or v[1] == v[3] == "tall": post = False
                else: post = covers or am in ("lantern", "soul_lantern", "flower_pot", "chain", "end_rod") or am.startswith("potted_") \
                    or am.endswith(("torch", "_fence", "_button", "_pressure_plate", "_sign", "_head", "_skull", "_banner"))
                q["up"] = str(bool(post)).lower(); done[p] = q
            elif n in ("dirt_path", "farmland"):
                m, r = at(p, "up")
                if B.cube(m) or m.endswith(("_stairs", "_slab")): n, q = "dirt", {}
            elif n == "grass_block":
                m, r = at(p, "up")
                if B.solid(m) or (m.endswith("_slab") and r.get("type") == "double"): n = "dirt"
            out[p] = text(n, q)
        return out

    # files ----------------------------------------------------------

    def save(self, path, terrain=True):
        """Writes a structure file and returns (path, offset of its corner in build coordinates)."""
        from .critic import inside
        cells = {p: s for p, s in self.solve().items() if terrain or p not in self.terrain}
        lo = [min(p[i] for p in cells) for i in range(3)]; hi = [max(p[i] for p in cells) for i in range(3)]
        for p in inside(self): cells.setdefault(p, "air")  # rooms arrive empty even when placed into a hill
        index, palette, blocks = {}, [], []
        for p, s in sorted(cells.items(), key=lambda e: (e[0][1], e[0][2], e[0][0])):
            if s not in index:
                index[s] = len(palette); n, q = parse(s)
                palette.append({"Name": n if ":" in n else "minecraft:"+n, **({"Properties": q} if q else {})})
            blocks.append({"pos": [p[i]-lo[i] for i in range(3)], "state": index[s]})
        path = pathlib.Path(path); path.parent.mkdir(parents=True, exist_ok=True)
        nbt.write(path, {"size": [hi[i]-lo[i]+1 for i in range(3)], "palette": palette, "blocks": blocks, "entities": [], "DataVersion": 3465})
        return path, lo

    @classmethod
    def load(cls, path, name="loaded"):
        """Any structure file, the game's own included."""
        r = nbt.read(path); b = cls(name)
        pal = r.get("palette") or r["palettes"][0]
        names = [text(B.short(s["Name"]), s.get("Properties", {})) for s in pal]
        for c in r["blocks"]:
            s = names[c["state"]]
            if s == "jigsaw" or s.startswith("jigsaw["): s = B.short(c.get("nbt", {}).get("final_state", "air"))
            if not s.startswith("structure_void"): b.cells[tuple(c["pos"])] = s
        return b
