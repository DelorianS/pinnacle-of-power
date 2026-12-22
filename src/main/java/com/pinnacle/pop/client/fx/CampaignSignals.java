package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.campaigns.Briefing.Order;
import com.pinnacle.pop.client.CampaignScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Rings stay on the battlefield. Only the squad sees the markers and fire-control warnings. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class CampaignSignals {
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var live=CampaignScreen.current();
        if (live==null) return;
        var mc=Minecraft.getInstance();
        var eye=event.getCamera().getPosition();
        double time=mc.level.getGameTime()+event.getPartialTick();
        var batch=new GlowBatch(mc.renderBuffers().bufferSource(),event.getPoseStack().last().pose(),eye);
        batch.begin(false);
        for (var m:live.marks()) {
            int hue=CampaignScreen.tint(m.order());
            var center=Vec3.atBottomCenterOf(m.at()).add(0,.15,0);
            boolean unit=m.order()==Order.COMMAND || m.order()==Order.BATTERY
                    || m.order()==Order.PRAXIS || m.order()==Order.JEDI;
            double radius=unit ? 1 : m.order()==Order.INTEL ? 2.8 : 4.8;
            if (center.distanceToSqr(eye)<32*32) ring(batch,center,radius,hue,.63f);
            Vec3 pivot=center.add(0,3.35+.16*Math.sin(time*.08),0);
            if (!unit) batch.arc(List.of(center,pivot.add(0,-.68,0)),.042f,.52f,hue);
            Vec3 side=pivot.subtract(eye).cross(new Vec3(0,1,0)).normalize().scale(.41);
            Vec3 top=pivot.add(0,.59,0);
            batch.arc(List.of(top,pivot.add(side),pivot.add(0,-.59,0),pivot.subtract(side),top),.047f,.94f,hue);
        }
        for (var zone:live.danger()) {
            var at=Vec3.atBottomCenterOf(zone).add(0,.17,0);
            ring(batch,at,4,0xFF3229,.96f);
            ring(batch,at.add(0,.07,0),2.9+.85*Math.sin(time*.32),0xFF5732,.83f);
            batch.arc(List.of(at,at.add(0,24,0)),.083f,.8f,0xFF3726);
        }
        batch.end();
    }

    private static void ring(GlowBatch batch,Vec3 at,double radius,int color,float brightness) {
        var line=new ArrayList<Vec3>(33);
        for (int i=0;i<=32;i++) {
            double angle=i*Math.PI/16;
            line.add(at.add(radius*Math.cos(angle),0,radius*Math.sin(angle)));
        }
        batch.arc(line,.045f,brightness,color);
    }
}
