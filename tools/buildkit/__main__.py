"""python -m buildkit <near|gradient|forms|swatch|render|critique|find|verify|install|reference> ..."""
import io, json, pathlib, shutil, subprocess, sys, zipfile
import numpy as np
from . import Build, blocks as B, critic, view

def main(a):
    if a[0] == "near":
        for n, d in B.near(a[1], int(a[2]) if len(a) > 2 else 12): print(f"{d:.3f}  grain {B.colour(n)[1]:.3f}  {n}  {' '.join(k for k in B.forms(n) if k in ('stairs','slab','wall','trapdoor'))}")
    elif a[0] == "gradient": print(*B.gradient(*a[2:], steps=int(a[1])))
    elif a[0] == "forms": print(json.dumps(B.forms(a[1]), indent=1))
    elif a[0] == "swatch": print(B.swatch(a[2:], a[1]))
    elif a[0] == "find": print(*sorted(n for n in B.every() if all(k in n for k in a[1:])))
    elif a[0] in ("render", "critique"):
        b = Build.load(a[1], pathlib.Path(a[1]).stem)
        view.show(b) if a[0] == "render" else critic.critique(b)
    elif a[0] == "install":  # <design.nbt> <world folder>, then in the world: /place template <name>
        to = pathlib.Path(a[2])
        if not (to/"level.dat").exists(): raise SystemExit(f"{to} is not a world folder")
        to = to/"generated/minecraft/structures"; to.mkdir(parents=True, exist_ok=True); shutil.copy(a[1], to)
        print(f"/place template {pathlib.Path(a[1]).stem}")
    elif a[0] == "verify":  # let the game place every design in build/buildkit; needs a minute
        out = view.OUT/"verify.txt"; out.unlink(missing_ok=True); (B.REPO/"build/buildkitWorld").mkdir(parents=True, exist_ok=True)
        log = view.OUT/"verify.log"
        with open(log, "w") as f: subprocess.run([str(B.REPO/"gradlew.bat"), "-PbuildkitTests", "runGameTestServer"], cwd=B.REPO, stdout=f, stderr=subprocess.STDOUT)
        print(out.read_text() if out.exists() else f"the game did not finish, see {log}")
    elif a[0] == "reference":  # measure the game's village houses again
        z = zipfile.ZipFile(pathlib.Path(B.jar()).with_name("client.jar")); rows = []
        for n in z.namelist():
            if "structures/village/" in n and "/houses/" in n and "zombie" not in n and n.endswith(".nbt") and not any(k in n for k in ("farm", "pen", "accessory", "meeting")):
                b = Build.load(io.BytesIO(z.read(n))); m = critic.measure(b)[0]; rs = critic.rooms(b)
                if rs: m["fittings"], m["kinds"] = rs[0]["stuff"], rs[0]["kinds"]
                rows.append(m)
        ref = {k: {f"p{q}": round(float(np.percentile([r[k] for r in rows if k in r], q)), 3) for q in (10, 25, 50, 75, 90)} for k in max(rows, key=len)}
        pathlib.Path(__file__).with_name("reference.json").write_text(json.dumps(ref, indent=1)+"\n")
        print(len(rows), "houses"); print(json.dumps(ref, indent=1))
    else: print(__doc__)

main(sys.argv[1:] or [""])
