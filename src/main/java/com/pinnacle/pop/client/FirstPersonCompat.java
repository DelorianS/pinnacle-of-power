package com.pinnacle.pop.client;

import com.pinnacle.pop.compat.Compat;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.config.ClientConfig;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Let First-person Model draw Epic Fight's world model, including the held item layers. */
@Mod.EventBusSubscriber(modid = "pinnacleofpower", value = Dist.CLIENT)
public final class FirstPersonCompat {
    private static MethodHandle enabled, rendering;
    private static boolean unavailable;
    private static boolean restore;
    private static org.joml.Vector3f bodyOrigin;

    // The model mod offsets the local player. Recover the rendered feet in camera space
    // from this frame's actual transform rather than assuming a configured offset.
    public static net.minecraft.world.phys.Vec3 modelOrigin(com.mojang.blaze3d.vertex.PoseStack view) {
        if (bodyOrigin == null) return null;
        var v = new org.joml.Matrix4f(view.last().pose()).invert().transformPosition(new org.joml.Vector3f(bodyOrigin));
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().add(v.x, v.y, v.z);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void frame(TickEvent.RenderTickEvent event) {
        if (unavailable || !Compat.epicFight()) return;
        try {
            // Epic Fight 20.15 checks this same flag both in its firstperson activation
            // veto and in RenderHandEvent. Release both together only during rendering.
            if (restore) {
                ClientConfig.enableAnimatedFirstPersonModel = true;
                restore = false;
            }
            bodyOrigin = null;
            if (event.phase != TickEvent.Phase.START) return;
            var mc = Minecraft.getInstance();
            if (mc.screen != null || mc.player == null || mc.getCameraEntity() != mc.player || mc.player.isSpectator()
                    || !mc.options.getCameraType().isFirstPerson() || !ClientConfig.enableAnimatedFirstPersonModel) return;
            if (enabled == null) {
                if (!ModList.get().isLoaded("firstperson")) {
                    unavailable = true;
                    return;
                }
                Class<?> api = Class.forName("dev.tr7zw.firstperson.api.FirstPersonAPI");
                rendering = MethodHandles.publicLookup().findStatic(api, "isRenderingPlayer", MethodType.methodType(boolean.class));
                Body.register();
                enabled = MethodHandles.publicLookup().findStatic(api, "isEnabled", MethodType.methodType(boolean.class));
            }
            if ((boolean) enabled.invokeExact()) {
                ClientConfig.enableAnimatedFirstPersonModel = false;
                restore = true;
            }
        } catch (Throwable failure) {
            if (failure instanceof VirtualMachineError fatal) throw fatal;
            unavailable = true;
            org.slf4j.LoggerFactory.getLogger("pinnacleofpower").warn("First-person Model integration unavailable", failure);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void body(RenderLivingEvent.Pre<?, ?> event) {
        if (!restore || rendering == null || event.getPartialTick() == 0 || event.getPartialTick() == 1 || event.getEntity() != Minecraft.getInstance().player) return;
        try {
            if (!(boolean) rendering.invokeExact()) return;
        } catch (Throwable failure) {
            if (failure instanceof Error error) throw error;
            rendering = null;
            org.slf4j.LoggerFactory.getLogger("pinnacleofpower").warn("Cannot detect body pass", failure);
            return;
        }
        Body.render(event);
    }

    private static final class Body {
        private static RenderLivingEvent.Pre<?, ?> drawing;

        static void register() {
            MinecraftForge.EVENT_BUS.addListener(Body::prepare);
            // Register after Epic Fight's LOWEST listener, including cancelled player renders.
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, Body::finish);
        }

        static void prepare(yesman.epicfight.api.client.forgeevent.PrepareModelEvent event) {
            if (drawing != null && event.getEntityPatch().getOriginal() == Minecraft.getInstance().player
                    && event.getMesh() instanceof yesman.epicfight.client.mesh.HumanoidMesh mesh) {
                mesh.head.setHidden(true);
                mesh.hat.setHidden(true);
                var player = Minecraft.getInstance().player;
                if (DualBlasterClient.replacesBodyHand(player, HumanoidArm.LEFT)) {
                    if (mesh.leftArm != null) mesh.leftArm.setHidden(true);
                    if (mesh.leftSleeve != null) mesh.leftSleeve.setHidden(true);
                }
                if (DualBlasterClient.replacesBodyHand(player, HumanoidArm.RIGHT)) {
                    if (mesh.rightArm != null) mesh.rightArm.setHidden(true);
                    if (mesh.rightSleeve != null) mesh.rightSleeve.setHidden(true);
                }
            }
        }

        static void render(RenderLivingEvent.Pre<?, ?> event) {
            if (drawing != null || !yesman.epicfight.client.ClientEngine.getInstance().isEpicFightMode()) return;
            // Allow LocalPlayerPatch.overrideRender only for the actual body pass.
            // Counter the model's rearward offset so sweeps can cross the view.
            // The entity dispatcher owns this pose and pops it after the player.
            var player = Minecraft.getInstance().player;
            if (!player.isPassenger() && !player.isSwimming() && !player.isFallFlying()) {
                var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, player.getViewYRot(event.getPartialTick()));
                // Fade out as we look down so the shoulders never fill the camera.
                float pitch = player.getViewXRot(event.getPartialTick());
                double offset = .28 * net.minecraft.util.Mth.clamp((55 - pitch) / 30, 0, 1);
                event.getPoseStack().translate(ahead.x * offset, 0, ahead.z * offset);
            }
            bodyOrigin = event.getPoseStack().last().pose().getTranslation(new org.joml.Vector3f());
            drawing = event;
            ClientConfig.enableAnimatedFirstPersonModel = true;
        }

        static void finish(RenderLivingEvent.Pre<?, ?> event) {
            if (drawing == event) {
                ClientConfig.enableAnimatedFirstPersonModel = false;
                drawing = null;
            }
        }
    }

    private FirstPersonCompat() {}
}
