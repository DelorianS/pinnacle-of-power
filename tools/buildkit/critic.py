"""Measures a build and names what is wrong with it, where, and what to do. Reference numbers come from the game's own village houses."""
import collections, json, pathlib
import numpy as np
from . import blocks as B

SIDES = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
SIX = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]
PLANT = ("sapling", "tulip", "poppy", "dandelion", "orchid", "allium", "azure", "daisy", "cornflower", "lily_of", "fern", "petals", "torchflower", "wither_rose",
         "rose_bush", "peony", "lilac", "sunflower", "propagule", "sweet_berry")
FURNITURE = ("bookshelf", "barrel", "crafting_table", "furnace", "smoker", "loom", "cartography", "fletching", "smithing", "jukebox", "note_block", "composter",
             "cauldron", "chest", "lectern", "_bed", "hay_block", "beehive", "stonecutter", "grindstone", "anvil", "brewing", "enchanting", "pot", "candle", "carpet",
             "campfire", "lantern", "chain", "bell", "head", "banner", "sign", "end_rod", "counter", "table", "stool", "chair", "lamp", "monitor", "case")


def name(s): return s.split("[")[0]
def short_plant(n):
    if n.endswith("_chair"): return False  # tulip chairs are furniture
    return n in ("grass", "azalea", "flowering_azalea", "dead_bush", "seagrass") or any(p in n for p in PLANT) and not n.startswith("potted")
def soft(n):
    """A body can stand in it."""
    return n in ("air", "vine", "ladder", "light", "cave_air", "glow_lichen", "cave_vines", "cave_vines_plant", "hanging_roots", "spore_blossom", "tripwire") or short_plant(n) \
        or n.endswith(("_carpet", "torch", "_button", "_pressure_plate", "_sign", "_banner", "rail"))
def shell(n):
    """It closes a room off."""
    return B.cube(n) or n.endswith(("glass", "_pane", "_door", "_trapdoor", "_stairs", "_slab", "leaves")) or n in ("iron_bars",)
def partial(n): return not B.cube(n) and not soft(n) and n not in ("water", "lava")


def outside(b):
    x0, y0, z0, x1, y1, z1 = b.bounds(); lo, hi = (x0-1, y0-1, z0-1), (x1+1, y1+1, z1+1)
    seen, q = {lo}, collections.deque([lo])
    while q:
        p = q.popleft()
        for d in SIX:
            c = (p[0]+d[0], p[1]+d[1], p[2]+d[2])
            if c in seen or any(c[i] < lo[i] or c[i] > hi[i] for i in range(3)) or shell(b.name_at(c)): continue
            seen.add(c); q.append(c)
    return seen


def inside(b):
    out = outside(b); x0, y0, z0, x1, y1, z1 = b.bounds()
    return {(x, y, z) for x in range(x0, x1+1) for y in range(y0, y1+1) for z in range(z0, z1+1)
            if (x, y, z) not in out and not shell(b.name_at((x, y, z)))}


def rectangle(grid, least=2):
    """Largest one-value rectangle, at least `least` wide and high, in {(u,v): value}: (area, value, u0, v0, u1, v1)"""
    best = (0, None, 0, 0, 0, 0)
    if not grid: return best
    us = range(min(u for u, _ in grid), max(u for u, _ in grid)+1); vs = range(min(v for _, v in grid), max(v for _, v in grid)+1)
    run = {}
    for v in vs:
        for u in us:
            k = grid.get((u, v)); old = run.get(u)
            run[u] = (k, old[1]+1 if old and old[0] == k else 1) if k is not None else None
        for u in us:
            if not run[u]: continue
            k, h = run[u]
            for w in range(u, us[-1]+1):
                if not run[w] or run[w][0] != k: break
                h = min(h, run[w][1])
                if h < least: break
                if w-u+1 >= least and (w-u+1)*h > best[0]: best = ((w-u+1)*h, k, u, v-h+1, w, v)
    return best


def elevation(b, side):
    """What each side shows: {(u, y): (depth, block, position)}, terrain and plants left out."""
    d = SIDES[side]; out = {}
    for p, s in b.cells.items():
        n = name(s)
        if n == "air" or short_plant(n) or p in b.terrain: continue
        u = p[0] if d[0] == 0 else p[2]; k = p[0]*d[0]+p[2]*d[2]
        if (u, p[1]) not in out or k > out[u, p[1]][0]: out[u, p[1]] = (k, n, p)
    return out


