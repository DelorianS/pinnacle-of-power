package com.pinnacle.pop.client.fx;

import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.construction.NanoDroids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Client-only projections. No collectible drone or equipment drops. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class NanoFlight {
    private static final Map<Integer,Flight> flights=new HashMap<>();
    private record Flight(ClientLevel world,Vec3 from,Vec3 target,long start,int travel) {
        Vec3 position(float age) {
            double t=Mth.clamp(age/travel,0,1);
            return from.lerp(target,t*t*(3-2*t)).add(0,.9+.28*Math.sin(t*Math.PI),0);
        }
    }

    static void target(ClientLevel level,int id,Vec3 destination) {
        var owner=level.getEntity(id);
        var old=flights.get(id);
        long now=level.getGameTime();
        boolean follow=old!=null && old.world==level && now-old.start<14;
        Vec3 start=follow ? old.position(now-old.start).add(0,-.9,0)
                : owner==null ? destination.add(0,2,0) : owner.position().add(.6,.5,0);
        flights.put(id,new Flight(level,start,destination,now,follow?3:7));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { flights.clear(); }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || flights.isEmpty()) return;
        var mc=Minecraft.getInstance();
        var eye=event.getCamera().getPosition();
        var pose=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        var iter=flights.entrySet().iterator();
        while (iter.hasNext()) {
            var entry=iter.next();
            var f=entry.getValue();
            float age=mc.level.getGameTime()-f.start+event.getPartialTick();
            if (mc.level!=f.world || age>=14) { iter.remove(); continue; }
            float scale=.38f*Mth.clamp((14-age)/5,0,1);
            var batch=new GlowBatch(buffers,pose.last().pose(),eye);

            for (int wing=0;wing<2;wing++) {
                double a=(f.start%360+age)*.145+wing*Math.PI;
                var at=f.position(age).add(.56*Math.cos(a),.11*Math.sin(a*2),.56*Math.sin(a));
                var rel=at.subtract(eye);
                pose.pushPose();
                pose.translate(rel.x,rel.y,rel.z);
                pose.mulPose(Axis.YP.rotation((float)(Math.PI/2-a)));
                pose.mulPose(Axis.XP.rotation(-.55f));
                pose.mulPose(Axis.ZP.rotation(.14f*Mth.sin((float)a)));
                pose.scale(scale,scale,scale);
                mc.getItemRenderer().renderStatic(NanoDroids.DROID.get().getDefaultInstance(),ItemDisplayContext.FIXED,
                        LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,entry.getKey());
                pose.popPose();
                batch.begin(false);
                if (age>=f.travel-1.5 && age<=f.travel+1)
                    batch.arc(List.of(at.add(0,-.08,0),f.target.add(.19*Math.sin(a),.42,.19*Math.cos(a))),.027f,.97f,0x54EAFF);
                batch.end();
            }
        }
    }
}
