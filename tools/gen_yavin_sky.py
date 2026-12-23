"""Bake the Yavin gas giant, jungle moon and orbital sky. Requires Pillow and NumPy."""
import json
from pathlib import Path
import numpy as np
from PIL import Image

assets = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
size = 384
y, x = (np.indices((size, size)) * 2 + 1 - size) / (size - 3)
z = np.sqrt(np.maximum(0, 1 - x*x - y*y))
lon = np.arctan2(x, z)
lat = np.arcsin(y.clip(-1, 1))


def mix(a, b, weight):
    w = np.clip(weight, 0, 1)[..., None]
    return (1-w)*a + w*b


def turbulence(u, v, seed, octaves=6):
    rng = np.random.default_rng(seed)
    table = rng.uniform(-1, 1, (256, 256))
    value = 0
    for i in range(octaves):
        a, b = np.floor(u).astype(int), np.floor(v).astype(int)
        du, dv = u-a, v-b
        du, dv = du*du*(3-2*du), dv*dv*(3-2*dv)
        def row(k):
            return (1-du)*table[k % 256, a % 256] + du*table[k % 256, (a+1) % 256]
        value += (row(b)*(1-dv)+row(b+1)*dv)*(.54**i)
        u, v = u*1.88+v*.71+17, v*1.88-u*.71-12
    return value


def globe(name, color, rim):
    light = np.clip(-.54*x-.45*y+.68*z+.10, 0, 1)
    shaded = mix((8, 14, 34), color, .09+.91*light)
    shaded = mix(shaded, rim, (1-z)**4*(.33+.67*light))
    alpha = np.where(z > 0, 255, 0)
    pixels = np.dstack((np.where((z > 0)[..., None], shaded, 0), alpha))
    Image.fromarray(pixels.clip(0, 255).astype('uint8')).save(assets / 'textures/environment' / f'{name}.png')


def giant():
    # Interleave shear belts and curl them around three oval vortices.
    u, v = lon, lat-.10*z
    for cx, cy, w, h, spin in ((-.32,.16,.30,.138,5),(.58,-.28,.15,.08,-4),(-.71,-.61,.19,.07,3)):
        a, b = (u-cx)/w, (v-cy)/h
        r = a*a+b*b
        theta = np.arctan2(b,a)+spin*np.exp(-r)
        u, v = cx+w*np.sqrt(r)*np.cos(theta), cy+h*np.sqrt(r)*np.sin(theta)
    t = turbulence(5*u, 11*v, 54)
    v = v+.022*t+.009*np.sin(5*u+3*v)
    density = turbulence(u*1.4, v*27, 8)
    sand = .56+.31*np.cos(14*v)+.1*np.sin(53*v)+.32*density
    gas = mix((107, 23, 27), (243, 111, 48), sand)
    pearl = (sand-.66)*1.9+.27*turbulence(8*u, 112*v, 17)
    return mix(gas, (255, 232, 168), pearl)


def moon():
    height = turbulence(3*lon+17, 3*lat, 81, 8) + .17
    folds = turbulence(lon*29, lat*29, 87)
    ocean = mix((6, 37, 77), (26, 156, 178), .96+height*1.45)
    land = mix((8, 58, 57), (150, 193, 74), height*.74+.36*folds)
    coast = mix(land, (186, 185, 111), .66-height*8)
    surface = mix(ocean, coast, 40*height)
    wind = turbulence(lon*4, lat*6, 76)
    cloud = turbulence(lon*6+wind, lat*12+wind*2, 37, 7)
    return mix(surface, (219, 248, 251), cloud*.85-.15+np.abs(lat)**3)


if __name__ == '__main__':
    globe('yavin', giant(), (255, 174, 112))
    globe('yavin_4', moon(), (120, 225, 255))
    folder = assets / 'planet_renderers'
    sky = json.loads((folder / 'mandalore_orbit.json').read_text().replace('mandalore', 'yavin_4'))
    sky['sky_renderables'].append(dict(sky['sky_renderables'][1], global_rotation=[68, 0, 19],
        local_rotation=[0, 0, -16], scale=36, back_light_color=-34704, back_light_scale=64,
        texture='pinnacleofpower:textures/environment/yavin.png'))
    (folder / 'yavin_4_orbit.json').write_text(json.dumps(sky, indent=2)+'\n')
