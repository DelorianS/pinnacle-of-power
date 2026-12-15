"""Author the blasters as multipart voxel models and synthesize their audio from scratch."""
from pathlib import Path
import json
import numpy as np
import soundfile as sf
from PIL import Image

assets = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"


def model(name, long, palette):
    image = Image.new("RGB", (16, 16))
    for i, hex_value in enumerate(palette.split()):
        base = bytes.fromhex(hex_value)
        for x in range(4):
            for y in range(4):
                shade = (1.18, 1, .94, .79)[y] if i < 7 else 1
                image.putpixel((i % 4 * 4 + x, i // 4 * 4 + y),
                               tuple(min(255, int(v * shade)) for v in base))
    image.save(assets / f"textures/item/{name}.png")
    parts = []

    def block(c, y, front, rear, w, h, offset=0):
        u, v = c % 4 * 4, c // 4 * 4
        face = dict(uv=[u+.1, v+.1, u+3.9, v+3.9], texture="#metal")
        if c >= 7:
            face["forge_data"] = {"block_light": 15, "sky_light": 15}
        parts.append({"from": [8+offset-w/2, y, front], "to": [8+offset+w/2, y+h, rear],
                      "faces": {d: face for d in ["up","down","north","south","east","west"]}})

    block(0, 1, 8, 11, 2.4, 7)
    for i in range(4):
        block(1, 1.4+i*1.22, 7.8, 11.2, 2.65, .72)
    block(4, .7, 7.55, 11.5, 2.9, .84)
    block(2, 4.5, 4.5, 8, .64, .5)
    block(2, 5, 4.5, 5, .64, 2.2)
    block(4, 5.7, 6.7, 7.4, .6, 1.5)
    block(0, 7, 1, 13, 3.6, 3.6)
    block(3, 8, 2, 12, 4.15, 2.2)
    block(1, 10.5, 1, 12.5, 2.55, .76)
    block(4, 7.4, 11.4, 12.3, 4.24, 3.5)
    block(7, 8.4, 12.9, 13.1, 2.1, .56)
    for sign in (-1, 1):
        block(0, 8.22, 3.4, 10.6, .2, 1.5, sign*2.1)
        block(7, 8.67, 8.6, 10.3, .26, .35, sign*2.1)
        for z in [4.6, 5.9, 7.2]:
            block(5, 8.12, z, z+.44, .49, 1.74, sign*2)
    if long:
        block(1, 6.9, 12.8, 19, 2.8, 2.4)
        block(3, 5.8, 17, 20, 3.2, 4.6)
        block(0, 5.6, 19.6, 20.7, 3.5, 4.9)
        block(0, 11, 4, 10, 1.45, 1.4)
        block(3, 12, 2, 12, 2, 1.95)
        for z in (1, 10.9):
            block(4, 11.65, z, z+1.54, 2.7, 2.65)
        block(7, 12.22, 12, 12.56, 1.56, 1.56)
        block(0, 8, -11, 2, 1.72, 1.85)
        block(1, 8.23, -11.4, -.2, 2.1, 1.37)
        block(7, 8.34, -11.51, -11.38, 1.42, 1.1)
        for z in (-10.3, -9, -7.7, -6.4, -5.1):
            block(0, 7.74, z, z+.56, 2.68, 2.5)
        for y in (6.8, 10):
            block(3, y, -10, 1.4, 2.94, 1.1)
            block(5, y+.09, -11, -9.3, 3.28, .99)
        block(2, 5.9, -4.2, 1.9, 3.9, 2.35)
        for z in (-4, -2.55, -1.1, .35):
            block(4, 6.7, z, z+.61, 4.18, 4.6)
    else:
        block(2, 7.2, -.55, 2, 4.2, 3.65)
        block(1, 7.7, -5, 0, 2.6, 2.55)
        for z in (-5, -3.75, -2.5):
            block(4, 7.5, z, z+.57, 3, 2.95)
        block(7, 8.32, -7.59, -7.48, 1.54, 1.24)
        block(4, 11, -1, .1, .58, 1.14)
        block(0, 11, 9, 11, 2, 1)
        block(1, 11.68, 3.5, 11.3, 1.4, 1.5)
        for z in (3, 10):
            block(0, 11.45, z, z+1.6, 1.92, 1.95)
        block(7, 12, 11.59, 11.68, .92, .8)
        block(2, 8, -6.8, -5, 1.92, 2)
        block(0, 7.71, -7.5, -6.7, 2.43, 2.52)
        block(7, 11.32, 10.9, 11.2, 1.04, .38)
        for sign in (-1,1):
            block(4, 6.4, 1, 6, .57, 1.34, sign*1.55)

    def transform(rot, pos, scale):
        return dict(rotation=rot, translation=pos, scale=[scale]*3)
    displays = dict(gui=transform([20, 57, -19], [0, 0, 0], .52 if long else .76),
                    ground=transform([0,0,0], [0,3,0], .45), fixed=transform([0,90,0], [0,0,0], .5))
    for arm in ("righthand", "lefthand"):
        displays["firstperson_"+arm] = transform([0,0,0], [0,0,0], .64 if long else .75)
        displays["thirdperson_"+arm] = transform([0,0,0], [0,0.5,-1], .73 if long else .81)
    tex = "pinnacleofpower:item/"+name
    data = dict(textures=dict(metal=tex, particle=tex), elements=parts, display=displays)
    (assets / f"models/item/{name}.json").write_text(json.dumps(data, separators=(",",":"))+"\n")


(assets / "textures/item").mkdir(parents=True, exist_ok=True)
model("kestrel", False, "090B0D 18191B 34373A 212426 101112 686B70 000000 FF0B18")
model("aurora", True, "070809 141517 292B2E 1B1D1F 383A3D 575A5C 000000 15FF47")


def synth():
    rate = 44100
    t = np.arange(rate*2)/rate
    rng = np.random.default_rng(183)
    noise = rng.normal(size=len(t))
    roar = np.convolve(noise, np.ones(50)/7, "same")
    hiss = np.diff(noise, prepend=0)
    out = assets / "sounds/combat"
    out.mkdir(parents=True, exist_ok=True)

    def sweep(a, b, glide, decay, fm=0):
        phase = (b*t + (a-b)*glide*(1-np.exp(-t/glide)))*2*np.pi
        return np.sin(phase+fm*np.sin(phase*1.63)*np.exp(-t*18))*np.exp(-t/decay)

    def save(name, signal, length):
        dry = np.tanh(signal)
        for delay, gain in ((.048, .21), (.081, -.14), (.146, .085), (.214, .049)):
            n = int(rate*delay)
            dry[n:] += signal[:-n]*gain
        dry = dry[:int(rate*length)]
        dry *= np.minimum(1,t[:len(dry)]*1800)*np.minimum(1, (length-t[:len(dry)])*12)
        sf.write(out/(name+".ogg"), dry/max(.9, np.max(np.abs(dry)))*.82, rate)

    attack = .42*hiss*np.exp(-t*130)+.5*roar*np.exp(-t*32)
    save("pulse", attack+sweep(2610,135,.039,.096,1.22)+.57*sweep(950,102,.064,.118)
         +sweep(216,58,.021,.074), .62)
    save("lance", attack*1.4+sweep(1930,73,.072,.164,2.05)+.6*sweep(2440,285,.047,.169)
         +1.24*sweep(302,47,.038,.185)+.25*roar*np.exp(-t*10), 1.16)
    save("charge", (.04+.33*t)*sweep(110,1640,.93,2,.29)+.08*roar*t, 1.12)
    save("vent", .18*hiss*np.exp(-t*4)+.38*roar*np.exp(-t*5)+.24*sweep(1190,210,.1,.16), .93)
    save("plasma_hit", attack*1.53+.6*sweep(595,86,.02,.098,2)+.26*sweep(3930,920,.034,.093), .55)
    save("wall_kick", .88*sweep(187,49,.024,.074)+.88*roar*np.exp(-t*18)
         +.17*hiss*np.exp(-t*11)+.23*sweep(264,680,.1,.105), .58)
    save("resonance", sum(.31*sweep(f*.962,f,.021,.32) for f in [523.25,784,1046.5,1318.5]), 1.41)
    swell = np.exp(-((t-.245)/.103)**2)
    save("rift_cut", .31*sweep(184,950,.24,.235,1.7)+swell*(1.13*roar+.26*hiss)
         +np.roll(sweep(731,47,.079,.24,1.6)+sweep(127,38,.09,.3), int(rate*.21)), 1.58)


synth()
