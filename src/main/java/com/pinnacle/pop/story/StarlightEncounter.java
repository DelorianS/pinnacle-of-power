package com.pinnacle.pop.story;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.trials.JediTrials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.pinnacle.pop.story.Campaign.*;
import static com.pinnacle.pop.story.Starlight.*;
import static com.pinnacle.pop.story.Starlight.Beat.*;

/** Only complete beats are durable. A live spark, a partial hold and the current duel belong to one visit. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class StarlightEncounter {
    private static final Map<ServerPlayer,StarlightEncounter> runs=new HashMap<>();
    static final DustParticleOptions GOLD=dust(1,.68f,.08f), BLUE=dust(.17f,.9f,1), RED=dust(1,.08f,.13f);
    private final Beat step;
    private int seen,held,beats,elapsed,actor,clock;
    private StarlightDuel fight;

    private StarlightEncounter(Beat b) { step=b; }
    private static DustParticleOptions dust(float r,float g,float b) {
        return new DustParticleOptions(new Vector3f(r,g,b),1.45f);
    }

    static void tick(ServerPlayer p) {
        Beat b=beat(p);
        if (b==null || !begun(p) || !p.isAlive() || p.isSpectator() || p.isSleeping() || p.isPassenger()
                || !here(p,b)) return;
        if (HangarLift.onRoof(p)) return;
        if (at(p,StorySite.VAULT)) {
            if (p.tickCount%3==0) sky(p);
            // A hand offered at the ruins or the gate comes back once, even across a reconnect.
            if (p.getY()<91 && p.getDeltaMovement().y<0 && !data(p).getBoolean("caught")
                    && chose(p,sith(p) ? RYN_ALIVE : DAREN)
                    && p.getY()>80) {
                Vec3 pull=new Vec3(.5,97,12.5).subtract(p.position()).multiply(1,0,1);
                p.setDeltaMovement(pull.scale(1.0/Math.max(16,pull.length())).add(0,1.65,0));
                p.hurtMarked=true;
                p.resetFallDistance();
                data(p).putBoolean("caught",true);
                hint(p,sith(p) ? "Ryn  /  An apprentice is good for something after all."
                        : "Daren  /  One hand to catch the fallen. We’re even.");
            }
        }
        if (!b.pos.closerToCenterThan(p.position(),65)) return;
        var run=runs.computeIfAbsent(p,k->new StarlightEncounter(b));
        if (run.step!=b) { clear(p); return; }
        run.seen=p.server.getTickCount();
        run.update(p);
    }

    private void update(ServerPlayer p) {
        elapsed++;
        if (elapsed==1) project(p);
        if (step.kind==Kind.RUN) { carry(p); return; }
        if (elapsed%4==0) mark(p,step.pos,step.kind==Kind.CHOICE ? GOLD : BLUE);
        boolean close=step.pos.closerToCenterThan(p.position(),2.8);
        if (step.kind==Kind.CHOICE) {
            if (present(p,step) && elapsed%25==0) flash(p,"§6/story  •  "+step.objective);
            return;
        }
        if (step.kind==Kind.DUEL && !quiet(p)) {
            if (!step.pos.closerToCenterThan(p.position(),fight==null ? 12 : 28)) {
                if (fight!=null) { fight.close(); fight=null; }
                return;
            }
            if (fight==null) fight=new StarlightDuel(p,step);
            if (fight.tick()) advance(p,step);
            return;
        }
        if (fight!=null) { fight.close(); fight=null; }
        if (!close) { held=beats=clock=0; return; }
        switch (step.kind) {
            case PULSE, DUEL -> pulse(p);
            case GUARD -> guard(p);
            case LINK, CORE -> {
                int need=step==HEART ? 70 : 28;
                held=p.isShiftKeyDown() && p.onGround() ? held+1 : 0;
                if (step==HEART && held>0) {
                    ring(p,Vec3.atBottomCenterOf(step.pos).add(0,held*.045,0),6-held*.08,sith(p)?RED:BLUE);
                    if (held%12==0) bell(p,.6f+held*.018f);
                }
                meter(p,step.objective,held,need);
                if (held>=need) advance(p,step);
            }
            default -> {}
        }
    }

    // The Ilum rescue, a public log and precise releases in the valley remove individual locks.
    static int locks(ServerPlayer p,Beat b) {
        if (b==BOMB) return Shatterpoint.published(p) ? 1 : 3;
        if (b==MEMORY) return data(p).getInt("echoesBonus")>=2 ? 1 : 3;
        if (b==WEST_FURNACE && chose(p,RYN_ALIVE) || b==DESERTER && trusted(p)) return 1;
        return 3;
    }
    private void pulse(ServerPlayer p) {
        int count=locks(p,step),start=15+beats*6;
        boolean gold=held>=start && held<start+14;
        if (p.isShiftKeyDown() && p.onGround()) {
            if (++held==start) bell(p,1.7f);
            if (held>=start+14) { flash(p,"§cToo late  •  release to reset"); return; }
            if (held>=start) {
                ring(p,p.position().add(0,.3,0),1.6,GOLD);
                flash(p,"§6◆  RELEASE  ◆");
            } else meter(p,"Hold Sneak  "+(beats+1)+"/"+count,held,start);
        } else {
            if (!p.isShiftKeyDown() && p.onGround() && gold) {
                bell(p,1.2f);
                if (++beats>=count) { advance(p,step); return; }
            }
            held=0;
            flash(p,"§bHold Sneak  •  release on gold  "+beats+"/"+count);
        }
    }

    private static Beat origin(Beat b) {
        return switch (b) {
            case EAST_RUIN -> WEST_RUIN;
            case EAST_FURNACE -> WEST_FURNACE;
            default -> MEMORY;
        };
    }
    static BlockPos waypoint(ServerPlayer p,Beat b) {
        var r=runs.get(p);
        if (b.kind==Kind.RUN && (r==null || r.step!=b || r.clock==0)) return origin(b).pos;
        return b.pos;
    }
    private void carry(ServerPlayer p) {
        var start=origin(step).pos;
        if (clock==0 && start.closerToCenterThan(p.position(),3)) {
            clock=step==EAST_RUIN ? 130 : 180;
            bell(p,1.5f);
        }
        if (clock==0) {
            if (elapsed%4==0) mark(p,start,GOLD);
            if (elapsed%20==0) flash(p,"§6Relight the spark at "+start.getX()+", "+start.getZ());
            return;
        }
        if (elapsed%4==0) mark(p,step.pos,BLUE);
        if (step.pos.closerToCenterThan(p.position(),2.7) && p.onGround()) { advance(p,step); return; }
        flash(p,"§b"+step.objective+"  •  "+((clock+19)/20)+"s");
        if (--clock==0) hint(p,"The spark has faded. Return to the gold light to try again.");
    }

    private void guard(ServerPlayer p) {
        int need=step==NAME && data(p).getInt("doubts")>=2 ? 110 : 84;
        int t=++clock%54;
        if (t>=24 && t<=44) {
            if (t==24) bell(p,.65f);
            ring(p,Vec3.atBottomCenterOf(step.pos).add(0,.2,0),.5+(44-t)*.28,RED);
            flash(p,"§c"+(t<35 ? "Shock wave incoming" : "↑  Jump!"));
        } else meter(p,"Hold Sneak",held,need);
        if (t==44 && p.getY()<step.pos.getY()+.35) {
            held=Math.max(0,held-35);
            p.playNotifySound(SoundEvents.SHIELD_BLOCK,SoundSource.PLAYERS,.7f,.65f);
        } else if (p.isShiftKeyDown() && p.onGround() && (t<35 || t>44)) held++;
        if (held>=need) advance(p,step);
    }

    private void project(ServerPlayer p) {
        var at=step.pos;
        actor=switch(step) {
            case CONTACT, BOMB, AID -> Visions.actor(p,Species.SELN_SURVEYOR,at.south(2),"§bSera Korr",145,false);
            case WARBLADE -> Visions.actor(p,Species.KESH_COURIER,at.north(2),"§6Daren Vos",0,false);
            case BREACH, POD -> Visions.actor(p,Species.VELI_GUIDE,at.north(2),"§bMaster Irin",0,true);
            case APPRENTICE -> Visions.actor(p,Species.VEYR_NAVIGATOR,at.west(2),"§cRyn",-75,false);
            case CALL -> Visions.actor(p,Species.SELN_SURVEYOR,at.west(2),"§bSera  /  Open channel",-75,true);
            case ASCENDANT -> Visions.actor(p,Species.SELN_SURVEYOR,at.south(10).west(7),"§bSera Korr",180,true);
            case STORM -> chose(p,IRIN) ? Visions.actor(p,Species.VELI_GUIDE,at.west(9),"§bIrin",-90,true) : 0;
            case OVERLOAD -> chose(p,DAREN) ? Visions.actor(p,Species.KESH_COURIER,at.east(9),"§6Daren Vos",90,true) : 0;
            case FRIENDS -> chose(p,RYN_ALIVE) ? Visions.actor(p,Species.VEYR_NAVIGATOR,at.west(9),"§cRyn",-90,true) : 0;
            default -> 0;
        };
    }

    static void ring(ServerPlayer p,Vec3 centre,double radius,DustParticleOptions tint) {
        for (int i=0;i<32;i++) {
            double a=i*Math.PI/16;
            p.serverLevel().sendParticles(p,tint,true,centre.x+Math.cos(a)*radius,centre.y,
                    centre.z+Math.sin(a)*radius,1,0,0,0,0);
        }
    }
    private static void sky(ServerPlayer p) {
        var world=p.serverLevel();
        world.sendParticles(p,ParticleTypes.END_ROD,true,.5,111,-23,10,6,6,1,.018);
        for (int i=0;i<3;i++) {
            double t=p.tickCount*.035+i*Math.PI*2/3;
            world.sendParticles(p,sith(p) ? RED : BLUE,true,.5+7*Math.cos(t),113+7*Math.sin(t),-19.5,6,.14,.14,.14,.02);
        }
    }
    private static void mark(ServerPlayer p,BlockPos pos,DustParticleOptions tint) {
        p.serverLevel().sendParticles(p,tint,true,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,10,.18,.65,.18,.02);
    }
    static void finish(ServerPlayer p) {
        var tint=sith(p) ? RED : BLUE;
        for (int i=0;i<14;i++) ring(p,new Vec3(.5,97.5+i,.5),1+i*.65,tint);
        p.serverLevel().sendParticles(p,ParticleTypes.FIREWORK,true,.5,102,.5,210,.55,3,.55,.4);
        p.playNotifySound(SoundEvents.END_PORTAL_SPAWN,SoundSource.PLAYERS,.45f,sith(p)?.72f:1.24f);
    }
    private static void meter(ServerPlayer p,String label,int now,int max) {
        int n=Math.min(10,10*now/max);
        flash(p,"§b"+label+"   §f"+"◆".repeat(n)+"§8"+"◇".repeat(10-n));
    }
    static void flash(ServerPlayer p,String text) { p.displayClientMessage(Component.literal(text),true); }
    static void bell(ServerPlayer p,float pitch) {
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.75f,pitch);
    }

    static List<net.minecraft.world.entity.Mob> opponents(ServerPlayer p) {
        var run=runs.get(p);
        return run==null || run.fight==null ? List.of() : run.fight.opponents();
    }

    static void clear(ServerPlayer p) {
        var r=runs.remove(p);
        if (r==null) return;
        if (r.fight!=null) r.fight.close();
        if (r.actor!=0 && p.connection!=null) p.connection.send(new ClientboundRemoveEntitiesPacket(r.actor));
    }
    @SubscribeEvent public static void cleanup(TickEvent.ServerTickEvent e) {
        if (e.phase!=TickEvent.Phase.END || runs.isEmpty()) return;
        for (var p:List.copyOf(runs.keySet())) if (runs.get(p).seen!=e.getServer().getTickCount()) clear(p);
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) {
        for (var p:List.copyOf(runs.keySet())) clear(p);
    }
}
