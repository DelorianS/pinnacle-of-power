package com.pinnacle.pop.trials;

import com.pinnacle.pop.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The eastern pass cuts through the ridge to the south door of the sanctuary. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class EastWalk {
    private static boolean contains(int x,int z) {
        return x>=0 && x<=162 && Math.abs(z-48)<=2 || Math.abs(x-160)<=2 && z>=29 && z<=48;
    }

    static void carve(BlockState[] cells,int x,int z) {
        if (!contains(x,z)) return;
        boolean turn=z<46;
        boolean edge=Math.abs(turn ? x-160 : z-48)==2;
        int floor=95+64;
        for (int i=1;i<=5;i++) cells[floor+i]=Blocks.AIR.defaultBlockState();
        cells[floor-1]=Blocks.PACKED_ICE.defaultBlockState();
        cells[floor]=(edge ? Blocks.BLUE_ICE : Blocks.SNOW_BLOCK).defaultBlockState();
        if (edge && (turn ? z%8==0 : x>=8 && x<158 && x%8==0)) {
            cells[floor+1]=Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            cells[floor+2]=Blocks.SEA_LANTERN.defaultBlockState();
            cells[floor+3]=Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
        }
    }

    @SubscribeEvent public static void onLoad(ChunkEvent.Load e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !l.dimension().location().equals(TrialGenerator.ILUM)
                || e.isNewChunk() || !(e.getChunk() instanceof LevelChunk chunk)) return;
        var pos=chunk.getPos();
        if (pos.x<0 || pos.x>10 || pos.z<(pos.x>=9?1:2) || pos.z>3) return;
        l.getServer().execute(()->Scheduler.later(2,()->{
            if (l.getChunkSource().getChunkNow(pos.x,pos.z)!=chunk) return;
            var old=new BlockState[384];
            for (int x=pos.getMinBlockX();x<=pos.getMaxBlockX();x++)
                for (int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++) {
                    if (!contains(x,z)) continue;
                    TrialGenerator.glacier(old,x,z);
                    var path=old.clone();
                    carve(path,x,z);
                    for (int y=94;y<=100;y++) {
                        var at=new BlockPos(x,y,z);
                        int i=y+64;
                        if (old[i]!=path[i] && chunk.getBlockState(at)==old[i] && !old[i].hasBlockEntity())
                            l.setBlock(at,path[i],2|16);
                    }
                }
        }));
    }
    // Play the student's crossing back as a four-note call and response.
    static void listen(ServerPlayer p) {
        if (Math.abs(p.getZ()-48.5)>2.5 || Math.abs(p.getY()-96)>2) return;
        var d=JediTrials.data(p);
        int i=d.getInt("lanterns");
        if (i>=4) return;
        double x=24.5+i*40, z=i%2==0 ? 47.5 : 49.5;
        if (Math.abs(p.getX()-x)>22) return;
        p.serverLevel().sendParticles(p,net.minecraft.core.particles.ParticleTypes.END_ROD,true,
                x,97+.36*Math.sin(p.tickCount*.16),z,5,.14,.32,.14,.02);
        if (p.tickCount%12==0) JediTrials.tip(p,"§bSera’s song  •  Pass through the light   "+i+"/4");
        if (Math.hypot(p.getX()-x,p.getZ()-z)>1.5) return;
        d.putInt("lanterns",i+1);
        p.playNotifySound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(),
                net.minecraft.sounds.SoundSource.PLAYERS,1,new float[]{.75f,1,1.125f,1.5f}[i]);
        if (i==3) {
            com.pinnacle.pop.space.Credits.add(p,50);
            JediTrials.tip(p,Gathering.helped(p) ? "Daren  •  Hear that low note? That’s me.   §6+50 credits"
                    : "Sera  •  I saved a part for Daren. Maybe next time.   §6+50 credits");
        }
    }
    private EastWalk() {}
}
