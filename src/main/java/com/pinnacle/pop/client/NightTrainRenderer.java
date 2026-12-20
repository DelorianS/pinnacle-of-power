package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.city.NightTrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class NightTrainRenderer extends EntityRenderer<NightTrain> {
    static final ResourceLocation MODEL=ResourceLocation.fromNamespaceAndPath("pinnacleofpower","entity/night_train");
    public NightTrainRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
    @Override public ResourceLocation getTextureLocation(NightTrain train) { return TextureAtlas.LOCATION_BLOCKS; }

    @Override public void render(NightTrain train,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var model=Minecraft.getInstance().getModelManager().getModel(MODEL);
        var out=buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        pose.pushPose();
        pose.translate(-6,-6,-6);
        pose.scale(12,12,12);
        int cabin=LightTexture.pack(Math.max(10,LightTexture.block(light)),LightTexture.sky(light));
        for (var quad:model.getQuads(null,null,RandomSource.create(0)))
            out.putBulkData(pose.last(),quad,1,1,1,quad.isTinted()?LightTexture.FULL_BRIGHT:cabin,OverlayTexture.NO_OVERLAY);
        pose.popPose();
        var run=train.current();
        String board=run.boarding() ? "BOARD  •  "+run.next()+"   "+((NightTrain.DWELL-run.tick()+19)/20)+"s" : "NEXT  /  "+run.next();
        for (int side:new int[]{-1,1})
            sign(pose,buffers,0,2.29,side*1.01,side,.015f,board,run.boarding()?0xFFFFDC75:0xFF96F8FF);
    }

    private static void sign(PoseStack pose,MultiBufferSource buffers,double x,double y,double z,int side,float scale,String text,int color) {
        var font=Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(x,y,z);
        if (side<0) pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(scale,-scale,scale);
        font.drawInBatch(text,-font.width(text)*.5f,-4,color,false,pose.last().pose(),buffers,
                Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    @SubscribeEvent public static void departures(RenderGuiEvent.Post event) {
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if (p==null || mc.screen!=null || p.isPassenger() || mc.options.hideGui || mc.options.renderDebug
                || !p.level().dimension().location().equals(Coruscant.CITY)
                || Math.abs(p.getY()+57)>2 || p.getZ()<18 || p.getZ()>28) return;
        int index=Math.floorDiv(p.getBlockX()+24,48);
        if (index<0 || index>=NightLine.STOPS.length || Math.abs(p.getBlockX()-48*index)>8) return;
        var stop=NightLine.STOPS[index];
        if (!p.level().getBlockState(new BlockPos(stop.x(),-58,20)).is(Coruscant.CYAN.get())) return;
        var g=event.getGuiGraphics();
        int mid=event.getWindow().getGuiScaledWidth()/2, top=event.getWindow().getGuiScaledHeight()-105;
        int half=Math.min(mid-4,155);
        g.fillGradient(mid-half,top,mid+half,top+28,0xEB081422,0xD0051320);
        g.fill(mid-half,top,mid+half,top+1,0xFF62DDE8);
        g.drawCenteredString(mc.font,stop.name+"   •   Right-click center car",mid,top+4,0xFFFFD38A);
        for (int dir:new int[]{-1,1}) {
            int target=index+dir;
            if (target<0 || target>=NightLine.STOPS.length) continue;
            int leg=dir>0 ? index : 8-index;
            int elapsed=Math.floorMod(p.level().getGameTime()-leg*NightTrain.LEG,NightTrain.INTERVAL);
            boolean now=elapsed<NightTrain.DWELL;
            String time=now ? "BOARD" : ((NightTrain.INTERVAL-elapsed+19)/20)+"s";
            String label=(dir>0 ? "E  " : "W  ")+NightLine.STOPS[target].name+"  "+time;
            g.drawCenteredString(mc.font,label,mid+(index==0 || index==4 ? 0 : dir*half/2),top+16,
                    now ? 0xFF95FFD5 : 0xFFBCD7E9);
        }
    }

    @SubscribeEvent public static void boards(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance();
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level==null ||
                !mc.level.dimension().location().equals(Coruscant.CITY)) return;
        var eye=event.getCamera().getPosition();
        if (eye.y > -38 || Math.abs(eye.z-23)>42) return;
        var pose=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-eye.x,-eye.y,-eye.z);
        for (var stop:NightLine.STOPS) {
            int x=stop.x();
            if (Math.abs(eye.x-x)>46 || !mc.level.getBlockState(new BlockPos(x,-58,20)).is(Coruscant.CYAN.get())) continue;
            if (eye.z>20)
                sign(pose,buffers,x+.5,-52.5,20.04,1,.057f,stop.name,0xFFFFFFC1);
            if (eye.z<26) {
                sign(pose,buffers,x+.5,-52.32,25.95,-1,.041f,"NIGHT LINE   /   "+stop.name,0xFFB2F8FF);
                String east=stop.ordinal()==4 ? "" : "← "+NightLine.STOPS[stop.ordinal()+1].name;
                String west=stop.ordinal()==0 ? "" : NightLine.STOPS[stop.ordinal()-1].name+" →";
                sign(pose,buffers,x+.5,-52.73,25.95,-1,.035f,east+"      "+west,0xFFFFD782);
            }
        }
        pose.popPose();
        buffers.endBatch();
    }
}
