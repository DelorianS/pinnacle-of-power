"""Synthesize the Force branch and saber-on-saber contacts. No samples required."""
from pathlib import Path
import numpy as np
import soundfile as sf

out = Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower/sounds/force"
out.mkdir(exist_ok=True, parents=True)
rate = 44100
t = np.arange(rate*3)/rate
rng = np.random.default_rng(371)
noise = rng.normal(size=len(t))
hiss = np.diff(noise, prepend=0)
rush = np.convolve(noise, np.ones(23)/5, "same")
rumble = np.convolve(noise, np.ones(260)/16, "same")


def tone(f1, f2, glide, tail, metal=0):
    phase = 2*np.pi*(f2*t + (f1-f2)*glide*(1-np.exp(-t/glide)))
    return np.sin(phase + metal*np.sin(phase*2.73)*np.exp(-t*5))*np.exp(-t/tail)


def wait(signal, delay):
    shift = int(delay*rate)
    return np.pad(signal[:len(t)-shift], (shift,0))


def bell(when, width):
    return np.exp(-((t-when)/width)**2)


def write(name, x, life):
    y = np.tanh(.87*x)
    for delay, gain in ((.025,.17),(.063,-.11),(.12,.12),(.207,.075),(.331,.048)):
        y += wait(x, delay)*gain
    y *= np.minimum(1, t*2300)*np.clip((life-t)*8, 0, 1)
    sf.write(out/(name+".ogg"), y[:int(rate*life)]*.79/np.max(abs(y)), rate)


# Gas arc, inharmonic ring, low contact thump and tearing electrical tail.
for name, pitch, sustain in [("contact", 1, .17), ("bind", .76, .39), ("repel", 1.28, .23)]:
    crack = .8*hiss*np.exp(-t*62) + 1.16*rush*np.exp(-t*15)
    core = tone(228*pitch, 58, .019, .128, .65) + tone(1320*pitch, 224*pitch, .036, sustain, 3.2)
    fire = (.41*hiss+.58*rush)*np.exp(-t/sustain)*(.65+.35*np.sin(2*np.pi*(79*t+3*np.sin(25*t))))
    ring = sum(tone(f*pitch*1.33, f*pitch, .012, sustain*1.5, .35)
               for f in (452, 697, 1041, 1627, 2792))*.14
    extra = 0
    if name == "bind":
        extra = wait(.67*crack+.87*tone(707,98,.082,.24,2.14), .138)+.46*rumble*bell(.178,.11)
    if name == "repel":
        extra = wait(tone(360,1520,.084,.157,1.3)*.76+.32*crack, .041)
    write("saber_"+name, crack+core+fire+ring+extra, .67+sustain*2.15)

boom = 1.2*tone(193,38,.045,.29)+rumble*np.exp(-t*4)+.7*rush*np.exp(-t*12)
write("force_push", rush*bell(.15,.07)*.64+wait(boom,.185)+tone(180,720,.087,.145), 1.4)
write("force_pull", (.85*rush+.29*hiss)*bell(.29,.2)+tone(934,96,.18,.37,1.2)
      +wait(.71*tone(195,64,.04,.21),.42), 1.17)
write("force_crush", (.33*rumble+.19*rush+.5*tone(72,387,.73,2,2.3)+.3*tone(135,749,.53,1.2))
      *(.21+bell(.94,.52))*(.77+.23*np.sin(t*32)), 1.25)
write("force_break", boom+1.05*rush*np.exp(-t*8)+.5*hiss*np.exp(-t*13)
      +wait(.68*boom,.095)+.4*tone(1248,167,.04,.42,2.7), 1.83)
write("force_aegis", sum(wait(tone(f*.7,f,.031,.59,.45),i*.082)
      for i,f in enumerate([220,330,440,659,990]))+.28*rush*bell(.18,.13), 2.21)
write("force_mirror", .48*hiss*np.exp(-t*26)+tone(1055,523,.014,.24,1.75)
      +.53*tone(675,1570,.074,.21,.2), .95)

# A tight double pulse with a rising overtone under the second beat.
grip = tone(145, 42, .054, .29, .38) + .33*rumble*bell(.08,.08)
write("force_choke", grip + .6*wait(grip,.135) + .25*tone(220, 660, .47, .3)*bell(.23,.14), .55)

# Beating oscillators under a climbing arc. The sharp peak cues the lock input at 0.9s.
strain = np.sin(2*np.pi*(101*t+29*t*t)+1.7*np.sin(2*np.pi*306*t))
strain += .73*np.sin(2*np.pi*(106*t+32*t*t)+.76*np.sin(2*np.pi*212*t))
sizzle = (rush+.28*hiss)*(.53+.31*np.sin(370*t)+.16*np.sin(589*t))
cue = wait(tone(1795,876,.029,.17,1.8)+.71*tone(1433,1377,.008,.21),.857)
write("saber_lock", tone(735,134,.031,.163,3.3)+1.2*rush*np.exp(-t*19)
      +(.38*strain+.52*sizzle)*(.48+.53*bell(.88,.34))+.51*cue, 1.42)
snap = tone(1767,152,.071,.31,3.6)+.88*hiss*np.exp(-t*28)+rush*np.exp(-t*9)
write("saber_sunder", snap+wait(.58*snap,.066)+1.33*tone(265,43,.042,.37)
      +.72*rumble*bell(.13,.14)+.34*tone(378,1137,.095,.53), 1.56)
