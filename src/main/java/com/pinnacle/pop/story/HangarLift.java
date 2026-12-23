package com.pinnacle.pop.story;

import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.planet.ColumnPlan;
import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The Eclipse has a sealed armoured roof. Park on the flight deck, enter at the aft hatch. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class HangarLift {
    static final BlockPos APPROACH=new BlockPos(0,113,12);
    static boolean onRoof(ServerPlayer p) {
        return p.getY()>110 && p.level().dimension().location().equals(StorySite.ECLIPSE);
    }

    static void column(BlockState[] cells,int x,int z) {
        int a=Math.abs(x), b=Math.abs(z-26);
        if (a>2 || b>2) return;
        boolean axis=a*b==0;
        for (int h=0;h<=16;h++) {
            int i=160+h;
            if (h==0 || h==16) {
                if (a+b==0) cells[i]=Coruscant.LIFT.get().defaultBlockState();
                else if (a<=1 && b<=1) cells[i]=(axis ? Blocks.SEA_LANTERN : Blocks.RED_TERRACOTTA).defaultBlockState();
                else if (a==b) cells[i]=Blocks.POLISHED_BLACKSTONE.defaultBlockState();
            } else if (a+b==0) cells[i]=Blocks.AIR.defaultBlockState();
            else if (a<=1 && b<=1 && (!axis || h>=4)) {
                boolean band=h%5==4;
                cells[i]=(axis ? band ? Blocks.SEA_LANTERN : Blocks.RED_STAINED_GLASS
                        : band ? Blocks.RED_TERRACOTTA : Blocks.POLISHED_BLACKSTONE).defaultBlockState();
            }
        }
    }

    @SubscribeEvent public static void onLoad(ChunkEvent.Load e) {
        if (e.isNewChunk() || !(e.getLevel() instanceof ServerLevel level)
                || !level.dimension().location().equals(StorySite.ECLIPSE)
                || !(e.getChunk() instanceof LevelChunk chunk)) return;
        var pos=chunk.getPos();
        if ((pos.x!=0 && pos.x!=-1) || pos.z!=1) return;
        level.getServer().execute(()->Scheduler.later(2,()->{
            if (level.getChunkSource().getChunkNow(pos.x,pos.z)!=chunk) return;
            var original=new ColumnPlan("eclipse",56);
            for (int x=pos.x==0?0:-2;x<=(pos.x==0?2:-1);x++) for (int z=24;z<=28;z++) {
                var old=new BlockState[384];
                java.util.Arrays.fill(old,Blocks.AIR.defaultBlockState());
                original.apply(old,x,z,160);
                var updated=old.clone();
                column(updated,x,z);
                for (int y=96;y<=112;y++) {
                    var at=new BlockPos(x,y,z);
                    int i=y+64;
                    if (old[i]!=updated[i] && chunk.getBlockState(at)==old[i] && !old[i].hasBlockEntity())
                        level.setBlock(at,updated[i],2|16);
                }
            }
        }));
    }
    private HangarLift() {}
}
