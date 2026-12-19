"""Generate original mono saber cues and the analytic blade trail masks."""
import json
from pathlib import Path

import numpy as np
import soundfile as sf
from PIL import Image

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"
folder = root / "sounds/saber"
folder.mkdir(exist_ok=True, parents=True)
events = json.loads((root / "sounds.json").read_text(encoding="utf-8"))
rate = 44100
tau = 2 * np.pi


def time(seconds):
    return np.arange(round(rate * seconds)) / rate


def phase(frequency):
    return np.cumsum(frequency) * tau / rate


def band_noise(t, low, high):
    """Band-limit noise, then normalize by RMS so different bands mix predictably."""
    freq = np.fft.rfftfreq(len(t), 1 / rate)
    source = np.fft.rfft(rng.standard_normal(len(t)))
    mask = (1 - np.exp(-(freq / low) ** 4)) * np.exp(-(freq / high) ** 4)
    filtered = np.fft.irfft(source * mask, n=len(t))
    return filtered / np.std(filtered)


def motor(p, load=0.0):
    modulation = .24 * np.sin(2 * p + .6) + (.13 + .54 * load) * np.sin(4 * p)
    return (.28 * np.sin(p) + .51 * np.sin(2 * p + modulation)
            + .23 * np.sin(3 * p + modulation) + .17 * np.sin(5 * p + 1.5 * modulation)
            + .085 * np.sin(9 * p + 2 * modulation))


def save(name, signal, peak, loop=False):
    if not loop:
        # Leave the first strike sharp while preventing clicks at zero and the tail.
        signal[:48] *= np.linspace(0, 1, 48)
        signal[-882:] *= np.linspace(1, 0, 882)
    signal = np.tanh(signal)
    signal *= peak / np.max(np.abs(signal))
    path = folder / f"{name}.ogg"
    sf.write(path, signal, rate, subtype="VORBIS")
    decoded, sample_rate = sf.read(path)
    assert decoded.ndim == 1 and sample_rate == rate
    assert np.max(np.abs(decoded)) < 1
    return f"pinnacleofpower:saber/{name}"


def event(name, paths, subtitle=None):
    events[name] = {"subtitle": "subtitles.pinnacleofpower." + (subtitle or name), "sounds": paths}


# Plasma snap, a fast descending whistle and two fading reflections.
rng = np.random.default_rng(313)
ricochets = []
for i, pitch in enumerate((1, .84, 1.16)):
    t = time(.59)
    crack = .76 * band_noise(t, 1700, 9600) * np.exp(-t * 89)
    body = .89 * np.sin(phase(94 + 298 * np.exp(-t * 64))) * np.exp(-t * 28)
    chirp = phase(pitch * (340 + 2390 * np.exp(-t * 21) + 58 * np.sin(tau * 22 * t) * np.exp(-t * 9)))
    ring = np.sin(chirp + .95 * np.sin(chirp * 1.43) * np.exp(-t * 14))
    bolt = (.84 * ring + .27 * band_noise(t, 740, 4100)) * (1 - np.exp(-t * 240)) * np.exp(-t * 12)
    cue = crack + body + bolt
    for delay, gain in ((.093, .21), (.181, .09)):
        n = round(delay * rate)
        cue[n:] += gain * bolt[:-n]
    ricochets.append(save(f"ricochet{i+1}", cue, .73))
event("saber_ricochet", ricochets)

rng = np.random.default_rng(909)
# Integer cycles over four seconds keep the motors and modulation seamless.
t = time(4)
p = tau * 59 * t + .19 * np.sin(tau * 1.5 * t)
q = tau * 60.25 * t + .12 * np.cos(tau * 2.25 * t)
hum = (motor(p) * .59 + motor(q + .38) * .46) * (.91 + .09 * np.cos(tau * 4.25 * t))
hum += .047 * band_noise(t, 520, 1900) * (.6 + .4 * np.sin(4 * p) ** 2)
event("saber_hum", [save("hum", hum, .48, loop=True)])

t = time(.64)
strike = band_noise(t, 1300, 8300) * np.exp(-t * 68)
plasma = band_noise(t, 490, 4800) * (1 - np.exp(-t * 125)) * np.exp(-t * 11)
ignition = phase(58 + 92 * (1 - np.exp(-t * 63)) * np.exp(-t * 9))
flare = motor(ignition, np.exp(-t * 6)) * (1 - np.exp(-t * 98)) * np.exp(-t * 5)
thump = np.sin(phase(68 + 100 * np.exp(-t * 44))) * np.exp(-t * 24)
event("saber_ignite", [save("ignite", .64 * strike + .37 * plasma + flare + .58 * thump, .83)])

t = time(.47)
collapse = phase(29 + 57 * np.exp(-t * 8))
suck = band_noise(t, 640, 4100) * np.exp(-t * 15)
latch = band_noise(t, 730, 3600) * np.exp(-((t - .168) / .012) ** 2)
event("saber_extinguish", [save("extinguish",
      1.1 * motor(collapse, .25) * np.exp(-t * 8) + .28 * suck + .26 * latch, .70)])

t = time(.41)
clashes = []
for variant in range(3):
    snap = band_noise(t, 1500, 9700) * np.exp(-t * 62)
    body = np.sin(phase(65 + 109 * np.exp(-t * 42))) * np.exp(-t * 22)
    ring = np.sin(phase(1080 + variant * 145 + 620 * np.exp(-t * 42))) * np.exp(-t * 19)
    sparks = np.zeros_like(t)
    for offset in rng.uniform(.018, .18, 9):
        sparks += rng.uniform(.16, .56) * np.exp(-((t - offset) / .0018) ** 2) * np.exp(-offset * 8)
    fizz = band_noise(t, 890, 6500) * (sparks + .17 * np.exp(-t * 10))
    name = "clash" if variant == 0 else f"clash{variant + 1}"
    clashes.append(save(name, .58 * snap + .95 * body + .29 * ring + fizz, .84))
