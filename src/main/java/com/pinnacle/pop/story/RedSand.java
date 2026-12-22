package com.pinnacle.pop.story;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/** Recovery on the road outside Petranaki. Progress belongs to the pilot, never to a drop or a chunk. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class RedSand {
    private static final String STEP="redSand", LINK="vexLink", WATCH="pinnacle_red_sand";
    private static final String ALARM="praxisAlert", CLEARED="praxisCleared";
    private static boolean challenged(ServerPlayer p) {
        var data=Campaign.data(p);
        return !quiet(p) && data.getBoolean(ALARM) && !data.getBoolean(CLEARED);
    }
    private static final BlockPos[] SITES={
            new BlockPos(-3,73,126), new BlockPos(3,73,108), // beside two existing road lamps
            new BlockPos(-2,73,98), new BlockPos(2,73,90), new BlockPos(0,73,82), Geonosis.PORT
    };
    private static final int[] SCANS={99,117,135};
    private static final DustParticleOptions LASER=new DustParticleOptions(new Vector3f(1,.12f,.04f),1.6f);
    public static final int STEPS=SITES.length;

    public static int progress(ServerPlayer p) { return Mth.clamp(Campaign.data(p).getInt(STEP),0,STEPS); }
    public static boolean done(ServerPlayer p) { return progress(p)==STEPS; }
    private static int links(ServerPlayer p) { return Mth.clamp(Campaign.data(p).getInt(LINK),0,SCANS.length); }
    private static boolean quiet(ServerPlayer p) { return p.level().getDifficulty()==Difficulty.PEACEFUL; }

    public static BlockPos target(ServerPlayer p) {
        int step=progress(p);
        if (step==5 && links(p)<SCANS.length) return new BlockPos(0,73,SCANS[links(p)]);
        return step>=5 ? Geonosis.PORT : SITES[step];
    }

    public static String task(ServerPlayer p) {
        var at=target(p);
        String where="  •  X "+at.getX()+" Z "+at.getZ();
        return switch (progress(p)) {
            case 0,1 -> "Aim at the "+(at.getX()<0?"west":"east")+" lamp and hold Sneak"+where;
            case 2,3 -> (quiet(p) ? "Aim at the jammer and hold Sneak" : "Destroy or jam the sentry")+where;
            case 4 -> (challenged(p) ? "Defeat Kesh of Praxis" : "Face Vex and hold Sneak to reboot")+where;
            case 5 -> links(p)<SCANS.length ? (links(p)==1 ? "Jump over" : "Sneak under")
                    +" beam "+(links(p)+1)+"/3  •  X 0 Z "+at.getZ()
                    : "Bring Vex to the landing pad"+where;
            default -> "Take Vex’s recording to Ilum";
        };
    }

    static String dialogue(ServerPlayer p) {
        return switch (progress(p)) {
            case 0 -> "A ship came out of the Unknown Regions with no running lights. Vex recorded its landing. Follow the road north. Get under the west lamp, look up and hold Sneak.";
            case 1 -> "I hear a voice on the droid channel. “Praxis to Separatist command. We’ll give you a blade for every battalion. Send the charts.” Get a second bearing at the east lamp.";
            case 2,3 -> quiet(p) ? "Two jammers are erasing Vex. Move within five blocks of each spark, aim at it and hold Sneak to shut it down."
                    : "Praxis sent two sentries to wipe Vex. Breaking either one calls their duelist. For a quiet approach, aim at each from within five blocks and hold Sneak.";
            case 4 -> challenged(p)
                    ? "Kesh cut through the hatch with two red blades. He’s after the names of the pilots in Vex’s log. Draw him away from the wreck and take him down."
                    : "There’s Vex, just outside the arch. Face him and hold Sneak. If he asks, I never called him scrap.";
            case 5 -> "Vex is riding in your comm. Go south down the road. Duck under the first beam, jump the second and duck under the last. Double back if you miss one.";
            default -> "The recording starts at berth seven. Irin can read the rest on Ilum.";
        };
    }

    // A disabled Vex is a private projection. The sentries are real, deflectable targets.
    private static final Map<ServerPlayer,RedSand> runs=new HashMap<>();
    private BattleDroid guard;
    private SaberDuelist kesh;
    private int vex, focus, charge, seen;

    public static void tick(ServerPlayer p) {
        if (!Campaign.at(p,Geonosis.WORLD) || done(p) || !p.isAlive() || p.isSpectator()
                || p.isPassenger() || p.isSleeping()) return;
        var at=target(p);
        if (!at.closerToCenterThan(p.position(),36)) return;
        var run=runs.computeIfAbsent(p,k->new RedSand());
        run.seen=p.server.getTickCount();
        int step=progress(p);
        if (step==5) run.extract(p,at);
        else run.recover(p,step,at);
    }

    private void complete(ServerPlayer p) {
        clear(p);
        int next=progress(p)+1;
        Campaign.data(p).putInt(STEP,next);
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.PLAYERS,.7f,.8f+next*.15f);
        Campaign.hint(p,switch (next) {
            case 1 -> "Rook  /  Second bearing. East lamp, farther north.";
            case 2 -> quiet(p) ? "Rook  /  Two jammers. Aim at each spark and hold Sneak."
                    : "Rook  /  Contact! Fight or sneak within five blocks and aim to jam.";
            case 3 -> challenged(p) ? "Rook  /  Kesh heard that. One more sentry before the arch."
                    : "Rook  /  Quiet so far. Jam the other one to slip past Praxis.";
            case 4 -> challenged(p) ? "Kesh  /  Leave the droid, Knight. Praxis needs those flight logs."
                    : "Rook  /  Find Vex just south of the arch. Stay out of the arena.";
            case 5 -> "Vex  /  Splendid. I’m a passenger in a wrist radio. South, please. Duck under that beam!";
            default -> "Vex  /  I found an order from berth seven. Take me to Ilum.   /story";
        });
    }

    private void recover(ServerPlayer p,int step,BlockPos at) {
        boolean lamp=step<2, sentry=step==2 || step==3;
        var world=p.serverLevel();
        if (sentry) {
            if (quiet(p)) clearGuard();
            else if (at.closerToCenterThan(p.position(),22)) watch(p,at);
        }
        if (step==4 && challenged(p)) {
            intercept(p,at);
            return;
        }
        clearDuel();
        if (step==4 && vex==0 && at.closerToCenterThan(p.position(),24)) project(p,at);

        Vec3 point=lamp ? Vec3.atCenterOf(at.offset(step==0?-2:2,2,0))
                : guard!=null ? guard.getBoundingBox().getCenter() : Vec3.atBottomCenterOf(at).add(0,1.3,0);
        Vec3 ray=point.subtract(p.getEyePosition());
        if (p.tickCount%4==0) {
            world.sendParticles(p,ParticleTypes.ELECTRIC_SPARK,true,point.x,point.y,point.z,9,.23,.3,.23,.025);
            world.sendParticles(p,ParticleTypes.END_ROD,true,point.x,point.y+1,point.z,3,.1,.3,.1,.015);
        }
        boolean close=ray.lengthSqr()<=25;
        boolean aligned=close && ray.normalize().dot(p.getLookAngle())>.963;
        if (!aligned || !p.isShiftKeyDown() || !p.onGround()) {
            focus=0;
            if (close && p.tickCount%10==0)
                p.displayClientMessage(Component.literal(aligned ? "§bHold Sneak to link" : "Aim at the sparks"),true);
            return;
        }
        int duration=lamp?24:sentry?28:40;
        if (++focus%4==0) {
            int bars=focus*10/duration;
            p.displayClientMessage(Component.literal("§b"+(lamp?"Bearing":sentry?"Override":"Reboot")+"   "
                    +"◆".repeat(bars)+"◇".repeat(10-bars)),true);
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(),SoundSource.PLAYERS,.45f,.72f+.1f*bars);
        }
        if (focus>=duration) complete(p);
    }

    private void intercept(ServerPlayer p,BlockPos at) {
        if (kesh!=null && (!kesh.isAlive() || !at.closerToCenterThan(kesh.position(),28))) clearDuel();
        if (kesh!=null || !at.closerToCenterThan(p.position(),20) || p.tickCount%10!=0) return;
        // Stay on the road even if another Knight is already fighting here.
        for (int dz=2;dz<=10;dz+=2) for (int dx : new int[]{0,-2,2}) {
            kesh=Praxis.deploy(p.serverLevel(),at.offset(dx,0,dz),Praxis.Blade.RUNNER,"Kesh",36,other->other==p,p);
            if (kesh!=null) return;
        }
    }

    private void clearDuel() {
        if (kesh!=null) kesh.discard();
        kesh=null;
    }

    private void project(ServerPlayer p, BlockPos at) {
        var d=ModEntities.B1.get().create(p.serverLevel());
        if (d==null) return;
        d.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,32);
        d.setNoAi(true);
        d.setNoGravity(true);
        d.setCustomName(Component.literal("§bK4-VEX  §7/  Offline"));
        d.setCustomNameVisible(true);
        vex=d.getId();
        p.connection.send(new ClientboundAddEntityPacket(d));
        var values=d.getEntityData().getNonDefaultValues();
        if (values!=null) p.connection.send(new ClientboundSetEntityDataPacket(vex,values));
    }

    private void watch(ServerPlayer p,BlockPos at) {
        var level=p.serverLevel();
        if (guard!=null && (!guard.isAlive() || !at.closerToCenterThan(guard.position(),12))) clearGuard();
        if (guard==null) {
            if (p.tickCount%10!=0) return;
            var d=ModEntities.B1.get().create(level);
            if (d==null) return;
            d.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
            if (!level.noCollision(d) || !level.getBlockState(at.below()).isSolid()) return;
            d.setNoAi(true); // aim only at the assigned knight, even when another squad crosses the road
            d.setPersistenceRequired();
            d.getPersistentData().putUUID(WATCH,p.getUUID());
            d.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Arsenal.KESTREL.get()));
            d.setDropChance(EquipmentSlot.MAINHAND,0);
            d.setCustomName(Component.literal("§cPraxis  /  Sentry"));
            if (!level.addFreshEntity(d)) return;
            guard=d;
            charge=0;
        }
        guard.lookAt(p,25,30);
        guard.setYHeadRot(guard.getYRot());
        guard.setYBodyRot(guard.getYRot());
        if (p.isCreative() || !guard.hasLineOfSight(p)) { charge=0; return; }
        if (++charge==24) guard.playSound(SoundEvents.CROSSBOW_LOADING_END,.7f,1.15f);
        if (charge==44) {
            PlasmaBolt.fire(guard,p.getBoundingBox().getCenter().subtract(guard.getEyePosition()).normalize(),0);
            charge=0;
        }
    }

    private void extract(ServerPlayer p,BlockPos at) {
        var level=p.serverLevel();
        if (links(p)==SCANS.length) {
            if (p.onGround() && at.closerToCenterThan(p.position(),4)) complete(p);
            return;
        }
        int n=links(p);
        boolean low=n==1;
        double z=at.getZ()+.5, y=low?73.42:74.67;
        if (p.tickCount%4==0) {
            for (int x=-3; x<=3; x++) {
                level.sendParticles(p,LASER,true,x+.5,y,z,6,.27,.01,.01,0);
            }
            double pulse=.5+3.25*Math.sin(level.getGameTime()*.13);
            level.sendParticles(p,ParticleTypes.ELECTRIC_SPARK,true,pulse,y,z,6,.08,.045,.02,.035);
            p.displayClientMessage(Component.literal("§b"+(low?"Jump over":"Sneak under")+" the beam at Z "+at.getZ()
                    +"   §f"+(p.getZ()>z+1?"Turn back":"Head south")),true);
        }
        if (Math.abs(p.getX()-.5)>3.4 || Math.abs(p.getZ()-z)>.8 || p.getAbilities().flying || p.isFallFlying()) return;
        boolean passed=low ? !p.onGround() && p.getY()>y && p.getY()<75
                : p.onGround() && Math.abs(p.getY()-73)<.4 && p.isShiftKeyDown();
        if (passed) {
            Campaign.data(p).putInt(LINK,n+1);
            p.playNotifySound(SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,.7f,1+n*.22f);
            Campaign.hint(p,switch (n) {
                case 0 -> "Vex  /  Next beam’s at your ankles. I recommend a jump.";
                case 1 -> "Vex  /  One more. Keep your head down.";
                default -> "Rook  /  You’re clear. Meet us at the landing pad.";
            });
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof SaberDuelist fighter && e.getSource().getEntity() instanceof ServerPlayer p) {
            var run=runs.get(p);
            if (run!=null && run.kesh==fighter) {
                run.kesh=null;
                Campaign.data(p).putBoolean(CLEARED,true);
                Campaign.hint(p,"Rook  /  Kesh is down. Face Vex and hold Sneak to reboot.");
            }
            return;
        }
        if (!(e.getEntity() instanceof BattleDroid d) || !d.getPersistentData().hasUUID(WATCH)) return;
        if (d.level().getPlayerByUUID(d.getPersistentData().getUUID(WATCH)) instanceof ServerPlayer p) {
            var run=runs.get(p);
            if (run!=null && run.guard==d) {
                Campaign.data(p).putBoolean(ALARM,true);
                run.guard=null; // let the normal death animation play
                run.complete(p);
            }
        }
    }

    @SubscribeEvent public static void load(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() && e.getEntity() instanceof BattleDroid d && d.getPersistentData().hasUUID(WATCH))
            e.setCanceled(true);
    }

    private void clearGuard() {
        if (guard!=null) guard.discard();
        guard=null;
    }

    private void clear(ServerPlayer p) {
        clearGuard();
        clearDuel();
        if (vex!=0 && p.connection!=null) p.connection.send(new ClientboundRemoveEntitiesPacket(vex));
        vex=focus=0;
    }

    @SubscribeEvent public static void cleanup(TickEvent.ServerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END) return;
        runs.entrySet().removeIf(entry->{
            var run=entry.getValue();
            if (run.seen==e.getServer().getTickCount()) return false;
            run.clear(entry.getKey());
            return true;
        });
    }

    @SubscribeEvent public static void stop(ServerStoppedEvent e) { runs.clear(); }
    private RedSand() {}
}
