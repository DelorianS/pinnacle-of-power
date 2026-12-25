"""Bake mono positional voices. Run with the path to the supplied Ithorian dialogue MP3."""
import argparse
import json
from pathlib import Path

import numpy as np
import soundfile as sf

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
RATE = 32000
# Cuts in the quiet gaps, grouped by delivery. Leave consonants on either side intact.
CUTS = [
    (8.12,10.18), (14.76,16.98), (23.90,26.20), (53.49,54.84),
    (59.18,61.17), (67.70,69.21), (69.39,71.43), (71.54,73.75),
    (77.88,79.30), (79.31,79.98), (80.24,82.04), (96.55,98.17),
    (128.58,130.28), (141.44,142.88), (150.26,151.65), (151.96,153.23),
    (153.38,155.62), (155.76,157.38), (157.69,159.19), (180.78,181.67),
    (183.99,184.66), (187.67,189.25), (189.67,191.46), (191.81,194.04),
    (194.44,197.41), (197.79,199.26), (206.10,207.44), (209.91,211.91),
    (212.17,215.71), (223.47,224.96)
]
# Semitones, low shelf in dB, vocal resonance (Hz), lines, ambient calls, distress sounds.
VOICES = {
    'ithorian_botanist': (-1, 4, 350, [24, 28, 23, 6, 0], [26, 21, 25], [20, 3]),
    'seln_surveyor': (3, -3, 1800, [1, 16, 2, 7, 4], [3, 14, 11], [9, 19]),
    'veyr_navigator': (1, 1, 820, [7, 27, 16, 6, 22], [19, 10, 13], [20, 9]),
    'veli_guide': (4, -2, 1200, [23, 27, 12, 18, 24], [], []),
    'orri_broker': (-3, 3, 600, [4, 10, 11, 17, 8], [], []),
    'kesh_courier': (6, -5, 2400, [0, 2, 14, 15, 1], [], []),
}


def voice(wave, sr, shift, bass, formant, echo):
    # Apply EQ before conversion to avoid folding the upper band into the dialogue.
    step = sr * 2 ** (shift / 12) / RATE
    freq = np.fft.rfftfreq(len(wave), 1 / sr)
    shelf = bass / (1 + (freq / 230) ** 4)
    peak = 3.8 * np.exp(-.5 * ((freq - formant) / (.31 * formant)) ** 2)
    band = np.clip((freq - 40) / 50, 0, 1) * np.clip((sr / (2*step) - freq) / 2200, 0, 1)
    filtered = np.fft.irfft(np.fft.rfft(wave) * band * 10 ** ((shelf + peak) / 20), n=len(wave))
    out = np.interp(np.arange(0, len(wave)-1, step), np.arange(len(wave)), filtered)
    if echo:  # Veyr's paired resonating sacs
        out[736:] += .24 * out[:-736]
        out[1184:] -= .13 * out[:-1184]
    out = np.tanh(.145 * out / max(.001, np.sqrt(np.mean(out**2))))
    out[:320] *= np.linspace(0, 1, 320)
    out[-960:] *= np.linspace(1, 0, 960)
    return out * min(1.25, .78 / np.max(np.abs(out)))


def mouth_track(clip):
    """One 4-bit amplitude per game tick with a soft knee and a silence floor."""
    frame = RATE // 20
    padded = np.pad(clip, (0, -len(clip) % frame))
    rms = np.sqrt(np.mean(padded.reshape(-1, frame)**2, axis=1))
    strength = np.sqrt(np.clip((rms - .018) / .26, 0, 1))
    return ''.join(format(int(round(v*15)), 'x') for v in strength) + '0'


def port_voices(sounds, timing):
    # Use different takes from the baked voice banks, then shape each species' register.
    for name, pitch, low, hz, sources in [
        ('rodian_mechanic', 5, -4, 2100, ['veyr_navigator','seln_surveyor','ithorian_botanist']),
        ('duros_pilot', -2, 1, 1050, ['seln_surveyor','veyr_navigator','ithorian_botanist']),
        ('aqualish_stevedore', -5, 4, 310, ['ithorian_botanist','veyr_navigator','seln_surveyor']),
        ('gungan_resident', 2, 2, 1250, ['seln_surveyor','ithorian_botanist','veyr_navigator'])
    ]:
        def takes(category, count):
            return [f'{sources[i%3]}_{category}_{i}' for i in range(count)]
        bake(name, pitch, low, hz, takes('speech',5), takes('call',3), takes('alarm',2), sounds, timing)


def bake(name, pitch, low, hz, lines, calls, alarms, sounds, timing, wave=None, sr=None):
    for category, fragments in zip(('speech','call','alarm'), (lines,calls,alarms)):
        if not fragments:
            continue
        key = name + '_' + category
        files, tracks = [], []
        for i, fragment in enumerate(fragments):
            semitones = pitch + (.35, -.55, .1, .55, -.25)[i] + (2 if category == 'alarm' else 0)
            if isinstance(fragment, str):
                sample, rate = sf.read(ROOT / 'sounds/life' / (fragment + '.ogg'))
            else:
                start, end = CUTS[fragment]
                sample, rate = wave[round(start*sr):round(end*sr)], sr
            clip = voice(sample, rate, semitones, low, hz, name=='veyr_navigator')
            filename = f'life/{key}_{i}'
            path = ROOT / 'sounds' / (filename + '.ogg')
            sf.write(path, clip, RATE, subtype='VORBIS')
            decoded, rate = sf.read(path)
            assert decoded.ndim == 1 and rate == RATE and np.max(np.abs(decoded)) < 1
            files.append('pinnacleofpower:' + filename)
            if category == 'speech':
                tracks.append(mouth_track(decoded))
        subtitle = 'subtitles.pinnacleofpower.' + key
        if tracks:
            sounds.pop(key, None)
            for i, ref in enumerate(files):
                sounds[f'{key}_{i}'] = {'subtitle': subtitle, 'sounds': [ref]}
            timing.append('            case ' + name.upper() + ' -> List.of(' +
                          ',\n                '.join(json.dumps(t) for t in tracks) + ');')
        else:
            sounds[key] = {'subtitle': subtitle, 'sounds': files}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mp3', type=Path)
    args = parser.parse_args()
    sound_map = ROOT / 'sounds.json'
    sounds = json.loads(sound_map.read_text(encoding='utf-8'))
    wave, sr = sf.read(args.mp3, always_2d=True)
    wave = wave.mean(axis=1)
    if len(wave) < 225 * sr:
        raise ValueError('Expected the full Ithorian recording')
    timing = []
    for name, (pitch, low, hz, lines, calls, alarms) in VOICES.items():
        bake(name, pitch, low, hz, lines, calls, alarms, sounds, timing, wave, sr)
    port_voices(sounds, timing)
    source = ROOT.parents[2] / 'java/com/pinnacle/pop/life/SpeechTiming.java'
    source.write_text('''package com.pinnacle.pop.life;

import java.util.List;

/** Generated by tools/gen_alien_voices.py. Each hex digit is one game tick of speech. */
final class SpeechTiming {
    static List<String> forSpecies(Species species) {
        return switch (species) {
''' + '\n'.join(timing) + '''
            default -> List.of();
        };
    }

    private SpeechTiming() {}
}
''', encoding='utf-8')
    sound_map.write_text(json.dumps(sounds, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


if __name__ == '__main__':
    main()
