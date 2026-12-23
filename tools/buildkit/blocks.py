"""What 1.20.1 blocks exist, what shapes they come in and what colour they are, read from the game's own assets."""
import functools, glob, io, json, os, pathlib, zipfile
import numpy as np
from PIL import Image, ImageDraw

REPO = pathlib.Path(__file__).resolve().parents[2]
MOD = REPO/"src/main/resources/assets"


@functools.lru_cache(None)
def jar():
    home = pathlib.Path.home()
    spots = [os.environ.get("BUILDKIT_JAR", ""),
             *glob.glob(str(home/".gradle/caches/forge_gradle/minecraft_repo/versions/1.20.1/client-extra.jar")),
             *glob.glob(os.path.join(os.environ.get("APPDATA", ""), ".minecraft/versions/1.20.1/1.20.1.jar"))]
    for s in spots:
        if s and os.path.exists(s): return s
    raise SystemExit("No 1.20.1 assets. Run gradlew build once, or set BUILDKIT_JAR to a 1.20.1 client jar.")


@functools.lru_cache(None)
def _zip(): return zipfile.ZipFile(jar())


def split(name):
    return name.split(":", 1) if ":" in name else ("minecraft", name)


_extra = []


def add_jar(path):
    """Register a mod's blockstates and textures before inspecting a design."""
    archive = zipfile.ZipFile(path)
    _extra.append(archive)
    for item in archive.namelist():
        parts = item.split('/')
        if len(parts)==4 and parts[0]=='assets' and parts[2]=='blockstates' and item.endswith('.json'):
            every().add(parts[1]+':'+parts[3][:-5])


def asset(kind, name, ext):
    ns, path = split(name)
    own = MOD/ns/kind/(path+ext)
    if own.exists(): return own.read_bytes()
    for archive in (_zip(), *_extra):
        try: return archive.read(f"assets/{ns}/{kind}/{path}{ext}")
        except KeyError: pass
    return None


@functools.lru_cache(None)
def every():
    names = {n[len("assets/minecraft/blockstates/"):-5] for n in _zip().namelist() if n.startswith("assets/minecraft/blockstates/")}
    return names | {"pinnacleofpower:"+p.stem for p in (MOD/"pinnacleofpower/blockstates").glob("*.json")}


def short(name): return name.removeprefix("minecraft:")
def exists(name): return short(name) in every()


@functools.lru_cache(None)
def states(name):
    raw = asset("blockstates", name, ".json")
    return json.loads(raw) if raw else {}


@functools.lru_cache(None)
def properties(name):
    """Properties the block's models depend on, with their values."""
    out, s = {}, states(name)
    def add(k, v):
        for x in str(v).split("|"): out.setdefault(k, set()).add(x)
    for k in s.get("variants", {}):
        for kv in filter(None, k.split(",")): add(*kv.split("="))
    def walk(w):
        for k, v in w.items():
            if k in ("OR", "AND"): [walk(x) for x in v]
            else: add(k, v)
    for p in s.get("multipart", []): walk(p.get("when", {}))
    if "multipart" in s:
        for v in out.values(): v |= {"none"} if v & {"low", "tall"} else {"false", "true"} if v & {"false", "true"} else set()
    return out


@functools.lru_cache(None)
def model(name):
    """(textures, elements) with parents folded in."""
    tex, elements = {}, None
    while name and "builtin" not in name:
        raw = asset("models", name, ".json")
        if not raw: break
        m = json.loads(raw)
        for k, v in m.get("textures", {}).items(): tex.setdefault(k, v)
        if elements is None: elements = m.get("elements")
        name = m.get("parent")
    return tex, elements or []


@functools.lru_cache(None)
def first_model(name):
    s = states(name)
    if "variants" in s:
        want = list(s["variants"].values())
        v = next((s["variants"][k] for k in s["variants"] if "axis=y" in k or "type=double" in k), want[0])
        v = v[0] if isinstance(v, list) else v
        return v["model"]
    for p in s.get("multipart", []):
        v = p["apply"]; return (v[0] if isinstance(v, list) else v)["model"]


def faces(name):
    """{side: texture} when the block is a full cube, otherwise {}."""
    m = first_model(name)
    if not m: return {}
    tex, el = model(m)
    for e in el:
        if e["from"] == [0, 0, 0] and e["to"] == [16, 16, 16] and len(e["faces"]) == 6:
            out = {}
            for side, f in e["faces"].items():
                t = f["texture"]
                while t and t.startswith("#"): t = tex.get(t[1:])
                out[side] = t
            return out
    return {}


@functools.lru_cache(None)
def cube(name): return bool(faces(name)) and not any(k in name for k in ("slab", "stairs", "trapdoor", "_door", "shulker"))
@functools.lru_cache(None)
def see_through(name): return any(k in name for k in ("glass", "leaves", "ice", "slime", "honey", "spawner", "roots", "haze_window", "viewport"))
@functools.lru_cache(None)
def solid(name): return cube(name) and not see_through(name)


@functools.lru_cache(None)
def image(tex):
    raw = asset("textures", tex, ".png")
    im = Image.open(io.BytesIO(raw)).convert("RGBA")
    return im.crop((0, 0, im.width, min(im.width, im.height)))


# ---------------------------------------------------------------- colour

def oklab(rgb):
    c = np.asarray(rgb, float)/255
    c = np.where(c <= .04045, c/12.92, ((c+.055)/1.055)**2.4)
    lms = np.cbrt(c@np.array([[.4122214708, .2119034982, .0883024619], [.5363325363, .6806995451, .2817188376], [.0514459929, .1073969566, .6299787005]]))
    return lms@np.array([[.2104542553, 1.9779984951, .0259040371], [.793617785, -2.428592205, .7827717662], [-.0040720468, .4505937099, -.808675766]])


