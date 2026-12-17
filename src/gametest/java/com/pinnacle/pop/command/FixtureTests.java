package com.pinnacle.pop.command;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class FixtureTests {
    @GameTest(template="arena",batch="fixture_editor")
    public static void roundtrip(GameTestHelper h) {
        var level=h.getLevel();
        var player=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Builder"));
        player.connection=new ServerGamePacketListenerImpl(player.server,new Connection(PacketFlow.SERVERBOUND),player);
        var pos=h.absolutePos(BlockPos.ZERO).atY(229);
        for(int x=-20;x<=20;x+=8) for(int z=-32;z<4;z+=8) level.getChunkAt(pos.offset(x,0,z));
        player.moveTo(Vec3.atBottomCenterOf(pos));
        var name="bar_"+UUID.randomUUID();
        h.assertTrue(Fixtures.preview(player,"cantina",false)==1,"Create preview");
        var floor=pos.offset(-3,0,-15);
        h.assertTrue(!level.isEmptyBlock(floor),"Preview floor");
        level.setBlock(floor,Blocks.LAPIS_BLOCK.defaultBlockState(),2);
        h.assertTrue(Fixtures.preview(player,"cantina",false)==0 && level.getBlockState(floor).is(Blocks.LAPIS_BLOCK),"Protect existing edit");
        h.assertTrue(Fixtures.save(player,"../unsafe")==0 && Fixtures.save(player,name)==1,"Save a named draft");
        level.setBlock(floor,Blocks.DIAMOND_BLOCK.defaultBlockState(),2);
        h.assertTrue(Fixtures.save(player,name)==0,"No silent replacement");
        player.moveTo(Vec3.atBottomCenterOf(pos.above(25)));
        h.assertTrue(Fixtures.preview(player,name,true)==1 && level.getBlockState(floor.above(25)).is(Blocks.LAPIS_BLOCK),"Reopen draft");
        Fixtures.mark(player,"first",floor.east());
        Fixtures.mark(player,"second",floor);
        h.assertTrue(Fixtures.save(player,name+"_piece")==1,"Save reversed corners");
        player.moveTo(Vec3.atBottomCenterOf(pos.above(45)));
        h.assertTrue(Fixtures.preview(player,name+"_piece",true)==1 &&
                level.getBlockState(pos.offset(-1,45,-4)).is(Blocks.DIAMOND_BLOCK),"Arbitrary two-block selection");
        h.succeed();
    }
}
