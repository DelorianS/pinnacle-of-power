package com.pinnacle.pop.law;

import com.pinnacle.pop.law.PrisonAlert.Phase;
import com.pinnacle.pop.law.PrisonCrew.Post;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** A disturbance in front of the mess draws both sentries away from the laundry. */
final class PrisonCrowd {
    private PrisonCrowd() {}

    // Two inmates per cell, starting just outside the doors. Leave the bunks, Nix and Pell clear.
    private enum Rioter {
        BRAN(Species.AQUALISH_STEVEDORE,-10,-11,-4),
        ZEE(Species.KESH_COURIER,-12,-11,-6),
        ORLO(Species.RODIAN_MECHANIC,-10,11,-2),
        KESS(Species.VELI_GUIDE,-12,11,-7),
        TOL(Species.SELN_SURVEYOR,10,-11,4),
        YARA(Species.DUROS_PILOT,12,-11,6),
        MURR(Species.AQUALISH_STEVEDORE,10,11,2),
        VESS(Species.VEYR_NAVIGATOR,12,11,7);

        final UUID id;
        final Species kind;
        final int side,wing;
        final BlockPos door,cell,front,rear;

        Rioter(Species kind,int x,int z,int lane) {
            this.kind=kind;
            id=UUID.nameUUIDFromBytes(("republic_prison/riot/"+name()).getBytes(StandardCharsets.UTF_8));
            side=Integer.signum(x);
            wing=Integer.signum(z);
            door=Prison.at(x,11,z);
            cell=Prison.at(x+4*side,11,16*wing);
            front=Prison.at(lane,11,Math.abs(lane)==7 ? -7 : -8);
            rear=Prison.at(lane+side,11,-11);
        }

        Inhabitant enter(ServerLevel level) {
            if (!level.isPositionEntityTicking(door) || !level.getWorldBorder().isWithinBounds(door)
                    || !level.getBlockState(door.below()).isFaceSturdy(level,door.below(),Direction.UP)) return null;
            var inmate=kind.type().create(level);
            if (inmate==null) return null;
            inmate.moveTo(door,side*90,0);
            if (!level.noCollision(inmate) || !level.getEntities(inmate,inmate.getBoundingBox()).isEmpty()) return null;
            inmate.setUUID(id);
            inmate.addTag(PrisonCrew.TAG);
            inmate.setCustomName(Component.literal(name().charAt(0)+name().substring(1).toLowerCase(java.util.Locale.ROOT))
                    .withStyle(ChatFormatting.GOLD));
            inmate.setInvulnerable(true);
            inmate.setPersistenceRequired();
            inmate.removeAllGoals(goal->true);
            return level.addFreshEntity(inmate) ? inmate : null;
        }
    }

    /** Once per half second for the whole room. No saved participants, tickets or personal duplicates. */
    static void tick(ServerLevel level,boolean staffed,Phase phase) {
        if (!staffed || phase==Phase.QUIET) {
            for (var role:Rioter.values()) {
                var actor=level.getEntity(role.id);
                if (actor instanceof Inhabitant && PrisonCrew.member(actor)) actor.discard();
            }
            return;
        }
        wing(level,phase,Post.TARN,-1);
        wing(level,phase,Post.WATCH,1);
    }

    private static void wing(ServerLevel level,Phase phase,Post post,int side) {
        var guard=level.getEntity(post.id) instanceof Constable c && PrisonCrew.member(c) ? c : null;
        long beat=level.getGameTime()/10+(side>0 ? 2 : 0);
        Inhabitant nearest=null;
        boolean north=false,south=false;
        for (var role:Rioter.values()) {
            if (role.side!=side) continue;
            var actor=level.getEntity(role.id);
            if (actor==null && phase==Phase.RIOT) actor=role.enter(level);
            if (!(actor instanceof Inhabitant inmate) || !PrisonCrew.member(actor)) continue;
            if (!Prison.inside(inmate.blockPosition())) { inmate.discard(); continue; }

            if (phase==Phase.LOCKDOWN) {
                if (!role.cell.closerToCenterThan(inmate.position(),1.25)) {
                    if (role.wing<0) north=true;
                    else south=true;
                }
                boolean nearDoor=Math.abs(inmate.getBlockX()-role.cell.getX())<=6
                        && Math.abs(inmate.getBlockZ()-role.cell.getZ())<=6;
                walk(inmate,nearDoor ? role.cell : role.door,side,1.28);
                continue;
            }
            // The front rank and the supporting pair take turns surging forward.
            boolean advance=(beat/5%2==0)==(role.wing<0);
            walk(inmate,advance ? role.front : role.rear,side,advance ? 1.28 : 1.02);
            if ((beat+role.ordinal()*3)%24==0) inmate.speakToVisitor();
            if (guard==null) continue;
            inmate.getLookControl().setLookAt(guard,40,35);
            if (nearest==null || guard.distanceToSqr(inmate)<guard.distanceToSqr(nearest)) nearest=inmate;
        }
        if (guard==null) return;
        if (phase==Phase.LOCKDOWN) {
            // Sweep the two doors in order, then return to the tower once everyone is inside.
            walk(guard,north || south ? Prison.at(7*side,11,north ? -10 : 10) : post.feet,side,1.25);
            return;
        }
        walk(guard,Prison.at(5*side,11,beat%10<5 ? -7 : -6),side,1.16);
        if (nearest==null) return;
        guard.getLookControl().setLookAt(nearest,45,35);
        if (beat%3==0 && guard.distanceToSqr(nearest)<2.6*2.6 && guard.hasLineOfSight(nearest))
            clash(level,guard,nearest,beat%9==0);
    }

    private static void walk(Mob actor,BlockPos destination,int side,double speed) {
        // Split the long route to the southern cells at the clear aisle beside the tower.
        // Inhabitants only search for paths within 18 blocks.
        if (Math.abs(destination.getZ()-actor.getBlockZ())>12) {
            int direction=Integer.signum(destination.getZ()-actor.getBlockZ());
            destination=Prison.at(side*7,11,3*direction);
        }
        var path=actor.getNavigation();
        if (destination.closerToCenterThan(actor.position(),.85)) path.stop();
        else if (actor.level().hasChunkAt(destination) && (path.isDone() || !destination.equals(path.getTargetPos())))
            path.moveTo(destination.getX()+.5,destination.getY(),destination.getZ()+.5,speed);
    }

    /** Only the two actors exchange shoves. No projectiles, damage, or real Watch targets. */
    private static void clash(ServerLevel level,Constable guard,Inhabitant inmate,boolean counter) {
        Mob pushed=counter ? guard : inmate;
        Mob source=counter ? inmate : guard;
        pushed.knockback(.43,source.getX()-pushed.getX(),source.getZ()-pushed.getZ());
        source.playSound(counter ? SoundEvents.SHIELD_BLOCK : SoundEvents.PLAYER_ATTACK_STRONG,
                .72f,counter ? .83f : 1.14f);
        var at=guard.position().lerp(inmate.position(),.5);
        level.sendParticles(counter ? ParticleTypes.CRIT : ParticleTypes.ELECTRIC_SPARK,
                at.x,at.y+1.2,at.z,9,.18,.16,.18,.05);
    }
}
