"""Kessel's cyclic ore crusher, haul horn and escape siren. No external samples."""
from pathlib import Path
import json
import numpy as np
import soundfile as sf

assets = Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower'
rate = 24000
tau = np.pi*2
rng = np.random.default_rng(3721)
sounds, labels = {}, {}


def write(key, text, track, loop=False):
    audio = np.tanh(track*np.minimum(.16/track.std(),1/max(abs(track))))
    sf.write(assets/f'sounds/planet/{key}.ogg',audio,rate,format='OGG',subtype='VORBIS')
    path = 'pinnacleofpower:planet/'+key
    subtitle = 'subtitles.pinnacleofpower.'+key
    labels[subtitle] = text
    sounds[key] = dict(subtitle=subtitle,sounds=[dict(name=path,stream=True) if loop else path])


t = np.arange(rate*16)/rate


def wind(center,width):
    f = np.fft.rfftfreq(len(t),1/rate)
    n = np.fft.irfft(np.exp(-.5*((f-center)/width)**2+1j*rng.random(len(f))*tau)*np.minimum(1,f/75))
    return n/n.std()


gust = .46+.26*np.sin(tau*t*5/16)+.18*np.cos(tau*t*7/16)
track = wind(138,71)*.6+wind(650,168)*gust*.4+wind(2090,1180)*gust**2*.32
track += .25*np.sin(tau*t*54+np.sin(t*tau/4))+.11*np.sin(t*tau*108.25)
for period,base in [(2.,86),(.5,380)]:
    s = t%period
    track += (.9 if period==2 else .21)*(wind(170,130)+np.sin(base*s*tau))*np.exp(-s*8)*(1-np.exp(-s*140))
write("extractor","Ore crushers rumble in the dust",track,True)

t = np.arange(rate*4)/rate
tone = tau*119*t+.4*np.sin(24*t)
write("haul_horn","A haul horn echoes",np.sin(t*np.pi/4)**2*(np.sin(tone)+.71*np.sin(1.49*tone)+.3*np.sin(3*tone)))
s = t%.8
phase = tau*(246+98*s)*s
write("shift_alarm","The mine alarm sounds",np.sin(s*np.pi/.8)**2*(np.sin(phase)+.65*np.sin(phase*2)+.3*np.sin(phase*3)))

# A breathy two-syllable answer, with a rough subharmonic below the voiced pitch.
t = np.arange(rate*2)/rate
f = 119+38*np.sin(t*5.6)+12*np.sin(41*t)+5*np.sin(98*t)
phase = tau*np.cumsum(f)/rate
env = np.maximum(0,np.sin(t*3.5))**.6+.75*np.maximum(0,np.sin((t-.97)*3.3))**.6
voice = sum(np.sin(phase*k)*(.16+np.exp(-((k*f-540)/200)**2))/k**.5 for k in range(1,13))
voice += .41*np.sin(phase*.5)+.22*wind(470,244)
write("miner_call","A Wookiee answers",env*voice)

for file, additions in [('sounds.json',sounds),('lang/en_us.json',labels)]:
    p = assets/file
    existing = json.loads(p.read_text())
    new = {k:v for k,v in additions.items() if k not in existing}
    if new:
        p.write_text(p.read_text().rstrip()[:-1].rstrip()+',\n'+json.dumps(new,indent=2)[2:]+'\n')
