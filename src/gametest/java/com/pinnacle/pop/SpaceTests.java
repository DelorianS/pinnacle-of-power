package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.compat.AdAstraCompat;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.net.ConsolePacket;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.space.Galaxy;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class SpaceTests {
    private static ServerPlayer pilot(GameTestHelper h, String name) {
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, net.minecraft.network.PacketSendListener listener) {}
        }, p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(3, 2, 3)));
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static Starship ship(GameTestHelper h) {
        Starship ship = ModEntities.STARSHIP.get().create(h.getLevel());
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(3, 2, 3));
        ship.moveTo(at.x, 200, at.z, 0, 0);
        h.getLevel().addFreshEntity(ship);
        return ship;
    }

    @GameTest(template = "arena", batch = "space")
    public static void creditLedger(GameTestHelper h) {
        var p = pilot(h, "ledger");
        h.assertTrue(Credits.add(p, 250) == 250 && !Credits.spend(p, 251) && Credits.get(p) == 250, "Overspending is refused");
        h.assertTrue(!Credits.spend(p, -5) && Credits.add(p, -5) == 0 && Credits.get(p) == 250, "Negative amounts are refused");
        h.assertTrue(!Exchange.withdraw(p, 1) && Exchange.sell(p, new ResourceLocation("iron_ingot"), 1) == 0, "The desk needs a datapad or ship");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SpaceRegistry.DATAPAD.get()));
        h.assertTrue(Exchange.withdraw(p, 2) && Credits.get(p) == 50
                && p.getInventory().countItem(SpaceRegistry.CHIP.get()) == 2, "Withdrawing chips");
        p.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        h.assertTrue(Exchange.sell(p, new ResourceLocation("diamond"), 64) == 3 && Credits.get(p) == 230
                && p.getInventory().countItem(Items.DIAMOND) == 0, "Selling takes only what is carried");
        h.assertTrue(Exchange.sell(p, new ResourceLocation("dirt"), 1) == 0, "Unlisted goods");
        h.assertTrue(Exchange.buy(p, new ResourceLocation("golden_apple"), 64) == 1 && Credits.get(p) == 110, "Buying stops at the balance");
        var respawned = pilot(h, "ledger2");
        new Credits().onClone(new PlayerEvent.Clone(respawned, p, true));
        h.assertTrue(Credits.get(respawned) == 110, "Credits survive death");
        Credits.set(p, Credits.MAX);
        h.assertTrue(Credits.add(p, 10) == 0 && Credits.get(p) == Credits.MAX, "Balance cap");
        h.assertTrue(Credits.bounty(h.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 2, 2)) == 5 && Credits.bounty(h.spawn(EntityType.COW, 2, 2, 4)) == 0, "Bounties");
        p.discard(); respawned.discard();
        h.succeed();
    }

    @GameTest(template = "arena", batch = "space")
    public static void galaxyCatalog(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var found = Galaxy.reachable(server);
        h.assertTrue(found.contains(Galaxy.world(Galaxy.HOME)), "Home is always on the map");
        h.assertTrue(Galaxy.fare(h.getLevel(), Galaxy.world(Galaxy.HOME)) == 0, "Home is free");
        if (AdAstraCompat.loaded()) {
            for (String id : new String[]{"moon", "mars", "venus", "mercury", "glacio"})
                h.assertTrue(found.contains(Galaxy.world(new ResourceLocation("ad_astra", id))), "Missing " + id);
            h.assertTrue(Galaxy.world(new ResourceLocation("ad_astra", "moon_orbit")) == null, "Orbits are folded away");
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("swplanets"))
            h.assertTrue(found.stream().filter(w -> w.dimension().getNamespace().equals("swplanets")).count() == 5, "Expansion worlds");
        var p = pilot(h, "catalog");
        var packet = new ConsolePacket(ConsolePacket.Page.MAP, 7, Galaxy.chartFor(p), Exchange.offers());
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        ConsolePacket.encode(packet, buf);
        h.assertTrue(ConsolePacket.decode(buf).equals(packet) && buf.readableBytes() == 0, "Console round trip");
        p.discard();
        h.succeed();
    }

    /** Full trip: refused when broke, charged on departure, crew still aboard, then home again for free. */
    @GameTest(template = "arena", batch = "space", timeoutTicks = 400)
    public static void starshipJump(GameTestHelper h) {
        if (!AdAstraCompat.loaded()) { h.succeed(); return; }
        var moon = new ResourceLocation("ad_astra", "moon");
        var p = pilot(h, "pilot");
        var mate = pilot(h, "mate");
        var ship = ship(h);
        h.assertTrue(p.startRiding(ship, true) && mate.startRiding(ship, true) && ship.getControllingPassenger() == p, "Boarding");
        h.assertTrue(ship.plot(p, moon) != null, "Fare required");
        Credits.set(p, 100);
        h.assertTrue(ship.plot(mate, moon) != null, "Only the pilot launches");
        h.assertTrue(ship.plot(p, new ResourceLocation("nowhere", "void")) != null, "Unknown world");
        h.assertTrue(ship.plot(p, moon) == null && ship.jumpTicks() == Starship.JUMP_TICKS && Credits.get(p) == 100, "Countdown");
        h.startSequence().thenWaitUntil(() -> {
            h.assertTrue(p.level().dimension().location().equals(moon), "Not there yet");
        }).thenExecute(() -> {
            h.assertTrue(p.getVehicle() instanceof Starship next && next != ship && ship.isRemoved(), "Pilot aboard after the jump");
            h.assertTrue(mate.getVehicle() == p.getVehicle() && mate.level() == p.level(), "Crew aboard after the jump");
            h.assertTrue(Credits.get(p) == 100 - 40 + 75, "Fare and first-visit reward");
            var level = p.serverLevel();
            h.assertTrue(level.noCollision(p.getVehicle()), "Arrives in open air");
            h.assertFalse(earth.terrarium.adastra.api.events.AdAstraEvents.OxygenTickEvent.fire(level, p), "Sealed cabin");
            h.assertFalse(earth.terrarium.adastra.api.events.AdAstraEvents.TemperatureTickEvent.fire(level, p), "Heated cabin");
            var orbit = Galaxy.boundary(level, level.getMaxBuildHeight()+32);
            h.assertTrue(orbit != null && Galaxy.isOrbit(orbit), "Moon has open space");
            var craft = ((Starship)p.getVehicle()).travel(orbit);
            h.assertTrue(craft.getY() > 48 && mate.getVehicle() == craft && p.getVehicle() == craft, "Crew in orbit");
            h.assertTrue(Galaxy.boundary(orbit,48) == level, "Re-entry targets the moon");
            var landed = craft.travel(level);
            h.assertTrue(Galaxy.boundary(level,landed.getY()) == null, "No immediate relaunch");
            var home = landed.travel(h.getLevel());
            h.assertTrue(p.getVehicle() == home && p.level() == h.getLevel() && Credits.get(p) == 135, "Home again");
            p.stopRiding();
            h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING), "Safe bail-out");
            h.assertTrue(earth.terrarium.adastra.api.events.AdAstraEvents.OxygenTickEvent.fire(h.getLevel(), p), "Protection ends outside");
            home.discard(); p.discard(); mate.discard();
        }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "space")
    public static void starshipHull(GameTestHelper h) {
        var ship = ship(h);
        ship.hurt(h.getLevel().damageSources().generic(), 10);
        h.assertTrue(ship.hull() == .6f && !ship.isRemoved(), "Hull damage");
        ship.hurt(h.getLevel().damageSources().generic(), 20);
        h.assertTrue(ship.isRemoved(), "Wrecked ship");
        h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, ship.getBoundingBox().inflate(3))
                .stream().anyMatch(i -> i.getItem().is(SpaceRegistry.STARSHIP.get())), "Wreck drops its item");
        h.succeed();
    }
}
