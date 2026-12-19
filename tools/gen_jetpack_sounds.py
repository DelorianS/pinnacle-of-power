import pathlib
import numpy as np
import soundfile as sf

SR = 44100
OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/pinnacleofpower/sounds/jetpack"
OUT.mkdir(parents=True, exist_ok=True)


def normalize(audio: np.ndarray, peak: float = 0.88) -> np.ndarray:
    m = float(np.max(np.abs(audio)))
    if m > 1e-6:
        audio = audio * (peak / m)
    return audio.astype(np.float32)


def bandpass(x: np.ndarray, lo: float, hi: float) -> np.ndarray:
    freqs = np.fft.rfftfreq(len(x), 1.0 / SR)
    spec = np.fft.rfft(x)
    mask = (freqs >= lo) & (freqs <= hi)
    taper = np.zeros_like(freqs)
    bw = max(lo * 0.25, 40.0)
    rise = np.clip((freqs - (lo - bw)) / bw, 0.0, 1.0)
    fall = np.clip(((hi + bw) - freqs) / bw, 0.0, 1.0)
    taper = np.where(mask, 1.0, np.minimum(rise, fall))
    return np.fft.irfft(spec * taper, n=len(x))


def make_ignite(rng: np.random.Generator) -> np.ndarray:
    n = int(SR * 0.45)
    t = np.linspace(0.0, 0.45, n, endpoint=False)
    # Metallic valve click at t=0 + rapid igniter spark
    snap = np.exp(-t * 140.0) * (np.sin(2 * np.pi * 1650 * t) + 0.6 * np.sin(2 * np.pi * 2420 * t))
    # Turbine spin-up sweep
    freq = 90.0 + 260.0 * (1.0 - np.exp(-t * 9.0))
    phase = 2 * np.pi * np.cumsum(freq) / SR
    turbine = 0.45 * np.sin(phase) + 0.22 * np.sin(phase * 2.02)
    # Whoosh noise burst
    noise = rng.standard_normal(n)
    whoosh = bandpass(noise, 180.0, 3400.0) * (1.0 - np.exp(-t * 32.0)) * np.exp(-t * 4.5)
    low_boom = bandpass(noise, 55.0, 260.0) * np.exp(-t * 7.5) * 1.4
    out = snap * 0.65 + (turbine * (1.0 - np.exp(-t * 25.0)) * np.exp(-t * 3.8)) * 0.45 + whoosh * 0.9 + low_boom
    # Clean fade out at end
    fade = np.minimum(1.0, np.linspace(0.0, 1.0, int(SR * 0.04)))
    out[-len(fade):] *= fade[::-1]
    return normalize(out, 0.88)


def make_thrust_loop(rng: np.random.Generator) -> np.ndarray:
    dur = 2.0
    n = int(SR * dur)
    t = np.linspace(0.0, dur, n, endpoint=False)
    # Periodic noise buffer via FFT random phases at integer-harmonic bins -> 100% seamless loop
    freqs = np.fft.rfftfreq(n, 1.0 / SR)
    mag = np.zeros_like(freqs)
    mag[(freqs >= 65.0) & (freqs <= 240.0)] = 1.6
    mag[(freqs > 240.0) & (freqs <= 1200.0)] = 0.9
    mag[(freqs > 1200.0) & (freqs <= 4200.0)] = 0.45
    phases = rng.uniform(0.0, 2 * np.pi, len(freqs))
    phases[0] = 0.0
    phases[-1] = 0.0
    spec = mag * np.exp(1j * phases)
    roar = np.fft.irfft(spec, n=n)
    roar /= np.max(np.abs(roar)) + 1e-6

    # Integer-cycle harmonics so phase matches seamlessly at t=0 and t=2.0
    mod = 1.0 + 0.08 * np.sin(2 * np.pi * 4.0 * t) + 0.04 * np.sin(2 * np.pi * 11.0 * t)
    whine = 0.14 * np.sin(2 * np.pi * 220.0 * t) + 0.08 * np.sin(2 * np.pi * 440.0 * t) + 0.05 * np.sin(2 * np.pi * 660.0 * t)
    rumble = 0.35 * np.sin(2 * np.pi * 55.0 * t) + 0.20 * np.sin(2 * np.pi * 82.5 * t)
    out = (roar * 0.78 + whine + rumble) * mod
    return normalize(out, 0.82)


def make_missile_launch(rng: np.random.Generator) -> np.ndarray:
    dur = 0.95
    n = int(SR * dur)
    t = np.linspace(0.0, dur, n, endpoint=False)
    # Pneumatic tube eject thump + metallic latch
    thump = np.exp(-t * 36.0) * np.sin(2 * np.pi * np.cumsum(150.0 * np.exp(-t * 14.0) + 45.0) / SR)
    latch = np.exp(-t * 180.0) * np.sin(2 * np.pi * 1950.0 * t)
    # Rocket ignition scream & Doppler fly-away whoosh
    noise = rng.standard_normal(n)
    jet_hi = bandpass(noise, 900.0, 6200.0) * np.clip(t / 0.05, 0.0, 1.0) * np.exp(-t * 2.7)
    jet_mid = bandpass(noise, 180.0, 1100.0) * np.clip(t / 0.04, 0.0, 1.0) * np.exp(-t * 3.1)
    # Falling pitch Doppler screech
    scream_f = 980.0 * np.exp(-t * 1.45) + 320.0
    scream = np.sin(2 * np.pi * np.cumsum(scream_f) / SR) * np.exp(-t * 3.2) * 0.25
    out = thump * 0.95 + latch * 0.45 + jet_hi * 0.72 + jet_mid * 0.85 + scream
    fade = np.linspace(1.0, 0.0, int(SR * 0.06))
    out[-len(fade):] *= fade
    return normalize(out, 0.90)


def make_missile_explode(rng: np.random.Generator) -> np.ndarray:
    dur = 1.2
    n = int(SR * dur)
    t = np.linspace(0.0, dur, n, endpoint=False)
    noise = rng.standard_normal(n)
    # Concussion bass punch
    sub_f = 135.0 * np.exp(-t * 16.0) + 36.0
    punch = np.sin(2 * np.pi * np.cumsum(sub_f) / SR) * np.exp(-t * 4.5) * 1.15
    # Crisp mid blast + shrapnel crackle + deep reverberant tail
    crack = bandpass(noise, 1200.0, 7000.0) * np.exp(-t * 14.0) * 0.95
    boom = bandpass(noise, 45.0, 420.0) * np.exp(-t * 2.8) * 1.1
    debris = bandpass(noise, 400.0, 2600.0) * np.exp(-t * 4.8) * 0.65
    out = punch + crack + boom + debris
    fade = np.linspace(1.0, 0.0, int(SR * 0.08))
    out[-len(fade):] *= fade
    return normalize(out, 0.92)


def main():
    rng = np.random.default_rng(20020516)
    sf.write(OUT / "ignite.ogg", make_ignite(rng), SR, format="OGG", subtype="VORBIS")
    sf.write(OUT / "thrust_loop.ogg", make_thrust_loop(rng), SR, format="OGG", subtype="VORBIS")
    sf.write(OUT / "missile_launch.ogg", make_missile_launch(rng), SR, format="OGG", subtype="VORBIS")
    sf.write(OUT / "missile_explode.ogg", make_missile_explode(rng), SR, format="OGG", subtype="VORBIS")
    print("Generated jetpack .ogg files in", OUT)


if __name__ == "__main__":
    main()
