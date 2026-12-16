package com.pinnacle.pop.compat;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.combat.BladeGuard;
import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.net.GuardInput;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import com.pinnacle.pop.combat.Momentum;
import net.minecraftforge.event.TickEvent;
import com.pinnacle.pop.combat.ReturnShot;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.registry.Sabers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class TempoTests {
    private static ServerPlayer fighter(GameTestHelper h) {
        var level=h.getLevel();
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"FlowTest"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Sabers.Design.SOLSTICE.item.get()));
        p.moveTo(h.absoluteVec(new Vec3(5.5,3,4.5)));
        level.addNewPlayer(p);
        p.setOnGround(true);
        p.setYRot(0);
        p.setDeltaMovement(Vec3.ZERO);
        var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
        patch.toMode(PlayerPatch.PlayerMode.EPICFIGHT,false);
        patch.setStamina(patch.getMaxStamina());
        return p;
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void evasiveWindow(GameTestHelper h) {
        var p=fighter(h);
        try {
            var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            float stamina=patch.getStamina();
            SaberFlow.press(p,Maneuver.ROLL_LEFT);
            h.assertTrue(p.getDeltaMovement().x>.8 && patch.getStamina()<stamina,"Paid left roll");
            p.tickCount+=2;
            h.assertTrue(SaberFlow.ducks(p,SaberCombat.sweep.get()),"Evade high sweep");
            h.assertFalse(SaberFlow.ducks(p,SaberCombat.hammer.get()),"Overhead beats roll");
            p.tickCount+=4;
            h.assertFalse(SaberFlow.ducks(p,SaberCombat.sweep.get()),"Roll expires");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void vaultClearance(GameTestHelper h) {
        var p=fighter(h);
        try {
            h.setBlock(new BlockPos(5,3,5),Blocks.STONE);
            h.setBlock(new BlockPos(5,4,5),Blocks.STONE);
            SaberFlow.press(p,Maneuver.LUNGE);
            h.assertTrue(p.getDeltaMovement().lengthSqr()==0,"Wall blocks rush");
            h.setBlock(new BlockPos(5,4,5),Blocks.AIR);
            p.tickCount++;
            SaberFlow.press(p,Maneuver.LUNGE);
            h.assertTrue(p.getDeltaMovement().y>.6 && p.getDeltaMovement().z>.5,"Vault knee-high cover");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void emptyTrack(GameTestHelper h) {
        var p=fighter(h);
        try {
            var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            var track=patch.getAnimator().getPlayerFor(null);
            track.setElapsedTime(Float.NaN);
            for (var cut : new FormStrike[]{SaberCombat.spinCut.get(),SaberCombat.powerCut.get()}) {
                float speed=cut.getPlaySpeed(patch,cut);
                h.assertTrue(Float.isFinite(speed) && speed>0,"Empty outgoing clock cannot poison a new cut");
            }
            track.setElapsedTime(0);
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void lungeBraking(GameTestHelper h) {
        var p=fighter(h);
        try {
            var foe=h.spawnWithNoFreeWill(EntityType.ZOMBIE,5,3,8);
            foe.setPos(p.position().add(0,0,3.5));
            SaberFlow.press(p,Maneuver.LUNGE);
            double speed=p.getDeltaMovement().z;
            h.assertTrue(speed>.2 && speed<.55,"Short lunge brakes before passing the opponent");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void spinContact(GameTestHelper h) {
        var p=fighter(h);
        try {
            var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            h.setBlock(new BlockPos(5,2,4),Blocks.STONE);
            // Apply the equipped saber attributes before sampling strike speed and reach.
            p.doTick();
            p.setOnGround(true);
            var foe=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,8);
            foe.setPos(p.position().add(0,0,4));
            p.setYBodyRot(0);
            p.setYHeadRot(0);
            p.setYRot(0);
            float health=foe.getHealth();
            SaberFlow.press(p,Maneuver.LUNGE);
            double speed=p.getDeltaMovement().z;
            // A headless player has no incoming position packets. Replay the measured
            // horizontal friction while advancing the real server animation and hitbox.
            for (int i=0;i<14;i++) {
                p.tickCount++;
                p.setOldPosAndRot();
                p.setPos(p.position().add(0,0,speed));
                speed*=i>=5 ? .546 : .91;
                patch.getAnimator().tick();
                if (i<5) h.assertTrue(foe.getHealth()==health,"The winding turn cannot hit early");
            }
            h.assertTrue(foe.getHealth()<health,"Spin must connect on approach, final range " + p.distanceTo(foe));
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void bufferAndExpiry(GameTestHelper h) {
        var p=fighter(h);
        try {
            var tick=new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p);
            var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            SaberFlow.press(p,Maneuver.ROLL_RIGHT);
            p.setDeltaMovement(Vec3.ZERO);
            float paid=patch.getStamina();
            p.tickCount++;
            SaberFlow.press(p,Maneuver.ROLL_LEFT);
            p.tickCount+=11;
            SaberFlow.tick(tick);
            h.assertTrue(p.getDeltaMovement().lengthSqr()==0 && patch.getStamina()==paid,"Expired roll discarded");
            SaberFlow.press(p,Maneuver.ROLL_LEFT);
            p.tickCount+=2;
            float before=patch.getStamina();
            SaberFlow.press(p,Maneuver.HEAVY);
            h.assertTrue(patch.getStamina()==before,"Heavy waits through low window");
            p.tickCount+=3;
            SaberFlow.tick(tick);
            h.assertTrue(patch.getStamina()<before,"Buffered heavy fires on recovery");
            float after=patch.getStamina();
            p.tickCount++;
            SaberFlow.tick(tick);
            h.assertTrue(patch.getStamina()==after,"One press spends stamina once");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void ledgeKick(GameTestHelper h) {
        var p=fighter(h);
        try {
            p.setOnGround(false);
            h.setBlock(new BlockPos(5,2,4),Blocks.STONE);
            h.setBlock(new BlockPos(5,2,5),Blocks.STONE);
            Momentum.kick(p);
            h.assertTrue(p.getDeltaMovement().lengthSqr()==0,"Flat floor is not a ledge");
            h.setBlock(new BlockPos(5,2,4),Blocks.AIR);
            Momentum.kick(p);
            h.assertTrue(p.getDeltaMovement().y>.56 && p.getDeltaMovement().z<0,"Rebound off lip");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void guardRelease(GameTestHelper h) {
        var p=fighter(h);
        try {
            var tick=new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p);
            var up=new GuardInput(true,false,0,0,0);
            var foe=h.spawnWithNoFreeWill(EntityType.ZOMBIE,5,3,7);
            var attack=h.getLevel().damageSources().mobAttack(foe);
            p.swinging=true;
            BladeGuard.input(p,up);
            BladeGuard.input(p,GuardInput.DOWN);
            p.swinging=false;
            p.tickCount++;
            BladeGuard.tick(tick);
            h.assertFalse(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,attack,3)),"Release cancels pending parry");
            p.swinging=true;
            BladeGuard.input(p,up);
            p.swinging=false;
            p.tickCount++;
            BladeGuard.tick(tick);
            h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,attack,3)),"Held parry catches on recovery");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void directedDeflection(GameTestHelper h) {
        var p=fighter(h);
        try {
            var enemy=h.spawnWithNoFreeWill(EntityType.ZOMBIE,8,3,7);
            p.setShiftKeyDown(true);
            var shot=new Arrow(h.getLevel(),enemy);
            Vec3 aim=ReturnShot.launch(p,enemy,shot,p.getEyePosition().add(0,0,.5));
            h.assertTrue(aim.dot(p.getLookAngle())>.99,"Return follows sightline");
            BladeLock.impact(p,BladeLock.PARRY);
            h.assertTrue(BladeLock.speed(p)<.1f && BladeLock.speed(enemy)==1,"Pause stays with combatant");
            p.tickCount+=2;
            h.assertTrue(BladeLock.speed(p)==1,"Tempo recovers after two ticks");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }
}
