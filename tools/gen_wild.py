"""Skins, cloud sprites, prints and voices for the giant wildlife and sky events. All original and procedural.

    python tools/gen_wild.py textures     needs NumPy and Pillow
    python tools/gen_wild.py audio        needs NumPy and SoundFile
"""
from pathlib import Path
import json
import sys
import numpy as np

ASSETS = Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower'
TAU = 2*np.pi


def smooth(a, b, x):
    t = np.clip((x-a)/(b-a), 0, 1)
    return t*t*(3-2*t)


# ------------------------------------------------------------------ textures

def cloud(rng, h, w, cells, octaves=4, wrap=(False, True)):
    """Value noise in [0,1]. Wraps horizontally by default because u goes round a body."""
    total, weight = np.zeros((h, w)), 0
    for o in range(octaves):
        ch, cw = (max(1, c*2**o) for c in cells)
        g = rng.random((ch+1, cw+1))
        if wrap[0]: g[-1] = g[0]
        if wrap[1]: g[:, -1] = g[:, 0]
        y, x = np.arange(h)*ch/h, np.arange(w)*cw/w
        i, j = y.astype(int), x.astype(int)
        fy, fx = (y-i)[:, None], (x-j)[None]
        fy, fx = fy*fy*(3-2*fy), fx*fx*(3-2*fx)
        a = g[i][:, j]*(1-fx)+g[i][:, j+1]*fx
        b = g[i+1][:, j]*(1-fx)+g[i+1][:, j+1]*fx
        total += (a*(1-fy)+b*fy)*.5**o
        weight += .5**o
    v = total/weight
    return (v-v.min())/(v.max()-v.min())


def hexed(c): return np.array([c >> 16 & 255, c >> 8 & 255, c & 255], float)
def lay(img, color, mask): return img+(hexed(color)-img)*np.clip(mask, 0, 1)[..., None]


def finish(img, levels=20):
    """Quantise like hand-placed pixels while keeping hue."""
    return np.clip(np.round(img/255*levels)/levels*255, 0, 255)


def save(name, rgb, alpha=None):
    from PIL import Image
    alpha = np.full(rgb.shape[:2], 255.) if alpha is None else alpha
    path = ASSETS/'textures'/f'{name}.png'
    Image.fromarray(np.dstack([rgb, alpha]).astype(np.uint8)).save(path, optimize=True)
    print(path.name, rgb.shape[:2])


def canvas(h, w, color): return np.ones((h, w, 3))*hexed(color)


