"""Bake the two trial globes for both the chart and the orbital sky. Requires Pillow."""
from math import atan2, sin, cos, hypot, sqrt, exp
from pathlib import Path
from PIL import Image
import json

assets = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"


def mix(a, b, t):
    t = min(1, max(0, t))
    return tuple(u + t*(v-u) for u, v in zip(a, b))


def ocean(x, y, z):
    # Shear the cloud deck into opposing gyres with a clear eye.
    for cx, cy, radius, turn in ((-.27, -.19, .49, 1), (.48, .35, .36, -1)):
        dx, dy = x-cx, y-cy
        r = hypot(dx, dy)/radius
        if r < .105:
            return (21, 54, 95)
        a = atan2(dy, dx) + turn * 6.7 * exp(-2*r*r)
        x, y = cx + r*radius*cos(a), cy + r*radius*sin(a)
    v = 14*y + 3*sin(x*4 + z*6) + .74*sin(x*19-y*11) + .22*sin(85*x)
    clouds = sin(v) + .46*sin(v*3 + 6*x) + .35*sin(y*92 + sin(64*x)*3)
    sea = mix((10, 39, 98), (35, 144, 179), .43 + .4*cos(9*y+6*x))
    return mix(sea, (201, 232, 243), (clouds + .36)*.62)


def ice(x, y, z):
    # Broken shelves with deep blue melt channels and wind-scoured polar caps.
    v = y + .35*x + .14*sin(6*x+3*z) + .055*sin(21*x+5*y) + .019*sin(61*x-25*y)
    rift = 5*v + 3*z + 1.45*sin(6*x-4*y) + .5*sin(14*x+17*y)
    ridge = abs(sin(rift) + .32*sin(22*y+8*z) + .15*cos(39*x-25*y) + .07*sin(93*y+53*x))
    rock = mix((23, 77, 123), (98, 183, 213), ridge*2.6)
    snow = mix((171, 211, 233), (239, 251, 255), ridge + .35*sin(32*v))
    return mix(rock, snow, (ridge - .71 + .84*abs(v) + .22*cos(9*x-4*y))*4)


def globe(name, terrain, rim):
    n = 192
    img = Image.new("RGBA", (n, n))
    for j in range(n):
        for i in range(n):
            x, y = (2*i+1-n)/(n-2), (2*j+1-n)/(n-2)
            if x*x+y*y >= 1:
                continue
            z = sqrt(1-x*x-y*y)
            sun = min(1, max(0, -.59*x-.43*y+.52*z+.19))
            color = mix((9, 21, 53), terrain(x, y, z), .11+.89*sun)
            color = mix(color, rim, (1-z)**6)
            img.putpixel((i, j), tuple(min(255, round(c/6)*6) for c in color)+(255,))
    img.save(assets / f"textures/environment/{name}.png")
    folder = assets / "planet_renderers"
    sky = json.loads((folder / "naboo_orbit.json").read_text().replace("naboo", name))
    sky["sky_renderables"][1]["back_light_color"] = int.from_bytes(bytes((255, *rim)), "big", signed=True)
    (folder / f"{name}_orbit.json").write_text(json.dumps(sky, indent=2)+"\n")


globe("ilum", ice, (158, 233, 255))
globe("kamino", ocean, (68, 163, 241))
