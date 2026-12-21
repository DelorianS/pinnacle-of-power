package com.pinnacle.pop.client;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.trials.TrialGenerator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Air lanes are sampled from world time on the client. No mobs, chunk tickets or network updates. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class CapitalSky {
    private static final ResourceLocation WHITE = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID,"textures/fx/white.png");
    private static final ResourceLocation PLANET = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID,"textures/environment/coruscant.png");
    private static final ResourceLocation NABOO_PLANET = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID,"textures/environment/naboo.png");
    private static final ResourceLocation CLOUDS = Bespin.WORLD.withPath("textures/environment/bespin_clouds.png");
    private static final ResourceLocation MIST = Bespin.WORLD.withPath("textures/environment/bespin_mist.png");
    private static final int[] PAINT = {0xB8BCC2,0xAF4737,0xC49436,0x51778B,0x8F9290,0xE3D5BB};
    private static final Vec3[] STARS = new Vec3[1450];

    static {
        var random = new java.util.Random(0xc0115ca7L);
        for (int i=0; i<STARS.length; i++) {
            double y = random.nextDouble()*2-1, angle = random.nextDouble()*Math.PI*2;
            double r = Math.sqrt(1-y*y);
            STARS[i] = new Vec3(r*Math.cos(angle),y,r*Math.sin(angle));
        }
    }

    @SubscribeEvent
    public static void view(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES
                && event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var world = mc.level.dimension().location();
        boolean aboard=world.equals(com.pinnacle.pop.fleet.FleetCommand.DECK);
        if(aboard) {
            if(FleetScreen.coversDeck()) return;
            if(event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)
                holograms(event,mc.renderBuffers().bufferSource());
            else DeckView.render(event,mc.renderBuffers().bufferSource());
            return;
        }
        boolean orbit = world.equals(Coruscant.ORBIT) || world.equals(Naboo.ORBIT) || world.equals(com.pinnacle.pop.geonosis.Geonosis.ORBIT)
                || world.equals(com.pinnacle.pop.kessel.Kessel.ORBIT)
                || world.equals(com.pinnacle.pop.mandalore.Mandalore.ORBIT) || TrialGenerator.ORBITS.containsValue(world);
        boolean bespin = world.equals(Bespin.WORLD);
        if (!orbit && !bespin && !world.equals(Coruscant.CITY)) return;
        // Complementary treats custom worlds like the Overworld. Composite the orbital sky
        // after its cloud pass, retaining depth testing so the ship remains in front.
        if (orbit != (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL)) return;
        var buffers = mc.renderBuffers().bufferSource();
        if (orbit) {
            float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
            try {
                RenderSystem.setShaderFogStart(Float.MAX_VALUE);
                RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
                orbit(event, buffers, mc.gameRenderer.getDepthFar());
            } finally {
                RenderSystem.setShaderFogStart(fogStart);
                RenderSystem.setShaderFogEnd(fogEnd);
            }
            return;
        }

        var ps = event.getPoseStack();
        var cam = event.getCamera().getPosition();
        double time = mc.level.getGameTime() + (double)event.getPartialTick();
        int range = Math.min(196, mc.options.getEffectiveRenderDistance()*16);
        if (bespin) {
            float far = mc.gameRenderer.getDepthFar();
            cloudLayer(buffers,ps.last().pose(),cam,time,far,CLOUDS,151,540,.032);
            cloudLayer(buffers,ps.last().pose(),cam,time,far,MIST,183,360,.061);
        }
        var type = RenderType.entityTranslucentEmissive(WHITE);
        var out = buffers.getBuffer(type);
        if (bespin) {
            rimTraffic(ps,out,cam,time,range);
        } else {
            lanes(ps,out,event.getFrustum(),cam,time,range,true);
            lanes(ps,out,event.getFrustum(),cam,time,range,false);
        }
        buffers.endBatch(type);
    }

    // Two independently drifting, seamless cloud decks below the promenades. Draw before
    // translucent glass so the same sky is visible from both the galleries and the docks.
    private static void cloudLayer(MultiBufferSource.BufferSource buffers, Matrix4f pose, Vec3 cam,
            double time, float far, ResourceLocation texture, int height, int period, double drift) {
        float y = (float)(height-cam.y);
        if (Math.abs(y) >= far) return;
        float u = (float)(((cam.x+drift*time)/period)%1);
        float v = (float)((cam.z/period)%1);
        var type = RenderType.entityTranslucentEmissive(texture);
        var out = buffers.getBuffer(type);
        // Fog is evaluated per vertex. Subdivide so the horizon can fade without
        // fogging the whole cloud bank directly below the camera.
        float step = far/16;
        for (int i=-16; i<16; i++) for (int j=-16; j<16; j++) {
            float x = step*i, z = step*j, right = step*(i+1), end = step*(j+1);
            vertex(out,pose,x,y,z,u+x/period,v+z/period,0xffffff);
            vertex(out,pose,x,y,end,u+x/period,v+end/period,0xffffff);
            vertex(out,pose,right,y,end,u+right/period,v+end/period,0xffffff);
            vertex(out,pose,right,y,z,u+right/period,v+z/period,0xffffff);
        }
        buffers.endBatch(type);
    }

    private static void rimTraffic(PoseStack ps, VertexConsumer out, Vec3 cam, double time, int range) {
        double radius = Math.hypot(cam.x,cam.z);
        for (int lane=0; lane<3; lane++) {
            int orbit = 527+lane*32;
            if (Math.abs(radius-orbit)>range) continue;
            int count = 44-lane*7, sign = lane==1 ? -1 : 1;
            for (int i=0; i<count; i++) {
                double angle = i*Math.PI*2/count + sign*time*(.32+.06*lane)/orbit;
                double x = orbit*Math.cos(angle)-cam.x, z = orbit*Math.sin(angle)-cam.z;
                double y = 239+lane*12+2*Math.sin(angle*8)-cam.y;
                double distance = x*x+y*y+z*z;
                if (distance>range*range || distance<4) continue;
                ps.pushPose();
                ps.translate(x,y,z);
                ps.mulPose(Axis.YP.rotation((float)-angle+(sign<0 ? Mth.PI : 0)));
                float size = (i%4==0 ? 1.3f : .8f)*Math.min(1,(range-(float)Math.sqrt(distance))*.055f);
                ps.scale(size,size,size);
                taxi(out,ps.last().pose(),lane*53+i,distance<6400);
                ps.popPose();
            }
        }
    }

    private static void holograms(RenderLevelStageEvent e, MultiBufferSource.BufferSource buffers) {
        var cam=e.getCamera().getPosition();
        double cx=Math.rint(cam.x/1024)*1024+.5, base=Math.rint(cam.z/1024)*1024+.5;
        var ps=e.getPoseStack();
        float t=Minecraft.getInstance().player.tickCount+e.getPartialTick();
        // Leave the helm sightline clear. The landing table projects the craft it dispatches.
        double tableX=cx+9, tableZ=base-6.5;
        if(cam.distanceToSqr(tableX,112,tableZ)<24*24 &&
                e.getFrustum().isVisible(new AABB(tableX-1.6,111,tableZ-1.6,tableX+1.6,113,tableZ+1.6))) {
            ps.pushPose();
            ps.translate(tableX-cam.x,111.4+.06*Mth.sin(t*.08f)-cam.y,tableZ-cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(t*.63f));
            ps.scale(.18f,.18f,.18f);
            TroopTransportRenderer.project(ps,buffers);
            ps.popPose();
        }
        for(int z:new int[]{-35,112,343}) {
            double y=z==-35?112.45:z==112?100.5:99.45;
            if(cam.distanceToSqr(cx,y,base+z)>52*52) continue;
            float r=z==112?.018f:.011f;
            // Enclose the rotating 500-block hull, including its pitch and bob.
            double size=300*r+.15;
            if(!e.getFrustum().isVisible(new AABB(cx-size,y-size,base+z-size,cx+size,y+size,base+z+size))) continue;
            ps.pushPose();
            ps.translate(cx-cam.x,y-cam.y+.12*Mth.sin(t*.047f),base+z-cam.z);
            ps.mulPose(Axis.YP.rotationDegrees(t*.52f));
            ps.mulPose(Axis.XP.rotationDegrees(12));
            ps.scale(r,r,r);
            if(DeckView.providence()) ProvidenceHull.project(ps,buffers,t);
            else VenatorHull.project(ps,buffers,t);
            ps.popPose();
        }
    }

    private static void orbit(RenderLevelStageEvent event, MultiBufferSource.BufferSource buffers, float far) {
        // Forge supplies the projection stack at AFTER_LEVEL. Rebuild only the view rotation.
        var ps = new PoseStack();
        // Leave the full normal render distance in front of the planet for orbital builds.
        var stars = RenderType.entityTranslucentEmissive(WHITE);
        float distance = far * .92f;
        ps.pushPose();
        ps.scale(distance,distance,distance);
        var sky = buffers.getBuffer(stars);
        var backdrop = ps.last().pose();
        vertex(sky,backdrop,-8,4,-1,0,0,0x050718);
        vertex(sky,backdrop,-8,-4,-1,0,1,0x01020a);
        vertex(sky,backdrop,8,-4,-1,1,1,0x020416);
        vertex(sky,backdrop,8,4,-1,1,0,0x050718);
        ps.popPose();
        buffers.endBatch(stars);
        // In 1.20.1 Camera looks along local +Z. The render projection looks down -Z.
        ps.mulPose(Axis.YP.rotationDegrees(180));
        ps.mulPose(new org.joml.Quaternionf(event.getCamera().rotation()).conjugate());
        starfield(event, ps.last().pose(), buffers.getBuffer(stars), distance*.90f);
        buffers.endBatch(stars);

        ResourceLocation dim = Minecraft.getInstance().level.dimension().location();
        var texture = dim.equals(Naboo.ORBIT) ? NABOO_PLANET : PLANET;
        if (TrialGenerator.ORBITS.containsValue(dim) || dim.equals(com.pinnacle.pop.geonosis.Geonosis.ORBIT)
                || dim.equals(com.pinnacle.pop.kessel.Kessel.ORBIT)
                || dim.equals(com.pinnacle.pop.mandalore.Mandalore.ORBIT))
            texture = dim.withPath("textures/environment/" + dim.getPath().replace("_orbit", "") + ".png");
        var type = RenderType.entityTranslucentEmissive(texture);
        if(type==null) return;
        var out = buffers.getBuffer(type);
        // A sky object follows the observer. Grow the disc during atmospheric descent.
        float depth = far * .40f;
        float radius = depth*Mth.clamp(1.05f - ((float)event.getCamera().getPosition().y-48)/270, .35f,1.35f);
        var mat = ps.last().pose();
        vertex(out,mat,-radius,-depth,-radius,0,0,0xFFFFFF);
        vertex(out,mat,-radius,-depth,radius,0,1,0xFFFFFF);
        vertex(out,mat,radius,-depth,radius,1,1,0xFFFFFF);
        vertex(out,mat,radius,-depth,-radius,1,0,0xFFFFFF);
        buffers.endBatch(type);
    }

    private static void starfield(RenderLevelStageEvent event, Matrix4f mat, VertexConsumer out, float depth) {
        var rot = event.getCamera().rotation();
        var right = new Vector3f(-1,0,0).rotate(rot);
        var up = new Vector3f(0,1,0).rotate(rot);
        var forward = new Vector3f(0,0,1).rotate(rot);
        for (int i=0; i<STARS.length; i++) {
            Vec3 s = STARS[i];
            if (forward.dot((float)s.x,(float)s.y,(float)s.z) <= 0) continue;
            int color = i%17==0 ? 0xfff3dc : i%4==0 ? 0xb4d3ff : 0x7786ad;
            float size = depth*(i%17==0 ? .0022f : .00115f);
            float x = depth*(float)s.x, y = depth*(float)s.y, z = depth*(float)s.z;
            for (int j=0; j<4; j++) {
                float dx = j<2 ? -size : size, dy = j==0 || j==3 ? size : -size;
                vertex(out,mat,x+right.x*dx+up.x*dy,y+right.y*dx+up.y*dy,z+right.z*dx+up.z*dy,
                        j<2 ? 0 : 1,dy>0 ? 0 : 1,color);
            }
        }
    }

    private static void lanes(PoseStack ps, VertexConsumer out, Frustum frustum, Vec3 cam, double time, int range, boolean east) {
        double along = east ? cam.x : cam.z, across = east ? cam.z : cam.x;
        for (int road = Math.floorDiv(Mth.floor(across)-range-24,48); road*48+24 < across+range; road++) {
            for (int i = 0; i < AirLane.COUNT; i++) {
                var lane = AirLane.of(road,i,east);
                if (lane == null) continue;
                int sign = lane.sign();
                double dy = lane.height()-cam.y, cross = lane.across()-across;
                double distanceSq = dy*dy + cross*cross;
                if (distanceSq >= range*range) continue;
                long first = lane.first(along,time,range);
                for (long n = first; n <= first + 2*range/lane.spacing() + 3; n++) {
                    int id = lane.id(n);
                    double dx = lane.along(n,time) - along;
                    double d2 = distanceSq+dx*dx;
                    if (d2 > range*range || d2 < 2) continue;
                    double y = dy+.32*Math.sin(time*.052+id);
                    // Reject off-screen traffic before building and sorting its translucent quads.
                    double x = east ? dx : cross, z = east ? cross : dx;
                    double wx=cam.x+x, wy=cam.y+y, wz=cam.z+z;
                    if (!frustum.isVisible(new AABB(wx-5,wy-2,wz-5,wx+5,wy+2,wz+5))) continue;
                    ps.pushPose();
                    ps.translate(x,y,z);
                    ps.mulPose(Axis.YP.rotationDegrees(east ? sign*90 : sign==1 ? 0 : 180));
                    float size = id%5==0 ? 1.21f : .85f;
                    size *= Math.min(1,(range-(float)Math.sqrt(d2))*.055f);
                    ps.scale(size,size,size);
                    taxi(out,ps.last().pose(),id,d2<6800);
                    ps.popPose();
                }
            }
        }
    }

    private static void taxi(VertexConsumer out, Matrix4f pose, int id, boolean near) {
        int color = PAINT[id%PAINT.length];
        boolean liner = id%5==0;
        float tail = liner ? -3.3f : -1.8f;
        box(out,pose,-.82f,.82f,-.32f,.23f,tail,1.65f,color);
        box(out,pose,-.55f,.55f,.23f,liner ? 1.05f : .69f,tail+.38f,.83f,0x263442);
        box(out,pose,-.59f,.59f,-.22f,.12f,1.65f,2.3f,color);
        box(out,pose,-.7f,.7f,-.14f,.10f,tail-.13f,tail,0x73EBFF);
        if (near) {
            for (int side=-1;side<=1;side+=2) {
                float x = .81f*side;
                box(out,pose,x-.23f,x+.23f,-.24f,.19f,tail-.26f,tail+1.36f,0x343944);
                box(out,pose,x-.17f,x+.17f,-.14f,.1f,tail-.40f,tail-.26f,0xFF8A43);
                box(out,pose,x*.54f-.10f,x*.54f+.10f,-.05f,.08f,2.3f,2.34f,0xFFFFEC);
                if (liner) for (int k=0; k<6; k++) {
                    float s = side*.55f;
                    box(out,pose,s-.024f,s+.024f,.48f,.82f,k*.58f-2.75f,k*.58f-2.39f,0xFFD58B);
                }
            }
        }
    }

    private static void box(VertexConsumer v, Matrix4f m, float l, float r, float d, float u,
                            float back, float front, int color) {
        int dark = (color & 0xFEFEFE) >> 1;
        int side = dark + ((color & 0xFCFCFC) >> 2);
        vertex(v,m,l,u,back,0,0,color); vertex(v,m,l,u,front,0,1,color);
        vertex(v,m,r,u,front,1,1,color); vertex(v,m,r,u,back,1,0,color);
        vertex(v,m,l,d,back,0,0,dark); vertex(v,m,r,d,back,0,1,dark);
        vertex(v,m,r,d,front,1,1,dark); vertex(v,m,l,d,front,1,0,dark);
        vertex(v,m,l,u,front,0,0,color); vertex(v,m,l,d,front,0,1,color);
        vertex(v,m,r,d,front,1,1,color); vertex(v,m,r,u,front,1,0,color);
        vertex(v,m,l,u,back,0,0,color); vertex(v,m,r,u,back,0,1,color);
        vertex(v,m,r,d,back,1,1,color); vertex(v,m,l,d,back,1,0,color);
        vertex(v,m,l,u,back,0,0,side); vertex(v,m,l,d,back,0,1,side);
        vertex(v,m,l,d,front,1,1,side); vertex(v,m,l,u,front,1,0,side);
        vertex(v,m,r,u,back,0,0,side); vertex(v,m,r,u,front,0,1,side);
        vertex(v,m,r,d,front,1,1,side); vertex(v,m,r,d,back,1,0,side);
    }

    static void vertex(VertexConsumer v, Matrix4f m, float x, float y, float z, float s, float t, int rgb) {
        v.vertex(m,x,y,z).color(rgb>>16 & 255,rgb>>8 & 255,rgb & 255,255).uv(s,t)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0,1,0).endVertex();
    }

    private static String lastDistrict;
    private static int nextNotice;

    @SubscribeEvent
    public static void ambience(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        var p = mc.player;
        UnderworldAudio.update(mc);
        var dim = p != null ? p.level().dimension().location() : null;
        boolean onCoruscant = Coruscant.CITY.equals(dim);
        boolean onBespin = Bespin.WORLD.equals(dim);
        boolean onNaboo = Naboo.WORLD.equals(dim);
        boolean onTatooine = TatooineTowns.WORLD.equals(dim);
        if (p == null || (!onCoruscant && !onBespin && !onNaboo && !onTatooine)) {
            lastDistrict = null;
            nextNotice = 0;
            SpeederHum.silence();
            return;
        }
        if (mc.isPaused()) return;
        if (onCoruscant) SpeederHum.update(mc);
        else SpeederHum.silence();
        if (p.tickCount%20 != 0) return;
        String district = onTatooine
                ? "tatooine.pinnacleofpower." + TatooineTowns.districtName(p.getBlockX(),p.getBlockZ())
                : onBespin ? "bespin.pinnacleofpower." + Bespin.district(p.getBlockX(),p.getBlockY(),p.getBlockZ())
                : onNaboo ? "naboo.pinnacleofpower." + Naboo.districtName(p.getBlockX(),p.getBlockY(),p.getBlockZ())
                : "city.pinnacleofpower." + Coruscant.districtName(p.getBlockX(),p.getBlockY(),p.getBlockZ());
        if (!district.equals(lastDistrict) && p.tickCount >= nextNotice) {
            lastDistrict = district;
            nextNotice = p.tickCount+120;
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable(district)
                    .withStyle(net.minecraft.ChatFormatting.GOLD),true);
        }
        if (onCoruscant && p.tickCount%180==0) {
            mc.level.playLocalSound(p.getX(),p.getY(),p.getZ(), SoundEvents.BEACON_AMBIENT,
                    SoundSource.AMBIENT,.18f,p.getY()<45 ? .55f : .84f,false);
        }
    }

    private CapitalSky() {}
}
