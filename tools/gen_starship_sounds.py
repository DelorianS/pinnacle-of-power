"""Synthesises the starship sounds: engine loops, lift-off and touchdown, boost, hyperspace and hull hits.

Everything is generated from oscillators and filtered noise, so the files are original. Output is mono
(positional in game) 44.1 kHz Ogg Vorbis under assets/pinnacleofpower/sounds/starship.

    python tools/gen_starship_sounds.py
"""
import pathlib

import numpy as np
import soundfile as sf

SR = 44100
OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/pinnacleofpower/sounds/starship"


def normalize(x, peak=0.88):
    m = float(np.max(np.abs(x)))
    return (x * (peak / m) if m > 1e-9 else x).astype(np.float32)


def timeline(dur):
    n = int(SR * dur)
    return np.arange(n) / SR


def shaped_noise(n, bands, rng):
    """Noise built in the frequency domain. Its length is one period, so it also loops cleanly."""
    freqs = np.fft.rfftfreq(n, 1 / SR)
    mag = np.zeros_like(freqs)
    for lo, hi, gain in bands:
        mag = np.where((freqs >= lo) & (freqs <= hi), np.maximum(mag, gain), mag)
    spec = mag * np.exp(1j * rng.uniform(0, 2 * np.pi, len(freqs)))
    spec[0] = 0
    out = np.fft.irfft(spec, n=n)
    return out / (np.max(np.abs(out)) + 1e-9)


def bandpass(x, lo, hi):
    freqs = np.fft.rfftfreq(len(x), 1 / SR)
    bw = max(lo * .3, 30)
    gain = np.clip(np.minimum((freqs - (lo - bw)) / bw, ((hi + bw) - freqs) / bw), 0, 1)
    return np.fft.irfft(np.fft.rfft(x) * gain, n=len(x))


def sweep(freq):
    """Phase of an oscillator whose frequency follows an array."""
    return 2 * np.pi * np.cumsum(freq) / SR


def fades(x, attack=.01, release=.05):
    a, r = int(SR * attack), int(SR * release)
    if a:
        x[:a] *= np.linspace(0, 1, a)
    if r:
        x[-r:] *= np.linspace(1, 0, r)
    return x


def whole(f, dur):
    """Rounds a loop frequency to a whole number of cycles so the loop has no seam."""
    return round(f * dur) / dur


# ------------------------------------------------------------------ loops

def wayfarer_engine(rng):
    """A clean ion drive: an airy tone stack over a soft hiss, with a slow beat between two close partials."""
    dur = 2.0
    t = timeline(dur)
    base = whole(96, dur)
    tone = (.42 * np.sin(2 * np.pi * base * t) + .24 * np.sin(2 * np.pi * whole(base * 2.01, dur) * t)
            + .12 * np.sin(2 * np.pi * whole(base * 3, dur) * t)
            + .09 * np.sin(2 * np.pi * whole(base * 6, dur) * t + .7)
            + .05 * np.sin(2 * np.pi * whole(base * 9.02, dur) * t))
    whine = .07 * np.sin(2 * np.pi * whole(1480, dur) * t) * (1 + .5 * np.sin(2 * np.pi * whole(3, dur) * t))
    hiss = shaped_noise(len(t), [(200, 900, .9), (900, 4200, .55), (4200, 9000, .18)], rng)
    breath = 1 + .14 * np.sin(2 * np.pi * whole(1.5, dur) * t) + .06 * np.sin(2 * np.pi * whole(7, dur) * t)
    return normalize((tone + whine + .38 * hiss) * breath, .8)


