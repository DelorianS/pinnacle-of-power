package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.planet.PlanetProfile;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** A deterministic field of small events. Only sample visible terrain in existing client chunks. */
final class SurfaceLights {
    // Chimney mouths in tools/gen_kessel.py. Campfire particles alone disappear at flight distance.
    private static final BlockPos[] STACKS = {new BlockPos(-31,114,-49), new BlockPos(-21,122,-56),
            new BlockPos(34,108,45), new BlockPos(-45,107,32), new BlockPos(53,116,-18)};

    private static void exhaust(ClientLevel level, GlowBatch batch, Vec3 eye, double time, float exposure) {
        for (BlockPos pos : STACKS) {
            if (!pos.closerToCenterThan(eye, 175) || !level.hasChunkAt(pos)
                    || !level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.CAMPFIRE)) continue;
            Vec3 base = Vec3.atCenterOf(pos);
            double phase = time+pos.getX()*3+240;
            batch.halo(base, 3, 0xffac4a, .52f*exposure);
            for (int i=0; i<32; i++) {
                double age = (phase+i*7)%224/224;
                double curl = 1.6*Math.sin(phase*.06-age*9);
                var puff = base.add(age*(24*age+curl), age*35, age*(4*curl-11*age));
                float opacity = (float)(.32*exposure*(1-age)*Math.min(1,age*20));
                batch.halo(puff, (float)(2.8+age*13), (float)(3.6+age*9), 0x352821, opacity);
            }
        }
    }

    // Cold fires lead visitors toward the Veil Tree. Ash eddies blow back from the Ashen Gate.
    private static void shrine(GlowBatch batch,PlanetProfile world,Vec3 eye,double ticks,float exposure) {
        boolean veil=world==PlanetProfile.DATHOMIR;
        for (int side=-1;side<=1;side+=2) for (int i=0;i<3;i++) {
            double cycle=(ticks+180*i+side*36)%540;
            for (int k=0;k<12;k++) {
                double phase=(cycle-k*1.8)/540;
                if (phase<=0) continue;
                double wave=phase*Math.PI*6+i;
                double z=veil ? 40-38*phase : 2+38*phase;
                double x=side*(3.1+1.2*Math.cos(wave));
                double y=82.6+Math.sin(wave*1.8)*.64+(veil?0:phase*3.5);
                Vec3 point=new Vec3(x+.5,y,z+.5);
                float fade=exposure*(float)Math.sin(Math.PI*phase)*(1-k/12f)
                        *Mth.clamp((float)(point.distanceTo(eye)-1.6)/4,0,1);
                if (fade<.02f) continue;
                batch.halo(point,veil?.55f:.25f,veil?0x44FFAF:0xFF7129,.6f*fade);
                if (k==0) batch.halo(point,veil?.125f:.065f,veil?0xE3FFF4:0xFFDC87,fade);
            }
        }
    }

    static void draw(ClientLevel level, PlanetProfile world, GlowBatch batch, Vec3 eye,
                     double time, float exposure, float day) {
        switch (world) {
            case KAMINO, CORUSCANT, BESPIN, MOON, MERCURY -> { return; }
            default -> {}
        }
        int cx=Mth.floor(eye.x/16),cz=Mth.floor(eye.z/16);
        batch.begin(true);
        if (world==PlanetProfile.KESSEL) exhaust(level,batch,eye,time,exposure);
        if ((world==PlanetProfile.DATHOMIR || world==PlanetProfile.MORABAND)
                && eye.distanceToSqr(0,83,20)<65*65) shrine(batch,world,eye,time,exposure);
        for (int i=cx-3;i<=cx+3;i++) for (int j=cz-3;j<=cz+3;j++) {
            int seed=Math.floorMod(i*9719 ^ j*3233 ^ i*j*73,7919);
            if (!level.hasChunk(i,j)) continue;
            int x=16*i+(seed&15), z=16*j+(seed>>4&15);
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            if (Math.abs(y-eye.y)>21) continue;
            double d=Math.sqrt(eye.distanceToSqr(x,y,z));
            float fade=exposure*(float)Mth.clamp(Math.min((d-4)/10,(57-d)/16),0,1);
            if (fade<.02f) continue;
            double t=time*.019+seed;
            var base=new Vec3(x+.5,y+.22,z+.5);
            switch (world) {
                case YAVIN -> {
                    // Keep the ritual floor clear so flashes can't obscure a dodge cue.
                    if((double)x*x+(double)z*z<27*27) continue;
                    for(int k=0;k<5;k++) {
                        double a=t*.79+2.4*k;
                        var mote=base.add(3.5*Math.sin(a),1.8+1.5*Math.cos(t*1.3+k),4*Math.cos(a*.63));
                        float pulse=fade*(float)Math.pow(.5+.5*Math.sin(t*3.1+k),3);
                        batch.halo(mote,.38f,0x6BEACB,pulse*.52f);
                        batch.halo(mote,.075f,0xF4FFD0,pulse);
                    }
                }
                case NABOO -> {
                    if (!level.getFluidState(new BlockPos(x,y-1,z)).is(FluidTags.WATER)) continue;
                    batch.halo(base,9,.95f,0xB7EFE5,fade*.15f);
                    for (int k=0;k<6;k++) {
                        var p=base.add(2.8*Math.sin(t+k*4),.15+Math.sin(t*2+k)*.12,2.3*Math.cos(t*.55+k));
                        float flash=(float)Math.pow(Math.max(0,Math.sin(t*3+k*2)),4);
                        batch.halo(p,day>.5f?.43f:.26f,day>.5f?.065f:.23f,day>.5f?0xFFF9CD:0x67FFFF,flash*fade);
                    }
                }
                case DATHOMIR -> {
                    batch.halo(base.add(Math.sin(t)*2,.72,0),10,2.3f,0x55AD88,.23f*fade);
                    if (seed%3!=0) continue;
                    for (int k=0;k<16;k++) {
                        double a=t-k*.084;
                        var wisp=base.add(2.3*Math.cos(a),2+1.1*Math.sin(a*1.8),2.3*Math.sin(a));
                        float trail=(16-k)/16f;
                        batch.halo(wisp,.44f*trail,0x4DFFAC,fade*trail*.45f);
                        if (k==0) batch.halo(wisp,.13f,0xDBFFCF,fade);
                    }
                }
                case KESSEL, MORABAND, GEONOSIS, TATOOINE, MARS -> {
                    boolean pale=world==PlanetProfile.TATOOINE || world==PlanetProfile.KESSEL;
                    int color=pale?0xFAD695:0xD27444;
                    float strength=fade*(.24f+day*.76f);
                    batch.halo(base.add(4*Math.sin(t),.4,0),11,1.3f,color,.15f*strength);
                    // A wind column draws in loose sand, broadens, then breaks up.
                    double life=((time+seed*71)%760)/760;
                    if (seed%8!=0 || life>.54 || d<16) continue;
                    float opacity=(float)Math.sin(life*Math.PI/.54)*strength;
                    for (int k=0;k<22;k++) {
                        double f=(time*.009+k/22.)%1, theta=f*12-t*3;
                        double radius=.22+f*1.4;
                        var cloud=base.add(life*10-3+f*f*3+radius*Math.cos(theta),f*10,radius*Math.sin(theta));
                        batch.halo(cloud,1.15f+(float)f*2,1.8f,color,opacity*(float)(1-f)*.38f);
                    }
                }
                case MANDALORE, VENUS -> {
                    boolean gas=world==PlanetProfile.VENUS;
                    float pulse=(float)Math.max(0,Math.sin(t*.52));
                    batch.halo(base.add(0,.5,3*Math.cos(t*.3)),gas?13:10,gas?5:1.55f,
                            gas?0xEBAC40:0xB1C6D9,fade*pulse*(gas?.29f:.17f));
                }
                default -> {}
            }
        }
        batch.end();
    }
}
