"""Synthesize Force Lightning cues (ignition, sustained electric loop, and release discharge)."""
import json
from pathlib import Path

import numpy as np
import soundfile as sf

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
folder = root / 'sounds/force'
folder.mkdir(exist_ok=True, parents=True)
events = json.loads((root / 'sounds.json').read_text(encoding='utf-8')) if (root / 'sounds.json').exists() else {}
rate = 44100
rng = np.random.default_rng(1977)
tau = 2 * np.pi


def fft_filter(sig, lo=None, hi=None):
    n = len(sig)
    freqs = np.fft.rfftfreq(n, 1.0 / rate)
    spec = np.fft.rfft(sig)
    gain = np.ones_like(freqs)
    if lo is not None and lo > 0:
        skirt = lo * 0.25
        gain *= np.clip((freqs - (lo - skirt)) / max(1.0, 2.0 * skirt), 0.0, 1.0)
    if hi is not None:
        skirt = hi * 0.22
        gain *= np.clip(((hi + skirt) - freqs) / max(1.0, 2.0 * skirt), 0.0, 1.0)
    return np.fft.irfft(spec * gain, n=n)


def band_noise(n, lo=None, hi=None):
    return fft_filter(rng.standard_normal(n), lo, hi)


def loop_noise(n, lo, hi):
    fade = min(n // 4, int(0.30 * rate))
    raw = band_noise(n + fade, lo, hi)
    out = raw[:n].copy()
    w = np.linspace(0.0, 1.0, fade)
    out[:fade] = out[:fade] * w + raw[n:n + fade] * (1.0 - w)
    return out


def add_room(sig):
    out = sig.copy()
    for sec, g in [(0.033, 0.18), (0.079, 0.12), (0.141, 0.07)]:
        d = int(rate * sec)
        if d < len(out):
            out[d:] += sig[:-d] * g
    return out


def save_ogg(name, signal, level, loop=False):
    if not loop:
        signal = add_room(signal)
        fade_in = min(100, len(signal) // 8)
        fade_out = min(1400, len(signal) // 4)
        signal[:fade_in] *= np.linspace(0.0, 1.0, fade_in)
        signal[-fade_out:] *= np.linspace(1.0, 0.0, fade_out)
    signal = np.tanh(signal * 1.2)
    peak = np.max(np.abs(signal))
    if peak > 1e-6:
        signal = signal * (level / peak)
    path = folder / f'{name}.ogg'
    for attempt in range(4):
        sf.write(path, signal * (0.92 ** attempt), rate, subtype='VORBIS')
        if np.max(np.abs(sf.read(path)[0])) < 0.995:
            break
    assert np.max(np.abs(sf.read(path)[0])) < 1.0
    events[name] = {'subtitle': f'subtitles.pinnacleofpower.{name}',
                    'sounds': [f'pinnacleofpower:force/{name}']}


# ---- 1. Force Lightning Ignition (0.75s) ----
t = np.arange(int(0.75 * rate)) / rate
snap = (1.1 * band_noise(len(t), 1600, 11500) + 0.65 * band_noise(len(t), 400, 1400)) * np.exp(-26 * t)
boom_freq = 38.0 + 30.0 * np.exp(-9 * t)
boom = 0.95 * np.sin(np.cumsum(boom_freq) * tau / rate) * np.exp(-4.5 * t)
sizzle_env = np.clip(t / 0.05, 0, 1) * np.exp(-2.8 * np.maximum(0, t - 0.06))
sizzle = (0.75 * band_noise(len(t), 1500, 6200) + 0.45 * np.sin(tau * 108 * t)) * sizzle_env
pops = np.zeros_like(t)
for p_t in rng.uniform(0.01, 0.45, size=18):
    pops += np.exp(-((t - p_t) / 0.0028) ** 2) * rng.choice([-1.0, 1.0]) * rng.uniform(0.4, 0.9)
pops = fft_filter(pops, 1200, 9500) * np.exp(-3.2 * t)
save_ogg('force_start', snap + boom + sizzle + 0.75 * pops, 0.86)

# ---- 2. Force Lightning Sustained Loop (2.0s seamless) ----
T_LOOP = 2.0
t_l = np.arange(int(T_LOOP * rate)) / rate
hum_e = (0.55 * np.sin(tau * 54.0 * t_l)
         + 0.72 * np.sin(tau * 108.0 * t_l + 0.35 * np.sin(tau * 4.0 * t_l))
         + 0.48 * np.sin(tau * 162.0 * t_l)
         + 0.24 * np.sin(tau * 270.0 * t_l)) * (0.86 + 0.14 * np.cos(tau * 5.0 * t_l))
shriek = 0.85 * loop_noise(len(t_l), 1400, 5800) * (0.78 + 0.22 * np.sin(tau * 7.0 * t_l))
rumble = 0.50 * loop_noise(len(t_l), 140, 650)
crackle = np.zeros_like(t_l)
for p_t in rng.uniform(0.08, T_LOOP - 0.08, size=64):
    crackle += np.exp(-((t_l - p_t) / 0.0024) ** 2) * rng.choice([-1.0, 1.0]) * rng.uniform(0.45, 1.0)
crackle = fft_filter(crackle, 1200, 9800)
save_ogg('force_loop', hum_e + shriek + rumble + 0.90 * crackle, 0.74, loop=True)

# ---- 3. Force Lightning Release Discharge (1.10s) ----
t_r = np.arange(int(1.10 * rate)) / rate
crack = (1.15 * band_noise(len(t_r), 1400, 12500) + 0.7 * band_noise(len(t_r), 300, 1200)) * np.exp(-18 * t_r)
shock_freq = 28.0 + 44.0 * np.exp(-6.5 * t_r)
shock = 1.0 * np.sin(np.cumsum(shock_freq) * tau / rate) * np.exp(-3.4 * t_r)
thunder = 0.85 * band_noise(len(t_r), 55, 850) * np.exp(-3.1 * t_r)
tail_pops = np.zeros_like(t_r)
for p_t in rng.uniform(0.03, 0.65, size=20):
    tail_pops += np.exp(-((t_r - p_t) / 0.0032) ** 2) * rng.choice([-1.0, 1.0]) * rng.uniform(0.3, 0.8)
tail_pops = fft_filter(tail_pops, 1000, 8800) * np.exp(-4.0 * t_r)
save_ogg('force_release', crack + shock + thunder + 0.70 * tail_pops, 0.88)

(root / 'sounds.json').write_text(json.dumps(events, indent=2) + '\n', encoding='utf-8')
print("Generated force lightning sounds in", folder)
