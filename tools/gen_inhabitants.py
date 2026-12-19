"""Generate the native material atlases, eggs and voiced calls. Needs NumPy, Pillow and SoundFile."""
from pathlib import Path
import argparse
import json
import zlib
import numpy as np
from PIL import Image
import soundfile as sf
from gen_citizens import colors as uniforms, paint

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
rng = np.random.default_rng(819)
audio_rng = np.random.default_rng(2026)
rate = 32000
tau = 2 * np.pi

# hide, muzzle, cloth, hem, boots, iris, bone, alloy, weave. Pitch and syllable contours.
kinds = {
    'veli_guide': ('2a9b99 86d7c1 233758 eab855 1b233d ffc633 ffe6b4 8795a0 387293', 171, [1, 1.31, .8, 1.09], 'clicks'),
    'orri_broker': ('b45367 ef9c85 512154 ffbb68 261d33 80ffdf ffeac0 c79357 a73751', 111, [1.2, .9, 1.15], 'burbles'),
    'kesh_courier': ('c0743e f2c284 aa4924 eac443 333748 57e5ff e8f4f1 647387 28667b', 258, [1, 1.45, 1.21, .88, 1.14], 'chatters'),
    'dune_bellow': ('936047 d0a16c 59372e b17a4b 40232a e8a02f f1cc92 906a56 754532', 58, [.96, .78], 'bellows'),
    'rime_strider': ('c7d9df ffeedd 6a7a8c 5a4f47 324253 81e5f7 dbbe8e 8a9da9 899bab', 149, [1.36, 1, .82], 'croons'),
    'canopy_vix': ('556c43 ffdfa0 2b534e ff9234 3b3132 aaffbb ffffcb 936436 b76b2c', 735, [1, 1.34, 1.4], 'chirps'),
    'iron_tusk': ('395065 738796 223344 a9bed6 18202e ffd674 ffe2a1 546f87 8cb8be', 79, [.92, 1.26, .72], 'barks'),
    'cinder_newt': ('5b3032 9a4329 6b331d ff6320 2d212d ffcc41 efb489 673e44 fb7422', 310, [.87, 1.14], 'hisses'),
    'crater_mite': ('645884 6a799b 454267 8cfaff 29344c b2ecff fbeaea 8b86aa 4988aa', 495, [.74, 1.15, .95, 1.45], 'clicks'),
    'rust_sail': ('b95d3f e89857 782924 73d9cc 4c2730 b5fff5 ffce83 b19e67 317279', 187, [1.22, 1, .69], 'brays'),
}


# Individually chosen coats, markings and eyes for wild populations.
coats = {
    'dune_bellow': ['c89861 f5d8a2 875438 dcaa69 623929 f5c64d ffe7b8 ae8457 b77342',
                    '635153 ad8263 372538 e0b276 332135 f2c48e f4e6b6 947b72 826561'],
    'rime_strider': ['859aae c9d3db 374462 745e50 28273b f8ba63 f0ddb4 587881 495e7d',
                     'eee2cf fff1df a79987 906755 4c4442 7ac9dc ffeacd 918170 c2b196'],
    'canopy_vix': ['a04e2f ffd3a1 62362b ffbd42 3e2731 a0eeed ffe2ad 865843 e38144',
                   '325a64 b2ddc9 24393e 69dbb0 202733 ffd673 e6ffe1 53858a 498f7b'],
    'iron_tusk': ['74533c b28b63 542e24 e2bc8c 321e23 78ffe5 ffe7c1 936343 c47c42',
                  '3c625b 7ea393 203832 96ccc1 19262b ffa654 e9dfc5 587974 8eb69a'],
    'cinder_newt': ['302c48 854744 282138 58cddc 1c1e34 fdfc98 ebb489 644543 58cddd',
                    '513b26 b35e30 7d432d ffad34 362721 fff588 fff0d1 90663e ffdf62'],
    'crater_mite': ['8e7361 b29a85 563935 ffd477 36252e ffc758 fcebdd ad9779 dfac5e',
                    '405965 688b8c 28354b b5f5ce 1b1d31 6effb9 eafbe6 647e8b 5dada8'],
    'rust_sail': ['834339 d89153 541e2f ffbc52 381c29 fdffac ffdb9c b58b65 b85233',
                  '7c7169 e3b989 5f3a42 b8ccfd 342235 e2f9ff ffe5bf bba78d 545c8a']
}


