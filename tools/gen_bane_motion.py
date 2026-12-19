"""Keyframe Bane in combat ticks and baked GeckoLib angles. Run after tools/gen_bane.py."""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower"
rig = json.loads((ASSETS/"geo/entity/bane_spirit.geo.json").read_text())
bones = {b["name"] for b in rig["minecraft:geometry"][0]["bones"]}
clips = {}


def pose(lift=1, chest=(-6,0,0), right=(9,32,18,0,5,19), left=(9,32,18,0,5,19),
         gaze=(0,0), cloth=(12,0), advance=0):
    """Arms: shoulder pitch, elbow bend, abduction, inward turn, wrist extension, finger curl.
    The collar rides on the chest. Shoulder guards lift separately to clear the raised arms.
    """
    joints = {"root":[0,lift,-advance]}

    def rotate(name,pitch=0,yaw=0,roll=0):
        joints[name] = [-pitch,-yaw,roll]

    lean,turn,bank=chest
    wind,drift=cloth
    rotate("chest",*chest)
    rotate("mask",gaze[0]-lean,gaze[1]-turn,-bank*.72)
    for sign,side,arm in ((1,"right",right),(-1,"left",left)):
        pitch,bend,spread,twist,wrist,curl=arm
        rotate(side+"Arm",pitch,sign*twist,sign*spread)
        rotate(side+"Plate",pitch*.13,0,sign*min(38,spread*.43+max(0,pitch-50)*.14))
        rotate(side+"Fore",bend)
        rotate(side+"Hand",wrist)
        rotate(side+"Claw",curl)
        rotate(side+"Sash",7+wind*.16,-turn*.25,sign*(8+wind*.26)+drift)
    rotate("tabard",7+wind*.34,turn*.17,drift*.75)
    for i in range(5):
        rotate("panel"+str(i),-wind-3*(i%2),0,(i-2)*(4+.11*wind)+drift)
        rotate("hem"+str(i),-wind*.44+(i-2)*2,0,drift*.4+(i-2)*2)
    assert joints.keys()==bones
    return joints


def clip(name,*keys):
    assert keys[0][0]==0 and all(a[0]<b[0] for a,b in zip(keys,keys[1:]))
    tracks={}
    for bone in sorted(bones):
        frames={}
        for i,(t,frame) in enumerate(keys):
            if 0<i<len(keys)-1 and keys[i-1][1][bone]==frame[bone]==keys[i+1][1][bone]:
                continue
            frames[str(t/20)]=[round(v,3) for v in frame[bone]]
        tracks[bone]={"position" if bone=="root" else "rotation":frames}
    clips[name]=dict(animation_length=keys[-1][0]/20,bones=tracks)


ready=pose()
fist=(3,65,14,38,-12,76)
rest=(-8,23,15,0,1,25)
open_hand=(32,35,52,-5,16,6)
summon=(41,91,49,-21,8,26)
bow=pose(-3,(-27,0,0),fist,fist,(-52,0),(10,0))
# His eyes find the visitor before his shoulders unfold out of the stone.
clip("rise",(0,pose(-23,(-38,0,0),fist,fist,(-52,0))),
     (13,bow),(18,bow),(24,pose(0,(-21,0,0),fist,fist,(-3,0))),
     (36,pose(6,(9,-9,2),summon,open_hand,(9,0),(38,2))),
     (46,pose(3,(2,-7,0),(41,77,34,9,11,16),rest,(-2,0),(31,1))),(56,ready))
# Fold into the ember cloud, swap flanks in silhouette, then burst out.
clip("veil",(0,ready),(5,pose(3,(4,24,3),open_hand,rest,(1,0),(33,-6))),
     (9,pose(-4,(-34,64,9),fist,fist,(-20,17),(51,-15))),
     (11,pose(-4,(-34,-64,-9),fist,fist,(-20,-17),(51,15))),
     (16,pose(3,(0,-16,-3),rest,open_hand,(1,0),(27,5))),(20,ready))
# Draw the claw wide. Drive from the sternum, sweep in three ticks, let the glove follow through.
clip("reave",(0,ready),(6,pose(0,(-11,-32,6),(-25,35,45,-10,8,42),open_hand,(0,0),(18,7))),
     (13,pose(2,(2,-57,10),(8,40,85,-10,7,11),(28,48,13,32,0,52),(3,-8),(28,13))),
     (16,pose(3,(-3,-42,7),(33,39,79,0,3,17),fist,(1,-4),(30,11))),
     (18,pose(1,(-18,12,-6),(106,8,12,20,-9,34),rest,(-6,6),(43,3),4)),
     (21,pose(0,(-24,57,-11),(84,31,4,23,-18,51),rest,(-11,13),(37,-13),3)),
     (26,pose(1,(-11,25,-4),(41,35,17,12,-4,31),rest,(-6,0),(25,-8))))
