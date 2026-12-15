package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.city.Coruscant;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="pinnacleofpower", value=Dist.CLIENT)
public final class CityAtmosphere {
    private static boolean active(Camera camera) {
        var level=Minecraft.getInstance().level;
        return level!=null && level.dimension().location().equals(Coruscant.CITY)
                && camera.getFluidInCamera()==FogType.NONE
                && !(camera.getEntity() instanceof LivingEntity living &&
                (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS)));
    }

    private static float depth(Camera camera) {
        return Mth.clamp((160f-(float)camera.getPosition().y)/180f,0,1);
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog e) {
        if(e.getMode()!=FogRenderer.FogMode.FOG_TERRAIN || !active(e.getCamera())) return;
        float d=depth(e.getCamera());
        float far=e.getFarPlaneDistance()*(1-.32f*d);
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(),far*(.61f-.44f*d)));
        e.setFarPlaneDistance(far);
        e.setCanceled(true);
    }

    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor e) {
        if(!active(e.getCamera())) return;
        float d=depth(e.getCamera());
        float light=.19f+.81f*Minecraft.getInstance().level.getSkyDarken((float)e.getPartialTick());
        e.setRed(Mth.lerp(.4f,e.getRed(),light*(.97f-.55f*d)));
        e.setGreen(Mth.lerp(.4f,e.getGreen(),light*(.75f-.22f*d)));
        e.setBlue(Mth.lerp(.4f,e.getBlue(),light*.69f+.08f));
    }

    // Shader packs may replace terrain fog. Keep drifting mist in the entity pass too.
    @SubscribeEvent public static void mist(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !active(e.getCamera())) return;
        var mc=Minecraft.getInstance();
        Vec3 cam=e.getCamera().getPosition();
        if(cam.y>236) return;
        float time=(mc.level.getGameTime()%24000+e.getPartialTick())*Mth.TWO_PI/24000;
        int tint=mc.level.getSkyDarken(e.getPartialTick())>.5f?0xA4B8C9:0x524F86;
        var batch=new GlowBatch(mc.renderBuffers().bufferSource(),e.getPoseStack().last().pose(),cam);
        batch.begin(true);
        int x0=Mth.floor(cam.x/48),z0=Mth.floor(cam.z/48);
        for(int i=x0-3;i<=x0+3;i++) for(int j=z0-3;j<=z0+3;j++) {
            float phase=time*31+(i*43+j*79)%61;
            for(int h=-26;h<=112;h+=46) {
                var p=new Vec3(48*i+24+8*Mth.sin(phase+h),h+6*Mth.cos(phase+h),48*j+24);
                float dist=(float)p.distanceTo(cam);
                if(dist<20 || dist>120) continue;
                float fade=Math.min(1,Math.min((dist-20)/28,(120-dist)/32));
                batch.halo(p,44,15,tint,fade*(h>70?.16f:.3f));
            }
        }
        if(Math.abs(cam.x-96)<70 && Math.abs(cam.y-88)<50) {
            for(int b=35;b<=56;b+=7) for(int z=-b;z<=b;z+=2*b) for(int a=-6;a<=6;a+=4) {
                var lamp=new Vec3(96.5+a,Math.abs(a)==6?91.42:90.42,z+.5);
                if(lamp.distanceToSqr(cam)<48*48 && mc.level.getBlockState(
                        net.minecraft.core.BlockPos.containing(lamp)).is(net.minecraft.world.level.block.Blocks.LANTERN))
                    batch.halo(lamp,1.55f,0xFF9B36,.44f+.04f*Mth.sin(time*260+a+z));
            }
        }
        batch.end();
    }
}
