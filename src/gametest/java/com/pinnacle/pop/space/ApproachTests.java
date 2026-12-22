package com.pinnacle.pop.space;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.fleet.Starport;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ApproachTests {
    @GameTest(template="arena",batch="inbound")
    public static void coordinates(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var kessel=Galaxy.level(server,Kessel.WORLD);
        var bespin=Galaxy.level(server,Bespin.WORLD);
        var orbit=Galaxy.level(server,TrialGenerator.ORBITS.get(TrialGenerator.ILUM));
        h.assertTrue(Kessel.PORT.equals(ArrivalChunks.fixed(kessel,Galaxy.HOME))
                && ArrivalChunks.fixed(kessel,Kessel.ORBIT)==null,"Preserve free descent over Kessel");
        h.assertTrue(Bespin.PORT.equals(ArrivalChunks.fixed(bespin,Bespin.ORBIT)),"Cloud City safe approach");
        h.assertTrue(new BlockPos(0,96,64).equals(ArrivalChunks.fixed(orbit,Galaxy.HOME))
                && ArrivalChunks.fixed(orbit,TrialGenerator.ILUM)==null,"Expedition jump vs local ascent");
        h.succeed();
    }

    @GameTest(template="arena",batch="inbound",timeoutTicks=450)
    public static void temporaryTickets(GameTestHelper h) {
        var orbit=Galaxy.level(h.getLevel().getServer(),Coruscant.ORBIT);
        var at=new BlockPos(-2113,108,379);
        var center=new ChunkPos(at);
        var area=ChunkPos.rangeClosed(center,1).toList();
        var source=orbit.getChunkSource();
        ArrivalChunks.approach(orbit,Coruscant.CITY,at);
        h.startSequence().thenWaitUntil(()->{
            for (var p:area) h.assertTrue(source.getChunkNow(p.x,p.z)!=null,"Waiting for full terrain "+p);
            h.assertTrue(!orbit.isPositionEntityTicking(at),"A temporary arrival must not simulate the area");
        }).thenWaitUntil(()->{
            for (var p:area) h.assertTrue(source.getChunkNow(p.x,p.z)==null,"Ticket did not expire "+p);
        }).thenSucceed();
    }

    @GameTest(template="arena",batch="inbound",timeoutTicks=300)
    public static void warmAllBays(GameTestHelper h) {
        var city=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var port=Starport.get(city);
        ArrivalChunks.approach(city,Coruscant.ORBIT,BlockPos.ZERO);
        h.succeedWhen(()->{
            for(int i=0;i<8;i++) for (int x:new int[]{-12,0,12}) for(int z:new int[]{-12,0,12}) {
                var p=new ChunkPos(port.pad(i).offset(x,0,z));
                h.assertTrue(city.getChunkSource().getChunkNow(p.x,p.z)!=null,"Cold bay "+i+" at "+p);
            }
        });
    }
}
