package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.planet.PlanetRegistry;
import com.pinnacle.pop.planet.TatooineTowns;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Reuse the shader-aware glow pass. Anchor effects to the actual fixtures in loaded chunks. */
@Mod.EventBusSubscriber(modid="pinnacleofpower", value=Dist.CLIENT)
public final class CourtLight {
    private static BlockPos floor;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase!=TickEvent.Phase.END) return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if (level==null || mc.player==null || !level.dimension().location().equals(TatooineTowns.WORLD)
                || Math.abs(mc.player.getX()-TatooineTowns.EISLEY)>36 || Math.abs(mc.player.getZ()-TatooineTowns.COURT_Z)>36) {
            floor=null;
            return;
        }
        if (mc.isPaused()) return;
        if (mc.player.tickCount%12==0) floor=findFloor(level,mc.player.getBlockY());
        if (floor==null || mc.player.tickCount%6!=0) return;
        smoke(level,floor.offset(4,2,-7),false);
        smoke(level,floor.offset(-21,1,-11),true);
    }

    private static BlockPos findFloor(ClientLevel level,int y) {
        var pos=new BlockPos.MutableBlockPos(TatooineTowns.EISLEY,y,TatooineTowns.COURT_Z-5);
        if (!level.hasChunkAt(pos)) return null;
        for (int i=y+6;i>=y-13;i--) {
            pos.setY(i);
            if (level.getBlockState(pos).is(PlanetRegistry.MEDALLION.get())
                    && level.getBlockState(pos.north()).is(Blocks.MUD_BRICKS)) return pos.offset(0,-1,5);
        }
        return null;
    }

    private static void smoke(ClientLevel level,BlockPos pos,boolean boiler) {
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(boiler ? Blocks.BLAST_FURNACE : Blocks.CAULDRON)) return;
        level.addParticle(boiler ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.SMOKE,
                pos.getX()+.27+level.random.nextDouble()*.46,pos.getY()+1.04,pos.getZ()+(boiler ? 1.25 : .47),0,.038,0);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (floor==null || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if (level==null || !level.dimension().location().equals(TatooineTowns.WORLD)) return;
        Vec3 camera=event.getCamera().getPosition();
        if (camera.y>floor.getY()+11 || camera.y<floor.getY()) return;
        var batch=new GlowBatch(mc.renderBuffers().bufferSource(),event.getPoseStack().last().pose(),camera);
        batch.begin(true);
        float t=(level.getGameTime()%24000+event.getPartialTick())*.024f;
        shaft(level,batch,floor.north(6),t,camera);
        shaft(level,batch,floor.south(3),t+7,camera);
        batch.end();
    }

    private static void shaft(ClientLevel level,GlowBatch batch,BlockPos base,float t,Vec3 camera) {
        if (!level.getBlockState(base.offset(1,10,1)).is(PlanetRegistry.WATCH_LIGHT.get())) return;
        var beam=Vec3.atBottomCenterOf(base);
        float visibility=Mth.clamp((float)(1-beam.distanceTo(camera)/32),0,1);
        if (visibility==0) return;
        float color=visibility*(.42f+.58f*level.getSkyDarken(1));
        // Overlapping tapered shafts, then sparse bright dust in their volume.
        for (int i=-2;i<=2;i++) {
            double drift=i*.47+.055*Mth.sin(t+i);
            batch.streak(beam.x+drift,beam.y+5.7,beam.z+i*.23,-drift*.24,4.9,-i*.05,
                    .89f,0x91B2FF,.105f*color);
        }
        batch.halo(beam.add(0,7.8,0),2.9f,1.5f,0x9CC5FF,.23f*color);
        for (int i=0;i<28;i++) {
            float x=1.4f*Mth.sin(i*33+t*.32f);
            float z=1.3f*Mth.cos(i*13+t*.18f);
            float f=Mth.frac(i*.618f-t*.048f);
            batch.halo(beam.add(x,1.3+f*6.6,z),.038f,0xDCE7FF,.62f*color*Mth.sin(f*Mth.PI));
        }
    }
}
