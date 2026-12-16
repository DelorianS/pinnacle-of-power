package com.pinnacle.pop.client.jetpack;

import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** Smooth looping turbine audio attached to an active jetpack flyer. */
public final class JetpackAudio extends AbstractTickableSoundInstance {
    private static JetpackAudio active;

    private final Player player;

    private JetpackAudio(Player player) {
        super(Arsenal.JETPACK_LOOP.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01f;
        this.pitch = 1.0f;
        syncPos();
    }

    public static void update(Minecraft mc, boolean activeThrust, boolean activeHover) {
        Player p = mc.player;
        boolean running = p != null && (activeThrust || activeHover) && !mc.isPaused();
        if (!running) {
            active = null;
            return;
        }
        if (active == null || active.isStopped() || active.player != p || !mc.getSoundManager().isActive(active)) {
            active = new JetpackAudio(p);
            mc.getSoundManager().play(active);
        }
        active.pitch = activeThrust ? 1.12f : 0.88f;
        active.volume = activeThrust ? 0.65f : 0.42f;
    }

    @Override public boolean canStartSilent() { return true; }

    @Override public void tick() {
        if (active != this || player.isRemoved()) {
            stop();
            return;
        }
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            stop();
            return;
        }
        syncPos();
    }

    private void syncPos() {
        x = player.getX();
        y = player.getY();
        z = player.getZ();
    }
}
