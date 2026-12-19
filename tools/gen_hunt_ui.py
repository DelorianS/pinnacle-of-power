"""Pixel art for the Petranaki HUD and chat. Run with Pillow."""
import json
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/pinnacleofpower'
gui = root/'textures/gui'
gui.mkdir(parents=True, exist_ok=True)
(root/'font').mkdir(exist_ok=True)
# Draw one half of the crest and reflect across the middle eye.
head = Image.new('RGBA',(35,35))
pen = ImageDraw.Draw(head)
def shape(hexcolor, coords):
    for sign in (1,-1):
        pen.polygon([(17+x*sign,y) for x,y in coords],fill='#'+hexcolor)

shape('130f16',[(0,0),(10,0),(17,7),(17,23),(6,34),(0,34)])
shape('875137',[(0,1),(10,1),(16,7),(16,22),(5,33),(0,33)])
shape('f2c27b',[(0,1),(10,1),(16,7),(16,18),(14,19),(14,8),(9,3),(0,3)])
shape('151e25',[(0,3),(9,3),(14,8),(14,22),(5,31),(0,31)])
shape('3c5648',[(0,4),(6,4),(11,7),(9,11),(12,14),(10,21),(5,19),(0,20)])
shape('98b768',[(0,4),(6,4),(10,7),(6,6),(3,7),(0,9)])
shape('d7da8b',[(0,4),(2,4),(0,8)])
shape('10151a',[(0,9),(3,9),(4,13),(10,11),(9,17),(5,18),(0,15)])
shape('ffad22',[(0,10),(1,10),(1,12),(0,13)])
shape('ffee97',[(0,10),(0,11),(1,10)])
shape('ff9926',[(3,14),(8,13),(7,16),(5,16)])
shape('ffe7a0',[(4,14),(6,14),(6,15)])
shape('20271b',[(6,14),(6,16),(6,15)])
shape('758948',[(0,15),(3,16),(4,19),(0,18)])
shape('25151e',[(0,19),(7,20),(4,27),(0,28)])
shape('a13431',[(0,24),(4,25),(2,27),(0,27)])
shape('fff0c3',[(0,19),(1,19),(1,21),(0,20)])
shape('f7e7ac',[(3,19),(5,20),(4,23)])
shape('d8ad69',[(7,19),(10,18),(8,24),(4,27)])
shape('fff4c9',[(7,19),(8,19),(6,24),(5,25)])
shape('c9bc7a',[(0,29),(4,27),(3,29),(0,30)])
head.save(gui/'acklay_crest.png')
# 9x9 silhouettes with a two-tone metallic edge. Glyph order matches the explicit reward IDs.
glyphs = {
    'Q': [16,56,108,198,403,198,108,56,16],
    'L': [16,56,124,254,511,124,108,198,130],
    'H': [56,198,257,313,321,313,257,198,56],
    'R': [16,56,108,198,387,56,108,198,387],
    'B': [16,124,146,273,471,273,146,124,16],
    'S': [16,56,84,186,511,186,84,56,16],
    'V': [511,325,325,238,124,56,16,56,124],
    'I': [16,108,198,313,273,273,146,84,56],
    'F': [16,16,56,56,124,254,455,273,16],
    'C': [16,40,68,130,273,170,68,40,16],
}
sheet = Image.new('RGBA',(10*len(glyphs),10))
for i,rows in enumerate(glyphs.values()):
    for y,row in enumerate(rows):
        for x in range(9):
            if row & (1<<x):
                shade = 255 if y < 5 else 210
                sheet.putpixel((10*i+x,y),(shade,shade,shade,255))
sheet.save(gui/'reward_marks.png')
font = {"providers":[{"type":"bitmap","file":"pinnacleofpower:gui/reward_marks.png",
                      "height":10,"ascent":8,"chars":[''.join(glyphs)]}]}
(root/'font/rewards.json').write_text(json.dumps(font,indent=2)+'\n')
