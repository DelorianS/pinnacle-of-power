package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.compat.DuelistPatch;
import com.pinnacle.pop.compat.SaberClash;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.entity.ReturningSaber;
import com.pinnacle.pop.item.JediCloak;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.world.InteractionHand;
import com.pinnacle.pop.power.*;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ForceTests {
    private static ServerPlayer caster(GameTestHelper h) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "ForceTest")) {
            @Override public boolean hasDisconnected() { return false; }
        };
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        level.addNewPlayer(player);
        player.setPos(h.absoluteVec(new Vec3(5.5, 3, 1.5)));
        player.setNoGravity(true);
        player.getAbilities().invulnerable = true;
        player.setYRot(0);
        player.setXRot(0);
        return player;
    }

    private static void remove(ServerPlayer player) {
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    @GameTest(template = "arena", batch = "chronicle")
    public static void campaignLessons(GameTestHelper h) {
        var p = caster(h);
        try {
            var story = new CompoundTag();
            PowerData.root(p).put("chronicle", story);
            PowerData.setSkillPoints(p, 50);
            for (Power power : Powers.all()) SkillTree.grant(p, power);
            for (String stage : new String[]{"CALL", "RUNAWAY", "HUNTER", "SMUGGLER", "WITCH", "INITIATE",
                    "PADAWAN", "KNIGHT", "LIGHT", "MASTER", "SITH"}) {
                story.putString("stage", stage);
                int count = 0;
                for (Power power : Powers.all()) {
                    if (SkillTree.isUnlocked(p, power)) count++;
                    else h.assertTrue(SkillTree.tryUnlock(p, power) == SkillTree.Result.STORY,
                            "No skill purchases through story gate " + stage + " / " + power.id);
                }
                int expected = switch (stage) {
                    case "INITIATE" -> 1;
                    case "PADAWAN" -> 2;
                    case "KNIGHT", "LIGHT" -> 3;
                    case "MASTER" -> 4;
                    case "SITH" -> 6;
                    default -> 0;
                };
                h.assertTrue(count == expected, stage + " granted " + count + " powers");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_AEGIS) == stage.equals("MASTER"), "Aegis for Masters");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_LIGHTNING) == stage.equals("SITH"), "Lightning for Sith");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_PUSH) == (expected > 0), "Initiate lesson");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_PULL) == (expected > 1), "Padawan lesson");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_SLING) == (expected > 2), "Knight lesson");
            }
            h.assertTrue(PowerData.skillPoints(p) == 50, "No points charged for locked powers");
            story.putString("stage", "WITCH");
            story.putBoolean("sorcery", true);
            for (Power power : Powers.all())
                h.assertTrue(SkillTree.isUnlocked(p, power) == !power.isForce(), "Initiated Witch " + power.id);
        } finally { remove(p); }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "chronicle")
    public static void forceAllIsReversible(GameTestHelper h) {
        var p = caster(h);
        try {
            var story = new CompoundTag();
            story.putString("stage", "PADAWAN");
            PowerData.root(p).put("chronicle", story);
            PowerData.setSkillPoints(p, 5);
            int push = Powers.indexOf(Powers.FORCE_PUSH);
            PowerManager.select(p, push);
            h.assertTrue(SkillTree.upgrade(p, push, 1), "Invest in a story technique");
            var source = p.createCommandSourceStack().withPermission(2);
            var commands = p.server.getCommands();
            commands.performPrefixedCommand(source, "forceall");
            for (Power power : Powers.all()) {
                h.assertTrue(SkillTree.isUnlocked(p, power) == power.isForce(), "Force only " + power.id);
                if (power.isForce()) h.assertTrue(SkillTree.rank(p, power) == 5, "Test at rank V");
            }
            h.assertFalse(SkillTree.learned(p, Powers.FORCE_LIGHTNING), "No quest credit");
            h.assertFalse(SkillTree.upgrade(p, push, 2), "No purchases during testing");
            PowerManager.select(p, Powers.indexOf(Powers.FORCE_CHOKE));
            commands.performPrefixedCommand(source, "forceall on");
            commands.performPrefixedCommand(source, "forceall off");
            h.assertTrue(PowerData.selected(p) == push, "Restore original selection");
            h.assertTrue(SkillTree.rank(p, Powers.FORCE_PUSH) == 2 && PowerData.skillPoints(p) == 4, "Preserve paid ranks");
            h.assertFalse(SkillTree.isUnlocked(p, Powers.FORCE_CHOKE), "Testing does not unlock Sith training");
            h.assertFalse(PowerData.hasUnlocked(p, Powers.FORCE_CHOKE), "No permanent grant");
        } finally { remove(p); }
        h.succeed();
    }

    @GameTest(template = "arena")
    public static void disciplinesAndCloaks(GameTestHelper h) {
        var player=caster(h);
        try {
            SkillTree.grant(player,Powers.FORCE_PUSH);
            SkillTree.grant(player,Powers.FORCE_SLING);
            SkillTree.requestUnlock(player,Powers.indexOf(Powers.FORCE_SLING));
            PowerManager.cycle(player,1);
            h.assertTrue(Powers.get(PowerData.selected(player)).isForce(),"Wrap within Force");
            var story = new CompoundTag();
            story.putBoolean("sorcery", true);
            PowerData.root(player).put("chronicle", story);
            SkillTree.requestUnlock(player,0);
            PowerManager.cycle(player,-1);
            h.assertFalse(Powers.get(PowerData.selected(player)).isForce(),"Wrap within Sorcery");
            var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
            var chest=net.minecraft.world.entity.EquipmentSlot.CHEST;
            var cloak=com.pinnacle.pop.registry.Arsenal.CLOAK.get();
            var armor=net.minecraft.world.item.Items.DIAMOND_CHESTPLATE.getDefaultInstance();
            player.setItemSlot(chest,armor);
            player.setItemInHand(hand,cloak.getDefaultInstance());
            cloak.use(h.getLevel(),player,hand);
            h.assertTrue(player.getItemBySlot(chest)==armor && JediCloak.worn(player).is(cloak),"Robe over armor");
            JediCloak.change(player,-2);
            h.assertTrue(JediCloak.appearance(player)==1024,"Hood up");
            JediCloak.change(player,-1);
            h.assertTrue(JediCloak.worn(player).isEmpty() && player.getInventory().countItem(cloak)==1, "Return one robe");

            cloak.use(h.getLevel(), player, hand);
            for (int slot = 0; slot < player.getInventory().items.size(); slot++)
                player.getInventory().setItem(slot, Blocks.STONE.asItem().getDefaultInstance());
            player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "cloak remove");
            h.assertTrue(JediCloak.worn(player).isEmpty() && player.getOffhandItem().is(cloak)
                    && player.getOffhandItem().hasTag() && player.getItemBySlot(chest) == armor,
                    "Remove customized cloak with a full inventory and preserve armor");
        } finally { remove(player); }
        h.succeed();
    }

    @GameTest(template = "arena")
    public static void forceBranch(GameTestHelper h) {
        var player = caster(h);
        try {
            h.assertTrue(Powers.get(12).id.equals("event_horizon"), "Keep saved power indices");
            PowerData.setSkillPoints(player, 48);
            if (SkillTree.enabled()) {
                h.assertTrue(SkillTree.tryUnlock(player, Powers.FORCE_PULL) == SkillTree.Result.PREREQUISITES, "Push required");
                h.assertTrue(SkillTree.tryUnlock(player, Powers.FORCE_SLING) == SkillTree.Result.PREREQUISITES, "Pull required");
                for (var skill : new Power[]{Powers.FORCE_PUSH, Powers.FORCE_PULL, Powers.FORCE_SLING, Powers.FORCE_CRUSH, Powers.FORCE_AEGIS, Powers.FORCE_CHOKE})
                    h.assertTrue(SkillTree.tryUnlock(player, skill) == SkillTree.Result.OK, "Unlock " + skill.id);
                h.assertTrue(PowerData.skillPoints(player) == 0, "Correct branch cost");
            }
            var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 7);
            for (int y = 3; y < 7; y++) h.setBlock(new BlockPos(5,y,5), Blocks.STONE);
            h.assertFalse(Powers.FORCE_PULL.cast(player, h.getLevel()), "Cannot pull through cover");
            h.assertFalse(Powers.FORCE_CRUSH.cast(player, h.getLevel()), "Cannot crush through cover");
            h.assertFalse(Powers.FORCE_CHOKE.cast(player, h.getLevel()), "Cannot choke through cover");
            var companion = h.spawnWithNoFreeWill(EntityType.WOLF, 5, 3, 3);
            companion.tame(player);
            h.assertFalse(Powers.FORCE_PULL.cast(player, h.getLevel()), "Owned pet is protected");
            Powers.FORCE_AEGIS.cast(player, h.getLevel());
            var friendly = new Arrow(h.getLevel(), companion);
            h.assertFalse(ForgeEventFactory.onProjectileImpact(friendly, new EntityHitResult(player)),
                    "Friendly shot does not consume a facet");
            for (int i = 0; i < 5; i++) {
                var arrow = new Arrow(h.getLevel(), enemy);
                arrow.setPos(player.getEyePosition().add(0,0,.6));
                arrow.setDeltaMovement(0,0,-2);
                boolean intercepted = ForgeEventFactory.onProjectileImpact(arrow, new EntityHitResult(player));
                h.assertTrue(intercepted == (i < 4), "Four facets, shot " + i);
            }
            var bolts = h.getLevel().getEntitiesOfClass(PlasmaBolt.class, player.getBoundingBox().inflate(2));
            h.assertTrue(bolts.size() == 4 && bolts.stream().allMatch(b -> b.getOwner() == player), "Return ownership");
            h.succeed();
        } finally { remove(player); }
    }

    private static ServerPlayer slinger(GameTestHelper h) {
        var p = caster(h);
        SkillTree.grant(p, Powers.FORCE_SLING);
        PowerData.setSelected(p, Powers.indexOf(Powers.FORCE_SLING));
        PowerData.setMana(p, 100);
        for (int x = 2; x < 9; x++) for (int z = 0; z < 11; z++)
            h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        return p;
    }

    @GameTest(template = "arena", batch = "sling")
    public static void quickSling(GameTestHelper h) {
        var p = slinger(h);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 8);
        PowerManager.cast(p);
        h.assertTrue(!Powers.FORCE_SLING.isHolding(p) && PowerData.mana(p) == 84, "Tap launches for one cost");
        h.runAfterDelay(12, () -> {
            h.assertTrue(enemy.getHealth() == 88, "One fragment hit " + enemy.getHealth());
            h.assertTrue(h.getBlockState(new BlockPos(7,2,2)).is(Blocks.STONE), "Source remains intact");
            remove(p);
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "sling")
    public static void slingVolley(GameTestHelper h) {
        var p = slinger(h);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 8);
        var item = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), p.getX()+2, p.getY()+.2, p.getZ(),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 3));
        item.setThrower(p.getUUID());
        h.getLevel().addFreshEntity(item);
        PowerManager.channel(p, true);
        h.runAfterDelay(13, () -> {
            h.assertTrue(Powers.FORCE_SLING.isHolding(p) && item.getY() > p.getY()+1, "Dropped stack lifted");
            h.assertTrue(PowerData.cooldownLeft(p, Powers.FORCE_SLING) == 0, "No recovery during lift");
            PowerManager.channel(p, false);
            PowerManager.channel(p, false);
            h.assertTrue(PowerData.cooldownLeft(p, Powers.FORCE_SLING) > 0, "Recovery begins at launch");
        });
        h.runAfterDelay(29, () -> {
            h.assertTrue(enemy.getHealth() == 78, "Three hits on one target " + enemy.getHealth());
            h.assertTrue(item.isAlive() && item.getItem().getCount() == 3 && item.distanceTo(enemy) < 4,
                    "Recoverable stack arrives intact " + item.position());
            remove(p);
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "sling")
    public static void cancelSling(GameTestHelper h) {
        var p = slinger(h);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 8);
        PowerManager.channel(p, true);
        h.runAfterDelay(9, () -> {
            PowerManager.cycle(p, 1);
            PowerManager.channel(p, false);
            h.assertFalse(Powers.FORCE_SLING.isHolding(p), "Changing powers cancels the lift");
        });
        h.runAfterDelay(22, () -> {
            h.assertTrue(enemy.getHealth() == 100, "Late key release cannot launch a cancelled volley");
            remove(p);
            h.succeed();
        });
    }

    @GameTest(template = "arena", batch = "sling")
    public static void slingCover(GameTestHelper h) {
        var p = slinger(h);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 8);
        var pet = h.spawnWithNoFreeWill(EntityType.WOLF, 5, 3, 3);
        pet.tame(p);
        for (int x = 2; x < 9; x++) for (int y = 3; y < 8; y++)
            h.setBlock(new BlockPos(x,y,5), Blocks.STONE);
        PowerManager.channel(p, true);
        h.runAfterDelay(10, () -> PowerManager.channel(p, false));
        h.runAfterDelay(26, () -> {
            h.assertTrue(enemy.getHealth() == 100 && pet.getHealth() == pet.getMaxHealth(), "Cover and pets protected");
            remove(p);
            h.succeed();
        });
    }

    @GameTest(batch="flight",template="arena")
    public static void saberFlight(GameTestHelper h) {
        var p=caster(h);
        var stack=Design.SOLSTICE.variant(SaberForm.MERIDIAN).get().getDefaultInstance();
        stack.setDamageValue(37);
        new SaberStyle(2,1,1,1).apply(stack);
        var original=stack.copy();
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var target=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,5);
        var behind=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,9);
        for(int z=0;z<11;z++) h.setBlock(new BlockPos(5,2,z),Blocks.STONE);
        for(int y=3;y<=6;y++) h.setBlock(new BlockPos(5,y,7),Blocks.STONE);
        SaberItem.toggle(p);
        ReturningSaber.press(p);
        h.assertFalse(ReturningSaber.away(stack),"Extinguished blade stays put");
        SaberItem.toggle(p);
        ReturningSaber.press(p);
        h.assertTrue(ReturningSaber.away(stack) && !SaberItem.lit(stack),"No hand blade during flight");
        h.runAfterDelay(12,()->{
            try {
                h.assertTrue(target.getHealth()<100 && behind.getHealth()==100,"Outbound hit, no damage beyond wall");
                h.assertTrue(p.getMainHandItem()==stack && net.minecraft.world.item.ItemStack.matches(stack,original),"Wall recall restores original saber");
                ReturningSaber.press(p);
                h.assertFalse(ReturningSaber.away(stack),"Throw cooldown enforced");
            } finally {remove(p);}
            h.succeed();
        });
    }

    @GameTest(batch="returnCut",template="arena")
    public static void returningCut(GameTestHelper h) {
        var p=caster(h);
        var stack=Design.CINDERWAKE.item.get().getDefaultInstance();
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var target=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,4);
        h.setBlock(new BlockPos(5,2,4),Blocks.STONE);
        ReturningSaber.press(p);
        h.runAfterDelay(7,()->h.assertTrue(target.getHealth()==85,"One outbound hit per target"));
        h.runAfterDelay(28,()->{
            try {
                h.assertTrue(target.getHealth()<70 && target.getHealth()>63,"Stronger return hit");
                h.assertTrue(SaberItem.lit(stack),"Returned to hand");
            } finally {remove(p);}
            h.succeed();
        });
    }

    @GameTest(batch="flight",template="arena")
    public static void saberRecall(GameTestHelper h) {
        var p=caster(h);
        var stack=Design.VESPER.item.get().getDefaultInstance();
        p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        ReturningSaber.press(p);
        var flight=ReturningSaber.validate(h.getLevel(),stack);
        h.assertTrue(flight!=null && flight.model().is(stack.getItem()),"Staff model sent");
        var duplicate=stack.copy();
        ReturningSaber.validate(h.getLevel(),duplicate);
        h.assertFalse(ReturningSaber.away(duplicate),"Orphan markers cleared");
        ReturningSaber.press(p);
        h.assertTrue(flight.returning(),"Second press recalls immediately");
        h.runAfterDelay(4,()->{
            try {
                h.assertTrue(flight.isRemoved() && SaberItem.lit(stack),"Caught recalled staff");
            } finally {remove(p);}
            h.succeed();
        });
    }

    @GameTest(batch = "grip", template = "arena")
    public static void steerGrip(GameTestHelper h) {
        var p=caster(h);
        var grip=Powers.FORCE_CHOKE;
        SkillTree.grant(p,grip);
        PowerData.setSelected(p,Powers.indexOf(grip));
        PowerData.setMana(p,100);
        var enemy=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,7);
        h.setBlock(new BlockPos(5,2,7),Blocks.STONE);
        PowerManager.channel(p,true);
        h.assertTrue(grip.isHolding(p),"Acquire grip");
        grip.adjust(p,true);
        p.setYRot(15);
        h.runAfterDelay(1,()->{
            try {
                grip.tick(p);
                h.assertTrue(enemy.getDeltaMovement().x<0 && enemy.getDeltaMovement().z<0,"Aim and reel");
                grip.fling(p);
                h.assertTrue(!grip.isHolding(p) && enemy.getDeltaMovement().z>1,"Throw along view");
                enemy.setDeltaMovement(Vec3.ZERO);
                grip.fling(p);
                h.assertTrue(enemy.getDeltaMovement().length()==0,"No repeated throws");
            } finally { remove(p); }
            h.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void forceChoke(GameTestHelper h) {
        var player = caster(h);
        SkillTree.grant(player, Powers.FORCE_CHOKE);
        PowerData.setSelected(player, Powers.indexOf(Powers.FORCE_CHOKE));
        PowerData.setMana(player, 100);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 7);
        h.setBlock(new BlockPos(5,2,7), Blocks.STONE);
        PowerManager.channel(player, true);
        h.assertTrue(Powers.FORCE_CHOKE.isHolding(player), "Grip should lock");
        // This test player has no connection ticking it. Drive its normal END-tick hook.
        for (int tick = 1; tick <= 22; tick++)
            h.runAfterDelay(tick, () -> Powers.FORCE_CHOKE.tick(player));
        h.runAfterDelay(23, () -> {
            h.assertTrue(enemy.getY() > player.getY() + 1 && enemy.getHealth() <= 91, "Lift and damage pulses " + enemy.position() + " hp " + enemy.getHealth() + " active " + Powers.FORCE_CHOKE.isHolding(player));
            PowerManager.channel(player, false);
            h.assertFalse(Powers.FORCE_CHOKE.isHolding(player), "Key release breaks grip");
        });
        h.runAfterDelay(37, () -> {
            h.assertTrue(enemy.getY() < player.getY() + .4 && enemy.getHealth() == 91, "No damage after release");
            var red = PlasmaBolt.fire(player, player.getLookAngle(), 0);
            var green = PlasmaBolt.fire(player, player.getLookAngle(), 1);
            h.assertTrue(red.color() == PlasmaBolt.RED && green.color() == PlasmaBolt.GREEN, "Laser colors");
            red.discard();
            green.discard();
            remove(player);
            h.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void forceChokePullsClose(GameTestHelper h) {
        var player = caster(h);
        SkillTree.grant(player, Powers.FORCE_CHOKE);
        PowerData.setSelected(player, Powers.indexOf(Powers.FORCE_CHOKE));
        PowerData.setMana(player, 100);
        var enemy = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 3, 9);
        for (int z = 2; z <= 9; z++) h.setBlock(new BlockPos(5, 2, z), Blocks.STONE);
        double startDist = enemy.distanceTo(player);
        PowerManager.channel(player, true);
        h.assertTrue(Powers.FORCE_CHOKE.isHolding(player), "Choke locks distant armed mob");
        for (int tick = 1; tick <= 20; tick++) {
            h.runAfterDelay(tick, () -> Powers.FORCE_CHOKE.tick(player));
        }
        h.runAfterDelay(21, () -> {
            try {
                double endDist = enemy.distanceTo(player);
                h.assertTrue(startDist > 6.5 && endDist < 4.5,
                        "Choke pulls victim close to player (start=" + startDist + ", end=" + endDist + ")");
                h.assertTrue(enemy.getY() > player.getY() + 1.0,
                        "Choke suspends victim off the ground (y=" + enemy.getY() + ")");
                PowerManager.channel(player, false);
            } finally {
                enemy.discard();
                remove(player);
            }
            h.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void forceRanks(GameTestHelper h) {
        var p = caster(h);
        try {
            int push = Powers.indexOf(Powers.FORCE_PUSH);
            PowerData.setSkillPoints(p, 1);
            if (SkillTree.enabled()) h.assertFalse(SkillTree.upgrade(p, push, 1), "Unlock required");
            SkillTree.grant(p, Powers.FORCE_PUSH);
            PowerData.setSkillPoints(p, 0);
            h.assertFalse(SkillTree.upgrade(p, push, 1), "No points");
            PowerData.setSkillPoints(p, 70);
            h.assertFalse(SkillTree.upgrade(p, 0, 1), "Non-Force skill");
            for (Power power : Powers.all()) {
                if (!SkillTree.canRank(power)) continue;
                SkillTree.grant(p, power);
                int index = Powers.indexOf(power);
                for (int rank = 1; rank < 5; rank++) {
                    h.assertTrue(SkillTree.upgrade(p, index, rank), "Purchase " + power.id + " at " + rank);
                    h.assertFalse(SkillTree.upgrade(p, index, rank), "Duplicate purchase");
                }
                h.assertTrue(SkillTree.rank(p, power) == 5 && !SkillTree.upgrade(p, index, 5), "Rank cap");
            }
            h.assertTrue(PowerData.skillPoints(p) == 0, "Seven powers cost 70 SP in total");
            var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 7);
            Powers.FORCE_AEGIS.cast(p, h.getLevel());
            for (int shot = 1; shot <= 9; shot++) {
                var arrow = new Arrow(h.getLevel(), enemy);
                arrow.setPos(p.getEyePosition().add(0,0,.6));
                arrow.setDeltaMovement(0,0,-2);
                boolean blocked = ForgeEventFactory.onProjectileImpact(arrow, new EntityHitResult(p));
                h.assertTrue(blocked == (shot <= 8), "Max rank Aegis on shot " + shot);
            }
            h.succeed();
        } finally { remove(p); }
    }

    @GameTest(template = "arena")
    public static void forceBreach(GameTestHelper h) {
        var p = caster(h);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 4);
        for (int z = 0; z < 11; z++) h.setBlock(new BlockPos(5,2,z), Blocks.STONE);
        for (int x = 3; x <= 7; x++) for (int y = 3; y <= 8; y++) {
            h.setBlock(new BlockPos(x,y,6), Blocks.BRICKS);
            h.setBlock(new BlockPos(x,y,9), Blocks.OBSIDIAN);
        }
        Powers.FORCE_PUSH.cast(p, h.getLevel());
        h.runAfterDelay(15, () -> {
            double z = enemy.getZ() - p.getZ();
            remove(p);
            h.assertTrue(z > 5.5 && z < 7.5, "Victim passes through bricks and stops at obsidian, delta " + z);
            h.assertBlockPresent(Blocks.BRICKS, new BlockPos(3,4,6));
            h.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(5,4,9));
            h.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void rankedBreach(GameTestHelper h) {
        var p = caster(h);
        SkillTree.grant(p, Powers.FORCE_PUSH);
        PowerData.setSkillPoints(p, 10);
        for (int rank = 1; rank <= 4; rank++) SkillTree.upgrade(p, Powers.indexOf(Powers.FORCE_PUSH), rank);
        var enemy = h.spawnWithNoFreeWill(EntityType.HUSK, 5, 3, 3);
        for (int z = 0; z < 11; z++) h.setBlock(new BlockPos(5,2,z), Blocks.STONE);
        for (int z = 4; z < 9; z++) for (int y = 3; y <= 8; y++)
            h.setBlock(new BlockPos(5,y,z), Blocks.STONE);
        Powers.FORCE_PUSH.cast(p, h.getLevel());
        h.runAfterDelay(12, () -> {
            double z = enemy.getZ() - p.getZ();
            remove(p);
            h.assertTrue(z > 7.5, "Lethal push carries the victim through five layers, delta " + z);
            h.assertTrue(enemy.getHealth() < 1, "Rank 5 deals 20 base damage");
            h.succeed();
        });
    }

    public static class Claim {
        private final ServerPlayer player;
        private final BlockPos pos;
        boolean vetoed;

        Claim(ServerPlayer player, BlockPos pos) { this.player = player; this.pos = pos; }

        @net.minecraftforge.eventbus.api.SubscribeEvent
        public void protect(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
            if (event.getPlayer() == player && event.getPos().equals(pos)) {
                event.setCanceled(true);
                vetoed = true;
            }
        }
    }

    @GameTest(template = "arena")
    public static void protectedBreach(GameTestHelper h) {
        var p = caster(h);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 4);
        for (int z = 0; z < 11; z++) h.setBlock(new BlockPos(5,2,z), Blocks.STONE);
        for (int y = 3; y <= 8; y++) h.setBlock(new BlockPos(5,y,6), Blocks.BRICKS);
        var claim = new Claim(p, h.absolutePos(new BlockPos(5,4,6)));
        var bus = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        bus.register(claim);
        Powers.FORCE_PUSH.cast(p, h.getLevel());
        h.runAfterDelay(12, () -> {
            bus.unregister(claim);
            double z = enemy.getZ() - p.getZ();
            remove(p);
            h.assertTrue(claim.vetoed && z < 4.5, "Break event stops the launch at protected brick");
            for (int y = 3; y <= 8; y++) h.assertBlockPresent(Blocks.BRICKS, new BlockPos(5,y,6));
            h.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void forceMotion(GameTestHelper h) {
        var player = caster(h);
        var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 9);
        for (int z = 0; z < 11; z++) h.setBlock(new BlockPos(5,2,z), Blocks.STONE);
        h.assertTrue(Powers.FORCE_PULL.cast(player, h.getLevel()), "Grab target");
        h.runAfterDelay(16, () -> {
            h.assertTrue(enemy.distanceTo(player) < 3, "Reeled into range");
            h.assertTrue(Powers.FORCE_CRUSH.cast(player, h.getLevel()), "Lift target");
        });
        h.runAfterDelay(30, () -> h.assertTrue(enemy.getY() > player.getY() + 2, "Raised above ground"));
        h.runAfterDelay(49, () -> {
            h.assertTrue(enemy.getHealth() < 75 && enemy.getY() < player.getY() + 1, "Slammed back down");
            Powers.FORCE_PUSH.cast(player, h.getLevel());
        });
        h.runAfterDelay(58, () -> {
            remove(player);
            h.assertTrue(enemy.distanceTo(player) > 4, "Launched away");
            h.succeed();
        });
    }

    private record Duel(com.pinnacle.pop.entity.SaberDuelist first, com.pinnacle.pop.entity.SaberDuelist second) {}

    private static Duel closeDuel(GameTestHelper h) {
        var a = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 3);
        var b = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 5);
        for (int z = 0; z < 11; z++) h.setBlock(new BlockPos(5,2,z), Blocks.STONE);
        a.setYRot(0); a.setYHeadRot(0); a.setYBodyRot(0);
        b.setYRot(180); b.setYHeadRot(180); b.setYBodyRot(180);
        h.runAfterDelay(4, () -> {
            DuelistPatch.strike(a, 0);
            DuelistPatch.strike(b, 0);
        });
        return new Duel(a, b);
    }

    @GameTest(template = "arena")
    public static void solsticeAgainstVesper(GameTestHelper h) {
        var duel = closeDuel(h);
        var a = duel.first();
        var b = duel.second();
        a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(
                com.pinnacle.pop.registry.Sabers.Design.SOLSTICE.item.get()));
        b.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(
                com.pinnacle.pop.registry.Sabers.Design.VESPER.item.get()));
        h.runAfterDelay(7, () -> h.assertTrue(SaberClash.locked(a) && SaberClash.locked(b), "Native openers lock at windup"));
        h.runAfterDelay(23, () -> h.assertTrue(SaberClash.locked(a) && SaberClash.locked(b), "Both held at beat"));
        h.runAfterDelay(44, () -> {
            h.assertFalse(SaberClash.locked(a) || SaberClash.locked(b), "Native lock released");
            h.assertTrue(a.getHealth() == a.getMaxHealth() && b.getHealth() == b.getMaxHealth(), "No stray hit");
            h.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void bladeLock(GameTestHelper h) {
        var duel = closeDuel(h);
        var a = duel.first();
        var b = duel.second();
        h.runAfterDelay(22, () -> {
            h.assertTrue(SaberClash.locked(a) && SaberClash.locked(b), "Close strikes lock");
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(a, DuelistPatch.class);
            h.assertTrue(patch.getAnimator().getPlayerFor(null).getAnimation().get()
                    instanceof yesman.epicfight.api.animation.types.GuardAnimation, "Sustained guard pose");
        });
        h.runAfterDelay(46, () -> {
            h.assertFalse(SaberClash.locked(a) || SaberClash.locked(b), "Lock releases both fighters");
            h.assertTrue(a.getHealth() == a.getMaxHealth() && b.getHealth() == b.getMaxHealth(), "Lock cancels damage");
            h.assertTrue(a.distanceTo(b) > 3.2, "Draw knocks both fighters back");
            h.succeed();
        });
    }

    @GameTest(batch = "disarm", template = "arena")
    public static void interruptedLock(GameTestHelper h) {
        var duel = closeDuel(h);
        var a = duel.first();
        var b = duel.second();
        h.runAfterDelay(13, () -> {
            h.assertTrue(SaberClash.locked(a), "Enter lock before disarm");
            b.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        });
        h.runAfterDelay(16, () -> {
            h.assertFalse(SaberClash.locked(a) || SaberClash.locked(b), "Disarming releases both fighters");
            h.succeed();
        });
    }

    // Keep the combatants out of range of players and attacks in concurrent arenas.
    @GameTest(template = "arena", batch = "blade_clash")
    public static void bladeClash(GameTestHelper h) {
        var a = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 3);
        var b = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 6);
        for (int z = 0; z < 11; z++) h.setBlock(new BlockPos(5,2,z), Blocks.STONE);
        a.setYRot(0); a.setYHeadRot(0); a.setYBodyRot(0);
        b.setYRot(180); b.setYHeadRot(180); b.setYBodyRot(180);
        h.runAfterDelay(4, () -> {
            DuelistPatch.strike(a, 0);
            DuelistPatch.strike(b, 0);
        });
        h.runAfterDelay(11, () -> {
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(a, DuelistPatch.class);
            var clip = patch.getAnimator().getPlayerFor(null).getAnimation().get();
            h.assertTrue(clip instanceof yesman.epicfight.api.animation.types.GuardAnimation, "Clash plays recoil animation");
        });
        h.runAfterDelay(28, () -> {
            h.assertTrue(a.getHealth() == a.getMaxHealth() && b.getHealth() == b.getMaxHealth(), "Clash cancels damage");
            h.assertTrue(a.distanceTo(b) > 3.2, "Blades recoil apart " + a.distanceTo(b));
            h.succeed();
        });
    }
}
