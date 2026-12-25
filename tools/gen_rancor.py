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
    hide="846954", flank="705441", shaded="503a31", neck="58493d", ridge="473c36",
    plate="69594d", rim="927962", belly="ab8967", lip="9c775f",
    cheek="94715a", snout="947358", crease="3d2a25", nose="694c3d", pit="211613",
    gum="6b2925", maw="230e13", tongue="993d39", tooth="eed091", ivory="fff7d7",
    horn="c99f68", black="0d0906", eye="925a29", shine="fffad8", iron="565e66",
    seam="212229", steel="a2a5a5", brass="c48547",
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
                    tone += spot*.78 + 21*(.5-y/h) + 5*math.cos(x*.49+y*.25)
                    if rock or mat in ("flank", "hide", "shaded", "cheek", "snout"):
                        tone += (1.6-dist)*(7 if rock else 4)
                    # Wrinkles curve around the muzzle, chin and shoulder joints.
                    if mat in ("belly", "lip", "cheek", "snout", "plate", "neck") and w >= 4:
                        curve = round(.085*(x-(w-1)/2)**2 + .6*math.sin(x*.73)) if w < 12 else round(1.4*math.sin(x*.4))
                        fold = (y + curve + 1) % (4 if rock else 5)
                        tone += -16 if fold == 0 else 8 if fold == 1 else 0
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


# Sloping back and tucked waist. Keep a level seat at the withers, with
# the peak of the spine behind the rider and a long slope down to the nose.
root = bone("root", None, 0, 0, 0)
pelvis = bone("pelvis", root, 0, 28, 3)
box(pelvis, "flank", 0, 30, 4, 24, 15, 19, -8)
box(pelvis, "shaded", 0, 26, 2, 18, 10, 17)
chest = bone("chest", pelvis, 0, 32, 2)
box(chest, "hide", 0, 42, 1, 27, 25, 23, 10)
box(chest, "flank", 0, 50, -3, 33, 20, 25, 8)
box(chest, "neck", 0, 56, -5, 28, 14, 24, 4)
box(chest, "plate", 0, 59, -2, 19, 10, 16)
box(chest, "belly", 0, 37, -9, 19, 18, 10, 8)
for y, z, width in ((30, -11, 16), (34, -13, 18), (38, -14, 20), (42, -14, 23)):
    box(chest, "belly", 0, y, z, width, 4.8, 5, -14)
for s in (-1, 1):
    box(chest, "hide", s*10, 46, -11, 12, 11, 10, -8, 0, -s*12)
    box(chest, "flank", s*9, 49, 8, 13, 23, 12, 15)
    box(chest, "neck", s*11, 58, 3, 10, 13, 16, 14, 0, s*27)
    for j in range(3):
        box(chest, "plate", s*(9+4*j), 62-2*j, 1-j, 6, 6, 15, -9, 0, s*22)
        box(chest, "ridge", s*(10+4*j), 65-2.5*j, 5-j, 3, 4, 6, 20, 0, s*18)
for y, z, w in ((63, 8, 14), (58, 12, 15), (52, 14, 13), (46, 15, 12), (40, 14, 10), (34, 13, 8)):
    box(chest, "neck", 0, y, z, w, 9, 9, 24)
    box(chest, "plate", 0, y+1, z+2, w*.64, 8, 8, 29)
    box(chest, "ridge", 0, y+2, z+5, w*.36, 6, 6, 39)
box(chest, "plate", 0, 68, 7, 7, 6, 7, 22)
box(chest, "ridge", 0, 71, 8, 3.5, 4, 4, 32)
box(chest, "neck", 0, 65.2, 5, 10, 5, 9, 23)


