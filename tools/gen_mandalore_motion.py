"""Author the spirit's GeckoLib clips. Run with Python 3 from any directory.

Times are combat ticks. Rotations use GeckoLib's in-game axes, in degrees.
Pose the spear in court space so the wrist can follow a moving shoulder without
losing the point. Stance coordinates are 1/16 blocks relative to the actor.
"""
from math import acos, atan2, degrees, hypot
from pathlib import Path
import json

OUT = Path(__file__).resolve().parents[1]/"src/main/resources/assets/pinnacleofpower/animations/entity/mandalore_spirit.animation.json"
clips = {}


def pose(hips=(0,1,0), chest=(-7,-14,0), blade=(24,-28), arm=(6,36,10),
         off=(13,38,-14,-43), look=(0,0), feet=(-2,3,0,0), mantle=(26,0)):
    """Hips: right, drop, advance. Chest: pitch, yaw, bank. Blade: elevation, yaw.
    Each arm: lift, elbow bend, spread, plus buckler yaw on the left.
    Feet: right and left forward offsets followed by right and left sole lifts.
    Mantle: back flare and lateral drag.
    """
    x, drop, advance = hips
    lean, turn, bank = chest
    lift, bend, spread = arm
    reach, curl, guard, shield = off
    pitch, yaw = blade
    flare, sway = mantle
    rig = {}

    def rotate(bone, a=0, b=0, c=0):
        rig[bone] = (-a,-b,c)

    rig["root"] = (-x,-drop,-advance)
    rotate("body",*chest)
    rotate("mask",look[0]-lean,look[1]-turn,-bank*.72)
    rotate("rightArm",lift,0,spread)
    rotate("rightFore",bend)
    rotate("wrist",-lift-bend)
    rotate("grip",-lean,0,-spread)
    rotate("spear",pitch,yaw-turn)
    rotate("leftArm",reach,0,guard)
    rotate("leftFore",curl)
    rotate("brace",-reach-curl)
    rotate("shieldGrip",-lean,0,-guard)
    rotate("shield",0,shield-turn)
    for i,side in enumerate(("right","left")):
        # Solve the 7 + 6 pixel chain to a planted heel, then level the boot.
        sign = 1 if i==0 else -1
        dx, down, forward = 2*sign-x, 13-drop-feet[i+2], feet[i]-advance
        roll = degrees(atan2(dx,down))
        vertical = hypot(dx,down)
        distance = hypot(vertical,forward)
        assert 1 < distance < 13.04, (hips,feet,side,distance)
        thigh = degrees(atan2(forward,vertical)+acos(min(1,(distance**2+13)/(14*distance))))
        knee = -degrees(acos(min(1,(distance**2-85)/84)))
        rotate(side+"Leg",thigh,0,roll)
        rotate(side+"Shin",knee)
        rotate(side+"Ankle",-thigh-knee)
        rotate(side+"Boot",0,0,-roll)
        rotate(side+"Sash",max(16+drop*6.7,thigh+4)-lean,-turn*.65,sign*9)
    for i in range(-2,3):
        # Keep the cloth above the ground when kneeling. Offset the lower hem at runtime.
        rotate("cape"+str(i),-max(flare,20+drop*5)-lean,0,i*3.5+sway)
        rotate("tail"+str(i),.45*(25-flare),0,sway*.6)
    return rig


def clip(name, *keys):
    assert keys[0][0]==0
    assert all(a[0]<b[0] for a,b in zip(keys,keys[1:]))
    bones = {}
    for bone in keys[0][1]:
        channel = {str(t/20):[round(n,3) for n in p[bone]] for t,p in keys}
        # Retain both ends of holds so a hammer blow doesn't start drifting during the tell.
        times = list(channel)
        for i in range(1,len(times)-1):
            a,b,c = times[i-1:i+2]
            if keys[i-1][1][bone]==keys[i][1][bone]==keys[i+1][1][bone]:
                del channel[b]
        bones[bone] = {"position" if bone=="root" else "rotation":channel}
    clips[name] = dict(animation_length=keys[-1][0]/20, bones=bones)


