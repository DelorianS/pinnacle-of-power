package com.pinnacle.pop.net;

import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

/** Append only. One event describes the whole gesture. No particle positions on the wire. */
public enum CombatCue {
    BREAKAWAY(0x57EFFF,12), DRESSING(0x46FFC4,18), VEIL(0xA383FF,10),
    SCAN(0xFFAC42,18), SHELTER(0x48BBFF,21), DRAIN(0xFF254E,13),
    FOCUS(0x79ABFF,20), REPULSE(0xFF8546,12), RALLY(0xFFD36D,22),
    WARD(0x61CEFF,18), INSPIRE(0xFFCC57,16), BLINK(0xBA77FF,10),
    CUT(0x43EF76,7), FROST(0xAAFFCA,15), ICE(0x74FFB8,11),
    STASIS(0x64E78D,com.pinnacle.pop.power.impl.StasisField.DURATION),
    SURGE(0x79E444,com.pinnacle.pop.power.impl.VampiricSurge.DURATION), MARK(0xFF652B,11),
    PLATE(0xBF92FF,6), RELIC(0xFFBA55,10), BANK(0xFFB34F,6), VENOM(0xAAFF51,9),
    READ(0xFF5023,6), CONTACT(0xFFAC42,13), SHATTER(0x42D3FF,10), COMMIT(0xFF5023,6),
    CONJURE(0x8BFF76,18);

    public final int color, ticks;
    CombatCue(int color,int ticks) { this.color=color; this.ticks=ticks; }

    public void on(LivingEntity actor) {
        on(actor,color);
    }

    public void on(LivingEntity actor,int tint) {
        if (actor.level() instanceof ServerLevel level)
            send(level,actor.position(),actor.getId(),actor.getLookAngle(),0,tint);
    }

    public void burst(ServerLevel level,Vec3 at,int tint) {
        send(level,at,-1,Vec3.ZERO,0,tint);
    }

    public void lane(ServerLevel level,Vec3 from,Vec3 forward,int tint) {
        send(level,from,-1,forward,.95,tint);
    }

    public void guard(LivingEntity source,double radius,int tint) {
        if (source.level() instanceof ServerLevel level)
            send(level,source.position(),source.getId(),source.getLookAngle(),radius,tint);
    }

    public void field(ServerLevel level,Vec3 at,double radius) {
        send(level,at,-1,Vec3.ZERO,radius,color);
    }

    public void travel(ServerLevel level,Vec3 from,Vec3 to) {
        travel(level,from,to,color);
    }

    public void travel(ServerLevel level,Vec3 from,Vec3 to,int tint) {
        send(level,from,-1,to,0,tint);
    }

    public void drain(ServerPlayer owner,LivingEntity victim) {
        drain(owner,victim,color);
    }

    public void drain(ServerPlayer owner,LivingEntity victim,int tint) {
        send(owner.serverLevel(),victim.getBoundingBox().getCenter(),owner.getId(),owner.getBoundingBox().getCenter(),0,tint);
    }

    // The relic's challenge indicator is private to its owner.
    public void mark(ServerPlayer viewer,LivingEntity target) {
        Network.CH.send(PacketDistributor.PLAYER.with(() -> viewer),new FxPacket(FxKind.COMBAT_CUE,
                ordinal(),target.getId(),target.getX(),target.getY(),target.getZ(),0,0,0,0,color));
    }

    private void send(ServerLevel level,Vec3 at,int actor,Vec3 end,double radius,int tint) {
        Fx.send(level,at,64,FxKind.COMBAT_CUE,ordinal(),actor,at.x,at.y,at.z,end.x,end.y,end.z,radius,tint&0xffffff);
    }
}
