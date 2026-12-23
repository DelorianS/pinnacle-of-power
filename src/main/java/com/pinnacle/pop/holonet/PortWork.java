package com.pinnacle.pop.holonet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.PortMarkets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static com.pinnacle.pop.holonet.Dockwire.*;
import static com.pinnacle.pop.mmo.GalacticFaction.*;

/** The crew belongs to the port. Clues and repairs belong to individual players. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class PortWork {
    static final String WORKER="pop_dock_hand";
    private static final Species[] TEAM={Species.DUROS_PILOT,Species.RODIAN_MECHANIC,Species.SELN_SURVEYOR};
    private static final String[] ROLES={"pilot","mechanic","surveyor"};
    private static final String[] FIRST={"Ona","Tek","Fen","Paz","Liss","Uri","Ren","Tess"};
    private static final String[] SHIFT={"Roll call","Loading the freighters","Meal break","Night watch"};
    private static final String[] ACTIVITY={"checking the morning roster","walking freight to the launch lane",
            "sharing a hot meal by the stalls","patrolling the outer berths"};
    enum Job {
        LEAK("A breath of air","A line burst under the deck. Follow the blue vapour and crouch at three leaking seals."),
        CIPHER("The wrong badge","One of the crew copied a customs badge. Listen to the three accounts, then identify the forger."),
        RADIO("Ghost frequency","A pirate jammer is drowning out the pilots. At the apron, tap Sneak on three high chimes to lock the signal.");
        final String title,brief;
        Job(String title,String brief) { this.title=title;this.brief=brief; }
    }

    static int shift(long time) {
        int hour=Math.floorMod(time,24000);
        return hour<2200?0:hour<6400?1:hour<9400?2:hour<13000?1:3;
    }
    static String schedule(ServerLevel l) {
        int s=shift(l.getDayTime());
        return SHIFT[s]+" • Crew "+ACTIVITY[s]+".";
    }
    static String name(Port port,int i) { return FIRST[(port.ordinal()+i*3)%FIRST.length]; }
    static UUID id(Port port,int i) {
        return UUID.nameUUIDFromBytes(("pop:berth/"+port.world+"/"+i).getBytes(StandardCharsets.UTF_8));
    }
    static Job job(ServerPlayer p,Port port) {
        return Job.values()[Math.floorMod(day(p)+port.ordinal(),Job.values().length)];
    }
    static boolean paid(ServerPlayer p,Port port) {
        return data(p).getLong("pay"+port.name())>day(p);
    }
    static boolean working(ServerPlayer p,Port port) {
        return !paid(p,port) && data(p).getLong("shift"+port.name())>day(p);
    }
    static boolean ready(ServerPlayer p,Port port) {
        return working(p,port) && progress(p,port)==3;
    }
    static int progress(ServerPlayer p,Port port) { return data(p).getInt("steps"+port.name()); }
    static int culprit(ServerPlayer p,Port port) {
        return Math.floorMod(p.getUUID().hashCode()+day(p)+port.ordinal(),3);
    }
    static int witnesses(ServerPlayer p,Port port) { return data(p).getInt("interviews"+port.name()); }

    static void start(ServerPlayer p,Port port) {
        if (!atDock(p,port) || working(p,port) || paid(p,port)) return;
        var d=data(p);
        d.putLong("shift"+port.name(),day(p)+1);
        d.putInt("steps"+port.name(),0);
        d.putInt("interviews"+port.name(),0);
        d.remove("beat");
        d.putBoolean("held",p.isShiftKeyDown());
        message(p,job(p,port).brief);
    }

    // The supervisor and two other hands each contradict the forged account.
    static String interview(ServerPlayer p,Port port,int i) {
        var d=data(p);
        d.putInt("interviews"+port.name(),witnesses(p,port)|(1<<i));
        int guilty=culprit(p,port);
        int accused=i==guilty?(i+1)%3:guilty;
        return name(port,i)+" / "+ROLES[i]+"   “"+switch (i) {
            case 0 -> "The badge printer jammed. "+name(port,accused)+" took the spool.";
            case 1 -> "I saw "+name(port,accused)+" with the spare seal.";
            default -> "That print in the customs wax belongs to "+name(port,accused)+".";
        }+"”";
    }
    static void accuse(ServerPlayer p,Port port,int suspect) {
        if (!atDock(p,port) || !working(p,port) || job(p,port)!=Job.CIPHER
                || ready(p,port) || witnesses(p,port)!=7) return;
        if (suspect==culprit(p,port)) advance(p,port,3);
        else {
            data(p).putInt("interviews"+port.name(),0);
            message(p,"Wrong badge. Compare the accounts again. Two witnesses agree.");
        }
    }
    private static void advance(ServerPlayer p,Port port,int n) {
        data(p).putInt("steps"+port.name(),n);
        p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.PLAYERS,.85f,.9f+n*.25f);
        if (n==3) message(p,"The dock is clear. Open Dockwire to choose who gets the recovered transponder.");
    }
    static void settle(ServerPlayer p,Port port,boolean crimson) {
        if (!atDock(p,port) || !ready(p,port)) return;
        var d=data(p);
        d.putLong("pay"+port.name(),day(p)+1);
        d.putBoolean("side"+port.name(),crimson);
        d.putInt("jobs",d.getInt("jobs")+1);
        int pay=crimson?155:100;
        Credits.add(p,pay);
        GalacticProfile.addReputation(p,crimson?CRIMSON_SYNDICATE:GALACTIC_AUTHORITY,40,"Berth cleared");
        GalacticLevel.award(p,30);
        Shipmates.bond(p,crimson);
        Quests.refresh(p);
        Manifest.publish(p,port,crimson);
        message(p,(crimson?"Crimson has the codes.":"The port union has the codes.")+"  +"+pay+" cr • +30 XP");
    }

    static BlockPos safe(ServerLevel l,BlockPos point) {
        for (int r=0;r<=2;r++) for (int dx=-r;dx<=r;dx++) for (int dz=-r;dz<=r;dz++) {
            if (Math.max(Math.abs(dx),Math.abs(dz))!=r) continue;
            for (int h:new int[]{0,1,-1,2,-2}) {
                var pos=point.offset(dx,h,dz);
                if (!l.isPositionEntityTicking(pos) || !l.getWorldBorder().isWithinBounds(pos)
                        || !l.getBlockState(pos.below()).isFaceSturdy(l,pos.below(),Direction.UP)
                        || !l.getFluidState(pos).isEmpty() || !l.getFluidState(pos.above()).isEmpty()) continue;
                if (l.noCollision(new AABB(pos).expandTowards(0,1,0).deflate(.03))) return pos;
            }
        }
        return null;
    }

    static boolean retire(Mob actor,ServerLevel l) {
        var port=Port.here(l);
        if (port!=null && l.hasNearbyAlivePlayer(actor.getX(),actor.getY(),actor.getZ(),68)
                && port.anchor(l).closerToCenterThan(actor.position(),36)) return false;
        actor.discard();
        return true;
    }

    static void crew(ServerLevel l,Port port) {
        int s=shift(l.getDayTime());
        var dock=port.anchor(l);
        for (int i=0;i<3;i++) {
            UUID uuid=id(port,i);
            int lane=i*3-3;
            var target=switch (s) {
                case 0 -> dock.offset(lane,0,4);
                case 2 -> dock.offset(-5,0,i*2-2);
                case 3 -> {
                    int corner=(int)((l.getDayTime()/160+i)%4);
                    yield dock.offset(corner<2?7:-7,0,corner==0 || corner==3?-6:6);
                }
                default -> dock.offset(lane,0,(l.getDayTime()/240+i)%2==0?-6:6);
            };
            var mark=safe(l,target);
            if (mark==null) mark=safe(l,dock.offset(lane,0,0));
            if (mark==null) continue;
            var entity=l.getEntity(uuid);
            if (entity==null) {
                var hand=TEAM[i].type().create(l);
                if (hand==null) continue;
                hand.setUUID(uuid);
                hand.setCustomName(Component.literal(name(port,i)+" • "+ROLES[i]));
                hand.setPersistenceRequired();
                hand.addTag(StreetLife.EXTRA);
                hand.addTag(WORKER);
                hand.getPersistentData().putInt("role",i);
                hand.moveTo(mark.getX()+.5,mark.getY(),mark.getZ()+.5,180,0);
                if (!l.noCollision(hand) || !l.getEntities(hand,hand.getBoundingBox()).isEmpty()) continue;
                l.addFreshEntity(hand);
            } else if (entity instanceof Inhabitant hand && hand.getTags().contains(WORKER)) {
                if (hand.getPersistentData().getLong("talkUntil")>l.getGameTime()) continue;
                if (!mark.closerToCenterThan(hand.position(),1.6)) {
                    hand.getNavigation().moveTo(mark.getX()+.5,mark.getY(),mark.getZ()+.5,.84);
                } else if (s==2 && (l.getGameTime()/40+i)%4==0) {
                    hand.playSound(SoundEvents.GENERIC_EAT,.45f,1.15f);
                    l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,hand.getX(),hand.getY()+1,hand.getZ(),2,.1,.1,.1,.02);
                } else if ((l.getGameTime()/40+i)%9==0) {
                    hand.swing(InteractionHand.MAIN_HAND,true);
                    hand.speakToVisitor();
                }
            }
        }
    }

    @SubscribeEvent public static void shift(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel l)
                || l.getGameTime()%40!=0 || l.players().isEmpty()) return;
        var port=Port.here(l);
        if (port==null) return;
        var pos=port.market().landing();
        if (l.players().stream().noneMatch(p->!p.isSpectator() && Math.abs(p.getX()-pos.getX())<43 && Math.abs(p.getZ()-pos.getZ())<43)) return;
        if (l.isPositionEntityTicking(pos) && l.hasNearbyAlivePlayer(pos.getX(),port.anchor(l).getY(),pos.getZ(),44)) crew(l,port);
    }

    static void tick(ServerPlayer p,Port port) {
        if (port==null || (p.tickCount%20!=0 && !working(p,port)) || paid(p,port) || !atDock(p,port)) return;
        var d=data(p);
        if (!working(p,port)) {
            if (d.getLong("heard"+port.name())<=day(p)) {
                d.putLong("heard"+port.name(),day(p)+1);
                message(p,port.market().name()+" • "+job(p,port).title+". Talk to the dock crew or use /dockwire.");
                p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(),SoundSource.AMBIENT,.5f,1.3f);
            }
            return;
        }
        int n=progress(p,port);
        if (n>=3) return;
        switch (job(p,port)) {
            case LEAK -> {
                if (p.tickCount%4!=0) return;
                var center=port.anchor(p.serverLevel());
                var at=safe(p.serverLevel(),center.offset((n-1)*5,0,n==1?-5:3));
                if (at==null) at=safe(p.serverLevel(),center);
                if (at==null) return;
                p.serverLevel().sendParticles(p,ParticleTypes.SOUL_FIRE_FLAME,true,at.getX()+.5,at.getY()+.3,at.getZ()+.5,10,.18,.4,.18,.03);
                tip(p,"Seal "+(n+1)+"/3 • Crouch in blue vapour • "+at.getX()+", "+at.getZ());
                if (p.onGround() && p.isShiftKeyDown() && at.closerToCenterThan(p.position(),1.7)) advance(p,port,n+1);
            }
            case CIPHER -> {
                if (p.tickCount%35==0) tip(p,witnesses(p,port)==7?"Two stories agree • Identify the forger in Dockwire":
                        "Talk to the pilot, mechanic and surveyor • "+Integer.bitCount(witnesses(p,port))+"/3");
            }
            case RADIO -> signal(p,port,n,p.serverLevel().getGameTime());
        }
    }
    static void signal(ServerPlayer p,Port port,int n,long now) {
        var d=data(p);
        int phase=(int)(now%48);
        boolean tap=p.isShiftKeyDown() && !d.getBoolean("held");
        d.putBoolean("held",p.isShiftKeyDown());
        if (phase%12==0) p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(),SoundSource.PLAYERS,.8f,phase==36?1.8f:.7f);
        if (phase%4==0) {
            tip(p,"Signal "+n+"/3  •  "+(phase>=36?"§aTap Sneak now":"§7Wait for the high note"));
            p.serverLevel().sendParticles(p,phase>=36?ParticleTypes.WAX_ON:ParticleTypes.ELECTRIC_SPARK,
                    true,p.getX(),p.getY()+.4,p.getZ(),6,.55,.15,.55,.01);
        }
        if (tap && phase>=36 && now/48+1!=d.getLong("beat")) {
            d.putLong("beat",now/48+1);
            advance(p,port,n+1);
        }
    }
    private PortWork() {}
}