ready = pose()
low = pose((0,1.7,.4),(-12,-19,1),(14,-24),(4,46,14),(20,44,-10,-54),mantle=(32,0))
# Begin on one knee, hand on the upright shaft. The eyes find the challenger first.
kneel = pose((0,6,0),(-36,-8,4),(76,-26),(100.4,58,15),(-8,55,-19,-48),(-46,0),(-6,5,0,0),(53,0))
clip("rise",(0,kneel),(4,kneel),
     (8,pose((0,5.9,0),(-34,-8,4),(76,-26),(97,57,15),(-8,55,-19,-48),(-13,0),(-6,5,0,0),(53,0))),
     (13,pose((0,5.3,.7),(-29,-11,1),(74,-22),(88,54,12),(-12,51,-16,-52),(2,0),(-6,5,1,0),(49,0))),
     (19,pose((.4,2.6,.8),(-14,-16,0),(66,-22),(52,51,16),(-6,45,-13,-58),(1,0),(-3,4,2,0),(43,-3))),
     (24,pose((0,.85,0),(2,-18,-2),(56,-31),(12,47,23),(6,36,-16,-55),(3,0),mantle=(36,-4))),
     (30,pose((0,1.2,0),(-6,-15,1),(18,-35),(0,33,13),mantle=(29,2))),(36,ready))

# Two strides over twelve ticks. The planted heel sweeps 11 pixels in three ticks,
# matching 0.23 blocks/tick. Body and buckler travel opposite the stepping leg.
left = pose((-.4,1.9,0),(-14,-22,-3),(17,-32),(-8,44,12),(25,40,-11,-58),
            feet=(-5.5,5.5,0,0),mantle=(42,-4))
right = pose((.4,1.9,0),(-14,8,3),(11,-15),(25,35,15),(-12,37,-16,-31),
             feet=(5.5,-5.5,0,0),mantle=(42,4))
pass_right = pose((-.75,1.1,0),(-17,-9,0),(16,-24),(14,41,14),(1,40,-14,-40),
                  feet=(0,0,3.5,0),mantle=(45,2))
pass_left = pose((.75,1.1,0),(-17,-6,0),(15,-23),(5,43,15),(9,40,-13,-52),
                 feet=(0,0,0,3.5),mantle=(44,-2))
clip("hunt",(0,left),(1.5,pass_right),(3,right),(4.5,pass_left),(6,left),
     (7.5,pass_right),(9,right),(10.5,pass_left),(12,left))
clip("idle",(0,ready),(6,low),(12,ready))

# Draw back behind the shield. Launch through the left foot with the point already level.
coil = pose((1.1,2.8,-1.8),(-21,-38,5),(1,-3),(-46,76,25),(34,48,3,-85),
            (0,0),(-5,4,0,0),(43,5))
launch = pose((.6,2.6,.3),(-25,-25,4),(0,1),(-11,56,19),(18,61,-5,-79),
              feet=(-5,4,0,0),mantle=(50,4))
clip("aim",(0,ready),
     (4,pose((.3,1.7,-.4),(-9,-24,1),(32,-32),(-11,66,24),(21,49,-9,-66),feet=(-4,3,1,0))),
     (10,coil),(15,coil),
     (19,launch))
extended = pose((-.4,2.5,2),(-27,24,-4),(-6,3),(104,7,9),(-38,42,-18,-21),
                (0,0),(-5,6,2,0),(76,-4))
clip("lunge",(0,launch),
     (2,extended),
     (5,pose((0,.6,2),(-23,22,-3),(-7,4),(99,10,10),(-32,38,-23,-26),
             feet=(-6,5,3,1.5),mantle=(80,-2))),
     (8,pose((.3,1.1,1.7),(-25,19,-2),(-8,4),(98,11,11),(-35,43,-22,-24),
             feet=(-6,6,3,1),mantle=(74,2))),
     (11,pose((-.5,2.9,2.1),(-29,22,-3),(-5,3),(103,10,9),(-38,41,-20,-23),
              feet=(-5,6,1,0),mantle=(70,-3))),(12,extended))
