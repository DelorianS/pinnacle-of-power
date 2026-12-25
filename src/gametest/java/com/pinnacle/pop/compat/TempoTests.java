package com.pinnacle.pop.compat;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.combat.BladeDuel;
import com.pinnacle.pop.combat.BladeGuard;
import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.net.GuardInput;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import com.pinnacle.pop.combat.Momentum;
import net.minecraftforge.event.TickEvent;
import com.pinnacle.pop.combat.ReturnShot;
import com.pinnacle.pop.net.Maneuver;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.registry.ModEntities;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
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
    public static void dominionPressure(GameTestHelper h) {
        var p = fighter(h);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.ASH.get(),5,3,6);
            foe.setPos(p.position().add(0,0,1.75));
            var patch = EpicFightCapabilities.getEntityPatch(foe,DuelistPatch.class);
            var held = new GuardInput(true,false,0,0,0);
            var chain = new FormStrike[]{SaberCombat.breaker.get(),SaberCombat.backhand.get(),
                    SaberCombat.hew.get(),SaberCombat.sunder.get()};
            for (int i=0;i<chain.length;i++) {
                var cut = chain[i];
                var phase = cut.phases[0];
                h.assertTrue(phase.preDelay < phase.contact && phase.contact < cut.getTotalTime(),"Live contact window");
                var source = cut.getEpicFightDamageSource(patch,p,phase);
                BladeGuard.input(p,held);
                p.tickCount += 8;
                boolean blocked = MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,source,14));
                h.assertTrue(blocked,"Every cut meets the held blade, beat "+i);
                h.assertFalse(BladeDuel.broken(p),"A held guard outlasts one full chain at 14 damage, beat "+i);
            }
            BladeGuard.input(p,held);
            p.tickCount += 8;
            h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,
                    chain[0].getEpicFightDamageSource(patch,p,chain[0].phases[0]),14)) && BladeDuel.broken(p),"The next cut breaks it");
            p.tickCount += 6;
            h.assertFalse(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,
                    chain[0].getEpicFightDamageSource(patch,p,chain[0].phases[0]),14)),"The cut after the break lands");
            var tick = new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p);
            for (int i=0;i<40;i++) {
                p.tickCount++;
                BladeGuard.tick(tick);
            }
            foe.setDeltaMovement(Vec3.ZERO);
            BladeGuard.input(p,held);
            var last = chain[3];
            h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,
                    last.getEpicFightDamageSource(patch,p,last.phases[0]),14)) && foe.getDeltaMovement().z > 0,"Perfect parry after rearm");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p,Entity.RemovalReason.DISCARDED); }
    }

    /** Both halves of a flurry play, and neither runs ahead of the server's beats. */
    @GameTest(template="arena",batch="saber_tempo",timeoutTicks=100)
    public static void flurryPlaysBothHalves(GameTestHelper h) {
        var p = fighter(h);
        var foe = h.spawnWithNoFreeWill(ModEntities.ASH.get(),5,3,6);
        foe.setPos(p.position().add(0,0,1.75));
        com.pinnacle.pop.combat.FilmReel.flurry(foe,p,1);
        h.assertTrue(com.pinnacle.pop.combat.BladeFlurry.active(p),"Started");
        var patch = EpicFightCapabilities.getEntityPatch(foe,DuelistPatch.class);
        h.runAfterDelay(30,() -> {
            var player = patch.getAnimator().getPlayerFor(null);
            h.assertTrue(player.getAnimation().get().getRealAnimation().equals(FlurryPose.clips[2]),"The leader's half");
            h.assertTrue(EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class).getAnimator().getPlayerFor(null)
                    .getAnimation().get().getRealAnimation().equals(FlurryPose.clips[3]),"The answer");
            float beat = player.getElapsedTime() / FlurryPose.clips[2].get().getTotalTime() * (com.pinnacle.pop.combat.BladeFlurry.END + 1);
            h.assertTrue(Math.abs(beat - 30) < 3.5,"In step with the server: "+beat);
        });
        h.runAfterDelay(80,() -> { p.discard(); foe.discard(); h.succeed(); });
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void riposteHasItsOwnCut(GameTestHelper h) {
        var p = fighter(h);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.ASH.get(),5,3,6);
            foe.setPos(p.position().add(0,0,1.75));
            var patch = EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            var press = new Object() {
                boolean taken() {
                    var event = new yesman.epicfight.world.entity.eventlistener.BasicAttackEvent(patch);
                    patch.getEventListener().triggerEvents(yesman.epicfight.world.entity.eventlistener
                            .PlayerEventListener.EventType.BASIC_ATTACK_EVENT,event);
                    return event.isCanceled();
                }
            };
            h.assertFalse(press.taken(),"An ordinary attack keeps the ordinary chain");
            var held = new GuardInput(true,false,0,0,0);
            BladeGuard.input(p,held);
            p.tickCount += 7;
            BladeGuard.input(p,held);
            h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,p.damageSources().mobAttack(foe),9)),"Guarded");
            h.assertTrue(press.taken(),"The answer replaces the basic attack");
            h.assertTrue(SaberCombat.riposte.get().phases[0].preDelay < SaberCombat.slope.get().phases[0].preDelay,"And comes out sooner");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p,Entity.RemovalReason.DISCARDED); }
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
            h.assertTrue(SaberFlow.ducks(p,SaberCombat.backhand.get()) && SaberFlow.ducks(p,SaberCombat.hew.get()),"Duck Dominion crosscuts");
            h.assertFalse(SaberFlow.ducks(p,SaberCombat.sunder.get()),"Downward finisher catches a roll");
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
    public static void respawnTempo(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.SOLSTICE, false);
        try {
            var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
            var cut = SaberCombat.sunrise.get();
            float normal = cut.getPlaySpeed(patch, cut);
            // Respawn replaces the player but reuses the profile and network ID.
            var previous = new ServerPlayer(p.server, h.getLevel(), p.getGameProfile());
            previous.setId(p.getId());
            previous.tickCount = 12000;
            BladeLock.impact(previous, BladeLock.PARRY);
            previous.tickCount += 3;
            h.assertTrue(cut.getPlaySpeed(patch, cut) == normal, "Old impact cannot slow a fresh life");
            BladeLock.impact(p, BladeLock.GUARD);
            h.assertTrue(cut.getPlaySpeed(patch, cut) < normal * .1f, "New guard still pauses");
            p.tickCount++;
            h.assertTrue(cut.getPlaySpeed(patch, cut) == normal, "Guard releases after one tick");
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

    private static ServerPlayer equipped(GameTestHelper h, Sabers.Design design, boolean paired) {
        var p = fighter(h);
        h.setBlock(new BlockPos(5,2,4),Blocks.STONE);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(design.item.get()));
        if (paired) p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(design.item.get()));
        p.doTick();
        p.setOnGround(true);
        p.setYBodyRot(0);
        p.setYHeadRot(0);
        p.setYRot(0);
        p.setXRot(0);
        return p;
    }

    private static void advance(ServerPlayer p,int frames) {
        var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
        var tick=new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p);
        for (int i=0;i<frames;i++) {
            p.tickCount++;
            p.setOldPosAndRot();
            patch.getAnimator().tick();
            SaberFlow.tick(tick);
        }
    }

    private static void parry(GameTestHelper h, ServerPlayer p, LivingEntity foe) {
        BladeGuard.input(p, new GuardInput(true, false, 0, 0, 0));
        var source = foe instanceof ServerPlayer attacker ? p.damageSources().playerAttack(attacker)
                : p.damageSources().mobAttack(foe);
        h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p, source, 10)), "Front parry");
        BladeGuard.drop(p);
    }

    @GameTest(template="arena", batch="reversals")
    public static void reversalArc(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.SOLSTICE, false);
        try {
            var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
            var rig = patch.getArmature();
            var cut = ReversalCut.clip.get();
            for (var design : Sabers.Design.values()) {
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(design.item.get()));
                // Match the default emitter lengths sampled by SaberSockets in third person.
                double length = switch (design) {
                    case SOLSTICE, DARKSABER -> 1.675;
                    case CINDERWAKE -> 1.975;
                    case VESPER -> 1.705;
                };
                for (int i = 0; i <= 100; i++) {
                    var pose = cut.getPoseByTime(patch, i / 100f, 1);
                    var wrist = rig.getBoundTransformFor(pose, rig.searchJointByName("Tool_R"));
                    var tip = OpenMatrix4f.transform(wrist, new Vec3(0, 0, -length));
                    h.assertTrue(tip.y > 0, design + " skims above the floor at " + i);
                    if (design == Sabers.Design.VESPER)
                        h.assertTrue(OpenMatrix4f.transform(wrist, new Vec3(0, 0, length - .26)).y > 0,
                                "Rear emitter clears the floor at " + i);
                    if (i == 14) h.assertTrue(tip.x < -.7 && tip.y < 1, "Low left chamber");
                    if (i == 25) h.assertTrue(Math.abs(tip.x) < .25 && tip.z < -1.7, "Reach through center");
                    if (i == 33) h.assertTrue(tip.x > .7 && tip.y > 2, "High right exit");
                }
            }
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena", batch="reversals")
    public static void reversalStep(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.SOLSTICE, true);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 6);
            foe.setPos(p.position().add(0, 0, 1.8));
            parry(h, p, foe);
            advance(p, 4);
            // Replay the separation from the parry and the player's grounded movement packets.
            foe.setPos(p.position().add(0, 0, 3.4));
            foe.setDeltaMovement(Vec3.ZERO);
            for (int z = 5; z <= 8; z++) h.setBlock(new BlockPos(5, 2, z), Blocks.STONE);
            var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
            float before = patch.getStamina();
            SaberFlow.press(p, Maneuver.HEAVY);
            h.assertTrue(Math.abs(before - patch.getStamina() - patch.getMaxStamina() * .16) < .01, "Paid once for reversal");
            double speed = p.getDeltaMovement().z;
            h.assertTrue(speed > .5 && speed < 1, "Step closes the gap");
            for (int t = 0; t < 12; t++) {
                p.setPos(p.position().add(0, 0, speed));
                speed *= .546;
                advance(p, 1);
                if (t < 3) h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "No hit in windup");
            }
            h.assertTrue(foe.getHealth() < foe.getMaxHealth() && foe.getDeltaMovement().y > .2,
                    "Counter lifts the attacker at blade range " + p.distanceTo(foe));
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena", batch="reversals")
    public static void rollUnderSweep(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.VESPER, false);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.TIDE.get(), 5, 3, 6);
            foe.setPos(p.position().add(0, 0, 1.75));
            SaberFlow.press(p, Maneuver.ROLL_LEFT);
            advance(p, 2);
            var patch = EpicFightCapabilities.getEntityPatch(foe, DuelistPatch.class);
            var wheel = SaberCombat.wheel.get();
            var source = wheel.getEpicFightDamageSource(patch, p, wheel.phases[0]);
            h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p, source, 8)), "Sweep passes overhead");
            SaberFlow.press(p, Maneuver.HEAVY);
            h.assertTrue(SaberFlow.reversalTarget(p) == null, "Stay low until the sweep clears");
            advance(p, 4);
            h.assertTrue(SaberFlow.reversalTarget(p) == foe, "Roll flows into a buffered counter");
            advance(p, 10);
            h.assertTrue(foe.getHealth() < foe.getMaxHealth(), "Staff connects");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena", batch="reversals")
    public static void reversalMiss(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.CINDERWAKE, false);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.TIDE.get(), 5, 3, 6);
            foe.setPos(p.position().add(0, 0, 1.8));
            parry(h, p, foe);
            SaberFlow.press(p, Maneuver.HEAVY);
            h.assertTrue(SaberFlow.reversalTarget(p) == foe, "Counter committed");
            foe.setPos(p.position().add(1.6, 0, 1.6));
            var other = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 6);
            other.setPos(p.position().add(0, 0, 1.8));
            advance(p, 15);
            h.assertTrue(foe.getHealth() == foe.getMaxHealth() && other.getHealth() == other.getMaxHealth(),
                    "Sidestep avoids the cut without transferring it");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena", batch="reversals")
    public static void reversalExpiry(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.SOLSTICE, false);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.TIDE.get(), 5, 3, 6);
            foe.setPos(p.position().add(0, 0, 1.7));
            parry(h, p, foe);
            advance(p, BladeLock.REVERSAL_TICKS);
            var patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
            float before = patch.getStamina();
            SaberFlow.press(p, Maneuver.HEAVY);
            h.assertTrue(SaberFlow.reversalTarget(p) == null
                    && Math.abs(before - patch.getStamina() - patch.getMaxStamina() * .22) < .01,
                    "Expired parry leaves a normal heavy cut");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena", batch="reversals")
    public static void reversalCover(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.SOLSTICE, false);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 6);
            foe.setPos(p.position().add(0, 0, 1.85));
            parry(h, p, foe);
            advance(p, 2);
            SaberFlow.press(p, Maneuver.HEAVY);
            h.assertTrue(SaberFlow.reversalTarget(p) == foe, "Valid before cover appears");
            h.setBlock(new BlockPos(5, 4, 5), Blocks.STONE);
            advance(p, 12);
            h.assertTrue(foe.getHealth() == foe.getMaxHealth(), "Cover stops an incoming reversal");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena", batch="reversals")
    public static void reversalBladeSwap(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.SOLSTICE, false);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.TIDE.get(), 5, 3, 6);
            foe.setPos(p.position().add(0, 0, 1.75));
            parry(h, p, foe);
            var original = p.getMainHandItem();
            p.setItemInHand(InteractionHand.MAIN_HAND, original.copy());
            advance(p, 1);
            p.setItemInHand(InteractionHand.MAIN_HAND, original);
            SaberFlow.press(p, Maneuver.HEAVY);
            h.assertTrue(SaberFlow.reversalTarget(p) == null, "Swapping away and back loses the opening");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena", batch="reversals")
    public static void sheathingDoesNotDodge(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.SOLSTICE, false);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 6);
            foe.setPos(p.position().add(0, 0, 1.7));
            parry(h, p, foe);
            advance(p, 3);
            SaberFlow.press(p, Maneuver.HEAVY);
            foe.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            advance(p, 12);
            h.assertTrue(foe.getHealth() < foe.getMaxHealth(), "Changing the target's weapon cannot cancel a paid cut");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena", batch="reversals")
    public static void duelDamage(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.SOLSTICE, false);
        try {
            var foe = h.spawnWithNoFreeWill(ModEntities.ASH.get(), 5, 3, 6);
            var patch = EpicFightCapabilities.getEntityPatch(foe, DuelistPatch.class);
            var hammer = SaberCombat.hammer.get();
            var source = hammer.getEpicFightDamageSource(patch, p, hammer.phases[0]);
            for (float damage : new float[]{3, 12, 26}) {
                var event = new LivingDamageEvent(p, source, damage);
                MinecraftForge.EVENT_BUS.post(event);
                h.assertTrue(event.getAmount() == (damage == 3 ? 3 : damage == 12 ? 6 : 8),
                        "Duel damage for " + damage + " was " + event.getAmount());
            }
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var event = new LivingDamageEvent(p, source, 26);
            MinecraftForge.EVENT_BUS.post(event);
            h.assertTrue(event.getAmount() == 26, "No passive defense without a lit blade");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena", batch="reversals")
    public static void pvpReversal(GameTestHelper h) {
        var p = equipped(h, Sabers.Design.CINDERWAKE, false);
        var rival = equipped(h, Sabers.Design.SOLSTICE, false);
        var server = h.getLevel().getServer();
        boolean prior = server.isPvpAllowed();
        try {
            server.setPvpAllowed(true);
            // Tick the actual players through vanilla spawn protection.
            for (int i = 0; i < 61; i++) { p.tick(); rival.tick(); }
            rival.moveTo(p.position().add(0, 0, 1.7));
            rival.setYRot(180);
            rival.setYBodyRot(180);
            rival.setYHeadRot(180);
            rival.setOldPosAndRot();
            parry(h, p, rival);
            advance(p, 4);
            SaberFlow.press(p, Maneuver.HEAVY);
            BladeGuard.input(rival, new GuardInput(true, false, 0, 0, 0));
            advance(p, 16);
            h.assertTrue(rival.getHealth() == rival.getMaxHealth(), "Counter is guardable");
            BladeGuard.drop(rival);
            advance(rival, 3);
            SaberFlow.press(rival, Maneuver.HEAVY);
            h.assertTrue(SaberFlow.reversalTarget(rival) == p, "Perfect defense turns the counter around");
            advance(rival, 12);
            float damage = p.getMaxHealth() - p.getHealth();
            h.assertTrue(damage > 0 && damage <= 8, "An unguarded reply lands within the duel limit " + damage
                    + ", locked " + SaberClash.locked(p) + ", distance " + p.distanceTo(rival));
            h.succeed();
        } finally {
            server.setPvpAllowed(prior);
            h.getLevel().removePlayerImmediately(rival, Entity.RemovalReason.DISCARDED);
            h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void heelLink(GameTestHelper h) {
        var p=equipped(h,Sabers.Design.SOLSTICE,false);
        try {
            var foe=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
            foe.setPos(p.position().add(0,0,1.8));
            float hp=foe.getHealth();
            SaberFlow.press(p,Maneuver.STRIKE_KICK);
            advance(p,2);
            h.assertTrue(foe.getHealth()==hp,"No kick during chamber");
            SaberFlow.press(p,Maneuver.STRIKE_KICK);
            advance(p,7);
            float first=foe.getHealth();
            h.assertTrue(first<hp,"First kick connects");
            advance(p,13);
            h.assertTrue(foe.getHealth()<first && foe.getDeltaMovement().z>.7 && foe.getDeltaMovement().y>.2,
                    "Buffered heel sends the target flying "+foe.getDeltaMovement());
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void backspinLink(GameTestHelper h) {
        var p=equipped(h,Sabers.Design.SOLSTICE,true);
        try {
            var foe=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
            foe.setPos(p.position().add(0,0,1.8));
            var rear=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,1);
            rear.setPos(p.position().add(0,0,-3));
            var far=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,10,3,4);
            far.setPos(p.position().add(4.9,0,0));
            var cover=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,2,3,4);
            cover.setPos(p.position().add(-3,0,0));
            h.setBlock(new BlockPos(4,4,4),Blocks.STONE);
            h.setBlock(new BlockPos(4,5,4),Blocks.STONE);
            SaberFlow.press(p,Maneuver.STRIKE_KICK);
            advance(p,3);
            SaberFlow.press(p,Maneuver.HEAVY);
            advance(p,12);
            h.assertTrue(SaberFlow.active(p,MartialStrike.spin.get()) && SaberFlow.charged(p),"Heavy links on contact");
            h.assertTrue(rear.getHealth()==rear.getMaxHealth(),"No damage during the twirl");
            advance(p,15);
            h.assertTrue(rear.getDeltaMovement().z<-.5 && far.getDeltaMovement().x>.4,"Empowered radial launch");
            h.assertTrue(cover.getHealth()==cover.getMaxHealth(),"Solid cover stops the burst");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void kickMiss(GameTestHelper h) {
        var p=equipped(h,Sabers.Design.VESPER,false);
        try {
            var rear=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,3);
            rear.setPos(p.position().add(0,0,-1.7));
            SaberFlow.press(p,Maneuver.STRIKE_KICK);
            advance(p,3);
            SaberFlow.press(p,Maneuver.HEAVY);
            advance(p,4);
            h.assertTrue(rear.getHealth()==rear.getMaxHealth(),"Kick cannot hit behind");
            advance(p,8);
            h.assertFalse(SaberFlow.charged(p),"Whiff cannot charge a backspin");
            h.assertFalse(SaberFlow.active(p,MartialStrike.spin.get()),"Follow-up stays a heavy cut");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void kickFromSwing(GameTestHelper h) {
        var p=equipped(h,Sabers.Design.SOLSTICE,false);
        try {
            var patch=EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            patch.playAnimationSynchronized(SaberCombat.sunrise,0);
            advance(p,3);
            SaberFlow.press(p,Maneuver.PUSH_KICK);
            for (int t=0;t<11 && !SaberFlow.active(p,MartialStrike.push.get());t++) advance(p,1);
            h.assertTrue(SaberFlow.active(p,MartialStrike.push.get()),"Thrust follows the light attack");
            var foe=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
            foe.setPos(p.position().add(0,0,1.8));
            advance(p,9);
            h.assertTrue(foe.getDeltaMovement().z>.5,"Thrust launches forward");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void defensiveExchange(GameTestHelper h) {
        var p = fighter(h);
        var foe = h.spawn(EntityType.ZOMBIE,5,3,6);
        foe.setNoAi(true);
        foe.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Sabers.Design.CINDERWAKE.item.get()));
        var held = new GuardInput(true,false,0,0,0);
        try {
            h.setBlock(new BlockPos(5,2,3), Blocks.STONE);
            h.setBlock(new BlockPos(5,2,4), Blocks.STONE);
            var source = foe.damageSources().mobAttack(foe);
            double previous = 0;
            for (int beat = 1; beat <= 3; beat++) {
                BladeGuard.input(p,held);
                p.tickCount += 8;
                p.setDeltaMovement(Vec3.ZERO);
                h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,source,14)), "Held block " + beat);
                h.assertTrue(-p.getDeltaMovement().z > previous,"Pressure grows on hit " + beat);
                h.assertFalse(SaberClash.locked(p),"A catch leaves movement and counterattack available");
                previous = -p.getDeltaMovement().z;
            }
            p.setDeltaMovement(Vec3.ZERO);
            p.setShiftKeyDown(true);
            BladeGuard.input(p,held);
            p.tickCount += 8;
            h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,source,14))
                    && p.getDeltaMovement().lengthSqr() == 0, "Braced block holds ground");
            p.setShiftKeyDown(false);
            BladeGuard.drop(p);
            p.tickCount += 16;
            BladeGuard.input(p,held);
            h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,source,14))
                    && foe.getDeltaMovement().z > 0 && p.getDeltaMovement().z == 0,"Perfect catch reverses pressure");
            int hits = 0;
            while (!BladeDuel.broken(p) && hits++ < 5) {
                p.tickCount += 8;
                BladeGuard.input(p,held);
                h.assertTrue(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,source,14)),"The breaking blow is still caught");
            }
            h.assertTrue(BladeDuel.broken(p),"Sustained strikes eventually break guard");
            p.tickCount += 8;
            BladeGuard.input(p,held);
            h.assertFalse(MinecraftForge.EVENT_BUS.post(new LivingAttackEvent(p,source,14)),"A broken guard cannot rearm at once");
            h.succeed();
        } finally {
            foe.discard();
            h.getLevel().removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void blockedKick(GameTestHelper h) {
        var p=equipped(h,Sabers.Design.SOLSTICE,false);
        var defender=fighter(h);
        try {
            defender.moveTo(p.position().add(0,0,1.6));
            defender.setYRot(180);
            defender.setYHeadRot(180);
            defender.setOnGround(true);
            BladeGuard.input(defender,new GuardInput(true,false,0,0,0));
            SaberFlow.press(p,Maneuver.STRIKE_KICK);
            advance(p,7);
            h.assertTrue(defender.getHealth()==defender.getMaxHealth(),"Guard absorbs the kick");
            SaberFlow.press(p,Maneuver.HEAVY);
            advance(p,5);
            h.assertFalse(SaberFlow.charged(p),"Blocked kick cannot empower the spin");
            h.succeed();
        } finally {
            h.getLevel().removePlayerImmediately(defender,Entity.RemovalReason.DISCARDED);
            h.getLevel().removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template="arena",batch="saber_tempo")
    public static void interruptedSpin(GameTestHelper h) {
        var p=equipped(h,Sabers.Design.CINDERWAKE,false);
        try {
            var foe=h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
            SaberFlow.press(p,Maneuver.BACKSPIN);
            advance(p,7);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Sabers.Design.VESPER.item.get()));
            advance(p,20);
            h.assertTrue(foe.getHealth()==foe.getMaxHealth(),"Swapping blades cancels a pending pulse");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    private static void finish(GameTestHelper h, Sabers.Design design, boolean paired, FinishingCut.Style style) {
        // The arena can straddle chunks. Wait for entity queries before spawning the
        // actors, then attempt the finisher exactly once, including its stamina check.
        h.startSequence().thenWaitUntil(() -> {
            for (var pos : new BlockPos[]{new BlockPos(5,3,4), new BlockPos(5,3,6), new BlockPos(6,3,6)})
                h.assertTrue(h.getLevel().isPositionEntityTicking(h.absolutePos(pos)), "Loading finisher arena");
        }).thenExecute(() -> checkFinish(h, design, paired, style));
    }

    private static void checkFinish(GameTestHelper h, Sabers.Design design, boolean paired, FinishingCut.Style style) {
        var p = equipped(h,design,paired);
        try {
            var patch = EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            var foe = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
            foe.setPos(p.position().add(0,0,1.85));
            foe.setHealth(20);
            var bystander = h.spawnWithNoFreeWill(EntityType.ZOMBIE,6,3,6);
            bystander.setPos(p.position().add(.85,0,1.5));
            bystander.setHealth(5);
            h.assertTrue(FinishingCut.select(p).get().style==style,"Wrong finisher for loadout");
            float before = patch.getStamina();
            SaberFlow.press(p,Maneuver.FINISH);
            float paid = patch.getStamina();
            h.assertTrue(Math.abs(before-paid-patch.getMaxStamina()*.25f)<.01,
                    style + " stamina " + before + " -> " + paid + " at " + p.position());
            boolean animated = false;
            for (int tick=0;tick<20;tick++) {
                p.tickCount++;
                p.setOldPosAndRot();
                patch.getAnimator().tick();
                if (patch.getAnimator().getPlayerFor(null).getAnimation().get() == FinishingCut.select(p).get())
                    animated = true;
                if (tick<2) h.assertTrue(foe.getHealth()==20,"No damage before contact");
            }
            h.assertTrue(animated,"Finishing move plays");
            h.assertTrue(foe.isDeadOrDying(),"Finish weakened target, remaining health " + foe.getHealth());
            h.assertTrue(bystander.getHealth()==5,"No incidental finisher hits");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_finish")
    public static void lastLight(GameTestHelper h) {
        finish(h,Sabers.Design.SOLSTICE,false,FinishingCut.Style.LAST_LIGHT);
    }

    @GameTest(template="arena",batch="saber_finish")
    public static void crosscut(GameTestHelper h) {
        finish(h,Sabers.Design.SOLSTICE,true,FinishingCut.Style.CROSSCUT);
    }

    @GameTest(template="arena",batch="saber_finish")
    public static void faultLine(GameTestHelper h) {
        finish(h,Sabers.Design.CINDERWAKE,false,FinishingCut.Style.FAULT_LINE);
    }

    @GameTest(template="arena",batch="saber_finish")
    public static void finalOrbit(GameTestHelper h) {
        finish(h,Sabers.Design.VESPER,false,FinishingCut.Style.FINAL_ORBIT);
    }

    @GameTest(template="arena",batch="saber_finish")
    public static void finisherEligibility(GameTestHelper h) {
        var p = equipped(h,Sabers.Design.SOLSTICE,false);
        try {
            var patch = EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            var foe = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
            foe.setPos(p.position().add(0,0,2));
            float full = patch.getStamina();
            SaberFlow.press(p,Maneuver.FINISH);
            h.assertTrue(patch.getStamina()==full,"Healthy opponents cannot be finished");
            foe.setHealth(30);
            var wall = new BlockPos(5,4,5);
            h.setBlock(wall,Blocks.STONE);
            p.tickCount++;
            SaberFlow.press(p,Maneuver.FINISH);
            h.assertTrue(patch.getStamina()==full,"Cannot initiate through cover");
            h.setBlock(wall,Blocks.AIR);
            p.tickCount++;
            patch.setStamina(1);
            SaberFlow.press(p,Maneuver.FINISH);
            h.assertTrue(patch.getStamina()==1,"Insufficient stamina");
            p.tickCount++;
            patch.setStamina(full);
            SaberFlow.press(p,Maneuver.FINISH);
            h.assertTrue(patch.getStamina()<full,"Threshold is inclusive");
            h.setBlock(wall,Blocks.STONE);
            for (int i=0;i<19;i++) { p.tickCount++; patch.getAnimator().tick(); }
            h.assertTrue(foe.getHealth()==30,"New cover blocks impact");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }

    @GameTest(template="arena",batch="saber_finish")
    public static void sidestepFinisher(GameTestHelper h) {
        var p = equipped(h,Sabers.Design.CINDERWAKE,false);
        try {
            var patch = EpicFightCapabilities.getEntityPatch(p,ServerPlayerPatch.class);
            var foe = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
            foe.setPos(p.position().add(0,0,1.8));
            foe.setHealth(15);
            float before = patch.getStamina();
            SaberFlow.press(p,Maneuver.FINISH);
            h.assertTrue(patch.getStamina()<before,"Finisher started");
            foe.setPos(p.position().add(3,0,1.8));
            var replacement = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM,5,3,6);
            replacement.setPos(p.position().add(0,0,1.8));
            replacement.setHealth(15);
            for (int i=0;i<20;i++) { p.tickCount++; patch.getAnimator().tick(); }
            h.assertTrue(foe.getHealth()==15 && replacement.getHealth()==15,"Miss cannot jump to another victim");
            h.succeed();
        } finally { h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
    }
}
