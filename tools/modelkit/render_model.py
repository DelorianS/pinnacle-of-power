"""
tools/modelkit/render_model.py

Fast pure-Python (NumPy + Pillow) textured 3D preview renderer & structural critic for:
  1. Minecraft JSON item/block models (models/item/*.json, models/block/*.json)
  2. GeckoLib .geo.json entity models (+ optional .animation.json keyframe strips)

Usage:
  python tools/modelkit/render_model.py <model.json|model.geo.json> -o preview.png
  python tools/modelkit/render_model.py model.geo.json --texture tex.png --anim anim.json --clip walk --frames 4 -o strip.png
"""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
from typing import Any

import numpy as np
from PIL import Image, ImageDraw


ASSETS_ROOT = Path(__file__).resolve().parents[2] / "src/main/resources/assets"

# Face vertex definitions for a unit box [x0..x1, y0..y1, z0..z1]
# Each face: (name, normal, 4 corners as (xi, yi, zi) indices into (0=min, 1=max), default uv orientation)
BOX_FACES = [
    ("north", (0, 0, -1), [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)]),
    ("south", (0, 0,  1), [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)]),
    ("east",  (1, 0,  0), [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)]),
    ("west",  (-1, 0, 0), [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)]),
    ("up",    (0, 1,  0), [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)]),
    ("down",  (0, -1, 0), [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)]),
]


def rot_matrix(axis: str, deg: float) -> np.ndarray:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], dtype=np.float32)
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], dtype=np.float32)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], dtype=np.float32)


def euler_zyx_deg(rx: float, ry: float, rz: float) -> np.ndarray:
    return rot_matrix("z", rz) @ rot_matrix("y", ry) @ rot_matrix("x", rx)


def resolve_texture(ref: str, textures_map: dict[str, str], model_path: Path) -> Path | None:
    seen = set()
    cur = ref
    while cur.startswith("#"):
        key = cur[1:]
        if key in seen or key not in textures_map:
            return None
        seen.add(key)
        cur = textures_map[key]
    if ":" in cur:
        ns, rel = cur.split(":", 1)
    else:
        ns, rel = "minecraft", cur
    cand = ASSETS_ROOT / ns / "textures" / f"{rel}.png"
    if cand.is_file():
        return cand
    local = model_path.parent / f"{Path(rel).name}.png"
    return local if local.is_file() else None


