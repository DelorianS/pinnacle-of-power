"""Cherry cottage on a slope: grand stair, stilted porch, thin stone roof, furnished main floor, sleeping loft and cellar.
Run from the repository root: python tools/buildkit/examples/cherry_house.py [draft|good|final]"""
import pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[2]))
from buildkit import Build, Fade, Mix, cloud, eye, noise, orbit, show

b = Build("cherry_house")
POST, WALL, INSET = "stripped_oak_log", "cherry_planks", "stripped_cherry_log[axis=y]"
ROOF, LINING = "stone_bricks", "deepslate_bricks"
# Damp and mossy at the foot, clean brick by the time it meets the floor beams.
BASE = Fade([Mix(mossy_cobblestone=3, mossy_stone_bricks=2, cobblestone=1), Mix(mossy_stone_bricks=2, cobblestone=2, stone_bricks=2),
             Mix(cracked_stone_bricks=1, stone_bricks=4, andesite=1)], 0, 5)
FLOOR, EAVE = 6, 12     # floor blocks of the main room, first roof course over the side walls


def lie(x, z):
    """The plot falls away to the east, under the porch."""
    fall = max(0, x-10)*.36+max(0, -z-12)*.2
    return -int(max(0, min(5, fall+(cloud(x, 0, z, 7, 4)*3.4-1.1)*(x > 12 or z > 10 or z < -13))))

# ---- cellar and floor
b.ring(0, -2, -11, 11, 5, 0, BASE)
b.fill(1, 0, -10, 10, 0, -1, Mix(cobblestone=1, stone=2, andesite=2, scale=2.))
b.fill(0, FLOOR, -11, 11, FLOOR, 0, "oak_planks")
b.fill(1, FLOOR, -10, 10, FLOOR, -1, "stripped_oak_log[axis=x]")
for x in range(1, 11): b.set(x, FLOOR, -6, "spruce_planks")

# ---- walls: pink planks between golden posts that stand one block proud
b.ring(0, 7, -11, 11, 11, 0, WALL)
for z in (-11, 0):
    for x in range(1, 11): b.set(x, 11, z, "stripped_cherry_log[axis=x]")
for x in (0, 11): b.fill(x, 11, -10, x, 11, -1, "stripped_cherry_log[axis=z]")
for x in (0, 4, 6, 11): b.post(x, 1, 1 if x > 4 else 7, 11+(x in (4, 6))*2, POST, foot="oak_planks" if x < 5 else None)
for x in (0, 4, 7, 11): b.post(x, -12, 1, 11+(x in (4, 7)), POST)
for z in (-11, -6, -1): b.post(-1, z, 0, 11, POST)
for z in (-11, -6): b.post(12, z, -3, 11, POST)
b.fill(0, FLOOR, 1, 11, FLOOR, 1, "stripped_oak_log[axis=x]"); b.fill(0, FLOOR, -12, 11, FLOOR, -12, "stripped_oak_log[axis=x]")
b.fill(-1, FLOOR, -12, -1, FLOOR, 0, "stripped_oak_log[axis=z]")
for x, z in ((6, 1), (11, 1), (0, -12), (4, -12), (7, -12), (11, -12), (-1, -11), (-1, -6), (-1, -1)): b.set(x, FLOOR, z, "stripped_spruce_log[axis=y]")

b.fill(11, 12, -10, 11, 12, -1, WALL)                                 # the roof is higher here than over the west wall

# ---- roof: half a block up for every block across, dark lining one course below
b.roof(-1, 15, -11, 0, EAVE, ROOF, under=lambda x, y, z: LINING if x < 0 or x > 11 or z in (-13, -12, 1, 2) else "spruce_planks", pitch="slab", overhang=2, eave=1, gable=WALL)
b.fill(5, 7, 0, 5, 14, 0, INSET)                                      # slot between the twin posts
b.fill(5, 7, 1, 5, 12, 1, "air"); b.lamp(5, 13, 1, drop=3)
for x in (4, 6): b.set(x, 13, 1, POST+"[axis=y]")

# ---- door bay: arch in the wall face, door one block behind it
b.air(1, 7, 0, 3, 10, 0); b.arch(1, 3, 10, 0, WALL)
b.fill(1, 7, -1, 3, 10, -1, INSET); b.air(2, 7, -1, 2, 8, -1)
b.set(2, 9, -1, "cherry_slab[type=top]"); b.door(2, 7, -1, "cherry")
b.fill(1, FLOOR, 0, 3, FLOOR, 1, WALL)
b.set(2, 10, 0, "cherry_slab[type=top]")

