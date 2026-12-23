package com.pinnacle.pop.entity;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.combat.BlasterHandling;
import com.pinnacle.pop.item.BlasterItem;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class BlasterTests {
    private static ServerPlayer player(GameTestHelper h,BlasterItem gun) {
        var l=h.getLevel();
        var p=new ServerPlayer(l.getServer(),l,new GameProfile(UUID.randomUUID(),"Ranger"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(gun));
        p.setPos(h.absoluteVec(new Vec3(5,4,3)));
        p.setOnGround(true);
        return p;
    }

    @GameTest(template="arena",batch="marksman")
    public static void grouping(GameTestHelper h) {
        var gun=Arsenal.E11_BLASTER.get();
        var p=player(h,gun);
        var stack=p.getMainHandItem();
        var state=new BlasterHandling();
        state.update(p,gun,false);
        float hip=state.cone(p,stack,gun.profile,false);
        for(int i=0;i<6;i++) state.update(p,gun,true);
        float settled=state.cone(p,stack,gun.profile,false);
        h.assertTrue(settled<hip*.1,"Settled carbine");
        BlasterHandling.shot(p,stack,gun.profile,false);
        h.assertTrue(state.cone(p,stack,gun.profile,false)>settled,"First shot widens group");
        h.assertTrue(BlasterHandling.bloom(stack,h.getLevel().getGameTime()+24)==0,"Burst recovery");
        p.setOnGround(false);
        h.assertTrue(state.cone(p,stack,gun.profile,false)>hip,"Jump penalty");
        h.succeed();
    }

    @GameTest(template="arena",batch="marksman")
    public static void cooling(GameTestHelper h) {
        var p=player(h,Arsenal.DL44_BLASTER.get());
        var s=p.getMainHandItem();
        var level=h.getLevel();
        s.getOrCreateTag().putLong("PopCoolAt",level.getGameTime()+70);
        BlasterItem.vent(p);
        h.assertTrue(BlasterItem.venting(p)==s && p.getCooldowns().isOnCooldown(s.getItem()),"Manual vent");
        BlasterItem.vent(p);
        h.assertTrue(BlasterItem.tried(s),"Early attempt spent");
        s.getTag().putLong("PopVentUntil",level.getGameTime()+13);
        BlasterItem.vent(p);
        h.assertTrue(!BlasterItem.venting(p).isEmpty(),"Spamming the key cannot retry");
        var q=player(h,Arsenal.KESTREL.get());
        var gun=q.getMainHandItem();
        gun.getOrCreateTag().putLong("PopCoolAt",level.getGameTime()+95);
        gun.use(level,q,InteractionHand.MAIN_HAND);
        h.assertTrue(BlasterItem.ventLength(gun)==44 && !q.isUsingItem(),"Overheat stops fire");
        gun.getTag().putLong("PopVentUntil",level.getGameTime()+22);
        BlasterItem.vent(q);
        h.assertTrue(BlasterItem.heat(gun,level)==0 && !q.getCooldowns().isOnCooldown(gun.getItem()),"Perfect cooling");
        gun.use(level,q,InteractionHand.MAIN_HAND);
        h.assertTrue(BlasterItem.heat(gun,level)==24,"Heat resumes after vent");
        h.succeed();
    }

    @GameTest(template="arena",batch="marksman")
    public static void bladeCover(GameTestHelper h) {
        var p=player(h,Arsenal.E11_BLASTER.get());
        var fighter=h.spawn(ModEntities.JEDI_KNIGHT.get(),5,4,6);
        fighter.setYRot(180);
        fighter.setXRot(0);
        float hp=fighter.getHealth();
        for(int i=0;i<3;i++) {
            var bolt=ModEntities.BOLT.get().create(h.getLevel());
            bolt.setOwner(p);
            bolt.getPersistentData().putUUID("Gunner",p.getUUID());
            bolt.setPos(fighter.position().add(0,1.7,-1));
            bolt.setDeltaMovement(0,0,2);
            bolt.onHit(new EntityHitResult(fighter));
            if (i==0) {
                h.assertTrue(fighter.getHealth()==hp,"Ready saber turns a frontal bolt");
                var returns=h.getLevel().getEntitiesOfClass(PlasmaBolt.class,fighter.getBoundingBox().inflate(1),
                        b->b.getOwner()==fighter);
                h.assertTrue(returns.size()==1 && returns.get(0).getDeltaMovement().z<0,"Return toward shooter");
                h.assertTrue(returns.get(0).canHitEntity(p),"The return threatens the shooter");
                var bystander=player(h,Arsenal.KESTREL.get());
                h.assertFalse(returns.get(0).canHitEntity(bystander),"Bystanders are safe");
                returns.get(0).discard();
            }
        }
        float loss=hp-fighter.getHealth();
        h.assertTrue(loss>0 && loss<=3.16f,"No crit or rapid-fire immunity bypass through cover: "+loss);
        fighter.tickCount+=12;
        h.assertFalse(fighter.catchBolt(new Vec3(0,0,-1)),"Rear shots cannot be returned");
        h.assertTrue(fighter.catchBolt(new Vec3(0,0,1)),"Ready for the next frontal shot");
        fighter.invulnerableTime=0;
        com.pinnacle.pop.combat.BladeDuel.expose(fighter,p,20);
        var open=ModEntities.BOLT.get().create(h.getLevel());
        open.setOwner(p);
        open.setDeltaMovement(0,0,2);
        open.onHit(new EntityHitResult(fighter));
        h.assertTrue(hp-fighter.getHealth()>loss+6,"A broken guard allows full damage");
        h.succeed();
    }

    @GameTest(template="arena",batch="marksman")
    public static void precision(GameTestHelper h) {
        var l=h.getLevel();
        var p=player(h,Arsenal.E11_BLASTER.get());
        var victim=h.spawnWithNoFreeWill(EntityType.SKELETON,5,4,5);
        var body=victim.position().add(0,.9,-1);
        var head=victim.position().add(0,1.75,-1);
        float health=victim.getHealth();
        for(int i=0;i<2;i++) {
            var b=ModEntities.BOLT.get().create(l);
            b.setOwner(p);
            b.getPersistentData().putUUID("Gunner",p.getUUID());
            b.setPos(body);
            b.setDeltaMovement(0,0,2);
            h.assertTrue(!b.headshot(victim),"Torso");
            b.setPos(head.add(.5,0,0));
            h.assertTrue(!b.headshot(victim),"Inflated hitbox is not a headshot");
            b.setPos(head);
            h.assertTrue(b.headshot(victim),"Head ray");
            if (i==0) b.setPos(body);
            b.onHit(new EntityHitResult(victim));
            if (i==0) h.assertTrue(victim.isAlive() && victim.getHealth()<health,"First bolt");
        }
        h.assertTrue(!victim.isAlive(),"9 plus 13.5 damage from consecutive bolts");
        victim.discard();
        h.succeed();
    }

    @GameTest(template="arena",batch="marksman")
    public static void carbine(GameTestHelper h) {
        var l=h.getLevel();
        var gun=Arsenal.E11_BLASTER.get();
        var p=player(h,gun);
        l.addNewPlayer(p);
        int[] count={0};
        Runnable check=()->l.getEntitiesOfClass(PlasmaBolt.class,p.getBoundingBox().inflate(9),
                b->b.getOwner()==p && !b.isRemoved()).forEach(b->{count[0]++;b.discard();});
        gun.use(l,p,InteractionHand.MAIN_HAND);
        check.run();
        var seq=h.startSequence();
        for(int i=0;i<22;i++) seq=seq.thenIdle(1).thenExecute(()->{p.doTick();check.run();});
        seq.thenExecute(()->{
            p.stopUsingItem();
            l.removePlayerImmediately(p,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            h.assertTrue(count[0]==4,"Expected four E-11 bolts in 22 ticks, got "+count[0]);
        }).thenSucceed();
    }

    @GameTest(template="arena",batch="marksman")
    public static void lance(GameTestHelper h) {
        var l=h.getLevel();
        var gun=Arsenal.AURORA.get();
        var p=player(h,gun);
        var stack=p.getMainHandItem();
        gun.releaseUsing(stack,l,p,gun.getUseDuration(stack)-22);
        var b=l.getEntitiesOfClass(PlasmaBolt.class,p.getBoundingBox().inflate(3),v->v.getOwner()==p).get(0);
        h.assertTrue(b.position().distanceTo(p.getEyePosition())<.001,"Single barrel aligned");
        h.assertTrue(b.getDeltaMovement().length()>3,"Charge velocity");
        var target=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,4,5);
        float health=target.getHealth();
        b.onHit(new EntityHitResult(target));
        h.assertTrue(health-target.getHealth()>25,"Charge damage");
        target.discard();
        h.succeed();
    }
}
