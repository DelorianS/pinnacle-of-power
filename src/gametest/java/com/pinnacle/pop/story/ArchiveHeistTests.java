package com.pinnacle.pop.story;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class ArchiveHeistTests {
    private static void walkable(GameTestHelper h, ServerPlayer p, BlockPos pos) {
        var level=p.serverLevel();
        h.assertTrue(level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP)
                && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()), "Must be walkable at "+pos);
    }

    private static void stand(GameTestHelper h, ServerPlayer p, BlockPos pos) {
        walkable(h,p,pos);
        p.moveTo(Vec3.atBottomCenterOf(pos));
        p.setOnGround(true);
    }

    private static void scan(ServerPlayer p, Vec3 at, boolean held) {
        Vec3 ray=at.subtract(p.getEyePosition());
        p.setYRot((float)Math.toDegrees(Math.atan2(-ray.x,ray.z)));
        p.setXRot((float)-Math.toDegrees(Math.atan2(ray.y,ray.horizontalDistance())));
        p.setShiftKeyDown(held);
        p.tickCount++;
        ArchiveHeist.tick(p);
    }

    private static void press(ServerPlayer p, int lane) {
        var point=new Vec3(231.5,86.6,.5+3.5*lane);
        scan(p,point,false);
        scan(p,point,true);
    }

    @GameTest(template="arena",batch="chronicle")
    public static void recoverStarChart(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var city=Galaxy.level(server,Coruscant.CITY);
        // This pilot's sequence is Left, Right, Middle.
        var p=new ServerPlayer(server,city,new GameProfile(new UUID(7,7),"Archivist")) {
            @Override public boolean hasDisconnected() { return false; }
        };
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        Campaign.data(p).putString("stage",Campaign.Stage.KNIGHT.name());
        city.addNewPlayer(p);
        try {
            stand(h,p,ArchiveHeist.LANDING);
            var lens=new Vec3(192.5,96.5,.5);
            for(int i=0;i<30;i++) scan(p,lens,true);
            h.assertTrue(ArchiveHeist.progress(p)==0,"No remote scan");
            stand(h,p,ArchiveHeist.target(p));
            for(int i=0;i<20;i++) scan(p,lens,true);
            h.assertTrue(ArchiveHeist.progress(p)==1 && ArchiveHeist.dialogue(p).contains("Left → Right → Middle"),
                    "The crystal reveals a reproducible code");
            stand(h,p,ArchiveHeist.target(p));
            press(p,-1); press(p,0); press(p,1);
            h.assertTrue(ArchiveHeist.progress(p)==1,"An out-of-order replay must fail");
            press(p,-1); press(p,1); press(p,0);
            h.assertTrue(ArchiveHeist.progress(p)==2,"Replay opens the security route");

            for(int x : new int[]{170,151}) {
                var start=new BlockPos(x,85,0);
                for(int i=0;i<=19;i++) walkable(h,p,start.west(i));
                h.assertTrue(ArchiveHeist.target(p).equals(start),"Start at the last checkpoint");
                stand(h,p,start);
                for(int i=0;i<=60;i++) scan(p,lens,false);
                h.assertTrue(ArchiveHeist.target(p).equals(start.west(19)),"A new scan must start");
                stand(h,p,start.west(1));
                scan(p,lens,false);
                h.assertTrue(ArchiveHeist.target(p).equals(start),"Moving on red loses only this stretch");

                stand(h,p,start);
                for(int i=0;i<110;i++) {
                    if(i>0 && i%80<40) {
                        p.moveTo(p.position().add(-.25,0,0));
                        p.setOnGround(true);
                    }
                    scan(p,lens,false);
                }
            }
            h.assertTrue(ArchiveHeist.progress(p)==3,"Both motion sensors cleared");
            stand(h,p,ArchiveHeist.target(p));
            for(int i=0;i<150;i++) scan(p,new Vec3(89.5,86.9,.5),true);
            h.assertFalse(ArchiveHeist.done(p),"A stationary gaze must not recover Vex");
            for(int i=0;i<56;i++) scan(p,ArchiveHeist.signal(p.tickCount+1),true);
            h.assertTrue(ArchiveHeist.done(p),"Tracking the reply completes the chart");
        } finally {
            Campaign.clear(p);
            city.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }
}
