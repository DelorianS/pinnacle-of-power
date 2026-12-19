"""Build the Wayfinder display typeface from hand-lettered nine-row glyphs."""
import json
import struct
import zlib
from pathlib import Path

# Seven-column capitals with clipped corners, low crossbars and open joins.
LETTERS = """
1c 36 63 63 63 7f 63 63 63
7e 63 63 62 7c 63 63 63 7e
3e 63 60 60 60 60 60 63 3e
7c 66 63 63 63 63 63 66 7c
7f 60 60 60 7c 60 60 60 7f
7f 60 60 60 7c 60 60 60 60
3f 60 60 60 67 63 63 63 3e
63 63 63 63 7f 63 63 63 63
0f 06 06 06 06 06 06 06 0f
1f 03 03 03 03 03 03 63 3e
63 66 6c 78 70 78 6c 66 63
60 60 60 60 60 60 60 60 7f
63 77 7f 6b 6b 63 63 63 63
63 73 73 7b 6b 6f 67 67 63
3e 63 63 63 63 63 63 63 3e
7e 63 63 63 7e 60 60 60 60
3e 63 63 63 63 63 6b 66 3b
7e 63 63 63 7c 6c 66 63 63
3f 60 60 60 3e 03 03 03 7e
7e 18 18 18 18 18 18 18 18
63 63 63 63 63 63 63 63 3e
63 63 63 63 63 36 36 1c 08
63 63 63 63 6b 6b 7f 77 63
63 63 36 1c 08 1c 36 63 63
63 63 63 36 1c 18 18 18 18
7f 03 06 0c 18 30 60 60 7f
"""
# Twin suns, crystal, eclipse, reticle, leaf and the pilot's wing.
SEALS = """
000 020 070 020 004 08e 1c4 000 1ff
010 038 054 054 155 0d6 07c 038 010
038 062 0c0 18a 18e 18a 0c0 062 038
010 07c 092 082 1bb 082 092 07c 010
001 00f 03d 079 0f3 0e6 04c 030 040
101 183 0c6 16d 0ba 054 038 010 000
"""
root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
atlas = root / 'textures/font/wayfinder.png'
atlas.parent.mkdir(exist_ok=True, parents=True)
(root / 'font').mkdir(exist_ok=True)
rows = [list(map(lambda v: int(v, 16), line.split()))
        for line in (LETTERS + SEALS).splitlines() if line]
assert len(rows) == 32 and all(len(row) == 9 for row in rows)
pixels = bytearray()
for band in range(4):
    for y in range(9):
        pixels.append(0)
        for i in range(band*8, band*8+8):
            bits = rows[i][y]
            shift = min((v & -v).bit_length()-1 for v in rows[i] if v)
            width = max(rows[i]).bit_length()-shift
            for x in range(9):
                lit = x < width and (bits >> (width+shift-x-1)) & 1
                pixels.extend((255,255,255,255 if lit else 0))

def chunk(tag, data):
    return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag+data))

atlas.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR',struct.pack('>IIBBBBB',72,36,8,6,0,0,0))
                  + chunk(b'IDAT',zlib.compress(pixels,9)) + chunk(b'IEND',b''))
chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ' + ''.join(chr(0xe010+i) for i in range(6))
font = {'providers':[{'type':'bitmap','file':'pinnacleofpower:font/wayfinder.png',
                      'ascent':8,'height':9,'chars':[chars[i:i+8] for i in range(0,32,8)]},
                     {'type':'reference','id':'minecraft:default'}]}
(root/'font/wayfinder.json').write_text(json.dumps(font,indent=2)+'\n')
