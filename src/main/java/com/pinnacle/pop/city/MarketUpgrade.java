package com.pinnacle.pop.city;

import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Upgrade only untouched arcade sections, once per chunk, without loading neighbors. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class MarketUpgrade extends SavedData {
    private int visited;

    private static MarketUpgrade load(CompoundTag tag) {
        var data=new MarketUpgrade();
        data.visited=tag.getInt("Visited");
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putInt("Visited",visited);
        return tag;
    }

    @SubscribeEvent public static void onLoad(ChunkEvent.Load e) {
        if(!(e.getLevel() instanceof ServerLevel level) || !level.dimension().location().equals(Coruscant.CITY)
                || !(e.getChunk() instanceof LevelChunk chunk)) return;
        ChunkPos pos=chunk.getPos();
        if(pos.x<5 || pos.x>6 || !(pos.z==2 || pos.z==3 || pos.z==-3 || pos.z==-4)) return;
        boolean fresh=e.isNewChunk();
        level.getServer().execute(()->Scheduler.later(2,()->{
            if(level.getChunkSource().getChunkNow(pos.x,pos.z)!=chunk) return;
            var data=level.getDataStorage().computeIfAbsent(MarketUpgrade::load,MarketUpgrade::new,"pinnacle_market");
            int bit=1<<((pos.x-5)*8+pos.z+4);
            if((data.visited & bit)!=0) return;
            if(!fresh) retrofit(level,chunk);
            data.visited|=bit;
            data.setDirty();
        }));
    }

    private static void retrofit(ServerLevel level,LevelChunk chunk) {
        ChunkPos pos=chunk.getPos();
        var column=new CityColumn();
        var cursor=new BlockPos.MutableBlockPos();
        // Validate the whole section first. A mined floor or a player build vetoes the upgrade.
        for(int pass=0;pass<2;pass++) {
            for(int x=Math.max(83,pos.getMinBlockX());x<=Math.min(109,pos.getMaxBlockX());x++)
                for(int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++) {
                    if(Math.abs(z)<35 || Math.abs(z)>56) continue;
                    var states=column.build(x,z,pass==1);
                    for(int y=92;y>=84;y--) {
                        var state=states[y-CityColumn.MIN];
                        if(chunk.getBlockState(cursor.set(x,y,z))==state) continue;
                        if(pass==0) return;
                        level.setBlock(cursor,state,2);
                    }
                }
        }
    }
}
