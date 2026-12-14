"""Synthesize the saber cues and analytic alpha masks for Epic Fight's swept blade surface."""
import json
from pathlib import Path

import numpy as np
import soundfile as sf
from PIL import Image

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
folder = root / 'sounds/saber'
folder.mkdir(exist_ok=True, parents=True)
events = json.loads((root / 'sounds.json').read_text(encoding='utf-8'))
rate = 44100
rng = np.random.default_rng(909)
tau = 2 * np.pi


def noise(t, cutoff):
    n = int(len(t) * cutoff / rate)
    return np.interp(t, np.linspace(0, t[-1], n), rng.standard_normal(n))


def buzz(f):
    phase = np.cumsum(f) * tau / rate
    return np.sin(phase) + .42*np.sin(phase*2) + .23*np.sin(phase*3) + .08*np.sin(phase*7)


def save(name, signal, level, loop=False, subtitle=None):
    if not loop:
        for sec in [.036, .083]:
            delay = int(rate*sec)
            signal[delay:] += signal[:-delay]*.14
        signal[:120] *= np.linspace(0, 1, 120)
        signal[-1200:] *= np.linspace(1, 0, 1200)
    signal = np.tanh(signal)
    path = folder / (name + '.ogg')
    sf.write(path, signal * level / np.max(np.abs(signal)), rate, subtype='VORBIS')
    assert np.max(np.abs(sf.read(path)[0])) < 1
    key = 'saber_' + name if not name.endswith('_swing') else name
    events[key] = {'subtitle': 'subtitles.pinnacleofpower.' + (subtitle or key),
                   'sounds': ['pinnacleofpower:saber/' + name]}


t = np.arange(2*rate)/rate
# Integer cycles keep both the oscillator and its modulation continuous at loop boundaries.
hum = buzz(89 + 1.9*np.sin(tau*3*t) + .6*np.cos(tau*11*t))
hum += .39*np.sin(tau*181*t + .4*np.sin(tau*7*t)) + .18*np.sin(tau*352*t)
save('hum', hum * (.85 + .14*np.cos(tau*4.5*t)), .54, loop=True)

t = np.arange(rate)/rate
snap = (.63*noise(t, 13000) + .6*noise(t, 1500))*np.exp(-33*t)
arc = buzz(98 + 490*np.exp(-9*t) + 110*np.exp(-((t-.09)/.075)**2))
save('ignite', snap + (.85*arc + .23*noise(t, 2200))*np.exp(-3.5*t), .79)
save('extinguish', (.6*buzz(42 + 270*np.exp(-5*t)) + .2*noise(t, 3000))*np.exp(-5*t), .67)
save('clash', snap + (.54*noise(t, 6500)+.4*buzz(137+533*np.exp(-22*t)))*np.exp(-9*t)
     + .22*np.sin(tau*1870*t)*np.exp(-7*t), .73)
save('surge', .95*buzz(64+260*np.exp(-22*t))*np.exp(-4*t)
     + .47*noise(t, 1200)*np.exp(-5*t) + .2*np.sin(tau*739*t)*np.exp(-3.6*t), .75)
for name, f, width in [('solstice', 192, .085), ('cinderwake', 92, .16), ('vesper', 149, .106)]:
    envelope = np.exp(-((t-.15)/width)**2)
    if name == 'vesper':
        envelope += .72*np.exp(-((t-.33)/.09)**2)
    pitch = f*(.56 + 1.8*envelope + .55*np.exp(-11*t))
    save(name + '_swing', (buzz(pitch)+.38*noise(t, f*9))*envelope, .66, subtitle='saber_swing')
(root / 'sounds.json').write_text(json.dumps(events, indent=2) + '\n', encoding='utf-8')

# U advances with time. V spans from tip to emitter, or tip to tip on Vesper.
v, u = np.mgrid[0:1:128j, 0:1:256j]
for design in ['solstice', 'vesper', 'cinderwake']:
    d = np.minimum(v, 1-v)*2 if design == 'vesper' else v
    a = .34*np.exp(-d*2.9) + .7*np.exp(-((d-.025)/.018)**2)
    a += .54*np.exp(-((d-.085)/.016)**2)
    if design == 'cinderwake':
        a += .28*(1-d)**2 * (1 + np.sin(83*d + 1.9*np.sin(18*u + 8*d)))
    elif design == 'vesper':
        a += .46*np.exp(-((d-.23-.12*np.cos(9*u))/.024)**2)
        a *= np.clip((.76-d)*6, 0, 1)
    else:
        a += .5*np.exp(-((d-.25+.20*u)/.017)**2)
    alpha = np.clip(a*np.sqrt(u)*(1-d**3), 0, 1)
    mask = np.full((*d.shape, 4), 255, dtype=np.uint8)
    mask[:, :, 3] = (255*alpha).astype(np.uint8)
    Image.fromarray(mask).save(root / 'textures/fx' / (design + '_wake.png'))
