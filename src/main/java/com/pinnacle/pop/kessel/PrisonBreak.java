package com.pinnacle.pop.kessel;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.quest.Deed;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** One crew per Kessel. Relay overrides belong to each player, so a failed run only costs the walk back. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class PrisonBreak extends SavedData {
    private final List<WookieeMiner> crew = new ArrayList<>(3);
    private final List<PitWarden> guards = new ArrayList<>(2);
    private final Set<UUID> escorts = new HashSet<>();
    private long nextShift, deadline;
    private int separated;

    static PrisonBreak get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(tag -> {
            var run = new PrisonBreak();
            run.nextShift = tag.getLong("NextShift");
            return run;
        }, PrisonBreak::new, "pop_prison_break");
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putLong("NextShift", nextShift);
        return tag;
    }

    /** The final leg is live. After a disconnect the tracker points to the miners again. */
    public static int step(ServerPlayer p) {
        int step = Quests.progress(p, Quest.PRISON_BREAK);
        return step == 3 && escorting(p) ? 4 : step;
    }

    static boolean escorting(ServerPlayer p) {
        return here(p.serverLevel()) && get(p.serverLevel()).escorts.contains(p.getUUID());
    }

    private static boolean here(ServerLevel level) { return level.dimension().location().equals(Kessel.WORLD); }

    private static boolean active(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !(p instanceof FakePlayer)
                && Quests.status(p, Quest.PRISON_BREAK) == Quests.Status.ACTIVE;
    }

    private static void message(ServerPlayer p, String name, String text) {
        p.sendSystemMessage(Component.literal(name + "  ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(text).withStyle(ChatFormatting.GRAY)));
    }

    void talk(ServerPlayer p, WookieeMiner miner) {
        if (!crew.contains(miner) || !miner.isAlive() || p.distanceToSqr(miner) > 36 || !here(p.serverLevel())) return;
        String name = miner.getName().getString();
        if (!active(p)) {
            message(p, name, "The next shift still tells the story of the three who walked out.");
            return;
        }
        if (!escorts.isEmpty()) {
            message(p, name, escorts.contains(p.getUUID()) ? "Stay together! Through the blue gate at the top."
                    : "This shift is making a break for it. Help the next crew at the seam.");
            return;
        }
        miner.playSound(Kessel.CALL.get(), .8f, .86f + miner.index()*.12f);
        int step = step(p);
        if (step == 0) {
            message(p, name, "Three collars. Two relays. The west one cuts the current. The east one cuts the alarm. In that order.");
            Quests.record(p, Deed.PRISON_BREAK);
            Quests.track(p, Quest.PRISON_BREAK);
        } else if (step < 3) {
            message(p, name, step == 1 ? "Find the red padlock in the west booth." : "East booth now. Then come back for us.");
        } else {
            rally(p.serverLevel(), p);
        }
    }

    @SubscribeEvent public static void relay(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getLevel().dimension().location().equals(Kessel.WORLD)) return;
        BlockPos pos = e.getPos();
        if (!pos.equals(Kessel.WEST) && !pos.equals(Kessel.EAST)) return;
        if (!e.getLevel().getBlockState(pos).is(Kessel.LOCK.get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (e.getEntity() instanceof ServerPlayer p) override(p, pos);
    }

    static void override(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        if (!here(level) || !active(p) || !pos.closerToCenterThan(p.position(), 6)
                || !level.getBlockState(pos).is(Kessel.LOCK.get())) return;
        int step = step(p);
        if (step == 1 && pos.equals(Kessel.WEST) || step == 2 && pos.equals(Kessel.EAST)) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX()+.5, pos.getY()+1, pos.getZ()+.5, 24, .45,.35,.45,.15);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1, .6f);
            Quests.record(p, Deed.PRISON_BREAK);
            message(p, "Relay", step == 1 ? "Current diverted. Cross the haul road to the east booth."
                    : "Collars offline. A guard picked up the fault. Speak to a miner when you're ready to run.");
        } else {
            message(p, "Relay", switch (step) {
                case 0 -> "Three life signs on this circuit. Talk to the miners at the north face.";
                case 1 -> "Live current! Cut the west relay first.";
                case 2 -> "Power diverted. Use the east relay.";
                default -> "Circuit open. Return to the crew.";
            });
        }
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel level) || !here(level)) return;
        get(level).watch(level);
    }

    void watch(ServerLevel level) {
        long now = level.getGameTime();
        for (var miner : crew) if (!miner.isAlive()) { clear(); return; }
        if (!escorts.isEmpty()) {
            guide(level, now);
            return;
        }
        if (now % 20 != 0 || level.players().isEmpty() && crew.isEmpty()) return;
        for (var p : level.players()) {
            if (!active(p)) continue;
            int progress = Quests.progress(p, Quest.PRISON_BREAK);
            BlockPos relay = progress == 1 ? Kessel.WEST : progress == 2 ? Kessel.EAST : null;
            if (relay != null && relay.closerToCenterThan(p.position(), 18)) {
                level.sendParticles(p, ParticleTypes.ELECTRIC_SPARK, false, relay.getX()+.5, relay.getY()+1.1,
                        relay.getZ()+.5, 5, .18, .15, .18, .03);
            }
        }
        boolean near = level.players().stream().anyMatch(p -> !p.isSpectator() && Kessel.FACE.closerToCenterThan(p.position(), 58));
        if (!near) { clear(); return; }
        if (!crew.isEmpty() || !level.hasChunkAt(Kessel.FACE) || !level.hasChunkAt(Kessel.FACE.west(5))) return;
        if (now < nextShift) {
            for (var p : level.players()) if (active(p) && Kessel.FACE.closerToCenterThan(p.position(), 12))
                p.displayClientMessage(Component.literal("Next shift in " + (nextShift-now+19)/20 + "s"), true);
            return;
        }
        for (int i = 0; i < 3; i++) {
            var miner = ModEntities.MINER.get().create(level);
            miner.station(i);
            if (!level.noCollision(miner) || !level.addFreshEntity(miner)) { clear(); return; }
            crew.add(miner);
        }
    }

    private void rally(ServerLevel level, ServerPlayer leader) {
        if (crew.size() != 3 || crew.stream().anyMatch(m -> !m.isAlive())) return;
        for (var p : level.players()) {
            if (!active(p) || step(p) != 3 || p.distanceToSqr(leader) > 12*12) continue;
            escorts.add(p.getUUID());
            message(p, "Ruurra", "No one stays behind. Lead us south, up the stairs and through the blue gate!");
            Quests.track(p, Quest.PRISON_BREAK);
        }
        if (escorts.isEmpty()) return;
        deadline = level.getGameTime() + 20*180;
        for (var miner : crew) {
            miner.release();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, miner.getX(), miner.getY()+1.8, miner.getZ(), 12, .3,.2,.3,.08);
        }
        level.playSound(null, Kessel.FACE, Kessel.SIREN.get(), SoundSource.HOSTILE, 1.5f, 1);
        if (level.getDifficulty() != Difficulty.PEACEFUL && !leader.isCreative()) {
            for (int side : new int[]{-1,1}) {
                var guard = ModEntities.WARDEN.get().create(level);
                guard.moveTo(.5+side*4, Kessel.FLOOR+1, side<0 ? -19.5 : 4.5, 180, 0);
                if (level.noCollision(guard) && level.addFreshEntity(guard)) guards.add(guard);
            }
        }
    }

    private void guide(ServerLevel level, long now) {
        var group = level.getPlayers(p -> escorts.contains(p.getUUID()) && active(p)
                && Quests.progress(p, Quest.PRISON_BREAK) == 3);
        if (group.isEmpty()) { clear(); return; }
        var guide = group.stream().filter(p -> !p.isPassenger() &&
                crew.stream().allMatch(m -> p.distanceToSqr(m) <= 22*22)).mapToDouble(Entity::getZ).max();
        separated = guide.isPresent() ? 0 : separated+1;
        if (separated >= 20*15 || now >= deadline) {
            for (var p : group) message(p, "Prison Break", "The crew scattered. Regroup at the seam. Both relays are still down.");
            clear();
            return;
        }
        // The grates define three clear lanes. Never warp a straggler to the finish.
        double lead = guide.orElse(Double.NEGATIVE_INFINITY);
        int safe = 0;
        for (var miner : crew) {
            if (Kessel.GATE.closerToCenterThan(miner.position(), 3.6)) {
                safe++;
                continue;
            }
            if (lead > miner.getZ() + 1 || lead >= Kessel.GATE.getZ()-2) {
                double z = Math.min(Kessel.GATE.getZ()+.5, miner.getZ()+4);
                miner.getMoveControl().setWantedPosition(.5+2*(miner.index()-1), miner.getY(), z, 1.05);
            }
        }
        if (now%15 == 0) for (var p : group) {
            p.displayClientMessage(Component.literal(guide.isEmpty() ? "Crew waiting  •  Go back and stay close on foot"
                    : "Prison Break  •  " + safe + "/3 through the gate  •  " + (deadline-now)/20 + "s")
                    .withStyle(guide.isPresent() ? ChatFormatting.AQUA : ChatFormatting.GOLD), true);
        }
        if (safe < 3) return;
        boolean complete = false;
        for (var p : group) {
            if (p.isPassenger() || !Kessel.GATE.closerToCenterThan(p.position(), 7)) continue;
            message(p, "Korruk", "Three of us under open sky. Take the Phrik we hid in the ore bins. Hammer it into your armor.");
            Quests.record(p, Deed.PRISON_BREAK);
            if (!complete) com.pinnacle.pop.holonet.HoloNet.escape(p);
            complete = true;
        }
        if (complete) {
            Vec3 at = Vec3.atCenterOf(Kessel.GATE);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y+1, at.z, 65, 2,1.1,1,.09);
            level.playSound(null, Kessel.GATE, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1, 1.3f);
            nextShift = now + 20*30;
            setDirty();
            clear();
        }
    }

    void clear() {
        for (var miner : crew) miner.discard();
        for (var guard : guards) guard.discard();
        guards.clear();
        crew.clear();
        escorts.clear();
        separated = 0;
    }
}