def beldon(rng):
    H, W, B = 256, 256, 192
    v, u = np.mgrid[0:B, 0:W]
    t, a = v/(B-1), u/W
    ridge = .5+.5*np.cos(a*TAU*10)
    n, fine = cloud(rng, B, W, (6, 8)), cloud(rng, B, W, (24, 32), 3)
    skin = canvas(B, W, 0xA8737E)
    skin = lay(skin, 0x6F4966, (1-ridge)**2*.8*smooth(.03, .15, t))
    skin = lay(skin, 0xE2AE93, ridge**5*.65)
    skin = lay(skin, 0x5C3E5F, smooth(.52, .8, n)*.5)
    # Algae gardens on the sunlit crown.
    skin = lay(skin, 0x6F9476, smooth(.40, .62, n+.34*(1-t*4))*smooth(.36, .20, t+.10*(fine-.5))*.85)
    skin = lay(skin, 0xB9C98A, smooth(.66, .84, n*.6+fine*.5)*smooth(.28, .16, t)*.8)
    # Pale rolled lip, then the translucent sac with its veins.
    skin = lay(skin, 0xF0CDB2, np.exp(-((t-.485)/.032)**2)*.85)
    sac = smooth(.57, .66, t)
    skin = lay(skin, 0xE3A878, sac*.85)
    vein = np.abs(np.sin(a*TAU*7+5*n+3*t))
    skin = lay(skin, 0x8E4A5C, sac*smooth(.16, .02, vein)*.85)
    skin = lay(skin, 0x633C58, smooth(.9, 1, t)*.7)
    skin *= (.86+.28*fine)[..., None]
    img = np.zeros((H, W, 3)); alpha = np.full((H, W), 255.)
    img[:B] = skin
    glow, ga = np.zeros((H, W, 3)), np.zeros((H, W))
    # Two rows of light organs along each seam, larger towards the lip.
    for lobe in range(10):
        for i in range(15):
            row, side = 18+i*5.2, (-1 if i % 2 else 1)*(2.3+.05*i)
            cu, r = ((lobe+.5)*W/10+side) % W, .9+.07*i
            du = np.minimum(abs(u-cu), W-abs(u-cu))
            d = np.hypot(du, v-row)
            core, soft = d < r, np.clip(1-d/(r*2.8), 0, 1)
            color = 0x7FF5E1 if i % 3 else 0xFFE0A0
            glow[:B] = np.where((soft > 0)[..., None], hexed(color), glow[:B])
            ga[:B] = np.maximum(ga[:B], soft*120+core*135)
    hot = sac*smooth(.13, .01, vein)*(.5+.5*fine)
    glow[:B] = np.where((hot > .05)[..., None], hexed(0xFFB163), glow[:B])
    ga[:B] = np.maximum(ga[:B], hot*170)
    rim = np.exp(-((t-.485)/.012)**2)*(.35+.65*ridge)
    glow[:B] = np.where((rim > .1)[..., None], hexed(0xFFD9B0), glow[:B])
    ga[:B] = np.maximum(ga[:B], rim*150)
    # Tendrils on the left, translucent-edged oral arms on the right.
    h, tw = H-B, 64
    v, u = np.mgrid[0:h, 0:tw]
    s = v/h
    arm = lay(canvas(h, tw, 0xBE8086), 0x5E3E62, s*.8)
    arm = lay(arm, 0xF3D0B4, (np.sin(v*1.15) > .55)*.55*(1-s))
    arm *= (.85+.3*cloud(rng, h, tw, (10, 6), 2))[..., None]
    img[B:, :tw] = arm
    fw = W-tw
    v, u = np.mgrid[0:h, 0:fw]
    s, e = v/h, np.abs(u/fw*2-1)
    veil = lay(canvas(h, fw, 0xE4AD95), 0x8A5672, s*.75+.2*e)
    veil = lay(veil, 0xFFE3C4, (np.abs(np.sin(u*.21+np.sin(v*.3))) < .16)*.6)
    veil = lay(veil, 0x9C5264, (e < .12)*.6)
    img[B:, tw:] = veil
    lace = cloud(rng, h, fw, (7, 18), 3, (False, False))
    alpha[B:, tw:] = np.where((e > .62) & (lace < .28+.35*(e-.62)/.38), 0, 255)
    save('entity/beldon', finish(img, 26), alpha)
    save('entity/beldon_glow', glow, np.clip(ga, 0, 255))


def aiwha(rng):
    W, H, B = 256, 256, 128
    v, u = np.mgrid[0:B, 0:W]
    t, a = v/(B-1), u/W
    back = .5+.5*np.cos(a*TAU)
    n, fine = cloud(rng, B, W, (7, 9)), cloud(rng, B, W, (26, 40), 3)
    skin = canvas(B, W, 0x5E7488)
    skin = lay(skin, 0x33475C, smooth(.45, .95, back+.25*(n-.5)))
    belly = smooth(.40, .22, back+.14*(n-.5))
    skin = lay(skin, 0xD6DDD8, belly)
    # Throat pleats, dapples and old scars.
    skin = lay(skin, 0x8FA0A6, belly*(np.sin(a*TAU*26) > .45)*(t < .42)*.8)
    skin = lay(skin, 0xA7BDC6, smooth(.70, .78, n)*(back > .45)*.65)
    for _ in range(24):
        x0, y0, k, l = rng.random()*W, rng.random()*B, rng.uniform(-1, 1), rng.uniform(5, 17)
        line = (np.abs((v-y0)-k*(u-x0)) < .7) & (np.abs(u-x0) < l/2)
        skin = lay(skin, 0xC4D3D8, line*(back > .25)*.5)
    skin *= (.88+.24*fine)[..., None]
    for cu in (W*.29, W*.71):
        d = np.hypot((u-cu)*1.0, (v-15)*1.5)
        skin = lay(skin, 0xE8E9DD, (d < 5.2)*.9)
        skin = lay(skin, 0x12161C, d < 3.3)
        skin = lay(skin, 0xF5FFFF, np.hypot(u-cu+1, v-14.2) < .9)
    mouth = np.abs(v-(7+10*np.abs(back-.36))) < .8
    skin = lay(skin, 0x26323E, mouth*(back < .52)*(t < .2)*.9)
    img = np.zeros((H, W, 3)); img[:B] = skin
    # Wing: rows from root to tip, columns over the top (left) and back underneath (right).
    for y0, y1, x0, x1 in [(128, 216, 0, W), (216, 256, 0, 128), (216, 256, 128, 256)]:
        h, w = y1-y0, x1-x0
        v, u = np.mgrid[0:h, 0:w]
        s, k = v/h, u/w*2
        n = cloud(rng, h, w, (6, 9), 4, (False, False))
        top = lay(canvas(h, w, 0x4A6076), 0x2B3D50, s*.7+.4*(n-.4))
        under = lay(canvas(h, w, 0xC9D4D2), 0x6D8494, s*.85+.4*(n-.5))
        part = np.where((k < 1)[..., None], top, under)
        # Finger bones fan out under the skin.
        fan = np.abs(np.sin((np.where(k < 1, k, 2-k)*4.2+s*1.1)*np.pi))
        part = lay(part, 0x8EA5B2, smooth(.16, .03, fan)*.42)
        edge = np.minimum(np.abs(k-1), np.minimum(k, 2-k))
        part = lay(part, 0xAFC4CC, (np.abs(k-1) < .05)*.6)
        part = lay(part, 0xA7BDC6, (smooth(.74, .80, n))*.5)
        img[y0:y1, x0:x1] = part*(.92+.16*cloud(rng, h, w, (22, 30), 2))[..., None]
    save('entity/aiwha', finish(img, 28))


