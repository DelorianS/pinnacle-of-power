package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.entity.ExarKun;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.pinnacle.pop.entity.ExarKun.*;

/** Readable with particles disabled. Every edge, impact and hold uses the server's committed attack. */
final class KunSigils {
    private static final int VIOLET=0xac55ff, FIRE=0xff414b, ICE=0x47edff, CORE=0xf5fcff;
    private KunSigils() {}

    static void render(ExarKun kun,float partial,PoseStack pose,MultiBufferSource buffers) {
        if (!kun.isAlive()) return;
        float t=kun.frame()+partial;
        Vec3 forward=kun.forward();
        var ink=new ArenaInk(pose,buffers,forward);
        int hue=kun.phase()==3?FIRE:VIOLET;
        switch (kun.move()) {
            case RISE, ASCEND -> {
                float weight=Mth.sin(Mth.PI*Math.min(1,t/kun.move().ticks));
                double r=1.4+weight;
                ink.arc(r-.05,r,Math.PI,ICE,(int)(210*weight));
                ink.arc(r+.1,r+.19,Math.PI,hue,(int)(200*weight));
                glyph(pose,buffers,t,r,hue,(int)(255*weight));
            }
            case SWEEP -> {
                if (t>=RETURN+3) return;
                boolean back=t>=CUT;
                double f=back?Math.min(1,(t-CUT)/(RETURN-CUT)):t/CUT;
                double angle=back?Math.PI:ARC;
                ink.arc(0,REACH,angle,hue,50);
                ink.arc(REACH-.14,REACH,angle,FIRE,215);
                ink.arc(REACH-.12,REACH,angle*f,CORE,240);
                if (Math.abs(t-CUT)<1.4 || Math.abs(t-RETURN)<1.4) {
                    pose.pushPose();
                    pose.translate(0,back?.87:1.36,0);
                    new ArenaInk(pose,buffers,forward).arc(REACH-.38,REACH-.28,angle,ICE,170);
                    pose.popPose();
                }
            }
            case RUSH -> {
                if (t>STOP) return;
                pose.pushPose();
                var origin=kun.origin().subtract(kun.getPosition(partial));
                pose.translate(origin.x,0,origin.z);
                ink=new ArenaInk(pose,buffers,forward);
                double d=kun.lane();
                ink.strip(-WIDTH,0,WIDTH,d,hue,50);
                for(int side=-1;side<=1;side+=2)
                    ink.strip(side*WIDTH,0,side*(WIDTH-.10),d,FIRE,240);
                for(double z=(t*.29)%2;z<d-.6;z+=2)
                    ink.quad(-.45,z,0,z+.52,.45,z,0,z+.29,CORE,210);
                ink.strip(-.05,0,.05,d*Math.min(1,t/DASH),ICE,220);
                pose.popPose();
            }
            case STORM -> {
                if (t>BOLT+7) return;
                for (int i=0;i<kun.phase()*2-1;i++) {
                    pose.pushPose();
                    Vec3 delta=kun.seal(i).subtract(kun.getPosition(partial));
                    pose.translate(delta.x,0,delta.z);
                    ink=new ArenaInk(pose,buffers,forward);
                    double f=Math.min(1,t/BOLT);
                    int a=(int)(240*(1-Math.max(0,t-BOLT)/7));
                    ink.arc(0,SEAL,Math.PI,hue,a/4);
                    ink.arc(SEAL-.12,SEAL,Math.PI,FIRE,a);
                    ink.arc(SEAL*f-.03,SEAL*f+.04,Math.PI,CORE,a);
                    glyph(pose,buffers,t,SEAL,FIRE,a);
                    if (t>=BOLT) lightning(ink,(int)t+i*31,a);
                    pose.popPose();
                }
            }
            case NOVA -> {
                if (t>SLAM+8) return;
                double f=Math.min(1,t/SLAM);
                double r=Mth.lerp(f,DRAIN,EYE);
                int a=(int)(240*(1-Math.max(0,t-SLAM)/8));
                ink.arc(EYE,DRAIN,Math.PI,hue,a/4);
                ink.arc(DRAIN-.14,DRAIN,Math.PI,FIRE,a);
                ink.arc(r,r+.09,Math.PI,CORE,a);
                ink.arc(EYE-.16,EYE,Math.PI,ICE,a);
                glyph(pose,buffers,-t,EYE,ICE,a);
                if(t>=SLAM) {
                    double outward=Mth.lerp((t-SLAM)/8,EYE,DRAIN);
                    ink.arc(outward-.4,outward,Math.PI,FIRE,a);
                }
            }
            default -> {}
        }
    }

    private static void glyph(PoseStack pose, MultiBufferSource buffers, float age, double r, int color,int alpha) {
        for (int n=0;n<8;n++) {
            var ink=new ArenaInk(pose,buffers,new Vec3(0,0,1).yRot(age*.042f+n*Mth.PI/4));
            ink.quad(-.25,r-.08,0,r-.48,.25,r-.08,0,r-.23,color,alpha);
            ink.quad(-.09,r-.56,0,r-.69,.09,r-.56,0,r-.45,CORE,alpha);
        }
    }

    // Crossed ribbons keep the discharge visible from the side as well as head-on.
    private static void lightning(ArenaInk ink,int seed,int alpha) {
        for(int branch=-1;branch<=1;branch++) {
            var last=Vec3.ZERO;
            for (int i=1;i<=18;i++) {
                double a=seed*8.3+i*71.1+branch*24.7;
                double spread=.18+branch*.59*Math.sin(i*.31);
                Vec3 next=new Vec3(Math.cos(a)*spread,i*.59,Math.sin(a)*spread);
                for(int layer=0;layer<2;layer++) {
                    int color=layer==0?VIOLET:CORE, opacity=layer==0?alpha/3:alpha;
                    double w=layer==0?.12:.036;
                    for(int j=0;j<2;j++) {
                        Vec3 edge=j==0?new Vec3(w,0,0):new Vec3(0,0,w);
                        vertex(ink,last.subtract(edge),color,opacity);
                        vertex(ink,last.add(edge),color,opacity);
                        vertex(ink,next.add(edge),color,opacity);
                        vertex(ink,next.subtract(edge),color,opacity);
                    }
                }
                last=next;
            }
        }
    }

    private static void vertex(ArenaInk ink,Vec3 v,int color,int alpha) {
        ink.buffer().vertex(ink.transform().pose(),(float)v.x,(float)v.y,(float)v.z)
                .color(color>>16,(color>>8)&255,color&255,alpha).uv(.5f,.5f)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(ink.transform().normal(),0,1,0).endVertex();
    }
}
