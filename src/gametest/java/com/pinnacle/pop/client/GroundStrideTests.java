package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Exercise the client planner on a flat plane with no renderer or world queries. */
@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class GroundStrideTests {
    @GameTest(template="arena",batch="footwork")
    public static void noSkating(GameTestHelper h) {
        for (float speed : new float[]{.045f,.095f,.17f,.26f}) {
            for (float units : new float[]{16,32,42}) {
                var g=new GroundStride();
                float stride=units==16?16:36;
                int contacts=0, lifts=0;
                double previous=0;
                boolean down=false;
                for (int frame=0;frame<360;frame++) {
                    double time=frame*.25, z=time*speed;
                    g.advance(time,4,1,z,0,units,stride,true);
                    var foot=g.foot(null,0,0,3,0,2);
                    double worldZ=z-foot.back/units;
                    if (frame>40 && foot.lift==0 && down) {
                        h.assertTrue(Math.abs(worldZ-previous)<.0001,"Support foot moved at speed "+speed+" density "+units);
                        contacts++;
                    }
                    if (foot.lift>1) lifts++;
                    down=foot.lift==0;
                    previous=worldZ;
                }
                h.assertTrue(contacts>40 && lifts>10,"Missing contact or swing");
            }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="footwork")
    public static void stopTurnAndReset(GameTestHelper h) {
        var g=new GroundStride();
        boolean turned=false;
        for (int i=0;i<20;i++) {
            g.advance(i,0,1,0,.2f*i,32,26,true);
            for (int side=0;side<2;side++)
                turned |= g.foot(null,side,side*.5f,side==0?-4:4,0,3).lift>.25f;
        }
        h.assertTrue(turned,"Both feet dragged through a turn");
        for (int i=20;i<40;i++) {
            g.advance(i,0,1,0,3.8f,32,26,true);
            g.foot(null,0,0,-4,0,3);
        }
        h.assertTrue(g.motion<.002f,"Kept walking after stopping");
        for (int i=40;i<55;i++) {
            g.advance(i,0,1,.22*(i-40),0,32,26,true);
            g.foot(null,0,0,-4,0,3);
        }
        g.advance(55,0,1.4,3.2,0,32,26,false);
        h.assertTrue(g.foot(null,0,0,-4,0,3).back==0,"Stale footprint in air");
        g.advance(56,100,1,200,0,32,26,true);
        h.assertTrue(g.motion==0 && g.foot(null,0,0,-4,0,3).lift==0,"Stride survived teleport");
        h.succeed();
    }
}
