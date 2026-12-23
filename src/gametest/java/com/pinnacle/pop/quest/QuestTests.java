package com.pinnacle.pop.quest;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.armor.Vanguard;
import com.pinnacle.pop.armor.Plating;
import com.pinnacle.pop.campaigns.Briefing;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.nbt.CompoundTag;
import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.mmo.GalacticFaction;
import com.pinnacle.pop.mmo.GalacticProfile;
import com.pinnacle.pop.mmo.GalacticSpecies;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quests.Status;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.util.Reward;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class QuestTests {
    private static ServerPlayer player(GameTestHelper h, String name) {
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        }, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new Vec3(3, 2, 3)));
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static int holocrons(ServerPlayer p) { return p.getInventory().countItem(JediHolocron.ITEM.get()); }

    @GameTest(template = "arena", batch = "quests")
    public static void rewardLinksAndFonts(GameTestHelper h) {
        var wire = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var badge : Reward.values()) {
                var line = badge.line("Test", Reward.paid(250));
                wire.writeComponent(Reward.link(line, "/quests", "Open journal"));
                var received = wire.readComponent();
                h.assertTrue(received.getStyle().getClickEvent().getValue().equals("/quests")
                        && received.getStyle().getHoverEvent()!=null, "Preserve journal navigation");
                var parts = received.getSiblings();
                h.assertTrue(parts.get(0).getStyle().getFont().toString().equals("pinnacleofpower:rewards")
                        && !parts.get(1).getStyle().getFont().equals(parts.get(0).getStyle().getFont()),
                        "Only the reward mark uses the icon font");
                h.assertTrue(received.getString().contains("250") && !wire.isReadable(), "Preserve the paid amount");
            }
        } finally { wire.release(); }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void everyQuestPaysAHolocron(GameTestHelper h) {
        for (var q : Quest.values()) {
            h.assertTrue(q.holocrons >= 1 && q.need >= 1, q + " pays at least one holocron");
            h.assertTrue((q.deed == null) != (q.state == null), q + " has exactly one way to progress");
        }
        for (var line : Line.values()) h.assertTrue(!line.quests().isEmpty(), line + " has quests");
        h.assertTrue(Quest.FACE_ON_FILE.holocrons == 1 && Quest.FACE_ON_FILE.credits == 0 && Quest.FACE_ON_FILE.faction == null,
                "The default reward is one holocron and nothing else");
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void rewardsPayOnceAndSeriesPaysBonus(GameTestHelper h) {
        var p = player(h, "quest_claims");
        try {
            h.assertTrue(!Quests.claim(p, Quest.FACE_ON_FILE), "Unfinished quests pay nothing");
            GalacticProfile.selectSpecies(p, GalacticSpecies.TOGRUTA, false);
            Quests.refresh(p);
            h.assertTrue(Quests.status(p, Quest.FACE_ON_FILE) == Status.READY && holocrons(p) == 0, "Rewards wait to be claimed");
            h.assertTrue(Quests.claim(p, Quest.FACE_ON_FILE) && holocrons(p) == 1, "Claim pays one holocron");
            h.assertTrue(!Quests.claim(p, Quest.FACE_ON_FILE) && holocrons(p) == 1, "A repeated claim pays nothing");

            h.assertTrue(GalacticLevel.total(p)==40, "Same claim cannot award Galactic XP twice");
            GalacticProfile.pledge(p, GalacticFaction.JEDI_ORDER, false);
            var ship = new ItemStack(SpaceRegistry.STARSHIP.get());
            p.getInventory().add(ship);
            Quests.refresh(p);
            p.getInventory().clearOrCountMatchingItems(s -> s.is(SpaceRegistry.STARSHIP.get()), -1, p.inventoryMenu.getCraftSlots());
            Quests.refresh(p);
            h.assertTrue(Quests.status(p, Quest.SOMETHING_THAT_FLIES) == Status.READY, "Losing the ship keeps the quest finished");
            int before = holocrons(p), credits = Credits.get(p);
            Quests.claim(p, Quest.CHOOSING_SIDES);
            Quests.claim(p, Quest.SOMETHING_THAT_FLIES);
            h.assertTrue(holocrons(p) == before + 2 && Credits.get(p) == credits + 100, "Credits are paid with the holocrons");
            Quests.complete(p, Quest.HEART_OF_THE_GALAXY);
            before = holocrons(p);
            Quests.claim(p, Quest.HEART_OF_THE_GALAXY);
            h.assertTrue(holocrons(p) == before + Quest.HEART_OF_THE_GALAXY.holocrons + Line.CHAIN_CODE.bonus, "The last claim adds the series bonus");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void orderedSeriesUnlockAndDeedsCount(GameTestHelper h) {
        var p = player(h, "quest_order");
        try {
            h.assertTrue(Quests.status(p, Quest.CALL_OF_KYBER) == Status.ACTIVE, "A series opens on its first quest");
            h.assertTrue(Quests.status(p, Quest.BLADE_OF_YOUR_OWN) == Status.LOCKED, "Later quests wait");
            h.assertTrue(!Quests.complete(p, Quest.BLADE_OF_YOUR_OWN), "Locked quests can't be finished");
            Quests.complete(p, Quest.CALL_OF_KYBER);
            h.assertTrue(Quests.status(p, Quest.BLADE_OF_YOUR_OWN) == Status.ACTIVE, "Finishing opens the next before the claim");

            for (int i = 0; i < 12; i++) Quests.record(p, Deed.BATTLE_DROID);
            h.assertTrue(Quests.progress(p, Quest.SCRAP_VALUE) == 10 && Quests.status(p, Quest.SCRAP_VALUE) == Status.READY, "Kills stop at the goal");
            h.assertTrue(Quests.progress(p, Quest.SHIELD_BREAKER) == 0, "Other deeds are untouched");

            Quests.track(p, Quest.THREE_LESSONS);
            h.assertTrue(Quests.tracked(p) == null, "Locked quests can't be navigated");
            Quests.track(p, Quest.SHIELD_BREAKER);
            h.assertTrue(Quests.tracked(p) == Quest.SHIELD_BREAKER, "Open quests can");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void missingWorldHidesItsQuests(GameTestHelper h) {
        var p = player(h, "quest_worlds");
        try {
            boolean tatooine = com.pinnacle.pop.space.Galaxy.level(p.server, Quest.WRETCHED_HIVE.place.world()) != null;
            for (var q : Line.TWIN_SUNS.quests())
                h.assertTrue((Quests.status(p, q) == Status.UNAVAILABLE) != tatooine, q + " follows whether Tatooine is installed");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void journalSurvivesDeathAndTheWire(GameTestHelper h) {
        var p = player(h, "quest_saves");
        var reborn = player(h, "quest_saves_2");
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            Quests.record(p, Deed.DUELIST);
            Quests.track(p, Quest.CROSSED_BLADES);
            Quests.questClone(new PlayerEvent.Clone(reborn, p, true));
            h.assertTrue(Quests.progress(reborn, Quest.CROSSED_BLADES) == 1 && Quests.tracked(reborn) == Quest.CROSSED_BLADES, "Death keeps the journal");

            var sent = Quests.view(p, true);
            QuestPacket.View.encode(sent, buf);
            var got = QuestPacket.View.decode(buf);
            h.assertTrue(got.open() && got.tracked() == Quest.CROSSED_BLADES && Arrays.equals(sent.status(), got.status())
                    && sent.guide().equals(got.guide())
                    && Arrays.equals(sent.progress(), got.progress()) && buf.readableBytes() == 0, "Journal packet round trip");
        } finally {
            buf.release();
            p.discard();
            reborn.discard();
        }
        h.succeed();
    }

    @GameTest(template = "arena", batch = "quests")
    public static void holocronGrantsASkillPoint(GameTestHelper h) {
        var p = player(h, "quest_study");
        try {
            int before = PowerData.skillPoints(p);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JediHolocron.ITEM.get(), 2));
            JediHolocron.ITEM.get().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
            h.assertTrue(PowerData.skillPoints(p) == before + 1 && p.getMainHandItem().getCount() == 1, "One holocron becomes one point");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="quests")
    public static void vanguardProgression(GameTestHelper h) {
        var p=player(h,"vanguard_path");
        try {
            var root=PowerData.root(p);
            var story=new CompoundTag();
            story.putString("stage","HUNTER");
            story.putInt("baseline",3);
            root.put("chronicle",story);
            var ledger=new CompoundTag();
            ledger.putInt("wins",3);
            root.put("hunter_ledger",ledger);
            Quests.refresh(p);
            h.assertTrue(Quests.status(p,Quest.FIRST_POSTING)==Status.ACTIVE && Quests.status(p,Quest.FIELD_TEST)==Status.LOCKED,
                    "Old jobs don't skip career introduction");
            ledger.putInt("wins",4);
            Quests.refresh(p);
            h.assertTrue(Quests.claim(p,Quest.FIRST_POSTING) && !Quests.claim(p,Quest.FIRST_POSTING)
                    && Quests.tracked(p)==Quest.FIELD_TEST, "First claim guides the player to Patrol once");
            var boots=Vanguard.TREADS.stack();
            h.assertTrue(p.getInventory().countItem(boots.getItem())==1 && Plating.CARBON_COTTON.installed(boots),
                    "One pair of trail boots with a plate");
            var war=new CompoundTag();
            war.putInt("wins",7);
            war.putInt("best",100);
            root.put("field_campaigns",war);
            root.putBoolean("chitin_guard",true);
            Quests.refresh(p);
            h.assertTrue(Quests.status(p,Quest.BREAKTHROUGH)==Status.ACTIVE
                    && Quests.status(p,Quest.IRON_LEGACY)==Status.LOCKED,"Old wins count, unknown tier does not");
            war.putInt("best_ASSAULT",60);
            var spirit=new CompoundTag();
            root.put("mandalore",spirit);
            for (int i=0;i<=4;i++) {
                spirit.putInt("step",i);
                Quests.refresh(p);
                var to=QuestGuide.read(p).destination(Quest.IRON_LEGACY,Quests.progress(p,Quest.IRON_LEGACY));
                h.assertTrue(to.site().equals(com.pinnacle.pop.mandalore.Mandalore.seal(i).name()),"Track ritual "+i);
            }
            spirit.putInt("wins",1);
            war.putInt("best_SIEGE",85);
            Quests.refresh(p);
            h.assertTrue(Quests.progress(p,Quest.SPEARHEAD)==85 && !Quests.claim(p,Quest.SPEARHEAD),"A rank is short of the crown");
            war.putInt("best_SIEGE",90);
            Quests.refresh(p);
            Quests.track(p,Quest.SCRAP_VALUE);
            h.assertTrue(Quests.claim(p,Quest.SPEARHEAD) && Quests.tracked(p)==Quest.SCRAP_VALUE,
                    "S rank pays without replacing an existing pin");
            for (var q:Route.GEAR.beats) h.assertTrue(Vanguard.reward(q)!=null,"Every step previews its reward");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="quests")
    public static void vanguardRally(GameTestHelper h) {
        var p=player(h,"vanguard_set");
        try {
            var story=new CompoundTag();
            story.putString("stage","WITCH");
            PowerData.root(p).put("chronicle",story);
            h.assertTrue(Briefing.contract(p)==Briefing.Contract.LOCKED,"No contracts before rites");
            story.putBoolean("sorcery",true);
            Quests.refresh(p);
            h.assertTrue(Briefing.contract(p)==Briefing.Contract.FREE && Quests.status(p,Quest.FIRST_POSTING)==Status.READY,
                    "Witch may take either contract after binding");
            for (var gear:java.util.List.of(Vanguard.SPURS,Vanguard.CROWN)) {
                var item=gear.stack();
                h.assertTrue(Plating.count(item)==2 && item.isEnchanted(),"Mythic leaves a custom slot");
                p.setItemSlot(gear.slot.getSlot(),item);
            }
            h.assertTrue(Vanguard.equipped(p)==4,"Two mythic pieces reach full set with chest slot free");
            p.setHealth(10);
            var attack=h.getLevel().damageSources().playerAttack(p);
            h.spawnWithNoFreeWill(EntityType.COW,3,2,6).hurt(attack,200);
            h.assertFalse(p.hasEffect(MobEffects.MOVEMENT_SPEED),"Passive mobs do not trigger rally");
            h.spawnWithNoFreeWill(EntityType.HUSK,3,2,7).hurt(attack,200);
            h.assertTrue(p.hasEffect(MobEffects.MOVEMENT_SPEED) && p.hasEffect(MobEffects.ABSORPTION)
                    && p.getHealth()==12,"Hostile kill grants stacked set rewards");
            h.spawnWithNoFreeWill(EntityType.HUSK,3,2,8).hurt(attack,200);
            h.assertTrue(p.getHealth()==12,"No double heal in cooldown");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena", batch="quests")
    public static void issuedWeapons(GameTestHelper h) {
        var p=player(h,"q_arsenal");
        var copy=player(h,"q_arsenal_copy");
        var wire=new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var cache:WeaponCache.values()) {
                var item=cache.stack();
                h.assertTrue(Route.WEAPONS.beats.contains(cache.quest) && WeaponCache.forQuest(cache.quest)==cache
                        && !item.isEmpty() && WeaponCache.read(item.copy())==cache, "Named item "+cache);
                if (!cache.optional.isEmpty()) {
                    var id=net.minecraft.resources.ResourceLocation.parse(cache.optional);
                    if (net.minecraftforge.fml.ModList.get().isLoaded(id.getNamespace()))
                        h.assertTrue(id.equals(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item.getItem())),
                                "Optional weapon "+id);
                }
            }
            for (var art:Technique.values()) h.assertTrue(Route.ARTS.beats.contains(art.quest)
                    && Technique.forQuest(art.quest)==art, "Ability entry "+art);
            var first=Quest.FIRST_POSTING;
            h.assertTrue(!Technique.equip(p,first) && !Technique.activate(p) && !WeaponCache.issue(p,first,false),
                    "Unclaimed quests cannot be used");
            h.assertTrue(Quests.complete(p,first) && Quests.claim(p,first) && Quests.view(p,false).pending(first),
                    "Claim opens the cache");
            Credits.set(p,1000);
            h.assertTrue(!WeaponCache.issue(p,first,true) && WeaponCache.issue(p,first,false)
                    && !WeaponCache.issue(p,first,false) && Credits.get(p)==1000, "One free copy, never a surprise charge");
            h.assertTrue(WeaponCache.issue(p,first,true) && Credits.get(p)==750, "Pay for a replacement");
            for (int i=0;i<36;i++) p.getInventory().setItem(i,new ItemStack(net.minecraft.world.item.Items.STONE));
            h.assertTrue(!WeaponCache.issue(p,first,true) && Credits.get(p)==750,"Full inventory keeps credits");
            p.getInventory().clearContent();
            h.assertTrue(Technique.equip(p,first) && Technique.activate(p) && !Technique.activate(p)
                    && p.hasEffect(MobEffects.MOVEMENT_SPEED), "Cast once");
            var speed=p.getEffect(MobEffects.MOVEMENT_SPEED);
            h.assertTrue(!speed.isVisible() && speed.showIcon() && speed.getDuration()==80 && speed.getAmplifier()==2,
                    "Breakaway keeps its duration, strength and status icon without potion particles");
            h.assertTrue(Quests.complete(p,Quest.FIELD_TEST) && Quests.claim(p,Quest.FIELD_TEST)
                    && Technique.equip(p,Quest.FIELD_TEST), "Equip a different ability");
            p.setHealth(10);
            h.assertTrue(!Technique.activate(p) && p.getHealth()==10, "Swapping cannot skip recovery");
            Quests.questClone(new PlayerEvent.Clone(copy,p,true));
            QuestPacket.View.encode(Quests.view(copy,true),wire);
            var got=QuestPacket.View.decode(wire);
            h.assertTrue(got.art()==Technique.TRIAGE && !got.pending(first) && got.pending(Quest.FIELD_TEST)
                    && got.readyAt()==p.level().getGameTime()+240 && !wire.isReadable(), "Death and sync keep loadout");
        } finally { wire.release(); p.discard(); copy.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="quests")
    public static void fieldMedicineAndMelee(GameTestHelper h) {
        var p=player(h,"q_field_medic");
        try {
            for (var quest:java.util.List.of(Quest.FIRST_POSTING,Quest.FIELD_TEST)) {
                Quests.complete(p,quest);
                Quests.claim(p,quest);
            }
            h.assertTrue(Technique.equip(p,Quest.FIELD_TEST) && !Technique.activate(p) && Technique.ready(p)==0,
                    "Do not waste recovery at full health");
            p.setHealth(10);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON,60));
            h.assertTrue(Technique.activate(p) && !p.hasEffect(MobEffects.POISON) && p.getHealth()==16,
                    "Field Dressing heals and cleanses");
            var enemy=h.spawnWithNoFreeWill(EntityType.HUSK,4,2,3);
            var hit=new net.minecraftforge.event.entity.living.LivingDamageEvent(enemy,p.damageSources().playerAttack(p),5);
            p.setItemInHand(InteractionHand.MAIN_HAND,WeaponCache.KNIFE.stack());
            WeaponCache.cut(hit);
            h.assertTrue(hit.getAmount()==8,"Opening cut");
            enemy.setHealth(5);
            WeaponCache.cut(hit);
            h.assertTrue(hit.getAmount()==8,"Opening cut requires full health");
            p.setItemInHand(InteractionHand.MAIN_HAND,WeaponCache.STAFF.stack());
            WeaponCache.cut(hit);
            h.assertTrue(enemy.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Staff concussion");
            p.setItemInHand(InteractionHand.MAIN_HAND,WeaponCache.DARK.stack());
            WeaponCache.cut(hit);
            h.assertTrue(hit.getAmount()==12,"Lit saber execute");
            com.pinnacle.pop.item.SaberItem.toggle(p);
            WeaponCache.cut(hit);
            h.assertTrue(hit.getAmount()==12,"Unlit saber gives no execute");
            p.setItemInHand(InteractionHand.MAIN_HAND,WeaponCache.LIGHT.stack());
            PowerData.addMana(p,-30);
            float before=PowerData.mana(p);
            WeaponCache.cut(hit);
            WeaponCache.cut(hit);
            h.assertTrue(PowerData.mana(p)==before+3,"Mana reward once per second");
            var gun=WeaponCache.RIFLE.stack();
            p.setItemInHand(InteractionHand.MAIN_HAND,gun);
            gun.use(h.getLevel(),p,InteractionHand.MAIN_HAND);
            h.assertTrue(com.pinnacle.pop.item.BlasterItem.heat(gun,h.getLevel())==14,"Picket Line cooling");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="quests")
    public static void linkedPlates(GameTestHelper h) {
        var p=player(h,"q_links");
        try {
            var menu=new net.minecraft.world.inventory.AnvilMenu(0,p.getInventory());
            java.util.function.BiFunction<ItemStack,net.minecraft.world.item.Item,ItemStack> fit=(armor,material)->{
                menu.getSlot(0).set(armor.copy());
                menu.getSlot(1).set(new ItemStack(material));
                menu.createResult();
                return menu.getSlot(2).getItem().copy();
            };
            var original=Vanguard.TREADS.stack();
            var relay=fit.apply(original,com.pinnacle.pop.armor.Armory.PLASTOID.get());
            var both=fit.apply(relay,com.pinnacle.pop.armor.Armory.BESKAR.get());
            var medic=fit.apply(Vanguard.SHELL.stack(),com.pinnacle.pop.kessel.Kessel.PHRIK.get());
            var shard=net.minecraft.world.item.Items.AMETHYST_SHARD;
            var stripped=fit.apply(both,shard);
            h.assertTrue(menu.getCost()==1 && ItemStack.matches(stripped,relay)
                    && ItemStack.matches(fit.apply(stripped,shard),original) && fit.apply(original,shard).isEmpty(),
                    "Strip last added plate, keeping name, original plates and enchantments");
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,both);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,medic);
            Quests.complete(p,Quest.FIRST_POSTING);
            Quests.claim(p,Quest.FIRST_POSTING);
            p.setHealth(10);
            h.assertTrue(Technique.equip(p,Quest.FIRST_POSTING) && Technique.activate(p) && p.getHealth()==12
                    && p.getAbsorptionAmount()==4 && Technique.ready(p)==p.level().getGameTime()+216,
                    "Relay, Medic and Guard work on the same cast");
        } finally { p.discard(); }
        h.succeed();
    }

    private static boolean castEarned(ServerPlayer p,Technique art) {
        // Simulate a returning player who completed this quest before field abilities existed.
        var data=Quests.data(p);
        var claimed=new CompoundTag();
        claimed.putBoolean(art.quest.name(),true);
        data.put("claimed",claimed);
        data.remove("fieldArtReady");
        return Technique.equip(p,art.quest) && Technique.activate(p);
    }

    @GameTest(template="arena",batch="field_abilities")
    public static void veteransKeepTheirUnlocks(GameTestHelper h) {
        var p=player(h,"q_veteran");
        var other=player(h,"q_neutral");
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND,WeaponCache.GUILD.stack());
            h.assertTrue(castEarned(p,Technique.VEIL),"Unlock Ghost Walk");
            // The entity visibility flag refreshes on the next effects tick.
            h.assertTrue(p.hasEffect(MobEffects.INVISIBILITY),"Ghost Walk grants invisibility");
            h.assertTrue(p.hasEffect(MobEffects.SLOW_FALLING),"Dead Letter grants slow falling");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            p.removeAllEffects();
            p.setSecondsOnFire(3);
            h.assertTrue(castEarned(p,Technique.SHELTER) && !p.isOnFire() && p.hasEffect(MobEffects.FIRE_RESISTANCE)
                    && !other.hasEffect(MobEffects.FIRE_RESISTANCE),"Shelter protects the caster, not strangers");
            p.removeAllEffects();
            var enemy=h.spawnWithNoFreeWill(EntityType.HUSK,4,2,3);
            float before=enemy.getHealth();
            p.setHealth(10);
            h.assertTrue(castEarned(p,Technique.TRACE) && enemy.hasEffect(MobEffects.GLOWING)
                    && !other.hasEffect(MobEffects.GLOWING),"Echo Sweep only marks hostiles");
            h.assertTrue(!enemy.getEffect(MobEffects.GLOWING).isVisible()
                    && !enemy.getEffect(MobEffects.MOVEMENT_SLOWDOWN).isVisible(),"No potion particles on scanned targets");
            h.assertTrue(castEarned(p,Technique.DRAIN) && p.getHealth()==12 && enemy.getHealth()==before-4
                    && other.getHealth()==other.getMaxHealth(),"Hollow Grasp heals for hits on hostiles");
            h.assertTrue(castEarned(p,Technique.STAND) && p.hasEffect(MobEffects.DAMAGE_RESISTANCE),
                    "Stand grants resistance");
            h.assertTrue(castEarned(p,Technique.FOCUS) && p.hasEffect(MobEffects.REGENERATION),
                    "Second Wind grants regeneration");
            other.setHealth(8);
            h.assertTrue(castEarned(p,Technique.SIGNAL) && p.getHealth()==18 && other.getHealth()==8,
                    "Rally heals the caster and excludes strangers");
        } finally { p.discard(); other.discard(); }
        h.succeed();
    }
}