# ---- window bay, recessed too, with a flower box on stone brackets
b.air(7, 7, 0, 10, 11, 0); b.arch(7, 10, 11, 0, WALL)
b.fill(7, 7, -1, 10, 11, -1, INSET); b.fill(8, 8, -1, 9, 10, -1, "glass_pane")
for x in (8, 9): b.set(x, 7, 0, "cherry_stairs[facing=north,half=top]")
for x, f in ((7, "east"), (10, "west")):
    for y in (8, 9): b.set(x, y, 0, f"cherry_trapdoor[facing={f},open=true,half=bottom]")
b.planter(7, 7, 2, 4, "oak_trapdoor", ["cherry_sapling", "pink_tulip", "flowering_azalea", "cherry_sapling"], shelf=ROOF)
b.fill(7, FLOOR, 1, 10, FLOOR, 1, "oak_planks")

# ---- grand stair with stepped cheeks, lanterns on the lowest pair
b.stairway(1, 3, 1, 7, 6, WALL)
for i, z in enumerate(range(7, 1, -1)):
    for x in (0, 4):
        top = 1+i//2*2
        b.fill(x, -1, z, x, top, z, POST+"[axis=y]")
        if i % 2: b.set(x, top+1, z, "oak_planks")
for x in (0, 4): b.set(x, 2, 7, "lantern")
b.fill(1, 1, 2, 3, 5, 2, WALL); b.fill(1, FLOOR, 2, 3, FLOOR, 2, WALL); b.fill(0, 1, 1, 4, 5, 1, WALL)

# ---- cellar door under the window
b.air(8, 1, 0, 8, 2, 0); b.door(8, 1, 0, "spruce"); b.fill(7, 3, 1, 9, 3, 1, "stone_brick_stairs[facing=north,half=top]")
b.set(10, 3, 1, "lantern[hanging=true]"); b.set(10, 4, 1, "cobblestone_wall"); b.set(10, 5, 1, "cobblestone_wall")

# ---- porch on stilts to the east
b.fill(12, FLOOR, -8, 16, FLOOR, 0, "cherry_slab[type=top]")
b.fill(12, FLOOR, 1, 16, FLOOR, 1, "stripped_oak_log[axis=x]"); b.fill(12, FLOOR, -9, 16, FLOOR, -9, "stripped_oak_log[axis=x]")
b.fill(16, FLOOR, -8, 16, FLOOR, 0, "stripped_oak_log[axis=z]")
for z in (1, -4, -9):
    b.post(16, z, -5, 5, POST); b.set(16, FLOOR, z, "stripped_spruce_log[axis=y]"); b.set(16, lie(16, z)+1, z, "stripped_spruce_log[axis=y]")
    b.set(16, 7, z, "oak_planks"); b.fill(16, 8, z, 16, 10, z, "oak_fence"); b.set(16, 11, z, "stripped_oak_log[axis=z]")
    b.set(15, 5, z, "oak_stairs[facing=east,half=top]")
b.fill(16, 11, -9, 16, 11, 1, "stripped_oak_log[axis=z]")
for z in (*range(-8, -4), *range(-3, 1)): b.set(16, 7, z, "cherry_fence")
for z in (1, -9):
    for x in (12, 13, 14, 15): b.set(x, 7, z, "cherry_fence")
b.lamp(14, 11, 1, drop=1); b.lamp(14, 11, -8, drop=1)
b.frame(11, 0, 0, "east").door(2, 7, 0, "cherry")
b.chair(13, 7, -7, "cherry", "south", arms="cherry_trapdoor"); b.set(15, 7, -7, "barrel[facing=up]"); b.set(15, 8, -7, "potted_cherry_sapling")
b.set(15, 7, 0, "composter"); b.set(15, 8, 0, "potted_flowering_azalea_bush")

# ---- side and back windows through turned frames: x runs right along the wall
west = b.frame(0, 0, 0, "west")
west.window(-4, 8, 2, 2, sill="cherry_planks", lintel=ROOF, shutters="cherry_trapdoor")
east = b.frame(11, 0, 0, "east")
east.window(8, 8, 2, 2, sill="cherry_planks", shutters="cherry_trapdoor")
back = b.frame(0, 0, -11, "north")
back.window(-6, 8, 2, 2, sill="cherry_planks", lintel=ROOF, box=("oak_trapdoor", ["pink_tulip", "oxeye_daisy"]))
back.window(-3, 8, 2, 2, sill="cherry_planks", lintel=ROOF, shutters="cherry_trapdoor")
back.window(-10, 8, 2, 2, sill="cherry_planks", lintel=ROOF, shutters="cherry_trapdoor")
back.window(-8, 12, 3, 2)
back.window(-9, 2, 3, 1, glass="iron_bars")

