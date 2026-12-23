package com.pinnacle.pop.law;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.item.JediCloak;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.Helmets;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.space.Galaxy;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class PoliceTests {
    static ServerPlayer visitor(ServerLevel level,BlockPos at) {
        level.getChunkAt(at);
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Traveller"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet,PacketSendListener listener) {}
        },p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(Vec3.atBottomCenterOf(at));
        level.addNewPlayer(p);
        return p;
    }

    private static void loadPort(ServerLevel level,BlockPos at,boolean load) {
        var center=new ChunkPos(at);
        for (int x=-2;x<=1;x++) for (int z=-2;z<=1;z++)
            level.setChunkForced(center.x+x,center.z+z,load);
    }

    private static void assault(GameTestHelper h,ServerPlayer p) {
        var civilian=Species.ITHORIAN_BOTANIST.type().create(p.level());
        civilian.moveTo(p.position().add(2,0,0));
        p.serverLevel().addFreshEntity(civilian);
        try {
            h.assertTrue(civilian.hurt(p.damageSources().playerAttack(p),3),"Assault landed");
        } finally { civilian.discard(); }
    }

    @GameTest(template="arena",batch="watch_tip")
    public static void watchTip(GameTestHelper h) {
        var l=Galaxy.level(h.getLevel().getServer(),Naboo.WORLD);
        var target=visitor(l,Naboo.PORT);
        var witness=visitor(l,Naboo.PORT.east(3));
        try {
            var r=Police.record(target);
            r.putInt("level",2);
            target.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Helmets.CUSTOM_HELMET.get()));
            Police.report(witness);
            h.assertFalse(r.contains("tip"),"A tip cannot defeat a disguise");
            target.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
            Police.report(witness);
            h.assertTrue(r.hasUUID("tip") && r.getUUID("tip").equals(witness.getUUID()),"Witness not recorded");
            int credits=com.pinnacle.pop.space.Credits.get(witness);
            Custody.begin(target,r,Police.FORCED);
            Police.settleTip(target,r);
            h.assertTrue(com.pinnacle.pop.space.Credits.get(witness)==credits+500,"Reward must pay exactly once");
        } finally { target.discard();witness.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="cover")
    public static void disguise(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Naboo.WORLD);
        var p=visitor(level,Naboo.PORT);
        try {
            var enemy=ModEntities.B1.get().create(level);
            enemy.hurt(p.damageSources().playerAttack(p),4);
            h.assertFalse(Police.wanted(p),"Fighting a droid is legal");
            assault(h,p);
            h.assertTrue(Police.identifiable(p) && Police.heat(Police.record(p))==1,"First assault opens a warrant");
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Helmets.CUSTOM_HELMET.get()));
            h.assertFalse(Police.identifiable(p),"A clean mask hides an existing warrant");
            assault(h,p);
            h.assertTrue(Police.identifiable(p),"Crime in the mask identifies the wearer");
            p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Helmets.CUSTOM_HELMET.get()));
            h.assertTrue(Police.identifiable(p),"Swapping for a fresh stack cannot reset flagged cover");
            p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Arsenal.CLOAK.get()));
            Arsenal.CLOAK.get().use(level,p,InteractionHand.MAIN_HAND);
            h.assertTrue(JediCloak.appearance(p)>=0 && !Police.identifiable(p),"Cloak in its own equipment slot");
            assault(h,p);
            h.assertTrue(Police.identifiable(p) && Police.burned(Police.record(p))==3,"Both disguises recorded");
            JediCloak.change(p,1024);
            h.assertTrue(Police.identifiable(p),"Changing the hood cannot clear the warrant");
            var copy=visitor(level,Naboo.PORT.south(6));
            try {
                Police.clone(new PlayerEvent.Clone(copy,p,true));
                h.assertTrue(Police.burned(Police.record(copy))==3 && Police.wanted(copy),"Death preserves the case");
            } finally { copy.discard(); }
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="custody")
    public static void service(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var p=visitor(level,Coruscant.PORT);
        try {
            PlayerIdentity.addCrime(p,"Historical report");
            h.assertFalse(Police.wanted(p),"Historical records do not reissue warrants");
            PlayerIdentity.chargeSpice(p,"Coruscant");
            h.assertTrue(Police.identifiable(p),"Customs dispatch");
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Helmets.CUSTOM_HELMET.get()));
            h.assertFalse(Police.identifiable(p),"Clean disguise hides from customs patrols");
            PlayerIdentity.chargeSpice(p,"Coruscant");
            h.assertTrue(Police.identifiable(p),"A second customs bust flags the mask");
            p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
            PlayerIdentity.clearSpiceCharges(p);
            h.assertFalse(Police.wanted(p),"A bribe closes a customs-only case");
            assault(h,p);
            PlayerIdentity.chargeSpice(p,"Naboo");
            PlayerIdentity.clearSpiceCharges(p);
            h.assertTrue(Police.wanted(p),"Bribes leave violent charges alone");
            PlayerIdentity.chargeSpice(p,"Naboo");
            h.assertTrue(p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"surrender")==1,
                    "Player can surrender on safe ground");
            var r=Police.record(p);
            h.assertTrue(r.getInt("custody")==45*20 && r.contains("prison") && Prison.inside(p.blockPosition()),
                    "Voluntary intake in the Republic Prison");
            h.assertFalse(Police.identifiable(p),"Guards stand down at once");
            h.assertFalse(p.hurt(p.damageSources().generic(),2),"Protection during detention");
            var resident=Species.SELN_SURVEYOR.type().create(level);
            h.assertFalse(resident.hurt(p.damageSources().playerAttack(p),5),"Cannot attack in custody");
            for(int i=0;i<45*20-1;i++) Custody.hold(p,r);
            h.assertTrue(Police.detained(p),"Hold until last tick");
            Custody.hold(p,r);
            h.assertFalse(Police.detained(p) || Police.wanted(p),"Released on time");
            h.assertTrue(p.blockPosition().equals(Coruscant.PORT),"Returned to booking site");
            h.assertTrue(PlayerIdentity.crimes(p).contains("Historical report")
                    && PlayerIdentity.crimes(p).stream().noneMatch(PlayerIdentity::spiceCharge),"Only active spice charges removed");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="stuns")
    public static void apprehend(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Naboo.WORLD);
        loadPort(level,Naboo.PORT,true);
        var p=visitor(level,Naboo.PORT);
        var other=visitor(level,Naboo.PORT.east(2));
        h.runAfterDelay(25,()->{
            var guard=ModEntities.NABOO_SECURITY.get().create(level);
            guard.moveTo(p.position().add(4,0,0));
            level.addFreshEntity(guard);
            try {
                assault(h,p);
                var r=Police.record(p);
                h.assertTrue(Constable.dispatch(p,1,r,Police.clock(p)) && guard.canStun(p),"Visible patrol assigned");
                h.assertFalse(guard.canStun(other),"Bystanders cannot be stunned");
                float health=p.getHealth(), bystander=other.getHealth();
                // Fire through the bystander twice. Cover put on mid-flight must stop the first shot.
                var aim=p.getBoundingBox().getCenter().subtract(guard.getEyePosition().add(0,-.14,0)).normalize();
                for (int i=0;i<2;i++) {
                    var shot=PlasmaBolt.fire(guard,aim,0,0xA980FF,0,1.5f,0,Arsenal.PULSE.get(),0);
                    if (i==0) p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Helmets.CUSTOM_HELMET.get()));
                    for (int t=0;t<5 && !shot.isRemoved();t++) shot.tick();
                    if (!shot.isRemoved()) shot.discard();
                    p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
                    h.assertTrue(r.getInt("stun")==i && other.getHealth()==bystander,"Projectile respects cover and bystanders");
                }
                for(int i=2;i<=4;i++) {
                    r.remove("nextStun");
                    guard.hit(p);
                    guard.hit(p);
                    h.assertTrue(r.getInt("stun")==i,"One pip per volley");
                }
                h.assertTrue(Police.detained(p) && r.getInt("custody")==440 && p.getHealth()==health,"Nonlethal capture");
                h.assertFalse(guard.canStun(p),"Late shots cannot extend a sentence");
                var packet=new WatchUpdate(WatchUpdate.Phase.HELD,0,0,22,false,false);
                var buf=new FriendlyByteBuf(Unpooled.buffer());
                try {
                    packet.encode(buf);
                    h.assertTrue(packet.equals(WatchUpdate.decode(buf)) && !buf.isReadable(),"Private HUD packet");
                } finally { buf.release(); }
            } finally {
                guard.discard();
                other.discard();
                p.discard();
                loadPort(level,Naboo.PORT,false);
            }
            h.succeed();
        });
    }

    @GameTest(template="arena",batch="resisting")
    public static void resisting(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var p=visitor(level,Coruscant.PORT);
        var guard=ModEntities.CORUSCANT_GUARD.get().create(level);
        guard.moveTo(p.position().add(2,0,0));
        level.addFreshEntity(guard);
        try {
            h.assertTrue(guard.hurt(p.damageSources().playerAttack(p),3),"Guard can be fought");
            var r=Police.record(p);
            h.assertTrue(Police.heat(r)==2,"Officer assault raises alert");
            guard.hurt(p.damageSources().playerAttack(p),200);
            h.assertTrue(!guard.isAlive() && Police.heat(r)==3,"Killing a guard raises alert to maximum");
            h.assertTrue(PlayerIdentity.crimes(p).stream().anyMatch(s -> s.startsWith("Homicide")),"Incident recorded");
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Helmets.CUSTOM_HELMET.get()));
            for (int i=0;i<149;i++) Police.pulse(p,r);
            h.assertTrue(Police.wanted(p),"Maximum alert persists for 75s");
            Police.pulse(p,r);
            h.assertFalse(Police.wanted(p),"Maximum alert can be evaded");
        } finally { guard.discard(); p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="escaped")
    public static void escaped(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var p=visitor(level,Coruscant.PORT);
        try {
            assault(h,p);
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Helmets.CUSTOM_HELMET.get()));
            var r=Police.record(p);
            for(int i=0;i<89;i++) Police.pulse(p,r);
            h.assertTrue(Police.wanted(p) && !Police.identifiable(p),"Hiding buys time without erasing the case");
            Police.pulse(p,r);
            h.assertFalse(Police.wanted(p),"Escaped after 45 seconds");
            h.assertTrue(!PlayerIdentity.crimes(p).isEmpty(),"History retained");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="underworld_escape",timeoutTicks=240)
    public static void underworldEscape(GameTestHelper h) {
        var city=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var platform=new BlockPos(96,-57,26);
        boolean forced=city.setChunkForced(6,1,true);
        h.startSequence().thenWaitUntil(()->h.assertTrue(city.isPositionEntityTicking(platform),"Platform loading"))
                .thenExecute(()->{
                    var p=visitor(city,platform);
                    var guard=ModEntities.CORUSCANT_GUARD.get().create(city);
                    try {
                        guard.moveTo(p.position().add(3,0,0));
                        city.addFreshEntity(guard);
                        assault(h,p);
                        PlayerIdentity.chargeSpice(p,"Coruscant");
                        var r=Police.record(p);
                        r.putInt("level",3);
                        r.remove("dispatch");
                        Police.pulse(p,r);
                        h.assertTrue(guard.canStun(p) && r.getInt("lost")==0,"Close inspector can still arrest");
                        guard.moveTo(p.position().add(7,0,0));
                        h.assertFalse(guard.canStun(p),"Stun bolts cannot follow out of inspection range");
                        h.assertTrue(Custody.canHold(p),"Landing on the Night Line platform");
                        r.putInt("stun",Police.STUN_LIMIT);
                        r.putLong("decay",Police.clock(p)+85);
                        Police.pulse(p,r);
                        h.assertTrue(!Police.detained(p) && r.getInt("stun")==0,"Lost patrol cannot arrest on landing");
                        for (int i=1;i<7;i++) Police.pulse(p,r);
                        h.assertTrue(r.getInt("level")==3 && !r.contains("dispatch"),"No reinforcements during search");
                        Police.pulse(p,r);
                        h.assertTrue(r.getInt("level")==0 && Police.warrant(p)==1 && r.getBoolean("spice"),
                                "Four seconds clears even a maximum alert, preserving customs");
                        PlayerIdentity.clearSpiceCharges(p);
                        h.assertTrue(!Police.wanted(p) && !PlayerIdentity.crimes(p).isEmpty(),"Assault remains on file");
                    } finally {
                        guard.discard();
                        p.discard();
                        if (forced) city.setChunkForced(6,1,false);
                    }
                }).thenSucceed();
    }

    @GameTest(template="arena",batch="police_dispatch",timeoutTicks=240)
    public static void deployment(GameTestHelper h) {
        var server=h.getLevel().getServer();
        var city=Galaxy.level(server,Coruscant.CITY);
        var naboo=Galaxy.level(server,Naboo.WORLD);
        loadPort(city,Coruscant.PORT,true);
        loadPort(naboo,Naboo.PORT,true);
        var captain=visitor(city,Coruscant.PORT);
        var runner=visitor(naboo,Naboo.PORT);
        for (var p : new ServerPlayer[]{captain,runner}) {
            assault(h,p);
        }
        h.runAfterDelay(70,()->{
            try {
                for (var p : new ServerPlayer[]{captain,runner}) {
                    var r=Police.record(p);
                    Police.pulse(p,r);
                    var nearby=p.level().getEntitiesOfClass(Constable.class,p.getBoundingBox().inflate(40));
                    h.assertTrue(nearby.stream().anyMatch(g->g.cloneGuard()==(p==captain) && g.canStun(p)),
                            "Correct assigned patrol on "+p.level().dimension().location());
                }
            } finally {
                for (var p : new ServerPlayer[]{captain,runner}) {
                    p.level().getEntitiesOfClass(Constable.class,new AABB(p.blockPosition()).inflate(64)).forEach(Entity::discard);
                    loadPort(p.serverLevel(),p==captain ? Coruscant.PORT : Naboo.PORT,false);
                    p.discard();
                }
            }
            h.succeed();
        });
    }
}
