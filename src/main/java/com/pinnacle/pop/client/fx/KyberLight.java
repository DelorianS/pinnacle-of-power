package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.trials.Gathering;
import com.pinnacle.pop.trials.Ilum;
import com.pinnacle.pop.trials.JediTrials;
import com.pinnacle.pop.trials.TrialJournal;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;

/** Personal projections. The server decides which prism is moving and when the bond completes. */
final class KyberLight {
    private static final BlockPos[] SOURCES = {Ilum.FOCUS, Ilum.LEFT, Ilum.CENTER, Ilum.RIGHT};
    private static final int GOLD = 0xFFB83E;
    private static final int[] HUES = {0x94EBFF, 0x31E5FF, 0xB876FF, GOLD};

    static void draw(GlowBatch batch, Player player, double time) {
        var view = TrialJournal.current();
        if (view==null || view.stage().ordinal()>JediTrials.Stage.KYBER.ordinal()) return;
        var step = view.gathering();
        if (!step.goal().closerToCenterThan(player.position(),36) && view.stage()!=JediTrials.Stage.FOCUS) return;
        switch (step) {
            case FIRST, SECOND, THIRD -> {
                Vec3 tile = Vec3.atBottomCenterOf(step.goal()).add(0,.045,0);
                batch.begin(true);
                seal(batch,tile,.78,time*.018,GOLD);
                batch.halo(tile.add(0,.18,0),.9f,.32f,GOLD,.55f);
                batch.end();
            }
            case MIRROR, FRACTURE -> {
                boolean mirror = step==Gathering.Step.MIRROR;
                Vec3 feet = Vec3.atBottomCenterOf(mirror ? Gathering.MIRROR : Gathering.DAREN);
                batch.begin(true);
                seal(batch,feet.add(0,.07,0),.61+.06*Math.sin(time*.31),time*.025,mirror ? 0xFF3549 : HUES[1]);
                batch.end();
                if (!mirror) crystal(batch,Vec3.atBottomCenterOf(Gathering.SHARD)
                        .add(0,1.15+.07*Math.sin(time*.10),0),.35,time*.062,GOLD);
            }
            default -> {
                int i = view.prism();
                float ticks = TrialJournal.pullTicks(time);
                if (i<0 || i>=SOURCES.length || ticks<=0 || ticks>32) return;
                Vec3 source = Vec3.atCenterOf(SOURCES[i]);
                if (source.distanceToSqr(player.position())>23*23) return;
                double f = ticks/32.;
                double u = f*f*(3-2*f);
                var mc = net.minecraft.client.Minecraft.getInstance();
                float partial = mc.getFrameTime();
                Vec3 end = player.getEyePosition(partial).add(player.getViewVector(partial).scale(.9)).add(0,-.23,0);
                Vec3 pos = source.lerp(end,u).add(0,Math.sin(Math.PI*f)*1.25,0);
                crystal(batch,pos,.38-.29*u,time*.08+u*Math.PI,HUES[i]);
            }
        }
    }

    private static void seal(GlowBatch batch, Vec3 center, double radius, double angle, int color) {
        var line = new ArrayList<Vec3>(9);
        for (int i=0;i<=8;i++) {
            double a=angle+i*Math.PI/4, r=i%2==0 ? radius : radius*.54;
            line.add(center.add(r*Math.cos(a),0,r*Math.sin(a)));
        }
        batch.arc(line,.024f,.86f,color);
    }

    private static void crystal(GlowBatch batch, Vec3 center, double size, double spin, int hue) {
        batch.begin(true);
        batch.halo(center,(float)size*2.5f,hue,.54f);
        batch.halo(center,(float)size*1.8f,(float)size*.12f,0xFFFFFF,.64f);
        batch.end();
        batch.begin(false);
        Vec3 apex=center.add(0,size,0), base=center.add(0,-size,0);
        Vec3 prev=null;
        for (int n=0;n<=6;n++) {
            double a=spin+n*Math.PI/3;
            Vec3 rim=center.add(.36*size*Math.cos(a),.38*size,.36*size*Math.sin(a));
            if (prev!=null) {
                Vec3 low=prev.add(0,-.83*size,0), next=rim.add(0,-.83*size,0);
                float shine=(float)(.5+.5*Math.cos(a*2+.8));
                int light=FastColor.ARGB32.lerp(shine*shine*.78f,hue,0xFFFFFF);
                int dark=FastColor.ARGB32.lerp(.35f+.48f*shine,0x100C31,hue);
                batch.facet(apex,apex,prev,rim,0xFFFFFF,light);
                batch.facet(rim,prev,low,next,light,dark);
                batch.facet(next,low,base,base,dark,hue);
            }
            prev=rim;
        }
        batch.end();
    }
}
