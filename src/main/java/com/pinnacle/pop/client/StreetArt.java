package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.StreetMarks;
import com.pinnacle.pop.city.StreetFood;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Paints the lower levels of Galactic City. Mining or covering a wall removes the paint on that block. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class StreetArt {
    private static final ResourceLocation SHEET = ResourceLocation.fromNamespaceAndPath(
            PinnacleOfPower.MODID,"textures/city/graffiti.png");
    private static final float WIDTH = 640, HEIGHT = 384;
    private static final int RANGE = 60, CEILING = 34;

    /** One block of painted wall, spanning a0..a1 horizontally and y0..y1 vertically. */
    private record Patch(boolean acrossX, int sign, double plane, double a0, double a1, double y0, double y1,
                         float u0, float u1, float v0, float v1, int light) {}

    private static final List<Patch> PATCHES = new ArrayList<>();
    private static Object world;
    private static long refresh;
    private static Vec3 origin = Vec3.ZERO;

    @SubscribeEvent public static void prompt(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || mc.level == null || mc.options.hideGui
                || mc.player.getY() >= 0 || mc.player.isSpectator()
                || !Coruscant.CITY.equals(mc.level.dimension().location())) return;
        String key;
        if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Inhabitant citizen
                && citizen.kind == Species.KESH_COURIER) key = "courier";
        else if (mc.hitResult instanceof BlockHitResult block && StreetFood.cabinet(mc.level,block.getBlockPos())) key = "cabinet";
        else return;
        var hint = mc.player.getMainHandItem().isEmpty()
                ? Component.translatable("works.pinnacleofpower."+key,mc.options.keyUse.getTranslatedKeyMessage())
                : Component.translatable("works.pinnacleofpower.empty");
        int x = event.getWindow().getGuiScaledWidth()/2, y = event.getWindow().getGuiScaledHeight()/2+17;
        int half = mc.font.width(hint)/2+5;
        var g = event.getGuiGraphics();
        g.fill(x-half,y-3,x+half,y+11,0xD0091721);
        g.drawCenteredString(mc.font,hint,x,y,0xFFFFD58A);
    }

    @SubscribeEvent
    public static void view(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().location().equals(Coruscant.CITY)) {
            if (world != null) {
                PATCHES.clear();
                world = null;
            }
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        if (cam.y > CEILING) return;
        long now = mc.level.getGameTime();
        if (world != mc.level || Math.abs(now-refresh) >= 20 || origin.distanceToSqr(cam) > 64) {
            world = mc.level;
            refresh = now;
            origin = cam;
            survey(mc,cam);
        }
        if (PATCHES.isEmpty()) return;
        var type = RenderType.entityTranslucent(SHEET);
        var buffers = mc.renderBuffers().bufferSource();
        var out = buffers.getBuffer(type);
        var pose = event.getPoseStack().last();
        for (Patch p : PATCHES) {
            double gap = ((p.acrossX ? cam.x : cam.z) - p.plane)*p.sign;
            if (gap <= 0) continue;
            // Lift the paint off the wall by a little more with distance, where depth is coarser.
            double face = p.plane + p.sign*(.004+Math.min(.03,gap*.0008)) - (p.acrossX ? cam.x : cam.z);
            double side = p.acrossX ? cam.z : cam.x;
            for (int k=0; k<4; k++) {
                boolean first = k < 2, top = k == 0 || k == 3;
                double a = (first ? p.a0 : p.a1) - side, y = (top ? p.y1 : p.y0) - cam.y;
                out.vertex(pose.pose(),(float)(p.acrossX ? face : a),(float)y,(float)(p.acrossX ? a : face))
                        .color(255,255,255,255).uv(first ? p.u0 : p.u1,top ? p.v0 : p.v1)
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(p.light)
                        .normal(pose.normal(),p.acrossX ? p.sign : 0,0,p.acrossX ? 0 : p.sign).endVertex();
            }
        }
        buffers.endBatch(type);
    }

    private static void survey(Minecraft mc, Vec3 cam) {
        PATCHES.clear();
        int low = Math.floorDiv(Mth.floor(cam.x)-RANGE,48), high = Math.floorDiv(Mth.floor(cam.x)+RANGE+24,48);
        int near = Math.floorDiv(Mth.floor(cam.z)-RANGE,48), far = Math.floorDiv(Mth.floor(cam.z)+RANGE+24,48);
        for (int i=low; i<=high; i++) for (int j=near; j<=far; j++)
            for (var mark : StreetMarks.at(i,j)) {
                double x = mark.acrossX() ? mark.wall() : mark.along(), z = mark.acrossX() ? mark.along() : mark.wall();
                if (cam.distanceToSqr(x,mark.bottom(),z) < RANGE*RANGE) place(mc,mark);
            }
    }

    private static void place(Minecraft mc, StreetMarks.Mark m) {
        double left = m.along()-m.width()/2, right = left+m.width(), top = m.bottom()+m.height();
        double plane = m.wall() + (m.sign() > 0 ? 1 : 0);
        // Seen from the street, the viewer's right is +X facing a +Z wall and -Z facing a +X wall.
        boolean flip = m.acrossX() == (m.sign() > 0);
        int w = m.mural() ? 160 : 96, h = m.mural() ? 128 : 64;
        int s = m.mural() ? m.art()%4*160 : m.art()%6*96;
        int t = m.mural() ? m.art()/4*128 : 256 + m.art()/6*64;
        for (int a=Mth.floor(left); a<right; a++) for (int y=Mth.floor(m.bottom()); y<top; y++) {
            var wall = m.acrossX() ? new BlockPos(m.wall(),y,a) : new BlockPos(a,y,m.wall());
            var front = m.acrossX() ? wall.offset(m.sign(),0,0) : wall.offset(0,0,m.sign());
            if (!mc.level.isLoaded(wall) || !mc.level.isLoaded(front)
                    || !mc.level.getBlockState(wall).isSolidRender(mc.level,wall)
                    || mc.level.getBlockState(front).isSolidRender(mc.level,front)) continue;
            double a0 = Math.max(a,left), a1 = Math.min(a+1,right), y0 = Math.max(y,m.bottom()), y1 = Math.min(y+1,top);
            PATCHES.add(new Patch(m.acrossX(),m.sign(),plane,a0,a1,y0,y1,
                    u(a0,left,m.width(),flip,s,w),u(a1,left,m.width(),flip,s,w),
                    (float)(t+(top-y1)/m.height()*h)/HEIGHT,(float)(t+(top-y0)/m.height()*h)/HEIGHT,
                    LevelRenderer.getLightColor(mc.level,front)));
        }
    }

    private static float u(double a, double left, double width, boolean flip, int s, int w) {
        double f = (a-left)/width;
        return (float)(s + (flip ? 1-f : f)*w)/WIDTH;
    }

    private StreetArt() {}
}
