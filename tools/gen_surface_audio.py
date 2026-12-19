"""Original surface acoustics. Run with NumPy and SoundFile. No sample library required."""
from pathlib import Path
import json
import numpy as np
import soundfile as sf

ASSETS = Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower'
RATE = 24000
TAU = 2*np.pi
rng = np.random.default_rng(2077)
entries, captions = {}, {}


def write(key, title, signal, loop=False):
    signal = signal - signal.mean()
    limit = .10 if loop else .18
    signal = np.tanh(signal * min(limit/np.std(signal), .83/np.max(abs(signal))))
    sf.write(ASSETS/'sounds/planet'/f'{key}.ogg',signal,RATE,format='OGG',subtype='VORBIS')
    path = f'pinnacleofpower:planet/{key}'
    label = 'subtitles.pinnacleofpower.' + key
    entries[key] = dict(subtitle=label, sounds=[dict(name=path,stream=True) if loop else path])
    captions[label] = title


def noise(t, freq, width):
    # Band-limited periodic noise. The last sample is exactly one sample before the first.
    f = np.fft.rfftfreq(len(t), 1/RATE)
    band = np.exp(-.5*((f-freq)/width)**2)*np.minimum(1, f/70)
    v = np.fft.irfft(band*np.exp(1j*rng.random(len(f))*TAU),len(t))
    return v/v.std()


def bed(key,title,low,mid,high,root,swells):
    t = np.arange(RATE*16)/RATE
    def wave(cycles,shift=0):
        return np.sin(t*TAU*cycles/16+shift)
    gust = .56+.19*wave(swells)+.14*wave(2*swells+1,1)+.09*wave(11,2)
    base = noise(t,low,low*.42)*.62 + noise(t,mid,mid*.17)*gust*.47
    base += noise(t,high,high*.32)*(.09+gust**2*.31)
    if root:
        for i,n in enumerate([16*root,16*root+2,24*root,32*root,48*root+1]):
            base += (.17+.09*wave(i+2,i))*wave(n,.7*wave(i+1))/(1+.45*i)
    if key=='motorway':
        for i in range(7):
            s=t*TAU/16+i*2.4
            base += (.5+.5*np.cos(s))**13*np.sin(123*TAU*t+164*np.cos(s))
    if key=='breakers':
        base += noise(t,1140,830)*(.5+.5*wave(4,.31*wave(3)))**3*.72
    if key=='veil':
        base += noise(t,620,33)*(.5+.5*wave(3))**4*.38
    write(key,title,base,True)


bed('hive','Hive engines drone',90,231,950,74,4)
bed('shallows','Water laps at the shore',170,630,2650,0,6)
bed('motorway','Traffic streams overhead',77,218,680,48,3)
bed('updraft','Wind sings across the platforms',115,412,1410,116,2)
bed('glacier','Ice resonates',81,379,1750,147,3)
bed('breakers','Waves pound the pylons',126,381,1770,0,4)
bed('veil','Voices stir in the mist',104,544,2420,98,2)
bed('canyon','Wind moans in the tombs',68,182,900,65,2)
bed('uplands','Wind rattles distant metal',141,316,1680,0,5)
bed('fumes','Gas vents hiss',115,448,2220,0,7)
bed('suit','Suit ventilator hums',92,188,1170,56,5)


