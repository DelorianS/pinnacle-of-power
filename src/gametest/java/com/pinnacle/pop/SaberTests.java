package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.combat.Momentum;
import com.pinnacle.pop.combat.BladeGuard;
import com.pinnacle.pop.net.GuardInput;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import com.pinnacle.pop.compat.DuelistPatch;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberTuning;
import com.pinnacle.pop.item.SaberForm;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.skill.guard.GuardSkill;
import yesman.epicfight.skill.guard.ParryingSkill;

import net.minecraft.nbt.CompoundTag;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.gameasset.EpicFightSkills;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class SaberTests {
    @GameTest(template = "arena")
    public static void ignition(GameTestHelper h) {
        var user = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 4, 3, 4);
        var main = new ItemStack(Design.VESPER.item.get());
        var other = new ItemStack(Design.SOLSTICE.item.get());
        user.setItemInHand(InteractionHand.MAIN_HAND, main);
        user.setItemInHand(InteractionHand.OFF_HAND, other);
        h.assertTrue(SaberItem.lit(main), "Existing sabers start active");
        SaberItem.toggle(user);
        h.assertTrue(!SaberItem.lit(main.copy()) && !SaberItem.lit(other), "Both hilts persist their off state");
        h.assertTrue(main.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND).isEmpty(), "No blade bonuses");
        SaberItem.toggle(user);
        h.assertTrue(SaberItem.lit(main) && SaberItem.lit(other), "Reignite both");
        user.discard();
        h.succeed();
    }

    @GameTest(template = "arena")
    public static void saberCustomization(GameTestHelper h) {
        var left = new ItemStack(Design.SOLSTICE.item.get());
        left.setDamageValue(71);
        var right = left.copy();
        for (int c = 0; c < SaberStyle.CRYSTALS; c++)
            for (int f = 0; f < SaberStyle.FINISHES; f++)
                for (int e = 0; e < SaberStyle.ENERGIES; e++)
                    for (int g = 0; g < SaberStyle.GRIPS; g++) {
                        var style = new SaberStyle(c, f, e, g);
                        style.apply(left);
                        h.assertTrue(SaberStyle.read(left).equals(style), "Style round trip");
                    }
        var restored = ItemStack.of(left.save(new CompoundTag()));
        h.assertTrue(SaberStyle.read(restored).equals(SaberStyle.read(left)), "Style survives saving");
        h.assertTrue(SaberStyle.read(right).equals(SaberStyle.DEFAULT), "Independent hands");
        SaberStyle.DEFAULT.apply(restored);
        h.assertTrue(ItemStack.isSameItemSameTags(restored, right), "Reset preserves durability and other tags");
        var legacy = new SaberStyle(5, 2, 3, 1);
        h.assertTrue(SaberStyle.decode(0x1325).equals(legacy), "Legacy style");
        for (int i=0;i<4;i++) {
            var set=legacy.classic(i);
            h.assertTrue(set.crystal()==legacy.crystal() && set.finish()==legacy.finish()
                    && set.energy()==legacy.energy() && set.grip()==4+i,"Classic set preserves blade and finish");
            for(var design:Design.values()) {
                var stack=new ItemStack(design.item.get());
                set.apply(stack);
                var saved=SaberStyle.read(ItemStack.of(stack.save(new CompoundTag())));
                h.assertTrue(saved.equals(set) && SaberStyle.parseBlueprint(saved.blueprint()).orElseThrow().equals(set),
                        "Classic hilt save and export "+design+" "+i);
            }
        }
        var tuned = legacy;
        for (var option : SaberStyle.Setting.values()) {
            tuned = tuned.with(option, 3);
            tuned.apply(left);
            h.assertTrue(SaberStyle.read(left).equals(tuned), "Saved " + option);
        }
        h.assertTrue(tuned.humGain() == 0 && tuned.crystal() == 5, "Muted motor with original crystal");
        for (var dial : SaberTuning.Dial.values()) tuned = tuned.with(dial, dial.max);
        tuned.apply(left);
        var reloaded = ItemStack.of(left.save(new CompoundTag()));
        h.assertTrue(SaberStyle.read(reloaded).equals(tuned), "All fine controls survive saving");
        h.assertTrue(tuned.color(Design.SOLSTICE) == 0xffffff, "Exact RGB override");
        h.assertTrue(SaberStyle.read(SaberForm.DOMINION.equip(reloaded)).equals(tuned), "Fine controls retained in form");
        h.assertTrue(SaberStyle.parseBlueprint(tuned.blueprint()).orElseThrow().equals(tuned), "Portable saber design");
        h.assertTrue(SaberStyle.parseBlueprint(tuned.blueprint() + "9").isEmpty(), "Invalid blueprint value rejected");
        h.assertTrue(SaberStyle.parseBlueprint("POP1:0").isEmpty(), "Missing values rejected");
        var oldCode = "POP1:" + tuned.packed() + ",-1,-1,-1,-1,-1,-1,100,100,100,100,100,100,6,100,3,100,0,-1,100,100,0,100"
                + ",0,100,0".repeat(7) + ",-1,-1,-1,100,100,100";
        h.assertTrue(SaberStyle.parseBlueprint(oldCode).orElseThrow().fine().equals(SaberTuning.DEFAULT), "Legacy design");
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            tuned.fine().write(buf);
            h.assertTrue(SaberTuning.decode(buf).equals(tuned.fine()), "Dial packet round trip");
            buf.clear();
            int[] bad = new int[SaberTuning.Dial.values().length];
            bad[0] = 256;
            buf.writeVarIntArray(bad);
            try {
                SaberTuning.decode(buf);
                h.fail("Out of range channel accepted");
            } catch (io.netty.handler.codec.DecoderException expected) {}
        } finally {
            buf.release();
        }
        h.assertTrue(SaberStyle.read(right).equals(SaberStyle.DEFAULT), "Independent audio");
        for (int bad : new int[]{-1, 0x40000000, 9, 0x80, 0x400, 0x8000, 0xffff})
            h.assertFalse(SaberStyle.valid(bad), "Invalid style rejected");
        var classic = legacy.with(SaberStyle.Setting.SWITCH, 4);
        classic.apply(left);
        var loadedClassic = SaberStyle.read(left);
        h.assertTrue(loadedClassic.get(SaberStyle.Setting.SWITCH) == 4 && loadedClassic.equals(classic),
                "Classic ignition pack round trip");
        h.assertTrue(SaberStyle.parseBlueprint(classic.blueprint()).orElseThrow().equals(classic),
                "Classic ignition blueprint round trip");
        h.assertTrue(Sabers.activation(classic, true).getLocation().getPath().equals("saber_ignite_classic")
                        && Sabers.activation(classic, false) == Sabers.EXTINGUISH.get(),
                "Classic ignition routes ignite_classic and falls back to extinguish");
        h.assertTrue(classic.with(SaberStyle.Setting.SWITCH, 0).get(SaberStyle.Setting.SWITCH) == 0,
                "Resetting classic ignition clears IGNITE_PACK");
        h.succeed();
    }

    @GameTest(template = "arena")
    public static void saberLoadouts(GameTestHelper h) {
        check(h, Design.SOLSTICE, false, 5, EpicFightSkills.RUSHING_TEMPO);
        check(h, Design.SOLSTICE, true, 5, EpicFightSkills.DANCING_EDGE);
        check(h, Design.CINDERWAKE, false, 5, EpicFightSkills.STEEL_WHIRLWIND);
        check(h, Design.VESPER, false, 6, EpicFightSkills.GRASPING_SPIRE);
        h.succeed();
    }

    @GameTest(template = "arena")
    public static void directionalGuard(GameTestHelper h) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "GuardTest"));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        player.setPos(h.absoluteVec(new Vec3(5.5, 3, 4.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Design.SOLSTICE.item.get()));
        level.addNewPlayer(player);
        try {
            var enemy = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 3, 7);
            var source = level.damageSources().mobAttack(enemy);
            var standard = new GuardInput(true,false,0,0,0);
            var right = new GuardInput(true,true,100,0,0);
            var left = new GuardInput(true,true,-100,0,0);
            player.tickCount=120;
            BladeGuard.input(player,standard);
            var arrow = new Arrow(level,enemy);
            Vec3 contact = player.position().add(0,1.2,.6);
            arrow.setPos(contact);
            arrow.setDeltaMovement(0,0,-2);
            var hit = new EntityHitResult(player,contact);
            h.assertTrue(ForgeEventFactory.onProjectileImpact(arrow,hit) && arrow.isRemoved(),"Perfect guard");
            h.assertTrue(level.getEntitiesOfClass(Arrow.class,player.getBoundingBox().inflate(2))
                    .stream().anyMatch(a->a.getOwner()==player),"Perfect guard returns arrow");
            player.tickCount+=6;
            var shot = PlasmaBolt.fire(enemy,new Vec3(0,0,-1),0);
            shot.setPos(contact);
            h.assertTrue(ForgeEventFactory.onProjectileImpact(shot,hit) && shot.isRemoved(),"Sustained bolt block");
            h.assertTrue(level.getEntitiesOfClass(PlasmaBolt.class,player.getBoundingBox().inflate(2))
                    .stream().noneMatch(b->b.getOwner()==player),"Held guard must not reflect");
            player.setYRot(180);
            h.assertFalse(blocked(player,source,4),"Rear is exposed");
            player.setYRot(0);
            h.assertFalse(blocked(player,level.damageSources().fall(),4),"Fall damage bypasses guard");
            enemy.setPos(player.position().add(-2,0,1.2));
            BladeGuard.input(player,left);
            h.assertFalse(blocked(player,source,5),"Wrong side is exposed");
            player.tickCount++;
            BladeGuard.input(player,right);
            h.assertTrue(blocked(player,source,5),"Right-hand intercept");
            enemy.setPos(player.position().add(0,0,2));
            player.tickCount++;
            BladeGuard.input(player,standard);
            h.assertTrue(blocked(player,source,30),"Heavy block");
            h.assertFalse(blocked(player,source,30),"Guard breaks under pressure");
            player.tickCount++;
            BladeGuard.input(player,standard);
            h.assertFalse(blocked(player,source,2),"Cannot immediately rearm");
            for (int i=0; i<50; i++) {
                player.tickCount++;
                BladeGuard.tick(new net.minecraftforge.event.TickEvent.PlayerTickEvent(
                        net.minecraftforge.event.TickEvent.Phase.END,player));
            }
            BladeGuard.input(player,standard);
            h.assertTrue(blocked(player,source,5),"Guard recovers");
            SaberItem.toggle(player);
            h.assertFalse(blocked(player,source,5),"Retracted saber cannot guard");
            SaberItem.toggle(player);
            player.tickCount+=15;
            h.assertFalse(blocked(player,source,5),"Lost input times out");
            BladeGuard.input(player,standard);
            BladeGuard.input(player,GuardInput.DOWN);
            h.assertFalse(blocked(player,source,5),"Release lowers blade immediately");
            h.succeed();
        } finally {
            level.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }

    private static boolean blocked(ServerPlayer p,net.minecraft.world.damagesource.DamageSource source,float damage) {
        return net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                new net.minecraftforge.event.entity.living.LivingAttackEvent(p,source,damage));
    }

    @GameTest(template = "arena")
    public static void saberReturn(GameTestHelper h) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "DeflectTest"));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        player.setPos(h.absoluteVec(new Vec3(5.5, 3, 2.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Design.VESPER.item.get()));
        level.addNewPlayer(player);
        try {
            var patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
            var guard = patch.getSkill(SkillSlots.GUARD);
            guard.setSkill(EpicFightSkills.PARRYING);
            var skill = (ParryingSkill) EpicFightSkills.PARRYING;
            var enemy = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 8);
            enemy.setNoGravity(true);
            Vec3 contact = player.position().add(0, 1.2, .6);
            var hit = new EntityHitResult(player, contact);
            var arrow = new Arrow(level, enemy);
            arrow.setPos(contact);
            arrow.pickup = Arrow.Pickup.DISALLOWED;
            arrow.setDeltaMovement(0, 0, -2);
            h.assertFalse(ForgeEventFactory.onProjectileImpact(arrow, hit), "Idle saber");
            player.tickCount = 100;
            patch.startSkillHolding(skill);
            guard.activate();
            skill.startHolding(guard);
            player.tickCount += 50;
            h.assertFalse(ForgeEventFactory.onProjectileImpact(arrow, hit), "Late guard");
            skill.startHolding(guard);
            player.setYRot(180);
            h.assertFalse(ForgeEventFactory.onProjectileImpact(arrow, hit), "Back exposed");
            player.setYRot(0);
            h.assertTrue(ForgeEventFactory.onProjectileImpact(arrow, hit) && arrow.isRemoved(), "Timed parry");
            var area = player.getBoundingBox().inflate(2);
            var returns = level.getEntitiesOfClass(Arrow.class, area);
            h.assertTrue(returns.size() == 1 && returns.get(0).getOwner() == player, "One returned arrow");
            h.assertTrue(returns.get(0).pickup == Arrow.Pickup.DISALLOWED, "Preserve pickup rules");
            var fire = new SmallFireball(level, enemy, 0, 0, -1);
            fire.setPos(contact);
            h.assertFalse(ForgeEventFactory.onProjectileImpact(fire, hit), "Window consumed");
            player.tickCount += 50;
            skill.startHolding(guard);
            h.assertTrue(ForgeEventFactory.onProjectileImpact(fire, hit), "Fireball parry");
            var balls = level.getEntitiesOfClass(SmallFireball.class, area);
            h.assertTrue(balls.size() == 1 && balls.get(0).zPower > 0, "Fireball accelerates toward shooter");
            balls.get(0).discard();
            var scout = h.spawnWithNoFreeWill(ModEntities.SCOUT.get(), 2, 3, 7);
            scout.setNoGravity(true);
            var bolt = PlasmaBolt.fire(scout, new Vec3(0,0,-1), 0);
            bolt.setPos(contact);
            player.tickCount += 50;
            skill.startHolding(guard);
            h.assertTrue(ForgeEventFactory.onProjectileImpact(bolt, hit) && bolt.isRemoved(), "Plasma parry");
            var reflected = level.getEntitiesOfClass(PlasmaBolt.class, area);
            h.assertTrue(reflected.size() == 1 && reflected.get(0).getOwner() == player
                    && reflected.get(0).color() == PlasmaBolt.SCARLET, "Bolt owner and color");
            h.runAfterDelay(5, () -> {
                h.assertTrue(scout.getHealth() < scout.getMaxHealth(), "Returned bolt hits scout");
                h.assertTrue(enemy.getHealth() < enemy.getMaxHealth(), "Returned arrow hits shooter");
                h.succeed();
            });
        } finally {
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "arena")
    public static void saberForms(GameTestHelper h) {
        for (var design : Design.values()) {
            var original = new ItemStack(design.item.get());
            original.setDamageValue(32);
            new SaberStyle(1, 2, 3, 1).apply(original);
            for (var form : new SaberForm[]{SaberForm.DOMINION, SaberForm.STILLWATER, SaberForm.MERIDIAN}) {
                var stack = form.equip(original);
                h.assertTrue(ItemStack.matches(original, SaberForm.NATIVE.equip(stack)), "Form preserves hilt data");
                var stats = stack.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND);
                for (var attribute : java.util.List.of(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE,
                        net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,
                        net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                        net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED))
                    h.assertTrue(stats.get(attribute).stream().anyMatch(m -> m.getName().startsWith("Saber ")), "Active form stats");
                var weapon = EpicFightCapabilities.getItemStackCapability(stack);
                for (boolean paired : new boolean[]{false, true}) {
                    if (paired && design != Design.SOLSTICE) continue;
                    var patch = new ServerPlayerPatch() {
                        @Override public CapabilityItem getHoldingItemCapability(InteractionHand hand) {
                            return hand == InteractionHand.MAIN_HAND || paired ? weapon : CapabilityItem.EMPTY;
                        }
                    };
                    var combo = weapon.getAutoAttackMotion(patch);
                    h.assertTrue(combo.size() == (form == SaberForm.DOMINION ? 6 : 7), design.id + " " + form + " chain");
                    if(form==SaberForm.MERIDIAN && !paired) {
                        String[] cuts={"slope","ascent","horizon","thrust","sundown"};
                        for(int i=0;i<cuts.length;i++) h.assertTrue(combo.get(i).get().getRegistryName().getPath().endsWith(cuts[i]),"Meridian step "+i);
                    }
                    for (var move : combo)
                        h.assertTrue(move.get().getTotalTime() > .15f, "Strike clip loaded " + move.get().getRegistryName());
                    h.assertTrue(combo.get(0).get().getRegistryName().getNamespace().equals(PinnacleOfPower.MODID), "Custom strike");
                }
            }
        }
        h.succeed();
    }

    @GameTest(batch = "duelists", template = "arena")
    public static void duelistGuardSpacing(GameTestHelper h) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "SpacingTest"));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        player.setPos(h.absoluteVec(new Vec3(5.5, 3, 4.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Design.SOLSTICE.item.get()));
        level.addNewPlayer(player);
        try {
            var tide = h.spawn(ModEntities.TIDE.get(), 5, 3, 6);
            tide.setPos(player.position().add(0, 0, 2));
            tide.setTarget(player);
            var source = level.damageSources().mobAttack(tide);
            var guard = new GuardInput(true, false, 0, 0, 0);
            player.tickCount = 120;
            BladeGuard.input(player, guard);
            for (int beat = 1; beat <= 3; beat++) {
                player.tickCount += 6;
                BladeGuard.input(player, guard);
                // A planted defender gives no ground between the approach and the animation step.
                tide.move(MoverType.SELF, new Vec3(0, 0, -.46));
                tide.move(MoverType.SELF, new Vec3(0, 0, -1));
                h.assertTrue(tide.getZ() - player.getZ() > 1, "Stay in front on beat " + beat);
                h.assertTrue(blocked(player, source, 6), "Frontal guard on beat " + beat);
            }
            BladeGuard.drop(player);
            tide.move(MoverType.SELF, new Vec3(.3, 0, -2));
            h.assertTrue(tide.getZ() - player.getZ() > 1 && tide.getX() > player.getX() + .29,
                    "Unguarded lunge preserves spacing and lateral movement");
            player.tickCount += 8;
            h.assertTrue(blocked(player, source, 6), "A lowered blade still meets a frontal cut by reflex");
            player.setYRot(180);
            player.tickCount += 8;
            h.assertFalse(blocked(player, source, 6), "Nothing covers the back");
            h.succeed();
        } finally {
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(batch = "duelists", template = "arena", timeoutTicks = 150)
    public static void saberDuelists(GameTestHelper h) {
        var ash = h.spawn(ModEntities.ASH.get(), 2, 2, 3);
        var tide = h.spawn(ModEntities.TIDE.get(), 8, 2, 3);
        h.assertTrue(ash.heavy() && !tide.heavy() && !tide.getOffhandItem().isEmpty(), "Enemy loadouts");
        var a = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 2, 2, 5);
        var b = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 8, 2, 5);
        for (int x = 0; x < 11; x++) for (int z = 1; z < 10; z++)
            h.setBlock(new net.minecraft.core.BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
        var spawns = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME)
                .getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS).getMobSettings()
                .getMobs(net.minecraft.world.entity.MobCategory.MONSTER).unwrap();
        for (var type : java.util.List.of(ModEntities.ASH.get(), ModEntities.TIDE.get(), ModEntities.SCOUT.get()))
            h.assertTrue(spawns.stream().anyMatch(entry -> entry.type == type), "Overworld spawn entry " + type);
        // Interrupt the first twelve-tick windup. The knight must recover and start again.
        h.runAfterDelay(14, () -> Compat.stun(ash, Compat.Stun.LONG, 1));
        h.runAfterDelay(18, () -> h.assertTrue(DuelistPatch.busy(ash), "Windup interrupted"));
        h.runAfterDelay(32, () -> h.assertTrue(a.getHealth() == a.getMaxHealth(), "No hit during stun"));
        ash.setTarget(a);
        tide.setTarget(b);
        h.succeedWhen(() -> {
            h.assertTrue(a.getHealth() < a.getMaxHealth(), "Ash Knight lands a blow");
            h.assertTrue(b.getHealth() < b.getMaxHealth(), "Tide Duelist lands a blow");
        });
    }

    @GameTest(template = "arena")
    public static void blasterHeat(GameTestHelper h) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "HeatTest"));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        player.setPos(h.absoluteVec(new Vec3(5.5, 3, 2.5)));
        var stack = new ItemStack(Arsenal.KESTREL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.getOrCreateTag().putLong("PopCoolAt", level.getGameTime() + 85);
        stack.use(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(BlasterItem.heat(stack, level) == 100 && !player.isUsingItem(), "Overheat vents and stops firing");
        h.assertTrue(player.getCooldowns().isOnCooldown(stack.getItem()), "Cannot fire while venting");
        h.runAfterDelay(10, () -> {
            h.assertTrue(BlasterItem.heat(stack, level) <= 91, "Blaster passively cools");
            h.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void imperialBlasters(GameTestHelper h) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "BlasterTest"));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        player.setPos(h.absoluteVec(new Vec3(5.5, 3, 2.5)));
        level.addNewPlayer(player);
        try {
            for (var gun : java.util.List.of(Arsenal.E11_BLASTER, Arsenal.DL44_BLASTER)) {
                var r = level.getRecipeManager().byKey(gun.getId());
                h.assertTrue(r.isPresent() && r.get().getResultItem(level.registryAccess()).is(gun.get()),
                        "Recipe registered for " + gun.getId());
            }
            var e11 = Arsenal.E11_BLASTER.get();
            var dl44 = Arsenal.DL44_BLASTER.get();
            h.assertTrue(e11.twoHanded && !e11.charged, "E-11 uses two-handed rapid carbine profile");
            h.assertTrue(!dl44.twoHanded && !dl44.charged, "DL-44 uses one-handed heavy pistol profile");

            var e11Stack = new ItemStack(e11);
            player.setItemInHand(InteractionHand.MAIN_HAND, e11Stack);
            e11Stack.use(level, player, InteractionHand.MAIN_HAND);
            h.assertTrue(BlasterItem.heat(e11Stack, level) == 17, "E-11 adds 17 heat per shot");
            h.assertTrue(player.getCooldowns().isOnCooldown(e11), "E-11 applies rapid cooldown");

            var dl44Stack = new ItemStack(dl44);
            player.setItemInHand(InteractionHand.MAIN_HAND, dl44Stack);
            dl44Stack.use(level, player, InteractionHand.MAIN_HAND);
            h.assertTrue(BlasterItem.heat(dl44Stack, level) == 28, "DL-44 adds 28 heat per shot");
            h.assertTrue(player.getCooldowns().isOnCooldown(dl44), "DL-44 applies heavy cooldown");

            var bolts = level.getEntitiesOfClass(PlasmaBolt.class, player.getBoundingBox().inflate(8));
            h.assertTrue(bolts.size() == 2, "Both blasters spawned PlasmaBolts");
            bolts.forEach(PlasmaBolt::discard);
            h.succeed();
        } finally {
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "arena")
    public static void wallKick(GameTestHelper h) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "WallTest"));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        level.addNewPlayer(player);
        try {
            // A fresh ServerPlayer ignores both falls during vanilla spawn protection.
            for (int i=0; i<61; i++) player.tick();
            player.setPos(h.absoluteVec(new Vec3(5.5, 3, 4.5)));
            player.setOnGround(false);
            player.setDeltaMovement(Vec3.ZERO);
            Momentum.kick(player);
            h.assertTrue(player.getDeltaMovement().lengthSqr() == 0, "No free airborne jump");
            h.setBlock(new BlockPos(5, 4, 5), Blocks.STONE);
            Momentum.kick(player);
            var velocity = player.getDeltaMovement();
            h.assertTrue(velocity.z < -.4 && velocity.y > .5, "Lift away from wall");
            h.assertTrue(Momentum.strike(player, false) && !Momentum.strike(player, false), "One vault hit");
            player.setDeltaMovement(Vec3.ZERO);
            Momentum.kick(player);
            h.assertTrue(player.getDeltaMovement().lengthSqr() == 0, "Cannot spam against wall");

            var momentum = new Momentum();
            var tick = new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player);
            h.setBlock(new BlockPos(5, 4, 3), Blocks.STONE);
            momentum.tick(tick);
            Momentum.kick(player);
            h.assertTrue(player.getDeltaMovement().lengthSqr() == 0, "One tick is too early");
            momentum.tick(tick);
            h.setBlock(new BlockPos(5, 4, 3), Blocks.AIR);
            Momentum.kick(player);
            h.assertTrue(player.getDeltaMovement().lengthSqr() == 0, "Cannot repeat the same wall");
            h.setBlock(new BlockPos(5, 4, 3), Blocks.STONE);
            Momentum.kick(player);
            h.assertTrue(player.getDeltaMovement().z > .4, "Opposite wall ready on tick two");
            momentum.tick(tick);
            momentum.tick(tick);
            Momentum.kick(player);
            h.assertTrue(player.getDeltaMovement().z < -.4, "Third alternating kick");
            player.setDeltaMovement(Vec3.ZERO);
            for (int i=0; i<40; i++) momentum.tick(tick);
            Momentum.kick(player);
            h.assertTrue(player.getDeltaMovement().lengthSqr() == 0, "Three kicks per chain");

            float health = player.getHealth();
            player.setOnGround(true);
            player.causeFallDamage(12, 1, level.damageSources().fall());
            h.assertTrue(player.getHealth() == health, "Wall jump protects the landing after a long descent");
            player.causeFallDamage(12, 1, level.damageSources().fall());
            h.assertTrue(player.getHealth() < health, "Ordinary falls still hurt after landing");
            h.succeed();
        } finally {
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }

    // Keep the combatants out of range of players and attacks in concurrent arenas.
    @GameTest(template = "arena", batch = "scout_volley", timeoutTicks = 100)
    public static void scoutVolley(GameTestHelper h) {
        var scout = h.spawn(ModEntities.SCOUT.get(), 4, 3, 1);
        var target = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 4, 3, 9);
        for (int x = 1; x < 10; x++) for (int z = 0; z <= 10; z++)
            h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        scout.setTarget(target);
        h.assertTrue(scout.getMainHandItem().is(Arsenal.KESTREL.get()), "Scout holds repeater");
        for (var gun : java.util.List.of(Arsenal.KESTREL, Arsenal.AURORA))
            h.assertTrue(h.getLevel().getRecipeManager().byKey(gun.getId()).isPresent(), "Recipe " + gun.getId());
        h.succeedWhen(() -> h.assertTrue(target.getHealth() < target.getMaxHealth(), "Scout volley hits"));
    }

    @GameTest(template = "arena")
    public static void riftCut(GameTestHelper h) {
        var level = h.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "RiftTest"));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {}
        };
        level.addNewPlayer(player);
        player.setPos(h.absoluteVec(new Vec3(5.5, 3, 1.5)));
        player.setNoGravity(true);
        player.setYRot(0);
        player.setXRot(0);
        var open = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 5);
        var hidden = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 5, 3, 9);
        open.setNoGravity(true);
        hidden.setNoGravity(true);
        for (int y = 2; y < 7; y++) h.setBlock(new BlockPos(5,y,7), Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Design.SOLSTICE.item.get()));
        for (int i = 0; i < 4; i++) Momentum.parry(player);
        Momentum.release(player);
        h.runAfterDelay(19, () -> {
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            h.assertTrue(open.getHealth() < open.getMaxHealth(), "Rift reaches exposed enemy");
            h.assertTrue(hidden.getHealth() == hidden.getMaxHealth(), "Wall stops Rift " + hidden.getHealth());
            h.succeed();
        });
    }

    private static void check(GameTestHelper h, Design design, boolean paired, int attacks, Skill skill) {
        var stack = new ItemStack(design.item.get());
        var weapon = EpicFightCapabilities.getItemStackCapability(stack);
        // Exercise the loaded data pack and style selection with and without an offhand sword.
        var patch = new ServerPlayerPatch() {
            @Override public CapabilityItem getHoldingItemCapability(InteractionHand hand) {
                return hand == InteractionHand.MAIN_HAND || paired ? weapon : CapabilityItem.EMPTY;
            }
        };
        var recipe = h.getLevel().getRecipeManager().byKey(design.item.getId());
        h.assertTrue(recipe.isPresent() && recipe.get().getResultItem(h.getLevel().registryAccess()).is(stack.getItem()),
                design.id + " crafting output");
        h.assertTrue(weapon.getHitSound() == Sabers.CLASH.get(), design.id + " saber preset");
        h.assertTrue(weapon.getInnateSkill(patch, stack) == skill, design.id + " innate skill");
        if (design != Design.CINDERWAKE) {
            var opener = (yesman.epicfight.api.animation.types.AttackAnimation) weapon.getAutoAttackMotion(patch).get(0).get();
            h.assertTrue(opener.phases[0].preDelay > 0 && opener.phases[0].contact > opener.phases[0].preDelay,
                    "Opener leaves time for a lock before contact " + design.id + " paired=" + paired);
            for (var move : weapon.getAutoAttackMotion(patch).subList(0, attacks))
                h.assertTrue(move.get().getRegistryName().getNamespace().equals(PinnacleOfPower.MODID)
                        && move.get().getTotalTime() > .15f, "Native strike loaded for " + design.id);
        }
        h.assertTrue(weapon.getAutoAttackMotion(patch).size() == attacks + 2, design.id + " chain plus dash and aerial");
        h.assertTrue(((ParryingSkill) EpicFightSkills.PARRYING)
                .isHoldingWeaponAvailable(patch, weapon, GuardSkill.BlockType.ADVANCED_GUARD),
                design.id + " supports Parrying");
        var motions = weapon.getLivingMotionModifier(patch, InteractionHand.MAIN_HAND);
        h.assertTrue(motions.containsKey(LivingMotions.IDLE) && motions.containsKey(LivingMotions.BLOCK),
                design.id + " stance and guard");
    }
}
