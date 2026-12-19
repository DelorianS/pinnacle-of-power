package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.mandalore.MandaloreSpirit;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import static com.pinnacle.pop.mandalore.MandaloreSpirit.*;
import static com.pinnacle.pop.mandalore.MandaloreSpirit.Move.*;

public final class MandaloreRenderer extends GeoEntityRenderer<MandaloreSpirit> {
    public MandaloreRenderer(EntityRendererProvider.Context ctx) {
        super(ctx,new MandaloreModel(ctx.getResourceManager()));
        shadowRadius = .63f;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    // The defeat clip folds him onto one knee before he dissolves.
    @Override protected float getDeathMaxRotation(MandaloreSpirit spirit) { return 0; }

    @Override public void render(MandaloreSpirit spirit, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(spirit,yaw,partial,pose,buffers,light);
        if (!spirit.isAlive()) return;
        Move move = spirit.action();
        float t = spirit.elapsed()+partial;
        double f = Math.min(1,move==VOLLEY ? t%17/17 : t/move.ticks);
        int tint = f>.7 ? 0xff4325 : 0xffbc34;
        var ink = new ArenaInk(pose,buffers,spirit.forward());
        switch (move) {
            case CLEAVE, COUNTER -> {
                ink.arc(.15,RANGE,ARC,tint,43);
                ink.arc(RANGE-.12,RANGE,ARC,tint,210);
                ink.arc(RANGE-.12,RANGE,ARC*f,0xfff7be,235);
            }
            case AIM, VOLLEY -> {
                double length = move==VOLLEY ? 36 : STEP*LUNGE.ticks+1.7;
                ink.strip(-WIDTH,0,WIDTH,length,tint,38);
                ink.strip(-WIDTH,0,-WIDTH+.09,length,tint,200);
                ink.strip(WIDTH-.09,0,WIDTH,length,tint,200);
                ink.strip(-.05,0,.05,length,0xffebb2,235);
                if (move==VOLLEY) {
                    pose.pushPose();
                    pose.translate(0,1.03,0);
                    new ArenaInk(pose,buffers,spirit.forward()).strip(-.04,0,.04,length,0xff3322,220);
                    pose.popPose();
                }
            }
            case LIFT, WAVE -> {
                double end = WAVE_SPEED*WAVE.ticks;
                double r = move==LIFT ? end*(1-f) : end*f;
                ink.arc(end-.08,end,Math.PI,tint,170);
                ink.arc(Math.max(.01,r-.2),r+.13,Math.PI,move==LIFT ? 0xffecac : 0xff5122,245);
            }
            case GUARD -> {
                ink.arc(1.25,1.4,Math.PI/2,0xffb439,240);
                new ArenaInk(pose,buffers,spirit.forward().reverse()).arc(1.25,1.4,Math.PI/2,0x42ffff,240);
            }
            case RISE, FURY -> ink.arc(2*f,2*f+.13,Math.PI,0x8fffff,220);
            default -> {}
        }
    }
}