def light(b, rooms):
    lit = {}; q = collections.deque()
    for p, s in b.cells.items():
        n = name(s); l = 0
        if "lit=false" in s: continue
        if "candle" in n and "lit=true" in s: l = 3*int(s.split("candles=")[1][0]) if "candles=" in s else 3
        elif n.endswith(("lantern", "froglight")) or n in ("glowstone", "shroomlight", "campfire", "jack_o_lantern") or "lit=true" in s: l = 15
        elif n.endswith("torch") or n == "end_rod": l = 14
        if l: lit[p] = l; q.append(p)
    while q:
        p = q.popleft()
        for d in SIX:
            c = (p[0]+d[0], p[1]+d[1], p[2]+d[2])
            if lit[p]-1 > lit.get(c, 0) and not B.solid(b.name_at(c)): lit[c] = lit[p]-1; q.append(c)
    return lit


def measure(b):
    """Numbers that separate a detailed build from a box."""
    out = outside(b); m = {}; found = []
    own = {p: name(s) for p, s in b.cells.items() if p not in b.terrain and name(s) != "air"}
    shown = {p: n for p, n in own.items() if not short_plant(n) and any((p[0]+d[0], p[1]+d[1], p[2]+d[2]) in out for d in SIX)}
    count = collections.Counter(shown.values()); total = max(1, sum(count.values()))
    m["partial_share"] = sum(c for n, c in count.items() if partial(n))/total
    m["main_block_share"] = count.most_common(1)[0][1]/total if count else 0
    m["materials"] = sum(1 for c in count.values() if c >= max(2, total*.01))
    lums = [(B.colour(n)[0][0], c) for n, c in count.items() if B.colour(n)]
    if lums:
        v, w = np.array([x[0] for x in lums]), np.array([x[1] for x in lums]); mean = (v*w).sum()/w.sum()
        m["light_dark_spread"] = float(np.sqrt((w*(v-mean)**2).sum()/w.sum()))
    blank, steps, pairs, speck, specks, cubes = (0,), 0, 0, 0, [], 0
    for side in SIDES:
        e = elevation(b, side)
        for (u, y), (k, n, p) in e.items():
            for q in ((u+1, y), (u, y+1)):
                if q in e: pairs += 1; steps += e[q][0] != k or partial(n) != partial(e[q][1])
            if not B.cube(n): continue
            cubes += 1
            ring = [e.get(q) for q in ((u+1, y), (u-1, y), (u, y+1), (u, y-1))]
            if all(r and r[0] == k for r in ring) and len({r[1] for r in ring}) == 1 and ring[0][1] != n and B.colour(n) and B.colour(ring[0][1]) and B.distance(n, ring[0][1]) > .1:
                speck += 1; specks.append(p)
        flat = {q: (k, n) for q, (k, n, p) in e.items() if B.cube(n) and "leaves" not in n}
        r = rectangle(flat)
        if r[0] > blank[0]: blank = (r[0], side, r[1][1], r[2:], r[1][0])
    m["relief"] = steps/max(1, pairs); m["blank_wall"] = blank[0]; m["speckle"] = speck/max(1, cubes)
    return m, dict(shown=count, blank=blank, specks=specks, outside=out)


def rooms(b):
    left, out = inside(b), []
    air = set(left)
    while left:
        q = collections.deque([left.pop()]); room = {q[0]}
        while q:
            p = q.popleft()
            for d in SIX:
                c = (p[0]+d[0], p[1]+d[1], p[2]+d[2])
                if c in left: left.discard(c); room.add(c); q.append(c)
        floor = [p for p in room if soft(b.name_at(p)) and (p[0], p[1]+1, p[2]) in air and not soft(b.name_at((p[0], p[1]-1, p[2])))]
        if len(floor) < 4: continue
        near = {(p[0]+d[0], p[1]+d[1], p[2]+d[2]) for p in room for d in SIX} | room
        stuff = [p for p in near if (n := b.name_at(p)) != "air" and (any(k in n for k in FURNITURE) or (partial(n) and not n.endswith(("_door", "glass_pane", "ladder"))) or n.startswith("potted") or n.endswith("trapdoor"))]
        walls = (0,)
        for side, d in SIDES.items():
            planes = collections.defaultdict(dict)
            for p in room:
                w = (p[0]-d[0], p[1], p[2]-d[2]); n = b.name_at(w)
                if B.solid(n) and b.name_at(p) == "air" and not any(k in n for k in FURNITURE):
                    planes[w[0]*d[0]+w[2]*d[2]][(p[0] if d[0] == 0 else p[2], p[1])] = n
            for k, g in planes.items():
                r = rectangle(g)
                if r[0] > walls[0]: walls = (r[0], side, r[1], r[2:], k)
        over = {p: next((h for h in range(1, 40) if (p[0], p[1]+h, p[2]) not in air), 40) for p in floor}
        out.append(dict(cells=room, floor=floor, stuff=len(stuff)/len(floor), kinds=len({name(b.get(*p)) for p in stuff}), wall=walls, height=float(np.median(list(over.values())))))
    return sorted(out, key=lambda r: -len(r["floor"]))


