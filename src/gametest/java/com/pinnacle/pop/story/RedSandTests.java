package com.pinnacle.pop.story;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.BattleDroid;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class RedSandTests {
    private static void lock(ServerPlayer p, BlockPos feet, Vec3 point, int ticks) {
        p.moveTo(Vec3.atBottomCenterOf(feet));
        p.setOnGround(true);
        p.setShiftKeyDown(true);
        var v=point.subtract(p.getEyePosition());
        p.setYRot((float)Math.toDegrees(Math.atan2(-v.x,v.z)));
        p.setXRot((float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance())));
        for (int i=0;i<ticks;i++) {
            p.tickCount++;
            RedSand.tick(p);
        }
    }

    @GameTest(template="arena", batch="red_sand")
    public static void recoverVex(GameTestHelper h) {
        var world=Galaxy.level(h.getLevel().getServer(),Geonosis.WORLD);
        for (int x=-1;x<=0;x++) for (int z=5;z<=9;z++) world.getChunk(x,z);
        var p=new ServerPlayer(world.getServer(),world,new GameProfile(UUID.randomUUID(),"VexPilot")) {
            @Override public boolean hasDisconnected() { return false; }
        };
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(Vec3.atBottomCenterOf(Geonosis.PORT));
        Campaign.data(p).putString("stage",Campaign.Stage.KNIGHT.name());
        world.addNewPlayer(p);
        try {
            var west=RedSand.target(p);
            var east=new BlockPos(3,73,108);
            lock(p,east,Vec3.atCenterOf(east.offset(2,2,0)),30);
            h.assertTrue(RedSand.progress(p)==0,"Cannot skip the first bearing");
            lock(p,west,Vec3.atCenterOf(west.offset(-2,2,0)),24);
            lock(p,east,Vec3.atCenterOf(east.offset(2,2,0)),24);
            h.assertTrue(RedSand.progress(p)==2,"Find both road lamps");
            var first=RedSand.target(p);
            if (world.getDifficulty()==Difficulty.PEACEFUL) {
                lock(p,first.south(3),Vec3.atBottomCenterOf(first).add(0,1,0),28);
            } else {
                p.setShiftKeyDown(false);
                p.moveTo(Vec3.atBottomCenterOf(first.south(4)));
                p.tickCount=100;
                RedSand.tick(p);
                var guards=world.getEntitiesOfClass(BattleDroid.class,new AABB(first).inflate(2),BattleDroid::isNoAi);
                h.assertTrue(guards.size()==1,"Exactly one sentry on the road");
                guards.get(0).hurt(p.damageSources().playerAttack(p),100);
                guards.get(0).discard();
            }
            h.assertTrue(RedSand.progress(p)==3,"First sentry clear");
            var second=RedSand.target(p);
            lock(p,second.south(3),Vec3.atBottomCenterOf(second).add(0,1,0),28);
            h.assertTrue(RedSand.progress(p)==4,"Unarmed override works on the second sentry");
            var vex=RedSand.target(p);
            if (world.getDifficulty()!=Difficulty.PEACEFUL) {
                lock(p,vex.south(3),Vec3.atBottomCenterOf(vex).add(0,1.3,0),44);
                var blades=world.getEntitiesOfClass(SaberDuelist.class,new AABB(vex).inflate(14));
                h.assertTrue(RedSand.progress(p)==4 && blades.size()==1,"Alarm blocks reboot with exactly one opponent");
                var kesh=blades.get(0);
                h.assertTrue(kesh.paired() && kesh.getTarget()==p && !kesh.shouldBeSaved(),"Kesh is assigned to the pilot");
                h.assertTrue(kesh.hurt(p.damageSources().playerAttack(p),200),"Defeat Kesh");
                kesh.discard();
                h.assertFalse(RedSand.task(p).contains("Kesh"),"Duel completion persists");
            }
            lock(p,vex.south(3),Vec3.atBottomCenterOf(vex).add(0,1.3,0),40);
            h.assertTrue(RedSand.progress(p)==5,"Reboot Vex");
            p.moveTo(Vec3.atBottomCenterOf(Geonosis.PORT));
            p.setOnGround(true);
            RedSand.tick(p);
            h.assertFalse(RedSand.done(p),"Returning directly to the port cannot bypass the scans");
            for (int z : new int[]{99,117,135}) {
                h.assertTrue(RedSand.target(p).getZ()==z,"Current scan at "+z);
                p.moveTo(.5,73,z+.5);
                p.setOnGround(true);
                p.setShiftKeyDown(false);
                RedSand.tick(p);
                h.assertTrue(RedSand.target(p).getZ()==z,"Standing upright cannot clear a scan");
                if (z==117) {
                    p.moveTo(.5,74,z+.5);
                    p.setOnGround(false);
                } else p.setShiftKeyDown(true);
                RedSand.tick(p);
            }
            p.moveTo(Vec3.atBottomCenterOf(Geonosis.PORT));
            p.setOnGround(true);
            RedSand.tick(p);
            h.assertTrue(RedSand.done(p),"Extract the recording at the pad");
        } finally {
            world.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }

    @GameTest(template="arena", batch="praxis_stealth")
    public static void jamBothSentries(GameTestHelper h) {
        var world=Galaxy.level(h.getLevel().getServer(),Geonosis.WORLD);
        var p=CampaignTests.actor(world,Campaign.Stage.KNIGHT);
        try {
            Campaign.data(p).putInt("redSand",2);
            for (int i=0;i<2;i++) {
                var at=RedSand.target(p);
                world.getChunkAt(at);
                lock(p,at.south(3),Vec3.atBottomCenterOf(at).add(0,1,0),28);
            }
            var vex=RedSand.target(p);
            lock(p,vex.south(3),Vec3.atBottomCenterOf(vex).add(0,1.3,0),40);
            h.assertTrue(RedSand.progress(p)==5,"Two quiet overrides let Vex escape without a duel");
        } finally { CampaignTests.discard(p); }
        h.succeed();
    }
}