clip("brake",(0,extended),
     (3,pose((0,3.8,2.7),(-32,20,-6),(-12,9),(100,12,19),(-21,38,-20,-26),
             feet=(-5,6,0,0),mantle=(60,-5))),
     (7,pose((0,2.3,.5),(-18,-2,0),(8,-19),(32,31,24),feet=(-4,5,1,0),mantle=(39,7))),
     (12,low),(18,ready))

# Torque starts at the hips. The spear trails the torso and crosses the target on tick 16.
cut = pose((-.7,2.6,1.3),(-18,32,-6),(-8,8),(86,18,22),(-32,46,-18,-28),
           (-4,4),(-4,4,0,0),(45,-10))
wind = pose((1,2,-.9),(3,-46,7),(19,-96),(31,62,57),(31,44,-4,-73),
            (0,-5),(-4,4,0,0),(36,9))
clip("cleave",(0,ready),
     (5,pose((.7,1.8,-.6),(-4,-35,4),(36,-65),(13,63,38),(26,49,-6,-71),
             feet=(-4,3,1,0),mantle=(32,6))),
     (10,wind),(12,wind),
     (14,pose((.4,2.4,.3),(-8,-22,2),(11,-68),(65,39,53),(8,49,-12,-53),
              feet=(-4,4,0,0),mantle=(40,7))),(16,cut))
clip("follow",(0,cut),
     (2,pose((-.9,2.7,1.5),(-19,56,-5),(-13,73),(88,22,8),(-36,41,-13,-14),
             (-6,12),(-4,4,0,0),(50,-13))),
     (5,pose((-.8,2.6,1.3),(-17,50,-5),(-8,80),(74,28,15),(-29,42,-12,-17),
             (-3,6),(-4,4,0,0),(43,-14))),
     (10,pose((0,1.8,.2),(-10,6,-2),(23,12),(26,42,28),feet=(-3,3,1,0),mantle=(32,5))),
     (15,low),(18,ready))

# Catch the blow with the rim, recoil, then punch through with the boss of the shield.
block = pose((-.6,2,.6),(-14,-22,3),(38,-46),(-13,43,22),(48,58,17,-92),
             (0,0),(-3,4,0,0),(34,3))
clip("guard",(0,ready),
     (4,pose((-.3,2.4,1),(-17,-26,5),(36,-49),(-17,38,24),(60,50,21,-96))),
     (8,block),(24,block),
     (30,pose((-.5,2.2,.5),(-16,-24,4),(32,-40),(-17,48,20),(44,58,14,-87),
              feet=(-3,4,0,0),mantle=(37,4))),(35,block))
bash = pose((-.5,2.6,2),(-19,-33,4),(12,-38),(-31,63,28),(103,6,8,-91),
            feet=(-4,6,0,0),mantle=(53,6))
clip("counter",(0,block),
     (2,pose((.3,2.4,-.5),(-5,-10,-3),(39,-40),(-9,49,23),(18,88,22,-89))),
     (5,pose((.8,2.7,-1),(-9,1,-4),(35,-45),(-12,54,18),(12,94,11,-85),feet=(-4,5,1,0))),
     (8,pose((0,2.8,.8),(-16,-21,2),(22,-35),(-23,52,22),(60,42,10,-91),
             feet=(-4,6,0,0),mantle=(41,5))),(10,bash))
clip("recoil",(0,bash),(2,bash),(6,block),(11,low),(18,ready))
clip("exposed",(0,block),
     (3,pose((1,2,-1),(12,8,12),(28,-52),(5,21,43),(-27,29,-54,-30),(17,12),mantle=(35,7))),
     (9,pose((1,4.1,.4),(-28,19,13),(-18,-21),(8,37,29),(-19,23,-26,-19),(-33,7),mantle=(51,6))),
     (15,pose((1,3.4,.2),(-25,16,10),(-13,-23),(8,36,24),(-18,27,-19,-22),(-29,4),mantle=(44,1))),
     (24,pose((1,3.2,.2),(-23,15,9),(-15,-25),(6,36,22),(-16,28,-18,-22),(-8,0),mantle=(42,1))),
     (31,low),(36,ready))

# Raise the shaft straight up, arrest it, then drive the butt into the stone.
high = pose((.4,.8,-.3),(7,-13,-3),(86,-17),(143,18,18),(0,40,-34,-50),
            (17,-4),mantle=(34,1))
