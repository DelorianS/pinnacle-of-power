package com.pinnacle.pop.combat;

import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.util.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/** Blade work between exchanges. Drawn on the client only, so it never holds up a cut, a guard or a step. */
public enum Flourish {
    /** Blade to the brow, then drawn back over the shoulder with the free hand reaching out. */
    SALUTE(38),
    /** A slow low draw to the side that rolls up into guard. */
    MENACE(34),
    /** Double-bladed wheel in front of the body. */
    WHEEL(30),
    /** One turn of the wrist while circling. */
    TWIRL(15),
    /** Upright blade presented behind the open palm. Shown while a duelist waits to turn a cut. */
    WARD(14),
    /** After the last cut: a turn of the wrist and the blade swept low. */
    CLOSE(36),
    /** Sunk on the back leg with the blade behind, about to leap. */
    COIL(12);

    public final int life;
    Flourish(int life) { this.life = life; }

    public void play(LivingEntity fighter) {
        if (!(fighter.level() instanceof ServerLevel level)) return;
        Fx.send(level, fighter.position(), 48, FxKind.SABER_FLOURISH, fighter.getId(), ordinal());
        if (this != WARD && this != COIL) Fx.soundVar(level, fighter.getEyePosition(), Sabers.SURGE.get(), .34f, this == MENACE ? .78f : 1.5f);
    }
}
