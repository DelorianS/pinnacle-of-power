package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.law.Prison.Station;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Depth-tested lettering above the matching counter stripes. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class PrisonSigns {
    private PrisonSigns() {}

    private static final class Sign {
        static final Sign[] ALL={
                new Sign(Station.DESK,0xFFF0CA,0,1.85,.6,20),
                new Sign(Station.MESS,0xFFB075,0,1.85,.6,28),
                new Sign(Station.WORKSHOP,0xFFE574,-.6,1.85,0,28),
                new Sign(Station.INFIRMARY,0x88E5FF,.6,1.85,0,28),
                new Sign(Station.LAUNDRY,0xBDFA85,0,1.85,-.6,28),
                // The duct is just two blocks tall. Fit the lettering across the end wall.
                new Sign(Station.GRATE,0xFFCC79,.45,.78,-.68,5)
        };

        final Station station;
        final String text;
        final int color,range;
        final double x,y,z;
        final AABB bounds;
        float dx,dy,dz,scale,depth,left,up,halfWidth,halfHeight;
        int width,alpha;

        Sign(Station station,int color,double x,double y,double z,int range) {
            this.station=station;
            this.color=color;
            this.range=range;
            text=" "+station.label+" ";
            this.x=station.pos.getX()+.5+x;
            this.y=station.pos.getY()+y;
            this.z=station.pos.getZ()+.5+z;
            bounds=new AABB(this.x-3,this.y-1,this.z-3,this.x+3,this.y+1,this.z+3);
        }

        void project(RenderLevelStageEvent e,Minecraft mc) {
            alpha=0;
            var camera=e.getCamera();
            var eye=camera.getPosition();
            dx=(float)(x-eye.x);
            dy=(float)(y-eye.y);
            dz=(float)(z-eye.z);
            float squared=dx*dx+dy*dy+dz*dz;
            if (squared>=range*range || !e.getFrustum().isVisible(bounds)) return;
            depth=camera.getLookVector().dot(dx,dy,dz);
            if (depth<.35f || !station.present(mc.level)) return;
            float distance=Mth.sqrt(squared);
            float fade=Math.min((distance-.5f)*1.6f,(range-distance)/(range*.2f));
            if (fade<.1f) return;
            alpha=(int)(255*Math.min(1,fade));
            scale=Math.min(distance*.006f,station==Station.GRATE ? .012f : .018f+distance*.001f);
            width=mc.font.width(text);
            // Compare billboard rectangles on the same camera plane, independent of FOV or GUI scale.
            left=camera.getLeftVector().dot(dx,dy,dz)/depth;
            up=camera.getUpVector().dot(dx,dy,dz)/depth;
            halfWidth=(width*.5f+2)*scale/depth;
            halfHeight=6*scale/depth;
        }

        boolean overlapsNearer() {
            for (var other:ALL) {
                if (other.alpha!=0 && other.depth<depth && Math.abs(left-other.left)<halfWidth+other.halfWidth
                        && Math.abs(up-other.up)<halfHeight+other.halfHeight) return true;
            }
            return false;
        }
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        if (mc.options.hideGui || mc.level==null || !Coruscant.CITY.equals(mc.level.dimension().location())
                || !Coruscant.PRISON.closerToCenterThan(e.getCamera().getPosition(),68)) return;
        for (var sign:Sign.ALL) sign.project(e,mc);
        var pose=e.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        boolean drew=false;
        for (var sign:Sign.ALL) {
            if (sign.alpha==0 || sign.overlapsNearer()) continue;
            pose.pushPose();
            pose.translate(sign.dx,sign.dy,sign.dz);
            pose.mulPose(e.getCamera().rotation());
            pose.scale(-sign.scale,-sign.scale,sign.scale);
            mc.font.drawInBatch(sign.text,-sign.width*.5f,-4,sign.alpha<<24 | sign.color,false,
                    pose.last().pose(),buffers,Font.DisplayMode.NORMAL,sign.alpha*4/5<<24 | 0x071421,LightTexture.FULL_BRIGHT);
            pose.popPose();
            drew=true;
        }
        if (drew) buffers.endBatch();
    }
}
