package com.pinnacle.pop.power;

import com.pinnacle.pop.Config;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.SyncPacket;
import com.pinnacle.pop.power.impl.VoxelSwarm;
import com.pinnacle.pop.util.Fx;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.Arrays;

public class PowerManager {

    public static void cast(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive()) return;
        Power power = Powers.get(PowerData.selected(p));
        float max = Config.MAX_ENERGY.get().floatValue();
        float energy = PowerData.energy(p, max);

        if (PowerData.cooldownLeft(p, power) > 0) { deny(p, "On cooldown"); return; }
        if (energy < power.cost) { deny(p, "Not enough Resolve"); return; }

        if (power.cast(p, (ServerLevel) p.level())) {
            PowerData.setEnergy(p, energy - power.cost);
            PowerData.setCooldown(p, power, Math.max(1, (int) (power.cooldownTicks * Config.COOLDOWN_MULT.get())));
            sync(p);
        }
    }

    public static void cycle(ServerPlayer p, int dir) {
        if (dir == 0) return;
        PowerData.setSelected(p, PowerData.selected(p) + dir);
        sync(p);
    }

    private static void deny(ServerPlayer p, String msg) {
        p.displayClientMessage(Component.literal(msg).withStyle(net.minecraft.ChatFormatting.RED), true);
    }

    public static void sync(ServerPlayer p) {
        float max = Config.MAX_ENERGY.get().floatValue();
        int[] cds = new int[Powers.count()];
        for (int i = 0; i < cds.length; i++) cds[i] = PowerData.cooldownLeft(p, Powers.get(i));
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p),
                new SyncPacket(PowerData.selected(p), PowerData.energy(p, max), max, cds));
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        float max = Config.MAX_ENERGY.get().floatValue();
        float energy = PowerData.energy(p, max);
        if (energy < max) PowerData.setEnergy(p, Math.min(max, energy + Config.ENERGY_REGEN_PER_TICK.get().floatValue()));
        if (p.tickCount % 5 == 0) sync(p);
    }

    @SubscribeEvent
    public void onClone(PlayerEvent.Clone e) {
        // Keep selection and unlocks across death; reset cooldowns/energy so respawn isn't punished.
        var old = PowerData.root(e.getOriginal());
        var fresh = PowerData.root(e.getEntity());
        fresh.putInt("selected", old.getInt("selected"));
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            VoxelSwarm.clearPlayer(p.getUUID());
            p.setNoGravity(false);
            sync(p);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            VoxelSwarm.clearPlayer(p.getUUID());
            p.setNoGravity(false);
        }
    }

    /** Voxel Swarm: phase through incoming hits while dispersed as voxel cubes. */
    @SubscribeEvent
    public void onAttack(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && VoxelSwarm.isDispersed(p)
                && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            e.setCanceled(true);
            if (p.level() instanceof ServerLevel l) {
                Fx.soundVar(l, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.55f, 1.75f);
            }
        }
    }

    /** Powers like Gravity Slam grant a short window where landing never hurts. */
    @SubscribeEvent
    public void onFall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.level().getGameTime() <= PowerData.noFallUntil(p)) {
            e.setDistance(0);
            e.setCanceled(true);
        }
    }

    /** Vampiric Surge: heal on any damage the player deals, melee (incl. Epic Fight) or power. */
    @SubscribeEvent
    public void onHurt(LivingHurtEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p
                && p.level().getGameTime() < PowerData.surgeUntil(p)) {
            float heal = e.getAmount() * 0.25f;
            p.heal(heal);
            if (p.level() instanceof ServerLevel l) {
                var t = e.getEntity();
                l.sendParticles(net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR,
                        t.getX(), t.getY(0.6), t.getZ(), 4, 0.3, 0.3, 0.3, 0.1);
            }
        }
    }
}
