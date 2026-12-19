package com.pinnacle.pop.smuggling;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.fleet.CloneCrew;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class PortTests {
    @GameTest(template="arena",batch="architecture")
    public static void staffedDesks(GameTestHelper h) {
        h.assertTrue(Ports.customs(Level.OVERWORLD.location())==null && Ports.broker(Naboo.ORBIT)==null,
                "Only the two planetary ports have desks");
        check(h,Coruscant.CITY,true,Direction.SOUTH);
        check(h,Coruscant.CITY,false,Direction.NORTH);
        check(h,Naboo.WORLD,true,Direction.WEST);
        check(h,Naboo.WORLD,false,Direction.EAST);
        h.succeed();
    }

    private static void check(GameTestHelper h, ResourceLocation dimension, boolean inspector, Direction front) {
        var level=Galaxy.level(h.getLevel().getServer(),dimension);
        var address=inspector ? Ports.customs(dimension) : Ports.broker(dimension);
        var terminal=inspector ? SmugglingRegistry.CUSTOMS.get() : SmugglingRegistry.BROKER.get();
        h.assertTrue(column(level,address).getBlock(address.getY()).is(terminal),"Missing terminal at "+address);
        var local=Ports.attendant(level,inspector);
        var home=address.relative(front.getOpposite());
        h.assertTrue(local!=null && local.blockPosition().equals(home) && (local instanceof CloneCrew)==inspector,
                "Wrong employee or position behind "+address);
        h.assertTrue(local.isNoAi() && local.isPersistenceRequired(),"Staff must stay at the desk without pathfinding");
        h.assertTrue(!local.getBoundingBox().intersects(new AABB(address.relative(front)).expandTowards(0,1,0)),
                "Employee blocks customer at "+address);
        clear(h,level,home);
        clear(h,level,address.relative(front));
    }

    private static void clear(GameTestHelper h,ServerLevel level,BlockPos feet) {
        var blocks=column(level,feet);
        int y=feet.getY();
        h.assertTrue(!blocks.getBlock(y-1).isAir() && blocks.getBlock(y).isAir() && blocks.getBlock(y+1).isAir(),
                "Missing floor or obstruction at "+feet);
    }

    private static NoiseColumn column(ServerLevel level,BlockPos pos) {
        var source=level.getChunkSource();
        return source.getGenerator().getBaseColumn(pos.getX(),pos.getZ(),level,source.randomState());
    }
}