def cue(key,title,notes,timbre):
    # Start, duration, initial frequency, final frequency, gain
    t = np.arange(int((max(a+b for a,b,*_ in notes)+.8)*RATE))/RATE
    mix = np.zeros_like(t)
    for start,duration,f,g,amp in notes:
        s=np.maximum(0,t-start)
        u=clip(s/duration)
        env=np.sin(np.pi*u)**1.3
        phase=TAU*s*(f+(g-f)*u*.5)
        if timbre=='bell':
            env=(1-np.exp(-s*450))*np.exp(-u*4.8)*(1-u)
            for k,h in enumerate([1,2.01,2.65,4.17,5.38]):
                mix+=amp*env*np.sin(phase*h)/(1+k*.9)*np.exp(-k*u)
            mix+=amp*.23*noise(t,2100,1440)*env*np.exp(-90*s)
        elif timbre=='wing':
            mix+=amp*env*(noise(t,824,320)*.52+np.sin(phase+3*np.sin(s*TAU*29)))*(.6+.4*np.sin(s*TAU*27))
        elif timbre=='breath':
            mix+=amp*env*(noise(t,f,g)*.64+noise(t,2*f,g*.38)*.31+np.sin(phase)*.18)
        elif timbre=='drive':
            mix+=amp*env*(noise(t,156,110)+.3*noise(t,631,250)+np.sin(phase)+.45*np.sin(phase*2.01))
        else:
            call=phase+.7*np.sin(45*s)
            mix+=amp*env*(np.sin(call)+np.sin(call*2.01)*.24+np.sin(3*call)*.11)
    for delay,gain in [(.125,.18),(.281,.085),(.49,.045)]:
        offset=int(RATE*delay)
        mix[offset:]+=mix[:-offset]*gain
    write(key,title,mix)


clip=lambda a: np.clip(a,0,1)
cue('anvil','A distant forge rings',[(0,2,554,550,1),(.62,1.5,736,733,.7),(1.72,2.3,550,547,.89)],'bell')
cue('kyber','Crystals resonate',[(0,3,659,659,.72),(.23,3,989,990,.4),(.81,3.5,1318,1319,.42)],'bell')
cue('tomb','Stone grinds in the valley',[(0,3.7,99,60,1),(.42,2.8,211,77,.57),(1.6,1.8,436,123,.28)],'breath')
cue('whisper','The veil whispers',[(0,2.2,553,173,.6),(.41,2.8,907,91,.4),(1.85,2,411,125,.52)],'breath')
cue('wings','A swarm beats its wings',[(0,2.6,156,82,1),(.61,2.4,178,136,.58)],'wing')
cue('canopy','A canopy call echoes',[(0,.49,616,370,1),(.55,.24,616,815,.68),(1.2,.67,480,280,.6)],'voice')
cue('reedbird','Reed birds answer',[(0,.21,1300,1960,.6),(.17,.4,1790,984,.57),(.71,.19,970,1540,.39),(.93,.33,1460,1160,.37)],'voice')
cue('lake_night','Marsh singers call',[(0,.24,248,173,1),(.32,.23,272,173,.72),(1.14,.31,388,235,.45)],'voice')
cue('thermal','Metal ticks as it heats',[(0,.47,1280,1247,.8),(.42,.34,911,912,.45)],'bell')
cue('sonar','A platform beacon answers',[(0,.61,782,765,.5),(.97,.8,522,512,.38)],'voice')
cue('concourse','Transit chime sounds',[(0,1.13,415,415,.8),(.25,1.45,623,623,.67)],'bell')
cue('market','Market droids chatter',[(0,.14,900,478,.65),(.13,.16,540,1540,.62),(.43,.22,840,725,.72),(.91,.13,563,437,.43),(1.03,.25,450,794,.53)],'voice')
cue('receiver','Receiver chirps',[(0,.14,702,702,.9),(.21,.11,520,520,.7)],'voice')
cue('harbor','A skyport horn sounds',[(0,2.8,142,136,.76),(.13,2.8,213,204,.62)],'voice')
cue('furnace','A lava vent erupts',[(0,2.5,148,103,1),(.2,1.1,509,215,.75)],'breath')
cue('flypast','Engines sweep overhead',[(0,5,172,78,.7),(.64,3.75,286,118,.6),(1.4,2.1,580,164,.33)],'drive')

for name, additions in [('sounds.json',entries),('lang/en_us.json',captions)]:
    file=ASSETS/name
    existing=json.loads(file.read_text())
    for k,v in additions.items():
        assert k not in existing or existing[k]==v,k
    # Preserve the formatting and order of unrelated definitions.
    new={k:v for k,v in additions.items() if k not in existing}
    if new:
        file.write_text(file.read_text().rstrip()[:-1].rstrip()+',\n'+json.dumps(new,indent=2,ensure_ascii=False)[2:]+'\n')