def falcon_engine(rng):
    """A heavy freighter: a low, uneven rumble with a growling sub tone and a rattle in the plating."""
    dur = 3.0
    t = timeline(dur)
    base = whole(41, dur)
    growl = (.55 * np.sin(2 * np.pi * base * t) + .34 * np.sign(np.sin(2 * np.pi * whole(base * 2, dur) * t)) * .35
             + .22 * np.sin(2 * np.pi * whole(base * 3.0, dur) * t + 1.1)
             + .12 * np.sin(2 * np.pi * whole(base * 5, dur) * t))
    roar = shaped_noise(len(t), [(30, 160, 1.0), (160, 700, .7), (700, 2400, .3), (2400, 6000, .08)], rng)
    throb = 1 + .22 * np.sin(2 * np.pi * whole(2.33, dur) * t) + .1 * np.sin(2 * np.pi * whole(5.67, dur) * t + 2)
    rattle = shaped_noise(len(t), [(1800, 3800, 1)], rng) * np.maximum(0, np.sin(2 * np.pi * whole(13, dur) * t)) ** 6
    return normalize((growl + .7 * roar) * throb + .16 * rattle, .82)


def transport_engine(rng):
    """Twin turbines over a beating repulsor field, for the troop transport's hover."""
    dur = 2.0
    t = timeline(dur)
    turbine = (.25 * np.sin(2 * np.pi * whole(612, dur) * t) + .16 * np.sin(2 * np.pi * whole(618, dur) * t)
               + .1 * np.sin(2 * np.pi * whole(1236, dur) * t))
    field = .45 * np.sin(2 * np.pi * whole(58, dur) * t) + .2 * np.sin(2 * np.pi * whole(116, dur) * t)
    wash = shaped_noise(len(t), [(60, 400, 1.0), (400, 2000, .55), (2000, 6000, .2)], rng)
    beat = 1 + .3 * np.sin(2 * np.pi * whole(4, dur) * t)
    return normalize((field + .8 * wash) * beat + turbine, .8)


# ------------------------------------------------------------------ one-shots

def boost(rng, low):
    """Afterburner kick: a thump, an ignition crack and a rising roar that settles."""
    dur = 1.4
    t = timeline(dur)
    n = len(t)
    noise = rng.standard_normal(n)
    f0 = 42 if low else 70
    thump = np.sin(sweep(f0 + 110 * np.exp(-t * 18))) * np.exp(-t * 9)
    crack = bandpass(noise, 1500, 7000) * np.exp(-t * 45)
    rise = f0 * 2 + (f0 * 5) * (1 - np.exp(-t * 6))
    tone = (np.sin(sweep(rise)) * .4 + np.sin(sweep(rise * 2.02)) * .2) * (1 - np.exp(-t * 20)) * np.exp(-t * 1.8)
    roar = bandpass(noise, 90 if low else 160, 2600 if low else 4200) * (1 - np.exp(-t * 14)) * np.exp(-t * 2.2)
    out = 1.1 * thump + .35 * crack + tone + .9 * roar
    return normalize(fades(out, .002, .12), .9)


def takeoff(rng, low):
    """Repulsors spool up and the hull lifts: a rising hum, gear clunk and a long whoosh."""
    dur = 2.6 if low else 2.0
    t = timeline(dur)
    n = len(t)
    noise = rng.standard_normal(n)
    k = .6 if low else 1
    spool = 60 * k + 240 * k * (1 - np.exp(-t * 1.6))
    hum = (np.sin(sweep(spool)) * .5 + np.sin(sweep(spool * 1.5)) * .22 + np.sin(sweep(spool * 3.01)) * .1)
    hum *= np.clip(t * 3, 0, 1) * np.exp(-np.maximum(0, t - dur * .6) * 3)
    clunk_at = dur * .45
    ct = np.maximum(0, t - clunk_at)
    clunk = (t > clunk_at) * (np.sin(2 * np.pi * 95 * k * ct) * np.exp(-ct * 30)
                              + .5 * bandpass(noise, 600, 2400) * np.exp(-ct * 60))
    wash = bandpass(noise, 80, 1800 if low else 3000) * np.clip(t / (dur * .5), 0, 1) ** 2 * np.exp(-np.maximum(0, t - dur * .55) * 2.4)
    hiss = bandpass(noise, 3000, 8000) * np.exp(-np.abs(t - .25) * 8) * .25
    return normalize(fades(hum + .7 * clunk + .85 * wash + hiss, .02, .25), .86)


