package com.pinnacle.pop.story;

import com.pinnacle.pop.city.Coruscant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** A private reconstruction of the break-in. The Temple and the public skyport stay open to other players. */
public final class ArchiveHeist {
    public static final BlockPos LANDING = Coruscant.PORT;
    public static final int STEPS = 4;
    private static final BlockPos CRYSTAL = new BlockPos(180,85,0);
    private static final BlockPos ARCHIVE = new BlockPos(225,85,0);
    private static final Vec3 LENS = new Vec3(192.5,96.5,.5);
    private static final BlockPos[] AISLE = {
            new BlockPos(170,85,0), new BlockPos(151,85,0), new BlockPos(132,85,0)
    };
    private static final String[] LIGHTS = {"Left", "Middle", "Right"};
    private static final int[][] CODES = {{0,2,1},{2,0,1},{1,0,2},{1,2,0},{0,1,2},{2,1,0}};
    private static final DustParticleOptions GOLD = dust(1f,.71f,.1f);
    private static final DustParticleOptions ICE = dust(.1f,.96f,1f);
    private static final DustParticleOptions ALERT = dust(1f,.14f,.1f);
    private static final Map<ServerPlayer, Scan> scans = new WeakHashMap<>();

    // Aim, taps and motion are transient. The middle of the aisle is a saved checkpoint.
    private static final class Scan {
        int ticks, taps, last;
        Vec3 position, frozen;
        boolean held;
    }

    private ArchiveHeist() {}

    private static DustParticleOptions dust(float r, float g, float b) {
        return new DustParticleOptions(new Vector3f(r,g,b),1.65f);
    }

    public static int progress(ServerPlayer p) {
        return Mth.clamp(Campaign.data(p).getInt("archiveHeist"),0,STEPS);
    }

    public static boolean done(ServerPlayer p) { return progress(p)==STEPS; }

    private static int gate(ServerPlayer p) {
        return Mth.clamp(Campaign.data(p).getInt("archiveGate"),0,AISLE.length-2);
    }

    public static BlockPos target(ServerPlayer p) {
        return switch (progress(p)) {
            case 0 -> CRYSTAL;
            case 1 -> ARCHIVE;
            case 2 -> {
                Scan scan=scans.get(p);
                yield AISLE[gate(p)+(scan!=null && scan.position!=null ? 1 : 0)];
            }
            default -> LANDING;
        };
    }

    private static int[] pattern(ServerPlayer p) {
        return CODES[Math.floorMod(p.getUUID().hashCode(), CODES.length)];
    }

    private static String order(ServerPlayer p) {
        int[] code = pattern(p);
        return LIGHTS[code[0]]+" → "+LIGHTS[code[1]]+" → "+LIGHTS[code[2]];
    }

    public static String task(ServerPlayer p) {
        return switch (progress(p)) {
            case 0 -> "At 180, 0 look up at the Temple crystal. Hold Sneak.";
            case 1 -> "At 225, 0 face east. Tap Sneak on each light in order.";
            case 2 -> "West aisle • Reach "+target(p).getX()+", 0. Stop on amber. Freeze on red.";
            case 3 -> "At 96, 0 face west. Hold Sneak and track the signal.";
            default -> "Open Story for Commander Rook’s coordinates.";
        };
    }

    static String dialogue(ServerPlayer p) {
        return switch (progress(p)) {
            case 0 -> "Someone copied a star chart and wiped our logs. But look east from the skyport. That crystal in the Temple catches every flash of light. Can you read the last one?";
            case 1 -> "That’s the thief’s access code! Go around the crystal to the east aisle. Face east and play it back on the three lights. "+order(p)+".";
            case 2 -> "The chart hides a distress call from Berth Seven. Head west. The scanners only see movement. Walk on blue, brake on amber and freeze on red. If spotted, return to the last light.";
            case 3 -> "That brass token Jori gave you is picking up a reply. Stand in the middle of the landing pad. Keep your eyes on the moving light to tune out the traffic.";
            default -> "The reply came from Vex, a tactical droid stranded at the Geonosis port. Commander Rook is waiting for you there.";
        };
    }

    private static void mark(ServerPlayer p, Vec3 at, DustParticleOptions tint) {
        p.serverLevel().sendParticles(p,tint,true,at.x,at.y,at.z,5,.13,.13,.13,.01);
    }

    private static void flash(ServerPlayer p, String line) {
        p.displayClientMessage(Component.literal(line),true);
    }

