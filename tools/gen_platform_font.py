"""Night Line bitmap font. Stroke coordinates follow the supplied three-column chart."""
from pathlib import Path
import json
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/pinnacleofpower"
# Polylines on a 20 by 14 grid. The final eight cells are the paired sounds
# CH, AE, EO, KH, NG, OO, SH and TH, in chart order.
paths = {
    "A":"1,1 1,5 11,5 19,1;1,13 1,9 11,9 19,13",
    "B":"1,5 5,1 15,1 19,5;1,9 5,13 15,13 19,9;6,7 14,7",
    "C":"2,1 2,6;8,4 8,10;14,7 14,13",
    "D":"1,1 15,1 5,13;1,6 10,6",
    "E":"1,1 7,13 12,1 18,1 18,13",
    "F":"1,5 1,13 18,13;1,8 19,2;10,1 10,13",
    "G":"2,1 2,13 12,13 18,3 8,3 8,8",
    "H":"1,1 19,1;1,7 19,7;5,13 15,13",
    "I":"2,5 6,1 6,13",
    "J":"1,8 10,7 18,2 14,13 1,13",
    "K":"1,1 18,1 18,13 1,13",
    "L":"1,7 11,13 11,1",
    "M":"15,1 10,1 3,13 15,13",
    "N":"3,1 1,7 3,13;6,13 12,1 18,13",
    "O":"1,13 6,1 13,1 19,13 1,13",
    "P":"11,1 4,1 2,4 2,10 4,13 11,13 11,1;16,1 16,13",
    "Q":"18,5 18,1 1,1 1,13 14,13",
    "R":"2,1 17,1 6,13",
    "S":"1,8 18,13 18,1;8,1 18,13",
    "T":"1,6 9,13 17,6;9,1 9,13",
    "U":"1,5 1,13 18,13 18,1 12,1 7,6",
    "V":"1,1 8,7 8,13;8,7 15,1",
    "W":"1,1 19,1 19,13 1,13 1,1",
    "X":"3,13 9,1 15,13 3,13",
    "Y":"1,1 8,13 15,1;8,1 12,8",
    "Z":"1,10 7,4 16,4 16,10 1,10;16,1 16,13",
    "0":"1,1 17,1 17,13 1,13 1,1",
    "1":"1,1 10,1 10,13",
    "2":"1,5 1,1 17,1 17,6 1,6 1,13 17,13",
    "3":"1,1 17,1 17,13 1,13;6,7 17,7",
    "4":"7,1 1,7 17,7;13,1 13,13",
    "5":"17,1 1,1 1,13 17,13;1,7 17,7",
    "6":"17,1 1,1 1,13 17,13 17,7 1,7",
    "7":"1,1 17,1 5,13",
    "8":"1,1 17,1 17,13 1,13 1,1;1,7 17,7",
    "9":"17,7 1,7 1,1 17,1 17,13 1,13",
    "'":"4,2 1,6", "&":"1,4 18,4 9,13;5,1 5,7;9,1 9,7",
    ".":"1,10 1,13", ":":"1,3 1,6;1,10 1,13",
    "-":"1,7 11,7", "/":"10,1 1,13",
    "!":"2,1 2,13 6,13", "?":"1,1 6,6 6,13",
}
pairs = ["1,1 14,1 19,13 1,13","17,1 1,1 1,13 17,13;1,7 8,7",
         "1,7 6,1 11,7 16,7 19,13 1,13","1,13 6,5 13,5;13,1 13,13",
         "1,13 7,1 15,1 15,13","1,1 18,1 13,12 1,12;1,1 1,5",
         "1,1 1,10 14,10 18,1;5,13 14,13","1,1 18,1 18,13 2,13;6,7 18,7"]
paths.update({chr(0xe100+i):p for i,p in enumerate(pairs)})
sheet = Image.new("RGBA",(8*24,7*16))
pen = ImageDraw.Draw(sheet)
for i,strokes in enumerate(paths.values()):
    for stroke in strokes.split(";"):
        pen.line([(i%8*24+x+1,i//8*16+y+1) for x,y in
                  (map(int,pt.split(",")) for pt in stroke.split())],fill="white",width=3,joint="curve")
sheet.save(root/"textures/font/metro.png")
chars="".join(paths).ljust(56,"\0")
providers=[dict(type="space",advances={" ":7}),
           dict(type="bitmap",file="pinnacleofpower:font/metro.png",ascent=8,height=9,
                chars=[chars[i:i+8] for i in range(0,len(chars),8)]),
           dict(type="reference",id="minecraft:default")]
(root/"font/metro.json").write_text(json.dumps(dict(providers=providers),indent=2)+"\n")
