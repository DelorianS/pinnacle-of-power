package com.pinnacle.pop.holonet;

import com.pinnacle.pop.bounty.Assassin;
import com.pinnacle.pop.exile.ExileWorlds;
import com.pinnacle.pop.law.Police;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.story.Starlight;
import com.pinnacle.pop.trials.Gathering;
import com.pinnacle.pop.trials.Ilum;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

public final class LivingForce {
    private static final String STAIN="pop_dark_resonance";
    private static final Map<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final DustParticleOptions ASH=new DustParticleOptions(new Vector3f(.87f,.05f,.015f),.62f);
    private static final DustParticleOptions ICE=new DustParticleOptions(new Vector3f(.26f,.86f,1),.8f);
    private LivingForce() {}
    private static final class Session {
        Vec3 still;
        int finish,nextThreat,nextEcho;
        String world;
    }
    static int shadow(ServerPlayer p) {
        return Reputation.dark(p)?Math.min(3,PowerData.root(p).getInt(STAIN)/1200):0;
    }
    public static boolean tomb(Player p) {
        var key=p.level().dimension();
        return (key==ExileWorlds.MORABAND || key==ExileWorlds.DATHOMIR)
                && ExileWorlds.shrine(key).closerToCenterThan(p.position(),26);
    }
    private static boolean ice(Player p) {
        return p.level().dimension().location().equals(TrialGenerator.ILUM) && Ilum.DAIS.closerToCenterThan(p.position(),22);
    }
    static boolean sensitive(ServerPlayer p) {
        return com.pinnacle.pop.power.Playtest.active(p) || Campaign.forceRank(p)>0 || Campaign.sorcery(p) || Reputation.dark(p) || Campaign.jediKnight(p);
    }
    static int begin(ServerPlayer p) {
        if (!sensitive(p) || p.isPassenger() || !p.onGround() || Police.detained(p) || p.isSpectator()) {
            p.sendSystemMessage(Component.literal("§7Meditation requires Force training and solid ground."));
            return 0;
        }
        var s=sessions.computeIfAbsent(p,k->new Session());
        if (s.still!=null || !p.isAlive()) return 0;
        s.still=p.position();
        s.world=p.level().dimension().location().toString();
        s.finish=p.tickCount+60;
        p.displayClientMessage(Component.literal("§bBreathe in. Stay still for three seconds."),true);
        return 1;
    }
    static String echo(ServerPlayer p) {
        if (ice(p)) {
            if (Gathering.helped(p)) return "Two sets of footprints leave the crystal chamber. Daren remembers your hand.";
            if (Gathering.keptShard(p)) return "The missing shard still sings in your pocket. A second voice falls quiet.";
            return "Beneath the ice, a crystal answers each breath.";
        }
        if (tomb(p)) {
            if (Reputation.dark(p)) return shadow(p)>=2?"You brought the tomb with you. Listen to your pulse.":"The stone speaks your name. It wants an heir.";
            return Reputation.rescued(p)?"The chains rattle. Three voices answer you from beyond the gate.":"A blade ignites in an empty hall. You let the sound pass.";
        }
        if (!Starlight.ending(p).isEmpty()) return "A final signal circles the Vault. “"+Starlight.ending(p)+".”";
        return Reputation.dark(p)?"A red sun in a black mirror. Your reflection turns first.":"The stars fall into place. A route appears between them.";
    }
    private static void vision(ServerPlayer p) {
        var next=LocalCycle.at(p.level(),1);
        if (next==null) next=LocalCycle.at(com.pinnacle.pop.city.Coruscant.CITY,
                p.server.overworld().getDayTime(),1);
        p.sendSystemMessage(Component.literal("§b✦  §f"+echo(p)+"\n§7"+(LocalCycle.at(p.level(),0)==null?"Coruscant   •   ":"")+
                next.hour()+"   §6"+next.title+"\n§7"+next.detail));
        p.playNotifySound(SoundEvents.BEACON_ACTIVATE,SoundSource.AMBIENT,.38f,Reputation.dark(p)?.58f:1.55f);
    }

    static void tick(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive()) { sessions.remove(p);return; }
        boolean dark=Reputation.dark(p);
        var root=PowerData.root(p);
        int stain=root.getInt(STAIN);
        if (dark) {
            boolean casting=PowerData.cooldownLeft(p,Powers.FORCE_CHOKE)>0 || PowerData.cooldownLeft(p,Powers.FORCE_LIGHTNING)>0;
            if (stain<3600) root.putInt(STAIN,Math.min(3600,stain+(casting || tomb(p)?35:10)));
        } else if (stain>0) root.putInt(STAIN,Math.max(0,stain-40));
        if (!sensitive(p)) { sessions.remove(p);return; }
        var s=sessions.computeIfAbsent(p,k->new Session());
        var l=p.serverLevel();
        int now=p.tickCount,depth=shadow(p);
        if (depth>0 && !p.isInvisible() && now%40==1) {
            l.sendParticles(ASH,p.getX(),p.getEyeY(),p.getZ(),depth,.21,.09,.18,.02);
            if (depth>=2) l.sendParticles(ParticleTypes.SMOKE,p.getX(),p.getY()+.7,p.getZ(),depth-1,.26,.32,.2,.01);
            if (depth==3 && now%480==1) p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT,SoundSource.AMBIENT,.25f,.83f);
        }
        if (s.still!=null) {
            if (!s.world.equals(l.dimension().location().toString()) || p.distanceToSqr(s.still)>.16 ||
                    !p.onGround() || p.hurtTime>0 || p.isPassenger() || Police.detained(p)) {
                s.still=null;
                p.displayClientMessage(Component.literal("§7The pattern dissolves."),true);
            } else if (now>=s.finish) {
                s.still=null;
                vision(p);
            } else {
                for (int i=0;i<14;i++) {
                    double a=i*Math.PI/7+now*.04;
                    l.sendParticles(dark?ASH:ICE,p.getX()+Math.cos(a),p.getY()+.16,p.getZ()+Math.sin(a),1,0,0,0,0);
                }
                return;
            }
        }
        if (now>=s.nextThreat && now%20==1) {
            for (var m:l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(16),
                    mob->mob.isAlive() && mob.getTarget()==p && !(mob instanceof Assassin))) {
                if (!m.isInvisible() && p.hasLineOfSight(m)) continue;
                var direction=Direction.getNearest(m.getX()-p.getX(),0,m.getZ()-p.getZ());
                p.displayClientMessage(Component.literal("§dA hidden presence   •   "+direction.getName()),true);
                p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.6f,.64f);
                s.nextThreat=now+240;
                return;
            }
        }
        if (now>=s.nextEcho && (tomb(p)||ice(p))) {
            s.nextEcho=now+800;
            p.displayClientMessage(Component.literal((dark?"§c":"§b")+echo(p)),true);
            p.playNotifySound(tomb(p)?SoundEvents.SOUL_ESCAPE:SoundEvents.AMETHYST_BLOCK_RESONATE,SoundSource.AMBIENT,.7f,dark?.6f:1.1f);
            if (ice(p)) return;
            BlockPos center=ExileWorlds.shrine(l.dimension());
            l.sendParticles(dark?ASH:ICE,center.getX()+.5,center.getY()+1.6,center.getZ()+.5,55,1.9,1.2,1.9,.05);
        }
    }
}
