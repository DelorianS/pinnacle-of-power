package com.pinnacle.pop.combat;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.net.GuardInput;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.Sabers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Rules shared by both combat modes. Nothing here names an Epic Fight class. */
@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class BladeDuelTests {
    private static final GuardInput UP = new GuardInput(true, false, 0, 0, 0);

    private static ServerPlayer player(GameTestHelper h, Vec3 at, float yaw) {
        var level = h.getLevel();
        var p = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "DuelTest"));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND), p) {
            @Override public void send(Packet<?> packet) {}
        };
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Sabers.Design.SOLSTICE.item.get()));
        p.moveTo(h.absoluteVec(at));
        level.addNewPlayer(p);
        p.setYRot(yaw);
        p.setYHeadRot(yaw);
        p.setOnGround(true);
        p.tickCount = 200;
        return p;
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 11; x++) for (int z = 0; z < 11; z++) h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
    }

    // Tall enough that a leap or a Force push cannot carry anyone out.
    private static void ring(GameTestHelper h) {
        floor(h);
        for (int i = 0; i < 11; i++) for (int y = 3; y < 10; y++) {
            h.setBlock(new BlockPos(i, y, 0), Blocks.GLASS);
            h.setBlock(new BlockPos(i, y, 10), Blocks.GLASS);
            h.setBlock(new BlockPos(0, y, i), Blocks.GLASS);
            h.setBlock(new BlockPos(10, y, i), Blocks.GLASS);
        }
        // Springs above the test world pour into anything left open, and a current pins fighters to the wall.
        for (var at : BlockPos.betweenClosed(0, 10, 0, 10, 10, 10)) h.setBlock(at, Blocks.GLASS);
    }

    private static SaberDuelist foe(GameTestHelper h, EntityType<SaberDuelist> type, ServerPlayer p) {
        var foe = h.spawnWithNoFreeWill(type, 5, 3, 6);
        foe.setPos(p.position().add(0, 0, 1.8));
        foe.setYRot(180);
        foe.setYHeadRot(180);
        foe.setYBodyRot(180);
        foe.tickCount = 200;
        return foe;
    }

    // True when the cut was met by a blade.
    private static boolean met(LivingEntity target, DamageSource source, float damage) {
        return MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(target, source, damage));
    }

    private static boolean swing(ServerPlayer p, LivingEntity target, float damage) {
        ForgeHooks.onPlayerAttackTarget(p, target);
        return met(target, p.damageSources().playerAttack(p), damage);
    }

    private static void remove(GameTestHelper h, ServerPlayer p) {
        h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void readyBladeMeetsCuts(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        try {
            var foe = foe(h, ModEntities.ASH.get(), p);
            var cut = p.damageSources().mobAttack(foe);
            int caught = 0;
            while (!BladeDuel.broken(p) && caught < 12) {
                h.assertTrue(met(p, cut, 10), "Cut " + caught + " is caught without holding guard");
                caught++;
                p.tickCount += 8;
            }
            h.assertTrue(caught >= 4 && caught <= 7, "Passive defence holds a while, then gives: " + caught);
            // The blow that breaks the guard was caught. The one after it is not.
            h.assertFalse(met(p, cut, 10), "Open guard lets the next cut through");
            MinecraftForge.EVENT_BUS.post(new LivingDamageEvent(p, cut, 6));
            p.tickCount += BladeDuel.HIT_CLOSES;
            h.assertTrue(met(p, cut, 10), "One clean hit ends the opening");
            h.succeed();
        } finally { remove(h, p); }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void heldGuardOutlastsReflex(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        var q = player(h, new Vec3(1.5, 3, 4.5), 0);
        try {
            var foe = foe(h, ModEntities.ASH.get(), p);
            var other = foe(h, ModEntities.ASH.get(), q);
            BladeGuard.input(p, UP);
            for (int i = 0; i < 3; i++) {
                p.tickCount += 7;
                q.tickCount += 7;
                BladeGuard.input(p, UP);
                h.assertTrue(met(p, p.damageSources().mobAttack(foe), 14) && met(q, q.damageSources().mobAttack(other), 14), "Both catch");
            }
            h.assertTrue(BladeDuel.poise(p) > BladeDuel.poise(q) + 12, "Guard " + BladeDuel.poise(p) + " against reflex " + BladeDuel.poise(q));
            h.succeed();
        } finally { remove(h, p); remove(h, q); }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void raisedGuardPaysOff(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        var q = player(h, new Vec3(1.5, 3, 4.5), 0);
        try {
            var foe = foe(h, ModEntities.ASH.get(), p);
            var other = foe(h, ModEntities.ASH.get(), q);
            for (float damage : new float[]{1, 5, 8, 14, 30})
                h.assertTrue(BladeDuel.guardCost(p.damageSources().mobAttack(foe), damage) <= Math.max(BladeDuel.GUARD_MIN,
                        Math.ceil(Math.min(BladeDuel.CATCH_MAX, BladeDuel.CATCH_BASE + BladeDuel.CATCH_PER_DAMAGE * damage) * .6)),
                        "Guard is always the cheaper answer at " + damage);
            BladeGuard.input(p, UP);
            p.tickCount += 7;
            BladeGuard.input(p, UP);
            h.assertTrue(BladeDuel.riposteTarget(p) == null, "Nothing to answer yet");
            h.assertTrue(met(p, p.damageSources().mobAttack(foe), 10), "Held guard");
            h.assertTrue(BladeDuel.poise(foe) == 100 - BladeDuel.BITE, "The attacker pays too: " + BladeDuel.poise(foe));
            h.assertTrue(BladeDuel.riposteTarget(p) == foe, "The counter is ready");
            // The same cut, with and without a guarded catch behind it.
            int before = BladeDuel.poise(foe);
            h.assertTrue(swing(p, foe, 8) && swing(q, other, 8), "Both cuts are met");
            int riposte = before - BladeDuel.poise(foe), plain = 100 - BladeDuel.poise(other);
            h.assertTrue(riposte > plain * 1.35, "Riposte " + riposte + " against " + plain);
            h.assertTrue(BladeDuel.riposteTarget(p) == null, "One answer per catch");
            h.assertTrue(met(q, q.damageSources().mobAttack(other), 10) && BladeDuel.riposteTarget(q) == null, "Reflexes earn no riposte");
            p.tickCount += 10;
            foe.tickCount += 10;
            BladeGuard.input(p, UP);
            p.tickCount += 7;
            BladeGuard.input(p, UP);
            h.assertTrue(met(p, p.damageSources().mobAttack(foe), 10), "Guard again");
            p.tickCount += BladeDuel.RIPOSTE;
            h.assertTrue(BladeDuel.riposteTarget(p) == null, "The moment passes");
            h.succeed();
        } finally { remove(h, p); remove(h, q); }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void riposteCannotBeRead(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        try {
            var foe = foe(h, ModEntities.JEDI_KNIGHT.get(), p);
            foe.setTarget(p);
            foe.setNoAi(false);
            for (int i = 0; i < 3; i++) {
                swing(p, foe, 7);
                p.tickCount += 8;
                foe.tickCount += 8;
            }
            BladeGuard.input(p, UP);
            p.tickCount += 7;
            BladeGuard.input(p, UP);
            h.assertTrue(met(p, p.damageSources().mobAttack(foe), 8), "Guarded");
            // The fourth light cut in a rhythm would be turned, see duelistReadsRhythm.
            h.assertTrue(swing(p, foe, 7) && BladeDuel.opening(p, foe) == 0, "The riposte is caught, never turned");
            h.succeed();
        } finally { remove(h, p); }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void bladesAnswerTheLine(GameTestHelper h) {
        var random = h.getLevel().getRandom();
        for (int i = 0; i < 60; i++) for (int beat = 1; beat < 4; beat++) {
            h.assertTrue(BladeForm.answer(BladeForm.FOREHAND, beat, random).side < 0, "A forehand arrives on the left");
            h.assertTrue(BladeForm.answer(BladeForm.BACKHAND, beat, random).side > 0, "A backhand arrives on the right");
            h.assertTrue(BladeForm.answer(BladeForm.OVERHEAD, beat, random) == BladeForm.HIGH, "Overhead");
            h.assertTrue(BladeForm.answer(BladeForm.THRUST, beat, random) == BladeForm.WRAP, "Thrust");
        }
        for (var form : BladeForm.values()) h.assertTrue(BladeForm.of(form.code()) == form, "Codes survive the network");
        h.succeed();
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void perfectParryOpensAttacker(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        try {
            var foe = foe(h, ModEntities.JEDI_KNIGHT.get(), p);
            h.assertTrue(swing(p, foe, 9), "A ready duelist meets the first cut");
            foe.tickCount += 10;
            p.tickCount += 10;
            BladeGuard.input(p, UP);
            h.assertTrue(met(p, p.damageSources().mobAttack(foe), 10), "Parry");
            h.assertTrue(BladeDuel.opening(foe, p) > 10, "The parried blade is out of line");
            h.assertFalse(swing(p, foe, 9), "Riposte reaches the body");
            foe.tickCount += BladeDuel.EXPOSED;
            h.assertTrue(swing(p, foe, 9), "A late riposte is met");
            h.succeed();
        } finally { remove(h, p); }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void playersClash(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        var q = player(h, new Vec3(5.5, 3, 6.5), 180);
        boolean pvp = p.server.isPvpAllowed();
        p.server.setPvpAllowed(true);
        try {
            h.assertTrue(swing(p, q, 9) && swing(q, p, 9), "Both players catch by reflex");
            p.tickCount += 8;
            q.tickCount += 8;
            BladeGuard.input(q, UP);
            h.assertTrue(swing(p, q, 9), "Parry");
            h.assertTrue(BladeDuel.opening(p, q) > 10 && BladeDuel.opening(q, p) == 0, "Only the attacker is open");
            h.assertFalse(swing(q, p, 9), "The riposte lands");
            var hit = new LivingDamageEvent(p, q.damageSources().playerAttack(q), 40);
            MinecraftForge.EVENT_BUS.post(hit);
            h.assertTrue(hit.getAmount() <= BladeDuel.DUEL_CAP, "Capped at " + hit.getAmount());
            p.server.setPvpAllowed(false);
            q.tickCount += 60;
            h.assertFalse(BladeDuel.opponents(p, q), "No duel rules without PvP");
            h.succeed();
        } finally {
            p.server.setPvpAllowed(pvp);
            remove(h, p);
            remove(h, q);
        }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void thrownSaberIsBattedAway(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 2.5), 0);
        var foe = foe(h, ModEntities.ASH.get(), p);
        var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 3, 6);
        foe.setPos(p.position().add(0, 0, 5));
        zombie.setPos(p.position().add(0, 0, 2.6));
        float zombieHealth = zombie.getHealth(), foeHealth = foe.getHealth();
        com.pinnacle.pop.entity.ReturningSaber.press(p);
        h.runAfterDelay(16, () -> {
            remove(h, p);
            h.assertTrue(zombie.getHealth() < zombieHealth, "The throw still cuts a zombie on the way");
            h.assertTrue(foe.getHealth() == foeHealth, "A ready duelist bats it away");
            h.assertTrue(BladeDuel.poise(foe) < 100, "At the price of some poise");
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void guardBreakAndRecovery(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        try {
            var foe = foe(h, ModEntities.ASH.get(), p);
            int cuts = 0;
            while (!BladeDuel.broken(foe) && cuts++ < 20) {
                h.assertTrue(swing(p, foe, 12), "Ash meets cut " + cuts);
                p.tickCount += 7;
                foe.tickCount += 7;
            }
            h.assertTrue(BladeDuel.broken(foe) && cuts <= 8, "Pressure breaks Ash after " + cuts);
            // The break has already aged past its grace ticks.
            h.assertFalse(swing(p, foe, 12), "Broken guard is open");
            foe.tickCount += BladeDuel.BREAK_TICKS;
            h.assertFalse(BladeDuel.broken(foe), "The window closes");
            h.assertTrue(BladeDuel.poise(foe) >= BladeDuel.POISE_AFTER_BREAK, "Poise returns with the blade");
            h.assertTrue(swing(p, foe, 12), "A recovered blade meets cuts again");
            int tired = BladeDuel.poise(foe);
            foe.tickCount += 100;
            h.assertTrue(BladeDuel.poise(foe) > tired + 20, "Rest restores the guard");
            h.succeed();
        } finally { remove(h, p); }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void duelistReadsRhythm(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        try {
            var foe = foe(h, ModEntities.JEDI_KNIGHT.get(), p);
            foe.setTarget(p);
            foe.setNoAi(false);
            int light = 0;
            while (BladeDuel.opening(p, foe) == 0 && light++ < 8) {
                h.assertTrue(swing(p, foe, 7), "Light cut is met");
                p.tickCount += 8;
                foe.tickCount += 8;
            }
            h.assertTrue(light == 4, "Fourth light cut in a rhythm is turned, was " + light);
            h.assertFalse(met(p, p.damageSources().mobAttack(foe), 8), "The answer finds an opening");
            foe.tickCount += 80;
            p.tickCount += 80;
            for (int i = 0; i < 6; i++) {
                swing(p, foe, i % 2 == 0 ? 7 : 16);
                h.assertTrue(BladeDuel.opening(p, foe) == 0, "Mixing in heavy cuts spoils the read");
                p.tickCount += 8;
                foe.tickCount += 8;
            }
            h.succeed();
        } finally { remove(h, p); }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void flankAndBusyHands(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        try {
            var foe = foe(h, ModEntities.ASH.get(), p);
            var cut = p.damageSources().mobAttack(foe);
            p.setYRot(180);
            h.assertFalse(met(p, cut, 8), "A cut from behind lands");
            p.setYRot(0);
            h.assertTrue(met(p, cut, 8), "The same cut from the front is met");
            p.tickCount += 10;
            foe.setYHeadRot(0);
            h.assertFalse(swing(p, foe, 8), "Duelists can be flanked too");
            h.succeed();
        } finally { remove(h, p); }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void othersStillFallToTheBlade(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        try {
            var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 3, 6);
            zombie.setPos(p.position().add(0, 0, 1.8));
            zombie.setYHeadRot(180);
            for (int i = 0; i < 4; i++) h.assertFalse(swing(p, zombie, 14), "No mob without a saber can catch one");
            var damage = new LivingDamageEvent(zombie, p.damageSources().playerAttack(p), 14);
            MinecraftForge.EVENT_BUS.post(damage);
            h.assertTrue(damage.getAmount() == 14, "Sabers keep their full damage");
            h.assertFalse(met(p, p.damageSources().mobAttack(zombie), 5), "An open stance does not block claws");
            zombie.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            h.assertFalse(swing(p, zombie, 14), "Iron does not stop plasma");
            h.assertTrue(BladeDuel.poise(p) == 100, "No poise spent on ordinary fights");
            var foe = foe(h, ModEntities.ASH.get(), p);
            SaberItem.toggle(p);
            h.assertFalse(met(p, p.damageSources().mobAttack(foe), 9), "A retracted saber defends nobody");
            h.succeed();
        } finally { remove(h, p); }
    }

    @GameTest(template = "arena", batch = "blade_duel")
    public static void flurryTiming(GameTestHelper h) {
        var score = new BladeFlurry.Score();
        h.assertTrue(score.press(3) == BladeFlurry.Score.NONE, "Clicks left over from the exchange are free");
        h.assertTrue(score.press(BladeFlurry.BEATS[0]) == BladeFlurry.Score.BEST, "Dead on the beat");
        h.assertTrue(score.press(BladeFlurry.BEATS[1] + 2) == BladeFlurry.Score.GOOD, "Two ticks late still counts");
        h.assertTrue(score.press(BladeFlurry.BEATS[2] - 4) == BladeFlurry.Score.MISS, "Too early spends the beat");
        h.assertTrue(score.press(BladeFlurry.BEATS[2]) != BladeFlurry.Score.BEST && score.marks[2] == BladeFlurry.Score.MISS, "And cannot be taken back");
        var mash = new BladeFlurry.Score();
        for (int t = 0; t < BladeFlurry.END; t += 2) mash.press(t);
        h.assertTrue(mash.points() <= 4, "Hammering the button earns " + mash.points());
        for (int style = 0; style < BladeFlurry.STYLES; style++) for (int beat = 0; beat < BladeFlurry.BEATS.length; beat++) {
            var one = BladeFlurry.line(style, beat, true);
            var two = BladeFlurry.line(style, beat, false);
            h.assertTrue(one == two ? one == BladeForm.HIGH || one == BladeForm.LOW : one.side * two.side < 0, "Both sides meet at one point");
        }
        h.succeed();
    }

    /** Blades that meet again and again break into a flurry. Good timing wins the opening, and standing still loses it. */
    @GameTest(template = "arena", batch = "flurry", timeoutTicks = 160)
    public static void flurryRewardsTiming(GameTestHelper h) { flurry(h, true); }

    @GameTest(template = "arena", batch = "flurry", timeoutTicks = 160)
    public static void flurryPunishesSilence(GameTestHelper h) { flurry(h, false); }

    private static void flurry(GameTestHelper h, boolean play) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        var foe = foe(h, ModEntities.ASH.get(), p);
        foe.setNoAi(false);
        foe.goalSelector.removeAllGoals(g -> true);
        foe.targetSelector.removeAllGoals(g -> true);
        foe.setOnGround(true);
        h.assertFalse(BladeFlurry.ready(foe, p), "Nobody opens a duel with one");
        for (int i = 0; i < BladeFlurry.WARM && !BladeFlurry.active(p); i++) {
            BladeGuard.input(p, UP);
            met(p, p.damageSources().mobAttack(foe), 4);
            p.tickCount += 7;
            foe.tickCount += 7;
        }
        if (!BladeFlurry.active(p)) met(p, p.damageSources().mobAttack(foe), 4);
        h.assertTrue(BladeFlurry.active(p) && BladeFlurry.active(foe), "A long exchange opens a flurry");
        h.assertTrue(met(p, p.damageSources().mobAttack(foe), 4), "Their cuts belong to the choreography");
        long start = h.getLevel().getGameTime();
        h.onEachTick(() -> {
            p.tickCount++;
            p.setOnGround(true);
            int age = (int)(h.getLevel().getGameTime() - start);
            if (play) for (int beat : BladeFlurry.BEATS) if (age == beat) BladeFlurry.press(p);
        });
        h.runAfterDelay(BladeFlurry.END + 4, () -> {
            try {
                h.assertFalse(BladeFlurry.active(p) || BladeFlurry.active(foe) || BladeBind.locked(p), "Everybody is let go");
                if (play) h.assertTrue(BladeDuel.opening(foe, p) > 0, "Perfect time opens the opponent");
                else h.assertTrue(BladeDuel.opening(p, foe) > 0, "Silence leaves the player open");
                h.assertFalse(BladeFlurry.ready(foe, p), "The next one has to be earned");
                h.succeed();
            } finally { remove(h, p); foe.discard(); }
        });
    }

    @GameTest(template = "arena", batch = "flurry", timeoutTicks = 60)
    public static void woundEndsFlurry(GameTestHelper h) {
        floor(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        var foe = foe(h, ModEntities.ASH.get(), p);
        BladeFlurry.begin(foe, p, 0);
        h.runAfterDelay(5, () -> foe.hurt(h.getLevel().damageSources().magic(), 2));
        h.runAfterDelay(9, () -> {
            try {
                h.assertFalse(BladeFlurry.active(p) || BladeFlurry.active(foe), "A third hand breaks it off");
                h.assertTrue(BladeDuel.opening(p, foe) == 0 && BladeDuel.opening(foe, p) == 0, "Nobody is punished for it");
                h.succeed();
            } finally { remove(h, p); foe.discard(); }
        });
    }

    /** Across open floor a duelist coils, leaves the ground and comes down on the blade. */
    @GameTest(template = "arena", batch = "leap", timeoutTicks = 300)
    public static void duelistLeaps(GameTestHelper h) {
        ring(h);
        var p = player(h, new Vec3(5.5, 3, 1.7), 0);
        var foe = h.spawn(ModEntities.ASH.get(), 5, 3, 8);
        foe.setPos(h.absoluteVec(new Vec3(5.5, 3, 8.6)));
        double floor = foe.getY();
        double[] top = {0};
        int[] caught = {0};
        var watch = new Object() {
            @net.minecraftforge.eventbus.api.SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST, receiveCanceled = true)
            public void leapt(LivingAttackEvent e) { if (e.getEntity() == p && e.getSource().getEntity() == foe) caught[0]++; }
        };
        MinecraftForge.EVENT_BUS.register(watch);
        h.onEachTick(() -> {
            p.tickCount++;
            foe.setTarget(p);
            // Keep the distance open until the leap comes.
            if (top[0] < .5 && foe.distanceToSqr(p) < 25) foe.setPos(h.absoluteVec(new Vec3(5.5, 3, 8.6)));
            top[0] = Math.max(top[0], foe.getY() - floor);
        });
        h.succeedWhen(() -> {
            h.assertTrue(top[0] > 1.2, "Height " + top[0]);
            h.assertTrue(foe.onGround() && caught[0] > 0, "The cut reaches its target on the way down");
            System.out.println("[duel] leap height " + top[0] + ", landed " + Math.sqrt(foe.distanceToSqr(p)) + " away");
            MinecraftForge.EVENT_BUS.unregister(watch);
            remove(h, p);
        });
    }

    @GameTest(template = "arena", batch = "leap", timeoutTicks = 120)
    public static void duelistRalliesOnce(GameTestHelper h) {
        ring(h);
        var p = player(h, new Vec3(5.5, 3, 2.5), 0);
        var foe = h.spawn(ModEntities.JEDI_KNIGHT.get(), 5, 3, 5);
        foe.setTarget(p);
        foe.setHealth(foe.getMaxHealth() * .4f);
        BladeDuel.spend(foe, p, 60, true);
        double[] far = {0};
        h.onEachTick(() -> { p.tickCount++; foe.setTarget(p); far[0] = Math.max(far[0], foe.distanceToSqr(p)); });
        h.runAfterDelay(24, () -> {
            h.assertTrue(BladeDuel.poise(foe) > 74, "Guard restored: " + BladeDuel.poise(foe));
            h.assertTrue(far[0] > 16, "Breaks away: " + Math.sqrt(far[0]));
            BladeDuel.spend(foe, p, 60, true);
        });
        h.runAfterDelay(80, () -> {
            try {
                h.assertTrue(BladeDuel.poise(foe) < 74, "Only once");
                h.succeed();
            } finally { remove(h, p); foe.discard(); }
        });
    }

    @GameTest(template = "arena", batch = "blade_duel", timeoutTicks = 80)
    public static void bladeDiesWithItsOwner(GameTestHelper h) {
        floor(h);
        var foe = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 6);
        foe.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0);
        foe.hurt(h.getLevel().damageSources().genericKill(), 1000);
        h.runAfterDelay(14, () -> {
            h.assertFalse(SaberItem.lit(foe.getMainHandItem()), "The blade goes out");
            h.assertFalse(foe.isRemoved(), "The body is still falling");
        });
        if (com.pinnacle.pop.compat.Compat.epicFight())
            h.runAfterDelay(40, () -> h.assertFalse(foe.isRemoved(), "It stays until it has landed"));
        h.succeedWhen(() -> h.assertTrue(foe.isRemoved(), "Then it is gone"));
    }

    private static int totalMet, totalHits, finished;

    private record Tally(int[] met, int[] hits) {}

    // Count what the blades did in a live fight, read after every rule has had its say.
    private static Object watch(LivingEntity a, LivingEntity b, Tally tally) {
        return new Object() {
            @net.minecraftforge.eventbus.api.SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST, receiveCanceled = true)
            public void attack(LivingAttackEvent e) {
                if ((e.getEntity() == a && e.getSource().getEntity() == b || e.getEntity() == b && e.getSource().getEntity() == a)
                        && e.isCanceled()) tally.met[0]++;
            }
            @net.minecraftforge.eventbus.api.SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
            public void damage(LivingDamageEvent e) {
                if ((e.getEntity() == a && e.getSource().getEntity() == b || e.getEntity() == b && e.getSource().getEntity() == a)
                        && e.getAmount() > 0) tally.hits[0]++;
            }
        };
    }

    private static void fight(GameTestHelper h, EntityType<SaberDuelist> one, EntityType<SaberDuelist> two) {
        ring(h);
        var a = h.spawn(one, 5, 3, 3);
        var b = h.spawn(two, 5, 3, 7);
        var tally = new Tally(new int[1], new int[1]);
        var watch = watch(a, b, tally);
        MinecraftForge.EVENT_BUS.register(watch);
        int[] age = {0};
        h.onEachTick(() -> {
            age[0]++;
            if (a.isAlive() && b.isAlive()) {
                a.setTarget(b);
                b.setTarget(a);
            }
        });
        boolean[] counted = {false};
        h.succeedWhen(() -> {
            h.assertTrue(!a.isAlive() || !b.isAlive(), "Duel still running after " + age[0]);
            if (!counted[0]) {
                counted[0] = true;
                MinecraftForge.EVENT_BUS.unregister(watch);
                totalMet += tally.met[0];
                totalHits += tally.hits[0];
                finished++;
                System.out.println("[duel] " + one.getDescriptionId() + " vs " + two.getDescriptionId() + ": " + age[0]
                        + " ticks, met " + tally.met[0] + ", hits " + tally.hits[0] + ", health " + a.getHealth() + " / " + b.getHealth());
            }
            h.assertTrue(age[0] > 200, "Over in a flash: " + age[0]);
        });
    }

    @GameTest(template = "arena", batch = "blade_duel_live", timeoutTicks = 2400)
    public static void ashAgainstKnight(GameTestHelper h) { fight(h, ModEntities.ASH.get(), ModEntities.JEDI_KNIGHT.get()); }

    @GameTest(template = "arena", batch = "blade_duel_live", timeoutTicks = 2400)
    public static void lordAgainstMaster(GameTestHelper h) { fight(h, ModEntities.SITH_LORD.get(), ModEntities.JEDI_MASTER.get()); }

    @GameTest(template = "arena", batch = "blade_duel_live", timeoutTicks = 2400)
    public static void tideAgainstAsh(GameTestHelper h) { fight(h, ModEntities.TIDE.get(), ModEntities.ASH.get()); }

    @GameTest(template = "arena", batch = "blade_duel_live", timeoutTicks = 2400)
    public static void ashAgainstKnightAgain(GameTestHelper h) { fight(h, ModEntities.ASH.get(), ModEntities.JEDI_KNIGHT.get()); }

    @GameTest(template = "arena", batch = "blade_duel_live", timeoutTicks = 2400)
    public static void lordAgainstMasterAgain(GameTestHelper h) { fight(h, ModEntities.SITH_LORD.get(), ModEntities.JEDI_MASTER.get()); }

    @GameTest(template = "arena", batch = "blade_duel_live", timeoutTicks = 2400)
    public static void tideAgainstAshAgain(GameTestHelper h) { fight(h, ModEntities.TIDE.get(), ModEntities.ASH.get()); }

    /** One duel can be short and lucky. Six together show the shape of the fighting. */
    @GameTest(template = "arena", batch = "blade_duel_live", timeoutTicks = 2700)
    public static void mostlyClashing(GameTestHelper h) {
        h.succeedWhen(() -> {
            h.assertTrue(finished >= 6, "Duels still running");
            h.assertTrue(totalMet >= totalHits * 3, "Blades met " + totalMet + " times for " + totalHits + " hits");
        });
    }

    /** A player who only stands there still has a blade in hand. They lose, slowly. */
    @GameTest(template = "arena", batch = "idle_duel", timeoutTicks = 1200)
    public static void idlePlayerIsWornDown(GameTestHelper h) { outlast(h, false, 1150, 3); }

    /** Holding guard lasts longer and still loses. The advantage is in the answer. */
    @GameTest(template = "arena", batch = "turtle_duel", timeoutTicks = 2400)
    public static void guardAloneIsWornDown(GameTestHelper h) { outlast(h, true, 2350, 6); }

    private static void outlast(GameTestHelper h, boolean guard, int limit, int clashes) {
        ring(h);
        var p = player(h, new Vec3(5.5, 3, 4.5), 0);
        Vec3 start = p.position();
        var foe = h.spawn(ModEntities.JEDI_KNIGHT.get(), 5, 3, 7);
        var tally = new Tally(new int[1], new int[1]);
        var watch = watch(p, foe, tally);
        MinecraftForge.EVENT_BUS.register(watch);
        int[] age = {0};
        h.onEachTick(() -> {
            if (!p.isAlive() || p.isRemoved()) return;
            age[0]++;
            foe.setTarget(p);
            // A fake player has no client to correct wall clipping after knockback.
            if (p.isInWall()) {
                p.setPos(start);
                p.setDeltaMovement(Vec3.ZERO);
            }
            p.doTick();
            Vec3 line = foe.position().subtract(p.position());
            p.setYRot((float) Math.toDegrees(Math.atan2(-line.x, line.z)));
            if (guard && age[0] % 5 == 0) BladeGuard.input(p, UP);
        });
        h.succeedWhen(() -> {
            // A generous limit. The point is that hits come, and that clashes come first.
            boolean late = age[0] >= limit;
            h.assertTrue(tally.hits[0] >= 1 || late, "Still holding");
            MinecraftForge.EVENT_BUS.unregister(watch);
            if (!p.isRemoved()) {
                System.out.println("[duel] " + (guard ? "guarding" : "idle") + " player: first hit after " + age[0] + " ticks, met " + tally.met[0]);
                remove(h, p);
            }
            h.assertFalse(late, "Standing still is not a defence");
            h.assertTrue(tally.met[0] >= clashes, "Several clashes before the first hit: " + tally.met[0]);
        });
    }
}
