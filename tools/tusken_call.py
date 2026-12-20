"""Synthesize three breath pulses through a resonant metal mask. Requires numpy and soundfile."""
from pathlib import Path
import numpy as np
import soundfile as sf

rate = 44100
rng = np.random.default_rng(127)
voice = np.zeros(rate)
for start, duration, pitch in [(0,.32,182),(.34,.21,205),(.56,.36,158)]:
    t = np.arange(int(duration*rate))/rate
    u = t/duration
    noise = rng.normal(size=len(t))
    f = pitch*(.78+.49*np.sin(np.pi*u**.64)-.22*u+.042*np.sin(81*t)+.12*noise)
    phase = np.cumsum(f)*2*np.pi/rate
    # Growling subharmonics under the two moving vowel formants.
    pulse = .35*np.sin(phase*.5) + .07*noise
    for n in range(1,24):
        weight = .8*np.exp(-((n*f-640-210*np.sin(u*3))/200)**2)
        weight += .42*np.exp(-((n*f-1250+185*u)/240)**2)
        weight += .22*np.exp(-((n*f-2570)/330)**2)
        pulse += weight*np.sin(n*phase)/np.sqrt(n)
    envelope = np.minimum(1,t*48)*(1-u**3)*(.82+.18*np.sin(2*np.pi*29*t))
    i = int(start*rate)
    voice[i:i+len(t)] += envelope*np.tanh(pulse*1.25)
for delay,gain in [(137,.28),(258,-.16),(1910,.11)]:
    voice[delay:] += gain*voice[:-delay]
out = Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower/sounds/tusken_rally.ogg"
sf.write(out, .88*voice/max(abs(voice)), rate, subtype="VORBIS")
