package com.pinnacle.pop.fleet;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.BattleDroid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

import static net.minecraft.commands.Commands.literal;

/** The screen and chat both issue these commands. All selections and marks are resolved server-side. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class CloneOrders {
    private CloneOrders() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var root=literal("clones").executes(c->order(c.getSource().getPlayerOrException(),"status","all"));
        for(String verb:List.of("status","follow","hold","move","focus")) {
            var branch=literal(verb).executes(c->order(c.getSource().getPlayerOrException(),verb,"all"));
            for(String selection:List.of("all","blue","gold","1","2","3","4"))
                branch.then(literal(selection).executes(c->order(c.getSource().getPlayerOrException(),verb,selection)));
            root.then(branch);
        }
        event.getDispatcher().register(root);
    }

    public static boolean selected(FieldClone clone,String group) {
        return group.equals("all") || group.equals(clone.slot()<2 ? "blue" : "gold")
                || group.equals(Integer.toString(clone.slot()+1));
    }

    public static List<FieldClone> squad(Player player) {
        return player.level().getEntitiesOfClass(FieldClone.class,player.getBoundingBox().inflate(96),
                clone->clone.isAlive() && player.getUUID().equals(clone.commander())
                        && clone.distanceToSqr(player)<=96*96)
                .stream().sorted(Comparator.comparingInt(FieldClone::slot)).toList();
    }

    private static int fail(ServerPlayer p,String message) {
        p.displayClientMessage(Component.literal(message).withStyle(s->s.withColor(0xFFBB85)),true);
        return 0;
    }

    private static int order(ServerPlayer p,String verb,String group) {
        if(p.isSpectator() || !p.isAlive()) return 0;
        var squad=squad(p).stream().filter(c->selected(c,group)).toList();
        if(squad.isEmpty()) return fail(p,"No assigned troopers in radio range (96 blocks).");
        if(verb.equals("status")) {
            p.sendSystemMessage(Component.literal("Squad orders  •  ").append(Component.keybind("key.pinnacleofpower.clones"))
                    .append("  •  /clones follow|hold|move|focus [blue|gold|1–4]"));
            for(var clone:squad) {
                String state=clone.focusing() ? "Focusing" : clone.following() ? "Following" : "Guarding";
                p.sendSystemMessage(Component.literal((clone.slot()+1)+"   "+clone.callSign()+"   "+state
                        +"   "+(int)clone.getHealth()+" HP   "+Math.round(p.distanceTo(clone))+" m")
                        .withStyle(s->s.withColor(clone.slot()<2 ? 0x89DFFF : 0xFFCD77)));
            }
            return squad.size();
        }
        BlockPos marker=null;
        BattleDroid priority=null;
        String response;
        switch(verb) {
            case "focus" -> {
                Vec3 eye=p.getEyePosition(), ray=p.getLookAngle().scale(36);
                var hit=ProjectileUtil.getEntityHitResult(p,eye,eye.add(ray),
                        p.getBoundingBox().expandTowards(ray).inflate(1),
                        e->e instanceof BattleDroid d && d.isAlive() && d.getPersistentData().getBoolean(GroundBattle.UNIT)
                                && p.hasLineOfSight(d),36*36);
                if(hit==null) return fail(p,"Aim at a visible invading droid within 36 blocks.");
                priority=(BattleDroid)hit.getEntity();
                response="Priority target • 10 s";
            }
            case "move" -> {
                if(!(p.pick(36,1,false) instanceof BlockHitResult hit) || hit.getType()!=HitResult.Type.BLOCK)
                    return fail(p,"Aim at terrain within 36 blocks.");
                marker=hit.getBlockPos().relative(hit.getDirection());
                var site=GroundBattle.Site.at(p.level().dimension().location());
                if(site!=null && (!marker.closerThan(site.port,48) || marker.getY()<site.port.getY()-5))
                    return fail(p,"Keep your squad within 48 blocks of the port.");
                response="Regroup at "+marker.toShortString();
            }
            case "follow" -> response="Form up";
            case "hold" -> response="Hold position";
            default -> { return 0; }
        }
        int accepted=0;
        var reserved=new HashSet<BlockPos>();
        for(var trooper:squad) {
            if(priority!=null) {
                if(trooper.distanceToSqr(priority)>36*36 || !trooper.hasLineOfSight(priority)) continue;
                trooper.focus(priority);
            } else if(marker!=null) {
                var post=destination(trooper,marker,reserved);
                if(post==null) continue;
                reserved.add(post);
                trooper.positionOrder(post,false);
                p.serverLevel().sendParticles(ParticleTypes.END_ROD,post.getX()+.5,post.getY()+.4,post.getZ()+.5,
                        8,.15,.22,.15,.01);
            } else {
                trooper.positionOrder(trooper.blockPosition(),verb.equals("follow"));
            }
            accepted++;
        }
        if(accepted==0) return fail(p,priority!=null ? "No trooper can see that droid in range." : "No route to that mark.");
        String count=squad.size()==1 ? squad.get(0).callSign() : accepted+"/"+squad.size()+" responding";
        p.displayClientMessage(Component.literal(response+"    •    "+count).withStyle(s->s.withColor(0x91E6FF)),true);
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_HIT,SoundSource.PLAYERS,.6f,1.38f);
        return accepted;
    }

    private static BlockPos destination(FieldClone clone,BlockPos marker,HashSet<BlockPos> reserved) {
        var level=clone.level();
        // Try the closest free footing first. Bound path searches even on a disconnected ledge.
        int attempts=0;
        for(var pos:BlockPos.withinManhattan(marker,2,1,2)) {
            if(reserved.contains(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getFluidState(pos).isEmpty() || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
                    || !level.noCollision(clone,clone.getBoundingBox().move(Vec3.atBottomCenterOf(pos).subtract(clone.position()))))
                continue;
            var path=clone.getNavigation().createPath(pos.immutable(),0);
            if(path!=null && path.canReach()) return pos.immutable();
            if(++attempts==3) break;
        }
        return null;
    }
}
