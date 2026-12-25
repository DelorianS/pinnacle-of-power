"""Rebuild the rancor's GeckoLib mesh, LabPBR hide and clips with Pillow and NumPy.

Lengths are in sixteenths of a block. -Z faces the prey. Time in the editable
motion tables is in server ticks, converted to seconds only on export.
"""
import json
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"
N = 256
BONES = []
ISLANDS = {}
COLORS = dict(
    hide="925e41", flank="75462f", shaded="5d3629", neck="604335", ridge="483128",
    plate="795744", rim="99745a", nodule="b08969", belly="b48159", lip="a26649",
    cheek="9d6142", snout="a56b4c", crease="44261f", nose="57332a", pit="251515",
    gum="732e29", maw="270e16", tongue="a34542", tooth="e2bb83", ivory="fff1ca",
    horn="bf8852", black="110b0a", eye="ff941c", shine="fffbc9", iron="43434a",
    seam="212229", steel="8e8580", brass="c48547",
)


def bone(name, parent, x, y, z):
    b = dict(name=name, pivot=[x, y, z], cubes=[])
    if parent:
        b["parent"] = parent["name"]
    BONES.append(b)
    return b


def uv(mat, w, h):
    # Share matching islands across the animal, e.g. opposite claws and knuckles.
    return ISLANDS.setdefault((mat, max(round(w), 1), max(round(h), 1)), {})


def box(b, mat, x, y, z, w, h, d, pitch=0, yaw=0, roll=0):
    front, side, top = uv(mat, w, h), uv(mat, d, h), uv(mat, w, d)
    q = dict(origin=[round(a-s/2, 3) for a, s in zip((x, y, z), (w, h, d))],
             size=[w, h, d], uv=dict(north=front, south=front, east=side, west=side, up=top, down=top))
    if pitch or yaw or roll:
        q.update(pivot=[x, y, z], rotation=[pitch, yaw, roll])
    b["cubes"].append(q)