plant = pose((.4,3,1),(-21,8,-4),(88,-12),(77.5,43,16),(-21,39,-27,-37),
             (-24,0),(-3,4,0,0),(53,-3))
clip("lift",(0,ready),
     (5,pose((.6,2.3,-.3),(-12,-26,3),(42,-42),(42,64,27),(17,53,-15,-70),mantle=(35,5))),
     (11,pose((.5,1.3,-.5),(3,-20,-2),(71,-24),(103,39,27),(1,42,-25,-54),(11,-3))),
     (16,high),(20,high),
     (23,pose((.5,1.6,.3),(-7,-1,-3),(87,-15),(117,23,20),(-11,43,-31,-44),
              (-7,0),(-3,4,0,0),(42,-2))),(25,plant))
clip("wave",(0,plant),(2,plant),
     (5,pose((.4,2.7,.8),(-18,8,-3),(82,-13),(70,44,15),(-17,38,-24,-39),
             (-18,0),(-3,4,0,0),(48,-4))),
     (10,pose((.5,2.5,.8),(-16,7,-3),(79,-13),(65,45,15),(-15,39,-23,-41),
              (-2,0),(-3,4,0,0),(38,-2))),
     (15,pose((0,1.6,0),(-8,-9,0),(63,-24),(31,59,15),mantle=(34,2))),(20,low))
clip("fury",(0,low),
     (6,pose((0,3.6,.3),(-26,-14,3),(8,-8),(21,68,12),(37,63,15,-86),(-32,0),mantle=(46,0))),
     (10,pose((0,2.2,-.4),(-9,-8,0),(34,-26),(61,57,32),(43,37,-13,-73),(-4,0),mantle=(42,1))),
     (15,pose((0,.8,0),(11,3,-2),(72,-42),(130,19,37),(36,25,-58,-44),(26,0),mantle=(55,2))),
     (20,pose((0,.9,0),(9,2,-1),(68,-38),(125,20,35),(30,29,-54,-48),(21,0),mantle=(43,0))),
     (25,pose((0,1.3,0),(3,-8,0),(51,-40),(68,41,38),(14,35,-31,-51),(6,0),mantle=(33,-3))),
     (32,ready))

# Wrist cannon. A fast kick, a fresh sight line, then the second shot on tick 34.
sight = pose((-.3,1.6,.2),(-10,-29,2),(29,-45),(-21,43,18),(91,10,-5,-17),
             (0,0),mantle=(33,3))
kick = pose((.5,1.9,-.6),(-2,-18,6),(36,-46),(-14,42,21),(75,44,-14,-22),
            (4,0),mantle=(33,-2))
clip("volley",(0,ready),
     (5,pose((0,1.8,0),(-13,-21,1),(34,-41),(-11,47,16),(45,47,-14,-32))),
     (10,sight),(17,sight),(18,kick),(22,sight),(34,sight))
clip("vent",(0,sight),(1,kick),
     (6,pose((0,1.6,0),(-9,-25,4),(26,-41),(-12,50,18),(54,33,-12,-30))),
     (12,low),(18,ready))
clip("recover",(0,low),(8,ready),(18,ready))
clip("fall",(0,low),
     (3,pose((0,1.8,-1),(13,-7,6),(39,-46),(16,39,28),(-3,29,-39,-38),(19,3))),
     (9,pose((0,4,.3),(-16,-14,4),(7,-43),(8,31,19),(5,30,-25,-41),(-19,2),
             (-5,5,1,0),(43,-3))),
     (13,pose((0,6.5,.4),(-33,-18,6),(-8,-39),(19,42,17),(9,35,-17,-53),
              (-43,0),(-6,5,0,0),(59,-2))),
     (20,pose((0,6.8,.4),(-37,-19,6),(-9,-42),(21,42,17),(8,34,-16,-54),
              (-48,0),(-6,5,0,0),(57,0))))


if __name__ == "__main__":
    data = {"format_version":"1.8.0", "animations":clips}
    text = json.dumps(data,separators=(",",":")).replace('},"','},\n"')
    OUT.write_text(text+"\n")
    print(f"{len(clips)} clips, {len(ready)} animated joints")