TINTS = {"grass_block": (145, 189, 89), "leaves": (119, 171, 47), "birch_leaves": (128, 167, 85), "spruce_leaves": (97, 153, 97)}


@functools.lru_cache(None)
def colour(name, side="north"):
    """(oklab mean, grain). Grain is how busy the texture is; calm walls sit below about .06, cobblestone is .10."""
    t = faces(name).get(side)
    if not t: return None
    px = np.asarray(image(t), float).reshape(-1, 4)
    px = px[px[:, 3] > 25][:, :3]
    if "leaves" in name and not any(k in name for k in ("cherry", "azalea")):
        px = px*np.array(TINTS.get(name, TINTS["leaves"]))/255
    if name == "grass_block" and side == "up": px = px*np.array(TINTS["grass_block"])/255
    lab = oklab(px)
    return tuple(lab.mean(0)), float(np.sqrt(lab.var(0).sum()))


# Blocks nobody wants suggested for a wall.
ODD = ("ore", "command", "structure", "jigsaw", "infested", "glazed", "spawner", "tnt", "sculk", "coral", "shulker", "bookshelf", "piston",
       "observer", "dispenser", "dropper", "furnace", "smoker", "crafting", "table", "jukebox", "note_block", "target", "beehive", "bee_nest",
       "respawn", "lodestone", "barrel", "loom", "debug", "barrier", "pumpkin", "melon", "jack_o", "redstone", "frosted", "reinforced",
       "raw_", "mushroom_block", "nylium", "mycelium", "podzol", "grass_block", "dirt_path", "farmland", "suspicious", "budding", "dried_kelp",
       "cactus", "hay", "ancient", "gilded", "chain_", "powder", "composter", "cauldron", "lectern", "slime", "honey", "bedrock", "froglight",
       "sponge", "spore", "wart_block", "magma", "crying", "end_portal", "diamond", "emerald", "lapis", "gold_block", "iron_block", "coal_block",
       "netherite", "beacon", "conduit", "sea_lantern", "glowstone", "shroomlight", "light", "vault", "wet_", "snow_block", "soul_", "lamp")


@functools.lru_cache(None)
def walls():
    return [n for n in sorted(every()) if ":" not in n and solid(n) and not any(o in n for o in ODD) and colour(n)]


def distance(a, b, side="north"):
    (p, _), (q, _) = colour(a, side), colour(b, side)
    return float(np.linalg.norm((np.array(p)-np.array(q))*(1, 2, 2)))  # hue shifts show more than light shifts


def near(name, n=8, within=None):
    """Blocks closest in colour, nearest first: [(block, distance)]."""
    out = sorted(((b, distance(name, b)) for b in walls() if b != name), key=lambda x: x[1])
    return [x for x in out if within is None or x[1] <= within][:n]


def gradient(*stops, steps=5, calm=.6):
    """Blocks that walk from one stop to the next in even colour steps. `calm` is how hard busy textures are avoided."""
    out = [stops[0]]
    for a, b in zip(stops, stops[1:]):
        p, q = np.array(colour(a)[0]), np.array(colour(b)[0])
        for k in range(1, steps-1):
            goal = p+(q-p)*k/(steps-1)
            def cost(n):
                c, grain = colour(n)
                return np.linalg.norm((np.array(c)-goal)*(1, 2, 2))+calm*max(0, grain-.055)
            pick = min((n for n in walls() if n not in out and n != b), key=cost)
            out.append(pick)
        out.append(b)
    return out


# ---------------------------------------------------------------- shapes

FORMS = ("stairs", "slab", "wall", "fence", "fence_gate", "trapdoor", "door", "button", "pressure_plate", "sign", "log", "wood", "planks")


def form(name, kind):
    """The stairs, slab, wall... made of a block, or None when the game has none: form('stone_bricks','slab') -> stone_brick_slab"""
    ns, n = split(name); pre = "" if ns == "minecraft" else ns+":"
    stems = [n]
    for end in ("_planks", "_block", "_log", "_wood", "_stem", "s"):
        if n.endswith(end): stems.append(n[:-len(end)])
    if n.startswith("stripped_"): stems.append(n[9:].rsplit("_", 1)[0])
    if n == "quartz_block" or n == "quartz_bricks": stems.append("quartz")
    for s in stems:
        if exists(pre+s+"_"+kind): return pre+s+"_"+kind
    return None


def forms(name): return {k: f for k in FORMS if (f := form(name, k))}


def swatch(names, path, cell=96):
    """Tiled textures side by side, so a palette can be judged before anything is built with it."""
    names = [short(n) for n in names]
    per = min(8, max(1, len(names))); rows = -(-len(names)//per)
    im = Image.new("RGB", (per*cell, rows*(cell+26)), (28, 28, 30)); d = ImageDraw.Draw(im)
    for i, n in enumerate(names):
        x, y = i%per*cell, i//per*(cell+26)
        t = faces(n).get("north")
        if t:
            tile = image(t).resize((cell//3, cell//3), Image.NEAREST)
            for a in range(3):
                for b in range(3): im.paste(tile.convert("RGB"), (x+a*cell//3, y+b*cell//3))
        label = n.replace("_", " "); d.text((x+3, y+cell+1), label[:15], fill=(230, 230, 230)); d.text((x+3, y+cell+12), label[15:31], fill=(230, 230, 230))
    im.save(path)
    return path