def load_texture_array(path: Path | None) -> np.ndarray:
    if path is not None and path.is_file():
        img = Image.open(path).convert("RGBA")
        return np.asarray(img, dtype=np.float32) / 255.0
    # Magenta/black fallback checkerboard
    arr = np.zeros((16, 16, 4), dtype=np.float32)
    arr[..., 3] = 1.0
    for y in range(16):
        for x in range(16):
            if ((x // 4) + (y // 4)) % 2 == 0:
                arr[y, x, :3] = (0.85, 0.2, 0.85)
            else:
                arr[y, x, :3] = (0.15, 0.15, 0.15)
    return arr


class Quad:
    __slots__ = ("verts", "uvs", "normal", "tex_key", "emissive")

    def __init__(self, verts: np.ndarray, uvs: np.ndarray, normal: np.ndarray, tex_key: str, emissive: bool = False):
        self.verts = verts      # (4, 3)
        self.uvs = uvs          # (4, 2) in [0..1]
        self.normal = normal    # (3,)
        self.tex_key = tex_key
        self.emissive = emissive


def load_mc_item_model(model_path: Path, texture_override: Path | None = None):
    data = json.loads(model_path.read_text(encoding="utf-8"))
    if "elements" not in data and "parent" in data:
        parent_ref = data["parent"]
        if ":" in parent_ref:
            ns, rel = parent_ref.split(":", 1)
            parent_path = ASSETS_ROOT / ns / "models" / f"{rel}.json"
            if parent_path.is_file():
                parent_data = json.loads(parent_path.read_text(encoding="utf-8"))
                merged_tex = dict(parent_data.get("textures", {}))
                merged_tex.update(data.get("textures", {}))
                parent_data["textures"] = merged_tex
                data = parent_data

    textures_map = data.get("textures", {})
    tex_cache: dict[str, np.ndarray] = {}
    issues: list[str] = []
    quads: list[Quad] = []
    aabbs: list[tuple[np.ndarray, np.ndarray]] = []

    elements = data.get("elements", [])
    for idx, el in enumerate(elements):
        p0 = np.array(el["from"], dtype=np.float32)
        p1 = np.array(el["to"], dtype=np.float32)
        size = p1 - p0
        if np.any(size < -1e-4) or np.sum(np.abs(size) > 1e-4) < 2:
            issues.append(f"Element #{idx}: degenerate size {size.tolist()}")

        rot = el.get("rotation")
        R = np.eye(3, dtype=np.float32)
        origin = np.zeros(3, dtype=np.float32)
        if rot:
            origin = np.array(rot.get("origin", [8, 8, 8]), dtype=np.float32)
            R = rot_matrix(rot["axis"], float(rot["angle"]))

        corners_all = []
        faces = el.get("faces", {})
        for fname, fnorm, corner_idx in BOX_FACES:
            if fname not in faces:
                continue
            finfo = faces[fname]
            tex_ref = finfo.get("texture", "")
            if tex_ref not in tex_cache:
                tpath = texture_override if texture_override else resolve_texture(tex_ref, textures_map, model_path)
                if tpath is None and texture_override is None:
                    issues.append(f"Missing texture for ref '{tex_ref}'")
                tex_cache[tex_ref] = load_texture_array(tpath)

            uv = finfo.get("uv", [0.0, 0.0, 16.0, 16.0])
            u0, v0, u1, v1 = [float(x) / 16.0 for x in uv]
            if min(u0, v0, u1, v1) < -0.01 or max(u0, v0, u1, v1) > 1.01:
                issues.append(f"Element #{idx} face '{fname}': UV out of [0..16] range: {uv}")

            verts = np.zeros((4, 3), dtype=np.float32)
            for ci, (xi, yi, zi) in enumerate(corner_idx):
                pt = np.array([p1[0] if xi else p0[0], p1[1] if yi else p0[1], p1[2] if zi else p0[2]], dtype=np.float32)
                verts[ci] = (pt - origin) @ R.T + origin
                corners_all.append(verts[ci])

            nvec = (np.array(fnorm, dtype=np.float32) @ R.T)
            nlen = float(np.linalg.norm(nvec))
            if nlen > 1e-5:
                nvec /= nlen

            uvs = np.array([[u0, v0], [u1, v0], [u1, v1], [u0, v1]], dtype=np.float32)
            emissive = bool(finfo.get("forge_data", {}).get("block_light", 0) >= 12)
            quads.append(Quad(verts, uvs, nvec, tex_ref, emissive))

        if corners_all:
            pts = np.stack(corners_all, axis=0)
            aabbs.append((pts.min(axis=0), pts.max(axis=0)))

    stats = {
        "kind": "minecraft_model",
        "elements": len(elements),
        "bones": 0,
        "quads": len(quads),
        "issues": issues,
        "aabbs": aabbs,
    }
    return quads, tex_cache, stats


def sample_anim_channel(channel: Any, t: float, default: tuple[float, float, float]) -> np.ndarray:
    if channel is None:
        return np.array(default, dtype=np.float32)
    if isinstance(channel, list):
        return np.array([float(v) if isinstance(v, (int, float)) else 0.0 for v in channel[:3]], dtype=np.float32)
    if isinstance(channel, dict):
        keys = sorted((float(k), v) for k, v in channel.items())
        if not keys:
            return np.array(default, dtype=np.float32)
        def vec(val):
            if isinstance(val, dict):
                val = val.get("vector", val.get("post", default))
            return np.array([float(x) if isinstance(x, (int, float)) else 0.0 for x in val[:3]], dtype=np.float32)
        if t <= keys[0][0]:
            return vec(keys[0][1])
        if t >= keys[-1][0]:
            return vec(keys[-1][1])
        for i in range(len(keys) - 1):
            t0, v0 = keys[i]
            t1, v1 = keys[i + 1]
            if t0 <= t <= t1:
                a = (t - t0) / max(1e-5, t1 - t0)
                return vec(v0) * (1.0 - a) + vec(v1) * a
    return np.array(default, dtype=np.float32)


def load_geckolib_geo(geo_path: Path, texture_override: Path | None = None,
                      anim_data: dict | None = None, clip_name: str | None = None, anim_time: float = 0.0):
    data = json.loads(geo_path.read_text(encoding="utf-8"))
    geos = data.get("minecraft:geometry", [])
    if not geos:
        raise ValueError(f"No minecraft:geometry entries found in {geo_path}")
    geo = geos[0]
    desc = geo.get("description", {})
    tw = float(desc.get("texture_width", 64))
    th = float(desc.get("texture_height", 64))

    if texture_override is None:
        stem = geo_path.name.replace(".geo.json", "")
        cand = ASSETS_ROOT / "pinnacleofpower/textures/entity" / f"{stem}.png"
        texture_override = cand if cand.is_file() else None

    tex_cache = {"main": load_texture_array(texture_override)}
    issues: list[str] = []
    if texture_override is None:
        issues.append("No matching entity texture found (pass --texture <path>)")

    bones_list = geo.get("bones", [])
    bones_by_name = {b["name"]: b for b in bones_list}
    clip_bones = {}
    if anim_data and clip_name:
        clip = anim_data.get("animations", {}).get(clip_name, {})
        clip_bones = clip.get("bones", {})

    # Compute hierarchical world transform (R, t) for each bone
    world_xform: dict[str, tuple[np.ndarray, np.ndarray]] = {}

    def get_bone_xform(name: str) -> tuple[np.ndarray, np.ndarray]:
        if name in world_xform:
            return world_xform[name]
        b = bones_by_name[name]
        pivot = np.array(b.get("pivot", [0, 0, 0]), dtype=np.float32)
        rot = np.array(b.get("rotation", [0, 0, 0]), dtype=np.float32)
        pos = np.zeros(3, dtype=np.float32)
        if name in clip_bones:
            cb = clip_bones[name]
            rot = rot + sample_anim_channel(cb.get("rotation"), anim_time, (0, 0, 0))
            pos = pos + sample_anim_channel(cb.get("position"), anim_time, (0, 0, 0))
        R_loc = euler_zyx_deg(-rot[0], -rot[1], rot[2])
        # Local transform around pivot: p' = (p - pivot) @ R_loc.T + pivot + pos
        t_loc = pivot + pos - pivot @ R_loc.T
        parent = b.get("parent")
        if parent and parent in bones_by_name:
            R_par, t_par = get_bone_xform(parent)
            R_w = R_par @ R_loc
            t_w = t_loc @ R_par.T + t_par
        else:
            R_w, t_w = R_loc, t_loc
        world_xform[name] = (R_w, t_w)
        return R_w, t_w

    quads: list[Quad] = []
    aabbs: list[tuple[np.ndarray, np.ndarray]] = []
    cube_count = 0

    for b in bones_list:
        R_w, t_w = get_bone_xform(b["name"])
        for c in b.get("cubes", []):
            cube_count += 1
            orig = np.array(c["origin"], dtype=np.float32)
            size = np.array(c["size"], dtype=np.float32)
            inflate = float(c.get("inflate", 0.0))
            p0 = orig - inflate
            p1 = orig + size + inflate
            dx, dy, dz = size[0], size[1], size[2]

            c_rot = c.get("rotation")
            c_piv = np.array(c.get("pivot", b.get("pivot", [0, 0, 0])), dtype=np.float32)
            R_c = euler_zyx_deg(-c_rot[0], -c_rot[1], c_rot[2]) if c_rot else np.eye(3, dtype=np.float32)

            uv_spec = c.get("uv", [0, 0])
            if isinstance(uv_spec, list):
                u, v = float(uv_spec[0]), float(uv_spec[1])
                face_uvs = {
                    "north": (u + dz, v + dz, u + dz + dx, v + dz + dy),
                    "south": (u + dz + dx + dz, v + dz, u + dz + dx + dz + dx, v + dz + dy),
                    "east":  (u, v + dz, u + dz, v + dz + dy),
                    "west":  (u + dz + dx, v + dz, u + dz + dx + dz, v + dz + dy),
                    "up":    (u + dz, v, u + dz + dx, v + dz),
                    "down":  (u + dz + dx, v, u + dz + dx + dx, v + dz),
                }
            else:
                face_uvs = {}
                for fn, fd in uv_spec.items():
                    fu, fv = fd["uv"]
                    fs = fd["uv_size"]
                    face_uvs[fn] = (fu, fv, fu + fs[0], fv + fs[1])

            corners_all = []
            for fname, fnorm, corner_idx in BOX_FACES:
                if fname not in face_uvs:
                    continue
                u0, v0, u1, v1 = face_uvs[fname]
                verts = np.zeros((4, 3), dtype=np.float32)
                for ci, (xi, yi, zi) in enumerate(corner_idx):
                    pt = np.array([p1[0] if xi else p0[0], p1[1] if yi else p0[1], p1[2] if zi else p0[2]], dtype=np.float32)
                    pt = (pt - c_piv) @ R_c.T + c_piv
                    verts[ci] = pt @ R_w.T + t_w
                    corners_all.append(verts[ci])
                nvec = (np.array(fnorm, dtype=np.float32) @ R_c.T) @ R_w.T
                nlen = float(np.linalg.norm(nvec))
                if nlen > 1e-5:
                    nvec /= nlen
                uvs = np.array([[u0 / tw, v0 / th], [u1 / tw, v0 / th], [u1 / tw, v1 / th], [u0 / tw, v1 / th]], dtype=np.float32)
                quads.append(Quad(verts, uvs, nvec, "main", False))

            if corners_all:
                pts = np.stack(corners_all, axis=0)
                aabbs.append((pts.min(axis=0), pts.max(axis=0)))

    stats = {
        "kind": "geckolib_geo",
        "elements": cube_count,
        "bones": len(bones_list),
        "quads": len(quads),
        "issues": issues,
        "aabbs": aabbs,
    }
    return quads, tex_cache, stats


def check_connectivity(aabbs: list[tuple[np.ndarray, np.ndarray]], tol: float = 0.35) -> int:
    """Count connected components of bounding boxes (flags floating/disconnected parts)."""
    n = len(aabbs)
    if n <= 1:
        return n
    parent = list(range(n))

    def find(x):
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    for i in range(n):
        a0, a1 = aabbs[i]
        for j in range(i + 1, n):
            b0, b1 = aabbs[j]
            if np.all(a0 - tol <= b1) and np.all(b0 - tol <= a1):
                ri, rj = find(i), find(j)
                if ri != rj:
                    parent[ri] = rj
    return len({find(i) for i in range(n)})


def rasterize_view(quads: list[Quad], tex_cache: dict[str, np.ndarray],
                   yaw_deg: float, pitch_deg: float, size: int = 384) -> Image.Image:
    # Subtle studio gradient backdrop
    yy = np.linspace(0.0, 1.0, size, dtype=np.float32)[:, None]
    bg = np.zeros((size, size, 3), dtype=np.float32)
    bg[..., 0] = 0.11 + 0.05 * (1.0 - yy)
    bg[..., 1] = 0.13 + 0.06 * (1.0 - yy)
    bg[..., 2] = 0.17 + 0.07 * (1.0 - yy)
    zbuf = np.full((size, size), -1e9, dtype=np.float32)

    if not quads:
        return Image.fromarray((bg * 255).astype(np.uint8), "RGB")

    all_v = np.concatenate([q.verts for q in quads], axis=0)
    center = 0.5 * (all_v.min(axis=0) + all_v.max(axis=0))
    span = float(np.linalg.norm(all_v.max(axis=0) - all_v.min(axis=0)))
    scale = (size * 0.72) / max(1e-3, span)

    R_cam = rot_matrix("x", pitch_deg) @ rot_matrix("y", yaw_deg)
    key_light = np.array([0.45, 0.75, 0.48], dtype=np.float32)
    key_light /= np.linalg.norm(key_light)
    rim_light = np.array([-0.55, 0.35, -0.75], dtype=np.float32)
    rim_light /= np.linalg.norm(rim_light)

    for q in quads:
        tex = tex_cache[q.tex_key]
        th, tw = tex.shape[0], tex.shape[1]
        vc = (q.verts - center) @ R_cam.T
        nc = q.normal @ R_cam.T
        if nc[2] < -0.05:
            continue

        sx = vc[:, 0] * scale + size * 0.5
        sy = -vc[:, 1] * scale + size * 0.5
        sz = vc[:, 2]

        if q.emissive:
            shade = 1.0
        else:
            ndotl = max(0.0, float(np.dot(nc, key_light)))
            rim = max(0.0, float(np.dot(nc, rim_light))) * 0.25
            shade = 0.32 + 0.68 * ndotl + rim

        for tri in ((0, 1, 2), (0, 2, 3)):
            i0, i1, i2 = tri
            x0, y0, z0, u0, v0 = sx[i0], sy[i0], sz[i0], q.uvs[i0, 0], q.uvs[i0, 1]
            x1, y1, z1, u1, v1 = sx[i1], sy[i1], sz[i1], q.uvs[i1, 0], q.uvs[i1, 1]
            x2, y2, z2, u2, v2 = sx[i2], sy[i2], sz[i2], q.uvs[i2, 0], q.uvs[i2, 1]

            minx = max(0, int(math.floor(min(x0, x1, x2))))
            maxx = min(size - 1, int(math.ceil(max(x0, x1, x2))))
            miny = max(0, int(math.floor(min(y0, y1, y2))))
            maxy = min(size - 1, int(math.ceil(max(y0, y1, y2))))
            if minx > maxx or miny > maxy:
                continue

            denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(denom) < 1e-5:
                continue
            inv_d = 1.0 / denom

            px = np.arange(minx, maxx + 1, dtype=np.float32)[None, :] + 0.5
            py = np.arange(miny, maxy + 1, dtype=np.float32)[:, None] + 0.5
            w0 = ((y1 - y2) * (px - x2) + (x2 - x1) * (py - y2)) * inv_d
            w1 = ((y2 - y0) * (px - x2) + (x0 - x2) * (py - y2)) * inv_d
            w2 = 1.0 - w0 - w1

            inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not np.any(inside):
                continue

            z_interp = w0 * z0 + w1 * z1 + w2 * z2
            sub_z = zbuf[miny:maxy + 1, minx:maxx + 1]
            mask = inside & (z_interp > sub_z)
            if not np.any(mask):
                continue

            u_interp = np.clip((w0 * u0 + w1 * u1 + w2 * u2)[mask], 0.0, 0.9999)
            v_interp = np.clip((w0 * v0 + w1 * v1 + w2 * v2)[mask], 0.0, 0.9999)
            tx = (u_interp * tw).astype(np.int32)
            ty = (v_interp * th).astype(np.int32)
            rgba = tex[ty, tx]
            alpha_ok = rgba[:, 3] > 0.1
            if not np.any(alpha_ok):
                continue

            ys, xs = np.nonzero(mask)
            ys = ys[alpha_ok] + miny
            xs = xs[alpha_ok] + minx
            zbuf[ys, xs] = z_interp[mask][alpha_ok]
            bg[ys, xs] = np.clip(rgba[alpha_ok, :3] * shade, 0.0, 1.0)

    return Image.fromarray((np.clip(bg, 0.0, 1.0) * 255.0).astype(np.uint8), "RGB")


def main():
    parser = argparse.ArgumentParser(description="Render textured 3D previews & run structural checks for Minecraft/GeckoLib models.")
    parser.add_argument("model", type=Path, help="Path to .json item/block model or .geo.json GeckoLib model")
    parser.add_argument("-o", "--out", type=Path, required=True, help="Output PNG path")
    parser.add_argument("--texture", type=Path, default=None, help="Optional texture PNG override")
    parser.add_argument("--anim", type=Path, default=None, help="Optional GeckoLib .animation.json file")
    parser.add_argument("--clip", type=str, default=None, help="Animation clip name inside --anim")
    parser.add_argument("--frames", type=int, default=4, help="Number of frames when rendering an animation strip")
    parser.add_argument("--tile", type=int, default=384, help="Tile resolution per view")
    args = parser.parse_args()

    is_geo = args.model.name.endswith(".geo.json")
    anim_data = json.loads(args.anim.read_text(encoding="utf-8")) if args.anim else None

    if is_geo and anim_data and args.clip:
        clip = anim_data.get("animations", {}).get(args.clip, {})
        length = float(clip.get("animation_length", 1.0))
        frames = max(2, args.frames)
        sheet = Image.new("RGB", (args.tile * frames, args.tile + 28), (20, 23, 30))
        draw = ImageDraw.Draw(sheet)
        stats = None
        for i in range(frames):
            t = length * (i / max(1, frames - 1))
            quads, tex_cache, stats = load_geckolib_geo(args.model, args.texture, anim_data, args.clip, t)
            img = rasterize_view(quads, tex_cache, yaw_deg=35, pitch_deg=18, size=args.tile)
            sheet.paste(img, (i * args.tile, 0))
            draw.text((i * args.tile + 10, 8), f"{args.clip}  t={t:.2f}s", fill=(215, 230, 245))
    else:
        if is_geo:
            quads, tex_cache, stats = load_geckolib_geo(args.model, args.texture)
        else:
            quads, tex_cache, stats = load_mc_item_model(args.model, args.texture)

        views = [
            ("3/4 Hero", 42, 20),
            ("Side Profile", 90, 6),
            ("Front", 0, 8),
            ("3/4 Rear", -138, 22),
        ]
        sheet = Image.new("RGB", (args.tile * 2, args.tile * 2 + 28), (20, 23, 30))
        draw = ImageDraw.Draw(sheet)
        for idx, (label, yaw, pitch) in enumerate(views):
            img = rasterize_view(quads, tex_cache, yaw_deg=yaw, pitch_deg=pitch, size=args.tile)
            gx, gy = (idx % 2) * args.tile, (idx // 2) * args.tile
            sheet.paste(img, (gx, gy))
            draw.text((gx + 10, gy + 8), label, fill=(215, 230, 245))

    comps = check_connectivity(stats["aabbs"])
    if comps > 1:
        stats["issues"].append(f"Model has {comps} disconnected bounding-box groups (check for floating parts)")

    all_pts = np.concatenate([q.verts for q in quads], axis=0) if quads else np.zeros((1, 3))
    dims = (all_pts.max(axis=0) - all_pts.min(axis=0)) / 16.0
    summary = (
        f"{args.model.name} | {stats['kind']} | parts={stats['elements']} bones={stats['bones']} "
        f"quads={stats['quads']} | size={dims[0]:.2f}x{dims[1]:.2f}x{dims[2]:.2f}b | issues={len(stats['issues'])}"
    )
    draw.text((10, sheet.height - 20), summary, fill=(175, 210, 235))

    args.out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(args.out)
    print(summary)
    for issue in stats["issues"]:
        print("  [WARN]", issue)


if __name__ == "__main__":
    main()