# ---- chimney up the west wall
b.fill(-2, 0, -9, -1, 8, -7, BASE); b.fill(-1, 9, -8, -1, 16, -8, Mix(stone_bricks=3, cracked_stone_bricks=1, andesite=1))
for z, f in ((-9, "south"), (-7, "north")): b.set(-1, 9, z, f"stone_brick_stairs[facing={f}]"); b.set(-2, 9, z, "stone_brick_slab")
b.set(-2, 9, -8, "stone_brick_stairs[facing=east]")
for f, x, z in (("east", -2, -8), ("west", 0, -8), ("south", -1, -9), ("north", -1, -7)): b.set(x, 16, z, f"stone_brick_stairs[facing={f},half=top]")
b.set(-1, 16, -8, "bricks"); b.set(-1, 17, -8, "campfire[lit=true]")
for d, x, z in (("west", -2, -8), ("east", 0, -8), ("north", -1, -9), ("south", -1, -7)): b.set(x, 17, z, f"spruce_trapdoor[facing={d},open=true,half=bottom]")

# ==== main room: x 1..10, z -10..-2, feet at y 7. Hearth and sofa west, kitchen under the loft, table in the window bay
fire = b.frame(1, 0, -8, "east")
fire.fireplace(0, 7, 0, ROOF, "oak", height=3)
b.rug(3, -9, 4, -7, 7, "pink"); b.set(2, 7, -10, "white_carpet")
b.chair(5, 7, -8, "cherry", "west"); b.chair(5, 7, -7, "cherry", "west")
b.set(5, 7, -6, "barrel[facing=up]"); b.set(5, 8, -6, "potted_pink_tulip"); b.set(5, 7, -9, "cherry_trapdoor[facing=north,open=true]")
b.fill(1, 7, -10, 1, 8, -10, "bookshelf"); b.set(1, 9, -10, "potted_fern"); b.set(2, 7, -10, "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_1_occupied=true,slot_3_occupied=true,slot_5_occupied=true]")
b.set(3, 7, -10, "chest[facing=south]"); b.set(4, 7, -10, "bookshelf"); b.set(4, 8, -10, "bookshelf"); b.set(4, 9, -10, "potted_azalea_bush")
# entrance: runner, coat corner, window shelf
b.fill(2, 7, -5, 2, 7, -2, "white_carpet"); b.fill(2, 7, -4, 2, 7, -3, "pink_carpet")
b.set(1, 7, -2, "decorated_pot"); b.set(1, 7, -3, "cherry_slab[type=top]"); b.set(1, 7, -4, "cherry_slab[type=top]"); b.set(1, 8, -4, "potted_cherry_sapling")
b.set(1, 7, -5, "bookshelf"); b.set(1, 8, -5, "bookshelf"); b.set(1, 9, -5, "lantern")
b.set(4, 7, -2, "barrel[facing=up]"); b.set(4, 8, -2, "potted_flowering_azalea_bush")
# dining in the window bay
b.table(7, -4, 8, -3, 7, "cherry", top="white_carpet"); b.set(8, 8, -3, "candle[candles=3,lit=true]"); b.set(7, 8, -4, "potted_oxeye_daisy")
b.chair(6, 7, -4, "oak", "east"); b.chair(6, 7, -3, "oak", "east"); b.chair(7, 7, -2, "oak", "north"); b.chair(8, 7, -2, "oak", "north")
# kitchen
k = b.frame(0, 0, -10, "south")
k.counter(6, 10, 7, 0, "barrel[facing=south]", "cherry_planks", {1: "smoker[facing=south,lit=true]", 3: "water_cauldron[level=3]"})
k.shelf(7, 8, 9, 0, "spruce_trapdoor"); k.set(8, 8, 0, "potted_red_mushroom"); k.set(6, 8, 0, "candle[candles=2,lit=true]"); k.set(10, 8, 0, "potted_fern")
b.set(10, 7, -9, "barrel[facing=up]"); b.set(10, 8, -9, "cake"); b.set(10, 7, -8, "crafting_table")
# loft floor on joists, stair along the east wall with books under it
b.fill(1, 10, -10, 10, 10, -6, "cherry_slab[type=top]"); b.beams(1, 10, -10, -6, 10, "stripped_oak_log", step=3)
b.fill(1, 10, -6, 9, 10, -6, "stripped_oak_log[axis=x]")
b.air(10, 10, -6, 10, 10, -6)
for i in range(3): b.set(10, 7+i, -4-i, "cherry_stairs[facing=north]"); b.fill(10, 7, -4-i, 10, 6+i, -4-i, "bookshelf" if i else None)
b.set(10, 10, -7, "cherry_stairs[facing=north]")
for x in range(1, 10): b.set(x, 11, -6, "cherry_fence")
for x in (3, 9): b.set(x, 9, -6, "cave_vines[berries=true]")
b.lamp(4, 9, -8, drop=0); b.lamp(7, 9, -7, drop=0); b.lamp(7, 14, -3, drop=2); b.lamp(2, 11, -3, drop=1)

