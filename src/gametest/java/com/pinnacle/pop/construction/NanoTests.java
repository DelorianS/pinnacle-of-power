package com.pinnacle.pop.construction;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.geonosis.Geonosis;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class NanoTests {
    private static ServerPlayer worker(ServerLevel level,BlockPos at) {
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Constructor"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        level.addNewPlayer(p);
        p.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5);
        Credits.set(p,8);
        return p;
    }

    @GameTest(template="arena",batch="nano")
    public static void reserve(GameTestHelper h) {
        var world=Galaxy.level(h.getLevel().getServer(),Geonosis.WORLD);
        var at=Geonosis.PORT.east(48);
        var p=worker(world,at.east(3));
        try {
            h.assertTrue(Sanctuaries.protectedAt(world,at.below(30)) && !Sanctuaries.protectedAt(world,at.east()),"Port radius and tunnel");
            var event=new BlockEvent.BreakEvent(world,at,world.getBlockState(at),p);
            h.assertTrue(MinecraftForge.EVENT_BUS.post(event),"Block breaking denied by Forge");
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(NanoDroids.DROID.get()));
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Blocks.STONE));
            h.assertTrue(NanoDroids.submit(p,Map.of(at.above(6),Blocks.STONE.defaultBlockState()))==0,"No drone bypass");
        } finally { world.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED); }
        h.succeed();
    }

    @GameTest(template="arena",batch="nano_construction")
    public static void construction(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Geonosis.WORLD);
        var pos=Geonosis.PORT.east(60).above(30);
        level.getChunkAt(pos);
        level.getChunkAt(pos.east(4));
        var p=worker(level,pos.west(2));
        var stock=new ItemStack(Blocks.STONE_BRICKS,16);
        var state=Blocks.STONE_BRICKS.defaultBlockState();
        Map<BlockPos,BlockState> plan=new HashMap<>();
        for (int i=0;i<10;i++) plan.put(pos.offset(i%5,0,i/5),state);
        try {
            h.assertTrue(NanoDroids.submit(p,plan)==0,"No droid");
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(NanoDroids.DROID.get()));
            h.assertTrue(NanoDroids.submit(p,plan)==0,"No free blocks");
            p.setItemInHand(InteractionHand.MAIN_HAND,stock);
            for (var block:List.of(Blocks.DIAMOND_BLOCK,Blocks.DIAMOND_ORE,Blocks.CHEST,Blocks.TNT,Blocks.AIR,Blocks.HOPPER))
                h.assertTrue(NanoDroids.rate(block.defaultBlockState())==0,"Reject "+block);
            Credits.set(p,0);
            h.assertTrue(NanoDroids.submit(p,plan)==0,"No credit");
            Credits.set(p,8);
            h.assertTrue(p.mayBuild() && NanoDroids.equipped(p),"Building allowed");
            h.assertTrue(!Sanctuaries.protectedAt(level,pos) && level.isEmptyBlock(pos),"Outside reserve");
            h.assertTrue(NanoDroids.submit(p,plan)==1,"Valid plan");
            NanoDroids.advance(p);
            h.assertTrue(level.isEmptyBlock(pos) && Credits.get(p)==8,"Construction is animated");
            for (int i=0;i<60;i++) NanoDroids.advance(p);
            h.assertTrue(plan.keySet().stream().allMatch(k->level.getBlockState(k)==state),"Completed");
            h.assertTrue(Credits.get(p)==7 && stock.getCount()==6,"Ten bricks cost one credit and ten materials");
            h.assertTrue(NanoDroids.submit(p,Map.of(pos,state))==0,"No overwrites");
            var next=pos.above();
            h.assertTrue(NanoDroids.submit(p,Map.of(next,state))==1,"Queue another");
            NanoDroids.advance(p);
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            for (int i=0;i<15;i++) NanoDroids.advance(p);
            h.assertTrue(level.isEmptyBlock(next) && Credits.get(p)==7 && stock.getCount()==6,"Unequip cancels without charge");
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(NanoDroids.DROID.get()));
            for (int i=0;i<2;i++) {
                h.assertTrue(NanoDroids.submit(p,Map.of(next.east(i),state))==1,"Single block");
                for (int t=0;t<10;t++) NanoDroids.advance(p);
            }
            h.assertTrue(Credits.get(p)==6 && stock.getCount()==4,"Split jobs use prepaid fractions");
            var blocked=next.east(2);
            h.assertTrue(NanoDroids.submit(p,Map.of(blocked,state))==1,"Empty at dispatch");
            level.setBlockAndUpdate(blocked,Blocks.STONE.defaultBlockState());
            for (int t=0;t<10;t++) NanoDroids.advance(p);
            h.assertTrue(level.getBlockState(blocked).is(Blocks.STONE) && stock.getCount()==4,"Cannot overwrite new obstacles");
        } finally {
            for (int i=0;i<3;i++) level.removeBlock(pos.above().east(i),false);
            for (var at:plan.keySet()) if (level.getBlockState(at)==state) level.removeBlock(at,false);
            level.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }
}
