package com.pinnacle.pop.relic;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.exile.BaneRelics;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static com.pinnacle.pop.relic.SpoilsWire.Mode.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class RelicTests {
    private static final class Hunter extends ServerPlayer implements AutoCloseable {
        Hunter(ServerLevel level) {
            super(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Wayfarer"));
            connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),this) {
                @Override public void send(Packet<?> packet) {}
            };
            setGameMode(GameType.SURVIVAL);
            level.addNewPlayer(this);
        }
        @Override public boolean hasDisconnected() { return false; }
        @Override public void close() { serverLevel().removePlayerImmediately(this, Entity.RemovalReason.DISCARDED); }
    }

    private static void wire(GameTestHelper h,SpoilsWire.Page page) {
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try {
            page.encode(b);
            var copy=SpoilsWire.Page.decode(b);
            h.assertTrue(!b.isReadable() && copy.mode()==page.mode() && copy.ticket()==page.ticket()
                    && copy.found()==page.found() && copy.pending()==page.pending() && copy.items().size()==page.items().size(),
                    "Cache header round trip");
            for (int i=0;i<copy.items().size();i++) h.assertTrue(ItemStack.matches(copy.items().get(i),page.items().get(i)),
                    "Quantity and provenance survive the wire");
        } finally { b.release(); }
    }

    @GameTest(template="arena",batch="relics")
    public static void sealedSpoils(GameTestHelper h) {
        var l=h.getLevel();
        try (var p=new Hunter(l);var other=new Hunter(l)) {
            var drops=new ArrayList<ItemEntity>();
            var bane=ModEntities.BANE_SPIRIT.get().create(l);
            var mando=ModEntities.MANDALORE_SPIRIT.get().create(l);
            for (var item:List.of(BaneRelics.HOLOCRON.get(),BaneRelics.ESSENCE.get(),BaneRelics.HELMET.get(),
                    Arsenal.LAST_WORD.get(),Items.STICK)) drops.add(new ItemEntity(l,0,0,0,new ItemStack(item)));
            wire(h,Spoils.seal(p,bane,drops));
            var a=Spoils.view(p);
            h.assertTrue(a.mode()==READY && a.items().size()==3 && drops.size()==2,"Capture only the matching rolls");
            String stamp=Relic.lineage(a.items().get(0));
            h.assertTrue(stamp.startsWith("#") && stamp.endsWith("Wayfarer"),"Provenance on armor");
            Spoils.seal(p,mando,drops);
            h.assertTrue(drops.size()==1 && drops.get(0).getItem().is(Items.STICK),"Third-party drops stay tangible");
            h.assertTrue(Spoils.claim(other,a.ticket())==null && Spoils.claim(p,0)==null,"No cross-player claims or zero token");
            for (int i=0;i<35;i++) p.getInventory().items.set(i,new ItemStack(Items.COBBLESTONE,64));
            var full=Spoils.claim(p,a.ticket());
            h.assertTrue(full.mode()==FULL && full.pending()==2 && p.getInventory().items.get(35).isEmpty(),"No partial handover");
            wire(h,full);
            var save=new CompoundTag();
            p.saveWithoutId(save);
            PowerData.root(p).remove("boss_spoils");
            p.load(save);
            Spoils.copy(new PlayerEvent.Clone(other,p,true));
            h.assertTrue(Spoils.view(other).ticket()==a.ticket(),"Unopened roll survives reload and death");
            other.getInventory().clearContent();
            var receipt=Spoils.claim(other,a.ticket());
            wire(h,receipt);
            h.assertTrue(receipt.mode()==OBTAINED && receipt.pending()==1 && !Relic.HELM.known(receipt.found())
                    && Relic.HELM.known(Spoils.view(other).found()),"First find registered only after claiming");
            h.assertTrue(Spoils.claim(other,a.ticket())==null && other.getInventory().countItem(BaneRelics.HELMET.get())==1,
                    "Replaying a claim cannot consume the next bundle");
            var gun=Spoils.view(other);
            h.assertTrue(gun.items().get(0).is(Arsenal.LAST_WORD.get()) && !Relic.lineage(gun.items().get(0)).isEmpty(),
                    "Only Mandalore awards a numbered pistol");
            Spoils.claim(other,gun.ticket());
            wire(h,Spoils.view(other));
            h.assertTrue(Spoils.view(other).mode()==COLLECTION && Integer.bitCount(Spoils.view(other).found())==4,
                    "Empty queue opens the permanent collection");
            drops.add(new ItemEntity(l,0,0,0,new ItemStack(BaneRelics.HELMET.get())));
            Spoils.seal(other,bane,drops);
            var again=Spoils.view(other);
            h.assertTrue(!stamp.equals(Relic.lineage(again.items().get(0))) && Relic.HELM.known(again.found()),
                    "Duplicates get a different world serial and no first-find badge");
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="relics")
    public static void pistolOdds(GameTestHelper h) {
        var l=h.getLevel();
        try (var p=new Hunter(l)) {
            var spirit=ModEntities.MANDALORE_SPIRIT.get().create(l);
            var table=l.getServer().getLootData().getLootTable(spirit.getLootTable());
            var params=new LootParams.Builder(l).withParameter(LootContextParams.THIS_ENTITY,spirit)
                    .withParameter(LootContextParams.DAMAGE_SOURCE,p.damageSources().playerAttack(p))
                    .withParameter(LootContextParams.ORIGIN,spirit.position()).create(LootContextParamSets.ENTITY);
            int pistols=0;
            var random=RandomSource.create(2879);
            for (int i=0;i<10000;i++) for (var stack:table.getRandomItems(params,random.nextLong()))
                if (stack.is(Arsenal.LAST_WORD.get())) pistols+=stack.getCount();
            h.assertTrue(Math.abs(pistols-600)<100,"Six percent from the real table. Got "+pistols);
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="relics")
    public static void ruleOfTwo(GameTestHelper h) {
        var l=h.getLevel();
        var foe=h.spawnWithNoFreeWill(EntityType.ZOMBIE,5,4,6);
        var decoy=h.spawnWithNoFreeWill(EntityType.ZOMBIE,4,4,6);
        try (var p=new Hunter(l)) {
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(BaneRelics.HELMET.get()));
            p.moveTo(foe.position().add(0,0,-5));
            p.setHealth(10);
            var src=p.damageSources().playerAttack(p);
            foe.hurt(src,2);
            p.moveTo(foe.position().add(0,0,-2));
            decoy.hurt(src,2);
            h.assertTrue(p.getHealth()==10,"Wrong opponent cannot trigger the drain");
            foe.invulnerableTime=0;
            float before=foe.getHealth();
            foe.hurt(src,2);
            h.assertTrue(p.getHealth()==16 && before-foe.getHealth()>=8 && p.getCooldowns().isOnCooldown(BaneRelics.HELMET.get()),
                    "Closing on the marked rival drains life once");
        } finally { foe.discard(); decoy.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="relics")
    public static void veilStep(GameTestHelper h) {
        var l=h.getLevel();
        var foe=h.spawnWithNoFreeWill(EntityType.ZOMBIE,4,4,5);
        var floor=foe.blockPosition().offset(0,-1,2);
        var prior=l.getBlockState(floor);
        try (var p=new Hunter(l);var copy=new Hunter(l)) {
            p.moveTo(foe.getX(),foe.getY(),foe.getZ()-4,0,0);
            // The hunter looks south. A north-facing rival presents its back to the platform two blocks south.
            foe.setYRot(180);
            l.setBlock(floor,Blocks.AIR.defaultBlockState(),18);
            h.assertFalse(RelicArts.step(p),"Holocron required");
            RelicArts.study(p);
            RelicArts.clone(new PlayerEvent.Clone(copy,p,true));
            h.assertTrue(RelicArts.learned(copy),"The lesson survives death");
            var dark=new ItemStack(BaneRelics.ESSENCE.get(),2);
            p.setItemInHand(InteractionHand.MAIN_HAND,dark);
            p.setShiftKeyDown(true);
            p.setYRot(180);
            dark.use(l,p,InteractionHand.MAIN_HAND);
            h.assertTrue(dark.getCount()==2,"No cost for an invalid target");
            p.setYRot(0);
            dark.use(l,p,InteractionHand.MAIN_HAND);
            h.assertTrue(dark.getCount()==2,"Do not teleport over a drop");
            l.setBlock(floor,Blocks.STONE.defaultBlockState(),18);
            dark.use(l,p,InteractionHand.MAIN_HAND);
            h.assertTrue(p.getZ()>foe.getZ() && dark.getCount()==1,"Step reaches safe ground behind the target at "+floor+" from "+p.position());
            p.setShiftKeyDown(false);
            p.getCooldowns().removeCooldown(BaneRelics.ESSENCE.get());
            foe.setTarget(p);
            dark.use(l,p,InteractionHand.MAIN_HAND);
            h.assertTrue(p.hasEffect(MobEffects.INVISIBILITY) && foe.getTarget()==null && dark.isEmpty(),"Vanish breaks pursuit");
        } finally { l.setBlock(floor,prior,18); foe.discard(); }
        h.succeed();
    }
}
