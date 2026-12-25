package com.pinnacle.pop;

import com.pinnacle.pop.combat.BladeForm;
import com.pinnacle.pop.combat.FilmReel;
import com.pinnacle.pop.net.GuardInput;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.Sabers;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Opt-in saber duel capture in a fresh flat world. Set POP_DUEL_PREVIEW=1 and run the client.
 * Views: two duelists from the side, the player in third person, in first person, then first-person cuts at the air.
 * POP_DUEL_VIEW=10 is a night on snow for the blade light: a live duel from behind, a flurry, then the player in third and first person.
 * POP_DUEL_PART starts it at a later part.
 * POP_DUEL_VIEW=9 compares automatic catches and held guard with two Solstice sabers.
 * POP_DUEL_VIEW=3 starts at that view. POP_DUEL_VIEW=4 is a gallery of single motions, Epic Fight only. POP_DUEL_VIEW=5 guards and ripostes from the side, behind and first person.
 */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class DuelPreview {
    private static final boolean ENABLED = "1".equals(System.getenv("POP_DUEL_PREVIEW"));
    private static final String WORLD = "Duel " + System.currentTimeMillis();
    private static final int X = 96, Z = 96, Y = -60, LENGTH = 340;
    private static final int FIRST = Integer.parseInt(System.getenv().getOrDefault("POP_DUEL_VIEW", "0"));
    private static int stage, age, wait, lastTick;
    private static volatile int camera;
    private static volatile SaberDuelist one, two;

    @SubscribeEvent public static void sideView(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        if (ENABLED && camera != 0 && event.getCamera().getEntity() != null
                && event.getCamera().getEntity().getId() == camera) {
            event.setYaw(FIRST == 10 ? nightYaw : 90);
            event.setPitch(FIRST == 10 ? 17 : 6);
        }
    }

    private static void spawn(net.minecraft.server.level.ServerLevel l, java.util.UUID id, int view) {
        if (one != null) one.discard();
        if (two != null) two.discard();
        one = two = null;
        var p = l.getServer().getPlayerList().getPlayer(id);
        l.setDayTime(13400);
        one = (view == 0 ? ModEntities.JEDI_KNIGHT : ModEntities.ASH).get().create(l);
        one.moveTo(X+.5, Y, Z+(view == 3 ? 12.5 : 5.5), 180, 0);
        one.setNoAi(view == 3);
        l.addFreshEntity(one);
        if (view == 0) {
            p.teleportTo(l, X+20.5, Y, Z+3.5, 90, 0);
            two = ModEntities.ASH.get().create(l);
            two.moveTo(X+.5, Y, Z+1.5, 0, 0);
            l.addFreshEntity(two);
        } else {
            p.teleportTo(l, X+.5, Y, Z+1.5, 0, 4);
            p.setGameMode(GameType.SURVIVAL);
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            p.setHealth(400);
        }
        for (var fighter : new SaberDuelist[]{one, two}) if (fighter != null) {
            fighter.setPersistenceRequired();
            fighter.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600);
            fighter.setHealth(600);
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (!ENABLED || e.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (stage == 0) {
            if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null) return;
            stage++;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(6);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel(WORLD,
                    new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47,false,false), a -> a.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (++age > 2900) { mc.stop(); return; }
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null || mc.level == null || !WORLD.equals(server.getWorldData().getLevelName())) return;
        var id = mc.player.getUUID();
        if (mc.screen instanceof com.pinnacle.pop.client.ChronicleScreen
                || mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (mc.screen != null) return;
        if (stage == 1) {
            if (++wait < 90) return;
            stage++; wait = 0;
            server.execute(() -> {
                var l = server.overworld();
                var p = server.getPlayerList().getPlayer(id);
                p.setItemInHand(InteractionHand.MAIN_HAND, Sabers.Design.SOLSTICE.item.get().getDefaultInstance());
                p.teleportTo(l, X+20.5, Y, Z+3.5, 90, 0);
                var stand = EntityType.ARMOR_STAND.create(l);
                stand.moveTo(X+5.3,Y-.1,Z+3.5,90,8);
                stand.setNoGravity(true);
                stand.setInvisible(true);
                l.addFreshEntity(stand);
                camera = stand.getId();
            });
            return;
        }
        // Keep step with a slow server, or staged moments are missed on a busy machine.
        if (FIRST == 10 && wait >= 60 && server.getTickCount() == lastTick) return;
        lastTick = server.getTickCount();
        if (++wait < 60) return;
        int view = FIRST + (wait-60)/LENGTH, t = (wait-60)%LENGTH;
        if (FIRST == 4) { gallery(mc, server, id, wait - 60); return; }
        if (FIRST == 10) { night(mc, server, id, wait - 60); return; }
        if (FIRST == 9) { paired(mc, server, id, wait - 60); return; }
        if (FIRST >= 6) { film(mc, server, id, wait - 60); return; }
        if (FIRST == 5) { riposte(mc, server, id, wait - 60); return; }
        if (view == 4 || view == 3 && t > 120) { mc.setCameraEntity(mc.player); mc.stop(); return; }
        if (t == 0) {
            mc.options.hideGui = view == 0;
            mc.options.setCameraType(view == 1 ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
            mc.setCameraEntity(view == 0 && mc.level.getEntity(camera) != null ? mc.level.getEntity(camera) : mc.player);
            if (view > 0 && com.pinnacle.pop.compat.Compat.epicFight()) Modes.battle(mc);
            server.execute(() -> spawn(server.overworld(), id, view));
        }
        if (view > 0 && com.pinnacle.pop.compat.Compat.epicFight()) Modes.battle(mc);
        if (view > 0) KeyMapping.set(InputConstants.getKey(InputConstants.KEY_Z, 0), t > 215 && t % 60 < 34);
        server.execute(() -> {
            if (one == null) return;
            var stand = server.overworld().getEntity(camera);
            if (view == 0 && two != null && stand != null) {
                var mid = one.position().lerp(two.position(), .5);
                stand.teleportTo(mid.x + 4.2, Y - .3, mid.z);
            }
            LivingEntity rival = view == 0 ? two : server.getPlayerList().getPlayer(id);
            one.setTarget(rival);
            if (two != null) two.setTarget(one);
        });
        if (view > 0) {
            // Face the opponent, swing in short bursts and rest between them.
            var foe = one == null ? null : mc.level.getEntity(one.getId());
            if (foe != null) {
                var line = foe.getEyePosition().subtract(mc.player.getEyePosition());
                mc.player.setYRot((float)Math.toDegrees(Math.atan2(-line.x, line.z)));
                mc.player.setXRot((float)-Math.toDegrees(Math.atan2(line.y, line.horizontalDistance())));
            }
            if (view == 3 ? t > 24 && t % 9 == 0 : t > 40 && t % 90 > 45 && t % 13 == 0)
                KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(0));
        }
        if (t > 24 && (view == 3 || t % 3 == 0))
            Screenshot.grab(mc.gameDirectory, "duel-"+view+"-"+String.format("%03d",t)+".png", mc.getMainRenderTarget(), c -> {});
    }

    // The same catch and recovery in each view, followed by an actual held guard and release.
    private static void paired(Minecraft mc, net.minecraft.client.server.IntegratedServer server, java.util.UUID id, int tick) {
        int view = tick / 130, t = tick % 130;
        if (view == 3) { mc.stop(); return; }
        if (com.pinnacle.pop.compat.Compat.epicFight()) Modes.battle(mc);
        if (tick == 0) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            p.teleportTo(server.overworld(), X+.5, Y, Z+3.5, 0, 4);
            p.setItemInHand(InteractionHand.OFF_HAND, Sabers.Design.SOLSTICE.item.get().getDefaultInstance());
        });
        if (t == 0) {
            mc.options.hideGui = view != 2;
            mc.options.setCameraType(view == 0 ? CameraType.THIRD_PERSON_FRONT
                    : view == 1 ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        }
        BladeForm line = switch (t) {
            case 20 -> BladeForm.RIGHT;
            case 40 -> BladeForm.LEFT;
            case 60 -> BladeForm.HIGH;
            case 80 -> BladeForm.HANG;
            default -> null;
        };
        if (line != null) server.execute(() -> FilmReel.reflex(server.getPlayerList().getPlayer(id), line));
        if (t >= 100 && t < 114 && t % 4 == 0)
            Network.CH.sendToServer(new GuardInput(true, false, 0, 0, 0));
        if (t == 114) Network.CH.sendToServer(GuardInput.DOWN);
        if (t >= 16 && t % 2 == 0)
            Screenshot.grab(mc.gameDirectory,"solstice-"+view+"-"+t+".png",mc.getMainRenderTarget(),c->{});
    }

    private static void place(SaberDuelist mob, double z, float yaw) {
        mob.moveTo(X + .5, Y, Z + z, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        mob.setHealth(600);
    }

    private static void gallery(Minecraft mc, net.minecraft.client.server.IntegratedServer server, java.util.UUID id, int t) {
        final int beat = 40;
        if (t == 0) {
            mc.options.hideGui = true;
            mc.setCameraEntity(mc.level.getEntity(camera));
            server.execute(() -> {
                spawn(server.overworld(), id, 0);
                one.setNoAi(true);
                two.setNoAi(true);
                server.overworld().setDayTime(5000);
                server.overworld().getEntity(camera).teleportTo(X + 4.3, Y - .75, Z + 3.5);
            });
        }
        int step = (t - 40) / beat, frame = (t - 40) % beat;
        if (t < 40) return;
        if (step >= com.pinnacle.pop.compat.DuelGallery.COUNT) { mc.setCameraEntity(mc.player); mc.stop(); return; }
        if (frame == beat - 4 || t == 40) server.execute(() -> {
            place(one, 5.0, 300);
            place(two, 2.0, 180);
        });
        if (frame == 0) server.execute(() -> com.pinnacle.pop.compat.DuelGallery.play(step, one, two));
        if (frame % 2 == 0)
            Screenshot.grab(mc.gameDirectory, "duel-4-"+String.format("%02d%02d",step,frame)+".png", mc.getMainRenderTarget(), c -> {});
    }

    // 6: each flurry between two duelists from the side, then a leap and a death. 7: the player keeps time in third person,
    // then wins the duel. 8: the same in first person.
    private static long flurryAt = -1;
    private static void film(Minecraft mc, net.minecraft.client.server.IntegratedServer server, java.util.UUID id, int t) {
        int view = FIRST;
        final int part = 90;
        int step = t / part, frame = t % part;
        int parts = view == 6 ? 6 : view == 8 ? 4 : 3;
        if (step >= parts) { mc.setCameraEntity(mc.player); mc.stop(); return; }
        if (t == 0) {
            mc.options.setCameraType(view != 7 ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
            mc.setCameraEntity(view == 6 ? mc.level.getEntity(camera) : mc.player);
            mc.options.hideGui = view == 6;
        }
        if (view > 6 && com.pinnacle.pop.compat.Compat.epicFight()) Modes.battle(mc);
        if (frame == 0) server.execute(() -> {
            var l = server.overworld();
            var p = server.getPlayerList().getPlayer(id);
            spawn(l, id, view == 6 ? 0 : 1);
            l.setDayTime(view == 6 ? 5000 : 13000);
            one.goalSelector.removeAllGoals(g -> true);
            one.targetSelector.removeAllGoals(g -> true);
            if (two != null) {
                two.goalSelector.removeAllGoals(g -> true);
                two.targetSelector.removeAllGoals(g -> true);
                place(one, 4.7, 180);
                place(two, 2.3, 0);
            } else {
                place(one, 3.9, 180);
                p.teleportTo(l, X + .5, Y, Z + 1.5, 0, 4);
            }
            l.getEntity(camera).teleportTo(X + 4.3, Y - .55, Z + 3.5);
        });
        if (frame == 12 && !(view == 8 && step == 3)) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            LivingEntity rival = view == 6 ? two : p;
            if (step < 3 && !(view > 6 && step == 2)) com.pinnacle.pop.combat.FilmReel.flurry(rival, one, view == 6 ? step : step == 0 ? 0 : 2);
            else if (view == 6 && step == 3) com.pinnacle.pop.combat.FilmReel.lock(rival, one);
            else if (view == 6 && step == 4) { place(one, 7.4, 180); com.pinnacle.pop.combat.Flourish.COIL.play(one); }
            else com.pinnacle.pop.combat.FilmReel.kill(rival, one);
            flurryAt = server.overworld().getGameTime();
        });
        if (view == 6 && step == 4 && frame >= 23) server.execute(() -> com.pinnacle.pop.combat.FilmReel.leap(one, two, t % part - 23));
        // Track the pair from one side as they circle.
        if (view == 6 && one != null && two != null && mc.level.getEntity(camera) instanceof LivingEntity stand
                && mc.level.getEntity(one.getId()) != null && mc.level.getEntity(two.getId()) != null) {
            var a = mc.level.getEntity(one.getId()).position();
            var b = mc.level.getEntity(two.getId()).position();
            var at = a.lerp(b, .5).add(4.4, -.45, 0);
            stand.moveTo(at.x, at.y, at.z, 90, 0);
        }
        // Last, three cuts across a wall while the marks cool.
        if (view == 8 && step == 3) {
            if (frame == 2) server.execute(() -> {
                one.discard();
                for (int x = -2; x < 4; x++) for (int y = 0; y < 4; y++)
                    server.overworld().setBlockAndUpdate(new net.minecraft.core.BlockPos((int) X + x, (int) Y + y, (int) Z + 5), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
            });
            if (frame == 14 || frame == 22 || frame == 30) com.pinnacle.pop.client.fx.FilmScar.cut(mc, (frame - 14) / 8);
        }
        if (view > 6 && step < 2) {
            long age = mc.level.getGameTime() - flurryAt;
            for (int i = 0; i < com.pinnacle.pop.combat.BladeFlurry.BEATS.length; i++)
                if (age == com.pinnacle.pop.combat.BladeFlurry.BEATS[i] + (step == 0 ? 0 : i == 2 ? -5 : 1)) com.pinnacle.pop.client.FilmKeys.press(mc);
        }
        if (frame >= 10 && frame % 2 == 0)
            Screenshot.grab(mc.gameDirectory, "duel-"+view+"-"+String.format("%d%02d",step,frame)+".png", mc.getMainRenderTarget(), c -> {});
    }

    private static volatile float nightYaw;
    private static final int[] NIGHT = {0, 170, 260, 350, 440};
    private static final int START = Integer.parseInt(System.getenv().getOrDefault("POP_DUEL_PART", "0"));

    private static void night(Minecraft mc, net.minecraft.client.server.IntegratedServer server, java.util.UUID id, int t) {
        int part = 0;
        t += NIGHT[START];
        while (part < 4 && t >= NIGHT[part + 1]) part++;
        if (part == 4) { mc.setCameraEntity(mc.player); mc.stop(); return; }
        final int step = part, frame = t - NIGHT[part];
        if (frame == 0) {
            mc.options.hideGui = step < 3;
            mc.options.setCameraType(step == 2 ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
            mc.setCameraEntity(step < 2 ? mc.level.getEntity(camera) : mc.player);
            server.execute(() -> {
                var l = server.overworld();
                if (step == START) for (int x = -18; x <= 18; x++) for (int z = -18; z <= 18; z++) {
                    var at = new net.minecraft.core.BlockPos(X + x, Y - 1, Z + z);
                    l.setBlock(at, net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState(), 2);
                    if (x == -4 && Math.floorMod(z, 5) == 0) for (int y = 1; y < 5; y++)
                        l.setBlock(at.above(y), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState(), 2);
                }
                spawn(l, id, step < 2 ? 0 : 1);
                l.setDayTime(18000);
                if (step == 1) {
                    for (var m : new SaberDuelist[]{one, two}) {
                        m.goalSelector.removeAllGoals(g -> true);
                        m.targetSelector.removeAllGoals(g -> true);
                    }
                    place(one, 4.7, 180);
                    place(two, 2.3, 0);
                }
            });
        }
        if (step > 1 && com.pinnacle.pop.compat.Compat.epicFight()) Modes.battle(mc);
        if (step == 1 && frame == 12) server.execute(() -> FilmReel.flurry(two, one, 2));
        if (step != 1) server.execute(() -> {
            if (one == null) return;
            one.setTarget(step == 0 ? two : server.getPlayerList().getPlayer(id));
            if (two != null) two.setTarget(one);
        });
        var a = one == null ? null : mc.level.getEntity(one.getId());
        if (a != null && step < 2 && two != null && mc.level.getEntity(two.getId()) instanceof LivingEntity b
                && mc.level.getEntity(camera) instanceof LivingEntity stand) {
            var line = b.position().subtract(a.position()).multiply(1, 0, 1).normalize();
            // Behind one fighter, a little to the side.
            var from = line.yRot(step == 0 ? .5f : 1.35f);
            var at = (step == 0 ? b.position() : a.position().lerp(b.position(), .5)).add(from.scale(step == 0 ? 3.4 : 4.4)).add(0, .75, 0);
            stand.moveTo(at.x, at.y, at.z, 0, 0);
            nightYaw = (float)Math.toDegrees(Math.atan2(from.x, -from.z));
        }
        if (a != null && step > 1) {
            var line = a.getEyePosition().subtract(mc.player.getEyePosition());
            mc.player.setYRot((float)Math.toDegrees(Math.atan2(-line.x, line.z)));
            mc.player.setXRot((float)-Math.toDegrees(Math.atan2(line.y, line.horizontalDistance())) + 8);
            if (frame > 20 && frame % 9 == 0) KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(0));
        }
        if (step > 1 && frame >= 40 && frame < 44) com.pinnacle.pop.client.fx.FilmScar.drag(mc, frame - 40);
        if (frame > 14)
            Screenshot.grab(mc.gameDirectory, "duel-10-"+String.format("%d%03d",step,frame)+".png", mc.getMainRenderTarget(), c -> {});
    }

    private static volatile boolean ready;

    private static void riposte(Minecraft mc, net.minecraft.client.server.IntegratedServer server, java.util.UUID id, int t) {
        final int part = 150;
        if (t >= part * 3) { mc.setCameraEntity(mc.player); mc.stop(); return; }
        if (t == 0) server.execute(() -> {
            spawn(server.overworld(), id, 1);
            server.overworld().setDayTime(5000);
        });
        if (t % part == 0) {
            mc.options.setCameraType(t == part ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
            mc.setCameraEntity(t == 0 ? mc.level.getEntity(camera) : mc.player);
            mc.options.hideGui = t == 0;
        }
        if (com.pinnacle.pop.compat.Compat.epicFight()) Modes.battle(mc);
        // The guard stays up. A player should be able to answer straight out of it.
        // Sent directly because the guard key is ignored while this window is in the background.
        if (t > 20 && t % 4 == 0) com.pinnacle.pop.net.Network.CH.sendToServer(new com.pinnacle.pop.net.GuardInput(true,false,0,0,0));
        server.execute(() -> {
            if (one == null) return;
            var player = server.getPlayerList().getPlayer(id);
            one.setTarget(player);
            var mid = one.position().lerp(player.position(), .5);
            server.overworld().getEntity(camera).teleportTo(mid.x + 4.2, Y - .3, mid.z);
            boolean now = com.pinnacle.pop.combat.BladeDuel.riposteTarget(player) != null;
            if (now != ready) System.out.println("DUEL riposte " + now + " at " + t);
            ready = now;
        });
        var foe = one == null ? null : mc.level.getEntity(one.getId());
        if (foe != null) {
            var line = foe.getEyePosition().subtract(mc.player.getEyePosition());
            mc.player.setYRot((float)Math.toDegrees(Math.atan2(-line.x, line.z)));
            mc.player.setXRot((float)-Math.toDegrees(Math.atan2(line.y, line.horizontalDistance())));
        }
        if (ready && t % 4 == 0) KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(0));
        if (t > 20 && t % 2 == 0)
            Screenshot.grab(mc.gameDirectory, "duel-5-"+String.format("%03d",t)+".png", mc.getMainRenderTarget(), c -> {});
    }

    private static final class Modes {
        static void battle(Minecraft mc) {
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getEntityPatch(mc.player,
                    yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch.class);
            if (patch != null && !patch.isEpicFightMode()) {
                System.out.println("DUEL entering battle mode at " + wait);
                patch.toEpicFightMode(true);
            }
        }
    }
}
