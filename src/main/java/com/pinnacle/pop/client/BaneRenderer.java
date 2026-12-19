package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.exile.BaneSpirit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import static com.pinnacle.pop.exile.BaneSpirit.*;
import static com.pinnacle.pop.exile.BaneSpirit.Move.*;

public final class BaneRenderer extends GeoEntityRenderer<BaneSpirit> {
    private static final int FIRE=0xff4224, GOLD=0xffac38, WHITE=0xffedb0;
    public BaneRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new BaneModel(ctx.getResourceManager()));
        shadowRadius=0;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    // The danger can be directly under the player while the caster is outside the camera frustum.
    @Override public boolean shouldRender(BaneSpirit bane, Frustum frustum, double x, double y, double z) {
        return bane.distanceToSqr(x,y,z)<28*28 || super.shouldRender(bane,frustum,x,y,z);
    }

    @Override protected float getDeathMaxRotation(BaneSpirit bane) { return 0; }
    @Override public RenderType getRenderType(BaneSpirit bane, ResourceLocation texture, MultiBufferSource buffers, float partial) {
        return RenderType.entityTranslucent(texture);
    }

    @Override public Color getRenderColor(BaneSpirit bane, float partial, int light) {
        float t=bane.elapsed()+partial;
        float alpha = !bane.isAlive() ? 1-(bane.deathTime+partial)/20 :
                switch (bane.action()) {
                    case RISE -> t/26;
                    case VEIL -> Math.abs(10-t)/8;
                    default -> 1;
                };
        return Color.ofRGBA(255,244,222,(int)(238*Mth.clamp(alpha,0,1)));
    }

    @Override public void render(BaneSpirit bane, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(bane,yaw,partial,pose,buffers,LightTexture.pack(Math.max(10,LightTexture.block(light)),LightTexture.sky(light)));
        var viewer = Minecraft.getInstance().player;
        if (!bane.isAlive() || viewer==null) return;
        Move move=bane.action();
        float t=bane.elapsed()+partial;
        boolean impact=move.impact>0 && t>=move.impact;
        double f=Math.min(1,t/(move.impact>0 ? move.impact : move.ticks));
        int hue=f>.7 ? FIRE : GOLD;
        Vec3 axis=bane.forward();
        if (move==RISE || move==ASCEND || move==VEIL || move==MASTER || move==APPRENTICE) {
            // Twin ash streams rise from the mantle during the invocations.
            double power=Math.sin(Math.PI*Math.min(1,t/move.ticks));
            var fire=new ArenaInk(pose,buffers,axis);
            for (int side : new int[]{-1,1}) {
                for (int i=0;i<36;i++) {
                    double a=i*.115+t*.165+(side<0 ? Math.PI : 0);
                    double r=.54+.32*power+.21*Math.sin(i*.2);
                    Vec3 point=new Vec3(r*Math.cos(a),.09+i*.061,r*Math.sin(a));
                    Vec3 edge=new Vec3(-Math.sin(a),.3,Math.cos(a)).scale(.04*power);
                    Vec3 tip=new Vec3(0,.085*power,0);
                    int color=i%3==0 ? WHITE : i%3==1 ? FIRE : GOLD;
                    int alpha=(int)(215*power*(1-i/45.));
                    vertex(fire,point.subtract(edge),color,alpha);
                    vertex(fire,point.add(tip),color,alpha);
                    vertex(fire,point.add(edge),color,alpha);
                    vertex(fire,point.subtract(tip),color,alpha);
                }
            }
        }
        // The tomb has three tiers. Keep the tell at the viewer's feet even when Bane stands above them.
        pose.pushPose();
        double floor=Mth.lerp(partial,viewer.yOld,viewer.getY())-bane.getY();
        pose.translate(0,floor,0);
        if (move==BRAND) pose.translate(bane.mark().x-bane.getX(),0,bane.mark().z-bane.getZ());
        var ink=new ArenaInk(pose,buffers,axis);
        switch (move) {
            case RISE, ASCEND, VEIL -> {
                double r=.6+1.8*f;
                ink.arc(r,r+.09,Math.PI,GOLD,200);
                ink.arc(r*.72,r*.72+.04,Math.PI,FIRE,230);
            }
            case REAVE -> {
                ink.arc(0,REACH,ARC,hue,impact ? 110 : 42);
                ink.arc(REACH-.12,REACH,ARC,hue,230);
                ink.arc(REACH-.12,REACH,ARC*f,WHITE,210);
                if (impact) {
                    double cut=(t-move.impact)/(move.ticks-move.impact);
                    pose.translate(0,1.35-cut*.6,0);
                    for (int i=0;i<3;i++) {
                        double r=REACH-.3*i-.7+cut;
                        new ArenaInk(pose,buffers,axis).arc(r-.11,r,ARC,WHITE,(int)(235*(1-cut)));
                        pose.translate(0,-.17,0);
                    }
                }
            }
            case STORM -> {
                ink.strip(-WIDTH,0,WIDTH,26,hue,42);
                for (int s : new int[]{-1,1}) ink.strip(s*WIDTH,0,s*(WIDTH-.09),26,hue,220);
                ink.strip(-.045,0,.045,26*f,WHITE,215);
                if (impact) lightning(ink,t,false,1.7-floor);
            }
            case BRAND -> {
                ink.arc(0,RADIUS,Math.PI,hue,impact ? 130 : 44);
                ink.arc(RADIUS-.11,RADIUS,Math.PI,hue,245);
                ink.arc(RADIUS*f-.06,RADIUS*f+.02,Math.PI,WHITE,245);
                for (int i=0;i<3;i++) {
                    var rune=new ArenaInk(pose,buffers,axis.yRot((float)(i*Math.PI*2/3+t*.05)));
                    rune.strip(-1.78,-1.12,1.78,-1.03,WHITE,200);
                }
                if (impact) lightning(ink,t,true,0);
            }
            case MASTER, APPRENTICE -> {
                boolean inner=move==MASTER;
                ink.arc(inner ? 0 : RING,inner ? RING : 26,Math.PI,hue,impact ? 112 : 44);
                ink.arc(RING-.1,RING+.1,Math.PI,hue,250);
                double r=RING*(inner ? f : 2-f);
                ink.arc(r,r+.13,Math.PI,WHITE,225);
                if (!inner) ink.arc(RING-.32,RING-.22,Math.PI,0x6ffff1,245);
            }
            default -> {}
        }
        pose.popPose();
    }

    // Jagged ribbons converge on a white-hot spine, with a new branching pattern each tick.
    private static void lightning(ArenaInk ink,float t,boolean vertical,double start) {
        Vec3 forward=ink.direction(), side=new Vec3(forward.z,0,-forward.x);
        Vec3 up=new Vec3(0,1,0);
        int length=vertical ? 14 : 40;
        for (int branch=-1;branch<=1;branch++) {
            Vec3 last=up.scale(start);
            for (int i=1;i<=length;i++) {
                double seed=Math.floor(t)*4.2+i*73.1+branch*12.5;
                double x=.23*Math.sin(seed)+branch*.55*Math.sin(i*.43);
                double y=.27*Math.sin(seed*8);
                Vec3 next=vertical ? up.scale(i*.52).add(side.scale(x)).add(forward.scale(y))
                        : forward.scale(i*.63).add(side.scale(x)).add(0,1+(start-1)*Math.max(0,1-i*.16)+y,0);
                for (int layer=0;layer<2;layer++) {
                    Vec3 width=(vertical ? side : up).scale(layer==0 ? .13 : .036);
                    int color=layer==0 ? FIRE : WHITE;
                    int alpha=layer==0 ? 90 : 245;
                    vertex(ink,last.subtract(width),color,alpha);
                    vertex(ink,last.add(width),color,alpha);
                    vertex(ink,next.add(width),color,alpha);
                    vertex(ink,next.subtract(width),color,alpha);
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
