package com.pinnacle.pop.life;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.planet.PlanetRegistry;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.HashSet;
import java.util.ArrayDeque;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class PalaceTests {
    @GameTest(template="arena",batch="tatooine_court",timeoutTicks=500)
    public static void palace(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),TatooineTowns.WORLD);
        if (level==null) { h.succeed(); return; }
        var origin=new BlockPos(TatooineTowns.EISLEY,TatooineTowns.courtFloor(level),TatooineTowns.COURT_Z);
        var chunks=ChunkPos.rangeClosed(new ChunkPos(origin.offset(-25,0,-15)),
                new ChunkPos(origin.offset(26,0,29))).toList();
        for (var chunk : chunks) level.setChunkForced(chunk.x,chunk.z,true);
        h.startSequence().thenWaitUntil(()->{
            for (var chunk : chunks) h.assertTrue(level.isPositionEntityTicking(chunk.getWorldPosition()),"Court loading");
        }).thenExecute(()->{
            try {
                h.assertTrue(level.getBlockState(origin.offset(0,0,3)).is(PlanetRegistry.GRILLE.get()),"Grated pit");
                h.assertTrue(level.getBlockState(origin.offset(0,-3,3)).isAir(),"Excavated pit");
                h.assertTrue(level.getBlockState(origin.offset(0,32,-6)).is(Blocks.LIGHT_BLUE_STAINED_GLASS),"Leaded skylight");
                for (int z : new int[]{3,-6}) for (int y=10;y<=36;y++) {
                    var pos=origin.offset(0,y,z);
                    h.assertTrue(y==32 || level.getBlockState(pos).isAir(),"Blocked light shaft at "+pos);
                }
                var reached=walk(level,origin);
                h.assertTrue(reached.contains(origin.offset(0,-3,3)),"Below the floor");
                h.assertTrue(reached.contains(origin.offset(0,2,-6)),"Throne");
                PalaceLife.populate(level,origin);
                PalaceLife.populate(level,origin);
                for (var post : PalaceLife.POSTS) {
                    var pos=origin.offset(post.x(),post.y(),post.z());
                    h.assertTrue(reached.contains(pos),"No route to "+post.name());
                    var mob=level.getEntity(post.id());
                    h.assertTrue(mob instanceof Inhabitant guest && guest.post==post && !guest.shouldBeSaved()
                            && mob.blockPosition().equals(pos),"Missing "+post.name()+" at "+pos);
                }
                var company=level.getEntitiesOfClass(Inhabitant.class,new net.minecraft.world.phys.AABB(origin).inflate(32),
                        mob->mob.post!=null);
                h.assertTrue(company.size()==PalaceLife.POSTS.length,"Duplicate residents");
            } finally {
                for (var post : PalaceLife.POSTS) {
                    var mob=level.getEntity(post.id());
                    if (mob!=null) mob.discard();
                }
                for (var chunk : chunks) level.setChunkForced(chunk.x,chunk.z,false);
            }
        }).thenSucceed();
    }

    private static HashSet<BlockPos> walk(ServerLevel level,BlockPos origin) {
        var reached=new HashSet<BlockPos>();
        var queue=new ArrayDeque<BlockPos>();
        queue.add(origin.south(27).above());
        while (!queue.isEmpty()) {
            var at=queue.remove();
            if (reached.contains(at) || Math.abs(at.getX()-origin.getX())>25 || at.getZ()<origin.getZ()-14
                    || at.getZ()>origin.getZ()+28 || at.getY()<origin.getY()-3 || at.getY()>origin.getY()+20) continue;
            boolean ladder=level.getBlockState(at).is(Blocks.LADDER);
            if (!ladder && (!level.isEmptyBlock(at) || level.isEmptyBlock(at.below()))) continue;
            if (!level.isEmptyBlock(at.above()) && !level.getBlockState(at.above()).is(Blocks.LADDER)) continue;
            reached.add(at);
            if (ladder) queue.add(at.above());
            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var p=at.relative(dir);
                queue.add(p);
                if (level.isEmptyBlock(at.above(2))) queue.add(p.above());
                if (level.isEmptyBlock(p.above())) queue.add(p.below());
            }
        }
        return reached;
    }
}
