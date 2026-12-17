package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Wind-driven wave fronts over Kamino's sea. Keep the fluid simulation and station unchanged. */
final class KaminoSurf {
    private static final int SEA=68, STEP=2, RADIUS=48, N=RADIUS*2+1;
    private static final boolean[] wet=new boolean[N*N];
    private static final float[] height=new float[N*N], alpha=new float[N*N], foam=new float[N*N];
    private static long checkAt=Long.MIN_VALUE;
    private static int x0,z0;

    private static void sample(ClientLevel level,int x,int z) {
        var p=new BlockPos.MutableBlockPos();
        x0=x;
        z0=z;
        checkAt=level.getGameTime();
        for(int i=0;i<N*N;i++) {
            p.set(x+STEP*(i%N),SEA,z+STEP*(i/N));
            wet[i]=level.hasChunkAt(p) && level.getFluidState(p).is(FluidTags.WATER)
                    && level.isEmptyBlock(p.move(0,1,0));
        }
    }

    static void render(RenderLevelStageEvent event,ClientLevel level) {
        Vec3 eye=event.getCamera().getPosition();
        if (eye.y<SEA+.87 || eye.y>184) return;
        int x=Mth.floor(eye.x/STEP)*STEP-STEP*RADIUS;
        int z=Mth.floor(eye.z/STEP)*STEP-STEP*RADIUS;
        long now=level.getGameTime();
        if (checkAt==Long.MIN_VALUE || Math.abs(x-x0)>=6 || Math.abs(z-z0)>=6 || now<checkAt || now-checkAt>=12) sample(level,x,z);
        float t=(now%12000+event.getPartialTick())*Mth.TWO_PI/12000;
        float surge=.5f+.5f*Mth.sin(t*20);
        for(int i=0;i<N*N;i++) {
            // Transparent boundary vertices must still sit on the water plane.
            height[i]=SEA+.89f;
            foam[i]=0;
            alpha[i]=0;
            if (!wet[i]) continue;
            int u=x0+STEP*(i%N),v=z0+STEP*(i/N);
            double dx=u-eye.x,dz=v-eye.z;
            float fade=Mth.clamp((8100-(float)(dx*dx+dz*dz))/3000,0,1);
            if (fade==0) continue;
            // Broad swell and crossing chop run at different phase speeds. Only their
            // overlapping crests break white. Lower troughs dip into real water.
            float a=Mth.sin((float)(u*.238+v*.128)-t*138);
            float b=Mth.sin((float)(u*.074-v*.356)-t*169);
            float c=Mth.sin((float)(u*.556+v*.283)-t*226);
            float crest=.65f*a+.23f*b+.12f*c;
            float breaker=Mth.clamp((crest-.59f+.08f*surge)*3.7f,0,1);
            height[i]=SEA+1.13f+(.86f+surge*.54f)*(crest+.3f*crest*crest);
            foam[i]=breaker*breaker;
            alpha[i]=fade*Mth.clamp((height[i]-SEA-.88f)*1.7f,0,1)*(.49f+foam[i]*.4f);
        }
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=RenderType.entityTranslucent(InstinctLight.WHITE);
        var out=buffers.getBuffer(type);
        var matrix=event.getPoseStack().last().pose();
        for(int row=0;row<N-1;row++) for(int col=0;col<N-1;col++) {
            int i=row*N+col;
            if (!wet[i] || !wet[i+1] || !wet[i+N] || !wet[i+N+1]
                    || alpha[i]+alpha[i+1]+alpha[i+N]+alpha[i+N+1]==0) continue;
            vertex(out,matrix,eye,i);
            vertex(out,matrix,eye,i+N);
            vertex(out,matrix,eye,i+N+1);
            vertex(out,matrix,eye,i+1);
        }
        buffers.endBatch(type);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vec3 eye, int i) {
        float k=foam[i], shade=Mth.clamp(height[i]-SEA-1,0,1);
        out.vertex(m,(float)(x0+STEP*(i%N)-eye.x),(float)(height[i]-eye.y),(float)(z0+STEP*(i/N)-eye.z))
                .color((int)(13+shade*20+k*165),(int)(38+shade*39+k*148),(int)(58+shade*47+k*133),(int)(255*alpha[i]))
                .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(0,1,0).endVertex();
    }
}
