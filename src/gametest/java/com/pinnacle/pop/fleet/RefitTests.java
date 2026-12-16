package com.pinnacle.pop.fleet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.ArrayDeque;
import java.util.HashSet;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class RefitTests {
    @GameTest(template="arena",batch="refit",timeoutTicks=300)
    public static void continuousDeck(GameTestHelper h) {
        var world=Galaxy.level(h.getLevel().getServer(),FleetCommand.DECK);
        var origin=new BlockPos(-1024,96,0);
        world.setBlock(origin.offset(1,15,5),Blocks.DARK_OAK_WALL_SIGN.defaultBlockState(),2);
        world.setBlock(origin.offset(8,9,48), Blocks.RED_CONCRETE.defaultBlockState(), 2);
        FlightDeck.build(world,origin);
        h.assertTrue(world.isEmptyBlock(origin.offset(8,9,48)), "Previous pylon cleared from sightline");
        // Allow the largest shuttle to transfer into the centre lane below the crossing.
        var pad = net.minecraft.world.phys.Vec3.atBottomCenterOf(origin.offset(0,1,51));
        var bounds = net.minecraft.world.entity.EntityDimensions.fixed(13.2f,5.4f).makeBoundingBox(pad);
        for (var collision : world.getBlockCollisions(null, bounds)) {
            h.fail("Falcon docking obstruction at " + collision.bounds().move(-origin.getX(), -origin.getY(), -origin.getZ()));
        }
        h.assertTrue(world.getBlockEntity(origin.offset(1,15,5))==null,"Old helm placard removed");
        h.assertTrue(world.getBlockState(origin.offset(6,15,0)).is(FlightDeck.panel("carbon_slope")),"Angled console");
        h.assertTrue(world.getBlockState(origin.offset(7,22,25)).is(FlightDeck.panel("titanium_slope")),"Skylight trim");
        var seen=new HashSet<BlockPos>();
        var queue=new ArrayDeque<BlockPos>();
        queue.add(FlightDeck.ENTRY);
        while(!queue.isEmpty()){
            var pos=queue.removeFirst();
            if(!seen.add(pos)) continue;
            for(var side:net.minecraft.core.Direction.Plane.HORIZONTAL) {
                for(int step=-1;step<=1;step++) {
                    var next=pos.relative(side).above(step);
                    if(seen.contains(next) || next.getY()<1 || next.getY()>14) continue;
                    var at=origin.offset(next);
                    if(world.isEmptyBlock(at) && world.isEmptyBlock(at.above()) && !world.isEmptyBlock(at.below()))
                        queue.add(next);
                }
            }
        }
        for (var bay : FlightDeck.BAYS)
            h.assertTrue(seen.contains(bay), "Blocked fighter bay " + bay);
        for (var post : FlightDeck.CREW)
            h.assertTrue(seen.contains(post), "Blocked crew station " + post);
        for (int z=28; z<=72; z++)
            h.assertTrue(seen.contains(new BlockPos(0,9,z)), "Gallery obstructed at " + z);
        for(var station:ShipInterior.STOPS)
            h.assertTrue(seen.contains(station.offset(-2,0,0)),"Unreachable tram landing "+station);
        for(var post:ShipInterior.POSTS)
            h.assertTrue(seen.contains(post),"Unreachable duty station "+post);
        h.assertTrue(seen.contains(new BlockPos(0,14,-99)) && seen.contains(new BlockPos(0,1,398)),
                "Route from bridge to both ends of ship");
        h.succeed();
    }
}