# Crook both wrists to gather charge. Release with the heels of the palms and recoil.
gather=(19,84,27,39,-8,59)
bolt=(100,6,10,17,52,-12)
clip("storm",(0,ready),(8,pose(2,(3,8,0),gather,fist,(-10,0),(16,0))),
     (16,pose(4,(11,-4,0),gather,gather,(3,0),(29,0))),
     (18,pose(3,(4,0,0),gather,gather,(0,0),(32,0))),
     (20,pose(0,(-12,0,0),bolt,bolt,(-6,0),(52,0),3)),
     (23,pose(2,(-4,0,0),bolt,bolt,(-3,0),(44,0),1)),
     (26,pose(1,(-10,0,0),bolt,bolt,(-6,0),(40,0),2)),(30,ready))
# Lift an invisible weight in one hand, clench, then stamp its outline into the floor.
clip("brand",(0,ready),(7,pose(2,(-5,15,-5),rest,(45,50,24,10,9,5),(-7,0),(19,0))),
     (14,pose(5,(8,27,-9),rest,(64,91,34,-29,8,0),(18,-10),(32,3))),
     (17,pose(5,(7,27,-9),rest,(66,93,34,-28,5,79),(0,0),(34,5))),
     (20,pose(-1,(-22,-21,7),rest,(68,12,8,12,-17,74),(-21,0),(48,-6),3)),
     (23,pose(0,(-17,-17,6),rest,(59,14,8,12,-20,55),(-16,0),(42,-4),2)),(28,ready))
# The Rule of Two is a continuous phrase. Open the ring with both arms, then crush it in a fist.
wide=(22,15,79,-8,15,5)
spread=pose(4,(6,0,0),wide,wide,(5,0),(42,0))
clip("master",(0,ready),(10,pose(0,(-18,0,0),fist,fist,(-30,0),(15,0))),
     (19,pose(2,(-13,0,0),gather,gather,(-3,0),(27,0))),
     (23,pose(1,(-22,0,0),gather,gather,(-3,0),(32,0))),
     (25,pose(6,(14,0,0),wide,wide,(14,0),(53,0))),(28,spread),(32,spread))
high=(38,100,73,-32,11,8)
clip("apprentice",(0,spread),(10,pose(6,(12,0,0),high,high,(20,0),(46,0))),
     (18,pose(6,(7,0,0),summon,summon,(2,0),(35,0))),
     (21,pose(5,(5,0,0),summon,summon,(1,0),(32,0))),
     (23,pose(-1,(-31,0,0),fist,fist,(-24,0),(55,0),2)),(26,bow),(30,bow))
clip("exposed",(0,bow),(6,pose(0,(16,8,5),open_hand,rest,(43,0),(21,-6))),
     (13,pose(-2,(-30,-9,-6),rest,rest,(-40,-12),(19,4))),
     (24,pose(-2,(-28,-7,-5),rest,rest,(-26,0),(13,1))),
     (30,pose(0,(-16,-7,-4),rest,rest,(0,0))),(36,ready))
clip("recover",(0,pose(0,(-12,3,3),rest,rest,(-6,0),(28,2))),
     (8,pose(2,(-7,4,1),rest,rest,(-4,0),(16,0))),(18,ready))
clip("ascend",(0,ready),(8,bow),(14,pose(4,(-12,0,0),fist,fist,(-5,0),(31,0))),
     (19,pose(9,(25,0,0),high,high,(49,0),(57,0))),
     (26,pose(7,(18,0,0),wide,wide,(28,0),(48,0))),(32,spread),(38,ready))
clip("fall",(0,ready),(4,pose(3,(23,17,9),wide,open_hand,(44,16),(41,-5))),
     (8,pose(1,(-9,27,8),gather,rest,(-9,0),(26,-8))),
     (13,pose(-5,(-38,41,12),rest,rest,(-55,5),(44,-13))),
     (20,pose(-28,(-50,67,17),rest,rest,(-70,46),(62,-16))))

out=ASSETS/"animations/entity/bane_spirit.animation.json"
out.write_text(json.dumps(dict(format_version="1.8.0",animations=clips),separators=(',',':')).replace('},"bones"', '},\n"bones"').replace('}},"','}},\n"')+'\n')
