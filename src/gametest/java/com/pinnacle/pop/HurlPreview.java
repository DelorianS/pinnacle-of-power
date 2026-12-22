package com.pinnacle.pop;

import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.power.Powers;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Opt-in client capture in a fresh flat world only. */
@Mod.EventBusSubscriber(modid="pinnacleofpower",value=Dist.CLIENT)
public final class HurlPreview {
    private static final String WORLD = "Hurl " + System.currentTimeMillis();
    private static final boolean ENABLED = "1".equals(System.getenv("POP_HURL_TEST"));
    private static int stage, age, wait;
    private static volatile int camera;
    private static final int X = 96, Z = 96, Y = -60;

    @SubscribeEvent public static void sideView(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        if (ENABLED && camera != 0 && event.getCamera().getEntity() != null
                && event.getCamera().getEntity().getId() == camera) {
            event.setYaw(90);
            event.setPitch(12);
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
            mc.createWorldOpenFlows().createFreshLevel(WORLD,
                    new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(47,false,false), a -> a.registryOrThrow(Registries.WORLD_PRESET)
                            .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            return;
        }
        if (++age > 1400) { mc.stop(); return; }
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
                var p = server.getPlayerList().getPlayer(id);
                var l = server.overworld();
                p.teleportTo(l, X+.5, Y, Z+.5, 0, 2);
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                var cloak = com.pinnacle.pop.registry.Arsenal.CLOAK.get();
                p.setItemInHand(hand, cloak.getDefaultInstance());
                cloak.use(l, p, hand);
                p.setItemInHand(hand, com.pinnacle.pop.registry.Sabers.Design.SOLSTICE.item.get().getDefaultInstance());
                PowerManager.testForce(p, true);
                PowerManager.select(p, Powers.indexOf(Powers.FORCE_HURL));
                var foe = EntityType.RAVAGER.create(l);
                foe.moveTo(X+.5, Y, Z+14.5, 180, 0);
                foe.setNoAi(true);
                foe.setPersistenceRequired();
                foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
                foe.setHealth(500);
                l.addFreshEntity(foe);
                var stand = EntityType.ARMOR_STAND.create(l);
                stand.moveTo(X+10.5,Y+2,Z+6.5,90,12);
                stand.setYHeadRot(90);
                stand.setNoGravity(true);
                stand.setInvisible(true);
                l.addFreshEntity(stand);
                camera = stand.getId();
            });
            return;
        }
        if (mc.level.dimension() != Level.OVERWORLD || ++wait < 65) return;
        int view = (wait-65)/70, t = (wait-65)%70;
        if (view == 4) { mc.setCameraEntity(mc.player); mc.stop(); return; }
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.setCameraType(switch(view) {
                case 1 -> CameraType.THIRD_PERSON_BACK;
                case 2 -> CameraType.THIRD_PERSON_FRONT;
                default -> CameraType.FIRST_PERSON;
            });
            if (view == 3 && mc.level.getEntity(camera) != null) mc.setCameraEntity(mc.level.getEntity(camera));
            server.execute(() -> {
                var l = server.overworld();
                for (int x=-2; x<=2; ++x) for (int z=2; z<=3; ++z)
                    l.setBlockAndUpdate(new BlockPos(X+x,Y-1,Z+z), Blocks.STONE.defaultBlockState());
            });
        }
        if (t == 16) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            p.setYRot(0);
            p.setXRot(2);
            PowerData.clearCooldown(p, Powers.FORCE_HURL);
            PowerData.setMana(p,100);
            PowerManager.cast(p);
            System.out.println("HURL view " + view + " at " + p.position() + " mana " + PowerData.mana(p));
        });
        if (t == 24 && view == 2) server.execute(() -> server.getPlayerList().getPlayer(id)
                .setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY));
        if (t == 15 || t == 20 || t == 24 || t == 29 || t == 33 || t == 35 || t == 38 || t == 41 || t == 53)
            Screenshot.grab(mc.gameDirectory,"hurl-"+view+"-"+(t-16)+".png",mc.getMainRenderTarget(), c -> {});
    }
}
