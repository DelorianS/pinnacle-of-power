"""Original journal cues. Run with numpy and soundfile to regenerate the mono Vorbis assets."""
from pathlib import Path

import numpy as np
import soundfile as sf

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower/sounds/quest"
RATE = 44100
TAU = 2 * np.pi


def cue(name, length, notes, peak=.66, air=0., metal=0.):
    t = np.arange(round(RATE * length)) / RATE
    rng = np.random.default_rng(14)
    # A short mechanical latch under every gesture, softened by a resonant tail.
    noise = rng.normal(size=len(t))
    tick = np.diff(noise, prepend=0.) * np.exp(-t / .0026)
    mix = .072 * tick + .33 * np.sin(TAU * (183*t + 2.6*(1-np.exp(-t/.008)))) * np.exp(-t/.016)
    if air:
        wind = np.convolve(noise, np.hanning(21) / 9, mode="same")
        mix += air * wind * np.sin(np.pi*t/length)**2 * np.exp(-t/length*2)
    for delay, pitch, life, gain in notes:
        u = np.maximum(0., t-delay)
        env = (1-np.exp(-u/.003)) * np.exp(-u/life)
        phase = TAU * (pitch*u + .07*(1-np.exp(-u/.006)))
        tone = np.sin(phase + metal*np.sin(phase*1.49)*np.exp(-u/.06))
        tone += .23*np.sin(2.008*phase)*np.exp(-u/.065) + .11*np.sin(3.99*phase)*np.exp(-u/.026)
        mix += gain * env * tone
    if length > .25:
        dry = mix.copy()
        for delay, gain in [(.047, .115), (.079, .077), (.131, .055)]:
            n = round(delay*RATE)
            mix[n:] += gain*dry[:-n]
    mix *= np.minimum(1., t/.001) * np.minimum(1., (length-t)/min(.08, length/3))**2
    mix *= peak / np.max(np.abs(mix))
    sf.write(OUT / (name+".ogg"), mix, RATE, subtype="VORBIS")


if __name__ == "__main__":
    OUT.mkdir(exist_ok=True, parents=True)
    cue("open", .52, [(0,220,.11,.65), (.038,440,.115,.54), (.10,659,.125,.44)], air=.56)
    cue("close", .26, [(0,494,.045,.6), (.047,247,.058,.72)], peak=.48, air=.45)
    cue("select", .086, [(0,740,.014,.45), (.004,1109,.011,.21)], peak=.4)
    cue("page", .18, [(0,330,.04,.57), (.028,494,.039,.4)], peak=.51, air=.45)
    cue("pin", .31, [(0,440,.055,.58), (.058,880,.077,.47)], metal=.18)
    cue("unpin", .24, [(0,659,.048,.55), (.053,330,.045,.55)], peak=.49)
    # Each path has its own cadence. Keep them short enough for Q/E navigation.
    cue("jedi", .36, [(0,294,.068,.41), (.023,587,.074,.5), (.07,880,.092,.38)], air=.35)
    cue("hunter", .27, [(0,185,.037,.7), (.054,554,.03,.4), (.092,740,.039,.52)], metal=1.35)
    cue("sith", .39, [(0,196,.086,.52), (.036,207.65,.074,.42), (.065,98,.1,.79)], metal=.85, air=.66)
    cue("complete", .72, [(0,294,.11,.54), (.062,440,.12,.52), (.14,587,.145,.6),
                           (.14,740,.164,.28)], air=.34)
    cue("claim", .59, [(0,330,.1,.5), (.046,659,.076,.5), (.103,988,.114,.4),
                        (.116,1318,.069,.21)], metal=.42)
    cue("series", 1.26, [(0,147,.24,.67), (.024,294,.135,.5), (.093,440,.14,.54),
                          (.169,587,.156,.63), (.278,740,.19,.41), (.278,220,.22,.49),
                          (.36,880,.21,.44), (.373,1175,.18,.24)], peak=.78, air=.48)
