"""Generate the handheld nano constructor and its in-flight model."""
import json
from pathlib import Path

parts = []
def panel(start, end, finish):
    parts.append(dict(**{"from": start, "to": end}, faces={
        face: {"texture": "#" + finish, "uv": [2, 2, 14, 14]}
        for face in ("north", "south", "east", "west", "up", "down")
    }))

panel([4,5,4],[12,11,12],"dark")
panel([4.5,11,4.5],[11.5,12,11.5],"shell")
panel([5,12,6],[11,12.75,10],"titanium")
panel([5,4,5],[11,5,11],"shell")
panel([6,3,6],[10,4,10],"blue")
panel([5,6,3],[11,10,4],"titanium")
panel([6,6.5,2.5],[10,9.5,3],"dark")
panel([7,7,2],[9,9,2.5],"blue")
panel([6,7,12],[10,9,12.4],"blue")
for x in (1,12):
    panel([x,6,6],[x+3,10,10],"titanium")
    panel([x-.3,7,5],[x+3.3,10,11],"shell")
    panel([x+.4,5,6.5],[x+2.6,6,9.5],"blue")
    panel([x+.5,7.6,4.5],[x+2.5,9.4,5],"gold")
for x in (5,10):
    panel([x,3,4],[x+1,6,5],"titanium")
    panel([x,2,3],[x+1,3,5],"gold")
    panel([x,1.5,2],[x+1,2.5,3],"blue")
colors = dict(shell="alabaster",dark="dark_panel",blue="cyan_sign",gold="gold_panel",titanium="titanium_panel")
model = dict(parent="minecraft:block/block",textures={k:"pinnacleofpower:block/"+v for k,v in colors.items()},
             elements=parts, display={"gui":dict(rotation=[24,145,0],scale=[.98]*3),
                                      "fixed":dict(rotation=[0,0,0],scale=[1]*3)})
root=Path(__file__).resolve().parents[1]
(root/'src/main/resources/assets/pinnacleofpower/models/item/nano_droid.json').write_text(json.dumps(model,indent=2)+'\n')
