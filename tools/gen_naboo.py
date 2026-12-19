"""Generate high-resolution orbital globe for Naboo and the 4-arm barred spiral galaxy map. Needs NumPy and Pillow."""
from pathlib import Path
import numpy as np
from PIL import Image, ImageFilter

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower/textures/environment"
root.mkdir(parents=True, exist_ok=True)


def fbm(rng, size, octaves):
    acc = np.zeros((size, size), dtype=np.float32)
    weight_sum = 0.0
    for grid, weight in octaves:
        tile = rng.random((grid, grid)).astype(np.float32)
        up = np.asarray(Image.fromarray(tile).resize((size, size), Image.Resampling.BICUBIC), dtype=np.float32)
        acc += up * weight
        weight_sum += weight
    return acc / max(1e-5, weight_sum)


def build_naboo():
    rng = np.random.default_rng(7703)
    tex_n = 1536
    continents = fbm(rng, tex_n, [(6, 0.44), (16, 0.28), (44, 0.17), (128, 0.08), (320, 0.03)])
    moisture = fbm(rng, tex_n, [(8, 0.50), (24, 0.30), (72, 0.20)])
    clouds_raw = fbm(rng, tex_n, [(5, 0.34), (14, 0.28), (42, 0.22), (118, 0.16)])

    # Swirl cloud field slightly along latitude trade winds
    yy, xx = np.indices((tex_n, tex_n), dtype=np.float32)
    swirl_x = (xx + 115.0 * np.sin(yy / tex_n * 4.0 * np.pi) + 42.0 * np.sin(continents * 6.0)).astype(int) % tex_n
    clouds = np.clip((clouds_raw[yy.astype(int), swirl_x] - 0.49) * 3.1, 0.0, 1.0) ** 1.35
    shadow_x = (swirl_x - 14) % tex_n
    cloud_shadow = np.clip((clouds_raw[yy.astype(int), shadow_x] - 0.50) * 2.8, 0.0, 1.0) * 0.32

    size = 1024
    y, x = np.mgrid[-1:1:complex(size), -1:1:complex(size)].astype(np.float32)
    x *= 1.055
    y *= 1.055
    r = np.hypot(x, y)
    z = np.sqrt(np.maximum(0.0, 1.0 - r * r))

    lat = np.arcsin(np.clip(y, -1.0, 1.0))
    lon = np.arctan2(x, np.maximum(1e-5, z))
    j = np.clip(((lat / np.pi + 0.5) * tex_n).astype(int), 0, tex_n - 1)
    i = np.clip(((lon / np.pi + 0.5) * tex_n).astype(int), 0, tex_n - 1)

    elev = continents[j, i]
    moist = moisture[j, i]
    cld = clouds[j, i]
    csh = cloud_shadow[j, i]

    # Ocean -> turquoise coastal shallows -> emerald plains -> sunlit limestone highlands -> polar mist
    sea_level = 0.495
    deep_ocean = np.array([15.0, 56.0, 114.0], dtype=np.float32)
    shallow_sea = np.array([38.0, 152.0, 178.0], dtype=np.float32)
    emerald = np.array([46.0, 134.0, 68.0], dtype=np.float32)
    meadow = np.array([98.0, 158.0, 82.0], dtype=np.float32)
    highland = np.array([176.0, 162.0, 118.0], dtype=np.float32)
    polar = np.array([224.0, 238.0, 245.0], dtype=np.float32)

    shallow_t = np.clip((elev - (sea_level - 0.14)) / 0.14, 0.0, 1.0) ** 1.6
    ocean_col = deep_ocean * (1.0 - shallow_t[..., None]) + shallow_sea * shallow_t[..., None]

    land_t = np.clip((elev - sea_level) / 0.24, 0.0, 1.0)
    grass_col = emerald * (1.0 - moist[..., None] * 0.55) + meadow * (moist[..., None] * 0.55)
    high_t = np.clip((land_t - 0.55) / 0.45, 0.0, 1.0) ** 1.3
    land_col = grass_col * (1.0 - high_t[..., None]) + highland * high_t[..., None]

    shore = np.clip((elev - (sea_level - 0.012)) / 0.024, 0.0, 1.0)
    surf = ocean_col * (1.0 - shore[..., None]) + land_col * shore[..., None]

    # Subtle polar frost caps
    pole_t = np.clip((np.abs(y) - 0.78) / 0.18 + (elev - 0.5) * 0.25, 0.0, 1.0) ** 1.5
    surf = surf * (1.0 - pole_t[..., None]) + polar * pole_t[..., None]

    # Cloud shadow and bright white cloud decks
    surf *= (1.0 - csh[..., None])
    surf = surf * (1.0 - cld[..., None] * 0.88) + np.array([242.0, 248.0, 255.0]) * (cld[..., None] * 0.88)

    # Realistic directional sunlit shading + ocean specular glint + aqua-blue limb scattering
    lx, ly, lz = -0.56, -0.34, 0.755
    ndotl = np.clip(x * lx + y * ly + z * lz, 0.0, 1.0)
    shade = 0.08 + 0.96 * (ndotl ** 0.78)
    planet = surf * shade[..., None]

    # Warm specular glint on sunlit open ocean
    hx, hy, hz = lx * 0.5, ly * 0.5, (lz + 1.0) * 0.5
    hn = np.hypot(np.hypot(hx, hy), hz)
    spec = np.clip((x * hx + y * hy + z * hz) / hn, 0.0, 1.0) ** 28.0 * (1.0 - shore) * (1.0 - cld)
    planet += spec[..., None] * np.array([155.0, 215.0, 245.0])

    # Atmospheric limb glow
    rim = ((1.0 - z) ** 3.2) * (0.28 + 0.88 * ndotl)
    planet += rim[..., None] * np.array([82.0, 194.0, 255.0])

    # Soft outer atmospheric halo outside r = 1
    outside = r > 1.0
    halo_col = np.array([72.0, 178.0, 248.0], dtype=np.float32)
    planet[outside] = halo_col * (0.45 + 0.55 * np.clip(-0.56 * x[outside] - 0.34 * y[outside] + 0.55, 0.0, 1.0))[..., None]
    alpha = np.where(r <= 1.0, 255.0, np.exp(-np.maximum(0.0, r - 1.0) * 78.0) * 230.0)

    orb = Image.fromarray(np.dstack([planet, alpha]).clip(0, 255).astype(np.uint8), mode="RGBA")
    orb.save(root / "naboo.png")


