package com.pinnacle.pop;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.bespin.CloudCity;
import com.pinnacle.pop.compat.AdAstraCompat;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.naboo.NabooColumn;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.life.Population;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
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
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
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
        return pilot(h,name,packet -> {});
    }

    private static ServerPlayer pilot(GameTestHelper h, String name, java.util.function.Consumer<Packet<?>> sink) {
        var p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.connection = new ServerGamePacketListenerImpl(p.server, new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, net.minecraft.network.PacketSendListener listener) { sink.accept(packet); }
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
    public static void galacticExchange(GameTestHelper h) {
        var p = pilot(h, "outfitter");
        try {
            var rifle = com.pinnacle.pop.registry.Arsenal.E11_BLASTER;
            var salvage = com.pinnacle.pop.armor.Armory.PLASTOID;
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SpaceRegistry.DATAPAD.get()));
            Credits.set(p, 920);
            h.assertTrue(Exchange.buy(p, rifle.getId(), 1)==0, "Cannot overdraw for imports");
            p.getInventory().add(new ItemStack(salvage.get(), 2));
            p.getInventory().add(new ItemStack(salvage.get()).setHoverName(net.minecraft.network.chat.Component.literal("Keep")));
            h.assertTrue(Exchange.sell(p, salvage.getId(), 64)==2 && Credits.get(p)==956
                    && p.getInventory().countItem(salvage.get())==1, "Keep named salvage");
            h.assertTrue(Exchange.buy(p, rifle.getId(), 64)==1 && Credits.get(p)==6
                    && p.getInventory().countItem(rifle.get())==1, "Deliver the real rifle at the listed price");
        } finally {
            p.discard();
        }
        h.succeed();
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

    @GameTest(template = "arena", batch = "residents")
    public static void marketBroker(GameTestHelper h) {
        var p = pilot(h, "customer");
        var broker = h.spawn(Species.ORRI_BROKER.type(), 3, 2, 4);
        h.assertTrue(!Exchange.canUse(p), "A nearby broker needs a greeting");
        broker.interact(p, InteractionHand.MAIN_HAND);
        h.assertTrue(Exchange.canUse(p), "Face to face exchange");
        Credits.set(p, 200);
        h.assertTrue(Exchange.withdraw(p,1) && Credits.get(p)==100, "Broker processes credits");
        broker.moveTo(p.getX()+10, p.getY(), p.getZ());
        h.assertTrue(!Exchange.canUse(p), "Exchange ends when out of reach");
        broker.discard();
        p.discard();
        h.succeed();
    }

    @GameTest(template = "arena", batch = "wildlife", timeoutTicks = 600)
    public static void nativeHabitats(GameTestHelper h) {
        var server = h.getLevel().getServer();
        h.assertTrue(Species.HABITATS.size()==10, "Five expansion worlds and five Ad Astra surfaces");
        var missing = new java.util.ArrayList<String>();
        for (var entry : Species.HABITATS.entrySet()) {
            var id = new ResourceLocation(entry.getKey());
            if (!net.minecraftforge.fml.ModList.get().isLoaded(id.getNamespace())) continue;
            var level = Galaxy.level(server,id);
            var kind = entry.getValue();
            h.assertTrue(level!=null && !Galaxy.isOrbit(level) && !kind.citizen(), "Surface habitat "+id);
            boolean found=false;
            var surfaces = new java.util.HashSet<String>();
            for (int offset : new int[]{0,48,96}) {
                level.getChunk(offset>>4,offset>>4);
                for (int x=offset+3; x<offset+13 && !found; x++) for (int z=offset+3; z<offset+13 && !found; z++) {
                    var pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x,0,z));
                    var mob = Population.place(level,pos,kind);
                    if (mob == null) {
                        surfaces.add(level.getBlockState(pos.below())+" / "+level.getBlockState(pos));
                        continue;
                    }
                    h.assertTrue(mob.kind==kind && mob.isAddedToWorld() && mob.blockPosition().equals(pos),
                            "Native created on "+id);
                    mob.discard();
                    found=true;
                }
                if (found) break;
            }
            if (!found) missing.add(id+" "+surfaces);
        }
        h.assertTrue(missing.isEmpty(),"No valid ground on "+missing);
        h.succeed();
    }

    // Board through the pad, wait for the moving car to dock, then check the actual dismount.
    private static void ride(GameTestHelper h, ServerPlayer player, Runnable cleanup, int... stops) {
        var level = player.serverLevel();
        // These synthetic pilots do not send client tracking updates after flight.
        var shaft = player.chunkPosition();
        boolean forced = level.setChunkForced(shaft.x, shaft.z, true);
        var sequence = h.startSequence().thenWaitUntil(() ->
                h.assertTrue(level.isPositionEntityTicking(shaft.getWorldPosition()), "Load lift shaft " + shaft));
        for (int expected : stops) {
            sequence.thenExecute(() -> {
                var pad = player.blockPosition().below();
                player.setShiftKeyDown(level.dimension().location().equals(Bespin.WORLD) && expected < player.getBlockY());
                var hit = new net.minecraft.world.phys.BlockHitResult(pad.getCenter(), net.minecraft.core.Direction.UP, pad, false);
                level.getBlockState(pad).use(level, player, InteractionHand.MAIN_HAND, hit);
                player.setShiftKeyDown(false);
                h.assertTrue(player.getVehicle() instanceof com.pinnacle.pop.city.LiftCar, "Board lift at " + pad);
            }).thenWaitUntil(() -> h.assertFalse(player.isPassenger(), "Ride to " + expected + " from " + player.blockPosition() + " via " + player.getVehicle()))
              .thenExecute(() -> h.assertTrue(player.getBlockY() == expected && level.noCollision(player),
                      "Clear lift stop at " + expected + ", got " + player.blockPosition()));
        }
        sequence.thenExecute(() -> {
            if (forced) level.setChunkForced(shaft.x, shaft.z, false);
            cleanup.run();
        }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "capital", timeoutTicks = 950)
    public static void coruscant(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = Galaxy.level(server, Coruscant.CITY);
        var orbit = Galaxy.level(server, Coruscant.ORBIT);
        h.assertTrue(level != null && orbit != null && Galaxy.boundary(level,352)==orbit
                && Galaxy.boundary(orbit,48)==level, "Surface and orbit form a round trip");
        h.assertTrue(Galaxy.reachable(server).contains(Galaxy.world(Coruscant.CITY))
                && Galaxy.world(Coruscant.ORBIT)==null, "Single destination on map");
        var corrections = new java.util.ArrayList<ClientboundMoveVehiclePacket>();
        var player = pilot(h, "capital", packet -> {
            if (packet instanceof ClientboundMoveVehiclePacket correction) corrections.add(correction);
        });
        var shuttle = ship(h);
        var departed = ModEntities.STARSHIP.get().create(h.getLevel());
        departed.moveTo(5540,232,-3240,0,0);
        var stale = new ServerboundMoveVehiclePacket(departed);
        player.startRiding(shuttle,true);
        var arrival = shuttle.travel(level);
        h.assertTrue(player.getVehicle()==arrival && arrival.inbound(arrival.blockPosition().below(46))
                && level.noCollision(arrival), "Flight arrives above the port");
        // An old-world backlog must produce one correction and no collision sweep,
        // even before the listener's next tick has recorded the new vehicle.
        var start = arrival.position();
        corrections.clear();
        for (int i=0; i<64; i++) player.connection.handleMoveVehicle(stale);
        h.assertTrue(arrival.position().equals(start) && corrections.size()==1
                && corrections.get(0).getX()==start.x && corrections.get(0).getZ()==start.z,
                "Stale flight updates corrected once at the new port");
        player.connection.tick();
        departed.moveTo(start.x+1,start.y,start.z,0,0);
        player.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(departed));
        h.assertTrue(arrival.getX()==start.x+1, "Normal flight resumes after a correction");
        var gen = level.getChunkSource().getGenerator();
        var height = Heightmap.Types.WORLD_SURFACE;
        for (int x : new int[]{-96,-16,0,96,172,192,212,336}) {
            level.getChunk(x >> 4,0);
            int top = level.getHeight(height,x,0);
            int base = gen.getBaseHeight(x,0,height,level,level.getChunkSource().randomState());
            h.assertTrue(top == base, "Consistent surface for distant and live chunks at " + x + ": " + top + "/" + base);
            if (x==96) h.assertTrue(top==85,"Open landing deck");
            if (x==192) h.assertTrue(top>250,"Temple spire");
            if (x==0) h.assertTrue(top>140 && top<150,"Senate dome");
        }
        for (int x = 6; x < 186; x++) {
            var feet = new BlockPos(x,85,0);
            h.assertTrue(!level.isEmptyBlock(feet.below()) && level.isEmptyBlock(feet)
                    && level.isEmptyBlock(feet.above()), "Walkable ceremonial axis at " + x);
        }
        for (int z = 0; z <= 154; z++) {
            var blocks = gen.getBaseColumn(96,z,level,level.getChunkSource().randomState());
            h.assertTrue(!blocks.getBlock(84).isAir() && blocks.getBlock(85).isAir()
                    && blocks.getBlock(86).isAir(), "Port to financial district on foot at " + z);
        }
        for(int side : new int[]{-1,1}) for(int wing : new int[]{-1,1}) {
            var lantern=gen.getBaseColumn(96+2*side,35*wing,level,level.getChunkSource().randomState());
            h.assertTrue(lantern.getBlock(90).is(net.minecraft.world.level.block.Blocks.LANTERN),"Suspended market lighting");
            for(int bay=37;bay<=51;bay+=7) {
                var stall=gen.getBaseColumn(96+9*side,bay*wing,level,level.getChunkSource().randomState());
                var vendor=gen.getBaseColumn(96+11*side,bay*wing,level,level.getChunkSource().randomState());
                h.assertTrue(!stall.getBlock(86).isAir() && !stall.getBlock(90).isAir(),"Stocked and covered stall");
                h.assertTrue(vendor.getBlock(85).isAir() && vendor.getBlock(86).isAir(),"Clear vendor space");
            }
        }
        var up = arrival.travel(orbit);
        h.assertTrue(up == player.getVehicle() && orbit.noCollision(up), "Climb to orbit");
        var back = up.travel(level);
        h.assertTrue(back == player.getVehicle() && level.noCollision(back), "Clear re-entry");
        player.stopRiding();
        player.connection.teleport(96.5,85,26.5,0,0);
        ride(h, player, () -> {
            player.startRiding(back,true);
            back.travel(h.getLevel()).discard();
            player.discard();
        }, -14, -57, 85);
    }

    @GameTest(template = "arena", batch = "capital", timeoutTicks = 950)
    public static void coruscantPortal(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = Galaxy.level(server, Coruscant.CITY);
        h.assertTrue(level != null, "Coruscant level exists");
        var gen = level.getChunkSource().getGenerator();
        var rand = level.getChunkSource().randomState();
        var height = Heightmap.Types.WORLD_SURFACE;

        // 1. Center of open shaft (96, -240): open drop down to the glowing floor at Y=-58
        int cx = Coruscant.PORTAL.getX(), cz = Coruscant.PORTAL.getZ();
        level.getChunk(cx >> 4, cz >> 4);
        // A fleet test can install the raised starport at Y=148. Check the actual drop from the rim.
        int centerBase = gen.getBaseHeight(cx, cz, height, level, rand);
        h.assertTrue(centerBase == -57 && !level.getBlockState(new BlockPos(cx, -58, cz)).isAir(),
                "Portal floor at Y=-58");
        for (int y = -57; y <= 85; y++) {
            h.assertTrue(level.isEmptyBlock(new BlockPos(cx, y, cz)), "Open portal shaft at Y=" + y);
        }

        // 2. South Rim Promenade (96, -180, r=60): walkable deck at Y=84 (surface top = 85)
        int rx = cx, rz = cz + 60;
        level.getChunk(rx >> 4, rz >> 4);
        int rimBase = gen.getBaseHeight(rx, rz, height, level, rand);
        BlockPos rim = new BlockPos(rx, 84, rz);
        h.assertTrue(rimBase == 85 && !level.isEmptyBlock(rim)
                && level.isEmptyBlock(rim.above()) && level.isEmptyBlock(rim.above(2)),
                "Walkable portal rim at Y 85 with two blocks of headroom");

        // 3. South cantilevered upper docking pad (96, -194, r=46): deck Y=62, air Y=63..76, open abyss below
        int px = cx, pz = cz + 46;
        var padCol = gen.getBaseColumn(px, pz, level, rand);
        h.assertTrue(!padCol.getBlock(62).isAir(), "Cantilever pad deck at Y 62");
        for (int y = 63; y <= 76; y++) {
            h.assertTrue(padCol.getBlock(y).isAir(), "Clear air above cantilever pad at Y " + y);
        }
        h.assertTrue(padCol.getBlock(55).isAir() && padCol.getBlock(40).isAir(),
                "Open abyss below cantilever pad");

        // 4. Recessed hangar bay behind south pad (96, -180) at Y=62
        var bayCol = gen.getBaseColumn(rx, rz, level, rand);
        h.assertTrue(!bayCol.getBlock(62).isAir(), "Recessed hangar bay floor at Y 62");
        for (int y = 63; y <= 70; y++) {
            h.assertTrue(bayCol.getBlock(y).isAir(), "Recessed hangar bay interior air at Y " + y);
        }

        // 5. Distant skyline appears taller (> 265) and matches between live and DH base height
        int tallest = 0;
        for (int k = 0; k < 6; k++) {
            int dx = 576 + k * 48, dz = 480;
            level.getChunk(dx >> 4, dz >> 4);
            int top = level.getHeight(height, dx, dz);
            int base = gen.getBaseHeight(dx, dz, height, level, rand);
            h.assertTrue(top == base, "Consistent distant skyline surface at (" + dx + "," + dz + "): " + top + "/" + base);
            tallest = Math.max(tallest, top);
        }
        h.assertTrue(tallest > 265, "Distant skyline towers exceed 265 (tallest=" + tallest + ")");
        var player = pilot(h, "portal_lift");
        player.teleportTo(level, rx + 0.5, 85, rz + 0.5, 0, 0);
        ride(h, player, player::discard, -14, -57, 85);
    }

    @GameTest(template = "arena", batch = "space")
    public static void shuttleHangar(GameTestHelper h) {
        var player=pilot(h,"hangar");
        var ship=ship(h);
        ship.claim(player);
        var deck=Galaxy.level(player.server,com.pinnacle.pop.fleet.FleetCommand.DECK);
        var orbit=Galaxy.level(player.server,Coruscant.ORBIT);
        var pad=new net.minecraft.world.phys.Vec3(256.5,97,51.5);
        player.startRiding(ship,true);
        h.assertTrue(ship.transferEmpty(deck,pad,0)==null && !ship.isRemoved(),"Reject occupied transfer");
        player.stopRiding();
        var parked=ship.transferEmpty(deck,pad,0);
        h.assertTrue(parked!=null && ship.isRemoved() && parked.getUUID().equals(ship.getUUID()),"Transfer without cloning");
        var launched=parked.transferEmpty(orbit,pad.add(0,160,0),0);
        h.assertTrue(parked.isRemoved() && launched.owner().equals(player.getUUID())
                && launched.vesselId().equals(ship.vesselId()),"Preserve registry across both transfers");
        h.assertTrue(Galaxy.surface(orbit.dimension().location()).equals(Coruscant.CITY),"Bridge destination");
        launched.discard();
        player.discard();
        h.succeed();
    }

    @GameTest(template = "arena", batch = "capital", timeoutTicks = 600)
    public static void bespin(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = Galaxy.level(server, Bespin.WORLD);
        var orbit = Galaxy.level(server, Bespin.ORBIT);
        var chart = Galaxy.destination(server, Bespin.WORLD);
        h.assertTrue(level != null && orbit != null && chart != null && Galaxy.publicRoutes(chart)
                && Galaxy.destination(server, Bespin.ORBIT) == chart && Galaxy.world(Bespin.ORBIT)==null
                && Galaxy.boundary(level, level.getMaxBuildHeight()+32) == orbit
                && Galaxy.boundary(orbit,48) == level, "Bespin chart and atmosphere");
        var player = pilot(h, "bespin");
        var shuttle = ship(h);
        player.startRiding(shuttle,true);
        var arrival = shuttle.travel(level);
        h.assertTrue(arrival == player.getVehicle() && level.noCollision(arrival)
                && arrival.blockPosition().atY(Bespin.STREET).equals(Bespin.PORT), "South approach");
        var gen = level.getChunkSource().getGenerator();
        for (int[] point : new int[][]{{0,568},{0,500},{0,0},{84,28},{-84,-28},{700,0}}) {
            int x=point[0], z=point[1];
            level.getChunk(x>>4,z>>4);
            var map = Heightmap.Types.WORLD_SURFACE;
            int top = level.getHeight(map,x,z);
            h.assertTrue(top == gen.getBaseHeight(x,z,map,level,level.getChunkSource().randomState()),
                    "Bespin height at "+x+", "+z);
            if (z==568) h.assertTrue(top==Bespin.STREET,"Clear landing pad");
            if (x==700) h.assertTrue(top==level.getMinBuildHeight(),"Open atmosphere");
        }
        var column = new CloudCity();
        int floor = Bespin.STREET-1-CloudCity.MIN;
        for (int v=12; v<=568; v++) {
            if (Math.abs(v-420)<=10) continue; // reflecting pool
            for (int side : new int[]{-v,v}) for (int axis=0; axis<=1; axis++) {
                var s = column.build(axis==0 ? 0 : side,axis==0 ? side : 0);
                h.assertTrue(!s[floor].isAir() && s[floor+1].isAir() && s[floor+2].isAir(),
                        "Blocked avenue "+axis+" at "+side);
            }
        }
        var up = arrival.travel(orbit);
        h.assertTrue(up==player.getVehicle() && orbit.noCollision(up),"Bespin orbit");
        var back = up.travel(level);
        h.assertTrue(back==player.getVehicle() && level.noCollision(back)
                && back.blockPosition().atY(Bespin.STREET).equals(Bespin.PORT),"Bespin re-entry");
        player.stopRiding();
        player.teleportTo(level,84.5,Bespin.STREET,28.5,0,0);
        ride(h, player, () -> {
            back.discard();
            player.discard();
        }, Bespin.STREET + 12, Bespin.STREET);
    }

    @GameTest(template = "arena", batch = "capital", timeoutTicks = 400)
    public static void naboo(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = Galaxy.level(server, Naboo.WORLD);
        var orbit = Galaxy.level(server, Naboo.ORBIT);
        h.assertTrue(level != null && orbit != null && Galaxy.boundary(level, 352) == orbit
                && Galaxy.boundary(orbit, 48) == level, "Naboo surface and orbit form a round trip");
        var entry = Galaxy.world(Naboo.WORLD);
        h.assertTrue(entry != null && Galaxy.reachable(server).contains(entry)
                && Galaxy.world(Naboo.ORBIT) == null
                && entry.system().equals(new ResourceLocation(PinnacleOfPower.MODID, "mid_rim")),
                "Naboo registered in Mid Rim with orbit folded away");
        var player = pilot(h, "naboo");
        var shuttle = ship(h);
        player.startRiding(shuttle, true);
        var arrival = shuttle.travel(level);
        h.assertTrue(player.getVehicle() == arrival
                && arrival.inbound(arrival.blockPosition().below(46))
                && level.noCollision(arrival), "Flight arrives above its assigned Naboo bay");
        var gen = level.getChunkSource().getGenerator();
        var height = Heightmap.Types.WORLD_SURFACE;
        int[][] landmarks = {{0, 96}, {0, -6}, {-22, 32}};
        for (int[] pt : landmarks) {
            int lx = pt[0], lz = pt[1];
            level.getChunk(lx >> 4, lz >> 4);
            int top = level.getHeight(height, lx, lz);
            int base = gen.getBaseHeight(lx, lz, height, level, level.getChunkSource().randomState());
            h.assertTrue(top == base, "Consistent Naboo surface at (" + lx + "," + lz + "): " + top + "/" + base);
            if (lx == 0 && lz == 96) h.assertTrue(top == 124, "Open Royal Landing Plaza at Y 124, got " + top);
            if (lx == 0 && lz == -6) h.assertTrue(top > 172, "Theed Palace central dome, got " + top);
            if (lx == -22 && lz == 32) h.assertTrue(top > 190, "Theed Palace needle spire, got " + top);
        }
        // Plunging cliff waterfall curtain on the west gorge
        int wz = (int) Math.round(NabooColumn.cliffZ(-42)) + 4;
        level.getChunk(-42 >> 4, wz >> 4);
        h.assertTrue(level.getBlockState(new BlockPos(-42, 90, wz)).is(net.minecraft.world.level.block.Blocks.WATER)
                && level.getBlockState(new BlockPos(-42, 110, wz)).is(net.minecraft.world.level.block.Blocks.WATER),
                "Plunging cliff waterfall at (-42, " + wz + ")");
        // Walkable ceremonial viaduct from palace doorway to landing deck
        for (int z = 24; z <= 96; z++) {
            var feet = new BlockPos(0, 124, z);
            h.assertTrue(!level.isEmptyBlock(feet.below()) && level.isEmptyBlock(feet)
                    && level.isEmptyBlock(feet.above()), "Walkable Naboo viaduct at z=" + z);
        }
        var up = arrival.travel(orbit);
        h.assertTrue(up == player.getVehicle() && orbit.noCollision(up), "Climb to Naboo orbit");
        var back = up.travel(level);
        h.assertTrue(back == player.getVehicle() && level.noCollision(back), "Clear re-entry to Naboo");
        back.travel(h.getLevel()).discard();
        player.discard();
        h.succeed();
    }

    @GameTest(template = "arena", batch = "capital", timeoutTicks = 400)
    public static void nabooArchitecture(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = Galaxy.level(server, Naboo.WORLD);
        h.assertTrue(level != null, "Naboo dimension loaded");
        var gen = level.getChunkSource().getGenerator();
        var rand = level.getChunkSource().randomState();
        var height = Heightmap.Types.WORLD_SURFACE;

        // 1. Grand Rotunda dome slope & cornice overhang slabs + consistent live vs base height
        int domeSlabs = 0;
        var shadedBlocks = new java.util.HashSet<net.minecraft.world.level.block.Block>();
        for (int r = 4; r <= 24; r++) {
            int dOff = (int) Math.round(r * 0.707);
            for (int[] pt : new int[][]{
                    {r, -6}, {-r, -6}, {0, -6 + r}, {0, -6 - r},
                    {dOff, -6 + dOff}, {-dOff, -6 + dOff}, {-dOff, -6 - dOff}, {dOff, -6 - dOff}}) {
                int sx = pt[0], sz = pt[1];
                level.getChunk(sx >> 4, sz >> 4);
                int top = level.getHeight(height, sx, sz);
                int base = gen.getBaseHeight(sx, sz, height, level, rand);
                h.assertTrue(top == base, "Consistent heightmap on Naboo dome at (" + sx + "," + sz + "): " + top + "/" + base);
                var st = level.getBlockState(new BlockPos(sx, top - 1, sz));
                shadedBlocks.add(st.getBlock());
                if (st.getBlock() instanceof net.minecraft.world.level.block.SlabBlock) domeSlabs++;
            }
        }
        h.assertTrue(domeSlabs >= 12, "Smooth half-slab steps on Grand Rotunda dome (got " + domeSlabs + ")");
        h.assertTrue(shadedBlocks.size() >= 4, "Multi-tone shading on Grand Rotunda dome (got " + shadedBlocks.size() + ")");

        // Cornice overhang slabs at unobstructed north exterior of Grand Rotunda (x=0, z=-35, d=29)
        level.getChunk(0, -35 >> 4);
        int corniceTop = level.getHeight(height, 0, -35);
        int corniceBase = gen.getBaseHeight(0, -35, height, level, rand);
        h.assertTrue(corniceTop == corniceBase, "Consistent heightmap on cornice overhang");
        boolean hasCorniceSlab = false;
        for (int y = 148; y <= 149; y++) {
            if (level.getBlockState(new BlockPos(0, y, -35)).getBlock() instanceof net.minecraft.world.level.block.SlabBlock) {
                hasCorniceSlab = true;
            }
        }
        h.assertTrue(hasCorniceSlab, "Overhanging slab cornice on Grand Rotunda");

        // Drum wall multi-tone stone shading across sunlit south-west and shadowed north-east wall bays
        var wallTones = new java.util.HashSet<net.minecraft.world.level.block.Block>();
        for (int k = 0; k < 8; k++) {
            double ang = (k * 2 + 1) * Math.PI / 16.0;
            int wx = (int) Math.round(27.8 * Math.cos(ang));
            int wz = -6 + (int) Math.round(27.8 * Math.sin(ang));
            var col = gen.getBaseColumn(wx, wz, level, rand);
            for (int y = 124; y <= 148; y++) {
                var b = col.getBlock(y).getBlock();
                if (!col.getBlock(y).isAir()) wallTones.add(b);
            }
        }
        h.assertTrue(wallTones.size() >= 4, "Multi-tone shading on Rotunda drum walls (got " + wallTones.size() + ")");

        // 2. Viaduct arch underside smooth slabs along x=7, z=44..60
        int archSlabs = 0;
        for (int z = 44; z <= 60; z++) {
            var col = gen.getBaseColumn(7, z, level, rand);
            for (int y = 104; y <= 122; y++) {
                if (col.getBlock(y).getBlock() instanceof net.minecraft.world.level.block.SlabBlock) archSlabs++;
            }
        }
        h.assertTrue(archSlabs >= 2, "Smooth slab curves under viaduct arches (got " + archSlabs + ")");

        // 3. Theed Venetian townhouse dome & overhang slabs
        int townSlabs = 0;
        for (int cx = -5; cx <= -2 && townSlabs == 0; cx++) {
            for (int cz = -5; cz <= -2 && townSlabs == 0; cz++) {
                int ox = cx * 24 + 14, oz = cz * 24 + 14;
                if (Math.hypot(ox, oz + 6.0) <= 64.0) continue;
                for (int dx = 1; dx <= 6; dx++) {
                    var col = gen.getBaseColumn(ox + dx, oz, level, rand);
                    for (int y = 125; y <= 145; y++) {
                        if (col.getBlock(y).getBlock() instanceof net.minecraft.world.level.block.SlabBlock) townSlabs++;
                    }
                }
            }
        }
        h.assertTrue(townSlabs >= 2, "Smooth slabs on Venetian Theed townhouse roofs/cornices");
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
