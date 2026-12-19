"""Bake a banded gas giant and seamless sunset cloud strata for Cloud City."""
from pathlib import Path
import numpy as np
from PIL import Image

OUT = Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower/textures/environment"
N = 768
rng = np.random.default_rng(5317)
y, x = np.indices((N, N), dtype=np.float32) / N


def noise(u, v, width, height):
    tile = rng.uniform(-1, 1, (height, width)).astype(np.float32)
    a, b = u * width, v * height
    i, j = np.floor(a).astype(int), np.floor(b).astype(int)
    a, b = a-i, b-j
    a, b = a*a*(3-2*a), b*b*(3-2*b)
    def row(k):
        return (1-a)*tile[k % height, i % width] + a*tile[k % height, (i+1) % width]
    return row(j)*(1-b) + row(j+1)*b


def save(name, rgb, alpha):
    pixels = np.dstack((rgb, alpha)).clip(0, 255).astype(np.uint8)
    Image.fromarray(pixels).save(OUT/(name+".png"))


def clouds():
    u = x + .038*noise(x, y, 7, 6)
    v = y + .052*noise(x, y, 6, 8)
    h = sum((1-abs(noise(u, v, 6<<i, 8<<i)))*.55**i for i in range(7))
    h = np.clip((h-.6)*.86, 0, 1)
    # Low western sunlight catches the banks facing the sun.
    light = np.clip(h*.72 + .22 + .65*(h-np.roll(h, -9, axis=1)), 0, 1)
    rgb = np.array([162, 78, 93])+light[..., None]*[108, 147, 102]
    save("bespin_clouds", rgb, np.full_like(x, 255))
    save("bespin_mist", rgb, np.clip((h-.52)*530, 0, 206))


def globe():
    a, b = (x-.5)*2.13, (y-.5)*2.13
    radius = np.hypot(a, b)
    c = np.sqrt(np.maximum(0, 1-radius**2))
    u = np.arctan2(a, c)/(2*np.pi)
    v = np.arcsin(np.clip(b, -1, 1))/np.pi
    v += .018*noise(u, v, 12, 10) + .006*noise(u, v, 32, 32)
    bands = sum(noise(u, v, 3<<i, 15<<i)*.62**i for i in range(6))
    color = np.array([241, 166, 119]) + bands[..., None]*[32, 62, 54]
    light = np.clip(-.65*a - .38*b + .67*c, 0, 1)
    rgb = color*(.09 + .97*light[..., None]**.68)
    rgb += ((1-c)**3*(.23+light))[..., None]*[132, 129, 118]
    rgb[radius>1] = [255, 173, 120]
    save("bespin", rgb, 255*np.exp(-np.maximum(radius-1, 0)*68))


if __name__ == "__main__":
    clouds()
    globe()