def build_galaxy_map():
    rng = np.random.default_rng(1138)
    size = 1024
    y, x = np.mgrid[-1:1:complex(size), -1:1:complex(size)].astype(np.float32)
    r = np.hypot(x, y)
    theta = np.arctan2(y, x)

    clump = fbm(rng, size, [(8, 0.32), (22, 0.28), (64, 0.24), (180, 0.16)])
    dust_n = fbm(rng, size, [(10, 0.30), (28, 0.30), (88, 0.24), (240, 0.16)])
    neb_n = fbm(rng, size, [(12, 0.40), (36, 0.35), (108, 0.25)])

    # Barred galactic core + 4-arm logarithmic spiral structure
    bar_ang = -0.34
    bx = x * np.cos(bar_ang) + y * np.sin(bar_ang)
    by = -x * np.sin(bar_ang) + y * np.cos(bar_ang)
    bar = np.exp(-((bx / 0.20) ** 2 + (by / 0.085) ** 2))
    core = np.exp(-((r / 0.155) ** 1.65))
    inner_bulge = np.exp(-((r / 0.34) ** 1.45)) * 0.42

    log_r = np.log(np.maximum(r, 0.035))
    # Two strong primary arms + two delicate secondary arms
    arm_phase_2 = 2.0 * (theta - 2.65 * log_r) + 0.55 * (clump - 0.5)
    arm_phase_4 = 4.0 * (theta - 2.65 * log_r + 0.72) + 0.65 * (clump - 0.5)
    primary_arms = (0.5 + 0.5 * np.cos(arm_phase_2)) ** 2.6
    secondary_arms = (0.5 + 0.5 * np.cos(arm_phase_4)) ** 3.8 * 0.48
    arm_env = np.clip((r - 0.06) / 0.14, 0.0, 1.0) * np.exp(-((r / 0.74) ** 2.2))
    arms = (primary_arms + secondary_arms) * arm_env * (0.52 + 0.92 * clump)

    # Dark dust lanes hugging inner concave edge of primary spiral arms
    dust_phase = 2.0 * (theta - 2.65 * log_r + 0.24) + 0.45 * (dust_n - 0.5)
    dust = ((0.5 + 0.5 * np.cos(dust_phase)) ** 5.0) * arm_env * (0.45 + 0.85 * dust_n)

    # Outer faint star halo disc
    disc = np.exp(-((r / 0.68) ** 2.1)) * 0.24 * (0.65 + 0.6 * clump)

    # Compose colors: warm golden core -> crisp pale-blue inner arms -> cobalt/indigo outer arms
    rgb = np.zeros((size, size, 3), dtype=np.float32)
    rgb += (core * 1.15 + bar * 0.62)[..., None] * np.array([255.0, 224.0, 168.0])
    rgb += inner_bulge[..., None] * np.array([196.0, 182.0, 212.0])
    arm_tint = np.clip(1.0 - r * 1.05, 0.0, 1.0)[..., None] * np.array([172.0, 214.0, 255.0]) + \
               np.clip(r * 1.05, 0.0, 1.0)[..., None] * np.array([76.0, 134.0, 232.0])
    rgb += arms[..., None] * arm_tint * 1.12
    rgb += disc[..., None] * np.array([62.0, 96.0, 178.0])

    # H-II emission nebulae (rose-magenta & cyan star-forming clouds embedded along spiral arms)
    rose_neb = np.clip((neb_n - 0.58) * 3.8, 0.0, 1.0) * primary_arms * arm_env
    cyan_neb = np.clip((0.42 - neb_n) * 3.8, 0.0, 1.0) * (primary_arms + secondary_arms) * arm_env
    rgb += rose_neb[..., None] * np.array([185.0, 74.0, 146.0]) * 0.72
    rgb += cyan_neb[..., None] * np.array([64.0, 218.0, 236.0]) * 0.62

    # Apply subtle dark dust attenuation for rich telescopic depth
    rgb *= (1.0 - np.clip(dust * 0.52, 0.0, 0.58))[..., None]

    # Sprinkle thousands of crisp sub-pixel star clusters biased along the arms & core
    density = np.clip(core * 0.9 + arms * 1.15 + disc * 0.5, 0.0, 1.5)
    star_field = np.zeros((size, size, 3), dtype=np.float32)
    star_count = 4200
    angles = rng.uniform(0.0, 2.0 * np.pi, star_count)
    radii = np.clip(rng.beta(1.5, 2.3, star_count) * 0.94, 0.01, 0.94)
    # Pull stars gently toward nearest spiral arm
    sx = np.clip(((radii * np.cos(angles) + 1.0) * 0.5 * size).astype(int), 2, size - 3)
    sy = np.clip(((radii * np.sin(angles) + 1.0) * 0.5 * size).astype(int), 2, size - 3)
    keep = rng.random(star_count) < np.clip(0.18 + density[sy, sx] * 0.95, 0.0, 1.0)
    pal = np.array([
        [255, 245, 224], [190, 224, 255], [255, 214, 165], [148, 206, 255], [255, 198, 226]
    ], dtype=np.float32)
    for px, py in zip(sx[keep], sy[keep]):
        bright = float(rng.uniform(0.45, 1.25) ** 1.6)
        col = pal[int(rng.integers(0, len(pal)))] * bright
        star_field[py, px] += col
        if bright > 0.95:
            star_field[py - 1:py + 2, px - 1:px + 2] += col * 0.34

    # Soft bloom on stars
    star_img = Image.fromarray(star_field.clip(0, 255).astype(np.uint8))
    star_glow = np.asarray(star_img.filter(ImageFilter.GaussianBlur(1.4)), dtype=np.float32)
    rgb += star_field * 0.85 + star_glow * 0.55

    # Clean circular edge fade so no bounding square is ever visible
    edge_fade = np.clip((0.96 - r) / 0.24, 0.0, 1.0) ** 1.6
    lum = np.max(rgb, axis=2) / 255.0
    alpha = np.clip((lum * 1.45 + core * 0.9 + arms * 0.75 + disc * 0.55) * 255.0 * edge_fade, 0.0, 255.0)
    rgb *= edge_fade[..., None]

    gal = Image.fromarray(np.dstack([rgb, alpha]).clip(0, 255).astype(np.uint8), mode="RGBA")
    gal.save(root / "galaxy_map.png")


if __name__ == "__main__":
    build_naboo()
    build_galaxy_map()
    print("Generated naboo.png and galaxy_map.png in", root)
