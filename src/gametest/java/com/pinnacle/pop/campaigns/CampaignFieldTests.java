package com.pinnacle.pop.campaigns;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.space.Galaxy;
import com.pinnacle.pop.story.Campaign;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.*;
import static com.pinnacle.pop.campaigns.Briefing.*;
import static com.pinnacle.pop.story.Campaign.Stage.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class CampaignFieldTests {
    private static ServerPlayer soldier(ServerLevel level,Campaign.Stage stage) {
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),stage.name())) {
            @Override public boolean hasDisconnected() { return false; }
        };
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        var tag=new CompoundTag();
        tag.putString("stage",stage.name());
        PowerData.root(p).put("chronicle",tag);
        level.addNewPlayer(p);
        return p;
    }
    private static void stand(ServerPlayer p,BlockPos at) {
        p.moveTo(Vec3.atBottomCenterOf(at));
        p.setOnGround(true);
    }
    private static void drop(ServerPlayer p) {
        Campaigns.leave(p,"Test cleanup");
        p.serverLevel().removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
    }

    @GameTest(template="arena",batch="campaigns")
    public static void ordersAndRanks(GameTestHelper h) {
        var p=soldier(h.getLevel(),SMUGGLER);
        try {
            for (var stage:Campaign.Stage.values()) {
                PowerData.root(p).getCompound("chronicle").putString("stage",stage.name());
                var pass=contract(p);
                h.assertTrue(pass.allows(Side.REPUBLIC)==EnumSet.of(INITIATE,PADAWAN,KNIGHT,LIGHT,MASTER,SMUGGLER).contains(stage),"Republic "+stage);
                h.assertTrue(pass.allows(Side.SEPARATISTS)==EnumSet.of(HUNTER,SITH,SMUGGLER).contains(stage),"Separatists "+stage);
            }
            var missions=new HashSet<List<Order>>();
            for (int seed=0;seed<80;seed++) {
                var plan=Briefing.roll(seed);
                h.assertTrue(plan.equals(Briefing.roll(seed)) && new HashSet<>(plan.orders()).size()==3,"Stable unique orders");
                missions.add(plan.orders());
            }
            h.assertTrue(missions.size()>20,"Vary mission mix and order");
            h.assertTrue(Operation.score(3,true,270,Tier.PATROL)==100 && Operation.score(2,false,45,Tier.PATROL)==60,"Rank calculation");
            var buf=new FriendlyByteBuf(Unpooled.buffer());
            try {
                var menu=new WarTable.Menu(WarTable.Mode.BRIEF,Contract.FREE,3,100,23,Side.SEPARATISTS,Tier.SIEGE,"test");
                var view=new WarTable.Pulse(Geonosis.WORLD,Side.REPUBLIC,183,2,6,3,true,8,
                        List.of(new WarTable.Mark(Order.COMMAND,Geonosis.PORT,58)),List.of(BlockPos.ZERO));
                menu.write(buf); view.write(buf);
                h.assertTrue(menu.equals(WarTable.Menu.read(buf)) && view.equals(WarTable.Pulse.read(buf))
                        && !buf.isReadable(),"Briefing and combat snapshots");
            } finally { buf.release(); }
        } finally { drop(p); }
        h.succeed();
    }

    private static ServerLevel ground(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Geonosis.WORLD);
        for (int x=-3;x<=3;x++) for (int z=6;z<=12;z++) level.getChunk(x,z);
        return level;
    }
    @GameTest(template="arena",batch="campaign_deployment")
    public static void cooperativeDeployment(GameTestHelper h) {
        var level=ground(h);
        var player=soldier(level,HUNTER);
        var friend=soldier(level,SMUGGLER);
        var stranger=soldier(level,KNIGHT);
        try {
            stand(player,Geonosis.PORT);
            stand(friend,Geonosis.PORT.east(1));
            stand(stranger,Geonosis.PORT.west(1));
            var home=player.position();
            h.assertTrue(Campaigns.start(player,Side.REPUBLIC,Tier.PATROL)==0,"Career restriction at deployment");
            h.assertTrue(Campaigns.start(player,Side.SEPARATISTS,Tier.SIEGE)==0,"No skipping tiers");
            h.assertTrue(Campaigns.start(player,Side.SEPARATISTS,Tier.PATROL)==1,"Deploy on Geonosis");
            var op=Campaigns.active(player);
            h.assertTrue(player.position().equals(home) && op!=null && op.field.posts().size()==4,"Open field without moving anyone");
            h.assertTrue(Campaigns.join(stranger)==0 && Campaigns.join(friend)==1,"Validate co-op sides");
            var ally=op.units.stream().filter(FrontTrooper::ally).findFirst().orElseThrow();
            var hostile=op.units.stream().filter(u->!u.ally()).findFirst().orElseThrow();
            h.assertTrue(ally.getType()==FrontTrooper.DROID.get() && hostile.getType()==FrontTrooper.CLONE.get(),"Inverted armies");
            h.assertTrue(hostile.opposes(player) && hostile.opposes(ally) && !hostile.opposes(stranger),"Squad targets only");
            h.assertTrue(!ally.hurt(level.damageSources().playerAttack(player),20)
                    && !hostile.hurt(level.damageSources().playerAttack(stranger),20),"No friendly fire or outside kills");
            PowerData.root(friend).getCompound("chronicle").putString("stage","KNIGHT");
            op.tick();
            h.assertTrue(!op.contains(friend),"Leave on allegiance change");
            PowerData.root(friend).getCompound("chronicle").putString("stage","SMUGGLER");
            int defenders=op.units.size();
            h.assertTrue(Campaigns.join(friend)==0 && op.units.size()==defenders,"No repeated join reinforcements");
            Campaigns.leave(player,"Extract");
            h.assertTrue(op.closed && op.units.stream().allMatch(Entity::isRemoved) && Campaigns.wins(player)==0,"Withdrawal cleans units, no pay");
        } finally { drop(stranger); drop(friend); drop(player); }
        h.succeed();
    }

    @GameTest(template="arena",batch="campaign_victory")
    public static void scoreAndRepeat(GameTestHelper h) {
        var level=ground(h);
        var p=soldier(level,PADAWAN);
        var idle=soldier(level,SMUGGLER);
        try {
            var seen=EnumSet.noneOf(Order.class);
            int runs=0;
            for (int seed=0;seed<50 && (seen.size()<5 || runs<2);seed++) {
                if (runs>0 && seen.containsAll(Briefing.roll(seed).orders())) continue;
                stand(p,Geonosis.PORT);
                stand(idle,Geonosis.PORT.west(2));
                var field=Battlefield.survey(level,Geonosis.PORT,new Random(seed));
                h.assertTrue(field!=null,"Find routes for seed "+seed);
                var op=new Operation(p,Side.REPUBLIC,Tier.PATROL,field,seed);
                try {
                    h.assertTrue(op.deploy(),"Field clear for deployment");
                    op.join(idle);
                    var first=op.objectives.get(0).guard.get(0);
                    h.assertTrue(first.getType()==FrontTrooper.DROID.get(),"Republic faces B1s");
                    first.hurt(level.damageSources().playerAttack(p),200);
                    stand(p,field.intel());
                    p.setShiftKeyDown(true);
                    op.tick();
                    h.assertTrue(op.intel,"Cipher recovered");
                    p.setHealth(8);
                    for (var point:op.objectives) {
                        seen.add(point.order);
                        stand(p,point.post.at());
                        switch (point.order) {
                            case BUNKER, BATTERY -> {
                                for (var u:point.guard) if (u.isAlive()) u.hurt(level.damageSources().playerAttack(p),200);
                            }
                            case CELL -> { op.tick(); stand(p,field.rally()); }
                            case RELAY, BEACON -> { for (int i=0;i<60 && !point.secured;i++) op.tick(); }
                            default -> throw new AssertionError(point.order);
                        }
                        op.tick();
                        h.assertTrue(point.secured,"Can complete "+point.order);
                        if (op.secured()==1) h.assertTrue(p.getHealth()>=14,"Patrol medics help before the first duel");
                        if (op.secured()>=2) h.assertTrue(op.commander!=null,"Two posts expose command");
                    }
                    h.assertTrue(op.duelist!=null && op.duelist.paired() && op.duelist.getName().getString().contains("Praxis"),
                            "Each patrol deploys a Praxis twin blade");
                    h.assertTrue(op.commander.hurt(level.damageSources().playerAttack(p),1000),"Commander vulnerable");
                    op.tick();
                    h.assertTrue(!op.closed,"Must defeat the saber guard too");
                    op.duelist.hurt(level.damageSources().playerAttack(p),500);
                    op.tick();
                    int credits=Credits.get(p);
                    op.tick();
                    h.assertTrue(op.closed && Campaigns.wins(p)==++runs && Campaigns.history(p).getInt("best")==100
                            && Campaigns.best(p,Tier.PATROL)==100 && Campaigns.best(p,Tier.SIEGE)==0
                            && Credits.get(p)==credits && credits>0 && Campaigns.wins(idle)==0,"Pay once per active fighter");
                } finally { op.finish(false,"Cleanup"); }
            }
            h.assertTrue(seen.size()==5 && runs>=2,"All five objectives across repeated deployments");
        } finally { drop(idle); drop(p); }
        h.succeed();
    }

    @GameTest(template="arena",batch="campaign_combat")
    public static void blasterAndEvacuation(GameTestHelper h) {
        var level=ground(h);
        // A loaded terrain chunk need not have a live entity index for projectile collision yet.
        var pad=new net.minecraft.world.level.ChunkPos(Geonosis.PORT);
        boolean added=level.setChunkForced(pad.x,pad.z,true);
        h.startSequence().thenWaitUntil(()->h.assertTrue(level.isPositionEntityTicking(Geonosis.PORT),"Port loading"))
                .thenExecute(()->{
                    try { checkBlaster(h,level); }
                    finally { if (added) level.setChunkForced(pad.x,pad.z,false); }
                }).thenSucceed();
    }

    private static void checkBlaster(GameTestHelper h,ServerLevel level) {
        var p=soldier(level,SMUGGLER);
        try {
            stand(p,Geonosis.PORT);
            h.assertTrue(Campaigns.start(p,Side.SEPARATISTS,Tier.PATROL)==1,"Smuggler takes Separatist contract");
            var op=Campaigns.active(p);
            var enemy=op.units.stream().filter(u->!u.ally()).findFirst().orElseThrow();
            var friend=op.units.stream().filter(FrontTrooper::ally).findFirst().orElseThrow();
            friend.moveTo(p.position().add(0,0,2));
            enemy.moveTo(p.position().add(0,0,5));
            var aim=enemy.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
            var bolt=PlasmaBolt.fire(p,aim,0,0xff3300,12,2,0,Arsenal.PULSE.get(),0,1,1);
            for (int i=0;i<5 && !bolt.isRemoved();i++) bolt.tick();
            h.assertTrue(friend.getHealth()==friend.getMaxHealth() && enemy.getHealth()<enemy.getMaxHealth()
                    && op.members.get(p).damage>0,"A player bolt passes through an ally and credits hostile damage");
            stand(p,Geonosis.PORT.east(82));
            for (int i=0;i<39;i++) op.tick();
            h.assertTrue(!op.closed,"Ten-second grace period");
            op.tick();
            h.assertTrue(op.closed && Campaigns.wins(p)==0 && op.units.stream().allMatch(Entity::isRemoved),
                    "Leaving the area aborts the operation without rewards");
        } finally { drop(p); }
    }

    @GameTest(template="arena",batch="praxis_deployment")
    public static void saberCounterattack(GameTestHelper h) {
        var level=ground(h);
        var p=soldier(level,SITH);
        var stranger=soldier(level,KNIGHT);
        try {
            stand(p,Geonosis.PORT);
            stand(stranger,Geonosis.PORT.west(2));
            Campaigns.history(p).putInt("wins",3);
            h.assertTrue(Campaigns.start(p,Side.SEPARATISTS,Tier.SIEGE)==1,"Sith contract");
            var op=Campaigns.active(p);
            h.assertTrue(op.duelist==null,"Time to assemble the squad");
            // Complete a real capture to trigger the response.
            var point=op.objectives.get(1);
            stand(p,point.post.at());
            p.setShiftKeyDown(true);
            switch (point.order) {
                case BUNKER, BATTERY -> point.guard.forEach(u->u.hurt(level.damageSources().playerAttack(p),200));
                case CELL -> { op.tick(); stand(p,op.field.rally()); }
                case RELAY, BEACON -> point.progress=295;
                default -> throw new AssertionError(point.order);
            }
            op.tick();
            var blade=op.duelist;
            h.assertTrue(blade!=null && blade.master() && blade.getTarget()==p,"Jedi Master intercepts the Sith");
            h.assertTrue(!blade.canAttack(stranger) && !blade.hurt(level.damageSources().playerAttack(stranger),100),
                    "Outsiders neither targeted nor credited");
            h.assertTrue(blade.canAttack(p),"Assigned opponent");
            h.assertFalse(stranger.hurt(level.damageSources().mobAttack(blade),4),"Sweep spares outsiders");
            float before=op.members.get(p).damage;
            blade.hurt(level.damageSources().playerAttack(p),12);
            op.tick();
            h.assertTrue(op.duelist==blade && op.members.get(p).damage>before,"One duel with field credit");
            // A command salvo brackets the squad with visible flank markers for 50 ticks.
            op.objectives.get(0).secured=true;
            op.tick();
            for (int i=0;i<20;i++) op.tick();
            h.assertTrue(op.strikes.size()==3 && op.strikes.contains(p.blockPosition()),"Three Siege warning circles");
            BlockPos center=op.strikes.get(0);
            var flank=op.strikes.get(1);
            var safe=flank.getX()==center.getX() ? center.east(5) : center.south(5);
            stand(p,safe);
            float health=p.getHealth();
            for (int i=0;i<10;i++) op.tick();
            h.assertTrue(op.strikes.isEmpty() && p.getHealth()==health,"Room to dodge the salvo");
            Campaigns.leave(p,"Withdraw");
            h.assertTrue(blade.isRemoved(),"Duelist leaves with the operation");
        } finally { drop(stranger); drop(p); }
        h.succeed();
    }
}
