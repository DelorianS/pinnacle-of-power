"""Synthesize the arena call, warning rattle and chitin footfall with numpy and soundfile."""
from pathlib import Path

import numpy as np
import soundfile as sf

OUT = Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower/sounds/acklay"
RATE = 44100
rng = np.random.default_rng(72)
tau = 2*np.pi


def noise(t, center, width):
    # A narrow band of noisy harmonics for vibrating membranes and grains of sand.
    spectrum = np.fft.rfft(rng.normal(size=len(t)))
    freq = np.fft.rfftfreq(len(t), 1/RATE)
    result = np.fft.irfft(spectrum*np.exp(-.5*((freq-center)/width)**2), n=len(t))
    return result/np.std(result)


def save(name, signal):
    dry = np.tanh(signal)
    echo = dry.copy()
    for delay, gain in ((.056,.15),(.104,.095),(.157,.055)):
        offset = round(delay*RATE)
        echo[offset:] += gain*dry[:-offset]
    echo[-2500:] *= np.linspace(1,0,2500)
    sf.write(OUT/(name+'.ogg'), echo*.86/max(abs(echo)), RATE, subtype='VORBIS')


def click(t, delay, ratio):
    s = np.maximum(0, t-delay)
    env = np.exp(-s/.042)*(1-np.exp(-s/.001))
    knock = np.sin(tau*ratio*(151*s+1.25*(1-np.exp(-s/.002))))
    shell = .53*np.sin(tau*ratio*671*s)+.3*np.sin(tau*ratio*1151*s)
    return env*(knock + shell + .44*noise(t,3000,1700))


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    t = np.arange(round(1.85*RATE))/RATE
    pitch = np.interp(t,[0,.11,.29,.52,.88,1.27,1.8],[65,94,150,117,132,72,52])
    pitch *= 1 + .07*np.sin(tau*28*t)+.046*noise(t,24,33)
    phase = tau*np.cumsum(pitch)/RATE
    rasp = np.sin(phase + 2.4*np.sin(.49*phase)) + .57*np.sin(phase*2.07)
    scream = np.sin(phase*5.88 + 1.7*np.sin(phase*2.31))
    throat = .36*noise(t,297,148)+.28*noise(t,838,262)+.105*noise(t,2530,999)
    env = np.interp(t,[0,.09,.22,.54,.9,1.3,1.65,1.85],[0,.23,1,.63,.84,.24,.02,0])
    save("cry",env*(rasp*.63+throat+.39*scream)*(.91+.18*np.cos(phase*.23)))
    t = np.arange(round(.92*RATE))/RATE
    save("rattle",sum(click(t,d,.9+i*.1) for i,d in enumerate([0,.115,.203,.303,.36,.412,.46,.5,.535,.565]))
         + .13*np.sin(np.pi*t/.92)**2*noise(t,1580,540))
    t = np.arange(round(.37*RATE))/RATE
    save("step",click(t,0,.65)+.53*click(t,.034,1.13)+.38*click(t,.068,.76))