    private static void chime(ServerPlayer p, float pitch) {
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.85f,pitch);
    }

    private static void advance(ServerPlayer p, String message) {
        var data = Campaign.data(p);
        data.putInt("archiveHeist",progress(p)+1);
        scans.remove(p);
        p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,p.getX(),p.getY()+1,p.getZ(),24,.5,.55,.5,.04);
        chime(p,1.6f);
        Campaign.hint(p,"Sera  /  "+message);
        flash(p,task(p));
    }

    static void tick(ServerPlayer p) {
        if (!p.level().dimension().location().equals(Coruscant.CITY) || done(p)
                || !p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSleeping()) return;
        int step = progress(p);
        if (step==2) {
            surveillance(p);
            return;
        }
        BlockPos goal = target(p);
        if (!goal.closerToCenterThan(p.position(),45)) return;
        if (!goal.closerToCenterThan(p.position(),2.6) || !p.onGround()) {
            if (p.tickCount%5==0) mark(p,Vec3.atCenterOf(goal),GOLD);
            return;
        }
        Scan s = scans.computeIfAbsent(p, ignored -> new Scan());
        if (s.last+1 != p.tickCount) s.ticks=s.taps=0;
        s.last=p.tickCount;
        if (step==1) playback(p,s);
        else tune(p,s,step==0);
        s.held=p.isShiftKeyDown();
    }

    private static boolean aiming(ServerPlayer p, Vec3 at, double threshold) {
        return at.subtract(p.getEyePosition()).normalize().dot(p.getLookAngle())>threshold;
    }

    // The lights lie across the east sightline. North is left, even when the player is crouching.
    private static void playback(ServerPlayer p, Scan s) {
        int selected=-1;
        for (int i=0;i<3;i++) {
            Vec3 light=new Vec3(231.5,86.6,.5+(i-1)*3.5);
            if (aiming(p,light,.985)) selected=i;
            if (p.tickCount%3==0) mark(p,light,selected==i ? GOLD : ICE);
        }
        boolean tap=p.isShiftKeyDown() && !s.held;
        if (tap && selected>=0) {
            if (pattern(p)[s.taps]!=selected) {
                s.taps=0;
                p.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(),SoundSource.PLAYERS,.8f,.6f);
            } else if (++s.taps==3) {
                advance(p,"Listen. ‘Berth Seven, engine falling, send help!’ The tug’s reply is missing. Head west. Walk on blue, brake on amber and freeze on red.");
                return;
            } else chime(p,.7f+s.taps*.28f);
        }
        if (tap || p.tickCount%5==0)
            flash(p,order(p)+"  •  "+s.taps+"/3  •  "+(selected<0 ? "Aim east" : "Aiming "+LIGHTS[selected]));
    }

    // Each player gets a local cycle. Sightings rewind only their current stretch, never their position.
    private static void surveillance(ServerPlayer p) {
        int i=gate(p);
        BlockPos start=AISLE[i], end=AISLE[i+1];
        Scan s=scans.computeIfAbsent(p,ignored -> new Scan());
        if (s.last+1!=p.tickCount) s.position=null;
        s.last=p.tickCount;
        if (s.position==null) {
            if (!start.closerToCenterThan(p.position(),40)) return;
            if (p.tickCount%5==0) mark(p,Vec3.atCenterOf(start),GOLD);
            if (!p.onGround() || !start.closerToCenterThan(p.position(),2)) return;
            s.position=p.position();
            s.ticks=0;
        }
        int phase=s.ticks++%80;
        boolean warning=phase>=40 && phase<60, scan=phase>=60;
        if (phase==60) s.frozen=p.position();
        boolean spotted=scan && s.frozen.distanceToSqr(p.position())>.36;
        if (spotted || s.position.distanceToSqr(p.position())>4 || Math.abs(p.getZ()-.5)>5.5
                || Math.abs(p.getY()-85)>1.5 || p.getX()>start.getX()+4) {
            s.position=null;
            flash(p,(spotted ? "§cSpotted" : "Out of lane")+"  •  Return to "+start.getX()+", 0");
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(),SoundSource.PLAYERS,.85f,.6f);
            return;
        }
        s.position=p.position();
        if (phase==0 || phase==40 || phase==60) chime(p,scan ? .55f : warning ? .92f : 1.58f);
        if (phase%4==0) {
            var tint=scan ? ALERT : warning ? GOLD : ICE;
            double x=p.getX()-3;
            for (int z=-2;z<=2;z++)
                mark(p,new Vec3(x,scan ? 86.3 : 85.35,.5+z*1.7),tint);
            mark(p,Vec3.atCenterOf(end),GOLD);
            String cue=scan ? "§cFREEZE" : warning ? "§6BRAKE" : "§bWALK WEST";
            flash(p,cue+"  §f•  "+(i+1)+"/2  •  X "+end.getX()+"  Z 0");
        }
        if (!p.onGround() || !end.closerToCenterThan(p.position(),2)) return;
        if (i+2==AISLE.length) {
            Campaign.data(p).remove("archiveGate");
            advance(p,"We’re clear. Your token is calling someone. Track the reply over the west side of the skyport.");
        } else {
            Campaign.data(p).putInt("archiveGate",i+1);
            s.position=null;
            chime(p,1.8f);
            Campaign.hint(p,"Sera  /  First scanner clear. I can cover your retreat to this light if you trip the second one.");
        }
    }

    static Vec3 signal(int tick) {
        double phase=tick*.055;
        return new Vec3(89.5,86.9+.75*Math.sin(phase*2),.5+3.8*Math.sin(phase));
    }

    private static void tune(ServerPlayer p, Scan s, boolean crystal) {
        Vec3 light=crystal ? LENS : signal(p.tickCount);
        boolean lock=aiming(p,light,crystal ? .956 : .984);
        if (p.tickCount%2==0) mark(p,crystal ? p.getEyePosition().lerp(light,.65) : light,lock ? GOLD : ICE);
        int duration=crystal ? 20 : 54;
        if (!p.isShiftKeyDown()) s.ticks=0;
        else if (lock) s.ticks++;
        else s.ticks=Math.max(0,s.ticks-1);
        if (s.ticks==duration) {
            if (crystal) advance(p,"I saw three flashes. "+order(p)+". Replay them in the east aisle.");
            else advance(p,"That’s Vex, a tactical droid stranded near Geonosis port. He recorded the tug’s reply. Open /story for Commander Rook.");
            return;
        }
        if (lock && s.ticks>0 && s.ticks%9==0) chime(p,.6f+.9f*s.ticks/duration);
        if (p.tickCount%4==0) {
            int n=s.ticks*10/duration;
            flash(p,(lock ? "Hold Sneak" : crystal ? "Look up and east" : "Track the light west")+"   "+"◆".repeat(n)+"◇".repeat(10-n));
        }
    }
}