# ==== loft: feet at y 11, low storage where the roof comes down
b.bed(6, 11, -9, "pink", "west"); b.bed(6, 11, -8, "pink", "west")
b.set(4, 11, -10, "bookshelf"); b.set(4, 12, -10, "lantern"); b.set(5, 11, -10, "cherry_slab[type=top]"); b.set(5, 12, -10, "potted_pink_tulip"); b.set(4, 11, -7, "barrel[facing=up]"); b.set(4, 12, -7, "candle[candles=3,lit=true]")
for z in range(-10, -6): b.set(1, 11, z, "barrel[facing=east]"); b.set(2, 11, z, "chest[facing=east]" if z % 2 else "bookshelf")
b.set(7, 11, -9, "cherry_trapdoor[facing=east,open=true]"); b.set(7, 11, -8, "cherry_trapdoor[facing=east,open=true]")
b.rug(8, -9, 9, -7, 11, "white"); b.set(8, 11, -8, "pink_carpet")
b.set(9, 11, -10, "lectern[facing=south]"); b.set(10, 11, -10, "bookshelf"); b.set(10, 12, -10, "potted_cherry_sapling"); b.set(8, 11, -10, "cherry_stairs[facing=east]"); b.set(10, 11, -9, "chest[facing=west]")
b.lamp(7, 14, -8, drop=1); b.set(9, 11, -6, "cherry_fence"); b.set(5, 12, -6, "lantern")

# ==== cellar: feet at y 1. Casks west, workbench east, crates round the pillars
b.beams(1, 10, -10, -1, 5, "stripped_oak_log", step=3)
for x, z in ((4, -5), (7, -5)):
    b.post(x, z, 1, 4, "oak_log", foot="stone_bricks")
    for f, dx, dz in (("west", 1, 0), ("east", -1, 0), ("south", 0, -1), ("north", 0, 1)): b.set(x+dx, 4, z+dz, f"oak_stairs[facing={f},half=top]")
for z in range(-10, -1):
    rack = z in (-10, -6, -2)
    for y in (1, 3): b.set(1, y, z, "stripped_spruce_log[axis=y]" if rack else "barrel[facing=east]")
    b.set(1, 2, z, "stripped_spruce_log[axis=y]" if rack else "spruce_slab[type=bottom]"); b.set(1, 4, z, "spruce_slab[type=bottom]")
for z in (-8, -4): b.set(1, 2, z, "potted_brown_mushroom"); b.set(1, 2, z, "spruce_slab[type=top]")
for i, w in enumerate(("smithing_table", "crafting_table", "spruce_stairs[facing=east,half=top]", "stonecutter[facing=west]", "spruce_stairs[facing=east,half=top]", "chest[facing=west]", "barrel[facing=up]")): b.set(10, 1, -9+i, w)
b.set(10, 2, -9, "lantern"); b.set(10, 2, -7, "potted_fern"); b.set(10, 2, -5, "candle[candles=2,lit=true]"); b.set(10, 2, -3, "potted_dead_bush")
for z in (-8, -6, -4): b.set(10, 3, z, "spruce_trapdoor[facing=west,open=false,half=top]"); b.set(10, 4, z, "lantern" if z == -6 else "potted_red_mushroom")
for i, w in enumerate(("barrel[facing=south]", "barrel[facing=up]", "composter[level=5]", "chest[facing=south]", "hay_block[axis=x]", "hay_block[axis=y]")): b.set(3+i, 1, -10, w)
b.set(3, 2, -10, "barrel[facing=south]"); b.set(4, 2, -10, "spruce_trapdoor[half=bottom]"); b.set(7, 2, -10, "hay_block[axis=z]"); b.set(8, 2, -10, "lantern")
for x, y, z, w in ((5, 1, -5, "barrel[facing=up]"), (6, 1, -5, "hay_block[axis=y]"), (5, 2, -5, "spruce_trapdoor[half=bottom]"), (6, 1, -6, "barrel[facing=east]"), (5, 1, -6, "spruce_slab[type=bottom]"), (4, 1, -6, "cauldron"),
                   (4, 1, -4, "barrel[facing=up]"), (4, 2, -4, "lantern"), (3, 1, -5, "spruce_slab[type=bottom]"), (7, 1, -6, "composter"), (2, 1, -1, "decorated_pot"), (3, 1, -1, "barrel[facing=up]"), (3, 2, -1, "barrel[facing=north]"), (4, 1, -1, "barrel[facing=north]"), (5, 1, -1, "hay_block[axis=x]"), (10, 1, -1, "decorated_pot")): b.set(x, y, z, w)
