package com.pinnacle.pop.city;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ApartmentTests {
    private static ServerPlayer tenant(ServerLevel city, String name) {
        var p = new ServerPlayer(city.getServer(),city,new GameProfile(UUID.randomUUID(),name));
        p.connection = new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, net.minecraft.network.PacketSendListener listener) {}
        },p);
        p.setGameMode(GameType.SURVIVAL);
        // On older saves a tenant inside the conversion area correctly stalls construction.
        p.moveTo(96.5,85,.5);
        city.addNewPlayer(p);
        return p;
    }

    @GameTest(template="arena", batch="apartments", timeoutTicks=1200)
    public static void buyAndLiveIn(GameTestHelper h) {
        var city = Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        for (int side : new int[]{96,-96}) for (int x=4; x<=7; x++) for (int z=side-21>>4; z<=side+21>>4; z++) city.setChunkForced(x,z,true);
        var flat = HomePlan.UNITS.get(0);
        var home = HomePlan.UNITS.get(8);
        var first = tenant(city,"first_tenant");
        var second = tenant(city,"second_tenant");
        h.succeedWhen(() -> {
            h.assertTrue(Homes.get(city).stands(96) && Homes.get(city).stands(-96),"Towers open");
            first.moveTo(flat.doorX()+.5,flat.doorY(),flat.doorZ()-flat.sv()+.5);
            second.moveTo(flat.doorX()+.5,flat.doorY(),flat.doorZ()-flat.sv()+.5);
            var gen = city.getChunkSource().getGenerator();
            for (int side : new int[]{96,-96}) for (int d : new int[]{-20,-7,0,9,20}) {
                int top = city.getHeight(Heightmap.Types.WORLD_SURFACE,96+d,side);
                h.assertTrue(top == gen.getBaseHeight(96+d,side,Heightmap.Types.WORLD_SURFACE,city,city.getChunkSource().randomState()),"Tower surface at "+d);
            }
            for (var unit : HomePlan.UNITS) for (var f : HomePlan.fittings(unit)) {
                var block = city.getBlockState(new BlockPos(96+f.u(),f.y(),unit.lot()+f.v())).getBlock();
                h.assertTrue(block instanceof BedBlock || block instanceof BarrelBlock,"Move-in furniture");
            }
            int price = Homes.price(HomePlan.Tier.CHEAP);
            Credits.set(first,price-1);
            Credits.set(second,price*3);
            h.assertTrue(Homes.buy(first,flat.id(),price) == Homes.Deal.POOR && Credits.get(first) == price-1,"Poor buyer is not charged");
            h.assertTrue(Homes.buy(second,flat.id(),price-1) == Homes.Deal.REPRICED,"Price is checked");
            h.assertTrue(Homes.buy(second,flat.id(),price) == Homes.Deal.SOLD && Credits.get(second) == price*2,"One charge");
            h.assertTrue(Homes.buy(second,flat.id(),price) == Homes.Deal.YOURS && Credits.get(second) == price*2,"No second charge");
            Credits.set(first,price);
            h.assertTrue(Homes.buy(first,flat.id(),price) == Homes.Deal.TAKEN && Credits.get(first) == price,"No double sale");
            var inside = new BlockPos(flat.doorX(),flat.doorY(),flat.doorZ()+flat.sv()*2);
            h.assertTrue(Homes.denies(city,inside,first) && !Homes.denies(city,inside,second),"Only the owner may build");
            h.assertTrue(Homes.denies(city,inside.below(),second),"Shared floor is protected");
            second.moveTo(96.5,85,.5);
            h.assertTrue(Homes.buy(second,home.id(),Homes.price(HomePlan.Tier.LUXURY)) == Homes.Deal.AWAY,"Bought only at a terminal");
            first.discard();
            second.discard();
            for (int side : new int[]{96,-96}) for (int x=4; x<=7; x++) for (int z=side-21>>4; z<=side+21>>4; z++) city.setChunkForced(x,z,false);
        });
    }
}
