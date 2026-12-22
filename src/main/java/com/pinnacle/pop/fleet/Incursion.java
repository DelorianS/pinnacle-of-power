package com.pinnacle.pop.fleet;

import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Credits;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** One timed, shared defence at a port. All deadlines advance on the server's half-second pulse. */
final class Incursion {
    private static final int LIMIT = 180 * 2;
    private static final int WAVES = 3;
    private record Flight(UUID owner, TroopTransport craft, BlockPos pad) {}
    final GroundBattle.Site site;
    private final ServerLevel level;
    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.BLUE,
            BossEvent.BossBarOverlay.PROGRESS);
    private final List<Flight> flights = new ArrayList<>();
    private final Set<UUID> commanders = new HashSet<>();
    private final List<FieldClone> squad = new ArrayList<>();
    private final List<BattleDroid> attackers = new ArrayList<>();
    private int time = LIMIT;
    private int next = 24;
    private int wave;
    private int absent;

    Incursion(GroundBattle.Site site, ServerLevel level) {
        this.site = site;
        this.level = level;
    }

    boolean available(ServerPlayer p) {
        return commanders.size() < 2 && !commanders.contains(p.getUUID()) && time > 12;
    }

    boolean busy(BlockPos pad) {
        return flights.stream().anyMatch(f -> f.pad.equals(pad));
    }

    void inbound(ServerPlayer commander, TroopTransport craft, BlockPos pad) {
        commanders.add(commander.getUUID());
        flights.add(new Flight(commander.getUUID(), craft, pad));
    }

    private void land(Flight flight) {
        int count = 0;
        for (int slot = 0; slot < 4; slot++) {
            for (int offset : new int[]{3,2,4}) {
                var feet = flight.pad.offset(slot < 2 ? -offset : offset, 0, slot%2 == 0 ? -1 : 1);
                if (!GroundBattle.safe(level, feet)) continue;
                var clone = FieldClone.deploy(level, feet, flight.owner, slot);
                if (clone == null) continue;
                clone.getPersistentData().putBoolean(GroundBattle.UNIT, true);
                squad.add(clone);
                count++;
                break;
            }
        }
        var player = level.getServer().getPlayerList().getPlayer(flight.owner);
        if (count == 0) commanders.remove(flight.owner);
        if (player == null || !site.nearby(player)) return;
        if (count == 0) player.sendSystemMessage(Component.literal("Drop blocked. Call another transport. ")
                .append(GroundBattle.link("Deploy", "/venator deploy")));
        else player.sendSystemMessage(Component.literal(count + " clones deployed. Press ")
                .append(Component.keybind("key.pinnacleofpower.clones").withStyle(ChatFormatting.AQUA))
                .append(" for orders or use ").append(GroundBattle.link("/clones", "/clones")));
    }

    private void audience() {
        for (var p : List.copyOf(bar.getPlayers())) if (!site.nearby(p)) bar.removePlayer(p);
        for (var p : level.players()) if (site.nearby(p) && !bar.getPlayers().contains(p)) {
            bar.addPlayer(p);
            var warning = Component.literal("Separatist incursion at " + site.name + ". Clear three waves within 3 minutes. ");
            if (available(p)) warning.append(GroundBattle.link("Request clones", "/venator deploy"));
            p.sendSystemMessage(warning);
            p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, .45f, 1.3f);
        }
    }

    void alert() {
        com.pinnacle.pop.holonet.HoloNet.battle(level,site.name,"Separatist transports inbound. Port defence requests reinforcements.");
        audience();
        updateBar();
    }

    String report() {
        if (attackers.isEmpty() && wave < WAVES) return "Wave " + (wave + 1) + "/" + WAVES + " inbound \u00b7 " + (next + 1)/2 + "s";
        return "Wave " + wave + "/" + WAVES + " \u00b7 " + attackers.size() + " droids \u00b7 " + (time + 1)/2 + "s";
    }

    private void updateBar() {
        bar.setProgress((float)time/LIMIT);
        bar.setColor(time < 60 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE);
        bar.setName(Component.literal(site.name + "   " + report()));
    }

    // Theed is surrounded by water on three sides. Its northern viaduct is the main approach.
    // The Skyport has four clear approaches, so reinforcements arrive from changing flanks.
    private BlockPos approach(int i) {
        if (site == GroundBattle.Site.THEED) {
            if (i%3 == 1 && wave > 1) return site.port.offset(i%2 == 0 ? 12 : -12, 0, i%11-5);
            return site.port.offset(i%5 * 2-4, 0, -18-2*(i/5%3));
        }
        int lateral = i/4%5 * 2-4;
        int distance = i < 20 ? 19 : 16;
        return switch ((i+wave)%4) {
            case 0 -> site.port.offset(-distance, 0, lateral);
            case 1 -> site.port.offset(lateral, 0, -distance);
            case 2 -> site.port.offset(distance, 0, lateral);
            default -> site.port.offset(lateral, 0, distance);
        };
    }

    private boolean advance() {
        wave++;
        int size = Math.min(12, 2 + 2*wave + 2*(bar.getPlayers().size()-1));
        for (int i = 0; i < 40 && attackers.size() < size; i++) {
            var feet = approach(i);
            if (!GroundBattle.safe(level, feet) || bar.getPlayers().stream().anyMatch(p -> p.blockPosition().closerThan(feet,5)))
                continue;
            // The first escort in the final wave is heavy. Keep the named B1 leader and wave size.
            BattleDroid droid = wave==WAVES && attackers.size()==1
                    ? ModEntities.B2.get().create(level) : ModEntities.B1.get().create(level);
            if (droid == null) continue;
            droid.moveTo(feet.getX()+.5, feet.getY(), feet.getZ()+.5, 0, 0);
            if (!level.noCollision(droid)) continue;
            droid.getPersistentData().putBoolean(GroundBattle.UNIT,true);
            droid.finalizeSpawn(level,level.getCurrentDifficultyAt(feet),MobSpawnType.EVENT,null,null);
            droid.selectFieldTargets();
            droid.setPersistenceRequired();
            droid.setDropChance(EquipmentSlot.MAINHAND, 0);
            droid.restrictTo(site.port, 32);
            if (wave == WAVES && attackers.isEmpty()) {
                droid.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
                droid.setHealth(40);
                droid.setCustomName(Component.literal("B1 \u00b7 Section leader").withStyle(ChatFormatting.GOLD));
                droid.setCustomNameVisible(true);
                droid.setGlowingTag(true);
            }
            if (!level.addFreshEntity(droid)) continue;
            attackers.add(droid);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, droid.getX(), droid.getY()+1, droid.getZ(), 22,.4,.75,.4,.13);
        }
        for (var p : bar.getPlayers()) p.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE,1,.67f);
        return !attackers.isEmpty();
    }

    /** @return true when this site can be removed from the director. */
    boolean tick() {
        audience();
        if (level.getDifficulty() == Difficulty.PEACEFUL) return finish(false, "Ceasefire. Ground forces withdrawn.");
        if (bar.getPlayers().isEmpty()) {
            if (++absent >= 30) return finish(false, "Landing zone abandoned.");
            return false;
        }
        absent = 0;
        if (--time <= 0) return finish(false, "The port fell to the Separatists. Regroup for another defence.");
        flights.removeIf(f -> {
            if (!f.craft.isAlive()) {
                commanders.remove(f.owner);
                return true;
            }
            if (!f.craft.deployed()) return false;
            land(f);
            return true;
        });
        squad.removeIf(clone -> {
            if (!clone.isAlive()) return true;
            if (clone.blockPosition().closerThan(site.port, 56) && clone.getY() >= site.port.getY()-6) return false;
            clone.discard();
            return true;
        });
        attackers.removeIf(droid -> {
            if (!droid.isAlive()) return true;
            if (!droid.blockPosition().closerThan(site.port, 52) || droid.getY() < site.port.getY()-6) {
                droid.discard();
                return true;
            }
            if (droid.getTarget() == null && !droid.blockPosition().closerThan(site.port, 5))
                droid.getNavigation().moveTo(site.port.getX()+.5, site.port.getY(), site.port.getZ()+.5, 1);
            return false;
        });
        if (attackers.isEmpty()) {
            if (wave == WAVES) return finish(true, "Separatist attack repelled.");
            if (--next <= 0) {
                if (!advance()) return finish(false, "Approaches blocked. Ground battle cancelled.");
                next = 14;
            }
        } else if (attackers.size() <= 2) {
            for (var droid : attackers) droid.setGlowingTag(true);
        }
        updateBar();
        return false;
    }

    private boolean finish(boolean victory, String message) {
        com.pinnacle.pop.holonet.HoloNet.battle(level,site.name,message);
        for (var p : bar.getPlayers()) {
            var result = Component.literal(message).withStyle(victory ? ChatFormatting.GREEN : ChatFormatting.GOLD);
            if (victory && commanders.contains(p.getUUID())) result.append("  +" + Credits.add(p, 120) + " credits");
            if (victory) Reward.VICTORY.send(p,"Port secured",result);
            else p.sendSystemMessage(result);
            p.playNotifySound(victory ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.PLAYERS, .6f, 1);
            if (FleetCommand.awaitingExtraction(p)) p.sendSystemMessage(GroundBattle.link("Return to bridge", "/venator extract"));
        }
        flights.forEach(f -> f.craft.discard());
        squad.forEach(Entity::discard);
        attackers.forEach(Entity::discard);
        bar.removeAllPlayers();
        return true;
    }
}
