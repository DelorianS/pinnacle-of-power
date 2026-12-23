package com.pinnacle.pop.holonet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.city.NightLife;
import net.minecraft.world.entity.EntityType;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.kessel.WookieeMiner;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.registry.ModEntities;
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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static com.pinnacle.pop.holonet.LocalCycle.*;
import static com.pinnacle.pop.life.Species.*;

/** A cast is shared by everyone at a venue. It owns no chunks, inventory or save records. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class StreetLife {
    public static final String EXTRA="pop_street_cast";
    private static final Species[] CAST={KESH_COURIER,DUROS_PILOT,RODIAN_MECHANIC,VELI_GUIDE,AQUALISH_STEVEDORE,VEYR_NAVIGATOR};
    private static final int[] MELODY={0,7,12,15,14,7,10,5,0,7,12,19,17,15,10,7};
    private StreetLife() {}

    public static boolean retire(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level) || mob.tickCount%20!=0) return false;
        if (mob.getTags().contains(PortWork.WORKER)) return PortWork.retire(mob,level);
        if (mob.getTags().contains(Shipmates.TAG)) return Shipmates.retire(mob,level);
        var tag=mob.getPersistentData();
        var cycle=at(level,0);
        if (cycle==null || !cycle.name().equals(tag.getString("play"))
                || !level.hasNearbyAlivePlayer(mob.getX(),mob.getY(),mob.getZ(),64)
                || !BlockPos.of(tag.getLong("venue")).closerToCenterThan(mob.position(),44)) {
            mob.discard();
            return true;
        }
        return false;
    }
    private static boolean close(ServerLevel level,BlockPos at) {
        return level.isPositionEntityTicking(at) && level.hasNearbyAlivePlayer(at.getX(),at.getY(),at.getZ(),40);
    }

    private static Mob cast(ServerLevel level,BlockPos stage,int role,BlockPos mark,Species kind,String name) {
        return actor(level,stage,role,mark,kind==null?ModEntities.MINER.get():kind.type(),name);
    }
    private static Mob actor(ServerLevel level,BlockPos stage,int role,BlockPos mark,EntityType<? extends Mob> type,String name) {
        var id=UUID.nameUUIDFromBytes(("street/"+level.dimension().location()+"/"+stage.asLong()+"/"+role).getBytes(StandardCharsets.UTF_8));
        if (level.getEntity(id) instanceof Mob m) return m;
        if (!level.isPositionEntityTicking(mark)) return null;
        Mob actor=type.create(level);
        if (actor==null) return null;
        for (int x:new int[]{0,1,-1,2,-2}) for (int y:new int[]{0,1,-1,2,-2}) {
            var pos=mark.offset(x,y,0);
            if (!level.isPositionEntityTicking(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)
                    || !level.getFluidState(pos).isEmpty()) continue;
            actor.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            if (!level.noCollision(actor) || !level.getEntities(actor,actor.getBoundingBox()).isEmpty()) continue;
            actor.setUUID(id);
            actor.setPersistenceRequired();
            actor.addTag(EXTRA);
            actor.getPersistentData().putString("play",at(level,0).name());
            actor.getPersistentData().putLong("venue",stage.asLong());
            if (actor instanceof WookieeMiner miner) miner.traveller(role%3);
            if (!name.isEmpty()) actor.setCustomName(Component.literal(name));
            return level.addFreshEntity(actor)?actor:null;
        }
        return null;
    }
    private static void walk(Mob m,BlockPos to) {
        if (m==null || !m.level().hasChunkAt(to) || to.closerToCenterThan(m.position(),1.6)) return;
        if (m.getNavigation().isDone()) m.getNavigation().moveTo(to.getX()+.5,to.getY(),to.getZ()+.5,.78);
    }
    private static void parade(ServerLevel l,BlockPos stage,int count,int length,String lead,String crew,boolean reverse) {
        if (!close(l,stage)) return;
        for (int i=0;i<count;i++) {
            int lane=(i%2==0?-2:2);
            var from=stage.offset(lane,0,-i/2*2);
            var to=from.north(length);
            boolean outbound=(l.getDayTime()/360)%2==0 ^ reverse;
            var mark=reverse?to:from;
            var m=at(l,0)==COURT && i>0
                    ? actor(l,stage,i,mark,ModEntities.NABOO_SECURITY.get(),crew)
                    : cast(l,stage,i,mark,CAST[i%CAST.length],i==0?lead:crew);
            walk(m,outbound?to:from);
        }
    }
    private static void band(ServerLevel l,BlockPos stage,boolean lights) {
        if (!close(l,stage)) return;
        int step=(int)(l.getGameTime()/10%16);
        for (int i=0;i<2;i++) {
            var at=stage.offset(i*2,0,0);
            var player=cast(l,stage,i,at,i==0?DUROS_PILOT:VEYR_NAVIGATOR,i==0?"Seli • Chimes":"Orr • Bass");
            if (player==null || i==1 && step%4!=0) continue;
            player.swing(InteractionHand.MAIN_HAND,true);
            int n=MELODY[step];
            l.playSound(null,player.blockPosition(),i==0?SoundEvents.NOTE_BLOCK_CHIME.value():SoundEvents.NOTE_BLOCK_BASS.value(),
                    SoundSource.RECORDS,.45f,(float)Math.pow(2,(n-12)/12.0));
            l.sendParticles(ParticleTypes.NOTE,player.getX(),player.getEyeY()+.55,player.getZ(),0,n/24.0,0,0,1);
        }
        if (lights) {
            double angle=step*Math.PI/8;
            l.sendParticles(ParticleTypes.END_ROD,stage.getX()+5*Math.cos(angle),stage.getY()+2,stage.getZ()+5*Math.sin(angle),6,.2,.45,.2,.055);
            if (step==0) l.playSound(null,stage,SoundEvents.FIREWORK_ROCKET_TWINKLE,SoundSource.AMBIENT,.4f,1.1f);
        }
    }
    private static void quarrel(ServerLevel level,BlockPos at) {
        if (!close(level,at)) return;
        var left=cast(level,at,0,at.west(),AQUALISH_STEVEDORE,"Freight hauler");
        var right=cast(level,at,1,at.east(),RODIAN_MECHANIC,"Dock mechanic");
        if (left==null || right==null) return;
        boolean turn=level.getGameTime()%40==0;
        var a=turn?left:right;
        var b=turn?right:left;
        a.getLookControl().setLookAt(b,90,90);
        if (a.distanceToSqr(b)>6) { walk(a,b.blockPosition());return; }
        a.swing(InteractionHand.MAIN_HAND,true);
        b.knockback(.23,a.getX()-b.getX(),a.getZ()-b.getZ());
        level.sendParticles(ParticleTypes.CRIT,b.getX(),b.getEyeY(),b.getZ(),5,.14,.08,.14,.09);
        b.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK,.52f,.95f);
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel l)
                || l.players().isEmpty() || l.getGameTime()%10!=0) return;
        var play=at(l,0);
        if (play==null) return;
        var diner=new BlockPos(NightLine.Stop.DINER.x()-5,-57,18);
        if (play==BUSK) band(l,diner,false);
        if (play==FESTIVAL || play==CONCERT) band(l,Naboo.PORT.offset(-5,0,-6),play==FESTIVAL);
        if (l.getGameTime()%20!=0) return;
        switch (play) {
            case RAID -> {
                for (var stop:NightLine.STOPS) {
                    var platform=new BlockPos(stop.x(),-57,20);
                    if (!close(l,platform)) continue;
                    for (int side:new int[]{-1,1}) {
                        var at=platform.offset(side*6,0,side<0?0:5);
                        var guard=actor(l,platform,side,at,ModEntities.CORUSCANT_GUARD.get(),"Watch • Inspection");
                        if (guard!=null && guard.getTarget()==null) walk(guard,at.offset(-side*10,0,0));
                    }
                }
            }
            case RUSH,MARKET -> {
                for (var stop:NightLine.STOPS) {
                    var platform=new BlockPos(stop.x(),-57,19);
                    if (!close(l,platform)) continue;
                    if (play==MARKET) {
                        if (stop.vendor==null) continue;
                        l.sendParticles(ParticleTypes.WAX_ON,stop.x()+.5,-54.6,8,12,2,.3,.6,.02);
                        var stall=cast(l,platform,0,platform.offset(-3,0,-6),stop.vendor,"Night stall • 20% off local stock");
                        if (stall!=null && !stall.isNoAi()) {
                            stall.addTag(NightLife.COUNTER);
                            stall.setInvulnerable(true);
                            stall.setNoAi(true);
                            stall.setCustomNameVisible(true);
                        }
                    } else {
                        for (int i=0;i<6;i++) {
                            var mark=platform.offset(i*2-5,0,i%2==0?0:7);
                            var m=cast(l,platform,i,mark,CAST[i],"");
                            walk(m,mark.offset((l.getGameTime()/160+i)%2==0?-3:3,0,0));
                        }
                    }
                }
            }
            case CARAVAN,RETURN -> parade(l,sands(l,0,61),5,23,"Water master","Caravan hand",play==RETURN);
            case BRAWL -> quarrel(l,sands(l,-8,25));
            case COURT -> parade(l,Naboo.PORT,6,20,"Royal herald","Theed honour guard",false);
            case SHIFT,NIGHT,TRANSFER -> parade(l,Kessel.PORT,5,19,play==TRANSFER?"Prison warden":"Shift boss",
                    play==TRANSFER?"Prisoner • ore detail":"Spice hauler",play==NIGHT);
            case ALARM -> {
                var gate=Kessel.GATE;
                if (close(l,gate)) {
                    l.sendParticles(ParticleTypes.LAVA,gate.getX(),gate.getY()+3,gate.getZ(),6,2,.2,.2,.02);
                    l.playSound(null,gate,SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(),SoundSource.BLOCKS,.8f,l.getGameTime()%40==0?1.6f:1);
                }
            }
        }
        if (LocalCycle.schedule(l.dimension().location()).contains(BUSK) && close(l,diner))
            visitors(l,diner.east(9),1);
        if (play==COURT || play==CONCERT || play==FESTIVAL || play==CURFEW) visitors(l,Naboo.PORT.west(6),0);
        if (play==CARAVAN || play==RETURN || play==BRAWL || play==STORM) visitors(l,sands(l,-5,31),2);
    }

    private static BlockPos sands(ServerLevel l,int dx,int dz) {
        return new BlockPos(TatooineTowns.EISLEY+dx,TatooineTowns.portFloor(l)+1,TatooineTowns.LATITUDE+dz);
    }
    private static void visitors(ServerLevel level,BlockPos at,int index) {
        if (!close(level,at)) return;
        boolean free=false;
        for (var p:level.players()) if (!p.isSpectator() && at.closerToCenterThan(p.position(),40)) {
            if (Reputation.rescued(p)) free=true;
            if (Reputation.dark(p) && p.distanceToSqr(Vec3.atCenterOf(at))<196) {
                var fixer=cast(level,at,8,at.east(2),SELN_SURVEYOR,"Venn • Fixer");
                if (fixer!=null && fixer.distanceToSqr(p)>6) walk(fixer,p.blockPosition());
            }
        }
        if (free) cast(level,at,index,at,null,"");
    }
    public static void reunion(ServerPlayer p,WookieeMiner miner) {
        String text=!Reputation.rescued(p)?"I owe my freedom to a stranger on Kessel.":switch(miner.index()) {
            case 1 -> "You made it, "+p.getScoreboardName()+"! Three bowls of stew every night. I still order a fourth for you.";
            case 2 -> "Hear that, "+p.getScoreboardName()+"? No sirens. Just the engines warming up.";
            default -> "I planted a tree for you, "+p.getScoreboardName()+". It’s already taller than Korruk.";
        };
        p.sendSystemMessage(Component.literal("§6"+miner.getName().getString()+"   §7"+text));
    }
    public static String greeting(Inhabitant n) {
        if (!n.getTags().contains(EXTRA)) return null;
        if (n.getName().getString().startsWith("Venn")) return "You’ve got the eyes for guild work. Check the HoloNet, then see the cantina broker.";
        var play=at(n.level(),0);
        return play==null?null:switch (play) {
            case BRAWL -> "That berth was mine. Ask the other pilot where he put my cargo!";
            case ALARM,SHIFT,NIGHT,TRANSFER -> "They count us going in. They weigh the carts coming out.";
            case MARKET -> "Twenty off the hundred on local stock. Talk to the counter staff before dawn.";
            case COURT -> "Clear a path, please. The royal party is due on the avenue.";
            case CARAVAN,RETURN -> "We lost two cisterns to the sand. The rest goes straight to the bazaar.";
            default -> play.detail;
        };
    }
}