def reach(b, out):
    """Cells a player can walk to from outside, doors opened."""
    def clear(p): n = b.name_at(p); return soft(n) or n.endswith("_door")
    def holds(p):
        n = b.name_at(p); return not soft(n) and not n.endswith(("_fence", "_wall", "_pane", "_door")) and n not in ("water", "lava")
    def stand(p): return clear(p) and clear((p[0], p[1]+1, p[2])) and (holds((p[0], p[1]-1, p[2])) or b.name_at(p) == "ladder")
    x0, y0, z0, x1, y1, z1 = b.bounds()
    edge = [p for p in out if (p[0] in (x0, x1) or p[2] in (z0, z1) or p[0] in (x0-1, x1+1) or p[2] in (z0-1, z1+1)) and p[1] <= b.ground+3]
    start = [p for p in edge if stand(p)] or [p for p in out if p[1] == b.ground+1]
    seen, q = set(start), collections.deque(start)
    while q:
        p = q.popleft()
        steps = [(dx, dy, dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)) for dy in (1, 0, -1, -2)]
        if b.name_at(p) == "ladder": steps += [(0, 1, 0), (0, -1, 0)]
        if b.name_at((p[0], p[1]-1, p[2])) == "ladder": steps += [(0, -1, 0)]
        for dx, dy, dz in steps:
            c = (p[0]+dx, p[1]+dy, p[2]+dz)
            if c in seen or not stand(c): continue
            if dy > 0 and (dx or dz) and not clear((p[0], p[1]+2, p[2])): continue
            if dy < 0 and (dx or dz) and not all(clear((c[0], c[1]+k, c[2])) for k in range(2-dy)): continue
            seen.add(c); q.append(c)
    return seen


def faults(b):
    """Things the game would break or that plainly look broken."""
    f = []
    for p, s in b.cells.items():
        n = name(s)
        if n == "air": continue
        if not B.exists(n): f.append(("no such block in 1.20.1", n, p)); continue
        props = B.properties(n)
        if "[" in s:
            for kv in s[s.index("[")+1:-1].split(","):
                k, v = kv.split("=")
                if k in props and v not in props[k]: f.append((f"{k} cannot be {v}, only {sorted(props[k])}", n, p))
        below, above = b.name_at((p[0], p[1]-1, p[2])), b.name_at((p[0], p[1]+1, p[2]))
        if n.endswith("lantern") and n != "sea_lantern" and n != "jack_o_lantern":
            if "hanging=true" in s and (above == "air" or short_plant(above)): f.append(("hangs from nothing", n, p))
            if "hanging=true" not in s and (below in ("air", "composter", "cauldron", "lectern", "campfire") or below.endswith(("chest", "_bed", "leaves")) or short_plant(below)): f.append((f"cannot stand on {below}", n, p))
        if short_plant(n) and not any(k in below for k in ("dirt", "grass_block", "moss_block", "podzol", "mud", "farmland", "mycelium")) and "half=upper" not in s:
            f.append(("needs soil, not "+below, n, p))
        if n.endswith(("_carpet", "_pressure_plate")) or n.startswith("potted_"):
            if below == "air": f.append(("stands on nothing", n, p))
        if n.endswith("_door"):
            other = (p[0], p[1]+(1 if "half=lower" in s else -1), p[2])
            if b.name_at(other) != n: f.append(("door half missing", n, p))
        if n in ("sand", "red_sand", "gravel") or n.endswith("concrete_powder"):
            if below == "air": f.append(("will fall", n, p))
    cells = {p for p, s in b.cells.items() if name(s) != "air"}; left = set(cells); low = min(p[1] for p in cells)
    while left:
        q = [left.pop()]; part = [q[0]]
        while q:
            p = q.pop()
            for dx in (-1, 0, 1):
                for dy in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        c = (p[0]+dx, p[1]+dy, p[2]+dz)
                        if c in left and abs(dx)+abs(dy)+abs(dz) < 3: left.discard(c); q.append(c); part.append(c)
        if not any(p in b.terrain or p[1] == low for p in part): f.append((f"{len(part)} blocks float in the air", name(b.cells[part[0]]), part[0]))
    return f


