"""Generates Pinnacle of Power FX + meteor textures. Usage: python gen_textures.py <assets/pinnacleofpower dir>"""
import sys, math, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

root = sys.argv[1]
fx = os.path.join(root, "textures", "fx"); os.makedirs(fx, exist_ok=True)
ent = os.path.join(root, "textures", "entity"); os.makedirs(ent, exist_ok=True)
rng = np.random.default_rng(1337)


def save_alpha(mask, path):
    """White image whose alpha is the mask (0..1)."""
    a = (np.clip(mask, 0, 1) * 255).astype(np.uint8)
    rgba = np.zeros(mask.shape + (4,), np.uint8)
    rgba[..., :3] = 255
    rgba[..., 3] = a
    Image.fromarray(rgba, "RGBA").save(path)


# ---------- Rune circle (meteor telegraph) ----------
S = 512
img = Image.new("L", (S, S), 0)
d = ImageDraw.Draw(img)
c = S / 2
def circle(r, w):
    d.ellipse([c - r, c - r, c + r, c + r], outline=255, width=w)
circle(250, 6); circle(232, 2); circle(170, 4); circle(156, 2); circle(70, 3)
# Glyph band between 232 and 170: tick marks and small runes
for i in range(48):
    a = 2 * math.pi * i / 48
    r0, r1 = (176, 226) if i % 4 == 0 else (190, 214)
    d.line([c + math.cos(a) * r0, c + math.sin(a) * r0, c + math.cos(a) * r1, c + math.sin(a) * r1], fill=255, width=3 if i % 4 == 0 else 2)
for i in range(12):  # little diamond runes
    a = 2 * math.pi * (i + 0.5) / 12
    rx, ry = c + math.cos(a) * 201, c + math.sin(a) * 201
    d.polygon([(rx, ry - 9), (rx + 6, ry), (rx, ry + 9), (rx - 6, ry)], outline=255)
# Two interlocked triangles (hexagram) inside r=156
for off in (0, math.pi):
    pts = [(c + math.cos(off + math.pi / 2 + k * 2 * math.pi / 3) * 154, c + math.sin(off + math.pi / 2 + k * 2 * math.pi / 3) * 154) for k in range(3)]
    d.polygon(pts, outline=255, width=4)
# Spokes from inner circle
for i in range(6):
    a = 2 * math.pi * i / 6 + math.pi / 6
    d.line([c + math.cos(a) * 70, c + math.sin(a) * 70, c + math.cos(a) * 154, c + math.sin(a) * 154], fill=255, width=2)
d.ellipse([c - 18, c - 18, c + 18, c + 18], outline=255, width=3)
sharp = np.asarray(img, np.float32) / 255
glow = np.asarray(img.filter(ImageFilter.GaussianBlur(6)), np.float32) / 255
save_alpha(np.clip(sharp + glow * 1.6, 0, 1), os.path.join(fx, "rune_circle.png"))

# ---------- Shock ring (soft annulus) ----------
S = 256
y, x = np.mgrid[0:S, 0:S]
r = np.hypot(x - S / 2 + 0.5, y - S / 2 + 0.5) / (S / 2)
ring = np.exp(-((r - 0.86) / 0.07) ** 2) + 0.35 * np.exp(-((r - 0.86) / 0.18) ** 2)
ring[r > 1] = 0
save_alpha(ring, os.path.join(fx, "shock_ring.png"))

# ---------- Soft radial glow (ground scorch / flash) ----------
glow = np.clip(1 - r, 0, 1) ** 2.2
save_alpha(glow, os.path.join(fx, "radial_glow.png"))

# ---------- Meteor rock + glowmask (64x64) ----------
S = 64
def fbm(n, octaves=4):
    out = np.zeros((n, n), np.float32)
    amp = 1.0
    for o in range(octaves):
        f = 2 ** (o + 2)
        g = rng.random((f + 1, f + 1)).astype(np.float32)
        gi = np.array(Image.fromarray((g * 255).astype(np.uint8)).resize((n, n), Image.BICUBIC), np.float32) / 255
        out += gi * amp
        amp *= 0.5
    return out / out.max()

base = fbm(S)
cracks_src = fbm(S, 3)
crack = np.clip(1 - np.abs(cracks_src - 0.5) * 14, 0, 1)  # thin ridges -> cracks
crack = np.where(crack > 0.35, crack, 0)
rock = np.stack([0.07 + base * 0.09, 0.09 + base * 0.13, 0.07 + base * 0.07], -1)  # basalt
hot = np.stack([0.10 + 0.58 * crack ** 2, np.ones_like(crack), 0.13 + 0.19 * crack ** 3], -1)  # emerald fissures, lime core
col = rock * (1 - crack[..., None]) + hot * crack[..., None]
rgba = np.concatenate([np.clip(col, 0, 1), np.ones((S, S, 1))], -1)
Image.fromarray((rgba * 255).astype(np.uint8), "RGBA").save(os.path.join(ent, "meteor.png"))
gm = np.zeros((S, S, 4), np.float32)
gm[..., :3] = hot
gm[..., 3] = crack
Image.fromarray((gm * 255).astype(np.uint8), "RGBA").save(os.path.join(ent, "meteor_glowmask.png"))
print("textures written")