def landing(rng, low):
    """Repulsors wind down, the gear touches with a hydraulic thunk and the vents hiss."""
    dur = 2.2 if low else 1.7
    t = timeline(dur)
    n = len(t)
    noise = rng.standard_normal(n)
    k = .6 if low else 1
    fall = 300 * k - 220 * k * (1 - np.exp(-t * 2.2))
    hum = (np.sin(sweep(fall)) * .45 + np.sin(sweep(fall * 1.5)) * .2) * np.exp(-t * 1.5)
    touch = .38 if low else .3
    ct = np.maximum(0, t - touch)
    thunk = (t > touch) * (np.sin(sweep(60 * k + 80 * k * np.exp(-ct * 25))) * np.exp(-ct * 14) * 1.3
                           + .4 * bandpass(noise, 400, 1600) * np.exp(-ct * 40))
    vent_at = touch + .25
    vt = np.maximum(0, t - vent_at)
    vent = (t > vent_at) * bandpass(noise, 2200, 9000) * (1 - np.exp(-vt * 30)) * np.exp(-vt * 2.6) * .55
    return normalize(fades(hum + thunk + vent, .01, .2), .86)


def hyperspace_charge(rng):
    """The drive charges over the 3.5 s countdown: a pulsing tone that climbs, with a growing shimmer."""
    dur = 3.5
    t = timeline(dur)
    u = t / dur
    f = 80 + 520 * u ** 1.7
    pulse_rate = 3 + 17 * u ** 1.5
    pulse = .6 + .4 * np.sin(sweep(pulse_rate)) ** 2
    tone = (np.sin(sweep(f)) * .45 + np.sin(sweep(f * 2.003)) * .25 + np.sin(sweep(f * 4.01)) * .12)
    shimmer = bandpass(rng.standard_normal(len(t)), 3000, 10000) * u ** 2.5 * .35
    sub = np.sin(sweep(np.full_like(t, 44))) * (.3 + .3 * u)
    out = (tone * pulse + shimmer + sub) * (.25 + .75 * u ** .6)
    return normalize(fades(out, .05, .03), .85)


def hyperspace_jump(rng):
    """The jump itself: a sharp detonation, a pitch dive as the ship stretches away and a tail of air."""
    dur = 1.8
    t = timeline(dur)
    noise = rng.standard_normal(len(t))
    crack = bandpass(noise, 800, 9000) * np.exp(-t * 26)
    boom = np.sin(sweep(38 + 140 * np.exp(-t * 12))) * np.exp(-t * 3.2) * 1.2
    dive = 1800 * np.exp(-t * 4.5) + 90
    streak = (np.sin(sweep(dive)) * .5 + np.sin(sweep(dive * 1.5)) * .2) * np.exp(-t * 2.4)
    tail = bandpass(noise, 60, 900) * np.exp(-t * 1.8) * .7
    return normalize(fades(crack + boom + streak + tail, .001, .3), .92)


def hyperspace_arrive(rng):
    """Dropping out: a reversed rush that snaps into a low thud as the ship arrives."""
    dur = 1.5
    t = timeline(dur)
    noise = rng.standard_normal(len(t))
    snap = 0.55
    rush = bandpass(noise, 300, 6000) * np.clip(t / snap, 0, 1) ** 3 * (t < snap)
    climb = 140 + 1300 * np.clip(t / snap, 0, 1) ** 2
    pull = np.sin(sweep(climb)) * np.clip(t / snap, 0, 1) ** 2 * (t < snap) * .5
    at = np.maximum(0, t - snap)
    thud = (t >= snap) * (np.sin(sweep(45 + 90 * np.exp(-at * 14))) * np.exp(-at * 4.5) * 1.3
                          + bandpass(noise, 100, 1200) * np.exp(-at * 6) * .5)
    return normalize(fades(rush + pull + thud, .02, .2), .9)