def krayt(rng):
    W, H, B = 256, 256, 160
    v, u = np.mgrid[0:B, 0:W]
    t, a = v/(B-1), u/W
    back = .5+.5*np.cos(a*TAU)
    n = cloud(rng, B, W, (8, 9))

    def scales(v, u, w, sx, sy):
        row = np.floor(v/sy)
        x = (u+(row % 2)*sx/2) % sx/sx-.5
        y = v % sy/sy
        rim = (np.hypot(x*1.9, y-.05) > .88) | (y > .88)
        return rim, y, (row*31+np.floor((u+(row % 2)*sx/2) % w/sx)*17) % 7/7
    rim, y, tone = scales(v, u, W, 8, 5)
    skin = canvas(B, W, 0xA5793F)
    skin = lay(skin, 0x6B4826, smooth(.52, .95, back+.4*(n-.5)))
    skin = lay(skin, 0xC79B58, tone*.35)
    band = np.sin(t*62+3*n) > .35
    skin = lay(skin, 0x573A22, band*(back > .42)*.5)
    skin = lay(skin, 0x4A301C, rim*.55*(back > .2))
    skin = lay(skin, 0xEBC98C, (y < .3)*.30*(back > .2))
    plate = smooth(.30, .17, back)
    skin = lay(skin, 0xE0C391, plate)
    skin = lay(skin, 0x8D6A40, plate*(v % 6 < 1.4)*.8)
    skin = lay(skin, 0xD9B277, smooth(.72, .82, n)*.4)
    img = canvas(H, W, 0xA5793F)
    img[:B] = skin*(.9+.2*cloud(rng, B, W, (40, 60), 2))[..., None]
    # Skull and jaw: column 0 is the crown, the middle is the roof of the mouth.
    h = 92
    for x0, w, lower in [(0, 97, False), (97, 97, True)]:
        v, u = np.mgrid[0:h, 0:w]
        t, a = v/(h-1), u/(w-1)
        back = .5+.5*np.cos(a*TAU)
        n = cloud(rng, h, w, (6, 6))
        rim, y, tone = scales(v, u, w, 7, 5)
        head = lay(canvas(h, w, 0xA87B42), 0x5F4024, n*.6)
        head = lay(head, 0xCDA25F, tone*.4)
        head = lay(head, 0x49301D, rim*.6)
        # For the lower jaw the mouth faces up, so the inside is at column 0.
        inside = smooth(.56, .74, back) if lower else smooth(.40, .20, back)
        head = lay(head, 0x8E3B36, inside)
        head = lay(head, 0x4E1C20, inside*(np.sin(t*70) > .2)*.6)
        head = lay(head, 0x2C1013, inside*smooth(.45, .05, t))
        if lower: head = lay(head, 0xC4625A, inside*(np.minimum(a, 1-a) < .09)*(t > .2)*.9)
        gum = np.exp(-((back-(.54 if lower else .43))/.05)**2)
        head = lay(head, 0xD8B98A, gum*.75)
        if not lower:
            for cu in (.205, .795):
                d = np.hypot((a-cu)*w, (v-39)*1.15)
                head = lay(head, 0x2A1A12, d < 8)
                head = lay(head, 0xFFB52E, d < 5.6)
                head = lay(head, 0xFFE58A, d < 3)
                head = lay(head, 0x140A06, (np.abs((a-cu)*w) < 1.1) & (d < 5.4))
            for cu in (.09, .91):
                head = lay(head, 0x20120C, np.hypot((a-cu)*w, (v-82)*1.6) < 3)
        img[164:, x0:x0+w][:h] = head
    v, u = np.mgrid[0:H-164, 0:W-194]
    s = v/(H-164)
    horn = lay(canvas(H-164, W-194, 0x8B6B47), 0xF4E5C2, smooth(0, .75, s))
    horn = lay(horn, 0x5C4129, (np.sin(v*.85) > .7)*(1-s)*.6)
    horn = lay(horn, 0xFFF8E6, (np.sin(u*.9) > .8)*.35)
    img[164:, 194:] = horn
    save('entity/krayt', finish(img, 28))


