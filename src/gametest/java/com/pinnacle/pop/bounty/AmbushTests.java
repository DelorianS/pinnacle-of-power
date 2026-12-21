package com.pinnacle.pop.bounty;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.ManaItems;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class AmbushTests {
    private static ServerPlayer mark(GameTestHelper h) {
        var l=h.getLevel();
        var p=new ServerPlayer(l.getServer(),l,new GameProfile(UUID.randomUUID(),"Mark"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5,3,7))));
        l.addNewPlayer(p);
        return p;
    }

    @GameTest(template="arena",batch="bacta")
    public static void detox(GameTestHelper h) {
        var p=mark(h);
        try {
            float hp=p.getMaxHealth();
            HunterToxin.infect(p);
            HunterToxin.infect(p);
            h.assertTrue(Math.abs(p.getMaxHealth()-hp*.9)<.01,"One nonstacking dose");
            for (int i=0;i<4000;i++) HunterToxin.update(p);
            h.assertTrue(Math.abs(p.getMaxHealth()-hp*.6)<.01,"Stops at 40 percent");
            var pos=new BlockPos(5,3,5);
            h.setBlock(pos.below(),Blocks.STONE);
            var tank=ManaItems.TANK.get();
            h.setBlock(pos,tank);
            tank.setPlacedBy(h.getLevel(),h.absolutePos(pos),tank.defaultBlockState(),p,tank.asItem().getDefaultInstance());
            var outside=p.position();
            p.setPos(Vec3.atBottomCenterOf(h.absolutePos(pos)));
            h.assertTrue(HunterToxin.inside(p) && h.getLevel().noCollision(p),"Fits inside the complete tank");
            for (int i=0;i<75;i++) HunterToxin.update(p);
            var center=p.position();
            p.setPos(outside);
            HunterToxin.update(p);
            p.setPos(center);
            for (int i=0;i<99;i++) HunterToxin.update(p);
            h.assertTrue(HunterToxin.infected(p),"Leaving resets treatment");
            HunterToxin.update(p);
            h.assertTrue(!HunterToxin.infected(p) && p.getMaxHealth()==hp && p.getHealth()==hp,"Restored");
            h.setBlock(pos.above(),Blocks.AIR);
            h.assertBlockPresent(Blocks.AIR,pos);
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="ambush")
    public static void ambushSite(GameTestHelper h) {
        var p=mark(h);
        var level=h.getLevel();
        var at=p.blockPosition().atY(level.getMaxBuildHeight()-16);
        try {
            p.moveTo(Vec3.atBottomCenterOf(at));
            p.setYRot(0);
            for (int i=15;i<=23;i++) level.setBlockAndUpdate(at.north(i).below(),Blocks.STONE.defaultBlockState());
            h.assertTrue(Ambush.findAmbush(p),"Loaded firing lane behind the player");
            var hunters=level.getEntitiesOfClass(Assassin.class,p.getBoundingBox().inflate(25));
            h.assertTrue(hunters.size()==1 && hunters.get(0).getTarget()==p,"One assigned hunter");
            h.assertTrue(PowerData.root(p).getInt(Ambush.WAIT)==Ambush.GRACE,"Grace starts on dispatch");
            var hunter=hunters.get(0);
            p.setPos(p.position().add(0,0,70));
            hunter.aiStep();
            h.assertTrue(hunter.isRemoved(),"Escaping breaks the contract");
        } finally {
            for (int i=15;i<=23;i++) level.removeBlock(at.north(i).below(),false);
            p.discard();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="ambush")
    public static void warningAndDart(GameTestHelper h) {
        var p=mark(h);
        var world=h.getLevel();
        try {
            for (int t=0;t<61;t++) p.tick();
            var story=new CompoundTag();
            PowerData.root(p).put("chronicle",story);
            for (String stage:new String[]{"MASTER","SITH","HUNTER"}) {
                story.putString("stage",stage);
                PowerData.root(p).remove(Ambush.WAIT);
                var hunter=ModEntities.ASSASSIN.get().create(world);
                hunter.setPos(p.position().add(0,0,-5));
                h.assertTrue(Ambush.dispatch(p,hunter),"Dispatch "+stage);
                h.assertFalse(Ambush.dispatch(p,ModEntities.ASSASSIN.get().create(world)),"No duplicate");
                int when=stage.equals("HUNTER")?51:96;
                for (int t=1;t<when;t++) { hunter.tickCount=t; hunter.stalk(p); }
                var area=hunter.getBoundingBox().inflate(8);
                h.assertTrue(world.getEntitiesOfClass(PlasmaBolt.class,area).isEmpty(),"No early shot "+stage);
                hunter.tickCount=when;
                hunter.stalk(p);
                var shots=world.getEntitiesOfClass(PlasmaBolt.class,area);
                h.assertTrue(shots.size()==1 && shots.get(0).getPersistentData().getBoolean("VenomDart"),"Dart after warning");
                var dart=shots.get(0);
                if (stage.equals("HUNTER")) {
                    for (int i=0;i<5 && !dart.isRemoved();i++) dart.tick();
                    h.assertTrue(HunterToxin.infected(p),"Dart applied toxin");
                    hunter.tickCount+=30;
                    hunter.stalk(p);
                    var bolts=world.getEntitiesOfClass(PlasmaBolt.class,area);
                    h.assertTrue(bolts.stream().anyMatch(b->b.color()==PlasmaBolt.SCARLET),"Blaster follow-up");
                }
                dart.discard();
                hunter.discard();
            }
        } finally { p.discard(); }
        h.succeed();
    }
}