def build_head():
    head = bone("head", chest, 0, 52.3, -9.2)
    # An arched wedge from the nape to the high, paired nasal openings.
    box(head, "neck", 0, 53.3, -12.2, 26, 19, 16, 5)
    box(head, "hide", 0, 51.3, -19.2, 28.5, 17, 14, 14)
    box(head, "plate", 0, 59.3, -14.2, 22, 7.5, 19, 15)
    box(head, "hide", 0, 58.3, -20.2, 17, 8, 15, 20)
    box(head, "cheek", 0, 54.3, -25.2, 13, 9, 9, 18)
    box(head, "snout", 0, 54.3, -29.2, 10, 7, 6, 19)
    box(head, "lip", 0, 52.6, -32.7, 6.5, 2.2, 3.5, 8)
    box(head, "snout", 0, 55.9, -31.2, 3.6, 5.4, 5.5, 24)
    box(head, "lip", 0, 50, -27.2, 19, 5, 9, 5)
    box(head, "gum", 0, 47.8, -27.2, 21, 2, 8, 2)
    box(head, "maw", 0, 42.8, -24.2, 22, 13, 9)
    jaw = bone("jaw", head, 0, 44.3, -17.2)
    # Heavy, pendulous lower jaw with a lighter folded throat.
    box(jaw, "flank", 0, 35.2, -21.2, 21, 9, 15, 3)
    box(jaw, "cheek", 0, 35.5, -26.2, 22.6, 8, 12, 5)
    box(jaw, "lip", 0, 35.7, -30.2, 18, 6.8, 6, 4)
    box(jaw, "belly", 0, 32.4, -26.2, 16, 5, 10, 10)
    box(jaw, "belly", 0, 33.8, -31.5, 12, 4.8, 5.2, 13)
    box(jaw, "lip", 0, 37.3, -31.7, 16.4, 3, 5, -9)
    for i in range(3):
        box(head, "hide" if i else "snout", 0, 58+i*1.8, -27.2+i*4.2,
            7+i*1.5, 3.5, 6, 21)
    box(jaw, "gum", 0, 39.3, -27.2, 20, 2, 9)
    box(jaw, "tongue", 0, 39.7, -25.2, 12, 1.8, 8)
    for s in (-1, 1):
        # Little black eyes sunk into the sides of a wide, wrinkled face.
        box(head, "flank", s*11.3, 48.3, -21.2, 7, 14, 11, -7)
        box(head, "cheek", s*10, 51.3, -24.2, 7, 9, 8, 0, s*12)
        box(head, "crease", s*9.1, 52.3, -28.2, 5.2, 3.4, 2.6, 0, s*19, -s*14)
        box(head, "black", s*9.1, 52.2, -29.2, 3.2, 2.1, 1.4, 0, s*17, -s*14)
        box(head, "eye", s*8.75, 52.15, -29.93, 1, 1.2, .35)
        box(head, "shine", s*8.6, 52.55, -30.16, .45, .44, .25)
        box(head, "hide", s*9.6, 55.5, -25.7, 9, 4.7, 9, 7, s*14, -s*20)
        box(head, "rim", s*6.9, 57.3, -24.6, 5, 4, 11, 19, s*10)
        box(head, "lip", s*3.6, 54.3, -31.2, 4.7, 5.5, 5.5, 14, 0, s*12)
        box(head, "nose", s*3, 54.7, -33.2, 3.2, 4.2, 2.7, 19, 0, -s*21)
        box(head, "pit", s*2.9, 54.9, -34.4, 1.7, 2.8, 1.4, 20, 0, -s*26)
        box(head, "snout", s*5.4, 50.1, -30.5, 6, 4, 5.5, -8, s*8, s*8)
        box(head, "lip", s*10, 48.8, -27.2, 6, 4.3, 7, 14, s*18, s*18)
        for i in range(3):
            box(head, "cheek" if i != 1 else "lip", s*(12.4+i*.14), 46.1-i*2.8,
                -25.2+i*.4, 5.3, 4.6, 11, 14, s*10, -s*12)
        box(jaw, "cheek", s*11.2, 37.9, -23.7, 6.8, 10.8, 12, 16, s*17, -s*14)
        box(jaw, "cheek", s*6.2, 34.9, -32, 6, 5.8, 5.3, 11, s*21, -s*19)
        box(jaw, "lip", s*3.6, 36.3, -33, 5, 4.3, 3.8, -7, s*10, -s*11)
        for i in range(2):
            box(jaw, "lip", s*(10.2-i), 37.5-i*3.4, -27.2+i, 5.8, 5.5, 10, 8, s*22, -s*23)
        # Separated, chipped cones, with the longest teeth at the outer corners.
        for i, (x, length) in enumerate(((1.7, 2.9), (5.2, 4.5), (8.8, 5.6))):
            z = -30.7 + .7*(i-1)**2
            length += s*(.38 if i != 1 else -.52)
            box(head, "tooth", s*x, 47.6-length*.24, z, 2.35, length*.7, 2.6, -6, 0, -s*9)
            box(head, "ivory", s*(x-.35), 47.6-length*.75, z+.15, 1.38, length*.55, 1.65, -9, 0, -s*10)
        for i, (x, length) in enumerate(((.95, 2.2), (3.85, 3.2), (7.6, 4.4))):
            z = -30.8 + .5*i
            box(jaw, "tooth", s*x, 39.7+length*.2, z, 2.05, length*.8, 2.3, 6, 0, s*6)
            box(jaw, "ivory", s*(x-.3), 39.7+length*.73, z-.24, 1.15, length*.6, 1.5, 10, 0, s*12)


