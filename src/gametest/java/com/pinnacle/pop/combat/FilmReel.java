package com.pinnacle.pop.combat;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.DuelistPatch;
import com.pinnacle.pop.entity.SaberDuelist;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Set pieces on cue for {@code DuelPreview} views 6 to 9. */
public final class FilmReel {
    public static void reflex(ServerPlayer p, BladeForm form) { BladeGuard.reflex(p, form); }
    public static void flurry(LivingEntity a, LivingEntity b, int style) { BladeFlurry.begin(a, b, style); }
    public static void lock(LivingEntity a, LivingEntity b) { BladeBind.lock(a, b); }

    /** A duel already under way, ended by one cut. */
    public static void kill(LivingEntity winner, SaberDuelist loser) {
        BladeDuel.crossed(winner, loser);
        var source = winner instanceof ServerPlayer p ? p.damageSources().playerAttack(p) : winner.damageSources().mobAttack(winner);
        loser.setHealth(1);
        BladeDuel.expose(loser, winner, 20);
        loser.hurt(source, 50);
    }

    public static void leap(SaberDuelist mob, LivingEntity target, int air) {
        if (air == 0) {
            mob.setTarget(target);
            mob.setDeltaMovement(0, .56, -2.6 / 14);
            if (Compat.epicFight()) DuelistPatch.spring(mob);
        } else if (air < 15) mob.setDeltaMovement(0, mob.getDeltaMovement().y, -2.6 / 14);
        if (air == 7 && Compat.epicFight()) DuelistPatch.plunge(mob);
        mob.hurtMarked = true;
    }
    private FilmReel() {}
}
