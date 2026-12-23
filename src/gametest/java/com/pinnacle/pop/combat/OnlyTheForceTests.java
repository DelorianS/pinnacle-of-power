package com.pinnacle.pop.combat;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.power.*;
import com.pinnacle.pop.registry.Sabers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.pinnacle.pop.power.Powers.*;

@GameTestHolder("pinnacleofpower")
@PrefixGameTestTemplate(false)
public class OnlyTheForceTests {
    private static ServerPlayer player(GameTestHelper h, String name) {
        var level = h.getLevel();
        var p = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean hasDisconnected() { return false; }
        };
        p.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), p) {
            @Override public void send(Packet<?> packet) {}
        };
        level.addNewPlayer(p);
        p.setPos(h.absoluteVec(new Vec3(5.5, 3, 1.5)));
        p.setNoGravity(true);
        p.setItemInHand(InteractionHand.MAIN_HAND, Sabers.Design.SOLSTICE.item.get().getDefaultInstance());
        var story = new CompoundTag();
        story.putString("stage", "KNIGHT");
        PowerData.root(p).put("chronicle", story);
        PowerData.root(p).putInt("galactic_xp", Integer.MAX_VALUE);
        PowerData.setMana(p, 100);
        PowerData.setSelected(p, indexOf(ONLY_THE_FORCE));
        return p;
    }

    private static void remove(ServerPlayer p) {
        p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    @GameTest(template="arena", batch="unity")
    public static void jediLevelGate(GameTestHelper h) {
        var p = player(h, "UnityGate");
        try {
            var root = PowerData.root(p);
            int max = GalacticLevel.total(p);
            var story = root.getCompound("chronicle");
            SkillTree.grant(p, ONLY_THE_FORCE);
            for (String stage : new String[]{"SITH", "CALL", "LEGACY"}) {
                story.putString("stage", stage);
                h.assertTrue(!SkillTree.isUnlocked(p, ONLY_THE_FORCE), stage + " gained Jedi focus");
            }
            story.putString("stage", "KNIGHT");
            root.putInt("galactic_xp", max - 1);
            PowerManager.cast(p);
            h.assertTrue(!ONLY_THE_FORCE.active(p) && PowerData.mana(p) == 100, "Level 49 cast");
            root.putInt("galactic_xp", max);
            h.assertTrue((SkillTree.unlockedMask(p) & 1L << indexOf(ONLY_THE_FORCE)) != 0, "Missing level 50 node");
            h.assertTrue(!SkillTree.canRank(ONLY_THE_FORCE), "Focus is a fixed bonus");
            PowerManager.cast(p);
            h.assertTrue(ONLY_THE_FORCE.active(p), "Knight cannot cast");
            story.putString("stage", "SITH");
            ONLY_THE_FORCE.tick(p);
            story.putString("stage", "MASTER");
            h.assertTrue(!ONLY_THE_FORCE.active(p), "Focus survived leaving the Order");
        } finally { remove(p); }
        h.succeed();
    }

    private static float damage(LivingEntity target, DamageSource source) {
        var event = new LivingDamageEvent(target, source, 12);
        MinecraftForge.EVENT_BUS.post(event);
        return event.getAmount();
    }

    @GameTest(template="arena", batch="unity")
    public static void damageAndGuard(GameTestHelper h) {
        var p = player(h, "UnityBlade");
        var foe = player(h, "UnityGuard");
        try {
            foe.setPos(p.position().add(0, 0, 2));
            var melee = p.damageSources().playerAttack(p);
            var ranged = p.damageSources().indirectMagic(EntityType.ARROW.create(h.getLevel()), p);
            var mob = EntityType.IRON_GOLEM.create(h.getLevel());
            float cut = damage(foe, melee), spell = damage(mob, ranged);
            PowerManager.cast(p);
            h.assertTrue(cut > 0 && damage(foe, melee) == 2 * cut, "Capped saber damage");
            h.assertTrue(spell > 0 && damage(mob, ranged) == 2 * spell, "Indirect damage");
            h.assertTrue(damage(p, ranged) == 12, "Amplified self damage");
            BladeDuel.spend(foe, p, 10, true);
            BladeDuel.spend(p, foe, 10, true);
            h.assertTrue(100 - BladeDuel.poise(foe) == 2 * (100 - BladeDuel.poise(p)), "Guard and wear");
            h.assertTrue(BladeDuel.spend(mob, p, 50, false), "Guard failed to break");
        } finally {
            remove(foe);
            remove(p);
        }
        h.succeed();
    }

    @GameTest(template="arena", batch="unity", timeoutTicks=450)
    public static void twentySeconds(GameTestHelper h) {
        var p = player(h, "UnityClock");
        PowerData.setCooldown(p, FORCE_PULL, 90);
        PowerManager.startCooldown(p, FORCE_PUSH);
        int normal = PowerData.cooldownLeft(p, FORCE_PUSH);
        PowerManager.cast(p);
        PowerManager.cast(p);
        h.assertTrue(ONLY_THE_FORCE.active(p) && PowerData.mana(p) == 60, "Cast or recast cost");
        h.assertTrue(PowerData.cooldownLeft(p, ONLY_THE_FORCE) == 1800, "Own recovery shortened");
        h.assertTrue(PowerData.cooldownLeft(p, FORCE_PULL) == 30, "Existing timer");
        PowerManager.startCooldown(p, FORCE_PUSH);
        h.assertTrue(PowerData.cooldownLeft(p, FORCE_PUSH) == Math.round(normal / 3f), "Fresh timer");
        PowerManager.applyCooldown(p, EMERALD_LIGHTNING, 80);
        h.assertTrue(PowerData.cooldownLeft(p, EMERALD_LIGHTNING) == 27, "Channel timer");
        h.runAfterDelay(399, () -> h.assertTrue(ONLY_THE_FORCE.active(p), "Ended early"));
        h.runAfterDelay(400, () -> {
            try {
                h.assertTrue(!ONLY_THE_FORCE.active(p), "Still active after 20 seconds");
                PowerManager.startCooldown(p, FORCE_PUSH);
                h.assertTrue(PowerData.cooldownLeft(p, FORCE_PUSH) == normal, "Recovery did not reset");
                h.assertTrue(damage(EntityType.COW.create(h.getLevel()), p.damageSources().playerAttack(p)) == 12,
                        "Damage did not reset");
            } finally { remove(p); }
            h.succeed();
        });
    }
}
