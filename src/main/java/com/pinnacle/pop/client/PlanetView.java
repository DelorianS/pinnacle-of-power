package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.pinnacle.pop.Config;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.SurfaceScan;
import com.pinnacle.pop.space.OrbitalTerrain;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.FogType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.io.IOException;
import java.util.Arrays;

@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class PlanetView {
    private static ShaderInstance shader;
    private static SurfaceScan scan;
    private static OrbitalTerrain previous;
    private static boolean inOrbit,drawn;
    private static int idle;
    private static long entered;
    private static boolean launching;
    private static final float RADIUS=3750;

    @Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
    public static class Registration {
        @SubscribeEvent public static void shaders(RegisterShadersEvent e) throws IOException {
            e.registerShader(new ShaderInstance(e.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath("pinnacleofpower","planet"),DefaultVertexFormat.POSITION_COLOR),s->shader=s);
        }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        previous=null;
        drawn=false;
        scan=null;
        PlanetMesh.reset();
    }

    @SubscribeEvent public static void idle(TickEvent.ClientTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || previous==null || PlanetMesh.buffer()==null || ++idle<120) return;
        // A dimension switch takes several ticks. Keep the mesh through it and release after docking.
        PlanetMesh.reset();
        idle=0;
        drawn=false;
        scan=null;
    }

    static boolean visible(ResourceLocation world) {
        return drawn && previous!=null && (inOrbit ? previous.orbit : previous.world).equals(world);
    }

    /** Opaque fog at the edge of a short vanilla view distance hides both layers with a grey square. */
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void fog(ViewportEvent.RenderFog e) {
        var mc=Minecraft.getInstance();
        if(e.getMode()!=FogRenderer.FogMode.FOG_TERRAIN || mc.player==null || mc.level==null
                || !visible(mc.level.dimension().location()) || !Config.FLIGHT_TRANSITIONS.get()
                || !(mc.player.getVehicle() instanceof Starship) || e.getCamera().getFluidInCamera()!=FogType.NONE
                || mc.player.hasEffect(MobEffects.BLINDNESS) || mc.player.hasEffect(MobEffects.DARKNESS)) return;
        float height=(float)e.getCamera().getPosition().y-previous.datum;
        float blend=smooth(45,105,height);
        if(blend<=0) return;
        float far=e.getFarPlaneDistance();
        e.setFarPlaneDistance(Mth.lerp(blend,far,Math.max(far,height+340)));
        e.setCanceled(true);
    }

    static void depart() { scan=null; }

    public static void receive(SurfaceScan message) {
        var mc=Minecraft.getInstance();
        var t=OrbitalTerrain.of(message.world());
        if(mc.level==null || t==null || !mc.level.dimension().location().equals(t.orbit)) return;
        if(scan==null || !scan.world().equals(message.world()) || !scan.arrival().equals(message.arrival())
                || scan.fixed()!=message.fixed() || !scan.pier().equals(message.pier())
                || !Arrays.equals(scan.pixels(),message.pixels())) scan=message;
    }

    private static float smooth(float a,float b,float x) {
        float t=Mth.clamp((x-a)/(b-a),0,1);
        return t*t*(3-2*t);
    }

    static void render(RenderLevelStageEvent e,OrbitalTerrain planet,boolean orbit) {
        var mc=Minecraft.getInstance();
        drawn=false;
        if(shader==null || mc.player==null) return;
        var cam=e.getCamera().getPosition();
        var ship=mc.player.getVehicle() instanceof Starship craft ? craft : null;
        long now=Util.getMillis();
        if(previous!=planet || inOrbit!=orbit) {
            if(previous!=planet && scan!=null && !planet.world.equals(scan.world())) scan=null;
            launching=previous==planet && orbit && !inOrbit && ship!=null;
            entered=now;
            previous=planet;
            inOrbit=orbit;
        }
        float elapsed=(now-entered)/1000f;
        if(!orbit && (ship==null || !Config.FLIGHT_TRANSITIONS.get())) return;
        double x=cam.x,z=cam.z;
        double focusX=x,focusZ=z;
        float eye=(float)cam.y;
        float air=0;
        if(orbit) {
            var center=ship==null ? cam : ship.getPosition(e.getPartialTick());
            float above=Mth.clamp((float)center.y-48,0,232);
            float climb=launching ? smooth(.05f,2.8f,elapsed) : 1;
            above*=climb;
            float lock=climb*(1-smooth(34,110,above));
            boolean fixed=scan!=null && scan.fixed() && (ship!=null || TransitView.crossing());
            if(fixed) {
                // Bake the destination early, even if the orbital coordinate is kilometres away.
                focusX=scan.arrival().getX()+.5;
                focusZ=scan.arrival().getZ()+.5;
                double dx=center.x-focusX,dz=center.z-focusZ;
                double span=Math.min(1,450/Math.max(1,Math.hypot(dx,dz)));
                x=focusX+(cam.x-center.x)+dx*span*(1-lock);
                z=focusZ+(cam.z-center.z)+dz*span*(1-lock);
            }
            float entry=Mth.lerp(climb,planet.entry()+80,scan!=null ? scan.arrival().getY() : planet.entry());
            // The derivative approaches normal block-scale descent at the boundary.
            eye=entry+(float)(cam.y-center.y)+above+RADIUS*above*above*(.000030f+.0000004f*above);
            air=smooth(2,82,above);
        }
        float opacity=orbit ? 1 : Math.max(1-smooth(.4f,2.4f,elapsed),smooth(26,106,eye-planet.datum));
        if(opacity<=0) return;
        idle=0;
        if(!PlanetMesh.prepare(planet,focusX,focusZ,scan)) return;
        float radius=RADIUS/(.13f+.87f*smooth(60,460,eye-planet.datum));
        var matrix=new Matrix4f().rotateY(Mth.PI).rotate(new Quaternionf(e.getCamera().rotation()).conjugate());
        shader.safeGetUniform("Observer").set((float)(x-PlanetMesh.x()),eye,(float)(z-PlanetMesh.z()),radius);
        shader.safeGetUniform("Flight").set(air,opacity,mc.gameRenderer.getDepthFar(),orbit?1f:0f);
        shader.safeGetUniform("Atmosphere").set((planet.air>>16)/255f,(planet.air>>8&255)/255f,(planet.air&255)/255f,planet.clouds);
        shader.safeGetUniform("Surface").set((float)planet.datum,planet==OrbitalTerrain.CITY?1f:0f,
                planet==OrbitalTerrain.CLOUDS?1f:0f,(mc.level.getGameTime()%240000L+e.getPartialTick())/20f);
        shader.safeGetUniform("Origin").set((float)PlanetMesh.x(),(float)PlanetMesh.z());
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        try {
            var buffer=PlanetMesh.buffer();
            buffer.bind();
            buffer.drawWithShader(matrix,RenderSystem.getProjectionMatrix(),shader);
            drawn=true;
            if(orbit && ship!=null && scan!=null && !scan.pier().equals(BlockPos.ZERO)) {
                // Use the same baked pier that covers construction on first landfall. Keep it
                // in front of the curved terrain even with the minimum vanilla view distance.
                var pier=scan.pier();
                double dx=pier.getX()+.5-x,dz=pier.getZ()+.5-z;
                float dy=pier.getY()-eye;
                float range=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
                if(range<490) {
                    float scale=Math.min(1,mc.gameRenderer.getDepthFar()*.30f/(range+120));
                    matrix.scale(scale).translate((float)dx,dy,(float)dz);
                    LandingMesh.draw(false,matrix,.86f,planet.world,false,1-smooth(105,490,range));
                }
            }
        } finally {
            VertexBuffer.unbind();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }
}
