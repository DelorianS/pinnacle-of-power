"""Cameras and contact sheets around Render.java."""
import glob, json, math, os, pathlib, re, shutil, subprocess, tempfile
from PIL import Image, ImageDraw
from . import blocks as B

HERE = pathlib.Path(__file__).parent
OUT = B.REPO/"build/buildkit"


def java():
    """Any JDK from 17 up."""
    spots = [os.path.join(os.environ.get("JAVA_HOME", ""), "bin/java")]+sorted(glob.glob("C:/Program Files/Java/jdk-*/bin/java.exe"), reverse=True)+[shutil.which("java") or ""]
    for s in spots:
        s = s if os.path.exists(s) else s+".exe"
        if os.path.exists(s):
            v = re.search(r'version "(\d+)', subprocess.run([s, "-version"], capture_output=True, text=True).stderr)
            if v and int(v[1]) >= 17: return s
    raise SystemExit("Java 17 or later not found")


def look(yaw, pitch):
    y, p = math.radians(yaw), math.radians(pitch)
    return -math.sin(y)*math.cos(p), -math.sin(p), math.cos(y)*math.cos(p)


def aim(eye, at):
    """Minecraft yaw and pitch from one point to another."""
    d = [at[i]-eye[i] for i in range(3)]
    return math.degrees(math.atan2(-d[0], d[2])), -math.degrees(math.atan2(d[1], math.hypot(d[0], d[2])))


def orbit(box, yaw, pitch, fov=50, wide=16/9, margin=.94):
    """Camera looking along yaw, pitch that just fits the box. Yaw 180 looks north, so it sees a south front."""
    c = [(box[i]+box[i+3]+1)/2 for i in range(3)]; f = look(yaw, pitch); r = (-math.cos(math.radians(yaw)), 0, -math.sin(math.radians(yaw)))
    u = (r[1]*f[2]-r[2]*f[1], r[2]*f[0]-r[0]*f[2], r[0]*f[1]-r[1]*f[0]); t = math.tan(math.radians(fov)/2); dist = 0
    for x in (box[0], box[3]+1):
        for y in (box[1], box[4]+1):
            for z in (box[2], box[5]+1):
                v = (x-c[0], y-c[1], z-c[2]); a, b, d = (abs(sum(v[i]*k[i] for i in range(3))) if n < 2 else sum(v[i]*k[i] for i in range(3)) for n, k in enumerate((r, u, f)))
                dist = max(dist, a*margin/t-d, b*margin/t*wide-d)
    return dict(pos=[c[i]-f[i]*dist for i in range(3)], yaw=yaw, pitch=pitch, fov=fov)


def eye(x, y, z, at=None, yaw=0, pitch=8, fov=85, **more):
    """Standing view with feet on the floor cell x, y, z, looking at a point."""
    pos = [x+.5, y+1.62, z+.5]
    if at: yaw, pitch = aim(pos, [a+.5 for a in at])
    return dict(pos=pos, yaw=yaw, pitch=pitch, fov=fov, **more)


def standard(b, front="south"):
    """Two front corners, a back corner, the top, and each floor with its lid off."""
    from .critic import rooms
    box = b.bounds(terrain=False); t = {"south": 180, "west": -90, "north": 0, "east": 90}[front]
    s = {"front left": orbit(box, t+35, 12), "front right": orbit(box, t-35, 12), "back": orbit(box, t+150, 18), "front": orbit(box, t, 4)}
    levels = {}
    for q in rooms(b):
        if len(q["floor"]) < 8: continue
        for y in {p[1] for p in q["floor"]}: levels[y] = levels.get(y, 0)+sum(p[1] == y for p in q["floor"])
    keep = []
    for y in sorted(levels, key=lambda k: -levels[k]):
        if levels[y] >= 6 and all(abs(y-k) > 2 for k in keep): keep.append(y)
    for y in sorted(keep)[:3]:
        for tag, turn in (("", 25), (" reverse", 205)):
            s[f"floor y={y}{tag}"] = {**orbit((box[0], y-1, box[2], box[3], y+2, box[5]), t+turn, 52, fov=40), "clip": [box[0], box[1], box[2], box[3], y+1, box[5]], "sun_height": 70}
    return s


def render(structure, shots, folder, offset=(0, 0, 0), size=(960, 540), quality="draft", ground=None, light=None, sun=None, biome=None, sheet=True, resource_jars=()):
    """Writes one PNG per shot and sheet.png with all of them. quality: draft, good or final."""
    folder = pathlib.Path(folder); folder.mkdir(parents=True, exist_ok=True)
    ss, rays = {"draft": (2, 2), "good": (3, 4), "final": (4, 8)}[quality]; files = []
    job = dict(structure=str(structure), assets=[str(B.MOD), B.jar(), *map(str,resource_jars)], shots=[])
    if ground is not None: job["ground"] = ground+1-offset[1]
    if sun: job["sun_yaw"], job["sun_height"] = sun
    if biome == "cherry": job["grass"] = job["foliage"] = "B6DB61"
    elif biome: job["grass"], job["foliage"] = biome
    for k, s in shots.items():
        s = dict(s); s["pos"] = [s["pos"][i]-offset[i] for i in range(3)]
        if "clip" in s: s["clip"] = [v-offset[i % 3] for i, v in enumerate(s["clip"])]
        p = folder/(re.sub(r"[^a-z0-9]+", "_", k.lower())+".png"); files.append((k, p))
        job["shots"].append({"w": size[0], "h": size[1], "ss": ss, "rays": rays, **({"light": light} if light else {}), **s, "out": str(p)})
    with tempfile.TemporaryDirectory() as tmp:
        j = pathlib.Path(tmp)/"job.json"; j.write_text(json.dumps(job))
        r = subprocess.run([java(), "-Xmx4g", str(HERE/"Render.java"), str(j)], capture_output=True, text=True)
    if r.returncode: raise RuntimeError(r.stderr)
    if r.stdout.strip(): print(r.stdout.strip())
    if sheet and len(files) > 1:
        per = 2 if len(files) < 7 else 3; w = 1920//per; h = w*size[1]//size[0]
        im = Image.new("RGB", (per*w, -(-len(files)//per)*h)); d = ImageDraw.Draw(im)
        for i, (k, p) in enumerate(files):
            x, y = i%per*w, i//per*h; im.paste(Image.open(p).resize((w, h), Image.LANCZOS), (x, y))
            d.rectangle((x, y, x+8+7*len(k), y+16), fill=(0, 0, 0)); d.text((x+5, y+3), k, fill=(255, 255, 255))
        im.save(folder/"sheet.png"); print("look at", folder/"sheet.png")
    return [p for _, p in files]


def show(b, shots=None, extra=None, front="south", **how):
    """Save, critique and draw a build in one go. Everything lands in build/buildkit/<name>/."""
    from .critic import critique
    folder = OUT/b.name; path, lo = b.save(folder/f"{b.name}.nbt")
    critique(b)
    how.setdefault("ground", b.ground if b.terrain else None)
    return render(path, {**(standard(b, front) if shots is None else shots), **(extra or {})}, folder, lo, **how)
