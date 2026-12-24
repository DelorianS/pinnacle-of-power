package com.pinnacle.pop.power;

import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.Config;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.SyncPacket;
import com.pinnacle.pop.power.impl.ForceLightning;
import com.pinnacle.pop.power.impl.VoxelLegion;
import com.pinnacle.pop.power.impl.VoxelSwarm;
import com.pinnacle.pop.quest.Deed;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

public class PowerManager {

    public static void cast(ServerPlayer p) { cast(p, false); }

    private static void cast(ServerPlayer p, boolean held) {
        if (p.isSpectator() || !p.isAlive() || com.pinnacle.pop.law.Police.detained(p)) return;
        Power power = Powers.get(PowerData.selected(p));
        float mana = PowerData.mana(p);

        if (!SkillTree.isUnlocked(p, power)) { deny(p, SkillTree.lockReason(p, power)); return; }
        if (PowerData.cooldownLeft(p, power) > 0) { deny(p, "On cooldown"); return; }
        if ("sorcery".equals(power.disciplineKey()) && Powers.FORCE_CEASE.silenced(p)) {
            deny(p, "Force Cease is blocking Sorcery");
            return;
        }
        if (mana < power.cost) { deny(p, "Not enough Mana"); return; }

        if (power.cast(p, (ServerLevel) p.level())) {
            PowerData.setMana(p, mana - power.cost);
            if (ForcePath.current(p) == ForcePath.SITH) {
                if (power == Powers.FORCE_CHOKE) Quests.record(p, Deed.CHOKE);
                else if (power == Powers.FORCE_CRUSH) Quests.record(p, Deed.CRUSH);
            }
            if ((power == Powers.FORCE_CHOKE || power == Powers.FORCE_CRUSH) && ForcePath.current(p) != ForcePath.TEST) {
                long now = p.level().getGameTime();
                var root = PowerData.root(p);
                if (now >= root.getLong("sith_cast_rep_cd")) {
                    root.putLong("sith_cast_rep_cd", now + 200);
                    com.pinnacle.pop.mmo.GalacticProfile.addReputation(p, com.pinnacle.pop.mmo.GalacticFaction.SITH_COVENANT, 4, "");
                }
            }
            if (power == Powers.FORCE_SLING) {
                if (!held) Powers.FORCE_SLING.release(p);
            } else startCooldown(p, power);
            sync(p);
        }
    }

    public static void startCooldown(ServerPlayer p, Power power) {
        double mult = Config.COOLDOWN_MULT.get() * PowerData.cooldownMult(p)
                * com.pinnacle.pop.mmo.GalacticProfile.cooldownMultiplier(p);
        int cd = mult <= 0.0 ? 0 : Math.max(1, (int) Math.round(power.cooldownTicks * mult));
        applyCooldown(p,power,cd);
    }

    /** Called once per committed cooldown, including the end of a channel. */
    public static void applyCooldown(ServerPlayer p, Power power, int ticks) {
        if (power != Powers.ONLY_THE_FORCE && Powers.ONLY_THE_FORCE.active(p))
            ticks = com.pinnacle.pop.power.impl.OnlyTheForce.third(ticks);
        PowerData.setCooldown(p,power,ticks);
    }

    public static void cycle(ServerPlayer p, int dir) {
        if (dir == 0) return;
        String discipline = Powers.get(PowerData.selected(p)).disciplineKey();
        int sel = PowerData.selected(p);
        for (int i = 0; i < Powers.count(); i++) {
            sel = Math.floorMod(sel + dir, Powers.count());
            if (Powers.get(sel).disciplineKey().equals(discipline) && SkillTree.isUnlocked(p, Powers.get(sel))) break;
        }
        select(p,sel);
    }

    public static void select(ServerPlayer p, int sel) {
        if (sel < 0 || sel >= Powers.count() || !SkillTree.isUnlocked(p,Powers.get(sel))) return;
        stopChannels(p);
        PowerData.setSelected(p, sel);
        sync(p);
    }

    public static void stopChannels(ServerPlayer p) {
        Powers.FORCE_SLING.cancel(p);
        Powers.FORCE_LIGHTNING.stopChannel(p, false);
        Powers.EMERALD_LIGHTNING.stopChannel(p, false);
        Powers.FORCE_CHOKE.release(p);
    }

    /** Save only the prior selection. Testing never overwrites paid ranks, story choices or skill points. */
    public static void testForce(ServerPlayer p, boolean enable) {
        var data = PowerData.root(p);
        if (enable == data.contains(ForcePath.TEST_SELECTION)) return;
        stopChannels(p);
        if (enable) {
            data.putInt(ForcePath.TEST_SELECTION, PowerData.selected(p));
            if (!Powers.get(PowerData.selected(p)).isForce())
                PowerData.setSelected(p, Powers.indexOf(Powers.FORCE_PUSH));
        } else {
            PowerData.setSelected(p, data.getInt(ForcePath.TEST_SELECTION));
            data.remove(ForcePath.TEST_SELECTION);
            SkillTree.ensureSelectable(p);
        }
        sync(p);
    }