def reference():
    p = pathlib.Path(__file__).with_name("reference.json")
    return json.loads(p.read_text()) if p.exists() else {}


def critique(b, quiet=False):
    """Returns the findings as text, worst first."""
    m, x = measure(b); ref = reference(); out = []
    for why, n, p in faults(b)[:25]: out.append(("BROKEN", f"{n} at {p}: {why}"))
    def r(k, q): return ref.get(k, {}).get(q, 0)
    a = x["blank"]
    if a[0] > max(12, r("blank_wall", "p75")):
        out.append(("FLAT", f"{a[0]} blocks of unbroken {a[2]} on the {a[1]} side, u {a[3][0]}..{a[3][2]}, y {a[3][1]}..{a[3][3]}. Split it with posts, a window, a course of another block or a step in depth."))
    if m["partial_share"] < r("partial_share", "p50"): out.append(("FLAT", f"only {m['partial_share']:.0%} of the outside is slabs, stairs, walls, trapdoors or fences (village houses: {r('partial_share','p50'):.0%}). Add sills, lintels, eaves, caps, shutters."))
    if m["relief"] < r("relief", "p50")*.9: out.append(("FLAT", f"relief {m['relief']:.2f}, village houses {r('relief','p50'):.2f}. Put the frame one block in front of the wall, recess openings."))
    if m["main_block_share"] > max(.34, r("main_block_share", "p75")): out.append(("COLOUR", f"{x['shown'].most_common(1)[0][0]} is {m['main_block_share']:.0%} of everything seen. Give roof, frame, wall and base their own material."))
    if m["materials"] < 5: out.append(("COLOUR", f"{m['materials']} materials. A readable house wants a wall, a frame, a roof, a base and an accent."))
    if m["materials"] > 24: out.append(("COLOUR", f"{m['materials']} materials. Drop the ones used least."))
    if m.get("light_dark_spread", 1) < .07: out.append(("COLOUR", f"light to dark spread is {m['light_dark_spread']:.3f}. The parts melt together: make the roof or the frame clearly darker or lighter than the wall."))
    if m["speckle"] > .02: out.append(("COLOUR", f"{m['speckle']:.1%} lone contrasting blocks, such as {x['specks'][:4]}. Use Mix with a larger scale or closer colours (blocks.near)."))
    got = reach(b, x["outside"]); lamps = light(b, None)
    rs = rooms(b)
    for i, q in enumerate(rs):
        c = np.median(np.array(q["floor"]), 0).astype(int).tolist(); tag = f"room {i+1} near {tuple(c)}, {len(q['floor'])} floor cells"
        if not any(p in got for p in q["floor"]): out.append(("ROOM", f"{tag}: cannot be walked into."))
        if q["stuff"] < .9: out.append(("ROOM", f"{tag}: sparse, {q['stuff']:.2f} fittings per floor cell. Aim for 1.0 or more, along the walls and ceiling, keeping a clear path."))
        if q["kinds"] < 8: out.append(("ROOM", f"{tag}: only {q['kinds']} kinds of fitting. Give the room a purpose and the things that go with it."))
        if q["wall"][0] >= 10: w = q["wall"]; out.append(("ROOM", f"{tag}: {w[0]} blocks of bare {w[2]}, {w[1]}-facing, u {w[3][0]}..{w[3][2]}, y {w[3][1]}..{w[3][3]}."))
        if q["height"] > 5: out.append(("ROOM", f"{tag}: {q['height']:.0f} high. Bring the ceiling down with beams, a loft or hanging lamps."))
        dark = [p for p in q["floor"] if lamps.get(p, 0) < 1]
        if dark: out.append(("ROOM", f"{tag}: {len(dark)} floor cells without lamp light, first {dark[0]}. Mobs spawn there."))
    if not rs: out.append(("ROOM", "no enclosed room found. Check for holes in walls, floor or roof."))
    lines = [f"{b.name}: "+", ".join(f"{k} {v:.2f}" if isinstance(v, float) else f"{k} {v}" for k, v in m.items())]
    lines += [f"  main blocks: "+", ".join(f"{n} {c}" for n, c in x["shown"].most_common(10))]
    lines += [f"  rooms: "+"; ".join(f"{len(q['floor'])} floor, {q['stuff']:.2f} fittings, {q['kinds']} kinds, {q['height']:.0f} high" for q in rs)]
    lines += [f"  {k:7} {t}" for k, t in out] or ["  nothing to report. Now look at the pictures: this cannot judge proportion or taste."]
    if not quiet: print("\n".join(lines))
    return out