def paint():
    """Pixel clusters on warm hide, coarse scale seams on the shoulders, worn wrist iron."""
    rng = random.Random(42104)
    albedo = Image.new("RGB", (N, N), "#402720")
    spec = Image.new("RGBA", albedo.size, (48, 9, 0, 255))
    normal = Image.new("RGBA", albedo.size, (128, 128, 255, 255))
    u = v = row = 0
    for (mat, w, h), island in sorted(ISLANDS.items(), key=lambda item: -item[0][2]):
        if u+w > N:
            u, v, row = 0, v+row, 0
        assert v+h <= N, (mat, w, h, v)
        island.update(uv=[u, v], uv_size=[w, h])
        u, row = u+w, max(row, h)
        metal = mat in ("iron", "seam", "steel", "brass")
        wet = mat in ("tongue", "gum", "maw", "nose", "eye", "shine", "black")
        bone_mat = mat in ("tooth", "horn", "ivory")
        rock = mat in ("plate", "rim", "ridge", "neck")
        base = bytes.fromhex(COLORS[mat])
        gloss = 168 if metal else 148 if wet else 111 if bone_mat else 62
        # An irregular brick pattern of pebble scales, broken up by larger spots.
        points = {(i, j): (3*i + rng.random()*2, 3*j + rng.random()*2, rng.uniform(-13, 13))
                  for i in range(-1, w//3+2) for j in range(-1, h//3+2)}
        relief = np.zeros((h, w))
        for y in range(h):
            for x in range(w):
                dx = min(x, w-x-1)
                edge = min(dx, y, h-1-y)
                tone = rng.uniform(-7, 7)
                if metal:
                    tone += (24 if y == 0 else -20 if y == h-1 else 0) + 6*math.sin(y*4)
                    if rng.random() < .06:
                        tone += 32
                elif bone_mat:
                    tone += 12*math.sin(2*x) + 20*(y/h-.5)
                elif not wet:
                    dist, spot = min(((px-x)**2 + (py-y)**2, value)
                                     for i in range(x//3-1, x//3+2) for j in range(y//3-1, y//3+2)
                                     for px, py, value in [points[i, j]])
                    tone += spot + 18*(.5-y/h) + 6*math.cos(x*.49+y*.25)
                    if rock or mat in ("flank", "hide", "shaded", "cheek", "snout"):
                        tone += (1.6-dist)*(9 if rock else 5)
                    if mat in ("belly", "lip"):
                        tone -= 19 if (y + round(x*x*.02)) % 5 == 0 else 0
                if min(w, h) >= 3:
                    tone += (10 if y == 0 else -15 if not edge else 4)
                if mat in ("eye", "shine", "black"):
                    tone *= .18
                xy = (u-w+x, v+y)
                albedo.putpixel(xy, tuple(round(c+tone*k) for c, k in zip(base, (1.15, .97, .8))))
                relief[y, x] = tone
                spec.putpixel(xy, (int(gloss + tone*.42), 230 if metal else 10, 0, 255))
        # Sample slopes inside each individual island; no bleed from atlas neighbours.
        dy, dx = (a[1:-1, 1:-1] for a in np.gradient(np.pad(relief, 1, mode="edge")))
        values = np.stack((128-dx, 128+dy, 245+relief*.85, np.full_like(dy, 255)), axis=-1)
        normal.paste(Image.fromarray(np.clip(values, 0, 255).astype("uint8")), (u-w, v))
    for texture, suffix in ((albedo, ""), (normal, "_n"), (spec, "_s")):
        texture.save(ROOT / f"textures/entity/rancor{suffix}.png")


# Broad barrel chest and heavy belly, narrow at the hip. Leave the center of
# the withers flat at y=64 so the rider can sit between the shoulder bosses.
root = bone("root", None, 0, 0, 0)
pelvis = bone("pelvis", root, 0, 28, 3)
box(pelvis, "flank", 0, 29, 4, 28, 18, 22, -8)
box(pelvis, "shaded", 0, 26, 2, 22, 13, 22)
chest = bone("chest", pelvis, 0, 32, 2)
box(chest, "hide", 0, 41, 1, 33, 29, 27, 10)
box(chest, "flank", 0, 49, -3, 40, 20, 27, 8)
box(chest, "neck", 0, 55, -5, 32, 15, 25, 4)
box(chest, "plate", 0, 60, -1, 21, 8, 16)
box(chest, "belly", 0, 37, -10, 23, 19, 11, 8)
for i, (y, z, width) in enumerate(((30, -13, 17), (34, -15, 20), (38, -15, 21))):
    box(chest, "belly", 0, y, z, width, 4.8, 5, -14)
for s in (-1, 1):
    box(chest, "hide", s*10, 45, -12, 17, 11, 11, -8, 0, -s*7)
    box(chest, "shaded", s*10, 51, 9, 14, 20, 11, 15)
    box(chest, "neck", s*14, 57, 5, 10, 10, 14, 15)
# Knobbly dorsal plates continue down the shoulders onto the lower spine.
for i in range(5):
    z = 9 + min(i, 2)*2.6
    y = 60 - i*6
    box(chest, "ridge", 0, y, z, 10-i, 7, 8, 17)
    box(chest, "rim", 0, y+1.3, z+3, 5-i*.5, 4, 4, 24)


def build_head():
    head = bone("head", chest, 0, 50, -14)
    box(head, "neck", 0, 52, -18, 27, 18, 16, -15)
    box(head, "hide", 0, 50, -26, 23, 16, 13, -8)
    box(head, "cheek", 0, 50, -31, 18, 11, 10)
    box(head, "snout", 0, 49, -35, 14, 8, 7, -14)
    box(head, "lip", 0, 46, -35, 17, 3, 7, -6)
    box(head, "gum", 0, 45, -32, 15.5, 2.2, 10)
    box(head, "maw", 0, 41, -28, 16, 10, 7)
    jaw = bone("jaw", head, 0, 42, -24)
    box(jaw, "flank", 0, 35, -29, 17, 6.5, 15, 5)
    box(jaw, "cheek", 0, 35, -34, 14, 5.5, 6, 8)
    box(jaw, "gum", 0, 38, -31, 15, 2, 11)
    box(jaw, "tongue", 0, 39, -31, 9, 1.6, 7)
    # A low bridge, flared nostrils and narrow gleaming eyes set well back
    # under the overhanging brow. The skin gathers into folds at the hinge.
    for s in (-1, 1):
        box(head, "flank", s*10, 45, -26, 6, 12, 12, -8)
        box(head, "cheek", s*10, 47, -30, 5, 6, 9, 15)
        box(head, "pit", s*8.8, 51, -32, 5, 5, 5, 0, 0, -s*14)
        box(head, "black", s*9.4, 51, -33, 4, 3, 4, 0, 0, -s*14)
        box(head, "eye", s*9.3, 51, -34.9, 2.7, 1.9, 1, 0, 0, -s*14)
        box(head, "black", s*9, 51, -35.5, 1.2, 1.8, .5)
        box(head, "shine", s*9.6, 51.5, -35.8, .76, .72, .4)
        box(head, "hide", s*9, 53.6, -31, 8, 4.5, 10, -7, 0, -s*21)
        box(head, "rim", s*6, 56, -30, 4, 4, 8, -15)
        box(head, "nodule", s*8, 58.2, -26, 3, 2.6, 4, -12)
        box(head, "nose", s*3.6, 49.4, -38.2, 4.6, 4.6, 3)
        box(head, "pit", s*3.4, 49.4, -39.5, 2.4, 2.8, 1.8)
        box(head, "lip", s*6, 47.2, -37, 4, 4, 4, 7)
        for i in range(3):
            box(head, "cheek" if i != 1 else "hide", s*(10.8-i*.55), 43-i*2.7,
                -28+i*.8, 4, 4, 10, 23)
        box(jaw, "shaded", s*8.2, 38.2, -26.6, 4.8, 10, 9, 18)
        # Uneven interlocking teeth, long lower tusks flare around the muzzle.
        for i, length in enumerate((2.5, 4, 3)):
            box(head, "tooth", s*(1.2+i*2.2), 44-length*.38, -36.1, 1.55, length, 1.8, 7)
            box(jaw, "tooth", s*(.9+i*1.8), 39, -35.1, 1.2, 2+i*.6, 1.6, -7)
        box(head, "tooth", s*7.2, 42.8, -34.6, 2.4, 5, 2.8, -6)
        box(head, "ivory", s*7.1, 40, -34.2, 1.4, 2.3, 1.6, -14)
        box(jaw, "horn", s*8.1, 37.8, -35.2, 3.6, 5, 3.6, 19)
        box(jaw, "tooth", s*8.3, 41, -36.1, 2.7, 5.8, 2.7, 10)
        box(jaw, "ivory", s*8.4, 44, -36.1, 1.4, 2.6, 1.7, -12)


def build_leg(s, tag):
    # Hips and knees are dog-legged in profile so a lifted knee can clear the belly.
    x = s*10
    thigh = bone("thigh"+tag, pelvis, x, 29, 4)
    box(thigh, "flank", x, 24, .5, 15, 15, 17, -27)
    box(thigh, "hide", x+s*1.3, 20, -4, 13, 14, 13, -25)
    box(thigh, "plate", x, 17, -8, 10, 8, 9, 16)
    shin = bone("shin"+tag, thigh, x, 17, -5)
    box(shin, "flank", x, 12, -1, 12, 16, 12, 35)
    box(shin, "shaded", x, 8, 3, 10.8, 10, 11, 15)
    foot = bone("foot"+tag, shin, x, 5, 4)
    box(foot, "flank", x, 4.2, 1, 12.4, 8, 13)
    box(foot, "shaded", x, 2, -3, 14.4, 4, 14)
    for i in (-1, 0, 1):
        z = -9.5 + i*i
        box(foot, "hide", x+i*4.7, 3.2, z, 4.6, 5.8, 7, -3)
        box(foot, "horn", x+i*4.7, 2.6, z-3.5, 3.7, 4.1, 4, 10)
        box(foot, "tooth", x+i*4.7, 1.7, z-6, 2.6, 2.8, 3, 8)


def build_arm(s, tag):
    arm = bone("upper_arm"+tag, chest, s*22, 51, -5)
    box(arm, "flank", s*23, 49, -4, 17, 17, 19, -9)
    box(arm, "hide", s*28, 40, -3, 15, 20, 16, 9, 0, -s*18)
    box(arm, "shaded", s*31, 32, -.5, 13, 16, 14, 15, 0, -s*16)
    box(arm, "hide", s*27, 38, -9, 10, 13, 8, 15, 0, -s*17)
    # Stepped, weathered scutes across both shoulders; dark split between plates.
    for i in range(4):
        x = 14 + 4.7*i
        y = 60 - .91*i*i
        box(arm, "ridge", s*x, y, -4, 8, 7, 22-i, -9, 0, s*(i*9+9))
        box(arm, "plate", s*x, y+1.7, -4, 7, 5, 21-i, -7, 0, s*(i*9+9))
        box(arm, "rim", s*x, y+3.2, -5, 4, 4, 15-i, -5, 0, s*(i*9+9))
        box(arm, "nodule", s*x, y+5.3, -6, 3, 3, 5, -22)
        box(arm, "plate", s*(x+.7), y+4.2, .5, 3.4, 3.8, 5, 17)
    elbow = bone("forearm"+tag, arm, s*33, 27, 0)
    box(elbow, "flank", s*33, 27, 0, 14, 13, 15, -15)
    box(elbow, "hide", s*34, 21, -9.8, 14, 14, 23, -31)
    box(elbow, "cheek", s*33, 16, -17, 11.6, 12, 16, -27)
    box(elbow, "plate", s*35, 26.3, -11.4, 11, 6, 17, -29)
    for i in range(3):
        box(elbow, "rim", s*(36-i*.55), 31-i*2.4, -6-i*4.3, 5, 4, 5, -12)
    if s == 1:
        # A single broken manacle, including the worn lips and its last swinging links.
        box(elbow, "iron", 33, 16, -19, 14, 15, 7, -27)
        for i in (-1, 1):
            box(elbow, "steel", 33, 16+i*1.3, -19+i*2.6, 14.7+i*.15, 15.7, 1.4, -27)
            box(elbow, "brass", 40, 16+i*3.7, -19-i*1.9, 1.7, 2, 2, -27)
        box(elbow, "seam", 39, 10, -16, 3, 4, 4, -27)
        link = bone("chain", elbow, 39, 10.5, -16)
        for i in range(2):
            y = 8.5-i*3.6
            for j in (-1, 1):
                box(link, "iron", 39+j*1.4*i, y, -16+j*1.4*(1-i), 1.2, 4, 1.2)
                box(link, "steel", 39, y+2*j, -16, 1.3+2*i, 1.2, 3.3-2*i)
    hand = bone("hand"+tag, elbow, s*33, 13, -24)
    box(hand, "hide", s*33, 13, -25, 12.5, 11, 10, -6)
    box(hand, "cheek", s*33, 13, -30, 16, 9, 10, 7)
    box(hand, "shaded", s*33, 10.8, -31, 14, 6, 7, 11)
    # Three long fingers plus the opposable hook. Curl from the broad knuckles.
    fingers = bone("talons"+tag, hand, s*33, 13, -32)
    for i in (-1, 0, 1):
        x = s*(33+6*i)
        z = -36 + i*i*2
        box(fingers, "hide", x, 13, z, 5.4, 6.5, 9, 3)
        box(fingers, "rim", x, 15.7, z, 4.4, 3, 4, -9)
        box(fingers, "horn", x, 12, z-5, 4.5, 4.8, 6, 26)
        box(fingers, "tooth", x, 9.5, z-8, 3.4, 3.5, 5, 47)
        box(fingers, "ivory", x, 6.9, z-9.6, 1.8, 2, 3.5, 73)
    box(hand, "hide", s*25, 9.5, -29, 7, 6.5, 8, -27)
    box(hand, "horn", s*23, 8.5, -33, 4.6, 4.8, 6, -7)
    box(hand, "tooth", s*22, 9.4, -37, 3, 3, 5.5, -20)
    box(hand, "ivory", s*22, 11.2, -40, 1.6, 1.8, 3.6, -43)


build_head()
for side, suffix in ((1, "_r"), (-1, "_l")):
    build_arm(side, suffix)
    build_leg(side, suffix)
paint()
desc = dict(identifier="geometry.rancor", texture_width=N, texture_height=N,
            visible_bounds_width=11, visible_bounds_height=6, visible_bounds_offset=[0, 2, 0])
geo = {"format_version": "1.12.0", "minecraft:geometry": [dict(description=desc, bones=BONES)]}
(ROOT / "geo/entity/rancor.geo.json").write_text(
    json.dumps(geo, separators=(",", ":")).replace('},{"name"', '},\n{"name"') + "\n")


class Clip:
    def __init__(self, ticks, loop=False):
        self.ticks = ticks
        self.bones = {}
        self.data = dict(loop=loop, animation_length=ticks/20, bones=self.bones)

    def put(self, name, t, values, channel="rotation"):
        channels = self.bones.setdefault(name, {})
        channels.setdefault(channel, {})[str(t/20)] = [round(v, 2) for v in values]

    def leg(self, tag, t, lift=0, stride=0, toe=0, body_y=0):
        # Solve both 15px links in the sagittal plane. The knee points forward.
        # Counter-rotate the ankle so the sole stays flat throughout the stance.
        drop = 24 + body_y - lift
        bend = math.degrees(math.acos(min(1, math.hypot(drop, stride)/30)))
        angle = math.degrees(math.atan2(stride, drop))
        rest = math.degrees(math.atan2(9, 12))
        self.put("thigh"+tag, t, (angle - bend + rest, 0, 0))
        self.put("shin"+tag, t, (2*(bend - rest), 0, 0))
        self.put("foot"+tag, t, (toe - angle - bend + rest, 0, 0))


idle = Clip(64, True)
walk = Clip(20, True)
reach = Clip(24)
stomp = Clip(32)
for t in range(0, 65, 4):
    phase = math.tau*t/64
    inhale = math.sin(phase)
    idle.put("chest", t, (-1.45*inhale, 0, 0))
    idle.put("head", t, (1.7*math.sin(phase-.6), 3.3*inhale, 0))
    idle.put("jaw", t, (6+3.8*math.sin(phase*2), 0, 0))
    idle.put("chain", t, (4*math.sin(phase*2-.4), 0, 0))
    for s, tag in ((1, "_r"), (-1, "_l")):
        idle.put("upper_arm"+tag, t, (1.8*math.sin(phase-.2), 0, 0))
        idle.put("forearm"+tag, t, (-2*math.sin(phase-.8), 0, 0))
        idle.put("talons"+tag, t, (5*math.sin(phase*2+s), 0, 0))

# A one-second stride covers four blocks at normal speed. Leading shoulder
# opposes leading leg. Flex the wrist and let the loose chain lag each swing.
for t in range(21):
    phase = math.tau*t/20
    rise = .45 - .62*math.cos(phase*2)
    walk.put("pelvis", t, (0, rise, 0), "position")
    walk.put("chest", t, (1.3*math.sin(phase*2), -4*math.cos(phase), 2*math.sin(phase)))
    walk.put("head", t, (-1.5*math.sin(phase*2-.3), 4*math.cos(phase), -2*math.sin(phase)))
    walk.put("jaw", t, (7+4*math.cos(phase*2-.7), 0, 0))
    walk.put("chain", t, (24*math.cos(phase-.85), 0, 0))
    for s, tag in ((1, "_r"), (-1, "_l")):
        beat = (t + (10 if s == 1 else 0)) % 20
        lift = toe = 0
        if beat <= 10:
            stride = 3.2*beat-16
        else:
            u = (beat-10)/10
            stride = 16 + 32*u*(1 - 6*u + 4*u*u)
            lift = 9*math.sin(math.pi*u)**2
            toe = 17*math.sin(math.pi*u)**2
        walk.leg(tag, t, lift, stride, toe, rise)
        swing = s*math.cos(phase)
        walk.put("upper_arm"+tag, t, (-14*swing, 0, 0))
        walk.put("forearm"+tag, t, (7*swing-5, 0, 0))
        walk.put("hand"+tag, t, (5*s*math.sin(phase), 0, 0))
        walk.put("talons"+tag, t, (4*s*math.sin(phase-.4), 0, 0))

# Pull the elbows outside the chest, drive from the hips, then close both
# hands into the same forward corridor at tick 10. The claws curl on the return.
# tick, body, head, jaw, shoulder, yaw in, elbow, wrist, fingers, chain
for t, body, head, jaw, shoulder, yaw, elbow, wrist, fingers, chain in (
        (0,  0,   0,  6,   0,   0,   0,   0,   0,   0),
        (3, -4,   3, 14,  16,  -8, -18,  -9,  13,   6),
        (6, -6,   4, 23,  24, -14, -31,  -7,  21,  22),
        (7, -3,   1, 24,  18, -14, -28, -10,  20,  30),
        (8,  5,  -5, 21, -12,   0, -10, -14,  10,  13),
        (9, 12, -10, 15, -57,  14,  26,  -8,   0,  -8),
        (10,15, -14,  8, -85,  19,  54,  14,   1, -18),
        (11,16, -13,  4, -86,  20,  56,  16,   9,   8),
        (13,14, -11,  3, -80,  20,  57,  18,  28,  33),
        (16, 8,  -9,  5, -56,  14,  39,  12,  32,  22),
        (20, 0,  -3,  9,  -6,   2,  -5,  10,   6, -14),
        (22,-1,   1,  8,   3,   0,  -4,   5,  -4,  -7),
        (24, 0,   0,  6,   0,   0,   0,   0,   0,   0)):
    reach.put("chest", t, (body, 0, 0))
    reach.put("head", t, (head, 0, 0))
    reach.put("jaw", t, (jaw, 0, 0))
    reach.put("chain", t, (chain, 0, 0))
    for s, tag in ((1, "_r"), (-1, "_l")):
        reach.put("upper_arm"+tag, t, (shoulder, s*yaw, 0))
        reach.put("forearm"+tag, t, (elbow, 0, 0))
        reach.put("hand"+tag, t, (wrist, 0, 0))
        reach.put("talons"+tag, t, (fingers, 0, 0))

# Brace over the planted foot. Lift the opposite knee, hold, stamp on tick 14.
# Gravity carries the upper body through contact; it rebounds before settling.
# tick, lift, stride, toe, rise, pitch, lean, jaw, arm, elbow, hand, chain
for t, lift, stride, toe, rise, pitch, lean, jaw, arm, elbow, hand, chain in (
        (0,    0,  0,   0,   0,  0,  0,  6,   0,   0,  0,   0),
        (3,    0,  0,   0, -1.2, 4, -3,  5,  10, -12, -5,   4),
        (6,    4, -4,  10,   0, -3, -7, 15,   2, -20,  0,  14),
        (9,   14,-10,  18, 1.2,-11, -9, 24, -15, -18, 12,  26),
        (11,  16,-11,  16, 1.6,-12, -9, 29, -23, -10, 10,  38),
        (12,  15,-10,  11, 1.4, -9, -8, 29, -25,  -7,  8,  36),
        (13,   9, -6,   4,  .7, -4, -6, 25, -21,  -6, 10,  27),
        (14,   0,  0,   0, -.7,  6, -2, 16,  -9,  -5,  3, -12),
        (15,   0,  0,   0,-2.3, 12,  2,  4,  -4, -13, -4, -49),
        (17,   0,  0,   0,-1.7, 13,  3,  3,  -1, -15, -7, -55),
        (20,   0,  0,   0, -.8,  9,  2,  9,   1, -10,  4, -30),
        (24,   0,  0,   0,  .4, -1, -1, 12,   4,  -2, -2,  21),
        (28,   0,  0,   0,  .1, -2,  0,  8,  -2,   1, -1,  -7),
        (32,   0,  0,   0,   0,  0,  0,  6,   0,   0,  0,   0)):
    stomp.put("pelvis", t, (0, rise, 0), "position")
    stomp.leg("_l", t, body_y=rise)
    stomp.leg("_r", t, lift, stride, toe, rise)
    stomp.put("chest", t, (pitch, 0, lean))
    stomp.put("head", t, (lift*.85 - pitch*.72, 0, -lean*.8))
    stomp.put("jaw", t, (jaw, 0, 0))
    stomp.put("chain", t, (chain, 0, 0))
    for s, tag in ((1, "_r"), (-1, "_l")):
        stomp.put("upper_arm"+tag, t, (arm + s*lean, -s*lift*.85, -s*lift*.76))
        stomp.put("forearm"+tag, t, (elbow, 0, 0))
        stomp.put("hand"+tag, t, (hand, 0, 0))
        stomp.put("talons"+tag, t, (-hand, 0, 0))

clips = dict(idle=idle.data, walk=walk.data, reach=reach.data, stomp=stomp.data)
(ROOT / "animations/entity/rancor.animation.json").write_text(
    json.dumps(dict(format_version="1.8.0", animations=clips), separators=(",", ":")).replace('},"', '},\n"') + "\n")
