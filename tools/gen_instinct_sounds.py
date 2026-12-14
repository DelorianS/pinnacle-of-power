"""Generate the mono positional Silver Instinct sound set with numpy and soundfile."""
import json
from pathlib import Path

import numpy as np
import soundfile as sf

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"
sounds = root / "sounds/instinct"
sounds.mkdir(parents=True, exist_ok=True)
rate = 44100
rng = np.random.default_rng(471)
events = json.loads((root / "sounds.json").read_text(encoding="utf-8")) if (root / "sounds.json").exists() else {}


def tone(t, freq, fall, attack=.003, sweep=0, decay=.035):
    u = np.maximum(t, 0)
    phase = freq*u + sweep*decay*(1-np.exp(-u/decay))
    return np.sin(2*np.pi*phase) * (1-np.exp(-u/attack))*np.exp(-u/fall)


def air(t, cutoff, fall, attack=.004):
    u = np.maximum(t, 0)
    n = max(2, int(t.size*cutoff/rate))
    noise = np.interp(np.linspace(0, n-1, t.size), np.arange(n), rng.standard_normal(n))
    return noise*(1-np.exp(-u/attack))*np.exp(-u/fall)


def bell(t, note, fall):
    return sum(gain*tone(t, note*r, fall/r**.55, .009) for gain, r in
               [(1, 1), (.48, 1.006), (.33, 2.01), (.19, 3.97), (.13, 5.43)])


def thump(t, base, fall):
    return (tone(t, base, fall, .001, 205, .018) + .56*tone(t, 2*base, fall*.7, .001, 110)
            + .55*air(t, 5600, .028, .001) + .38*air(t, 450, fall*.74))


def save(name, x, peak=.84):
    # Short early reflections, soft saturation and a click-free tail.
    for sec, gain in [(0.032, .16), (.073, .12), (.131, .09)]:
        d = int(rate*sec)
        x[d:] += gain*x[:-d]
    x = np.tanh(x)
    x *= peak/np.max(np.abs(x))
    x[-2205:] *= np.linspace(1, 0, 2205)
    path = sounds / (name + ".ogg")
    sf.write(path, x, rate, subtype="VORBIS")
    # Lossy encoding can overshoot the input peak.
    decoded, _ = sf.read(path)
    assert np.max(np.abs(decoded)) < 1, name
    events[name] = dict(subtitle=f"subtitles.pinnacleofpower.{name}",
                        sounds=[f"pinnacleofpower:instinct/{name}"])


t = np.arange(int(rate*2.65))/rate
rise = np.exp(-((t-.18)/.075)**2)
x = rise*(.17*air(t, 5400, 1) + .4*np.sin(2*np.pi*(180*t+720*t*t)))
u = t-.235
x += 1.4*thump(u, 58, .39) + .35*air(u, 1800, .42) + .27*tone(u, 147, .56, .08)
for i, f in enumerate([293.66, 440, 587.33, 880, 1318.51]):
    x += .19*bell(u-i*.052, f, .67)
save("awaken", x)

t = np.arange(int(rate*.52))/rate
x = .72*air(t, 3200, .071, .036) + .3*air(t-.044, 13000, .05)
x += .23*tone(t, 330, .065, .01, 1480, .056) + .13*bell(t-.05, 1760, .083)
save("slip", x, .61)
save("strike", thump(t, 88, .094) + .26*bell(t, 1174.66, .085) + .28*air(t, 18000, .014), .74)

t = np.arange(int(rate*1.35))/rate
save("ready", .32*bell(t, 880, .28) + .34*bell(t-.085, 1318.51, .33), .55)
save("fade", .27*air(t, 2100, .29, .06) + .22*bell(t, 587.33, .32) + .19*bell(t-.09, 293.66, .27), .44)
x = .32*tone(t, 960, .5, .23, -870, .55)*np.clip((.49-t)/.06, 0, 1)
for i, beat in enumerate([.012, .104, .19, .265, .331, .389]):
    x += .64*thump(t-beat, 110+16*i, .039) + .23*air(t-beat, 11300, .024)
save("rush", x, .72)

t = np.arange(int(rate*2.4))/rate
x = thump(t, 53, .47) + .76*thump(t-.042, 78, .28)
x += .48*air(t, 890, .43) + .27*air(t, 12500, .23) + .21*bell(t-.026, 587.33, .57)
save("nova", x, .80)
(root/"sounds.json").write_text(json.dumps(events, indent=2) + "\n", encoding="utf-8")
