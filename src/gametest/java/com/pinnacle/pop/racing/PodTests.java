package com.pinnacle.pop.racing;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public final class PodTests {
    @GameTest(template="arena",batch="planet")
    public static void circuitContinuity(GameTestHelper h) {
        for (int lane=-5;lane<=5;lane++) {
            var at=Circuit.point(-1,lane).world(0);
            for (double d=0;d<3*Circuit.LAP;d+=.5) {
                var next=Circuit.point(d,lane).world(0);
                h.assertTrue(next.distanceTo(at)<1.1,"Track break at "+d);
                at=next;
            }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="planet")
    public static void podHandling(GameTestHelper h) {
        var turbo=new Circuit.Drive(3,0,0,0);
        var slow=new Circuit.Drive(-3,0,0,0);
        var tuned=new Circuit.Drive(3,3,3,3);
        for (int i=0;i<35;i++) {
            turbo.step(1,0,1.24);
            slow.step(1,0,1.24);
            tuned.step(1,0,1.24);
        }
        h.assertTrue(turbo.boost>0 && slow.drag>0 && turbo.distance>slow.distance,"Pad directions");
        h.assertTrue(tuned.boost>turbo.boost && tuned.distance>turbo.distance,"Engine and capacitor");
        turbo.step(1,-1,1.24);
        tuned.step(1,-1,1.24);
        h.assertTrue(tuned.lane<turbo.lane,"Steering rack");
        for (int i=0;i<30;i++) tuned.step(-1,1,1.24);
        h.assertTrue(tuned.speed==0 && tuned.lane<=5.2,"Brakes and edge limits");
        h.succeed();
    }
}