def build_leg(s, tag):
    # Hips and knees are dog-legged in profile so a lifted knee can clear the belly.
    x = s*11
    thigh = bone("thigh"+tag, pelvis, x, 29, 4)
    box(thigh, "flank", x, 24, .5, 14, 15, 16, -27)
    box(thigh, "hide", x+s*1.3, 20, -4, 12, 14, 13, -25)
    box(thigh, "plate", x, 17, -8, 10, 8, 9, 16)
    shin = bone("shin"+tag, thigh, x, 17, -5)
    box(shin, "flank", x, 12, -1, 9.5, 16, 10.5, 35)
    box(shin, "shaded", x, 8, 3, 9.8, 10, 10, 15)
    foot = bone("foot"+tag, shin, x, 5, 4)
    box(foot, "flank", x, 4.2, 1, 12.4, 8, 13)
    box(foot, "shaded", x, 2, -3, 14.4, 4, 14)
    for i in (-1, 0, 1):
        z = -9.5 + i*i
        box(foot, "hide", x+i*4.7, 3.2, z, 4.6, 5.8, 7, -3)
        box(foot, "horn", x+i*4.7, 2.6, z-3.5, 3.7, 4.1, 4, 10)
        box(foot, "tooth", x+i*4.7, 1.7, z-6, 2.6, 2.8, 3, 8)


