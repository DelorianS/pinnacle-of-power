package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.city.NightTrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.util.Locale;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class NightTrainRenderer extends EntityRenderer<NightTrain> {
    static final ResourceLocation MODEL=ResourceLocation.fromNamespaceAndPath("pinnacleofpower","entity/night_train");
    private static final ResourceLocation FONT=ResourceLocation.fromNamespaceAndPath("pinnacleofpower","metro");
    private static final String[] PAIRS={"CH","AE","EO","KH","NG","OO","SH","TH"};

    static Component script(String label) {
        String text=label.toUpperCase(Locale.ROOT);
        for (int i=0;i<PAIRS.length;i++) text=text.replace(PAIRS[i],Character.toString(0xe100+i));
        return Component.literal(text).withStyle(style -> style.withFont(FONT));
    }

    public NightTrainRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
    @Override public ResourceLocation getTextureLocation(NightTrain train) { return TextureAtlas.LOCATION_BLOCKS; }

    @SubscribeEvent public static void passingTrain(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof NightTrain train)
            Minecraft.getInstance().getSoundManager().play(new RailSound(train));
    }

    /** A single spatial loop per train, fading to a low idle during boarding. */
    private static final class RailSound extends AbstractTickableSoundInstance {
        private final NightTrain train;
        RailSound(NightTrain train) {
            super(SoundEvents.MINECART_RIDING,SoundSource.BLOCKS,RandomSource.create());
            this.train=train;
            looping=true;
            volume=.03f;
            x=train.getX(); y=train.getY(); z=train.getZ();
        }

        @Override public void tick() {
            if (train.isRemoved() || Minecraft.getInstance().level!=train.level()) {
                stop();
                return;
            }
            x=train.getX(); y=train.getY(); z=train.getZ();
            int tick=train.current().tick();
            float speed=Mth.clamp((tick-NightTrain.DWELL)/(float)(NightTrain.LEG-NightTrain.DWELL),0,1);
            float power=4*speed*(1-speed);
            volume=.025f+.3f*power;
            pitch=.62f+.62f*power;
        }
    }

    @Override public void render(NightTrain train,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var model=Minecraft.getInstance().getModelManager().getModel(MODEL);
        var out=buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        pose.pushPose();
        pose.translate(-6,-6,-6);
        pose.scale(12,12,12);
        int cabin=LightTexture.pack(Math.max(10,LightTexture.block(light)),LightTexture.sky(light));
        var run=train.current();
        float time=run.tick()+partial;
        float door=Mth.clamp(Math.min(time,NightTrain.DWELL-time)/11,0,1);
        float slide=.63f*door*door*(3-2*door)/12;
        int platform=train.getZ()<23 ? 2 : 4;
        for (var quad:model.getQuads(null,null,RandomSource.create(0))) {
            int group=quad.getTintIndex();
            // Only open doors facing the platform. The opposite track may still be live.
            boolean moving=slide>0 && (group==platform || group==platform+1);
            if (moving) {
                pose.pushPose();
                pose.translate(group==platform ? -slide : slide,0,0);
            }
            out.putBulkData(pose.last(),quad,1,1,1,group==1?LightTexture.FULL_BRIGHT:cabin,OverlayTexture.NO_OVERLAY);
            if (moving) pose.popPose();
        }
        pose.popPose();
        String board=run.boarding() ? "BOARD  •  "+run.next()+"   "+((NightTrain.DWELL-run.tick()+19)/20)+"s" : "NEXT  /  "+run.next();
        for (int side:new int[]{-1,1}) {
            if (Minecraft.getInstance().player.getVehicle()==train) {
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(side*90));
                for (double x:new double[]{-5.4,-1.8,1.8,5.4})
                    sign(pose,buffers,0,2.82,x+.12,1,.018f,run.next(),0xFFACFBFF,1.96f);
                pose.popPose();
            }
            sign(pose,buffers,0,2.86,side*1.37,side,.017f,board,run.boarding()?0xFFFFDC75:0xFF96F8FF,3.1f);
            for (int end:new int[]{-1,1})
                sign(pose,buffers,7.2*end,2.86,side*1.37,side,.018f,"Night Line   /   0"+(run.to()+1),0xFF9EF6FF,3.1f);
        }
    }

    private static void sign(PoseStack pose,MultiBufferSource buffers,double x,double y,double z,int side,float scale,String label,int color,float maxWidth) {
        var text=script(label);
        var font=Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(x,y,z);
        if (side<0) pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(Math.min(scale,maxWidth/font.width(text)),-scale,scale);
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
        int mid=event.getWindow().getGuiScaledWidth()/2, height=event.getWindow().getGuiScaledHeight();
        // Reserve the area above the hotbar for the Force gauge and keep the crosshair clear.
        int top=height>=302 ? height-135 : height/2-48;
        int half=Math.min(mid-4,155);
        g.fillGradient(mid-half,top,mid+half,top+28,0xEB081422,0xD0051320);
        g.fill(mid-half,top,mid+half,top+1,0xFF62DDE8);
        var title=script(stop.name);
        if (mc.font.width(title)>half*2-115) title=script("Line 0"+(index+1));
        g.drawCenteredString(mc.font,title.copy().append(Component.literal("   •   Right-click center car")
                .withStyle(s->s.withFont(net.minecraft.network.chat.Style.DEFAULT_FONT))),mid,top+4,0xFFFFD38A);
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
                sign(pose,buffers,x+.5,-52.5,20.04,1,.072f,stop.name,0xFFFFFFC1,6.65f);
            if (eye.z<26) {
                sign(pose,buffers,x+.5,-52.32,25.95,-1,.041f,"NIGHT LINE   /   "+stop.name,0xFFB2F8FF,9.6f);
                String east=stop.ordinal()==4 ? "" : "← "+NightLine.STOPS[stop.ordinal()+1].name;
                String west=stop.ordinal()==0 ? "" : NightLine.STOPS[stop.ordinal()-1].name+" →";
                sign(pose,buffers,x+.5,-52.73,25.95,-1,.035f,east+"      "+west,0xFFFFD782,9.6f);
            }
        }
        pose.popPose();
        buffers.endBatch();
    }
}
