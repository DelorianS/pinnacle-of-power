"""Synthesize three short pressure scrapes to layer over saber contacts. Run with numpy and soundfile."""
from pathlib import Path
import numpy as np
import soundfile as sf

out = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower/sounds/force'
out.mkdir(parents=True, exist_ok=True)
rate = 44100


def scrape(seed, length, pitch):
    rng = np.random.default_rng(seed)
    t = np.arange(round(rate * length)) / rate
    u = t / length
    # A pinched resonant peak sweeps up, catches briefly, then vents down through two formants.
    pressure = np.interp(u, [0, .14, .34, .47, .58, .84, 1], [.13, .7, .96, .78, 1, .31, .04])
    slip = np.sin(2*np.pi*(23*t + 63*t*t)) + .41*np.sin(2*np.pi*83*t)
    pitch *= 1 + .28*pressure + .014*slip

    def band(center, width):
        noise = rng.normal(size=t.size)
        spec = np.fft.rfft(noise)
        freq = np.fft.rfftfreq(t.size, 1/rate)
        shaped = np.fft.irfft(spec*np.exp(-.5*((freq-center)/width)**2), n=t.size)
        return shaped/shaped.std()

    phase = np.cumsum(2*np.pi*pitch/rate)
    grain = band(145, 91)
    whine = np.sin(phase + .16*grain) + .36*np.sin(2.08*phase + .44*grain)
    hiss = .45*band(4700, 1750) + .31*band(1900, 650) + .25*band(630, 160)
    rasp = (.46*band(270, 135)*np.sin(phase*2.63) + .38*whine)*pressure
    transient = np.exp(-t*83)*(.87*band(3450, 1800) + .66*np.sin(.27*phase))
    signal = (hiss+rasp)*(.94+.18*slip) + transient
    env = np.minimum(1,t/.004)*np.minimum(1,(length-t)/.065)*(.62+.38*pressure)
    return .68*env*np.tanh(.83*signal)


for i, (duration, hz) in enumerate([(.238, 832), (.275, 747), (.214, 910)]):
    sf.write(out / f'pressure_{chr(97+i)}.ogg', scrape(956+i,duration,hz), rate, subtype='VORBIS')
