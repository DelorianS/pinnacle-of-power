"""Generates the Cosmic / God tier FX textures.

Usage: python gen_cosmic_textures.py <assets/pinnacleofpower dir>

All textures are white with the shape in alpha, tinted at render time:
  hex_reticle.png    orbital targeting reticle over a hexagon field (Starfall Lance)
  accretion_disk.png swirling, streaky annulus (Event Horizon)
  beam_flow.png      vertically tileable streak noise that scrolls along beams
  star_flare.png     four-point lens flare with a hot core
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

root = sys.argv[1]
fx = os.path.join(root, "textures", "fx")
os.makedirs(fx, exist_ok=True)
rng = np.random.default_rng(4242)


def save_alpha(mask, name):
    a = (np.clip(mask, 0, 1) * 255).astype(np.uint8)
    rgba = np.zeros(mask.shape + (4,), np.uint8)
    rgba[..., :3] = 255
    rgba[..., 3] = a
    Image.fromarray(rgba, "RGBA").save(os.path.join(fx, name))


def blur(img, r):
    return np.asarray(img.filter(ImageFilter.GaussianBlur(r)), np.float32) / 255


# ---------------------------------------------------------------- hex reticle
S = 1024
c = S / 2
img = Image.new("L", (S, S), 0)
d = ImageDraw.Draw(img)

# Hexagon field: flat-topped hexes whose brightness falls off toward the rim.
hex_r = 22
w = hex_r * 2
h = math.sqrt(3) * hex_r
for col in range(-14, 15):
    for row in range(-14, 15):
        x = c + col * w * 0.75
        y = c + row * h + (h / 2 if col % 2 else 0)
        dist = math.hypot(x - c, y - c) / (S / 2)
        if dist > 0.97:
            continue
        shade = int(255 * (0.25 + 0.55 * (1 - dist) ** 1.4))
        pts = [(x + math.cos(k * math.pi / 3) * (hex_r - 3), y + math.sin(k * math.pi / 3) * (hex_r - 3)) for k in range(6)]
        d.polygon(pts, outline=shade)
        if rng.random() < 0.12:  # some cells lit
            d.polygon(pts, fill=int(shade * 0.55))

# Circuit traces: right-angle runs ending in nodes.
for _ in range(60):
    a = rng.random() * 2 * math.pi
    r0 = 120 + rng.random() * 300
    x, y = c + math.cos(a) * r0, c + math.sin(a) * r0
    pts = [(x, y)]
    for _ in range(3):
        if rng.random() < 0.5:
            x += rng.choice([-1, 1]) * rng.integers(20, 70)
        else:
            y += rng.choice([-1, 1]) * rng.integers(20, 70)
        pts.append((x, y))
    if all(math.hypot(px - c, py - c) < S / 2 - 20 for px, py in pts):
        d.line(pts, fill=200, width=2)
        d.ellipse([x - 4, y - 4, x + 4, y + 4], fill=255)


def ring(r, wd, fill=255):
    d.ellipse([c - r, c - r, c + r, c + r], outline=fill, width=wd)


ring(500, 6)
ring(486, 2)
ring(330, 3)
ring(318, 1)
ring(150, 4)
ring(60, 3)
# Degree ticks between the outer rings
for i in range(180):
    a = 2 * math.pi * i / 180
    big = i % 15 == 0
    r0, r1 = (440, 484) if big else (462, 484) if i % 5 == 0 else (472, 484)
    d.line([c + math.cos(a) * r0, c + math.sin(a) * r0, c + math.cos(a) * r1, c + math.sin(a) * r1],
           fill=255, width=4 if big else 2)
# Segmented arc band (rotating "lock" segments)
for i in range(8):
    a0 = i * 45 + 6
    d.arc([c - 395, c - 395, c + 395, c + 395], a0, a0 + 30, fill=255, width=10)
# Crosshair spokes with gaps
for k in range(4):
    a = k * math.pi / 2 + math.pi / 4
    for r0, r1 in ((70, 140), (160, 310), (340, 430)):
        d.line([c + math.cos(a) * r0, c + math.sin(a) * r0, c + math.cos(a) * r1, c + math.sin(a) * r1], fill=255, width=3)
# Corner brackets around the core
for k in range(4):
    a = k * math.pi / 2
    bx, by = c + math.cos(a) * 205, c + math.sin(a) * 205
    d.ellipse([bx - 10, by - 10, bx + 10, by + 10], outline=255, width=3)

sharp = np.asarray(img, np.float32) / 255
save_alpha(np.clip(sharp + blur(img, 5) * 1.4 + blur(img, 18) * 0.6, 0, 1), "hex_reticle.png")

# ---------------------------------------------------------------- accretion disk
S = 512
y, x = np.mgrid[0:S, 0:S].astype(np.float32)
dx, dy = x - S / 2 + 0.5, y - S / 2 + 0.5
r = np.hypot(dx, dy) / (S / 2)
theta = np.arctan2(dy, dx)
# Logarithmic spiral streaks: brightness varies along (theta + k*log r)
spiral = theta + 3.2 * np.log(np.maximum(r, 1e-3))
streaks = np.zeros_like(r)
for f, amp in ((5, 0.5), (11, 0.3), (23, 0.2), (41, 0.12)):
    phase = rng.random() * 6.28
    streaks += amp * (0.5 + 0.5 * np.sin(spiral * f + phase + 6 * r))
streaks /= streaks.max()
inner, outer = 0.30, 0.98
band = np.clip((r - inner) / 0.06, 0, 1) * np.clip((outer - r) / 0.45, 0, 1) ** 1.3
hot_edge = np.exp(-((r - inner - 0.04) / 0.035) ** 2)  # blinding inner edge
disk = band * (0.35 + 0.75 * streaks ** 1.6) + hot_edge * 1.2
disk[r < inner - 0.01] = 0
save_alpha(disk, "accretion_disk.png")

# ---------------------------------------------------------------- beam flow
W, H = 64, 256
cols = np.zeros((H, W), np.float32)
for _ in range(90):
    x0 = rng.random() * W
    width = 0.6 + rng.random() * 2.5
    y0 = rng.random() * H
    length = 30 + rng.random() * 160
    amp = 0.3 + rng.random() * 0.7
    xs = np.arange(W)
    profile = np.exp(-((xs - x0) / width) ** 2) + np.exp(-((xs - x0 + W) / width) ** 2) + np.exp(-((xs - x0 - W) / width) ** 2)
    ys = np.arange(H)
    dyw = (ys - y0) % H  # wraps vertically
    env = np.where(dyw < length, np.sin(np.pi * dyw / length), 0)
    cols += amp * env[:, None] * profile[None, :]
cols = cols / cols.max()
across = np.sin(np.linspace(0, np.pi, W)) ** 0.6  # soft edges across the ribbon
save_alpha(np.clip(0.25 * across[None, :] + cols * across[None, :] * 1.1, 0, 1), "beam_flow.png")

# ---------------------------------------------------------------- star flare
S = 256
y, x = np.mgrid[0:S, 0:S].astype(np.float32)
dx, dy = (x - S / 2 + 0.5) / (S / 2), (y - S / 2 + 0.5) / (S / 2)
r = np.hypot(dx, dy)
core = np.exp(-(r / 0.09) ** 2) + 0.5 * np.exp(-(r / 0.3) ** 2)
spike_h = np.exp(-(dy / 0.018) ** 2) * np.clip(1 - np.abs(dx), 0, 1) ** 2.5
spike_v = np.exp(-(dx / 0.018) ** 2) * np.clip(1 - np.abs(dy), 0, 1) ** 2.5
diag1 = np.exp(-(((dx - dy) / 1.414) / 0.012) ** 2) * np.clip(1 - r, 0, 1) ** 4 * 0.45
diag2 = np.exp(-(((dx + dy) / 1.414) / 0.012) ** 2) * np.clip(1 - r, 0, 1) ** 4 * 0.45
flare = core + spike_h + spike_v + diag1 + diag2
flare[r > 1] = 0
save_alpha(flare, "star_flare.png")

print("cosmic textures written")