event("saber_clash", clashes)

t = time(.72)
shock = np.sin(phase(44 + 58 * np.exp(-t * 17))) * np.exp(-t * 7)
recoil = motor(phase(52 + 86 * np.exp(-t * 12)), .45) * np.exp(-t * 7)
crackle = band_noise(t, 950, 7500) * np.exp(-t * 10) * (.7 + .3 * np.sin(tau * 33 * t))
event("saber_surge", [save("surge", 1.3 * shock + .72 * recoil + .28 * crackle, .87)])


def pass_by(t, center, width, base, roughness):
    x = (t - center) / width
    envelope = np.exp(-(x / np.where(x < 0, .78, 1.36)) ** 2)
    # Rapid drop after the blade crosses the listener, with a brighter approach.
    doppler = 1.0 - .45 * np.tanh(1.9 * x) + .26 * np.exp(-((x + .42) / .8) ** 2)
    flutter = roughness * 24 * np.sin(tau * 41 * t)
    sweep = motor(phase(base * doppler + flutter), .57 * envelope + roughness)
    air = band_noise(t, 330, 2450) * .24
    sizzle = band_noise(t, 1000, 5200) * (.084 + .19 * roughness)
    return (1.14 * sweep + air + sizzle) * envelope


t = time(.49)
for design, base, width, roughness in [
    ("solstice", 98, .053, .05),
    ("cinderwake", 63, .074, .52),
    ("vesper", 85, .049, .12),
]:
    swings = []
    for variant in range(3):
        frequency = base * (1 + (variant - 1) * .065)
        center = .082 + variant * .009
        signal = pass_by(t, center, width, frequency, roughness)
        if design == "vesper":
            signal += .78 * pass_by(t, center + .105, width * .94, frequency * 1.14, roughness)
        name = f"{design}_swing" + (str(variant + 1) if variant else "")
        swings.append(save(name, signal, .77))
    event(f"{design}_swing", swings, "saber_swing")

# Workshop banks. Integer cycle counts keep both carriers and modulation periodic.
rng = np.random.default_rng(711)
for bank, base, grit, chime in [('forge', 49, .34, .06), ('prism', 98, .07, .44), ('storm', 69, .88, .15)]:
    t = time(4)
    p = tau * base * t + .12 * np.sin(tau * 3 * t)
    load = .54 + .4 * np.sin(tau * 5.25 * t)
    buzz = np.sin(p * 6 + 1.7 * np.sin(p * 7)) * load
    carrier = motor(p, grit * load) + .42 * motor(p + tau * 1.5 * t)
    hum = carrier + chime * np.sin(4 * p + tau * .5 * t) + grit * (.33 * buzz + .13 * band_noise(t, 350, 1450))
    event('saber_hum_' + bank, [save('hum_' + bank, hum, .48, loop=True)], 'saber_hum')
    for on in (True, False):
        t = time(.88 if on else .63)
        sweep = np.exp(-t * (7 if on else 10))
        hz = base * (1 + 6 * sweep if on else .42 + 2.9 * sweep)
        rise = np.sin(phase(base * (2 + 12 * (1 - sweep)))) * np.exp(-t * 6)
        snap = band_noise(t, 850, 7400) * np.exp(-t * 48)
        arc = band_noise(t, 200, 2400) * (.18 + grit * .52) * sweep
        body = motor(phase(hz), grit) * np.exp(-t * (4 if on else 7))
        overtone = np.sin(phase(hz * 3.02)) * np.exp(-t * 5)
        x = body + arc + .62 * snap + chime * overtone + (.38 * rise if on else 0)
        if bank == 'storm':
            x += .43 * np.roll(snap, int(rate * .089))
        if bank == 'forge':
            x += .81 * np.sin(phase(43 + 128 * sweep)) * np.exp(-t * 7)
        cue = 'ignite' if on else 'extinguish'
        event('saber_' + cue + '_' + bank, [save(cue + '_' + bank, x, .82)], 'saber_' + cue)

(root / "sounds.json").write_text(json.dumps(events, indent=2) + "\n", encoding="utf-8")

# Analytic alpha masks for Epic Fight's swept blade surface.
v, u = np.mgrid[0:1:128j, 0:1:256j]
for design in ['solstice', 'vesper', 'cinderwake']:
    d = np.minimum(v, 1 - v) * 2 if design == 'vesper' else v
    a = .34 * np.exp(-d * 2.9) + .7 * np.exp(-((d - .025) / .018) ** 2)
    a += .54 * np.exp(-((d - .085) / .016) ** 2)
    if design == 'cinderwake':
        a += .28 * (1 - d) ** 2 * (1 + np.sin(83 * d + 1.9 * np.sin(18 * u + 8 * d)))
    elif design == 'vesper':
        a += .46 * np.exp(-((d - .23 - .12 * np.cos(9 * u)) / .024) ** 2)
        a *= np.clip((.76 - d) * 6, 0, 1)
    else:
        a += .5 * np.exp(-((d - .25 + .20 * u) / .017) ** 2)
    alpha = np.clip(a * np.sqrt(u) * (1 - d ** 3), 0, 1)
    mask = np.full((*d.shape, 4), 255, dtype=np.uint8)
    mask[:, :, 3] = (255 * alpha).astype(np.uint8)
    Image.fromarray(mask).save(root / 'textures/fx' / (design + '_wake.png'))