def build_arm(s, tag):
    arm = bone("upper_arm"+tag, chest, s*19, 54, -5)
    box(arm, "flank", s*20, 53, -3, 14, 15, 17, -8, 0, s*23)
    box(arm, "hide", s*23, 46, -3, 12, 18, 13, 9, 0, -s*20)
    box(arm, "shaded", s*26, 38, -.5, 10.5, 14, 11, 15, 0, -s*16)
    box(arm, "flank", s*22, 44, -8, 9, 13, 7, 15, 0, -s*18)
    # Layered wrinkles converge on the deltoid, with small spurs on the outer rim.
    for i in range(3):
        x = 19.5+2.4*i
        box(arm, "plate", s*x, 57-2.7*i, -5, 10, 6, 16-i, -8, 0, s*32)
        box(arm, "ridge", s*(x+2.4), 59.8-2.8*i, -2, 3.3, 4.3, 5, 17, 0, s*38)
    elbow = bone("forearm"+tag, arm, s*28, 33, 0)
    box(elbow, "flank", s*28, 33, 0, 11, 11, 12, 15)
    box(elbow, "hide", s*28.7, 29, -9.8, 11, 11, 22, 24)
    box(elbow, "cheek", s*28, 24, -18, 9, 9, 16, 26)
    box(elbow, "plate", s*29, 33.3, -11, 8, 5, 15, 24)
    for i in range(3):
        box(elbow, "rim", s*(30-i*.55), 36.3-i*1.9, -7-i*4.3, 4, 3, 5, -12)
    if s == 1:
        # Wide forged cuff, twin raised rims, broken alternating chain links.
        box(elbow, "iron", 28, 24, -19, 12, 12, 9, 26)
        for i in (-1, 1):
            box(elbow, "steel", 28, 24+i*1.8, -19+i*3.7, 12.8, 12.8, 1.55, 26)
            box(elbow, "brass", 34, 24+i*3, -19-i*1.5, 1.7, 2, 2, 26)
        box(elbow, "seam", 33, 19, -16, 3, 4, 4, 26)
        link = bone("chain", elbow, 33, 19, -16)
        for i in range(3):
            y = 17-i*3.6
            k = i%2
            for j in (-1, 1):
                box(link, "iron", 33+j*1.4*k, y, -16+j*1.4*(1-k), 1.2, 4, 1.2)
                box(link, "steel", 33, y+2*j, -16, 1.3+2*k, 1.2, 3.3-2*k)
    hand = bone("hand"+tag, elbow, s*28, 22, -24)
    box(hand, "hide", s*28, 22, -25, 10, 9, 10, 17)
    box(hand, "cheek", s*27, 20, -30, 13, 8, 10, 9, 0, s*24)
    box(hand, "flank", s*27, 18, -30, 11, 6, 7, 11, 0, s*24)
    # A turned wrist opens into three long, splayed fingers. Each bends down
    # at a distinct height, then hooks back under the palm at its ivory tip.
    fingers = bone("talons"+tag, hand, s*27, 20, -32)
    for i in (-1, 0, 1):
        x = 27+4.8*i
        y = 20.4-i*.85
        z = -36 + i*i*2
        box(fingers, "hide", s*x, y, z, 3.9, 4.5, 10, 17, -s*i*12)
        box(fingers, "rim", s*(x+i*.8), y-.9, z-3.5, 3.8, 4.6, 4.5, 29)
        box(fingers, "cheek", s*(x+i*1.5), y-4, z-6, 3.5, 4, 8.4, 58, 0, -s*i*9)
        box(fingers, "horn", s*(x+i*1.7), y-7.8, z-7.5, 3, 3.5, 5.5, 81)
        box(fingers, "tooth", s*(x+i*1.5-.35), y-11.3, z-7.1, 2.4, 2.8, 4.8, 109, 0, s*11)
        box(fingers, "ivory", s*(x+i*1.5-1), y-13.1, z-5.5, 1.45, 1.8, 3.5, 133, 0, s*16)
    box(hand, "hide", s*21, 17, -27, 6, 6, 8, -25, -s*25)
    box(hand, "cheek", s*18, 14, -31, 4.5, 5, 9, 30, -s*19)
    box(hand, "horn", s*17, 11.4, -35, 3.8, 3.9, 6, 34)
    box(hand, "tooth", s*17, 10, -39, 2.7, 3, 5.5, 3)
    box(hand, "ivory", s*17.6, 10.6, -42, 1.6, 1.8, 3.5, -36)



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
        (9, 12, -10, 15, -57,  10,  26,  -8,  -7,  -8),
        (10,15, -14,  8, -85,  13,  54,  13, -16, -18),
        (11,16, -13,  4, -86,  13,  56,  14,  -7,   8),
        (13,14, -11,  3, -80,  14,  57,  17,  23,  33),
        (16, 8,  -9,  5, -56,  10,  39,  12,  32,  22),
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