    public static void channel(ServerPlayer p, boolean active) {
        if (!active) {
            Powers.FORCE_SLING.release(p);
            Powers.FORCE_LIGHTNING.stopChannel(p, true);
            Powers.EMERALD_LIGHTNING.stopChannel(p, true);
            Powers.FORCE_CHOKE.release(p);
            return;
        }
        if (p.isSpectator() || !p.isAlive() || com.pinnacle.pop.law.Police.detained(p)) return;
        Power power = Powers.get(PowerData.selected(p));
        if (!power.isChanneled()) return;
        if (!SkillTree.isUnlocked(p, power)) { deny(p, SkillTree.lockReason(p, power)); return; }
        if (PowerData.cooldownLeft(p, power) > 0) { deny(p, "On cooldown"); return; }
        if (PowerData.mana(p) < power.cost) { deny(p, "Not enough Mana"); return; }
        if (power == Powers.FORCE_CHOKE || power == Powers.FORCE_SLING) cast(p, true);
        else if (power instanceof ForceLightning lightning) {
            lightning.startChannel(p, p.serverLevel());
        }
    }

    private static void deny(ServerPlayer p, String msg) {
        p.displayClientMessage(Component.literal(msg).withStyle(ChatFormatting.RED), true);
    }

    public static void sync(ServerPlayer p) {
        float max = PowerData.maxMana(p);
        int[] cds = new int[Powers.count()];
        for (int i = 0; i < cds.length; i++) cds[i] = PowerData.cooldownLeft(p, Powers.get(i));
        ForcePath path = ForcePath.current(p);
        boolean sorcery = Playtest.active(p) || Campaign.sorcery(p);
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p),
                new SyncPacket(PowerData.selected(p), PowerData.mana(p), max, cds,
                        SkillTree.unlockedMask(p, path, sorcery), PowerData.skillPoints(p), SkillTree.ranks(p, path), path, sorcery,
                        com.pinnacle.pop.mmo.GalacticLevel.total(p), SkillTree.hunter(p), LightningPath.current(p)));
    }

    public static float grantMana(ServerPlayer p, float amount, int surgeTicks, boolean playFx) {
        float gained = PowerData.addMana(p, amount);
        if (surgeTicks > 0) {
            long until = p.level().getGameTime() + surgeTicks;
            if (until > PowerData.manaSurgeUntil(p)) PowerData.setManaSurgeUntil(p, until);
        }
        sync(p);
        if (playFx && p.level() instanceof ServerLevel l) {
            Fx.send(l, p.position(), 48, FxKind.MANA_GAIN, p.getX(), p.getY(), p.getZ(), Math.max(gained, amount), 0);
            Fx.soundVar(l, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.75f, 1.35f);
        }
        return gained;
    }

    public static boolean upgradeMaxMana(ServerPlayer p, float bonus, float softCap) {
        float curMax = PowerData.maxMana(p);
        if (curMax < softCap) {
            float nextMax = Math.min(softCap, curMax + bonus);
            PowerData.setMaxMana(p, nextMax);
            PowerData.setMana(p, nextMax);
            sync(p);
            if (p.level() instanceof ServerLevel l) {
                Fx.send(l, p.position(), 64, FxKind.MANA_GAIN, p.getX(), p.getY(), p.getZ(), bonus, 1);
                Fx.soundVar(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 1.25f);
                Fx.soundVar(l, p.position(), SoundEvents.PLAYER_LEVELUP, 0.65f, 1.45f);
            }
            Reward.SKILL.flash(p,"Max mana",Component.literal(Integer.toString(Math.round(nextMax))));
            return true;
        }
        return grantMana(p, curMax, 0, true) > 0f;
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Playtest.check(p);
        Powers.ONLY_THE_FORCE.tick(p);
        float max = PowerData.maxMana(p);
        Powers.FORCE_CHOKE.tick(p);
        float mana = PowerData.mana(p);
        boolean channeling = Powers.FORCE_LIGHTNING.isChanneling(p) || Powers.EMERALD_LIGHTNING.isChanneling(p)
                || Powers.FORCE_CHOKE.isHolding(p)
                || Powers.FORCE_SLING.isHolding(p);
        float baseRegen = channeling ? 0f : PowerData.manaRegen(p) * com.pinnacle.pop.mmo.GalacticProfile.manaRegenMultiplier(p)
                * com.pinnacle.pop.relic.RelicCombat.regen(p);
        float regen = baseRegen + (p.level().getGameTime() < PowerData.manaSurgeUntil(p) ? 0.25f : 0f);
        boolean regenning = mana < max && regen > 0f;
        if (regenning) PowerData.setMana(p, Math.min(max, mana + regen));
        SkillTree.tickLevels(p);
        if (p.tickCount % 5 == 0 && (regenning || channeling || PowerData.hasAnyCooldown(p) || p.tickCount % 40 == 0)) {
            sync(p);
        }
    }

    private static void clearChannels(ServerPlayer p) {
        Powers.ONLY_THE_FORCE.finish(p);
        Powers.FORCE_SLING.cancel(p);
        Powers.FORCE_LIGHTNING.clearPlayer(p);
        Powers.EMERALD_LIGHTNING.clearPlayer(p);
        Powers.FORCE_CHOKE.release(p);
    }

    @SubscribeEvent
    public void onClone(PlayerEvent.Clone e) {
        // Keep selection and per-player tuning overrides across death; reset cooldowns/energy so respawn isn't punished.
        if (e.getOriginal() instanceof ServerPlayer oldSp) {
            Playtest.end(oldSp);
            clearChannels(oldSp);
        }
        var old = PowerData.root(e.getOriginal());
        var fresh = PowerData.root(e.getEntity());
        fresh.putInt("selected", old.getInt("selected"));
        if (old.contains(ForcePath.TEST_SELECTION)) fresh.putInt(ForcePath.TEST_SELECTION, old.getInt(ForcePath.TEST_SELECTION));
        if (old.contains("max_mana")) fresh.putFloat("max_mana", old.getFloat("max_mana"));
        if (old.contains("mana_regen")) fresh.putFloat("mana_regen", old.getFloat("mana_regen"));
        if (old.contains("cd_mult")) fresh.putFloat("cd_mult", old.getFloat("cd_mult"));
        // Skill tree progress is permanent.
        if (old.contains("force_ranks")) fresh.put("force_ranks", old.getCompound("force_ranks").copy());
        if (old.contains("unlocked")) fresh.put("unlocked", old.getCompound("unlocked").copy());
        fresh.putInt("skill_points", old.getInt("skill_points"));
        fresh.putInt("peak_level", old.getInt("peak_level"));
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            VoxelSwarm.clearPlayer(p.getUUID());
            VoxelLegion.clearPlayer(p.getUUID());
            clearChannels(p);
            p.setNoGravity(false);
            SkillTree.ensureSelectable(p);
            sync(p);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            Playtest.end(p);
            VoxelSwarm.clearPlayer(p.getUUID());
            VoxelLegion.clearPlayer(p.getUUID());
            clearChannels(p);
            p.setNoGravity(false);
        }
    }

    @SubscribeEvent
    public void onItemUseFinish(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItem();
        if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            grantMana(p, PowerData.maxMana(p), 600, true);
        } else if (stack.is(Items.GOLDEN_APPLE)) {
            grantMana(p, 35f, 0, true);
        } else if (stack.is(Items.CHORUS_FRUIT)) {
            grantMana(p, 20f, 0, true);
        } else if (stack.is(Items.HONEY_BOTTLE)) {
            grantMana(p, 15f, 0, true);
        } else if (stack.is(Items.GLOW_BERRIES)) {
            grantMana(p, 10f, 0, true);
        }
    }

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem e) {
        if (e.getSide().isClient() || !(e.getEntity() instanceof ServerPlayer p)) return;
        if (!p.isShiftKeyDown()) return;
        ItemStack stack = e.getItemStack();
        float grant = stack.is(Items.AMETHYST_SHARD) ? 15f : stack.is(Items.LAPIS_LAZULI) ? 12f : 0f;
        if (grant <= 0f) return;
        if (p.getCooldowns().isOnCooldown(stack.getItem()) || PowerData.mana(p) >= PowerData.maxMana(p)) return;

        grantMana(p, grant, 0, true);
        p.getCooldowns().addCooldown(stack.getItem(), 10);
        if (!p.getAbilities().instabuild) stack.shrink(1);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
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

    static boolean isJedi(net.minecraft.world.entity.LivingEntity actor) {
        if (actor instanceof com.pinnacle.pop.entity.SaberDuelist duelist) return duelist.knight() || duelist.master();
        if (!(actor instanceof ServerPlayer p)) return actor instanceof com.pinnacle.pop.city.TempleJedi;
        return switch (ForcePath.earned(p)) {
            case INITIATE, PADAWAN, KNIGHT, MASTER -> true;
            case LEGACY -> Campaign.jediKnight(p) || com.pinnacle.pop.mmo.GalacticProfile.pledged(p)
                    == com.pinnacle.pop.mmo.GalacticFaction.JEDI_ORDER;
            default -> false;
        };
    }

    /** The passive has a hard cutoff. Timed protection from powers remains independent. */
    @SubscribeEvent
    public void onFall(LivingFallEvent e) {
        boolean protectedByPower = e.getEntity() instanceof ServerPlayer p
                && p.level().getGameTime() <= PowerData.noFallUntil(p);
        if (protectedByPower || e.getDistance() < 100f && isJedi(e.getEntity())) {
            e.setDistance(0);
            e.setCanceled(true);
        }
    }

    // Double actual damage after guard catches, armor and both vanilla and Epic Fight duel caps.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onFocusedHit(LivingDamageEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity()!=p
                && Powers.ONLY_THE_FORCE.active(p)) e.setAmount(e.getAmount()*2);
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