def hull_hit(rng):
    """A round striking plating: a metallic clang with inharmonic partials and a short rattle."""
    dur = .9
    t = timeline(dur)
    noise = rng.standard_normal(len(t))
    partials = [(220, 1, 6), (563, .6, 8), (1012, .45, 11), (1647, .3, 14), (2390, .2, 18)]
    clang = sum(a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6)) * np.exp(-t * d) for f, a, d in partials)
    knock = np.sin(sweep(70 + 120 * np.exp(-t * 40))) * np.exp(-t * 22)
    grit = bandpass(noise, 1200, 6000) * np.exp(-t * 35)
    return normalize(fades(.7 * clang + knock + .5 * grit, .001, .1), .88)


def hull_break(rng):
    """The hull gives out: a heavy crunch, tearing metal and debris."""
    dur = 1.8
    t = timeline(dur)
    noise = rng.standard_normal(len(t))
    crunch = np.sin(sweep(35 + 100 * np.exp(-t * 9))) * np.exp(-t * 3) * 1.2
    tear_f = 900 - 500 * t / dur + 120 * np.sin(2 * np.pi * 17 * t)
    tear = np.sin(sweep(tear_f)) * np.sin(sweep(tear_f * 1.41)) * np.exp(-np.abs(t - .3) * 4) * .5
    debris = bandpass(noise, 500, 5000) * np.exp(-t * 3) * (.5 + .5 * (rng.random(len(t)) > .985))
    return normalize(fades(crunch + tear + .6 * debris, .001, .25), .9)


def transport_doors(rng):
    """Bay doors slide on a servo, then lock with a clunk."""
    dur = 1.2
    t = timeline(dur)
    noise = rng.standard_normal(len(t))
    run = t < .85
    servo_f = 340 + 60 * np.sin(np.pi * np.clip(t / .85, 0, 1))
    servo = (np.sin(sweep(servo_f)) * .35 + np.sin(sweep(servo_f * 2)) * .15) * run * np.clip(t * 12, 0, 1)
    slide = bandpass(noise, 300, 2500) * .3 * run
    lt = np.maximum(0, t - .85)
    lock = (t >= .85) * (np.sin(2 * np.pi * 120 * lt) * np.exp(-lt * 30) + .6 * bandpass(noise, 900, 3500) * np.exp(-lt * 70))
    return normalize(fades(servo + slide + lock, .01, .05), .82)


def transport_liftoff(rng):
    """The transport throttles up and climbs away."""
    dur = 2.8
    t = timeline(dur)
    noise = rng.standard_normal(len(t))
    f = 520 + 420 * (1 - np.exp(-t * 1.4))
    turbine = (np.sin(sweep(f)) * .3 + np.sin(sweep(f * 1.01)) * .2) * np.clip(t * 2, 0, 1)
    wash = bandpass(noise, 60, 2200) * np.clip(t * 1.5, 0, 1) * np.exp(-np.maximum(0, t - 1.4) * 1.3)
    field = np.sin(sweep(55 + 25 * t)) * .5 * np.exp(-t * .6)
    return normalize(fades(turbine + wash + field, .03, .5), .86)


SOUNDS = {
    "wayfarer_engine": wayfarer_engine,
    "falcon_engine": falcon_engine,
    "transport_engine": transport_engine,
    "wayfarer_boost": lambda r: boost(r, False),
    "falcon_boost": lambda r: boost(r, True),
    "wayfarer_takeoff": lambda r: takeoff(r, False),
    "falcon_takeoff": lambda r: takeoff(r, True),
    "wayfarer_landing": lambda r: landing(r, False),
    "falcon_landing": lambda r: landing(r, True),
    "hyperspace_charge": hyperspace_charge,
    "hyperspace_jump": hyperspace_jump,
    "hyperspace_arrive": hyperspace_arrive,
    "hull_hit": hull_hit,
    "hull_break": hull_break,
    "transport_doors": transport_doors,
    "transport_liftoff": transport_liftoff,
}


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for i, (name, make) in enumerate(SOUNDS.items()):
        audio = make(np.random.default_rng(7100 + i))
        sf.write(OUT / f"{name}.ogg", audio, SR, format="OGG", subtype="VORBIS")
        print(f"{name}.ogg  {len(audio) / SR:.2f}s")


if __name__ == "__main__":
    main()
