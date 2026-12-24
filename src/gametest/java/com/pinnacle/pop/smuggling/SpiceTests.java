package com.pinnacle.pop.smuggling;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.net.SpicePacket;
import com.pinnacle.pop.net.SpicePacket.*;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Exchange;
import com.pinnacle.pop.space.Galaxy;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class SpiceTests {
    private static ServerPlayer runner(ServerLevel level,String name) {
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),name));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet,net.minecraft.network.PacketSendListener listener) {}
        },p);
        p.setGameMode(GameType.SURVIVAL);
        position(p,Ports.broker(level.dimension().location()));
        level.addNewPlayer(p);
        return p;
    }

    private static void position(ServerPlayer p,BlockPos at) {
        p.serverLevel().getChunkAt(at);
        p.moveTo(at.getX()+.5,at.getY()+1,at.getZ()+.5);
    }

    private static Starship mount(ServerPlayer p,boolean falcon) {
        var s=ModEntities.STARSHIP.get().create(p.level());
        if (falcon) s.setFalcon();
        s.moveTo(p.getX(),215,p.getZ(),0,0);
        p.serverLevel().addFreshEntity(s);
        s.claim(p);
        p.startRiding(s,true);
        return s;
    }

    private static void stow(GameTestHelper h,ServerPlayer p,Starship s,int index,Runnable aboard) {
        press(p,Action.PACK,Stash.FALCON.ordinal());
        h.assertTrue(!cargo(p).contains("locker") && !cargo(p).hasUUID("hull"),"No remote packing");
        p.stopRiding();
        FalconCabin.enter(p,s);
        h.assertTrue(s.vesselId().equals(FalconCabin.hull(p)),"Entered correct Falcon");
        var origin=p.blockPosition().offset(10,-1,0);
        var level=p.serverLevel();
        for(var off:FalconDeck.PANELS) {
            var hatch=origin.offset(off);
            h.assertTrue(level.getBlockState(hatch).is(net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR)
                    && level.isEmptyBlock(hatch.above()) && level.isEmptyBlock(hatch.above(2)),"Accessible hatch");
        }
        var panel=origin.offset(FalconDeck.PANELS[index]);
        p.moveTo(panel.getX()+.5,panel.getY()+1,panel.getZ()+1.5);
        FalconCabin.locker(p,index);
        h.assertTrue(!cargo(p).contains("locker"),"Closed hatch blocks insertion");
        var lid=level.getBlockState(panel);
        level.setBlock(panel,lid.cycle(net.minecraft.world.level.block.TrapDoorBlock.OPEN),18);
        FalconCabin.locker(p,index);
        h.assertTrue(level.getBlockState(panel.below()).is(SmugglingRegistry.SPICE_CASE.get())
                && cargo(p).getInt("locker")==index,"Physical shipment in recess");
        FalconCabin.locker(p,index);
        h.assertTrue(!cargo(p).contains("locker") && !cargo(p).hasUUID("hull"),"Retrieved at correct hatch");
        FalconCabin.locker(p,index);
        level.setBlock(panel,lid,18);
        FalconCabin.leave(p,true);
        // On a cold port, FalconCabin.leave retries until the hull's entity chunk is ready.
        h.startSequence().thenWaitUntil(() -> h.assertTrue(p.getVehicle()==s,"Helm reconnects to ship"))
                .thenExecute(aboard).thenSucceed();
    }

    private static CompoundTag cargo(ServerPlayer p) {
        return PowerData.root(p).getCompound("spice_runner").getCompound("consignment");
    }

    private static SpicePacket press(ServerPlayer p,Action action,int index) {
        var button=new SpicePacket(action,index,Smuggling.view(p,"").stamp());
        Smuggling.request(p,button);
        return button;
    }

    private static void finishScan(ServerPlayer p,int draw) {
        cargo(p).putInt("draw",draw);
        cargo(p).putLong("inspect",0);
        Smuggling.advance(p);
    }

    private static void roundTrip(GameTestHelper h, ServerPlayer p) {
        var reply=new Reply(true,Smuggling.view(p,""));
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try {
            Reply.encode(reply,buf);
            h.assertTrue(Reply.decode(buf).equals(reply) && !buf.isReadable(),"Manifest packet round trip");
        } finally {buf.release();}
    }

    @GameTest(template="arena",batch="falcon",timeoutTicks=300)
    public static void upgradeCabin(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var port=Galaxy.level(server,Naboo.WORLD);
        var p=runner(port,"ReturningCrew");
        var ship=mount(p,true);
        ship.setOnGround(false);
        server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"falcondeck");
        h.assertTrue(p.getVehicle()==ship,"Pilot retains control in flight");
        ship.setOnGround(true);
        server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"falcondeck");
        h.assertTrue(ship.vesselId().equals(FalconCabin.hull(p)),"Landed pilot can walk below");

        // Simulate logging back into an unversioned room where a bulkhead now stands.
        var room=FalconCabin.room(p);
        var deck=p.serverLevel();
        var entrance=p.blockPosition();
        var center=entrance.offset(10,-1,0);
        var hatch=center.offset(FalconDeck.PANELS[0]);
        room.remove("layout");
        room.putUUID("owner0",p.getUUID());
        room.putLong("expires0",server.overworld().getGameTime()+1000);
        deck.setBlock(hatch,deck.getBlockState(hatch).cycle(TrapDoorBlock.OPEN),18);
        deck.setBlock(center.above(),Blocks.SMOOTH_QUARTZ.defaultBlockState(),18);
        position(p,center.offset(2,0,2));
        FalconCabin.rejoin(new PlayerEvent.PlayerLoggedInEvent(p));
        h.assertTrue(p.blockPosition().equals(entrance) && deck.isEmptyBlock(center.above()),"Safe return after rebuild");
        h.assertTrue(deck.getBlockState(hatch).getValue(TrapDoorBlock.OPEN)
                && deck.getBlockState(hatch.below()).is(SmugglingRegistry.SPICE_CASE.get()),"Sealed cargo and lid restored");
        FalconCabin.leave(p,false);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(p.level()==port && !p.isPassenger(),"Airlock returns to port"))
                .thenExecute(() -> { p.discard(); ship.discard(); }).thenSucceed();
    }

    @GameTest(template="arena",batch="freight",timeoutTicks=500)
    public static void delivery(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var port=Galaxy.level(server,Naboo.WORLD);
        var p=runner(port,"Courier");
        var other=runner(port,"Crewmate");
        roundTrip(h,p);
        var view=Smuggling.view(p,"");
        h.assertTrue(view.place()==Place.BROKER && view.offers().size()==3,"Freight broker open");
        var booking=new SpicePacket(Action.ACCEPT,0,view.stamp());
        Smuggling.request(other,booking);
        h.assertTrue(cargo(other).isEmpty(),"Another player cannot use my quote");
        Smuggling.request(p,booking);
        Smuggling.request(p,booking);
        h.assertTrue(Smuggling.view(other,"").offers().get(0).slots()==view.offers().get(0).slots()-1,"One shared slot spent");
        other.discard();
        roundTrip(h,p);
        int pay=view.offers().get(0).credits();
        press(p,Action.DELIVER,0);
        press(p,Action.PACK,Stash.DROID.ordinal());
        press(p,Action.PACK,Stash.FALCON.ordinal());
        h.assertTrue(Credits.get(p)==0 && Smuggling.view(p,"").stash()==Stash.LOOSE,"No free covers or premature payout");
        p.getInventory().add(new ItemStack(Items.FLOWERING_AZALEA));
        press(p,Action.PACK,Stash.BOTANICAL.ordinal());
        h.assertTrue(Smuggling.view(p,"").stash()==Stash.BOTANICAL && p.getInventory().countItem(Items.FLOWERING_AZALEA)==0,
                "Nursery crate consumes the ingredient");
        var s=mount(p,true);
        stow(h,p,s,0,() -> completeDelivery(h,p,s,pay));
    }

    private static void completeDelivery(GameTestHelper h,ServerPlayer p,Starship s,int pay) {
        var server=p.server;
        var port=p.serverLevel();
        var manifest=Smuggling.view(p,"");
        h.assertTrue(manifest.stash()==Stash.FALCON && manifest.risks().get(3)<manifest.risks().get(1)
                && manifest.risks().get(1)<manifest.risks().get(2),"Judicial checks favor botanical covers and hull");
        var passenger=runner(port,"Deckhand");
        press(passenger,Action.ACCEPT,2);
        h.assertTrue(passenger.startRiding(s,true),"Take a passenger seat");
        server.getCommands().performPrefixedCommand(passenger.createCommandSourceStack(),"falcondeck");
        h.assertTrue(s.vesselId().equals(FalconCabin.hull(passenger)) && s.getControllingPassenger()==p,
                "Passenger can move below deck without losing the pilot");
        var deck=passenger.serverLevel();
        var center=passenger.blockPosition().offset(10,-1,0);
        var occupied=center.offset(FalconDeck.PANELS[0]);
        position(passenger,occupied.south());
        var lid=deck.getBlockState(occupied);
        deck.setBlock(occupied,lid.cycle(net.minecraft.world.level.block.TrapDoorBlock.OPEN),18);
        FalconCabin.locker(passenger,0);
        h.assertTrue(!cargo(passenger).hasUUID("hull"),"Another crew member cannot take a sealed consignment");
        deck.setBlock(occupied,lid,18);
        var free=center.offset(FalconDeck.PANELS[1]);
        position(passenger,free.south());
        deck.setBlock(free,lid.cycle(net.minecraft.world.level.block.TrapDoorBlock.OPEN),18);
        FalconCabin.locker(passenger,1);
        deck.setBlock(free,lid,18);
        var arrival=s.travel(Galaxy.level(server,Coruscant.CITY));
        Smuggling.advance(passenger);
        h.assertTrue(cargo(passenger).contains("inspect") && Smuggling.view(passenger,"").stash()==Stash.FALCON,
                "Crew below deck arrive and receive customs inspections");
        finishScan(passenger,0);
        h.assertTrue(deck.getBlockState(free.below()).is(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE)
                && deck.getBlockState(occupied.below()).is(SmugglingRegistry.SPICE_CASE.get()),"Only seized cargo removed");
        passenger.discard();
        h.assertTrue(arrival.isFalcon() && arrival.getBbWidth()>13 && arrival.vesselId().equals(s.vesselId())
                && arrival.getPickResult().is(SpaceRegistry.FALCON.get()) && cargo(p).contains("inspect")
                && Smuggling.view(p,"").stash()==Stash.FALCON,"Falcon and cargo binding survive transfer");
        h.assertTrue(PlayerIdentity.snapshot(p).ships().stream().anyMatch(ship -> ship.name().equals("Fillennium Falcon")),
                "Registered model shown on chain code");
        roundTrip(h,p);
        h.assertTrue(Smuggling.view(p,"").scanTicks()>0,"Arrival sends an active scan");
        int before=Credits.get(p);
        press(p,Action.ABANDON,0);
        h.assertTrue(cargo(p).contains("inspect"),"Inspection cannot be cancelled");
        finishScan(p,99);
        p.stopRiding();
        press(p,Action.DELIVER,0);
        h.assertTrue(Credits.get(p)==before,"Must reach destination fixer");
        position(p,Ports.CORUSCANT_BROKER);
        var guide=com.pinnacle.pop.quest.Quests.view(p,false).guide();
        h.assertTrue(guide.freight().step()==Smuggling.FreightStep.DELIVER
                && guide.destination(com.pinnacle.pop.quest.Quest.OFF_THE_BOOKS,0).x()==Ports.CORUSCANT_BROKER.getX(),
                "The first delivery points to the destination after customs");
        var payout=press(p,Action.DELIVER,0);
        Smuggling.request(p,payout);
        h.assertTrue(GalacticLevel.total(p)==95,"Replaying delivery cannot grant extra Galactic XP");
        h.assertTrue(Credits.get(p)==before+pay && cargo(p).isEmpty() && Smuggling.view(p,"").completed()==1,"One payout");
        arrival.discard();
        p.discard();
    }

    @GameTest(template="arena",batch="freight",timeoutTicks=500)
    public static void prosecution(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var p=runner(Galaxy.level(server,Coruscant.CITY),"Defendant");
        PlayerIdentity.addCrime(p,"Other incident");
        press(p,Action.ACCEPT,1);
        p.getInventory().add(new ItemStack(Items.REDSTONE));
        press(p,Action.PACK,Stash.DROID.ordinal());
        var view=Smuggling.view(p,"");
        h.assertTrue(view.stash()==Stash.DROID && view.risks().get(2)<view.risks().get(1),"Royal checks favor droid parts");
        var s=mount(p,false).travel(Galaxy.level(server,Naboo.WORLD));
        h.assertTrue(!s.isFalcon() && cargo(p).contains("inspect"),"Ordinary courier inspected");
        finishScan(p,0);
        p.stopRiding();
        h.assertTrue(cargo(p).isEmpty() && Smuggling.charges(p)==1 && PlayerIdentity.crimes(p).size()==2,"Seized and charged");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SpaceRegistry.DATAPAD.get()));
        Credits.set(p,1000);
        var apple=ResourceLocation.parse("minecraft:golden_apple");
        h.assertTrue(!Exchange.withdraw(p,1) && Exchange.buy(p,apple,1)==0,"Trading blocked");
        position(p,Ports.NABOO_BROKER);
        press(p,Action.ACCEPT,1);
        press(p,Action.BRIBE,0);
        h.assertTrue(Credits.get(p)==1000 && Smuggling.charges(p)==1 && cargo(p).isEmpty(),"Desk and contract checks");
        press(p,Action.SPOOF,0);
        h.assertTrue(Credits.get(p)==900 && Smuggling.spoofed(p) && Exchange.withdraw(p,1)
                && PlayerIdentity.snapshot(p,true).crimes().size()==1 && PlayerIdentity.snapshot(p).crimes().size()==2,
                "Temporary alias masks the charge without erasing it");
        var clone=runner(p.serverLevel(),"Respawn");
        var event=new PlayerEvent.Clone(clone,p,true);
        Smuggling.clone(event);
        PlayerIdentity.onClone(event);
        h.assertTrue(Smuggling.charges(clone)==1 && Smuggling.spoofed(clone),"Death cannot clear a record");
        clone.discard();
        PowerData.root(p).getCompound("spice_runner").putLong("aliasEnd",0);
        Smuggling.advance(p);
        h.assertTrue(!Smuggling.spoofed(p) && !Exchange.withdraw(p,1),"Cover expires");
        position(p,Ports.NABOO_CUSTOMS);
        Credits.set(p,20);
        press(p,Action.BRIBE,0);
        h.assertTrue(Credits.get(p)==20 && Smuggling.charges(p)==1,"No partial bribe");
        Credits.set(p,1000);
        int fee=Smuggling.view(p,"").bribe();
        var bribe=press(p,Action.BRIBE,0);
        Smuggling.request(p,bribe);
        h.assertTrue(Credits.get(p)==1000-fee && PlayerIdentity.crimes(p).equals(java.util.List.of("Other incident"))
                && Exchange.withdraw(p,1),"Only spice offenses cleared, once");
        s.discard();
        p.discard();
        h.succeed();
    }

    @GameTest(template="arena",batch="freight",timeoutTicks=500)
    public static void switchedShip(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var p=runner(Galaxy.level(server,Naboo.WORLD),"Switcher");
        Credits.set(p,SpicePacket.FALCON_COST-1);
        press(p,Action.BUY_FALCON,0);
        h.assertTrue(!p.getInventory().contains(new ItemStack(SpaceRegistry.FALCON.get()))
                && Credits.get(p)==SpicePacket.FALCON_COST-1,"Insufficient funds leave wallet and inventory untouched");
        Credits.set(p,2*SpicePacket.FALCON_COST);
        var buy=press(p,Action.BUY_FALCON,0);
        Smuggling.request(p,buy);
        h.assertTrue(p.getInventory().countItem(SpaceRegistry.FALCON.get())==1
                && Credits.get(p)==SpicePacket.FALCON_COST,"Hangar issues one ship per purchase");
        press(p,Action.ACCEPT,1);
        var original=mount(p,true);
        stow(h,p,original,2,() -> changeHull(h,p,original));
    }

    private static void changeHull(GameTestHelper h,ServerPlayer p,Starship original) {
        var server=p.server;
        h.assertTrue(cargo(p).hasUUID("hull"),"First hull sealed");
        p.stopRiding();
        original.discard();
        var arrival=mount(p,true).travel(Galaxy.level(server,Coruscant.CITY));
        h.assertTrue(cargo(p).contains("inspect") && Smuggling.view(p,"").stash()==Stash.LOOSE,
                "Another Falcon cannot inherit this hold");
        int draw=cargo(p).getInt("draw");
        long finish=cargo(p).getLong("inspect");
        Smuggling.login(new PlayerEvent.PlayerLoggedInEvent(p));
        h.assertTrue(cargo(p).getInt("draw")==draw && cargo(p).getLong("inspect")==finish,
                "Login resumes the original draw and timer");
        // Charting a new world pays a separate first-visit bonus on arrival.
        int beforeExpiry=Credits.get(p);
        cargo(p).putLong("deadline",0);
        finishScan(p,99);
        h.assertTrue(cargo(p).isEmpty() && Smuggling.charges(p)==0 && Credits.get(p)==beforeExpiry,
                "Clearing customs after the deadline cannot earn a payout");
        p.stopRiding();
        arrival.discard();
        p.discard();
    }

    @GameTest(template="arena",batch="freight")
    public static void lastBooking(GameTestHelper h) {
        var board=new FreightBoard();
        var first=new CompoundTag();
        h.assertTrue(board.reserve(first,true,2)!=null && board.reserve(first,true,2)==null,"No repeat bookings");
        for (int i=0;i<2;i++) board.reserve(new CompoundTag(),true,2);
        h.assertTrue(board.reserve(new CompoundTag(),true,2)!=null && board.reserve(new CompoundTag(),true,2)==null,
                "Only one runner wins the last slot");
        h.assertTrue(board.reserve(new CompoundTag(),false,2)!=null,"Other port independent");
        h.succeed();
    }

    @GameTest(template="arena",batch="freight")
    public static void scanTiming(GameTestHelper h) {
        var p=runner(Galaxy.level(h.getLevel().getServer(),Naboo.WORLD),"Pulse");
        try {
            var clock=p.server.overworld().getGameTime();
            Smuggling.view(p,"");
            var ledger=PowerData.root(p).getCompound("spice_runner");
            for (int offset:new int[]{-1,SpicePacket.PULSE_WIDTH+4,0}) {
                boolean match=offset==0;
                var job=new CompoundTag();
                job.putInt("units",3);
                job.putInt("pay",250);
                job.putString("name","Pulse");
                job.putLong("deadline",clock+9000);
                ledger.put("consignment",job);
                Smuggling.advance(p);
                int start=job.getInt("pulse"),draw=job.getInt("draw");
                h.assertTrue(start>=38 && start<=63 && job.getLong("inspect")==clock+100,"Live five-second scan");
                roundTrip(h,p);
                job.putLong("inspect",clock+100-start-offset);
                var shot=press(p,Action.PULSE,0);
                job.putLong("inspect",clock+100-start-5);
                Smuggling.request(p,shot);
                press(p,Action.PULSE,0);
                h.assertTrue(job.getInt("draw")==draw && job.getInt("pulse")==(match ? SpicePacket.HIT : SpicePacket.MISSED),
                        "A retry or fresh screen cannot change the first signal");
                h.assertTrue(Smuggling.risk(p,job,Stash.LOOSE)==(match ? 25 : 49),"Only a match reduces risk");
                roundTrip(h,p);
                if (match) {
                    var story=new CompoundTag();
                    story.putString("stage","SMUGGLER");
                    story.putInt("signal",3);
                    PowerData.root(p).put("chronicle",story);
                    h.assertTrue(Smuggling.risk(p,job,Stash.LOOSE)==10,"Max signal training reduces risk by 80 percent");
                    finishScan(p,35);
                    h.assertTrue(job.getBoolean("cleared") && GalacticLevel.total(p)==0,"Matched scan still requires delivery");
                    press(p,Action.DELIVER,0);
                    press(p,Action.DELIVER,0);
                    h.assertTrue(GalacticLevel.total(p)==142 && Smuggling.deliveries(p)==1,"Bonus awarded once");
                }
            }
        } finally { p.discard(); }
        h.succeed();
    }
}