def texture(name, colors, noise=rng):
    atlas = np.zeros((96, 256, 3), dtype=np.uint8)
    for i, color in enumerate(colors.split() + ['14121c']):
        rgb = np.array(list(bytes.fromhex(color)))
        y, x = np.indices((32, 64))
        grain = noise.normal(0, 4 if i != 5 else 1, y.shape)
        if i in (0, 1):
            grain += (y % 6 < 2) * 6 - ((x * 3 + y) % 11 < 2) * 8
        if i in (2, 4, 7):
            grain += (x % 4 == 1) * 6 - (y % 6 == 0) * 9
        if i == 8:
            grain += ((x + y) % 6 == 0) * 28 - ((x + y) % 6 == 1) * 18
        if i in (3, 6):
            grain += (y % 3 == 1) * 14
        ix, iy = 64 * (i % 4), 32 * (i // 4)
        atlas[iy:iy + 32, ix:ix + 64] = (rgb + grain[:, :, None]).clip(0, 255)
    Image.fromarray(atlas).save(root / 'textures/entity' / f'{name}.png')


def band_noise(n, low, high, local_rng):
    if n <= 8:
        return np.zeros(n)
    f = np.fft.rfftfreq(n, 1.0 / rate)
    src = np.fft.rfft(local_rng.normal(size=n))
    mask = (1.0 - np.exp(-(f / max(20.0, low)) ** 4)) * np.exp(-(f / max(low + 50.0, high)) ** 4)
    out = np.fft.irfft(src * mask, n=n)
    return out / max(1e-4, np.std(out))


def glottal(phase, openness=0.48, fry=0.0):
    """Rosenberg-inspired asymmetric glottal flow waveform with optional period-doubled vocal fry."""
    cycle = phase / tau
    u = np.mod(cycle, 1.0)
    odd = np.mod(np.floor(cycle), 2.0)
    open_u = np.where(u < openness, u / openness, 0.0)
    pulse = np.where(
        u < openness,
        np.sin(np.pi * open_u) ** 1.35 - 0.34 * np.sin(tau * open_u),
        -0.06 * np.exp(-12.0 * (u - openness)),
    )
    if fry > 0.0:
        pulse *= 1.0 - fry * 0.58 * odd
    return pulse - np.mean(pulse)


def trill(t, rate_hz, depth):
    """Non-sinusoidal throat / uvular rolling flap modulation."""
    if depth <= 0.0:
        return np.ones_like(t)
    wobble = 1.0 + 0.12 * np.sin(tau * 3.1 * t)
    ph = np.cumsum(rate_hz * wobble) * tau / rate
    flap = (0.5 + 0.5 * np.cos(ph)) ** 1.65
    return (1.0 - depth) + depth * flap


def formant_filter(sig, f1, f2, f3, b1=115.0, b2=165.0, b3=280.0):
    """Short-frame overlap-add STFT vocal-tract resonance shaper (256-sample Hann, 75% overlap)."""
    n = len(sig)
    if n < 256:
        return sig
    win_len = 256
    hop = 64
    win = np.hanning(win_len)
    padded = np.pad(sig, (win_len // 2, win_len))
    out = np.zeros_like(padded)
    norm = np.zeros_like(padded)
    freqs = np.fft.rfftfreq(win_len, 1.0 / rate)
    tilt = 1.0 / (1.0 + (freqs / 2600.0) ** 2) ** 0.45

    for start in range(0, len(padded) - win_len + 1, hop):
        mid = min(n - 1, max(0, start))
        c1, c2, c3 = f1[mid], f2[mid], f3[mid]
        h = (
            1.15 / (1.0 + ((freqs - c1) / b1) ** 2)
            + 0.78 / (1.0 + ((freqs - c2) / b2) ** 2)
            + 0.36 / (1.0 + ((freqs - c3) / b3) ** 2)
            + 0.05
        ) * tilt
        spec = np.fft.rfft(padded[start:start + win_len] * win)
        frame = np.fft.irfft(spec * h, n=win_len) * win
        out[start:start + win_len] += frame
        norm[start:start + win_len] += win * win

    norm = np.maximum(norm, 1e-4)
    return (out / norm)[win_len // 2:win_len // 2 + n]


def click_train(n, rate_hz, center_hz, bw_hz, jitter, local_rng):
    """Sharp chitinous mandible / tongue clicks resonating through an exoskeleton cavity."""
    sig = np.zeros(n)
    step = rate / max(4.0, rate_hz)
    pos = int(step * local_rng.uniform(0.15, 0.45))
    while pos < n - int(rate * 0.015):
        burst_len = min(n - pos, int(rate * 0.022))
        bt = np.arange(burst_len) / rate
        f_jit = center_hz * local_rng.uniform(0.86, 1.18)
        ping = (
            np.sin(tau * f_jit * bt)
            + 0.52 * np.sin(tau * (f_jit * 1.48) * bt + 0.7)
            + 0.35 * band_noise(burst_len, max(400, f_jit - bw_hz), f_jit + bw_hz, local_rng)
        )
        sig[pos:pos + burst_len] += ping * np.exp(-bt * 240.0) * local_rng.uniform(0.65, 1.15)
        pos += max(120, int(step * local_rng.uniform(1.0 - jitter, 1.0 + jitter)))
    return sig


def plosive(n, center_hz, local_rng):
    """Short consonant burst (k/t/ch) on syllable onset."""
    m = min(n, int(rate * 0.028))
    if m <= 8:
        return np.zeros(n)
    bt = np.arange(m) / rate
    burst = band_noise(m, max(400, center_hz * 0.65), center_hz * 1.45, local_rng) * np.exp(-bt * 130.0)
    out = np.zeros(n)
    out[:m] = burst
    return out


def vocal_syllable(length, hz_start, hz_end, f1_pair, f2_pair, f3_val,
                   openness=0.46, fry=0.0, trill_hz=0.0, trill_depth=0.0,
                   breath=0.14, click_hz=0.0, click_center=2600.0, attack_ms=10.0,
                   b1=115.0, b2=170.0, local_rng=audio_rng):
    n = max(512, int(rate * length))
    t = np.arange(n) / rate
    u = t / max(1e-4, length)

    # Smooth organic pitch contour with micro-jitter & natural intonation vibrato
    drift = np.interp(u, np.linspace(0.0, 1.0, 10), local_rng.normal(0.0, 0.024, 10))
    hz = (hz_start + (hz_end - hz_start) * (u ** 0.85)) * (1.0 + 0.032 * np.sin(tau * 5.8 * t) + drift)
    if trill_hz > 0.0:
        hz *= 1.0 + 0.055 * trill_depth * np.sin(tau * trill_hz * t)
    hz = np.maximum(35.0, hz)
    phase = np.cumsum(hz) * tau / rate

    src = glottal(phase, openness=openness, fry=fry)
    src *= trill(t, max(12.0, trill_hz), trill_depth)
    air = band_noise(n, 700.0, 4800.0, local_rng)
    raw = src + breath * (0.45 + 0.75 * np.exp(-10.0 * u)) * air

    f1 = np.linspace(f1_pair[0], f1_pair[1], n)
    f2 = np.linspace(f2_pair[0], f2_pair[1], n)
    f3 = np.full(n, f3_val)
    tract = formant_filter(raw, f1, f2, f3, b1=b1, b2=b2, b3=280.0)
    tract /= max(1e-4, np.std(tract))

    if click_hz > 0.0:
        clicks = click_train(n, click_hz, click_center, 750.0, 0.25, local_rng)
        tract += 0.55 * clicks / max(0.08, np.std(clicks))

    attack = max(0.004, attack_ms / 1000.0)
    env = np.minimum(1.0, t / attack) * (np.sin(np.pi * np.clip(u, 0.0, 1.0)) ** 0.62 + 0.12 * np.exp(-3.0 * u))
    env = np.clip(env, 0.0, 1.0)
    return tract * env


def gap(sec):
    return np.zeros(max(16, int(rate * sec)))


def voice_jawa(alarm, variant, local_rng, base_scale=1.0):
    """Rapid high nasal chatter with sharp consonant plosives and playful interrogative rises."""
    vowels = [((820, 620), (2250, 2750)), ((560, 910), (1650, 2450)), ((740, 490), (2400, 2100)), ((680, 940), (1950, 2850))]
    parts = []
    if alarm:
        for i in range(2):
            f1p, f2p = vowels[(i + variant) % len(vowels)]
            syl = vocal_syllable(local_rng.uniform(0.095, 0.13), 430 * base_scale, 690 * base_scale,
                                 f1p, f2p, 3500.0, openness=0.42, breath=0.16, attack_ms=6.0, local_rng=local_rng)
            syl += 0.65 * plosive(len(syl), 2900.0, local_rng)
            parts.extend([syl, gap(0.042)])
    else:
        count = 4 if variant != 1 else 5
        pitch = (355.0 + 38.0 * variant) * base_scale
        for i in range(count):
            f1p, f2p = vowels[(i + variant) % len(vowels)]
            length = local_rng.uniform(0.068, 0.115)
            up = 1.28 if i == count - 1 else local_rng.uniform(0.84, 1.18)
            h0 = pitch * local_rng.uniform(0.92, 1.12)
            syl = vocal_syllable(length, h0, h0 * up, f1p, f2p, 3450.0,
                                 openness=0.40, breath=0.13, attack_ms=5.0, b1=95.0, b2=145.0, local_rng=local_rng)
            if i % 2 == 0 or i == count - 1:
                syl += 0.72 * plosive(len(syl), local_rng.uniform(2400.0, 3400.0), local_rng)
            parts.extend([syl * local_rng.uniform(0.75, 1.05), gap(local_rng.uniform(0.018, 0.048))])
    return np.concatenate(parts)


def voice_wookiee(alarm, variant, local_rng, pitch_hz=86.0, heavy=True):
    """Deep rolling throat growl-roars and warm guttural Wookiee / Huttese speech."""
    parts = []
    if alarm:
        growl = vocal_syllable(0.46, pitch_hz * 1.18, pitch_hz * 1.65,
                               (420, 620), (880, 1340), 2150.0,
                               openness=0.52, fry=0.35, trill_hz=26.0, trill_depth=0.68,
                               breath=0.22, attack_ms=14.0, b1=125.0, b2=190.0, local_rng=local_rng)
        tail = vocal_syllable(0.24, pitch_hz * 1.45, pitch_hz * 0.85,
                              (540, 320), (1180, 780), 2050.0,
                              openness=0.54, fry=0.45, trill_hz=22.0, trill_depth=0.72,
                              breath=0.26, local_rng=local_rng)
        parts.extend([growl, gap(0.03), tail])
    elif heavy:
        s1 = vocal_syllable(local_rng.uniform(0.32, 0.44), pitch_hz * 0.92, pitch_hz * (1.28 + 0.08 * variant),
                            (340, 560), (760, 1220), 2100.0,
                            openness=0.54, fry=0.32, trill_hz=23.5, trill_depth=0.74,
                            breath=0.22, attack_ms=22.0, b1=130.0, b2=185.0, local_rng=local_rng)
        s2 = vocal_syllable(local_rng.uniform(0.28, 0.38), pitch_hz * 1.18, pitch_hz * 0.78,
                            (510, 310), (1120, 740), 2000.0,
                            openness=0.52, fry=0.44, trill_hz=21.0, trill_depth=0.78,
                            breath=0.28, attack_ms=16.0, local_rng=local_rng)
        parts.extend([s1, gap(0.045), s2])
    else:
        contours = [(0.16, 1.0, 1.24, (400, 590), (960, 1340)),
                    (0.19, 1.16, 0.88, (560, 360), (1290, 880)),
                    (0.15, 0.95, 1.18, (370, 510), (920, 1210))]
        if variant == 1:
            contours = contours[::-1]
        for ln, a, b, f1p, f2p in contours:
            syl = vocal_syllable(ln * local_rng.uniform(0.85, 1.15), pitch_hz * a, pitch_hz * b,
                                 f1p, f2p, 2180.0, openness=0.50, fry=0.26, trill_hz=25.0, trill_depth=0.58,
                                 breath=0.18, attack_ms=14.0, local_rng=local_rng)
            parts.extend([syl, gap(local_rng.uniform(0.03, 0.065))])
    return np.concatenate(parts)


def voice_tusken(alarm, variant, local_rng, pitch_hz=124.0):
    """Hoarse braying vocal-fry barks inspired by Tusken Raiders."""
    parts = []
    if alarm:
        for _ in range(2):
            bray = vocal_syllable(0.18, pitch_hz * 0.95, pitch_hz * 1.72,
                                  (640, 890), (1380, 1920), 2650.0,
                                  openness=0.45, fry=0.62, trill_hz=30.0, trill_depth=0.42,
                                  breath=0.34, attack_ms=8.0, b1=135.0, b2=210.0, local_rng=local_rng)
            parts.extend([bray, gap(0.055)])
    else:
        lead = vocal_syllable(local_rng.uniform(0.18, 0.24), pitch_hz * (0.88 + 0.06 * variant), pitch_hz * 1.56,
                              (620, 870), (1280, 1860), 2600.0,
                              openness=0.44, fry=0.60, trill_hz=28.0, trill_depth=0.36,
                              breath=0.30, attack_ms=10.0, b1=130.0, b2=200.0, local_rng=local_rng)
        parts.extend([lead, gap(0.06)])
        barks = 2 if variant == 0 else 3
        for _ in range(barks):
            bk = vocal_syllable(local_rng.uniform(0.085, 0.125), pitch_hz * 1.24, pitch_hz * 0.86,
                                (760, 520), (1650, 1140), 2550.0,
                                openness=0.43, fry=0.68, breath=0.36, attack_ms=6.0, local_rng=local_rng)
            bk += 0.55 * plosive(len(bk), 1850.0, local_rng)
            parts.extend([bk * local_rng.uniform(0.82, 1.05), gap(local_rng.uniform(0.042, 0.075))])
    return np.concatenate(parts)


def voice_geonosian(alarm, variant, local_rng, pitch_hz=175.0, buggy=True):
    """Chitinous mandible clicks, thorax buzz-trills, and buzzing nasal insectoid speech."""
    parts = []
    if alarm:
        clicks = click_train(int(rate * 0.14), 38.0, 2900.0, 950.0, 0.28, local_rng)
        shriek = vocal_syllable(0.24, pitch_hz * 1.35, pitch_hz * 0.92,
                                (680, 910), (1950, 2750), 3350.0,
                                openness=0.36, fry=0.25, trill_hz=44.0, trill_depth=0.68,
                                breath=0.32, click_hz=32.0, click_center=3100.0, attack_ms=6.0, local_rng=local_rng)
        parts.extend([clicks * 0.75, shriek])
    else:
        phrases = 2 if buggy else 3
        for _ in range(phrases):
            c_len = int(rate * local_rng.uniform(0.09, 0.15))
            clack = click_train(c_len, local_rng.uniform(22.0, 34.0), local_rng.uniform(2100.0, 3400.0),
                                850.0, 0.30, local_rng)
            buzz = vocal_syllable(local_rng.uniform(0.14, 0.21),
                                  pitch_hz * local_rng.uniform(0.92, 1.12),
                                  pitch_hz * local_rng.uniform(0.76, 1.24),
                                  (580, 740), (1750, 2380), 3250.0,
                                  openness=0.36, fry=0.22, trill_hz=local_rng.uniform(38.0, 50.0), trill_depth=0.70,
                                  breath=0.22, click_hz=26.0, click_center=2750.0, attack_ms=7.0,
                                  b1=110.0, b2=160.0, local_rng=local_rng)
            parts.extend([clack * 0.65, buzz, gap(local_rng.uniform(0.028, 0.062))])
    return np.concatenate(parts)


def call(name, alarm, variant):
    """Build expressive Empire-at-War style alien vocalization; mono with warm chamber tail."""
    seed = zlib.crc32(f'{name}:{alarm}:{variant}'.encode('utf-8'))
    local_rng = np.random.default_rng(seed)
    if name == 'kesh_courier':
        wave = voice_jawa(alarm, variant, local_rng, base_scale=1.0)
    elif name == 'canopy_vix':
        wave = voice_jawa(alarm, variant, local_rng, base_scale=1.28)
    elif name == 'orri_broker':
        wave = voice_wookiee(alarm, variant, local_rng, pitch_hz=104.0, heavy=False)
    elif name == 'dune_bellow':
        wave = voice_wookiee(alarm, variant, local_rng, pitch_hz=72.0, heavy=True)
    elif name == 'rime_strider':
        wave = voice_wookiee(alarm, variant, local_rng, pitch_hz=128.0, heavy=True)
    elif name == 'iron_tusk':
        wave = voice_tusken(alarm, variant, local_rng, pitch_hz=118.0)
    elif name == 'rust_sail':
        wave = voice_tusken(alarm, variant, local_rng, pitch_hz=164.0)
    elif name == 'veli_guide':
        wave = voice_geonosian(alarm, variant, local_rng, pitch_hz=168.0, buggy=False)
    elif name == 'crater_mite':
        wave = voice_geonosian(alarm, variant, local_rng, pitch_hz=245.0, buggy=True)
    else:  # cinder_newt: volcanic hiss + reptile clicks + raspy growl
        wave = voice_geonosian(alarm, variant, local_rng, pitch_hz=195.0, buggy=True)
        hiss = band_noise(len(wave), 2100.0, 5600.0, local_rng) * (0.42 + 0.32 * np.sin(np.arange(len(wave)) / rate * 36.0))
        env = np.minimum(1.0, np.arange(len(wave)) / (rate * 0.04)) * np.linspace(1.0, 0.25, len(wave))
        wave = 0.72 * wave + 0.42 * hiss * env

    wave = np.tanh(0.44 * wave / max(0.08, np.std(wave)))
    for delay, gain in [(0.042, 0.14), (0.086, 0.085), (0.148, 0.042)]:
        k = int(rate * delay)
        wave = np.pad(wave, (0, k)) + gain * np.pad(wave, (k, 0))
    fade = min(len(wave), int(rate * 0.035))
    wave[:min(len(wave), int(rate * 0.004))] *= np.linspace(0.0, 1.0, min(len(wave), int(rate * 0.004)))
    wave[-fade:] *= np.linspace(1.0, 0.0, fade)
    peak = 0.76 if alarm else 0.68
    return peak * wave / max(1e-4, np.max(np.abs(wave)))


def write_json(path, obj):
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def paint_coats():
    for name, palettes in coats.items():
        for n, palette in enumerate(palettes, 1):
            texture(f'{name}_{n}', palette, np.random.default_rng(zlib.crc32(name.encode())+n))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--sounds-only', action='store_true',
                        help='Regenerate life sound clips and life entries in sounds.json without touching textures.')
    args = parser.parse_args()

    language = root / 'lang/en_us.json'
    definitions = root / 'sounds.json'
    lang = json.loads(language.read_text(encoding='utf-8'))
    sounds = json.loads(definitions.read_text(encoding='utf-8'))
    life_dir = root / 'sounds/life'
    life_dir.mkdir(exist_ok=True, parents=True)

    for name, (colors, base, notes, verb) in kinds.items():
        label = name.replace('_', ' ').title()
        if not args.sounds_only:
            if name in uniforms:
                rng.standard_normal((3, 10, 32, 64))
                for variant, palette in enumerate(uniforms[name]):
                    paint(name, variant, palette)
            else:
                texture(name, colors)
            lang['entity.pinnacleofpower.' + name] = label
            lang[f'item.pinnacleofpower.{name}_spawn_egg'] = label + ' Spawn Egg'
            write_json(root / f'models/item/{name}_spawn_egg.json', {'parent': 'minecraft:item/template_spawn_egg'})

        for alarm in (False, True):
            key = name + ('_alarm' if alarm else '_call')
            sub = 'subtitles.pinnacleofpower.' + key
            if not args.sounds_only:
                lang[sub] = label + (' ' + ('cries out' if alarm else verb))
            files = []
            variants = 2 if alarm else 3
            for v in range(variants):
                rel = f'life/{key}_{v}'
                ogg_path = root / 'sounds' / (rel + '.ogg')
                clip = call(name, alarm, v)
                sf.write(ogg_path, clip, rate, format='OGG', subtype='VORBIS')
                decoded, sr = sf.read(ogg_path)
                assert decoded.ndim == 1 and sr == rate and np.max(np.abs(decoded)) < 1.0
                files.append('pinnacleofpower:' + rel)
            sounds[key] = {'subtitle': sub, 'sounds': files}

    if not args.sounds_only:
        paint_coats()
        for who, lines in {
            'veli_guide': [
                'Heading to the Senate? Take the silver avenue west from the skyport.',
                'Follow the eastern causeway. The Temple opens beneath the five spires.',
                'The cyan pads on either side of the skyport take you down two decks. A third ride brings you home.',
                'Need a pilot? Try Republic Skyport at X 96, Z 0. The deck is at Y 85.'],
            'kesh_courier': [
                'Need credits? Look for an Orri with a gold clasp. They know the rates before the boards do.',
                'Last delivery to Tatooine, an entire herd followed my wheat shipment.',
                'Keep your berries packed on Endor unless you want a little green shadow.',
                'A crate of iron nuggets came back from the Moon with six extra legs.']}.items():
            for n, line in enumerate(lines):
                lang[f'dialogue.pinnacleofpower.{who}.{n}'] = line
        write_json(language, lang)

    write_json(definitions, sounds)


if __name__ == '__main__':
    main()
