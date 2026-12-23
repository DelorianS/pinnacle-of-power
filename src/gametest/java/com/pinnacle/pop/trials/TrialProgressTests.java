package com.pinnacle.pop.trials;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.SaberDuelist;
import net.minecraftforge.event.TickEvent;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.space.Credits;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.pinnacle.pop.trials.JediTrials.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class TrialProgressTests {
    private static ServerPlayer apprentice(GameTestHelper h, String name) {
        return apprentice(h.getLevel(),name);
    }

    private static ServerPlayer apprentice(net.minecraft.server.level.ServerLevel world, String name) {
        var p=new ServerPlayer(world.getServer(),world,new GameProfile(UUID.randomUUID(),name));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        },p);
        p.moveTo(.5,96,22.5);
        return p;
    }

    private static void focus(ServerPlayer p,net.minecraft.world.phys.Vec3 target,int ticks) {
        var aim=target.subtract(p.getEyePosition());
        p.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
        p.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
        var event=new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END,p);
        var trials=new JediTrials();
        for (int i=0;i<ticks;i++) {
            p.tickCount++;
            p.setShiftKeyDown(i!=0);
            trials.tick(event);
        }
    }

    @GameTest(template="arena",batch="jedi_trials")
    public static void theGathering(GameTestHelper h) {
        var ice=com.pinnacle.pop.space.Galaxy.level(h.getLevel().getServer(),TrialGenerator.ILUM);
        for (int side=0;side<2;side++) {
            var p=apprentice(ice,"Gather"+side);
            var story=new net.minecraft.nbt.CompoundTag();
            story.putString("stage","INITIATE");
            com.pinnacle.pop.power.PowerData.root(p).put("chronicle",story);
            ice.addNewPlayer(p);
            try {
                p.moveTo(.5,96,22.5);
                p.setOnGround(true);
                var lens=net.minecraft.world.phys.Vec3.atCenterOf(Ilum.FOCUS);
                focus(p,lens,33);
                h.assertTrue(stage(p)==Stage.KYBER,"Blue lens attunes from the mosaic");
                var center=net.minecraft.world.phys.Vec3.atBottomCenterOf(Ilum.DAIS);
                var prism=net.minecraft.world.phys.Vec3.atCenterOf(side==0?Ilum.LEFT:Ilum.RIGHT);
                p.moveTo(center);
                p.setOnGround(true);
                focus(p,prism,40);
                h.assertTrue(Gathering.step(p)==Gathering.Step.FIRST,"No skipping the sun tiles");
                for (int i=1;i<=3;i++) {
                    var tile=Gathering.step(p).goal();
                    h.assertTrue(ice.getBlockState(tile.below()).isSolid() && ice.isEmptyBlock(tile),"Playable tile "+tile);
                    p.moveTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(tile));
                    p.setOnGround(true);
                    focus(p,prism,1);
                    h.assertTrue(Gathering.step(p).ordinal()==i+1,"Remember each light");
                }
                p.moveTo(center);
                p.setOnGround(true);
                var mirror=net.minecraft.world.phys.Vec3.atBottomCenterOf(Gathering.MIRROR).add(0,1.15,0);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,blade(0,1));
                focus(p,mirror,65);
                h.assertTrue(Gathering.step(p)==Gathering.Step.MIRROR,"Lower the blade");
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.ItemStack.EMPTY);
                focus(p,mirror,61);
                h.assertTrue(Gathering.step(p)==Gathering.Step.BOND,"Face the reflection");
                focus(p,prism,18);
                focus(p,prism,17);
                h.assertTrue(Gathering.step(p)==Gathering.Step.BOND,"Releasing Sneak cancels a partial pull");
                focus(p,prism,33);
                h.assertTrue(Gathering.step(p)==Gathering.Step.FRACTURE && data(p).getInt("crystal")==(side==0 ? 1:6),
                        "Keep the chosen colour while deciding");
                int start=com.pinnacle.pop.power.PowerData.skillPoints(p);
                var choice=net.minecraft.world.phys.Vec3.atBottomCenterOf(side==0?Gathering.DAREN:Gathering.SHARD).add(0,1.15,0);
                focus(p,choice,85);
                h.assertTrue(stage(p)==Stage.FORGE && Gathering.helped(p)==(side==0) && Gathering.keptShard(p)==(side==1)
                        && com.pinnacle.pop.power.PowerData.skillPoints(p)==start+side,"One outcome per player");
                h.assertTrue(landing(p).equals(Sanctuary.ENTRY),"The chart records the hall after binding");
                h.assertTrue(action(p)==Action.FORGE,"Forge without leaving the dais");
                h.assertTrue(p.position().equals(center),"The Gathering never moves the player");
            } finally { ice.removePlayerImmediately(p,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); }
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="jedi_trials")
    public static void trackTheEye(GameTestHelper h) {
        var ice=com.pinnacle.pop.space.Galaxy.level(h.getLevel().getServer(),TrialGenerator.ILUM);
        var chunks=new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int x=9;x<=10;x++) for (int z=0;z<=1;z++) {
            if (ice.setChunkForced(x,z,true)) chunks.add(new net.minecraft.world.level.ChunkPos(x,z));
        }
        h.startSequence().thenWaitUntil(()->{
            for (int x=9;x<=10;x++) for (int z=0;z<=1;z++)
                h.assertTrue(ice.isPositionEntityTicking(new net.minecraft.core.BlockPos(x*16,96,z*16)),"Ring loading");
        }).thenExecute(()->{
            try { checkRemote(h,ice); }
            finally { for (var chunk:chunks) ice.setChunkForced(chunk.x,chunk.z,false); }
        }).thenSucceed();
    }

    private static void checkRemote(GameTestHelper h,net.minecraft.server.level.ServerLevel ice) {
        var p=apprentice(ice,"pivot");
        p.moveTo(160.5,96,14.5,180,0);
        ice.addNewPlayer(p);
        try {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,blade(0,1));
            data(p).putString("stage",Stage.STRIKE.name());
            h.assertTrue(trainingActive(p,0),"Student in the ring");
            TrainingRemote.train(p,Sanctuary.RING,0);
            var eyes=ice.getEntitiesOfClass(TrainingRemote.class,p.getBoundingBox().inflate(8),r->r.student()==p);
            h.assertTrue(eyes.size()==1,"One remote for this apprentice");
            var remote=eyes.get(0);
            for (int i=0;i<3;i++) {
                var start=remote.position();
                h.assertTrue(remote.hurt(p.damageSources().playerAttack(p),2),"Cyan strike "+i);
                if (i==2) break;
                h.assertTrue(stage(p)==Stage.STRIKE && !remote.hurt(p.damageSources().playerAttack(p),2),"No spam strikes");
                for (int k=0;k<16;k++) remote.tick();
                h.assertTrue(remote.open() && start.distanceTo(remote.position())>1,"Remote changes angle");
            }
            h.assertTrue(remote.isRemoved() && stage(p)==Stage.GUARD,"Three clean contacts complete the first lesson");
        } finally { ice.removePlayerImmediately(p,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="jedi_trials")
    public static void callAndResponse(GameTestHelper h) {
        var ice=com.pinnacle.pop.space.Galaxy.level(h.getLevel().getServer(),TrialGenerator.ILUM);
        for (int route=0;route<2;route++) {
            var p=apprentice(ice,"echo"+route);
            try {
                p.moveTo(160.5,96,-23.5,180,0);
                p.setOnGround(true);
                data(p).putString("stage",Stage.COUNCIL.name());
                data(p).putInt("crystal",route==0 ? 1 : 6);
                data(p).putBoolean("shard",route==1);
                request(p,Action.VOW,0);
                focus(p,CouncilEcho.light(1),78);
                focus(p,CouncilEcho.light(1),2);
                h.assertTrue(stage(p)==Stage.COUNCIL,"Wrong first note replays the call");
                focus(p,CouncilEcho.light(1),75);
                for (int note=0;note<3;note++) focus(p,CouncilEcho.light(route==0 ? note : 2-note),2);
                focus(p,CouncilEcho.light(1),70);
                h.assertTrue(stage(p)==Stage.DEFENCE,"Answer the oath on path "+route);
            } finally { ice.removePlayerImmediately(p,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); }
        }
        h.succeed();
    }

    @GameTest(template="arena", batch="jedi_trials")
    public static void kyberMatrix(GameTestHelper h) {
        for (int crystal : new int[]{1,3,6}) for (int form=0; form<3; form++) {
            var item=blade(form,crystal);
            var design=Sabers.Design.values()[form];
            h.assertTrue(item.is(design.item.get()) && item.getCount()==1 && SaberItem.lit(item),
                    "Forge did not issue the chosen hilt");
            h.assertTrue(SaberStyle.read(item.copy()).crystal()==crystal, "Forge lost the chosen crystal");
        }
        h.succeed();
    }

    @GameTest(template="arena", batch="jedi_trials")
    public static void defenceRewards(GameTestHelper h) {
        var a=apprentice(h,"CrewA");
        var b=apprentice(h,"CrewB");
        data(a).putString("stage",Stage.DEFENCE.name());
        finish(a,7);
        h.assertTrue(stage(a)==Stage.DEFENCE && Credits.get(a)==0, "A failed defence paid out");
        finish(a,8);
        h.assertTrue(stage(a)==Stage.KNIGHT && Credits.get(a)==350, "First win missing");
        finish(a,13);
        finish(a,3);
        h.assertTrue(data(a).getInt("best")==13 && Credits.get(a)==350, "Replay lost best score or repeated bonus");
        h.assertTrue(stage(b)==Stage.FOCUS && Credits.get(b)==0 && !data(b).contains("best"),
                "Victory leaked to a bystander");
        h.succeed();
    }

    @GameTest(template="arena",batch="jedi_trials")
    public static void evacuationRelay(GameTestHelper h) {
        var route=new StormSiege.Relays();
        for (boolean east:new boolean[]{true,false}) {
            route.reset(east);
            var first=net.minecraft.world.phys.Vec3.atBottomCenterOf(route.target());
            h.assertTrue(!route.complete() && first.x==(east ? 14.5 : -13.5),"Fresh relay assignment");
            int time=900;
            h.assertTrue(route.reach(first.add(0,0,-14),time)==0,"No credit out of order");
            time-=route.reach(first,time);
            h.assertTrue(time==700 && route.reach(first,time)==0,"A relay triggers once for the whole group");
            time-=route.reach(net.minecraft.world.phys.Vec3.atBottomCenterOf(route.target()),time);
            h.assertTrue(route.target().getZ()==-14 && time==500,"North comes last");
            var north=net.minecraft.world.phys.Vec3.atBottomCenterOf(route.target());
            if (east) time=75;
            time-=route.reach(north,time);
            h.assertTrue(route.complete() && time==(east ? 1 : 300) && route.reach(north,time)==0,
                    "Save up to 30 seconds, preserve the final survival check");
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="praxis_storm")
    public static void praxisBoardsKamino(GameTestHelper h) {
        var level=com.pinnacle.pop.space.Galaxy.level(h.getLevel().getServer(),TrialGenerator.KAMINO);
        // The shuttles land on both sides of the chunk boundaries. Wait for live entities on every pad.
        var chunks=new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int x=-2;x<=1;x++) for (int z=-2;z<=1;z++)
            if (level.setChunkForced(x,z,true)) chunks.add(new net.minecraft.world.level.ChunkPos(x,z));
        h.startSequence().thenWaitUntil(()->{
            for (int x=-2;x<=1;x++) for (int z=-2;z<=1;z++)
                h.assertTrue(level.isPositionEntityTicking(new net.minecraft.core.BlockPos(x*16,96,z*16)),"Kamino loading");
        }).thenExecute(()->{
            try { checkBoarding(h,level); }
            finally { for (var chunk:chunks) level.setChunkForced(chunk.x,chunk.z,false); }
        }).thenSucceed();
    }

    private static void checkBoarding(GameTestHelper h,net.minecraft.server.level.ServerLevel level) {
        var p=apprentice(level,"Storm");
        p.moveTo(.5,96,.5);
        var event=new TickEvent.ServerTickEvent(TickEvent.Phase.END,()->true,level.getServer());
        var siege=new StormSiege();
        StormSiege.join(p);
        try {
            for (int i=0;i<321;i++) siege.tick(event);
            var blades=level.getEntitiesOfClass(SaberDuelist.class,p.getBoundingBox().inflate(36));
            h.assertTrue(blades.size()==1 && blades.get(0).getTarget()==p,"Wave two brings a Praxis runner");
            var runner=blades.get(0);
            for (int i=0;i<520;i++) siege.tick(event);
            h.assertTrue(level.getEntitiesOfClass(SaberDuelist.class,p.getBoundingBox().inflate(36)).size()==1,
                    "Never stack duelists");
            StormSiege.leave(p);
            h.assertTrue(runner.isRemoved(),"Evacuation clears the opponent");
        } finally { StormSiege.leave(p); }
    }
}