def sprites(rng):
    # A billow with a sunlit top, dark creases and no hard rim.
    n = 128
    y, x = np.mgrid[0:n, 0:n]/(n-1)*2-1
    height = np.zeros((n, n))
    for i in range(34):
        a, r = i*2.39996, .56*np.sqrt(i/34)
        q = .40-.20*i/34+rng.uniform(-.03, .05)
        cx, cy = r*np.cos(a), r*np.sin(a)
        height = np.maximum(height, np.sqrt(np.clip(q*q-(x-cx)**2-(y-cy)**2, 0, 1))+.10*(1-r))
    wisps = cloud(rng, n, n, (6, 6), 5, (False, False))
    r = np.hypot(x, y)
    # Opacity follows thickness, so the edges are vapour rather than an outline.
    alpha = np.clip(height/.42, 0, 1)**1.25*smooth(.98, .30, r+.55*(wisps-.5))
    gy, gx = np.gradient(height+.05*wisps)
    light = .80+np.clip(-gy*5.5-gx*2.5, -.30, .20)+.10*(wisps-.5)
    shade = np.clip(light, .42, 1)*255
    save('fx/billow', np.dstack([shade]*3), alpha*235)

    # Left boot, toe up: a lugged sole with a separate heel.
    h, w = 32, 16
    y, x = np.mgrid[0:h, 0:w]
    lean = 7.6-1.1*np.exp(-((y-7)/8)**2)
    sole = (np.abs(x-lean) < np.where(y < 5, 2.4+.75*y, 5.6-.10*(y-5))) & (y > 0) & (y < 19)
    heel = (np.abs(x-7.4) < np.where(y > 28, 3.2, 4.3)) & (y > 21) & (y < 31)
    tread = (y % 4 < 1) & sole | (y == 25) & heel
    a = np.where(sole | heel, 205., 0)
    a[tread] = 105
    print_ = np.full((h, w, 3), 255.)
    save('fx/boot_print', print_, a)
    n = 16
    y, x = np.mgrid[0:n, 0:n]
    a = np.where(np.hypot((x-7.5)/4.3, (y-10.4)/3.3) < 1, 200., 0)
    for cx, cy in [(3, 5.4), (6.2, 2.9), (9.6, 2.9), (12.4, 5.4)]:
        a[np.hypot(x-cx, (y-cy)*.8) < 1.7] = 190
    save('fx/paw_print', np.full((n, n, 3), 255.), a)


# ------------------------------------------------------------------ audio

RATE = 24000


