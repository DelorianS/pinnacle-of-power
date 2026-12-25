package com.pinnacle.pop.law;

import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.life.Inhabitant;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Friends emerge from the other shaft together, then take opposite exits from Skyport Central. */
enum PrisonReunion {
    NIX(PrisonCrew.Post.NIX,-1,"Nix","Hear those fans? That's my way home. Thanks for getting me out."),
    PELL(PrisonCrew.Post.PILOT,1,"Pell","We beat the odds. Split up here. Next game's on me.");

    private static final String ARRIVED="prison_arrival";
    private final PrisonCrew.Post post;
    private final UUID id;
    private final int side;
    private final String name, line;

    PrisonReunion(PrisonCrew.Post post,int side,String name,String line) {
        this.post=post;
        this.side=side;
        this.name=name;
        this.line=line;
        // Inhabitant picks a skin by UUID hash. Flip matching bits in two words to retain it.
        id=new UUID(post.id.getMostSignificantBits(),post.id.getLeastSignificantBits() ^ 0x100000001L);
    }

    static void meet(ServerPlayer p,boolean nix,boolean pell) {
        if (nix) NIX.greet(p);
        if (pell) PELL.greet(p);
    }

    private void greet(ServerPlayer p) {
        var actor=p.serverLevel().getEntity(id);
        if (actor==null) actor=spawn(p);
        if (actor instanceof Inhabitant ally && PrisonCrew.member(ally))
            p.sendSystemMessage(ally.getName().copy().append(Component.literal("   "+line).withStyle(ChatFormatting.WHITE)));
    }

    private Inhabitant spawn(ServerPlayer p) {
        var level=p.serverLevel();
        var ally=post.kind.type().create(level);
        if (ally==null) return null;
        // The main lift faces two live tracks. Wait at their far edge, or inside the hall on a backup landing.
        // A passing train can block sight of the opposite platform. Try the
        // landing side as well, keeping both allies clear of the tracks.
        int far=Math.min(20,p.getBlockZ()-3);
        for (int z:new int[]{far, p.getBlockZ(), p.getBlockZ()-1, far-1}) {
            if (z>=21 && z<=24) continue;
            for (int offset:new int[]{2,1,3}) {
                var mark=new BlockPos(p.getBlockX()+side*offset,p.getBlockY(),z);
                if (!level.getWorldBorder().isWithinBounds(mark)) continue;
                // A fresh teleport may have loaded only the lift's chunk.
                level.getChunkAt(mark);
                if (!level.getBlockState(mark.below()).isFaceSturdy(level,mark.below(),Direction.UP)
                        || !level.getFluidState(mark).isEmpty()) continue;
                float yaw=(float)Math.toDegrees(Math.atan2(side*offset,p.getBlockZ()-z));
                ally.moveTo(mark,yaw,0);
                if (!level.noCollision(ally) || !level.getEntities(ally,ally.getBoundingBox()).isEmpty()
                        || !p.hasLineOfSight(ally)) continue;
                ally.setUUID(id);
                ally.setYHeadRot(yaw);
                ally.setYBodyRot(yaw);
                ally.addTag(PrisonCrew.TAG); // Protected, non-pushing and never saved, like the indoor crew.
                ally.setInvulnerable(true);
                ally.removeAllGoals(goal->true);
                ally.setNoAi(true);
                ally.setCustomName(Component.literal(name).withStyle(ChatFormatting.GOLD));
                ally.setCustomNameVisible(true);
                ally.getPersistentData().putLong(ARRIVED,level.getGameTime());
                return level.addFreshEntity(ally) ? ally : null;
            }
        }
        return null;
    }

    static void tick(ServerLevel level) {
        NIX.update(level);
        PELL.update(level);
    }

    private void update(ServerLevel level) {
        if (!(level.getEntity(id) instanceof Inhabitant ally) || !PrisonCrew.member(ally)) return;
        long age=level.getGameTime()-ally.getPersistentData().getLong(ARRIVED);
        if (age>=190 || !level.hasNearbyAlivePlayer(ally.getX(),ally.getY(),ally.getZ(),40)) {
            ally.discard();
            return;
        }
        if (ally.isNoAi() && age>=(this==NIX ? 10 : 30)) {
            ally.setNoAi(false);
            ally.speakToVisitor();
        }
        if (age<60 || !ally.getNavigation().isDone()) return;
        var exit=new BlockPos(NightLine.Stop.CENTRAL.x()+side*19,NightLine.FLOOR+1,18);
        if (exit.closerToCenterThan(ally.position(),1.5)) ally.discard();
        else if (level.hasChunkAt(exit) && level.getWorldBorder().isWithinBounds(exit))
            ally.getNavigation().moveTo(exit.getX()+.5,exit.getY(),exit.getZ()+.5,1.2);
    }
}