for z in (-4, -3, -2): b.set(8, 1, z, "brown_carpet"); b.set(7, 1, z, "brown_carpet")
b.lamp(4, 4, -2, drop=0); b.lamp(7, 4, -8, drop=0); b.lamp(7, 4, -2, drop=0)

# ---- growth: leaves spill over the roof beside the ridge
for x, y, z, r, leaf in ((8, 16, 1, 1.6, "flowering_azalea_leaves"), (10, 15, 2, 1.5, "azalea_leaves"), (7, 17, 0, 1.3, "cherry_leaves"), (11, 15, 0, 1.4, "cherry_leaves"), (13, 13, 1, 1.2, "azalea_leaves")):
    b.blob(x, y, z, r, r*.8, r, leaf, seed=x)
for x, y, z, n in ((8, 14, 3, 2), (9, 14, 3, 3), (11, 13, 3, 2)): b.fill(x, y, z, x, y-n+1, z, "azalea_leaves")
for y in range(7, 10): b.set(-1, y, 0, "azalea_leaves")
b.blob(6, 1, 4, 1.3, 1.3, 1.5, "azalea_leaves", seed=4); b.set(5, 1, 6, "azalea"); b.set(-1, 1, 5, "flowering_azalea"); b.blob(-1, 1, 3, 1.1, 1.1, 1.2, "flowering_azalea_leaves")

# ---- the slope with worn paths to both doors, a cherry tree and drifts of petals
PATH = Mix(dirt_path=5, coarse_dirt=1, gravel=1, scale=2., jitter=.5)
def ground(x, y, z):
    to_stair = z > 7 and abs(x-2-cloud(x, 0, z, 6, 2)*2*(z-8)*.2) < 1.9
    to_cellar = 0 < z < 10 and abs(x-8.3+z*.12) < 1.2 or 8 < z < 11 and 2 < x < 9
    return PATH(x, y, z) if to_stair or to_cellar else "grass_block"
b.land(-15, -22, 26, 17, lie, top=ground)
with b.scenery():
    trunk = "cherry_log[axis=y]"
    b.fill(-10, 0, 1, -9, 4, 2, trunk); b.fill(-10, 5, 1, -10, 8, 2, trunk); b.fill(-9, 5, 2, -9, 7, 3, trunk)
    b.fill(-14, 8, 1, -11, 8, 1, "cherry_log[axis=x]"); b.fill(-9, 8, 4, -9, 8, 8, "cherry_log[axis=z]")
    for x, z in ((-11, 1), (-8, 2), (-10, 3), (-9, 0)): b.set(x, 1, z, "cherry_wood")
    for x, y, z, r in ((-13, 10, 0, 4.6), (-9, 12, 0, 4.8), (-8, 11, 7, 4.8), (-13, 10, 6, 4), (-7, 10, -5, 3.6)):
        b.blob(x, y, z, r, r*.62, r, "cherry_leaves", seed=x+z+40)
        for i in range(12):  # curtains hanging from the rim
            a, c = int(x+(noise(i, 1, x)-.5)*2*r), int(z+(noise(i, 2, z)-.5)*2*r)
            low = min((y+j for j in range(-4, 4) if b.name_at((a, y+j, c)) == "cherry_leaves"), default=None)
            if low: b.fill(a, low-1-i % 3, c, a, low-1, c, "cherry_leaves")
b.meadow(Mix({"pink_petals[flower_amount=4]": 4, "pink_petals[flower_amount=2]": 4, "grass": 3, "oxeye_daisy": 1, "pink_tulip": 1}, scale=3., jitter=.6), density=.3)

if __name__ == "__main__":
    q = sys.argv[1] if len(sys.argv) > 1 else "draft"
    show(b, quality=q, biome="cherry", sun=(30, 36), ground=-6, extra={
        "hero": dict(pos=[10.5, 4.6, 19.5], yaw=160, pitch=-7, fov=78),
        "hall": eye(6, 7, -5, at=(1, 8, -8), fov=95), "kitchen": eye(4, 7, -4, at=(9, 8, -9), fov=95), "loft": eye(3, 11, -8, at=(10, 11, -9), fov=90), "cellar": eye(8, 1, -2, at=(2, 2, -9), fov=90)})