def audio():
    import soundfile as sf
    rng = np.random.default_rng(1977)
    entries, captions = {}, {}

    def noise(count, freq, width):
        f = np.fft.rfftfreq(count, 1/RATE)
        band = np.exp(-.5*((f-freq)/width)**2)*np.minimum(1, f/45)
        out = np.fft.irfft(band*np.exp(1j*rng.random(len(f))*TAU), count)
        return out/out.std()

    def glide(t, keys):
        """Phase of a tone that passes through (time, frequency) keys."""
        when, freq = zip(*keys)
        f = np.exp(np.interp(t, when, np.log(freq)))
        # Round the corners so a voice never yodels between keys.
        k = np.hanning(int(RATE*.09)); f = np.convolve(np.pad(f, len(k)//2, 'edge'), k/k.sum(), 'same')[len(k)//2:][:len(t)]
        return np.cumsum(f)*TAU/RATE

    def env(t, keys): return np.interp(t, *zip(*keys))

    def space(x, taps, tail, color):
        """Distance: a few hard echoes, then a long dark wash."""
        size = int(RATE*tail)
        wash = noise(size, color, color*.8)*np.exp(-np.arange(size)/RATE*5/tail)
        n = len(x)+size
        wet = np.fft.irfft(np.fft.rfft(x, n)*np.fft.rfft(wash, n), n)
        wet /= np.abs(wet).max()+1e-9
        out = np.pad(x, (0, size)).astype(float)
        for delay, gain in taps:
            d = int(delay*RATE)
            out[d:d+len(x)] += x[:max(0, len(out)-d)]*gain
        return out+wet*np.abs(x).max()*.42

    def write(key, title, x, peak=.9, level=.17):
        x = x-x.mean()
        x = np.tanh(x*min(level/x.std(), 2.2/np.abs(x).max()))
        x *= peak/np.abs(x).max()
        n = int(RATE*.35); x[-n:] *= np.linspace(1, 0, n)**2; x[:60] *= np.linspace(0, 1, 60)
        (ASSETS/'sounds/wild').mkdir(exist_ok=True)
        sf.write(ASSETS/f'sounds/wild/{key}.ogg', x, RATE, format='OGG', subtype='VORBIS')
        label = 'subtitles.pinnacleofpower.'+key
        entries[key] = dict(subtitle=label, sounds=[f'pinnacleofpower:wild/{key}'])
        captions[label] = title
        print(key, round(len(x)/RATE, 1), 's rms', round(float(x.std()), 3))

    T = lambda s: np.arange(int(RATE*s))/RATE

    # Two low lungs a fifth apart, sliding and beating against each other.
    t = T(8.5)
    song = np.zeros_like(t)
    for ratio, gain, late in [(1, 1, 0), (1.503, .5, .5), (.5, .6, .1), (2.01, .22, .9)]:
        ph = glide(t-late, [(0, 92*ratio), (1.8, 131*ratio), (3.4, 118*ratio), (5.2, 176*ratio), (8, 84*ratio)])
        ph = ph+.5*np.sin(TAU*4.1*t)*env(t, [(0, 0), (4, 1), (8, .3)])
        song += gain*(np.sin(ph)+.32*np.sin(2*ph)+.12*np.sin(3*ph))*env(t-late, [(0, 0), (1.1, .8), (3.2, .5), (5, 1), (7.4, 0)])
    song += .10*noise(len(t), 310, 90)*env(t, [(0, 0), (1.5, 1), (6, .8), (8, 0)])
    write('beldon_song', 'Beldon sings to its herd', space(song, [(.31, .25), (.74, .12)], 3.2, 300), level=.15)

    t = T(3.6)
    call = np.zeros_like(t)
    for start, keys, vol in [(0, [(0, 310), (.45, 640), (1.1, 520), (1.8, 250)], [(0, 0), (.12, 1), (1.1, .8), (1.8, 0)]),
                             (1.75, [(0, 460), (.3, 890), (.85, 410), (1.5, 300)], [(0, 0), (.08, .8), (.8, .5), (1.4, 0)])]:
        s = np.maximum(0, t-start); ph = glide(s, keys)+1.1*np.sin(TAU*13*s)*env(s, [(0, 0), (.6, .5), (1.5, 1)])
        call += env(s, vol)*(t >= start)*(np.sin(ph)+.45*np.sin(2*ph+.6*np.sin(ph))+.18*np.sin(3*ph))
        call += .12*env(s, vol)*(t >= start)*noise(len(t), 900, 420)
    write('aiwha_call', 'Aiwha calls across the waves', space(call, [(.22, .3), (.47, .16)], 2.4, 800))

    def burst(length, body, wash, decay):
        t = T(length)
        x = 1.4*np.sin(glide(t, [(0, body*2.6), (.18, body), (length, body*.6)]))*np.exp(-t*3.2)
        x += noise(len(t), wash, wash*.7)*(1-np.exp(-t*40))*np.exp(-t*decay)*.8
        return t, x

    t, x = burst(3.8, 48, 900, 1.5)
    x += .55*noise(len(t), 3200, 1700)*env(t, [(0, 0), (.25, .4), (.9, .75), (1.8, .4), (3.6, 0)])
    write('aiwha_splash', 'Something huge breaks the surface', x)
    t, x = burst(4.2, 37, 420, 1.1)
    x += .5*noise(len(t), 2600, 1500)*env(t, [(0, 0), (.12, .8), (1.4, .5), (3.9, 0)])*(.75+.25*noise(len(t), 7, 5)*.5)
    write('sand_burst', 'Dunes burst open', x)
    t = T(5.5)
    x = noise(len(t), 58, 24)*1.1+noise(len(t), 190, 90)*.35*(1+.6*np.sin(TAU*2.3*t+2*np.sin(t)))
    x += .20*noise(len(t), 1900, 1100)
    write('krayt_burrow', 'Something moves beneath the sand', x*env(t, [(0, 0), (2.2, .6), (4.7, 1), (5.4, .2)]), level=.2)

    # Roar: a pitch-swept glottal buzz through three moving throat resonances, torn by subharmonics.
    t = T(4.4)
    ph = glide(t, [(0, 58), (.35, 128), (1.4, 112), (2.6, 88), (4.2, 41)])
    buzz = sum(np.sin(k*ph+rng.random()*6)/k**.72 for k in range(1, 34))
    buzz *= 1+.55*np.sin(ph/2)+.3*np.sin(ph/3)
    buzz += .9*noise(len(t), 700, 600)
    roar, size, hop = np.zeros(len(t)+4096), 2048, 512
    win, f = np.hanning(size), np.fft.rfftfreq(size, 1/RATE)
    for i in range(0, len(t)-size, hop):
        p = i/len(t)
        shape = .08+sum(g*np.exp(-.5*((f-c)/w)**2) for g, c, w in [
            (1.1, 230+420*np.sin(np.pi*p)**.8, 110), (.8, 820+640*np.sin(np.pi*p), 170), (.42, 2300, 420)])
        roar[i:i+size] += np.fft.irfft(np.fft.rfft(buzz[i:i+size]*win)*shape, size)
    roar = roar[:len(t)]
    roar += .5*roar.std()*np.sin(ph/2)
    roar *= env(t, [(0, 0), (.22, .9), (.5, 1), (2.4, .85), (4.2, 0)])
    write('krayt_roar', 'Krayt dragon roars', space(roar, [(.27, .30), (.61, .18), (1.1, .1)], 2.8, 420), level=.21)

    def thunder(length, crack, floor):
        t = T(length)
        x = noise(len(t), floor, floor*.7)*env(t, [(0, 0), (.05, 1), (.6, .7), (length*.5, .3), (length, 0)])
        for _ in range(9):
            at = rng.uniform(0, length*.42); s = np.maximum(0, t-at)
            x += rng.uniform(.3, .8)*(t >= at)*np.exp(-s*rng.uniform(3, 7))*noise(len(t), rng.uniform(45, 150), 60)
        return x+crack*noise(len(t), 620, 480)*np.exp(-t*4.5)
    write('ring_impact', 'Distant meteor strike booms', space(thunder(5.5, .55, 62), [(.5, .3)], 2, 160))
    write('eruption', 'Volcano erupts', space(thunder(7.5, .9, 48)+0, [(.42, .4), (.95, .25)], 2.6, 130), level=.22)
    write('eruption_rumble', 'Volcano rumbles', thunder(7, 0, 40)+.4*noise(RATE*7, 85, 30), .7, .15)

    for name, additions in [('sounds.json', entries), ('lang/en_us.json', captions)]:
        file = ASSETS/name
        text = file.read_text(encoding='utf-8')
        existing = json.loads(text)
        for k, v in additions.items(): assert existing.get(k, v) == v, k
        new = {k: v for k, v in additions.items() if k not in existing}
        if new:
            file.write_text(text.rstrip()[:-1].rstrip()+',\n'+json.dumps(new, indent=2, ensure_ascii=False)[2:]+'\n', encoding='utf-8')


if __name__ == '__main__':
    mode = sys.argv[1] if len(sys.argv) > 1 else ''
    if mode == 'textures':
        for i, paint in enumerate([beldon, aiwha, krayt, sprites]): paint(np.random.default_rng(100+i))
    elif mode == 'audio': audio()
    else: sys.exit(__doc__)
