package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.planet.PlanetProfile;
import com.pinnacle.pop.planet.TatooineTowns;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.FluidTags;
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

/** Air, light and sound for planetary surfaces. Entirely client side, so it also covers terrain explored long ago. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID, value=Dist.CLIENT)
public final class PlanetAtmosphere {
    private static final SoundEvent TRUNK=PlanetProfile.sound("trunk_knock");
    private static final SoundEvent MARKET=PlanetProfile.sound("market");
    private static final SoundEvent FROGS=PlanetProfile.sound("lake_night");
    private static ClientLevel observed;
    private static final DustParticleOptions SAND = new DustParticleOptions(new Vector3f(.87f,.74f,.49f),1.1f);
    private static final DustParticleOptions RUST = new DustParticleOptions(new Vector3f(.78f,.42f,.22f),1.2f);
    /** 0 in a cave, 1 under open sky. Eased so doorways and tree cover do not switch the weather off. */
    private static float exposure;
    private static Wind wind;
    // One hot surface per nearby chunk. Keys wrap beyond the seven-chunk render grid.
    private static final BlockPos[] vents=new BlockPos[64];
    private static final SurfaceFlyby flyby = new SurfaceFlyby();
    private static final WeatherField field = new WeatherField();
    private static int nextCall = 500;

    /** Slow irregular gusts shared by particles, fog and wind volume. Between 0 and 1. */
    private static float gust(double time) {
        double t = time%240000;
        return (float)Mth.clamp(.42+.34*Math.sin(t*.0131)+.22*Math.sin(t*.0317+1.7)+.14*Math.sin(t*.0733+4),0,1);
    }

    // Slower fronts modulate the short gusts. No changes to vanilla weather or other dimensions.
    private static float front(ClientLevel level, PlanetProfile world) {
        if (world==PlanetProfile.TATOOINE) {
            int day=Math.floorMod(level.getDayTime(),24000);
            int start=com.pinnacle.pop.holonet.LocalCycle.STORM.start;
            int end=com.pinnacle.pop.holonet.LocalCycle.BRAWL.start;
            return Mth.clamp(Math.min(day-start,end-day)/300f,0,1);
        }
        double t=level.getGameTime()%240000;
        double phase=world.polar() ? 1 : world==PlanetProfile.ENDOR ? 3 : 5;
        float f=(float)Mth.clamp(.32+.48*Math.sin(t*.00265+phase)+.28*Math.sin(t*.0065+phase),0,1);
        return Math.max(level.getRainLevel(1),f*f*(3-2*f));
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        var mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.isPaused()) return;
        PlanetProfile world = PlanetProfile.of(mc.level);
        if (observed!=mc.level || mc.player==null) {
            observed=mc.level;
            exposure=0;
            wind=null;
            nextCall=mc.level==null ? 150 : 110+mc.level.random.nextInt(140);
            field.reset();
            flyby.reset();
            java.util.Arrays.fill(vents,null);
        }
        if (world == null || mc.player == null) return;
        var level = mc.level;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        var here=BlockPos.containing(eye);
        float sky = level.getBrightness(LightLayer.SKY,here)/15f;
        if (!level.canSeeSky(here)) sky*=world==PlanetProfile.ENDOR ? .65f : .28f;
        if (mc.gameRenderer.getMainCamera().getFluidInCamera()!=FogType.NONE) sky=0;
        exposure += (Mth.clamp((sky-.15f)/.6f,0,1)-exposure)*.06f;

        if (wind == null || wind.world != world || wind.isStopped()
                || exposure > .1f && level.getGameTime()%100==0 && !mc.getSoundManager().isActive(wind)) {
            wind = new Wind(world);
            mc.getSoundManager().play(wind);
        }
        if (--nextCall <= 0) {
            nextCall = 480+level.random.nextInt(800);
            if (exposure > .5f) {
                double a = level.random.nextDouble()*Math.PI*2;
                var call=world.call;
                if (world==PlanetProfile.TATOOINE && Math.abs(here.getZ()-TatooineTowns.LATITUDE)<80
                        && Math.min(Math.abs(here.getX()-TatooineTowns.EISLEY),Math.abs(here.getX()-TatooineTowns.ESPA))<80)
                    call=MARKET;
                if (world==PlanetProfile.NABOO && level.getSkyDarken(1)<.5f) call=FROGS;
                if (world==PlanetProfile.ENDOR && level.random.nextBoolean()) call=TRUNK;
                double distance=world.suit() ? 0 : 6+level.random.nextDouble()*4;
                level.playLocalSound(eye.x+Math.cos(a)*distance,eye.y+1,eye.z+Math.sin(a)*distance,call,
                        SoundSource.AMBIENT,world.suit() ? .23f : .65f,.88f+level.random.nextFloat()*.24f,false);
            }
        }
        flyby.tick(level,world,eye,exposure);
        float amount = switch (mc.options.particles().get()) { case ALL -> 1; case DECREASED -> .45f; case MINIMAL -> 0; };
        if (world==PlanetProfile.MUSTAFAR && amount>0 && exposure>.05f) findVents(level,eye);
        if (world.precipitation()) field.tick(level,world,eye,amount*exposure);
        if (world==PlanetProfile.KESSEL && amount>0) {
            // Below the lip the heightmap is the roof. Keep fine spoil in the actual air of the gallery.
            float gust = gust(level.getGameTime());
            for (int i=0; i<amount*(1+exposure*(3+5*gust)); i++) {
                var r = level.random;
                double x=eye.x+r.nextDouble()*24-12, z=eye.z+r.nextDouble()*24-12;
                double y=eye.y+r.nextDouble()*7-2;
                var pos=BlockPos.containing(x,y,z);
                if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos)) continue;
                boolean fine=r.nextInt(3)!=0;
                double speed=(.04+exposure*(.1+.34*gust))*(fine ? .55 : 1);
                blow(mc,fine ? ParticleTypes.ASH : SAND,x,y,z,speed,-.017,-speed*.38,fine ? 64 : 34);
            }
        } else if (amount > 0 && exposure > .2f) drift(mc,level,world,eye,amount*exposure);
    }

    private static void drift(Minecraft mc, ClientLevel level, PlanetProfile world, Vec3 eye, float amount) {
        var r = level.random;
        float gust = gust(level.getGameTime());
        float front=front(level,world);
        float rate = amount*(switch (world) {
            case TATOOINE -> .4f+4.5f*gust+9*front;
            case GEONOSIS -> .8f+5.5f*gust;
            case HOTH, GLACIO -> 3+4*gust+10*front;
            case ILUM -> 1.4f+3*front;
            case ENDOR -> 1+9*front;
            case MUSTAFAR -> 3+6*front;
            case MORABAND, MARS -> .3f+3*gust;
            case MANDALORE, VENUS -> .5f+2*gust;
            case NABOO, DATHOMIR -> .55f;
            default -> 0;
        });
        for (int i=(int)rate+(r.nextFloat() < rate%1 ? 1 : 0); i>0; i--) {
            double x = eye.x+r.nextDouble()*30-15, z = eye.z+r.nextDouble()*30-15;
            if (!level.hasChunkAt(BlockPos.containing(x,eye.y,z))) continue;
            int floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,Mth.floor(x),Mth.floor(z));
            if (Math.abs(floor-eye.y)>14 && world!=PlanetProfile.MUSTAFAR) continue;
            if (world==PlanetProfile.MUSTAFAR && floor>eye.y+10) continue;
            switch (world) {
                // Sand snakes along the ground. Only strong gusts lift it to eye level.
                case TATOOINE -> blow(mc,SAND,x-4,floor+.1+r.nextDouble()*r.nextDouble()*(.8+3*gust),z-2.4,
                        .16+.42*gust,.01,.09+.24*gust,26);
                // Red dust streams low over the plain and lifts into a haze when the wind rises.
                case GEONOSIS, MORABAND, MARS -> blow(mc,RUST,x-4,floor+.1+r.nextDouble()*(.6+5*gust*r.nextDouble()),z+2.4,
                        .14+.4*gust,.015,-.08-.2*gust,30);
                case NABOO, DATHOMIR -> {
                    boolean witch=world==PlanetProfile.DATHOMIR;
                    if (!level.getBlockState(BlockPos.containing(x,floor-1,z)).isSolid() && !witch) continue;
                    blow(mc,witch ? ParticleTypes.WARPED_SPORE : ParticleTypes.CHERRY_LEAVES,x,floor+2+r.nextDouble()*5,z,
                            .06+.1*gust,witch ? .04 : -.08,-.04,64);
                }
                case MANDALORE, VENUS -> blow(mc,world==PlanetProfile.VENUS ? SAND : ParticleTypes.WHITE_ASH,
                        x,floor+.3+r.nextDouble()*4,z,-.12-.2*gust,-.02,.07,39);
                case HOTH, GLACIO, ILUM -> {
                    float speed=.1f+.29f*gust+.39f*front;
                    boolean low=r.nextFloat()<.36;
                    double y=low ? floor+.2+r.nextDouble()*1.2 : Math.max(eye.y,floor)+r.nextDouble()*9;
                    blow(mc,ParticleTypes.SNOWFLAKE,x,y,z,-speed,low ? .025 : -.10,.58*speed,low ? 23 : 42);
                }
                case ENDOR -> {
                    if (r.nextFloat()<front) {
                        // Showers fall in clearings, with slower drips under the canopy.
                        int crown=level.getHeight(Heightmap.Types.MOTION_BLOCKING,Mth.floor(x),Mth.floor(z));
                        boolean canopy=crown>floor+2 && eye.y<crown;
                        double y=canopy ? Math.min(crown-1,eye.y+5) : Math.max(floor,eye.y)+8;
                        if (y>floor && level.isEmptyBlock(BlockPos.containing(x,y,z)))
                            blow(mc,ParticleTypes.RAIN,x,y,z,canopy ? 0 : .08*gust,canopy ? -.22 : -.58,0,24);
                    } else if (level.getSkyDarken(1)>.5f)
                        level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR,x,floor+1+r.nextDouble()*7,z,0,0,0);
                }
                case MUSTAFAR -> {
                    if (floor>eye.y-12 && (r.nextFloat()<.25f || hot(level,Mth.floor(x),floor,Mth.floor(z)))) {
                        blow(mc,ParticleTypes.SMALL_FLAME,x,floor+.2,z,.1*gust,.12+r.nextDouble()*.23,-.06,22);
                        if (r.nextInt(5)==0) blow(mc,ParticleTypes.LARGE_SMOKE,x,floor+.7,z,.14*gust,.14,-.04,45);
                    } else blow(mc,ParticleTypes.WHITE_ASH,x,Math.max(floor,eye.y)+r.nextDouble()*8,z,.07+.25*gust,-.08,-.1,55);
                }
            }
        }
    }

    private static boolean hot(ClientLevel level, int x, int floor, int z) {
        var s=level.getBlockState(new BlockPos(x,floor-1,z));
        return s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.SHROOMLIGHT) || s.getFluidState().is(FluidTags.LAVA);
    }

    private static int slot(int i,int j) { return (i&7)*8+(j&7); }

    // Check a single point per loaded chunk per tick, cycling over a 4-block grid.
    // A vent stays put until its surface cools or is covered.
    private static void findVents(ClientLevel level,Vec3 eye) {
        int cx=Mth.floor(eye.x/16), cz=Mth.floor(eye.z/16);
        int phase=(int)(level.getGameTime()&15);
        for (int i=cx-3;i<=cx+3;i++) for (int j=cz-3;j<=cz+3;j++) {
            int slot=slot(i,j);
            var last=vents[slot];
            if (!level.hasChunk(i,j)) { vents[slot]=null; continue; }
            if (last!=null && last.getX()>>4==i && last.getZ()>>4==j) {
                if (phase!=0 || (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,last.getX(),last.getZ())==last.getY()
                        && hot(level,last.getX(),last.getY(),last.getZ()))) continue;
            }
            int x=i*16+2+(phase&3)*4, z=j*16+2+(phase>>2)*4;
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            vents[slot]=Math.abs(y-eye.y)<50 && hot(level,x,y,z) ? new BlockPos(x,y,z) : null;
        }
    }

    private static void blow(Minecraft mc, ParticleOptions type, double x, double y, double z,
                             double vx, double vy, double vz, int life) {
        Particle p = mc.particleEngine.createParticle(type,x,y,z,0,0,0);
        if (p == null) return;
        p.setParticleSpeed(vx,vy,vz);
        p.setLifetime(life);
    }

    private static PlanetProfile visible(Camera camera) {
        if (camera.getFluidInCamera() != FogType.NONE || camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return null;
        return PlanetProfile.of(Minecraft.getInstance().level);
    }

    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor e) {
        PlanetProfile w = visible(e.getCamera());
        if (w == null || w.tint==0) return;
        float light = .08f+.92f*Minecraft.getInstance().level.getSkyDarken((float)e.getPartialTick());
        float mix = w.tint*exposure;
        if (w==PlanetProfile.KESSEL) {
            mix=.8f;
            light=.22f+.51f*exposure;
        }
        if (w==PlanetProfile.MUSTAFAR) light=.56f+.44f*light;
        e.setRed(Mth.lerp(mix,e.getRed(),w.red*light));
        e.setGreen(Mth.lerp(mix,e.getGreen(),w.green*light));
        e.setBlue(Mth.lerp(mix,e.getBlue(),w.blue*light));
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog e) {
        PlanetProfile w = visible(e.getCamera());
        if (w == null || w.tint==0 || e.getMode() != FogRenderer.FogMode.FOG_TERRAIN || exposure < .01f && w!=PlanetProfile.KESSEL) return;
        float gust = gust(Minecraft.getInstance().level.getGameTime()+e.getPartialTick());
        if (w==PlanetProfile.KESSEL) {
            float altitude=Mth.clamp(((float)e.getCamera().getPosition().y-91)/44,0,1);
            float far=Math.min(e.getFarPlaneDistance(), Mth.lerp(exposure, 49, 155-38*gust+62*altitude));
            e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(), far*(.13f-.08f*gust+.13f*altitude)));
            e.setFarPlaneDistance(far);
            e.setCanceled(true);
            return;
        }
        float storm=front(Minecraft.getInstance().level,w);
        float haze = exposure*(switch (w) {
            case TATOOINE -> .18f+.22f*gust+.57f*storm;
            case GEONOSIS -> .3f+.26f*gust;
            case HOTH, GLACIO -> .21f+.18f*gust+.58f*storm;
            case ENDOR -> .25f+.35f*storm;
            case MUSTAFAR -> .38f+.15f*gust+.36f*storm;
            case DATHOMIR, VENUS -> .45f+.24f*storm;
            case ILUM, MORABAND -> .24f+.26f*gust;
            default -> .09f+.1f*gust;
        });
        e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(),e.getFarPlaneDistance()*(.9f-.8f*haze)));
        e.setFarPlaneDistance(e.getFarPlaneDistance()*(1-(w.polar() ? .45f : .28f)*haze));
        if (w==PlanetProfile.TATOOINE && storm>0) {
            float far=Mth.lerp(storm*exposure,e.getFarPlaneDistance(),Math.min(26,e.getFarPlaneDistance()));
            e.setFarPlaneDistance(far);
            e.setNearPlaneDistance(Math.min(e.getNearPlaneDistance(),far*.22f));
        }
        e.setCanceled(true);
    }

    /** Atmospheric geometry uses the same depth-tested pass as translucent entities. */
    @SubscribeEvent public static void glow(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || exposure<.05f) return;
        PlanetProfile world=visible(e.getCamera());
        if (world==null) return;
        var mc = Minecraft.getInstance();
        flyby.render(e,mc.level);
        Vec3 cam = e.getCamera().getPosition();
        double time = mc.level.getGameTime()%24000+e.getPartialTick();
        float day = mc.level.getSkyDarken(e.getPartialTick());
        var batch = new GlowBatch(mc.renderBuffers().bufferSource(),e.getPoseStack().last().pose(),cam);
        float storm=front(mc.level,world);
        if (world.polar() && (day<.48f || world==PlanetProfile.ILUM)) {
            float visibility=exposure*(world==PlanetProfile.ILUM ? .85f-.32f*storm :
                    (1-.8f*storm)*Mth.clamp((.48f-day)*3,0,1));
            aurora(batch,time,visibility,Math.min(76,mc.options.getEffectiveRenderDistance()*9));
        }
        if (mc.options.particles().get()==net.minecraft.client.ParticleStatus.MINIMAL) return;
        if (!world.precipitation()) {
            SurfaceLights.draw(mc.level,world,batch,cam,time,exposure,day);
            return;
        }
        batch.begin(true);
        field.render(batch,world,cam,e.getPartialTick(),day);
        int x0 = Mth.floor(cam.x/16), z0 = Mth.floor(cam.z/16);
        for (int i=x0-3; i<=x0+3; i++) for (int j=z0-3; j<=z0+3; j++) {
            int id = Math.floorMod(i*7349+j*9151,997);
            double x = i*16+id%16, z = j*16+id/16%16;
            if (!mc.level.hasChunk(i,j)) continue;
            int floor = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,Mth.floor(x),Mth.floor(z));
            if (world!=PlanetProfile.MUSTAFAR && Math.abs(floor-cam.y)>24) continue;
            var bank = new Vec3(x+3*Math.sin(time*.004+id),floor+1.4,z+3*Math.cos(time*.005+id));
            double dist = bank.distanceTo(cam);
            float fade = exposure*(float)Math.min(Mth.clamp((dist-9)/14,0,1),Mth.clamp((52-dist)/16,0,1));
            if (world.polar()) {
                double drift=6*Math.sin(.024*time+id);
                if (fade>0) batch.halo(bank.add(-drift,0,drift*.58),14,1.6f+storm*3,0xBCD9F5,
                        fade*(.09f+.31f*storm)*(.25f+.75f*day));
                continue;
            }
            if (world==PlanetProfile.MUSTAFAR) {
                if (fade>0) batch.halo(bank,12,3.8f,0x832813,fade*(.18f+.18f*storm));
                var vent=vents[slot(i,j)];
                if (vent!=null && vent.closerToCenterThan(cam,50)) {
                    var source=Vec3.atBottomCenterOf(vent);
                    float pulse=exposure*(.7f+.25f*(float)Math.sin(time*.12+id));
                    batch.halo(source,4,2,0xFF5915,.55f*pulse);
                    for (int k=0;k<12;k++) {
                        double t=(time+id+k*19)%48/48;
                        double reach=t*(2+k%4);
                        var spark=source.add(reach*Math.cos(k*2.4),t*(1-t)*(18+3*(k%5)),reach*Math.sin(k*2.4));
                        batch.halo(spark,.14f,.32f,0xFF9F37,pulse*(float)(1-t));
                    }
                    for (int k=0;k<5;k++) {
                        double t=(time+id+k*24)%120/120;
                        var smoke=source.add(t*t*9,15*t,-t*4);
                        batch.halo(smoke,1.7f+4*(float)t,2.2f+3*(float)t,0x301F24,
                                exposure*.56f*(float)Math.sin(t*Math.PI));
                    }
                }
                continue;
            }
            if (fade > 0) batch.halo(bank,11,2.6f+storm*2,day > .5f ? 0xA9C4B4 : 0x3F5C62,fade*(.16f+.17f*storm));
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

    /** Twin folded curtains spanning the polar sky. Lower edges glow teal and fade through violet. */
    private static void aurora(GlowBatch batch,double time,float alpha,int radius) {
        batch.begin(false);
        for (int band=0;band<2;band++) {
            double x=0, y=0, z=0;
            float last=0;
            for (int i=0;i<=144;i++) {
                double a=i*(Math.PI/72), phase=a*5+time*.003+band*3;
                double r=radius*(.76+.11*Math.sin(phase)+.05*Math.cos(phase*3));
                double nx=r*Math.cos(a), nz=r*Math.sin(a);
                double ny=radius*(.29+band*.19+.08*Math.sin(phase)+.035*Math.cos(phase*3));
                float glow=alpha*(float)(.22+.11*Math.sin(phase*2)+.05*Math.cos(a*61+time*.024));
                if (i>0) batch.curtain(x,y,z,nx,ny,nz,radius*.27,last,glow);
                x=nx; y=ny; z=nz; last=glow;
            }
        }
        batch.end();
    }

    /** Fixed-size local precipitation pool. Positions stay in world space as the camera turns.
     * Only newly seeded drops look up terrain, and the render pass does no block queries. */
    private static final class WeatherField {
        private static final int COUNT=480;
        private final double[] x=new double[COUNT], y=new double[COUNT], z=new double[COUNT];
        private final int[] life=new int[COUNT];
        private final float[] speed=new float[COUNT];
        private PlanetProfile active;
        private float dx,dy,dz;
        private int count;

        void reset() {
            active=null;
            count=0;
            java.util.Arrays.fill(life,0);
        }

        void tick(ClientLevel level,PlanetProfile world,Vec3 eye,float amount) {
            if (active!=world) java.util.Arrays.fill(life,0);
            active=world;
            float rain=front(level,world);
            float strength=gust(level.getGameTime())*.34f+rain*.66f;
            boolean snow=world.polar(), forest=world==PlanetProfile.ENDOR;
            dx=snow ? -.18f-.72f*strength : forest ? .09f*strength : .16f+.24f*strength;
            dy=snow ? -.13f : forest ? -.84f : -.085f;
            dz=snow ? -.58f*dx : -.42f*dx;
            int target=(int)(COUNT*amount*(forest ? rain : snow ? .3f+.7f*rain : .34f+.46f*rain));
            if (target<count) java.util.Arrays.fill(life,target,count,0);
            count=target;
            var rng=level.random;
            var pos=new BlockPos.MutableBlockPos();
            int seeds=48;
            for (int i=0;i<count;i++) {
                if (life[i]<=0) {
                    if (seeds<=0) continue;
                    seeds--;
                    x[i]=eye.x+(rng.nextDouble()-.5)*26-dx*8;
                    y[i]=eye.y+rng.nextDouble()*12-2;
                    z[i]=eye.z+(rng.nextDouble()-.5)*26-dz*8;
                    pos.set(x[i],y[i],z[i]);
                    if (!level.hasChunkAt(pos) || level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            pos.getX(),pos.getZ())>y[i]) continue;
                    life[i]=8+rng.nextInt(forest ? 10 : 30);
                    speed[i]=.65f+.6f*rng.nextFloat();
                }
                x[i]+=dx*speed[i];
                y[i]+=dy*speed[i];
                z[i]+=dz*speed[i];
                pos.set(x[i],y[i],z[i]);
                if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos)) life[i]=0;
                else life[i]--;
            }
        }

        void render(GlowBatch batch,PlanetProfile world,Vec3 eye,float partial,float day) {
            if (active!=world) return;
            boolean snow=world.polar(), forest=world==PlanetProfile.ENDOR;
            for (int i=0;i<count;i++) {
                if (life[i]<=0) continue;
                double d=eye.distanceToSqr(x[i],y[i],z[i]);
                if (d<1 || d>270) continue;
                boolean spark=!snow && !forest && i%5==0;
                float length=(forest ? .54f : snow ? .24f : .26f)*speed[i];
                float opacity=(float)Math.min(1,(270-d)*.01)*Math.min(1,life[i]*.25f);
                opacity*=spark ? .94f : (forest ? .40f : .78f)*(.36f+.64f*day);
                float t=(partial-1)*speed[i];
                batch.streak(x[i]+dx*t,y[i]+dy*t,z[i]+dz*t,dx*length,dy*length,dz*length,
                        forest ? .028f : .054f, snow ? 0xEDFAFF : forest ? 0xB6DEE5 : spark ? 0xFF882D : 0x443637,opacity);
            }
        }
    }

    private static final class Wind extends AbstractTickableSoundInstance {
        final PlanetProfile world;

        Wind(PlanetProfile world) {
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
            var level = Minecraft.getInstance().level;
            if (wind != this || Minecraft.getInstance().player==null || PlanetProfile.of(level) != world) { stop(); return; }
            float gust = gust(level.getGameTime());
            float target = exposure * switch (world) {
                case HOTH, MUSTAFAR -> .16f+.34f*gust;
                case TATOOINE -> .16f+.34f*gust+.45f*front(level,world);
                case MOON, MERCURY, MARS -> .16f;
                case KAMINO, DATHOMIR, MORABAND -> .21f;
                case CORUSCANT -> Mth.clamp((float)(Minecraft.getInstance().player.getY()/350),.17f,.4f);
                default -> .24f+.11f*gust;
            };
            if (world==PlanetProfile.KESSEL) target=.19f+exposure*(.11f+.18f*gust);
            volume = Math.max(.001f,volume+(target-volume)*.05f);
            pitch = world==PlanetProfile.TATOOINE || world==PlanetProfile.HOTH ? .94f+.12f*gust : 1;
        }
    }

    private PlanetAtmosphere() {}
}
