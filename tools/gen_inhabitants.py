"""Generate the native material atlases, eggs and voiced calls. Needs NumPy, Pillow and SoundFile."""
from pathlib import Path
import json
import numpy as np
from PIL import Image
import soundfile as sf

root = Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower'
rng = np.random.default_rng(819)
rate = 32000

# hide, muzzle, cloth, hem, boots, iris, bone, alloy, weave. Pitch and syllable contours.
kinds = {
    'veli_guide': ('2a9b99 86d7c1 233758 eab855 1b233d ffc633 ffe6b4 8795a0 387293', 171, [1, 1.31, .8, 1.09], 'trills'),
    'orri_broker': ('b45367 ef9c85 512154 ffbb68 261d33 80ffdf ffeac0 c79357 a73751', 111, [1.2, .9, 1.15], 'burbles'),
    'kesh_courier': ('c0743e f2c284 aa4924 eac443 333748 57e5ff e8f4f1 647387 28667b', 258, [1, 1.45, 1.21, .88, 1.14], 'chirps'),
    'dune_bellow': ('936047 d0a16c 59372e b17a4b 40232a e8a02f f1cc92 906a56 754532', 58, [.96, .78], 'bellows'),
    'rime_strider': ('c7d9df ffeedd 6a7a8c 5a4f47 324253 81e5f7 dbbe8e 8a9da9 899bab', 149, [1.36, 1, .82], 'croons'),
    'canopy_vix': ('556c43 ffdfa0 2b534e ff9234 3b3132 aaffbb ffffcb 936436 b76b2c', 735, [1, 1.34, 1.4], 'whistles'),
    'iron_tusk': ('395065 738796 223344 a9bed6 18202e ffd674 ffe2a1 546f87 8cb8be', 79, [.92, 1.26, .72], 'grunts'),
    'cinder_newt': ('5b3032 9a4329 6b331d ff6320 2d212d ffcc41 efb489 673e44 fb7422', 310, [.87, 1.14], 'hisses'),
    'crater_mite': ('645884 6a799b 454267 8cfaff 29344c b2ecff fbeaea 8b86aa 4988aa', 495, [.74, 1.15, .95, 1.45], 'clicks'),
    'rust_sail': ('b95d3f e89857 782924 73d9cc 4c2730 b5fff5 ffce83 b19e67 317279', 187, [1.22, 1, .69], 'warbles'),
}


