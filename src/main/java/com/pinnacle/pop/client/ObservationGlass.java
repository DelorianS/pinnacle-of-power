package com.pinnacle.pop.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Off-axis perspective through the physical opening. The same eye and projection span
 * all panes. A separate depth buffer lets the visible ships occlude one another at
 * kilometre scales without clearing the depth of the room or extending terrain range.
 */
final class ObservationGlass {
    private record Window(float plane,float bottom,float top,float[] edges,boolean bow) {}
    private static final Window BRIDGE=new Window(10,15,20,new float[]{-12.5f,12.5f},false);
    private static final Window BOW=new Window(399,2,9,
            new float[]{-9.5f,-8.5f,-7.5f,-4.5f,-3.5f,-.5f,.5f,3.5f,4.5f,7.5f,8.5f,9.5f},true);
    private static final Window RAMP=new Window(8,14,17,new float[]{-1.5f,1.5f},false);
    private static TextureTarget target;

    static void release() {
        if(target!=null) target.destroyBuffers();
        target=null;
    }

    static void draw(RenderLevelStageEvent e,MultiBufferSource.BufferSource buffers,BlockPos origin,
                     FleetScene scene,float now,float jump) {
        boolean landing=LandingScene.aboard(origin);
        pane(e,buffers,origin,scene,now,jump,landing,false);
        if(landing && LandingScene.open()) pane(e,buffers,origin,scene,now,jump,true,true);
    }

    private static void pane(RenderLevelStageEvent e,MultiBufferSource.BufferSource buffers,BlockPos origin,
                             FleetScene scene,float now,float jump,boolean landing,boolean hatch) {
        var camera=e.getCamera();
        var pos=camera.getPosition();
        float x=(float)(pos.x-origin.getX()-.5), y=(float)(pos.y-origin.getY()), z=(float)(pos.z-origin.getZ());
        if(hatch) { x=-x-6; z=-z; }
        Window w=hatch?RAMP:z>350?BOW:BRIDGE;
        float depth=w.plane-.018f-z;
        if(depth<.025f || depth>50 || Math.abs(x)>24 || y<w.bottom-4 || y>w.top+4) return;
        float half=w.edges[w.edges.length-1];
        if(!hatch && !e.getFrustum().isVisible(new AABB(.5-half,w.bottom,w.plane-.08,.5+half,w.top,w.plane).move(origin))) return;
        var mc=Minecraft.getInstance();
        int width=Mth.clamp(mc.getWindow().getWidth(),800,2048);
        int h=width/2;
        var ps=new PoseStack();
        ps.mulPose(Axis.YP.rotationDegrees(180));
        ps.mulPose(new Quaternionf(camera.rotation()).conjugate());
        if(hatch) ps.mulPose(Axis.YP.rotationDegrees(180));
        var world=new Matrix4f(RenderSystem.getProjectionMatrix()).mul(ps.last().pose());

        // Near the glass only a fraction of the panoramic window fits on screen.
        // Intersect the four view rays with the plane to keep close ships sharp.
        var inverse=new Matrix4f(world).invert();
        float x0=half,x1=-half,y0=w.top,y1=w.bottom;
        for(int i=0;i<4;i++) {
            var ray=inverse.transform(new Vector4f((i&1)==0?-1:1,i<2?-1:1,0,1));
            if(ray.z<=.001f) {x0=-half;x1=half;y0=w.bottom;y1=w.top;break;}
            float u=x+depth*ray.x/ray.z,v=y+depth*ray.y/ray.z;
            x0=Math.min(x0,u-.04f);x1=Math.max(x1,u+.04f);
            y0=Math.min(y0,v-.04f);y1=Math.max(y1,v+.04f);
        }
        x0=Math.max(-half,x0);x1=Math.min(half,x1);
        y0=Math.max(w.bottom,y0);y1=Math.min(w.top,y1);
        if(x0>=x1 || y0>=y1) return;
        float span=x1-x0;
        // In Minecraft +Z is forward, +X points left. The near clip is the window
        // itself, so walking away never puts the eye inside the flagship model.
        var proj=new Matrix4f().frustum(x-x1,x-x0,y0-y,y1-y,depth,22000);
        int dest=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int read=GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        var stack=RenderSystem.getModelViewStack();
        float fogStart=RenderSystem.getShaderFogStart(),fogEnd=RenderSystem.getShaderFogEnd();
        RenderSystem.backupProjectionMatrix();
        stack.pushPose();
        try {
            if(target==null) {
                target=new TextureTarget(width,h,true,Minecraft.ON_OSX);
                target.setClearColor(.006f,.009f,.025f,1);
                target.setFilterMode(GL11.GL_LINEAR);
            } else if(target.width!=width || target.height!=h) {
                target.resize(width,h,Minecraft.ON_OSX);
                target.setFilterMode(GL11.GL_LINEAR);
            }
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            stack.setIdentity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(proj,VertexSorting.DISTANCE_TO_ORIGIN);
            RenderSystem.setShaderFogStart(19500);
            RenderSystem.setShaderFogEnd(21800);
            if(!landing || LandingScene.orbital()) scene.window(buffers,now,jump,w.bow,x,y,depth);
            if(landing) LandingScene.window(w.bow,hatch,x,y,depth);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,dest);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,read);
            var main=mc.getMainRenderTarget();
            RenderSystem.viewport(0,0,main.viewWidth,main.viewHeight);
            stack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
        }

        ps.translate(-x,-y,depth);
        var m=ps.last().pose();
        if(mc.screen instanceof FleetScreen && !w.bow && jump<=0)
            scene.glassContacts(new Matrix4f(RenderSystem.getProjectionMatrix()).mul(m),
                    now,depth,x,y,w.bottom,w.top,w.edges);
        // Depth test against crew, the helm and framing, even with a shader pack.
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0,target.getColorTextureId());
        RenderSystem.setShaderColor(1,1,1,1);
        var out=Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
        for(int i=0;i<w.edges.length;i+=2) {
            float left=Math.min(w.edges[i+1],x1),right=Math.max(w.edges[i],x0);
            if(left<=right) continue;
            float u0=(x1-left)/span,u1=(x1-right)/span;
            out.vertex(m,left,y1,0).uv(u0,1).endVertex();
            out.vertex(m,left,y0,0).uv(u0,0).endVertex();
            out.vertex(m,right,y0,0).uv(u1,0).endVertex();
            out.vertex(m,right,y1,0).uv(u1,1).endVertex();
        }
        BufferUploader.drawWithShader(out.end());
    }
}
