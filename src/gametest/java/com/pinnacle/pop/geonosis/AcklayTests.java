package com.pinnacle.pop.geonosis;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.relic.Spoils;
import com.pinnacle.pop.relic.SpoilsWire;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.pinnacle.pop.geonosis.Acklay.Move.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class AcklayTests {
    private static final AABB BOWL = new AABB(-35,70,-25,36,80,26);

    private static final class Fighter extends ServerPlayer {
        int hits;
        float damage;
        Fighter(ServerLevel level) {
            super(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Gladiator"));
            connection = new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),this) {
                @Override public void send(Packet<?> packet) {}
            };
            setGameMode(GameType.SURVIVAL);
            moveTo(17.5,73,12.5);
            level.addNewPlayer(this);
        }
        @Override public boolean hasDisconnected() { return false; }
        @Override public boolean hurt(DamageSource src, float amount) {
            // Capture every hit without vanilla's spawn protection or invulnerability frames hiding duplicates.
            if (src.getEntity() instanceof Acklay) { hits++; damage = amount; }
            return true;
        }
        void cleanup() { serverLevel().removePlayerImmediately(this, Entity.RemovalReason.DISCARDED); }
    }

    private static ServerLevel arena(GameTestHelper h) {
        var level = Galaxy.level(h.getLevel().getServer(),Geonosis.WORLD);
        for (int x=-2; x<=1; x++) for (int z=-1; z<=0; z++) level.getChunk(x,z);
        return level;
    }

    @GameTest(template="arena",batch="petranaki")
    public static void huntAndRespawn(GameTestHelper h) {
        var world = arena(h);
        var p = new Fighter(world);
        var previous = Petranaki.get(world);
        try {
            var data = new Petranaki();
            world.getDataStorage().set("pop_petranaki",data);
            long now = world.getGameTime();
            p.moveTo(0,92,-31);
            data.watch(world,now);
            h.assertTrue(world.getEntitiesOfClass(Acklay.class,BOWL).isEmpty(),"The royal box cannot start an encounter");
            p.moveTo(17.5,73,12.5);
            data.watch(world,now);
            data.watch(world,now+1);
            var beasts = world.getEntitiesOfClass(Acklay.class,BOWL);
            h.assertTrue(beasts.size() == 1,"Repeated arena scans spawn exactly one Acklay");
            var beast = beasts.get(0);
            h.assertTrue(beast.distanceToSqr(p)>=64 && beast.action()==ROAR,"The boss announces itself at a safe distance");
            beast.hurt(p.damageSources().playerAttack(p),1000);
            h.assertTrue(!beast.isAlive(),"Lethal damage ends the hunt");
            var reward=Spoils.view(p);
            h.assertTrue(reward.mode()==SpoilsWire.Mode.READY && reward.items().size()==1,"The hunter owns the scales");
            h.assertTrue(world.getEntitiesOfClass(ItemEntity.class,BOWL,item->item.getItem().is(AcklayScales.ITEM.get())).isEmpty(),
                    "No copy on the arena floor");
            h.assertTrue(Spoils.claim(p,reward.ticket()).mode()==SpoilsWire.Mode.OBTAINED,"Collect the actual table roll");
            int scales=p.getInventory().countItem(AcklayScales.ITEM.get());
            h.assertTrue(scales>=3 && scales<=5,"The actual loot table must always drop enough for Chitin Guard");
            beast.discard();
            var restored = Petranaki.load(data.save(new CompoundTag()));
            restored.watch(world,now+Petranaki.RESPAWN-1);
            h.assertTrue(world.getEntitiesOfClass(Acklay.class,BOWL).isEmpty(),"Restarting cannot bypass the cooldown");
            restored.watch(world,now+Petranaki.RESPAWN);
            h.assertTrue(world.getEntitiesOfClass(Acklay.class,BOWL).size()==1,"The arena reopens after five minutes");
        } finally {
            world.getDataStorage().set("pop_petranaki",previous);
            for (var e : world.getEntitiesOfClass(Acklay.class,BOWL)) e.discard();
            p.cleanup();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="petranaki")
    public static void dodgeAndCounter(GameTestHelper h) {
        var world = arena(h);
        var p = new Fighter(world);
        var beast = ModEntities.ACKLAY.get().create(world);
        try {
            beast.moveTo(17.5,73,8.5,0,0);
            world.addFreshEntity(beast);
            beast.face(p);
            beast.begin(RAKE);
            for (int i=0; i<RAKE.ticks-1; i++) beast.tick();
            h.assertTrue(p.hits==0 && beast.inArc(p),"A full windup precedes the sweep");
            p.moveTo(17.5,73,5);
            beast.tick();
            h.assertTrue(p.hits==0 && beast.action()==RECOVER,"Moving behind the beast evades the sweep");
            beast.face(p);
            beast.begin(RAKE);
            for (int i=0; i<RAKE.ticks; i++) beast.tick();
            h.assertTrue(p.hits==1 && p.damage==10,"The scythe strikes once in front");
            p.moveTo(17.5,74,4.5);
            beast.begin(WAVE);
            for (int i=0; i<WAVE.ticks; i++) beast.tick();
            h.assertTrue(p.hits==1,"Clear the shockwave by jumping");
            p.moveTo(17.5,73,4.5);
            beast.begin(WAVE);
            for (int i=0; i<WAVE.ticks; i++) beast.tick();
            h.assertTrue(p.hits==2 && p.damage==12,"The expanding ring hits a grounded target once");
            beast.moveTo(.5,73,12.5,180,0);
            p.moveTo(.5,73,4.5);
            beast.face(p);
            beast.begin(BRACE);
            p.moveTo(6.5,73,4.5);
            for (int i=0; i<BRACE.ticks+RUSH.ticks && beast.action()!=STUN; i++) beast.tick();
            h.assertTrue(beast.action()==STUN && p.hits==2,"A sidestep sends the locked charge into the middle execution pillar");
            float health = beast.getHealth();
            beast.hurt(p.damageSources().playerAttack(p),10);
            h.assertTrue(health-beast.getHealth()>13,"Crashing opens the armored shell");
            beast.setHealth(100);
            beast.begin(STALK);
            beast.tick();
            h.assertTrue(beast.action()==ROAR,"Half health announces the second phase");
        } finally {
            beast.discard();
            p.cleanup();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="petranaki")
    public static void pursuitAndWithdrawal(GameTestHelper h) {
        var world = arena(h);
        var p = new Fighter(world);
        var beast = ModEntities.ACKLAY.get().create(world);
        try {
            world.getChunk(0,1);
            p.moveTo(.5,73,18.5);
            beast.moveTo(-19.5,73,-9.5,0,0);
            world.addFreshEntity(beast);
            beast.face(p);
            beast.begin(ROAR);
            // A hunter walking in through the south gate must be reachable around the pillars.
            for (int i=0; i<360 && p.hits==0 && !beast.isRemoved(); i++) beast.tick();
            h.assertTrue(p.hits==1, "Pursuit from the west gate stalled at " + beast.position() + " " + beast.action());
            p.moveTo(.5,73,34);
            for (int i=0; i<300; i++) beast.tick();
            h.assertTrue(beast.isRemoved() && p.hits==1, "Leaving the sand resets an abandoned encounter");
        } finally {
            beast.discard();
            p.cleanup();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="petranaki")
    public static void permanentGuard(GameTestHelper h) {
        var world = arena(h);
        var p = new Fighter(world);
        var copy = new Fighter(world);
        try {
            var item = AcklayScales.ITEM.get();
            double base = p.getAttributeValue(Attributes.ARMOR);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item,2));
            item.use(world,p,InteractionHand.MAIN_HAND);
            h.assertTrue(!AcklayScales.hardened(p) && p.getMainHandItem().getCount()==2,"Two scales cannot pay the cost");
            h.assertTrue(Quests.view(p,false).guide().scales()==2,"Journal counts scales in inventory");
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item,4));
            var guide = Quests.view(p,false).guide();
            h.assertTrue(guide.scales()==3 && !guide.destination(Quest.CHITIN_GUARD,0).marked(),
                    "The tracker switches from the arena to the binding step");
            item.use(world,p,InteractionHand.MAIN_HAND);
            h.assertTrue(Quests.status(p,Quest.CHITIN_GUARD)==Quests.Status.READY && p.getMainHandItem().getCount()==1
                    && p.getAttributeValue(Attributes.ARMOR)==base+2,"Binding three scales pays for the upgrade and journal step");
            p.getCooldowns().removeCooldown(item);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON,120));
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,120));
            item.use(world,p,InteractionHand.MAIN_HAND);
            h.assertTrue(!p.hasEffect(MobEffects.POISON) && !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Molting purges both effects");
            h.assertTrue(p.hasEffect(MobEffects.DAMAGE_RESISTANCE) && p.getAttributeValue(Attributes.ARMOR)==base+2,
                    "Repeat hunts give temporary protection and cannot stack armor");
            AcklayScales.restore(new PlayerEvent.Clone(copy,p,true));
            AcklayScales.login(new PlayerEvent.PlayerLoggedInEvent(copy));
            h.assertTrue(AcklayScales.hardened(copy) && copy.getAttributeValue(Attributes.ARMOR)==base+2,
                    "Chitin Guard survives death and login exactly once");
        } finally {
            copy.cleanup();
            p.cleanup();
        }
        h.succeed();
    }
}