def texture(name, colors):
    atlas = np.zeros((96, 256, 3), dtype=np.uint8)
    for i, color in enumerate(colors.split()+['14121c']):
        rgb = np.array(list(bytes.fromhex(color)))
        y,x = np.indices((32,64))
        grain = rng.normal(0, 4 if i!=5 else 1, y.shape)
        if i in (0,1):
            grain += (y%6<2)*6 - ((x*3+y)%11<2)*8
        if i in (2,4,7):
            grain += (x%4==1)*6 - (y%6==0)*9
        if i==8:
            grain += ((x+y)%6==0)*28 - ((x+y)%6==1)*18
        if i in (3,6):
            grain += (y%3==1)*14
        ix,iy = 64*(i%4),32*(i//4)
        atlas[iy:iy+32,ix:ix+64] = (rgb + grain[:,:,None]).clip(0,255)
    Image.fromarray(atlas).save(root/'textures/entity'/f'{name}.png')


def call(name, pitch, notes, alarm, variant):
    """Gliding fundamental and animated vocal formants. Every clip is mono for positioning."""
    parts = []
    if alarm:
        notes = [1.44, .86]
    elif variant:
        notes = notes[::-1]
    citizen = name in ('veli_guide','orri_broker','kesh_courier')
    for n,note in enumerate(notes):
        length = (.147 if citizen else min(.49, 32/pitch+.093)) * rng.uniform(.55,1.35)
        if alarm:
            length = min(.19,length)
        t = np.arange(int(rate*length))/rate
        u = t/length
        env = np.sin(np.pi*u)**.84
        rise = rng.uniform(-.4,.54) if not alarm else -.65
        hz = pitch*note*(1+.07*variant)*(1+rise*(u-.45)+.085*np.sin(u*6))
        hz *= 1+.052*np.sin(t*46)+.023*np.sin(t*85)
        hz *= 1+np.interp(u,np.linspace(0,1,12),rng.normal(0,.026,12))
        phase = 2*np.pi*np.cumsum(hz)/rate
        noise = rng.normal(size=len(t))

        def breath(center, spread):
            f = np.fft.rfftfreq(len(t),1/rate)
            x = np.fft.irfft(np.fft.rfft(noise)*np.exp(-((f-center)/spread)**2),len(t))
            return x/max(.001,np.std(x))

        air = breath(1650,840)
        growl = breath(240,165)
        tone = np.sin(phase)
        if citizen:
            # Vowel pairs sweep between two resonances. Soft aspirated onsets separate words.
            vowels = [(690,1230),(370,2100),(480,920),(510,1790),(300,780)]
            offset = {'veli_guide':0, 'orri_broker':2, 'kesh_courier':1}[name]
            f1,f2 = vowels[(n+variant+offset)%5]
            a,b = vowels[(n+2)%5]
            shift = u**2
            f1,f2 = f1+(a-f1)*shift, f2+(b-f2)*shift
            tone *= .28
            for h in range(1,18):
                gain = np.exp(-((hz*h-f1)/137)**2)+.47*np.exp(-((hz*h-f2)/192)**2)
                tone += gain*np.sin(phase*h+.24*h)
            tone += air*(.07+.38*np.exp(-18*u)) + .05*growl
            if name=='orri_broker':
                tone *= .66+.33*np.sin(t*164)
                tone += .37*growl + .32*np.sin(phase*.51)
            elif name=='kesh_courier':
                tone = .5*tone + .67*np.sin(phase*2.01+.4*np.sin(95*t)) + .2*breath(2400,800)
            else:
                tone += .3*np.sin(phase*3.05+np.cos(80*t))
        elif name=='dune_bellow':
            tone += .75*np.sin(phase*2.01) + .51*np.sin(phase*4.03) + .6*growl
            tone *= .74+.21*np.sin(97*t)
        elif name=='iron_tusk':
            tone = (.65*growl+.5*np.sin(phase*1.5)+.23*breath(690,325))*(.8+.44*np.sin(t*148))
            env *= np.exp(-3*u)
        elif name=='cinder_newt':
            tone = .17*tone + .77*breath(2700,1100) + .42*air
            tone *= .61+.35*np.sin(115*t+3*np.cos(9*t))
        elif name=='crater_mite':
            tone = np.sin(phase)+.7*np.cos(phase*2.79)+.48*air
            env *= np.exp(-7*u)
        elif name=='canopy_vix':
            tone = np.sin(phase*1.9)+.19*np.sin(phase*3.8)+.07*air
        elif name=='rime_strider':
            tone += .37*np.cos(phase*1.51)+.28*np.sin(phase*2.04)+.18*breath(460,180)
        else:
            tone = (.81*np.sin(phase*2.2)+.34*air+.22*np.sin(phase*4.04))*(.62+.38*np.sin(147*t))
        parts.extend([env*tone*rng.uniform(.74,1), np.zeros(int(rate*rng.uniform(.018,.063)))])
    wave = np.concatenate(parts)
    wave = np.tanh(.32*wave/max(.07,np.std(wave)))
    for delay, gain in [(0.051,.14),(.093,.092),(.161,.047)]:
        k=int(rate*delay)
        wave=np.pad(wave,(0,k))+gain*np.pad(wave,(k,0))
    return .58*wave/max(.001,np.max(np.abs(wave)))


def write(path, obj):
    path.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')


language = root/'lang/en_us.json'
definitions = root/'sounds.json'
lang = json.loads(language.read_text(encoding='utf-8'))
sounds = json.loads(definitions.read_text(encoding='utf-8'))
(root/'sounds/life').mkdir(exist_ok=True,parents=True)
for name,(colors,base,notes,verb) in kinds.items():
    texture(name,colors)
    uniforms = {
        'veli_guide': [('17646b','395851','37a295'),('416784','5b2840','ac445b')],
        'orri_broker': [('9964ac','283050','6557a3'),('b35c48','365751','359680')],
        'kesh_courier': [('d3a557','503579','894372'),('b86848','294a5f','4c927c')],
    }
    for i,(skin,coat,trim) in enumerate(uniforms.get(name,[]),1):
        palette = colors.split()
        palette[0],palette[2],palette[8] = skin,coat,trim
        texture(name+'_'+str(i),' '.join(palette))
    label = name.replace('_',' ').title()
    lang['entity.pinnacleofpower.'+name] = label
    lang[f'item.pinnacleofpower.{name}_spawn_egg'] = label+' Spawn Egg'
    write(root/f'models/item/{name}_spawn_egg.json',{'parent':'minecraft:item/template_spawn_egg'})
    for alarm in (False,True):
        key = name+('_alarm' if alarm else '_call')
        sub = 'subtitles.pinnacleofpower.'+key
        lang[sub] = label+' '+('cries out' if alarm else verb)
        files = []
        for v in range(1 if alarm else 2):
            path = f'life/{key}_{v}'
            sf.write(root/'sounds'/(path+'.ogg'), call(name,base,notes,alarm,v), rate, format='OGG',subtype='VORBIS')
            files.append('pinnacleofpower:'+path)
        sounds[key] = {'subtitle':sub,'sounds':files}

for who,lines in {
    'veli_guide': [
        'Heading to the Senate? Take the silver avenue west from the skyport.',
        'Follow the eastern causeway. The Temple opens beneath the five spires.',
        'The cyan pads on either side of the skyport take you down two decks. A third ride brings you home.',
        'Need a pilot? Try Republic Skyport at X 96, Z 0. The deck is at Y 85.'],
    'kesh_courier': [
        'The Orris can trade without a datapad. Look for four bright eyes and a gold sash.',
        'Last delivery to Tatooine, an entire herd followed my wheat shipment.',
        'Keep your berries packed on Endor unless you want a little green shadow.',
        'A crate of iron nuggets came back from the Moon with six extra legs.']}.items():
    for n,line in enumerate(lines):
        lang[f'dialogue.pinnacleofpower.{who}.{n}'] = line
write(language,lang)
write(definitions,sounds)
