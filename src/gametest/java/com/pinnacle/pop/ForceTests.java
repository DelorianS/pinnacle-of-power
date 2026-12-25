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
import net.minecraft.world.entity.ai.attributes.Attributes;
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
    private static ServerPlayer caster(GameTestHelper h) { return caster(h, "ForceTest"); }

    private static ServerPlayer caster(GameTestHelper h, String name) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name)) {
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
    public static void jediLandings(GameTestHelper h) {
        var p = caster(h);
        try {
            var story = new CompoundTag();
            PowerData.root(p).put("chronicle",story);
            for (String stage : new String[]{"INITIATE","PADAWAN","KNIGHT","LIGHT","MASTER","SITH","CALL","WITCH","LEGACY"}) {
                story.putString("stage",stage);
                boolean trained = java.util.Set.of("INITIATE","PADAWAN","KNIGHT","LIGHT","MASTER").contains(stage);
                for (float distance : new float[]{12,99.99f,100,101}) {
                    var event = new net.minecraftforge.event.entity.living.LivingFallEvent(p,distance,1);
                    boolean safe = net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event);
                    h.assertTrue(safe == (trained && distance < 100), stage+" at "+distance);
                    h.assertTrue(event.getDistance() == (safe ? 0 : distance),"Landing distance");
                }
            }
            for (var type : java.util.List.of(ModEntities.JEDI_KNIGHT.get(), ModEntities.JEDI_MASTER.get(),
                    ModEntities.SITH_LORD.get(), ModEntities.SCOUT.get())) {
                var npc = type.create(h.getLevel());
                var fall = new net.minecraftforge.event.entity.living.LivingFallEvent(npc,99,1);
                boolean safe = net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(fall);
                h.assertTrue(safe == (npc.knight() || npc.master()),"Jedi NPC landing "+type);
            }
        } finally { remove(p); }
        h.succeed();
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
                    case "MASTER", "SITH" -> 7;
                    case "HUNTER" -> 4;
                    default -> 0;
                };
                h.assertTrue(count == expected, stage + " granted " + count + " powers");
                // A hunter's four are assassin arts, not Force lessons.
                int lessons = stage.equals("HUNTER") ? 0 : expected;
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_HURL) == (stage.equals("MASTER") || stage.equals("SITH")), "Hurl for Masters and Sith");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_AEGIS) == stage.equals("MASTER"), "Aegis for Masters");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.EMERALD_LIGHTNING) == stage.equals("MASTER"), "Emerald for Masters");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_RESTRAIN) == stage.equals("MASTER"), "Restrain for Masters");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_LIGHTNING) == stage.equals("SITH"), "Lightning for Sith");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_PUSH) == (lessons > 0), "Initiate lesson");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_PULL) == (lessons > 1), "Padawan lesson");
                h.assertTrue(SkillTree.isUnlocked(p, Powers.FORCE_SLING) == (lessons > 2), "Knight lesson");
            }
            h.assertTrue(PowerData.skillPoints(p) == 50, "No points charged for locked powers");
            story.putString("stage", "WITCH");
            story.putBoolean("sorcery", true);
            for (Power power : Powers.all())
                h.assertTrue(SkillTree.isUnlocked(p, power) == (!power.isForce() && !power.isAssassin()), "Initiated Witch " + power.id);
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
            SkillTree.grant(player, Powers.FORCE_HURL);
            h.assertFalse(SkillTree.isUnlocked(player, Powers.FORCE_HURL), "Free study cannot bypass Hurl training");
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

    private static ServerPlayer master(GameTestHelper h, Power skill) {
        var p = caster(h,"LightTest");
        var story = new CompoundTag();
        story.putString("stage","MASTER");
        PowerData.root(p).put("chronicle",story);
        PowerManager.select(p,Powers.indexOf(skill));
        PowerData.setMana(p,100);
        for (int x=3; x<=7; x++) for (int z=2; z<=9; z++) h.setBlock(new BlockPos(x,2,z),Blocks.STONE);
        return p;
    }

    @GameTest(template="arena", batch="storm")
    public static void lightningPaths(GameTestHelper h) {
        var p = master(h, Powers.EMERALD_LIGHTNING);
        try {
            var red = LightningPath.CRIMSON;
            var violet = LightningPath.VIOLET;
            var power = Powers.FORCE_LIGHTNING;
            PowerData.setSkillPoints(p, 10);
            h.assertFalse(red.choose(p,1), "Jedi cannot train Sith lightning");
            PowerData.root(p).getCompound("chronicle").putString("stage","SITH");
            h.assertTrue(red.choose(p,1) && !violet.choose(p,1), "Rank II purchase is atomic");
            h.assertTrue(PowerData.skillPoints(p)==9 && LightningPath.current(p)==red, "Paid once");
            h.assertTrue(violet.choose(p,2) && PowerData.skillPoints(p)==9, "Free switch");
            for (int i=2; i<5; i++) {
                h.assertTrue(SkillTree.upgrade(p, Powers.indexOf(power), i), "Train next lightning rank");
                h.assertTrue(red.rgb(true,i)!=red.rgb(true,i+1) && red.rgb(false,i)!=red.rgb(false,i+1)
                        && violet.rgb(false,i)!=violet.rgb(false,i+1), "Distinct colors");
            }
            h.assertTrue(PowerData.skillPoints(p)==0 && LightningPath.current(p)==violet, "Branch persists through upgrades");
            var ranks = PowerData.root(p).getCompound("force_ranks");
            ranks.remove("lightning_path");
            h.assertTrue(red.choose(p,5) && SkillTree.rank(p,power)==5, "Legacy max rank keeps investment");
            PowerData.setCooldown(p,power,15);
            h.assertFalse(violet.choose(p,5), "Can't change discharge during cooldown");
        } finally { remove(p); }
        h.succeed();
    }

    @GameTest(template="arena", batch="scarlet")
    public static void crimsonDischarge(GameTestHelper h) { discharge(h,LightningPath.CRIMSON); }

    @GameTest(template="arena", batch="violet")
    public static void violetDischarge(GameTestHelper h) { discharge(h,LightningPath.VIOLET); }

    private static void discharge(GameTestHelper h, LightningPath path) {
        var p = master(h, Powers.EMERALD_LIGHTNING);
        PowerData.root(p).getCompound("chronicle").putString("stage","SITH");
        var power = Powers.FORCE_LIGHTNING;
        PowerManager.select(p,Powers.indexOf(power));
        PowerData.setSkillPoints(p,10);
        h.assertTrue(path.choose(p,1), "Choose path");
        for (int i=2; i<5; i++) SkillTree.upgrade(p,Powers.indexOf(power),i);
        var main = h.spawnWithNoFreeWill(EntityType.HUSK,5,3,4);
        main.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        main.setHealth(200);
        var extra = h.spawnWithNoFreeWill(EntityType.HUSK,9,3,4);
        var next = h.spawnWithNoFreeWill(EntityType.HUSK,9,3,1);
        var bystander = h.spawnWithNoFreeWill(EntityType.VILLAGER,8,3,2);
        for (var mob : java.util.List.of(main,extra,next,bystander)) mob.setNoGravity(true);
        PowerManager.channel(p,true);
        h.assertFalse(LightningPath.VIOLET.choose(p,5), "Channel locks path");
        h.runAfterDelay(24, () -> {
            try {
                h.assertTrue(extra.getHealth()==extra.getMaxHealth() && main.getHealth()<200, "Isolated target before release");
                PowerManager.channel(p,false);
                boolean chain = path==LightningPath.VIOLET;
                h.assertTrue(main.isOnFire()!=chain, "Only Crimson ignites");
                h.assertTrue(main.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)==chain, "Only Violet weakens");
                for (var foe : java.util.List.of(extra,next))
                    h.assertTrue((foe.getHealth()<foe.getMaxHealth())==chain, "Violet jumps to two new targets");
                h.assertTrue(bystander.getHealth()==bystander.getMaxHealth(), "Jumps spare civilians");
                h.succeed();
            } finally { power.clearPlayer(p); remove(p); }
        });
    }

    @GameTest(template="arena", batch="light_side")
    public static void lightStudy(GameTestHelper h) {
        var p = caster(h);
        try {
            if (SkillTree.enabled()) {
                PowerData.setSkillPoints(p,42);
                h.assertTrue(SkillTree.tryUnlock(p,Powers.EMERALD_LIGHTNING)==SkillTree.Result.PREREQUISITES,
                        "Emerald requires restraint in free study");
                for (var power : new Power[]{Powers.FORCE_PUSH,Powers.FORCE_PULL,Powers.FORCE_SLING,
                        Powers.FORCE_RESTRAIN,Powers.EMERALD_LIGHTNING})
                    h.assertTrue(SkillTree.tryUnlock(p,power)==SkillTree.Result.OK,"Unlock "+power.id);
                h.assertTrue(PowerData.skillPoints(p)==0 && !SkillTree.isUnlocked(p,Powers.FORCE_CRUSH),
                        "Independent path from Sling");
            }
            h.succeed();
        } finally { remove(p); }
    }

    @GameTest(template="arena", batch="light_side")
    public static void restraintBreaks(GameTestHelper h) {
        var p = master(h,Powers.FORCE_RESTRAIN);
        try {
            var civilian = h.spawnWithNoFreeWill(EntityType.VILLAGER,5,3,4);
            PowerManager.cast(p);
            h.assertTrue(PowerData.mana(p)==100 && PowerData.cooldownLeft(p,Powers.FORCE_RESTRAIN)==0,
                    "No charge for aiming at a civilian");
            var foe = h.spawnWithNoFreeWill(EntityType.HUSK,5,3,7);
            foe.setBaby(false); // The horizontal eye ray passes over a randomly spawned baby husk.
            double speed = foe.getAttributeValue(Attributes.MOVEMENT_SPEED);
            PowerManager.cast(p);
            h.assertTrue(foe.getAttributeValue(Attributes.MOVEMENT_SPEED)==0 && foe.getHealth()==foe.getMaxHealth()
                    && PowerData.mana(p)==76,"A single non-damaging bind");
            h.assertFalse(civilian.hurt(h.getLevel().damageSources().mobAttack(foe),4),"Melee sealed");
            h.assertTrue(foe.hurt(h.getLevel().damageSources().playerAttack(p),3),"Damage lands");
            h.assertTrue(foe.getAttributeValue(Attributes.MOVEMENT_SPEED)==speed,"Release on damage");
            h.assertTrue(civilian.hurt(h.getLevel().damageSources().mobAttack(foe),4),"Attacks restored");
            h.succeed();
        } finally { remove(p); }
    }

    @GameTest(template="arena", batch="light_side")
    public static void restraintPvp(GameTestHelper h) {
        var p = master(h,Powers.FORCE_RESTRAIN);
        var rival = caster(h,"RestrainRival");
        rival.setPos(p.position().add(0,0,4));
        rival.getAbilities().invulnerable = false;
        boolean allowed = p.server.isPvpAllowed();
        try {
            p.server.setPvpAllowed(false);
            PowerManager.cast(p);
            h.assertTrue(PowerData.mana(p)==100 && rival.getAttributeValue(Attributes.MOVEMENT_SPEED)>0,
                    "No player binding with PvP disabled");
            p.server.setPvpAllowed(true);
            PowerManager.cast(p);
            h.assertTrue(PowerData.mana(p)==76 && rival.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,
                    "Player binding in PvP");
            h.succeed();
        } finally {
            p.server.setPvpAllowed(allowed);
            remove(rival);
            remove(p);
        }
    }

    @GameTest(template="arena", batch="light_side")
    public static void restraintCover(GameTestHelper h) {
        var p = master(h,Powers.FORCE_RESTRAIN);
        var foe = h.spawnWithNoFreeWill(ModEntities.TIDE.get(),5,3,7);
        PowerManager.cast(p);
        h.assertTrue(foe.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,"Duelist pinned");
        for (int y=3;y<=6;y++) h.setBlock(new BlockPos(5,y,5),Blocks.STONE);
        h.runAfterDelay(3,()->{
            try {
                h.assertTrue(foe.getAttributeValue(Attributes.MOVEMENT_SPEED)>0,"Cover breaks restraint");
                h.assertFalse(Powers.FORCE_RESTRAIN.cast(p,h.getLevel()),"Cannot rebind through cover");
                h.succeed();
            } finally { remove(p); }
        });
    }

    @GameTest(template="arena", batch="light_side", timeoutTicks=130)
    public static void restraintRank(GameTestHelper h) {
        var p = master(h,Powers.FORCE_RESTRAIN);
        PowerManager.testForce(p,true);
        var foe = h.spawnWithNoFreeWill(EntityType.HUSK,5,3,7);
        PowerManager.cast(p);
        h.runAfterDelay(94,()->h.assertTrue(foe.getAttributeValue(Attributes.MOVEMENT_SPEED)==0,"Rank V holds for five seconds"));
        h.runAfterDelay(103,()->{
            try {
                h.assertTrue(foe.getAttributeValue(Attributes.MOVEMENT_SPEED)>0 && foe.getHealth()==foe.getMaxHealth(),
                        "Restores movement without damage");
                h.succeed();
            } finally { remove(p); }
        });
    }

    @GameTest(template="arena", batch="light_side")
    public static void emeraldPulse(GameTestHelper h) {
        var p = master(h,Powers.EMERALD_LIGHTNING);
        var ally = caster(h,"EmeraldAlly");
        ally.setPos(p.position().add(2,0,2));
        var board = p.getScoreboard();
        var team = board.addPlayerTeam("emeraldTest");
        board.addPlayerToTeam(p.getScoreboardName(),team);
        board.addPlayerToTeam(ally.getScoreboardName(),team);
        p.setHealth(9);
        ally.setHealth(9);
        var civilian = h.spawnWithNoFreeWill(EntityType.VILLAGER,5,3,4);
        var foe = h.spawnWithNoFreeWill(ModEntities.ASH.get(),5,3,7);
        double speed = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        PowerManager.channel(p,true);
        PowerManager.channel(p,true);
        h.assertTrue(PowerData.mana(p)==90 && p.getAttributeValue(Attributes.MOVEMENT_SPEED)<speed,"One start, slow stride");
        h.runAfterDelay(24,()->{
            try {
                h.assertTrue(foe.getHealth()<foe.getMaxHealth() && civilian.getHealth()==civilian.getMaxHealth(),
                        "Green arcs select only threats");
                h.assertTrue(p.getHealth()==9 && ally.getHealth()==9,"Heal only at release");
                PowerManager.channel(p,false);
                PowerManager.channel(p,false);
                h.assertTrue(p.getHealth()==11 && ally.getHealth()==11,"One healing pulse for caster and teammate");
                h.assertTrue(PowerData.cooldownLeft(p,Powers.EMERALD_LIGHTNING)>0 && PowerData.mana(p)<75
                        && p.getAttributeValue(Attributes.MOVEMENT_SPEED)==speed,"Drain, cooldown and stride restored");
                h.succeed();
            } finally {
                board.removePlayerTeam(team);
                remove(ally);
                remove(p);
            }
        });
    }

    @GameTest(template="arena", batch="light_side")
    public static void emeraldCancellation(GameTestHelper h) {
        var p = master(h,Powers.EMERALD_LIGHTNING);
        p.setHealth(8);
        for (int y=3;y<=6;y++) h.setBlock(new BlockPos(5,y,5),Blocks.STONE);
        var foe = h.spawnWithNoFreeWill(EntityType.HUSK,5,3,6);
        PowerManager.channel(p,true);
        h.runAfterDelay(23,()->{
            PowerManager.channel(p,false);
            h.assertTrue(foe.getHealth()==foe.getMaxHealth() && p.getHealth()==8,"No splash or healing through cover");
            for (int y=3;y<=6;y++) h.setBlock(new BlockPos(5,y,5),Blocks.AIR);
            PowerData.clearCooldown(p,Powers.EMERALD_LIGHTNING);
            PowerManager.channel(p,true);
        });
        h.runAfterDelay(48,()->{
            try {
                PowerManager.select(p,Powers.indexOf(Powers.FORCE_AEGIS));
                PowerManager.channel(p,false);
                h.assertTrue(foe.getHealth()<foe.getMaxHealth() && !Powers.EMERALD_LIGHTNING.isChanneling(p)
                        && p.getHealth()==8,"Changing powers cancels a charged pulse");
                h.succeed();
            } finally { remove(p); }
        });
    }

    private static ServerPlayer trained(GameTestHelper h, Power power) {
        var p = master(h, Powers.FORCE_PUSH);
        PowerData.root(p).putInt("galactic_xp", threshold(40));
        PowerManager.select(p, Powers.indexOf(power));
        return p;
    }

    @GameTest(template="arena", batch="late_force")
    public static void lateForceAccess(GameTestHelper h) {
        var p = caster(h);
        try {
            h.assertTrue(Powers.indexOf(Powers.ONLY_THE_FORCE)==27, "Saved indices retained");
            var root = PowerData.root(p);
            var story = new CompoundTag();
            root.put("chronicle", story);
            for (var power : new Power[]{Powers.FORCE_CEASE, Powers.FORCE_DRAIN}) {
                SkillTree.grant(p, power);
                int xp = threshold(power == Powers.FORCE_CEASE ? 35 : 40);
                for (String stage : new String[]{"MASTER", "SITH", "LIGHT", "WITCH"}) {
                    story.putString("stage", stage);
                    root.putInt("galactic_xp", xp-1);
                    h.assertFalse(SkillTree.isUnlocked(p, power), "Premature unlock of " + power.id);
                    root.putInt("galactic_xp", xp);
                    boolean eligible = !stage.equals("WITCH");
                    h.assertTrue(SkillTree.isUnlocked(p, power)==eligible, stage + " access to " + power.id);
                    h.assertTrue(((SkillTree.unlockedMask(p)>>Powers.indexOf(power)&1L)!=0)==eligible, "Synced gate");
                }
            }
            h.succeed();
        } finally { remove(p); }
    }

    @GameTest(template="arena", batch="late_force")
    public static void drainCover(GameTestHelper h) {
        var p = trained(h, Powers.FORCE_DRAIN);
        p.setHealth(6);
        PowerManager.cast(p);
        h.assertTrue(PowerData.mana(p)==100, "Missing target costs nothing");
        var mob = h.spawnWithNoFreeWill(EntityType.HUSK, 5,3,7);
        mob.setBaby(false);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        PowerManager.cast(p);
        h.assertTrue(PowerData.mana(p)==68 && PowerData.cooldownLeft(p,Powers.FORCE_DRAIN)>0, "Single upfront cost");
        h.runAfterDelay(9, () -> {
            float hp = mob.getHealth();
            h.assertTrue(hp < 20 && p.getHealth()>6 && p.getHealth()<=7.5f, "One capped pulse");
            for (int y=3;y<=6;y++) h.setBlock(new BlockPos(5,y,5),Blocks.STONE);
            h.runAfterDelay(25, () -> {
                try {
                    h.assertTrue(mob.getHealth()==hp, "Cover stops later pulses");
                    h.succeed();
                } finally { remove(p); }
            });
        });
    }

    @GameTest(template="arena", batch="drain_absorb")
    public static void drainAbsorption(GameTestHelper h) {
        var p = trained(h, Powers.FORCE_DRAIN);
        p.setHealth(6);
        PowerData.root(p).getCompound("chronicle").putString("stage","SITH");
        var mob = h.spawnWithNoFreeWill(EntityType.HUSK, 5,3,7);
        mob.setBaby(false);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setAbsorptionAmount(20);
        PowerManager.cast(p);
        h.assertTrue(PowerData.mana(p)==68, "Sith Drain cast: " + PowerData.mana(p)
                + " selected " + PowerData.selected(p) + " path " + ForcePath.current(p)
                + " unlocked " + SkillTree.isUnlocked(p,Powers.FORCE_DRAIN)
                + " line of sight " + p.hasLineOfSight(mob) + " alive " + mob.isAlive()
                + " target " + mob.position() + " aim " + p.pick(10,1,false).getLocation());
        h.runAfterDelay(34, () -> {
            try {
                h.assertTrue(mob.getAbsorptionAmount() < 15 && mob.getHealth()==20, "Absorbed pulses, shield " + mob.getAbsorptionAmount() + ", HP " + mob.getHealth());
                h.assertTrue(p.getHealth()==6, "Absorption cannot feed Drain");
                h.succeed();
            } finally { remove(p); }
        });
    }

    @GameTest(template="arena", batch="cease")
    public static void ceaseSorcery(GameTestHelper h) {
        var p = trained(h, Powers.FORCE_CEASE);
        var rival = caster(h, "CeaseRival");
        boolean allowed = p.server.isPvpAllowed();
        rival.setPos(p.position().add(0,0,4));
        rival.getAbilities().invulnerable = false;
        var story = new CompoundTag();
        story.putString("stage","MASTER");
        story.putBoolean("sorcery", true);
        PowerData.root(rival).put("chronicle",story);
        PowerData.setMana(rival,100);
        PowerData.setSelected(rival,0);
        var mob = h.spawnWithNoFreeWill(EntityType.HUSK, 5,3,9);
        Powers.byId("frost_nova").cast(rival,h.getLevel());
        double speed = rival.getAttributeValue(Attributes.MOVEMENT_SPEED);
        Powers.SILVER_INSTINCT.cast(rival,h.getLevel());
        h.assertTrue(rival.getAttributeValue(Attributes.MOVEMENT_SPEED)>speed, "Silver Instinct active");
        try {
            p.server.setPvpAllowed(false);
            PowerManager.cast(p);
            h.assertTrue(PowerData.mana(p)==100, "Respect PvP settings");
            p.server.setPvpAllowed(true);
            PowerManager.cast(p);
            h.assertTrue(PowerData.mana(p)==70 && Powers.FORCE_CEASE.silenced(rival), "Silence applied");
            h.assertTrue(rival.getAttributeValue(Attributes.MOVEMENT_SPEED)==speed, "Instinct ended");
            PowerManager.cast(rival);
            h.assertTrue(PowerData.mana(rival)==100 && PowerData.cooldownLeft(rival,Powers.get(0))==0, "Free denial");
            PowerManager.select(rival,Powers.indexOf(Powers.FORCE_AEGIS));
            PowerManager.cast(rival);
            h.assertTrue(PowerData.mana(rival)==55, "Force still works");
        } finally { p.server.setPvpAllowed(allowed); }
        h.runAfterDelay(44, () -> {
            try {
                h.assertTrue(mob.getHealth()==20, "Interrupted frost wave cannot strike");
                h.assertFalse(Powers.FORCE_CEASE.silenced(rival), "Rank I silence expired");
                p.server.setPvpAllowed(true);
                h.assertFalse(Powers.FORCE_CEASE.cast(p,h.getLevel()), "Target resists repeat silence");
                PowerManager.select(rival,0);
                PowerManager.cast(rival);
                h.assertTrue(PowerData.cooldownLeft(rival,Powers.get(0))>0, "Sorcery restored");
                h.succeed();
            } finally {
                p.server.setPvpAllowed(allowed);
                remove(rival);
                remove(p);
            }
        });
    }

    @GameTest(template="arena", batch="drain_max")
    public static void drainMaximum(GameTestHelper h) {
        var p = trained(h, Powers.FORCE_DRAIN);
        p.setHealth(6);
        var ranks = new CompoundTag();
        ranks.putInt(Powers.FORCE_DRAIN.id,5);
        PowerData.root(p).put("force_ranks",ranks);
        var mob = h.spawnWithNoFreeWill(EntityType.HUSK, 5,3,7);
        mob.setBaby(false);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        PowerManager.cast(p);
        h.runAfterDelay(34, () -> {
            try {
                h.assertTrue(mob.getHealth()==9.5f && p.getHealth()==10.5f, "Rank V pulses, target " + mob.getHealth() + ", caster " + p.getHealth());
                h.succeed();
            } finally { remove(p); }
        });
    }

    @GameTest(template="arena", batch="cease_illager")
    public static void ceaseIllager(GameTestHelper h) {
        var p = trained(h, Powers.FORCE_CEASE);
        var mob = h.spawn(EntityType.EVOKER,5,3,7);
        var villager = h.spawnWithNoFreeWill(EntityType.VILLAGER,5,3,8);
        mob.setTarget(villager);
        h.runAfterDelay(6, () -> {
            h.assertTrue(mob.isCastingSpell(), "Evoker preparing spell");
            PowerManager.cast(p);
            h.assertTrue(PowerData.mana(p)==70 && !mob.isNoAi(), "Interrupted without disabling AI");
            h.runAfterDelay(30, () -> {
                try {
                    h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Vex.class,
                            mob.getBoundingBox().inflate(9)).isEmpty(), "No summons after interruption");
                    h.assertTrue(villager.getHealth()==villager.getMaxHealth(), "No fangs during silence");
                    h.succeed();
                } finally { remove(p); }
            });
        });
    }

    private static int triadThreshold() { return threshold(25); }

    private static int threshold(int level) {
        int xp=0;
        while (com.pinnacle.pop.mmo.GalacticLevel.at(xp).level()<level)
            xp+=com.pinnacle.pop.mmo.GalacticLevel.at(xp).required();
        return xp;
    }

    @GameTest(template="arena",batch="triad")
    public static void triadAccess(GameTestHelper h) {
        var p=caster(h);
        var art=Powers.SABER_TRIAD;
        try {
            var root=PowerData.root(p);
            SkillTree.grant(p,art);
            root.putInt("galactic_xp",triadThreshold());
            h.assertFalse(SkillTree.isUnlocked(p,art),"No free-study bypass");
            var story=new CompoundTag();
            root.put("chronicle",story);
            for (String stage:new String[]{"KNIGHT","LIGHT","MASTER","SITH"}) {
                story.putString("stage",stage);
                root.putInt("galactic_xp",triadThreshold()-1);
                h.assertFalse(art.cast(p,h.getLevel()) || SkillTree.isUnlocked(p,art),"Still locked at 24");
                root.putInt("galactic_xp",triadThreshold());
                boolean eligible=stage.equals("MASTER") || stage.equals("SITH");
                h.assertTrue(SkillTree.isUnlocked(p,art)==eligible && SkillTree.learned(p,art)==eligible,stage+" at 25");
                h.assertTrue(((SkillTree.unlockedMask(p)>>Powers.indexOf(art)&1L)!=0)==eligible,"Synced eligibility");
            }
        } finally { remove(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="triad")
    public static void triadCuts(GameTestHelper h) {
        var p=master(h,Powers.FORCE_PUSH);
        try {
            PowerData.root(p).putInt("galactic_xp",triadThreshold());
            var art=Powers.SABER_TRIAD;
            PowerManager.select(p,Powers.indexOf(art));
            var mob=h.spawnWithNoFreeWill(EntityType.HUSK,5,3,7);
            h.assertTrue(art.choose(p)==mob,"Acquire the visible husk");
            var origin=mob.position();
            var bystander=h.spawnWithNoFreeWill(EntityType.COW,5,3,4);
            PowerManager.cast(p);
            h.assertTrue(PowerData.mana(p)==52 && PowerData.cooldownLeft(p,art)>0,"Mana and cooldown");
            var orbit=h.getLevel().getEntitiesOfClass(com.pinnacle.pop.entity.SaberOrbit.class,p.getBoundingBox().inflate(2)).get(0);
            h.assertFalse(art.cast(p,h.getLevel()),"No stacking");
            for (int i=1;i<=106;i++) {
                orbit.tickCount=i; // Normally advanced by ServerLevel before Entity.tick.
                if (i==15) mob.setPos(origin.add(2,0,0));
                if (i==22) mob.setPos(origin);
                if (i==28) h.setBlock(new BlockPos(5,4,5),Blocks.STONE);
                if (i==39) h.setBlock(new BlockPos(5,4,5),Blocks.AIR);
                orbit.tick();
                if (i==51) h.assertTrue(mob.getHealth()==mob.getMaxHealth(),"Sidestep and cover both work");
                if (i==52) h.assertTrue(mob.getHealth()<mob.getMaxHealth(),"Exposed foe struck");
            }
            h.assertTrue(orbit.isRemoved() && bystander.getHealth()==bystander.getMaxHealth(),"Expires and spares civilians");
        } finally { remove(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="triad_parry")
    public static void triadParry(GameTestHelper h) {
        var p=master(h,Powers.FORCE_PUSH);
        var other=caster(h,"ParryTest");
        var server=p.server;
        boolean pvp=server.isPvpAllowed();
        try {
            server.setPvpAllowed(true);
            PowerData.root(p).putInt("galactic_xp",triadThreshold());
            other.setPos(p.position().add(0,0,5));
            other.setYRot(180);
            other.getAbilities().invulnerable=false;
            other.setItemInHand(InteractionHand.MAIN_HAND,Design.SOLSTICE.item.get().getDefaultInstance());
            h.assertTrue(Powers.SABER_TRIAD.choose(p)==other,"Opponent in sight");
            h.assertTrue(Powers.SABER_TRIAD.cast(p,h.getLevel()),"Summoned");
            var orbit=h.getLevel().getEntitiesOfClass(com.pinnacle.pop.entity.SaberOrbit.class,p.getBoundingBox().inflate(2)).get(0);
            for (int i=1;i<20;i++) { orbit.tickCount=i; orbit.tick(); }
            orbit.tickCount=20;
            other.tickCount=120;
            com.pinnacle.pop.combat.BladeGuard.input(other,new com.pinnacle.pop.net.GuardInput(true,false,0,0,0));
            orbit.tick();
            h.assertTrue(orbit.isRemoved() && other.getHealth()==other.getMaxHealth(),"Perfect guard disperses all blades");
        } finally {
            server.setPvpAllowed(pvp);
            remove(other);
            remove(p);
        }
        h.succeed();
    }

    private static void hurlFloor(GameTestHelper h) {
        for (int x = 3; x <= 7; x++) for (int z = 3; z <= 4; z++)
            h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template="arena", batch="hurl")
    public static void hurlImpact(GameTestHelper h) {
        var p = master(h, Powers.FORCE_HURL);
        hurlFloor(h);
        var foe = h.spawnWithNoFreeWill(EntityType.RAVAGER, 5, 3, 8);
        var claim = new Claim(p, h.absolutePos(new BlockPos(3,2,3)));
        var bus = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        bus.register(claim);
        try {
            PowerManager.cast(p);
            PowerManager.cast(p);
        } finally { bus.unregister(claim); }
        h.assertTrue(PowerData.mana(p) == 60 && PowerData.cooldownLeft(p, Powers.FORCE_HURL) > 0, "One committed cast");
        h.assertTrue(claim.vetoed, "Claim hook consulted");
        h.assertBlockPresent(Blocks.STONE, new BlockPos(3,2,3));
        h.assertBlockPresent(Blocks.AIR, new BlockPos(7,2,3));
        h.assertBlockPresent(Blocks.AIR, new BlockPos(5,2,4));
        h.runAfterDelay(12, () -> h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "No damage during lift"));
        h.runAfterDelay(26, () -> {
            remove(p);
            float loss = foe.getMaxHealth() - foe.getHealth();
            h.assertTrue(loss > 10 && loss <= 15, "Three heavy hits after armor, got " + loss);
            h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    foe.getBoundingBox().inflate(8)).isEmpty(), "No duplicated drops");
            h.succeed();
        });
    }

    @GameTest(template="arena", batch="hurl")
    public static void hurlCover(GameTestHelper h) {
        var p = master(h, Powers.FORCE_HURL);
        PowerData.root(p).getCompound("chronicle").putString("stage","SITH");
        PowerManager.cast(p);
        h.assertTrue(PowerData.mana(p) == 100, "No target, no charge");
        var foe = h.spawnWithNoFreeWill(EntityType.HUSK, 5, 3, 8);
        PowerManager.cast(p);
        h.assertTrue(PowerData.mana(p) == 60, "Sith can cast");
        h.runAfterDelay(15, () -> {
            for (int x=3; x<=7; x++) for (int y=3; y<=7; y++)
                h.setBlock(new BlockPos(x,y,7),Blocks.BRICKS);
        });
        h.runAfterDelay(26, () -> {
            remove(p);
            h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "Cover blocks flight");
            h.assertBlockPresent(Blocks.BRICKS, new BlockPos(5,4,7));
            h.succeed();
        });
    }

    @GameTest(template="arena", batch="hurl")
    public static void hurlRejectsUnsafeGround(GameTestHelper h) {
        var p = master(h, Powers.FORCE_HURL);
        try {
            h.spawnWithNoFreeWill(EntityType.HUSK, 5, 3, 8);
            h.setBlock(new BlockPos(3,2,3), Blocks.BEDROCK);
            h.setBlock(new BlockPos(7,2,3), Blocks.BARREL);
            h.setBlock(new BlockPos(5,2,4), Blocks.DIAMOND_ORE);
            PowerManager.cast(p);
            h.assertTrue(PowerData.mana(p) == 100 && PowerData.cooldownLeft(p, Powers.FORCE_HURL) == 0,
                    "No suitable material, no cost");
            h.assertBlockPresent(Blocks.BARREL, new BlockPos(7,2,3));
            h.assertBlockPresent(Blocks.DIAMOND_ORE, new BlockPos(5,2,4));
        } finally { remove(p); }
        h.succeed();
    }

    @GameTest(template="arena", batch="hurl")
    public static void hurlSparesBystanders(GameTestHelper h) {
        var p = master(h, Powers.FORCE_HURL);
        var civilian = h.spawnWithNoFreeWill(EntityType.VILLAGER, 5, 3, 6);
        PowerManager.cast(p);
        h.assertTrue(PowerData.mana(p) == 100, "Cannot target a civilian");
        var foe = h.spawnWithNoFreeWill(EntityType.RAVAGER, 5, 3, 8);
        PowerManager.cast(p);
        h.runAfterDelay(26, () -> {
            remove(p);
            h.assertTrue(civilian.getHealth() == civilian.getMaxHealth(), "No collateral damage");
            h.assertTrue(foe.getHealth() < foe.getMaxHealth(), "Enemy behind civilian hit");
            h.succeed();
        });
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
            h.assertTrue(enemy.getHealth() == 94, "One fragment hit " + enemy.getHealth());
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
            h.assertTrue(enemy.getHealth() == 89, "Three hits on one target " + enemy.getHealth());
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
            h.assertTrue(enemy.getY() > player.getY() + 1 && enemy.getHealth() == 95.5f, "Lift and damage pulses " + enemy.position() + " hp " + enemy.getHealth() + " active " + Powers.FORCE_CHOKE.isHolding(player));
            PowerManager.channel(player, false);
            h.assertFalse(Powers.FORCE_CHOKE.isHolding(player), "Key release breaks grip");
        });
        h.runAfterDelay(37, () -> {
            h.assertTrue(enemy.getY() < player.getY() + .4 && enemy.getHealth() == 95.5f, "No damage after release");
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
            PowerData.setSkillPoints(p, 130);
            h.assertFalse(SkillTree.upgrade(p, 0, 1), "Non-Force skill");
            for (Power power : Powers.all()) {
                if (!SkillTree.canRank(power)) continue;
                SkillTree.grant(p, power);
                int index = Powers.indexOf(power);
                if (power==Powers.FORCE_CEASE || power==Powers.FORCE_DRAIN)
                    PowerData.root(p).putInt("galactic_xp",threshold(40));
                if (power==Powers.SABER_TRIAD) {
                    h.assertFalse(SkillTree.upgrade(p,index,1),"Grant cannot bypass the Triad gate");
                    var story=new CompoundTag();
                    story.putString("stage","MASTER");
                    PowerData.root(p).put("chronicle",story);
                    PowerData.root(p).putInt("galactic_xp",triadThreshold());
                }
                for (int rank = 1; rank < 5; rank++) {
                    h.assertTrue(SkillTree.upgrade(p, index, rank), "Purchase " + power.id + " at " + rank);
                    h.assertFalse(SkillTree.upgrade(p, index, rank), "Duplicate purchase");
                }
                h.assertTrue(SkillTree.rank(p, power) == 5 && !SkillTree.upgrade(p, index, 5), "Rank cap");
            }
            h.assertTrue(PowerData.skillPoints(p) == 0, "Thirteen powers cost 130 SP in total");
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
            h.assertTrue(z > 7.5, "Ranked push carries the victim through five layers, delta " + z);
            h.assertTrue(enemy.getHealth() == 10, "Rank 5 deals 10 base damage");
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
            h.assertTrue(enemy.getHealth() == 83 && enemy.getY() < player.getY() + 1, "Slammed back down");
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

    // Keep the no-damage checks outside the range of attacks in the default batch.
    @GameTest(template = "arena", batch = "blade_locks")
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

    @GameTest(template = "arena", batch = "blade_locks")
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
