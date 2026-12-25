package com.pinnacle.pop.kessel;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.armor.Armory;
import com.pinnacle.pop.armor.Plating;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class KesselTests {
    private static ServerPlayer player(ServerLevel level, String name) {
        var p = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean hasDisconnected() { return false; }
        };
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND), p) {
            @Override public void send(Packet<?> packet) {}
        };
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(.5,54,-46.5);
        level.addNewPlayer(p);
        return p;
    }

    @GameTest(template="arena", batch="kessel", timeoutTicks=1250)
    public static void prisonBreak(GameTestHelper h) {
        var level = Galaxy.level(h.getLevel().getServer(), Kessel.WORLD);
        h.assertTrue(level != null && Galaxy.surface(Kessel.ORBIT).equals(Kessel.WORLD)
                && Galaxy.destination(level.getServer(), Kessel.WORLD) != null, "Kessel and orbit must be charted");
        for (int x=-1; x<=0; x++) for (int z=-4; z<=4; z++) {
            level.setChunkForced(x,z,true);
            level.getChunk(x,z);
        }
        level.getDataStorage().set("pop_prison_break", new PrisonBreak());
        var p = player(level, "Rescuer");
        var partner = player(level, "Partner");
        partner.moveTo(2.5,54,-46.5);
        var face = new AABB(Kessel.FACE).inflate(9);
        // Allow forced chunks to start ticking before counting the 14 swings needed for a drop.
        final int firstShift = 480;
        h.runAfterDelay(firstShift, () -> {
            var crew = level.getEntitiesOfClass(WookieeMiner.class, face);
            h.assertTrue(crew.size()==3, "Expected three miners, got " + crew.size());
            h.assertTrue(!level.getEntitiesOfClass(ItemEntity.class,face,e -> e.getItem().is(Kessel.SPICE.get())).isEmpty(),
                    "Workers should extract raw spice from the seam. Crew ticks and vein blocks: " +
                            crew.stream().map(m -> m.tickCount + " " + level.getBlockState(m.blockPosition().north(2).above())).toList());
            var miner = crew.stream().filter(m -> m.index()==1).findFirst().orElseThrow();
            miner.mobInteract(p, InteractionHand.MAIN_HAND);
            PrisonBreak.override(p, Kessel.WEST);
            h.assertTrue(PrisonBreak.step(p)==1, "No remote relay access");
            p.moveTo(13.5,54,-30.5);
            PrisonBreak.override(p,Kessel.EAST);
            h.assertTrue(PrisonBreak.step(p)==1, "No bypassing the live relay");
            p.moveTo(-12.5,54,-30.5);
            PrisonBreak.override(p,Kessel.WEST);
            PrisonBreak.override(p,Kessel.WEST);
            h.assertTrue(PrisonBreak.step(p)==2, "Repeated west relay must not advance");
            p.moveTo(13.5,54,-30.5);
            PrisonBreak.override(p,Kessel.EAST);
            p.moveTo(.5,54,-46.5);
            miner.mobInteract(p, InteractionHand.MAIN_HAND);
            h.assertTrue(PrisonBreak.step(p)==4 && crew.stream().allMatch(WookieeMiner::free), "The entire shift must rally");
            h.assertFalse(PrisonBreak.escorting(partner), "A bystander without overrides must not join");
            h.assertTrue(!Quests.claim(p, Quest.PRISON_BREAK), "Do not pay on unlocking alone");
            if (level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL)
                h.assertTrue(level.getEntitiesOfClass(PitWarden.class,new AABB(-8,52,-22,8,60,8)).size()==2, "Both sentries respond");
            // An abandoned encounter must clean up and resume from both relay overrides.
            p.setGameMode(GameType.SPECTATOR);
            PrisonBreak.get(level).watch(level);
            h.assertTrue(PrisonBreak.step(p)==3 && crew.stream().allMatch(Entity::isRemoved), "Rally checkpoint preserved");
            p.setGameMode(GameType.SURVIVAL);
        });
        h.runAfterDelay(firstShift+27, () -> {
            var shift = level.getEntitiesOfClass(WookieeMiner.class,face);
            h.assertTrue(shift.size()==3, "A fresh crew must be available");
            var miner = shift.stream().filter(m -> m.index()==1).findFirst().orElseThrow();
            miner.mobInteract(partner, InteractionHand.MAIN_HAND);
            partner.moveTo(-12.5,54,-30.5);
            PrisonBreak.override(partner, Kessel.WEST);
            partner.moveTo(13.5,54,-30.5);
            PrisonBreak.override(partner, Kessel.EAST);
            partner.moveTo(2.5,54,-46.5);
            // Keep both players in Survival and soak the guards' fire without a scripted combat AI.
            p.setAbsorptionAmount(160);
            partner.setAbsorptionAmount(160);
            miner.mobInteract(p, InteractionHand.MAIN_HAND);
            h.assertTrue(PrisonBreak.escorting(p), "Restart escort without repeating the relays");
            h.assertTrue(PrisonBreak.escorting(partner), "A nearby rescuer with both overrides must join");
        });
        // Guide the actual mobs across chunk boundaries and up all 35 steps.
        var adit = new AABB(-9,52,-50,9,68,16);
        boolean[] fired = {false};
        for (int i=0; i<=104; i++) {
            int z=i-46;
            h.runAfterDelay(firstShift+30+5*i, () -> {
                int y = 54+Math.max(0,Math.min(35,z-11));
                p.moveTo(.5,y,z+.5);
                partner.moveTo(2.5,y,z+.5);
                if (!fired[0] && z<16) fired[0] = !level.getEntitiesOfClass(PlasmaBolt.class, adit,
                        bolt -> bolt.getOwner() instanceof PitWarden).isEmpty();
            });
        }
        h.runAfterDelay(firstShift+595, () -> {
            try {
                var remaining = level.getEntitiesOfClass(WookieeMiner.class,new AABB(-20,40,-60,20,110,80));
                h.assertTrue(Quests.status(p,Quest.PRISON_BREAK)==Quests.Status.READY,
                        "Crew did not get out. Step " + PrisonBreak.step(p) + ", positions " + remaining.stream().map(Entity::position).toList());
                h.assertTrue(remaining.isEmpty(), "Crew must depart after reaching the gate");
                if (level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL)
                    h.assertTrue(fired[0], "Wardens must fire on the escaping group");
                for (var rescuer : new ServerPlayer[]{p,partner}) {
                    h.assertTrue(Quests.claim(rescuer,Quest.PRISON_BREAK) && !Quests.claim(rescuer,Quest.PRISON_BREAK)
                            && rescuer.getInventory().countItem(Kessel.PHRIK.get()) == 4, "Exactly four Phrik once per rescuer");
                }
            } finally {
                PrisonBreak.get(level).clear();
                level.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
                level.removePlayerImmediately(partner,Entity.RemovalReason.DISCARDED);
                for (int x=-1; x<=0; x++) for (int z=-4; z<=4; z++) level.setChunkForced(x,z,false);
            }
            h.succeed();
        });
    }

    @GameTest(template="arena", batch="kessel")
    public static void plating(GameTestHelper h) {
        var level = h.getLevel();
        var p = player(level, "Smith");
        try {
            var menu = new AnvilMenu(0,p.getInventory());
            var input = new ItemStack(Items.DIAMOND_CHESTPLATE);
            input.setHoverName(Component.literal("Heirloom"));
            input.setDamageValue(11);
            input.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 3);
            menu.getSlot(0).set(input);
            menu.getSlot(1).set(new ItemStack(Kessel.PHRIK.get(),4));
            menu.createResult();
            var out = menu.getSlot(2).getItem().copy();
            h.assertTrue(!Phrik.plated(input) && Phrik.plated(out) && out.getDamageValue()==11
                    && out.getHoverName().getString().equals("Heirloom") && out.isEnchanted()
                    && menu.getCost()==1, "Anvil must preserve the stack's wear, name and enchantments");
            menu.getSlot(2).onTake(p,out);
            h.assertTrue(menu.getSlot(1).getItem().getCount()==3, "One ingot per plate");
            menu.getSlot(0).set(out.copy());
            menu.createResult();
            h.assertTrue(menu.getSlot(2).getItem().isEmpty(), "Never plate twice");
            var enemy = ModEntities.ASH.get().create(level);
            var bolt = ModEntities.BOLT.get().create(level);
            var saber = ModEntities.RETURNING_SABER.get().create(level);
            var melee = level.damageSources().mobAttack(enemy);
            p.setItemSlot(EquipmentSlot.CHEST,out);
            check(h,p,melee,92);
            check(h,p,level.damageSources().thrown(bolt,enemy),92);
            check(h,p,level.damageSources().thrown(saber,enemy),92);
            check(h,p,level.damageSources().indirectMagic(enemy,enemy),100);
            check(h,p,level.damageSources().fall(),100);
            SaberItem.toggle(enemy);
            check(h,p,melee,100);
            enemy.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            check(h,p,melee,100);
            for (var armor : new ItemStack[]{new ItemStack(Items.IRON_BOOTS),new ItemStack(Items.IRON_HELMET),new ItemStack(Items.IRON_LEGGINGS)}) {
                menu.getSlot(0).set(armor);
                menu.createResult();
                p.setItemSlot(((net.minecraft.world.item.ArmorItem)armor.getItem()).getEquipmentSlot(),menu.getSlot(2).getItem().copy());
            }
            check(h,p,level.damageSources().thrown(bolt,enemy),68);
        } finally {
            level.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }

    private static ItemStack layer(AnvilMenu menu, ItemStack armor, net.minecraft.world.item.Item material) {
        menu.getSlot(0).set(armor.copy());
        menu.getSlot(1).set(new ItemStack(material));
        menu.createResult();
        return menu.getSlot(2).getItem().copy();
    }

    @GameTest(template="arena", batch="kessel")
    public static void mixedPlating(GameTestHelper h) {
        var level = h.getLevel();
        var p = player(level,"Armorer");
        try {
            var menu = new AnvilMenu(0,p.getInventory());
            var old = new ItemStack(Items.IRON_CHESTPLATE);
            old.getOrCreateTag().putBoolean("PinnaclePhrik",true);
            var two = layer(menu,old,Armory.PLASTOID.get());
            h.assertTrue(Plating.count(old)==1 && Plating.count(two)==2,"Keep legacy Phrik in the first slot");
            h.assertTrue(layer(menu,two,Armory.PLASTOID.get()).isEmpty(),"No duplicate types");
            var full = layer(menu,two,Armory.BESKAR.get());
            h.assertTrue(Plating.count(full)==3 && menu.getCost()==3,"Beskar takes one slot and three levels");
            h.assertTrue(layer(menu,full,Armory.DURASTEEL.get()).isEmpty(),"No fourth type");
            h.assertTrue(layer(menu,new ItemStack(Items.IRON_SWORD),Armory.PLASTOID.get()).isEmpty(),"Armor only");
            p.setItemSlot(EquipmentSlot.CHEST,full);
            var damage = level.damageSources();
            var enemy = ModEntities.ASH.get().create(level);
            check(h,p,damage.thrown(ModEntities.BOLT.get().create(level),enemy),100*.92f*.95f*.93f);
            check(h,p,damage.inFire(),93);
            check(h,p,damage.magic(),100);
            check(h,p,damage.fall(),100);
            var boots = layer(menu,new ItemStack(Items.CHAINMAIL_BOOTS),Armory.CARBON_COTTON.get());
            p.setItemSlot(EquipmentSlot.FEET,layer(menu,boots,Armory.DURASTEEL.get()));
            check(h,p,damage.fall(),88);
            check(h,p,damage.freeze(),88);
            check(h,p,damage.explosion(enemy,enemy),100*.94f*.93f);
            enemy.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            check(h,p,damage.mobAttack(enemy),100*.94f*.93f);
        } finally {
            level.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="armor_market")
    public static void optionalMaterials(GameTestHelper h) {
        var registry=net.minecraftforge.registries.ForgeRegistries.ITEMS;
        for (var entry:java.util.Map.of("ad_astra:desh_plate",Plating.DURASTEEL,
                "swplanets:plastic_plate",Plating.PLASTOID,
                "star_wars_expansion:plastoid",Plating.PLASTOID,"swplanets:beskar",Plating.BESKAR,
                "star_wars_expansion:beskar_ingot",Plating.BESKAR).entrySet()) {
            var id=net.minecraft.resources.ResourceLocation.parse(entry.getKey());
            if (net.minecraftforge.fml.ModList.get().isLoaded(id.getNamespace()))
                h.assertTrue(registry.containsKey(id) && Plating.material(new ItemStack(registry.getValue(id)))==entry.getValue(),
                        "Plating alias "+id);
        }
        for (String key : java.util.List.of("star_wars_expansion:laser_projectile",
                "star_wars_expansion:enemy_laser_projectile", "swplanets:laser")) {
            var id=net.minecraft.resources.ResourceLocation.parse(key);
            if (!net.minecraftforge.fml.ModList.get().isLoaded(id.getNamespace())) continue;
            var type=net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(id);
            var tag=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                    net.minecraft.resources.ResourceLocation.parse("pinnacleofpower:blaster_bolts"));
            h.assertTrue(type!=null && type.is(tag),"Blaster compatibility "+key);
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="armor_market")
    public static void durasteelStock(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Kessel.WORLD);
        var p=player(level,"Outfitter");
        try {
            h.assertTrue(Exchange.offers(p).stream().noneMatch(o->o.item()==Armory.DURASTEEL.get()),"No early stock");
            com.pinnacle.pop.mmo.GalacticLevel.award(p,500);
            var offers=Exchange.offers(p);
            h.assertTrue(offers.stream().anyMatch(o->o.buying() && o.item()==Armory.DURASTEEL.get()),"Level five stock");
            var suit=offers.stream().map(Exchange.Offer::item).filter(i->i instanceof net.minecraft.world.item.ArmorItem a
                    && a.getMaterial().getName().equals("pinnacleofpower:durasteel")).toList();
            h.assertTrue(suit.size()==4,"All four armor slots");
            for (var item:suit) {
                var key=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item);
                h.assertTrue(level.getRecipeManager().byKey(key).isPresent(),"Craftable "+key);
            }
        } finally {
            level.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }

    private static void check(GameTestHelper h, ServerPlayer p, net.minecraft.world.damagesource.DamageSource source, float expected) {
        var hit = new LivingDamageEvent(p,source,100);
        MinecraftForge.EVENT_BUS.post(hit);
        h.assertTrue(Math.abs(hit.getAmount()-expected)<.01, source+" expected "+expected+" got "+hit.getAmount());
    }
}
