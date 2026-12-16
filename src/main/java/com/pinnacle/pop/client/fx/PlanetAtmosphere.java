package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/** Air, light and sound for Tatooine, Hoth and Endor. Entirely client side, so it also covers terrain explored long ago. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID, value=Dist.CLIENT)
public final class PlanetAtmosphere {
    private enum World {
        TATOOINE("tatooine","dune_wind","dune_song",.93f,.76f,.53f,.42f),
        HOTH("hot","ice_wind","ice_crack",.84f,.91f,.98f,.45f),
        ENDOR("endor","forest_air","trunk_knock",.58f,.72f,.64f,.38f);

        final ResourceLocation id;
        final SoundEvent bed, call;
        final float red, green, blue, tint;

        World(String id, String bed, String call, float red, float green, float blue, float tint) {
            this.id = ResourceLocation.fromNamespaceAndPath("swplanets",id);
            this.bed = event(bed);
            this.call = event(call);
            this.red = red; this.green = green; this.blue = blue; this.tint = tint;
        }

        // Played only on the client, so no registry entry is needed.
        private static SoundEvent event(String name) {
            return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,name));
        }

        static World of(ClientLevel level) {
            if (level != null) for (World w : values()) if (level.dimension().location().equals(w.id)) return w;
            return null;
        }
    }

    private static final DustParticleOptions SAND = new DustParticleOptions(new Vector3f(.87f,.74f,.49f),1.1f);
    /** 0 in a cave, 1 under open sky. Eased so doorways and tree cover do not switch the weather off. */
    private static float exposure;
    private static Wind wind;
    private static int nextCall = 500;

    /** Slow irregular gusts shared by particles, fog and wind volume. Between 0 and 1. */
    private static float gust(double time) {
        double t = time%240000;
        return (float)Mth.clamp(.42+.34*Math.sin(t*.0131)+.22*Math.sin(t*.0317+1.7)+.14*Math.sin(t*.0733+4),0,1);
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        World world = World.of(mc.level);
        if (world == null || mc.player == null) { exposure = 0; wind = null; return; }
        var level = mc.level;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        float sky = level.getBrightness(LightLayer.SKY,BlockPos.containing(eye))/15f;
        exposure += (Mth.clamp((sky-.15f)/.6f,0,1)-exposure)*.06f;

        if (wind == null || wind.world != world || wind.isStopped()
                || wind.age > 40 && exposure > .1f && !mc.getSoundManager().isActive(wind)) {
            wind = new Wind(world);
            mc.getSoundManager().play(wind);
        }
        if (--nextCall <= 0) {
            nextCall = 900+level.random.nextInt(1500);
            if (exposure > .5f) {
                double a = level.random.nextDouble()*Math.PI*2;
                level.playLocalSound(eye.x+Math.cos(a)*13,eye.y+2,eye.z+Math.sin(a)*13,world.call,SoundSource.AMBIENT,
                        .55f,.88f+level.random.nextFloat()*.24f,false);
            }
        }
        float amount = switch (mc.options.particles().get()) { case ALL -> 1; case DECREASED -> .45f; case MINIMAL -> 0; };
        if (amount > 0 && exposure > .2f) drift(mc,level,world,eye,amount*exposure);
    }

    private static void drift(Minecraft mc, ClientLevel level, World world, Vec3 eye, float amount) {
        var r = level.random;
        float gust = gust(level.getGameTime());
        float rate = amount*(switch (world) { case TATOOINE -> .4f+4.5f*gust; case HOTH -> 1.4f+6*gust; case ENDOR -> .9f; });
        for (int i=(int)rate+(r.nextFloat() < rate%1 ? 1 : 0); i>0; i--) {
            double x = eye.x+r.nextDouble()*30-15, z = eye.z+r.nextDouble()*30-15;
            int floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,Mth.floor(x),Mth.floor(z));
            if (Math.abs(floor-eye.y) > 14) continue;
            switch (world) {
                // Sand snakes along the ground. Only strong gusts lift it to eye level.
                case TATOOINE -> blow(mc,SAND,x-4,floor+.1+r.nextDouble()*r.nextDouble()*(.8+3*gust),z-2.4,
                        .16+.42*gust,.01,.09+.24*gust,26);
                case HOTH -> blow(mc,ParticleTypes.SNOWFLAKE,x+4,floor+.2+r.nextDouble()*(1.5+5*gust),z-3,
                        -.12-.38*gust,-.01,.1+.26*gust,34);
                case ENDOR -> {
                    if (level.getSkyDarken(1) > .5f) level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR,x,floor+1+r.nextDouble()*7,z,0,0,0);
                }
            }
        }
    }

    private static void blow(Minecraft mc, ParticleOptions type, double x, double y, double z,
                             double vx, double vy, double vz, int life) {
        Particle p = mc.particleEngine.createParticle(type,x,y,z,0,0,0);
        if (p == null) return;
        p.setParticleSpeed(vx,vy,vz);
        p.setLifetime(life);
    }

    private static World visible(Camera camera) {
        if (camera.getFluidInCamera() != FogType.NONE || camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return null;
        return World.of(Minecraft.getInstance().level);
    }

    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor e) {
        World w = visible(e.getCamera());
        if (w == null) return;
        float light = .08f+.92f*Minecraft.getInstance().level.getSkyDarken((float)e.getPartialTick());
        float mix = w.tint*exposure;
        e.setRed(Mth.lerp(mix,e.getRed(),w.red*light));
        e.setGreen(Mth.lerp(mix,e.getGreen(),w.green*light));
        e.setBlue(Mth.lerp(mix,e.getBlue(),w.blue*light));
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog e) {
        World w = visible(e.getCamera());
        if (w == null || e.getMode() != FogRenderer.FogMode.FOG_TERRAIN || exposure < .01f) return;
        float gust = gust(Minecraft.getInstance().level.getGameTime()+e.getPartialTick());
        float haze = exposure*(switch (w) { case TATOOINE -> .18f+.22f*gust; case HOTH -> .25f+.45f*gust; case ENDOR -> .34f; });
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(),e.getFarPlaneDistance()*(.9f-.8f*haze)));
        e.setFarPlaneDistance(e.getFarPlaneDistance()*(1-.28f*haze));
        e.setCanceled(true);
    }

    /** Endor's ground mist and fireflies go through the entity pass, so shader packs keep them. */
    @SubscribeEvent public static void glow(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || visible(e.getCamera()) != World.ENDOR
                || exposure < .05f) return;
        var mc = Minecraft.getInstance();
        Vec3 cam = e.getCamera().getPosition();
        double time = mc.level.getGameTime()%24000+e.getPartialTick();
        float day = mc.level.getSkyDarken(e.getPartialTick());
        var batch = new GlowBatch(mc.renderBuffers().bufferSource(),e.getPoseStack().last().pose(),cam);
        batch.begin(true);
        int x0 = Mth.floor(cam.x/16), z0 = Mth.floor(cam.z/16);
        for (int i=x0-3; i<=x0+3; i++) for (int j=z0-3; j<=z0+3; j++) {
            int id = Math.floorMod(i*7349+j*9151,997);
            double x = i*16+id%16, z = j*16+id/16%16;
            int floor = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,Mth.floor(x),Mth.floor(z));
            if (Math.abs(floor-cam.y) > 24) continue;
            var bank = new Vec3(x+3*Math.sin(time*.004+id),floor+1.4,z+3*Math.cos(time*.005+id));
            double dist = bank.distanceTo(cam);
            float fade = exposure*(float)Math.min(Mth.clamp((dist-9)/14,0,1),Mth.clamp((52-dist)/16,0,1));
            if (fade > 0) batch.halo(bank,11,2.6f,day > .5f ? 0xA9C4B4 : 0x3F5C62,fade*.16f);
            if (day > .42f || dist > 34) continue;
            // Each swarm is a pure function of place and time: nothing to spawn, track or send.
            for (int k=0; k<5; k++) {
                double s = id*.37+k*2.4, t = time*.021;
                float pulse = (float)Math.pow(Math.max(0,Math.sin(time*.055+s*3)),3);
                if (pulse < .05f) continue;
                var fly = new Vec3(x+5*Math.sin(t*.7+s)+2*Math.sin(t*1.9+s*2),floor+1.6+1.1*Math.sin(t*1.3+s*4)+k*.35,
                        z+5*Math.cos(t*.6+s*1.3)+2*Math.cos(t*1.7+s));
                float shine = pulse*exposure*Mth.clamp((.42f-day)*6,0,1);
                batch.halo(fly,.22f,0xC8FF6E,shine*.5f);
                batch.halo(fly,.055f,0xF6FFD2,shine);
            }
        }
        batch.end();
    }

    private static final class Wind extends AbstractTickableSoundInstance {
        final World world;
        int age;

        Wind(World world) {
            super(world.bed,SoundSource.AMBIENT,SoundInstance.createUnseededRandom());
            this.world = world;
            looping = true;
            delay = 0;
            volume = .001f;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override public boolean canStartSilent() { return true; }

        @Override public void tick() {
            age++;
            var level = Minecraft.getInstance().level;
            if (wind != this || World.of(level) != world) { stop(); return; }
            float gust = gust(level.getGameTime());
            float target = exposure*(world == World.ENDOR ? .3f : .16f+.34f*gust);
            volume = Math.max(.001f,volume+(target-volume)*.05f);
            pitch = world == World.ENDOR ? 1 : .94f+.12f*gust;
        }
    }

    private PlanetAtmosphere() {}
}
