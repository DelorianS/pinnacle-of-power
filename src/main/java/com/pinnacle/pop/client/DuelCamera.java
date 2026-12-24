package com.pinnacle.pop.client;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.combat.BladeFlurry;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;

import static com.pinnacle.pop.combat.BladeLock.*;

/** Local, render-only camera beats. No perspective switch, mouse movement or simulation slowdown. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class DuelCamera {
    private static final int FINISH = 7, REVERSAL = 8, FLURRY = 10, FINALE = 11;
    private static final int RETURN = 13;
    private static Vec3 rest = Vec3.ZERO;
    private static long resultAt = -100;
    private static int cue = CANCEL, result, opponent;
    private static long start;
    private static float direction, weight = 1;
    private static long beat = -100;
    private static int playerId;

    public static void clear() { cue = CANCEL; }

    public static void contact(int a, int b, int kind, long tick, int winner) {
        var p = Minecraft.getInstance().player;
        if (p == null || p.isSpectator() || (p.getId() != a && p.getId() != b)) return;
        if (kind != FINISH) DuelRumble.pulse(kind);
        if ((kind == GUARD || kind == PARRY) && p.getId() != b) return;
        if (kind == CANCEL) {
            if (cue != FINALE) clear();
            return;
        }
        if (cue == FINALE && age(p, 0) < closing()) return;
        if (cue == FLURRY && age(p, 0) < lifetime()) {
            // The camera is already placed. It only needs to know who won.
            if (kind == BREAK || kind == PARRY) {
                result = winner < 0 ? 0 : winner == p.getId() ? 1 : -1;
                resultAt = p.level().getGameTime();
            }
            return;
        }
        if (kind != LOCK && kind != BREAK && (cue == LOCK || cue == BREAK) && age(p, 0) < lifetime()) return;
        if (kind != LOCK && kind != BREAK && kind != REVERSAL && cue != CANCEL && age(p, 0) < 6) return;
        // A flurry of catches must not pump the lens. Only the first beat of an exchange moves it fully.
        long now = p.level().getGameTime();
        weight = kind == LOCK || kind == BREAK || kind == FINISH || kind == REVERSAL || kind == STAGGER
                || now - beat > 32 || now < beat ? 1 : .3f;
        beat = now;
        cue = kind;
        playerId = p.getId();
        opponent = a == playerId ? b : a;
        start = kind == LOCK ? Math.min(tick, p.level().getGameTime()) : p.level().getGameTime();
        result = winner < 0 ? 0 : winner == playerId ? 1 : -1;
        direction = p.getMainHandItem().getItem() instanceof SaberItem item && item.design == Design.VESPER ? -1 : 1;
    }

    static void flurry(int foe, long tick) {
        var p = Minecraft.getInstance().player;
        cue = FLURRY;
        playerId = p.getId();
        opponent = foe;
        start = tick;
        weight = 1;
        result = 0;
        resultAt = -100;
        direction = 1;
    }

    static void endFlurry() { if (cue == FLURRY) clear(); }
    static int rival() { return opponent; }

    public static void finale(int winner, int fallen, boolean staged) {
        var p = Minecraft.getInstance().player;
        if (p == null || p.isSpectator() || p.getId() != winner || !staged) return;
        DuelRumble.pulse(BREAK);
        cue = FINALE;
        playerId = winner;
        opponent = fallen;
        start = p.level().getGameTime();
        weight = 1;
        direction = 1;
        var body = p.level().getEntity(fallen);
        if (body != null) rest = body.position();
    }

    public static void finisher(int owner, boolean finishingCut) {
        if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getId() == owner) {
            if (finishingCut) DuelRumble.pulse(BREAK);
            contact(owner, -1, FINISH, 0, -1);
        }
    }

    public static void reversal(int owner, int target) {
        contact(owner, target, REVERSAL, 0, owner);
    }

    /** Plain models drop at once. Epic Fight plays the whole fall. */
    private static int closing() { return Compat.epicFight() ? 74 : 46; }

    private static int lifetime() { return cue == FLURRY ? BladeFlurry.END + RETURN : cue == FINALE ? closing() : cue == LOCK ? DURATION + 5 : cue == BREAK ? 20 : 10; }

    private static float age(LocalPlayer p, double partial) {
        return (float)(p.level().getGameTime() - start + partial);
    }

    private static float frame(Minecraft mc, double partial) {
        var player = mc.player;
        if (cue == CANCEL || player == null || mc.getCameraEntity() != player || player.isSpectator()
                || mc.screen != null || player.isScoping()) return -1;
        if (player.getId() != playerId || !player.isAlive() || !(player.getMainHandItem().getItem() instanceof SaberItem)
                || (cue == LOCK || cue == FLURRY) && player.level().getEntity(opponent) == null) {
            clear();
            return -1;
        }
        float age = age(player, partial);
        // The moment belongs to the player. Moving or taking a hit gives the camera straight back.
        if (cue == FINALE && age > 8 && age < closing() - RETURN && (player.hurtTime > 0
                || player.input != null && (player.input.forwardImpulse != 0 || player.input.leftImpulse != 0 || player.input.jumping))) {
            start -= (long)(closing() - RETURN - age);
            age = age(player, partial);
        }
        if (age >= lifetime()) clear();
        return cue == CANCEL ? -1 : age;
    }

    private static float ease(float t) {
        float x = Mth.clamp(t, 0, 1);
        return x*x*(3-2*x);
    }

    private static float pressure(float t) {
        return (.72f * ease(t/6) + .28f * ease((t-7)/(BEAT-7)))
                * (1 - .22f * ease((t-BEAT)/5)) * (1 - ease((t-DURATION)/5));
    }

    @SubscribeEvent
    public static void zoom(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        var mc = Minecraft.getInstance();
        float t = frame(mc, event.getPartialTick());
        if (t < 0) return;
        float delta = switch (cue) {
            case GUARD -> -.028f * ease(t/2) * (1-ease((t-2)/7));
            case LOCK -> -.205f * pressure(t);
            case BREAK -> -.16f * (1-ease(t/4)) + .065f * ease(t/4) * (1-ease((t-4)/7));
            case STAGGER -> -.105f * ease(t/1.5f) * (1-ease((t-2)/7));
            case FINISH -> -.092f * ease(t/2) * (1-ease((t-2)/8));
            case FLURRY -> flurryZoom(t);
            case FINALE -> -.17f * ease(t/7) * (1-ease((t-closing()+RETURN)/RETURN));
            case REVERSAL -> -.085f * ease(t/1.5f) * (1-ease((t-1.5f)/3))
                    + .045f * ease((t-2)/3) * (1-ease((t-5)/5));
            default -> -.057f * ease(t/2) * (1-ease((t-2)/6));
        };
        double factor = mc.options.fovEffectScale().get() * (mc.options.getCameraType().isFirstPerson() ? .46 : 1);
        event.setFOV(event.getFOV() * (1 + delta * weight * factor));
    }

    @SubscribeEvent
    public static void roll(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        if (mc.player!=null && mc.getCameraEntity()==mc.player && mc.screen==null
                && mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK
                && mc.player.getMainHandItem().getItem() instanceof com.pinnacle.pop.item.BlasterItem) {
            aim(mc,event);
            return;
        }
        float t = frame(mc, event.getPartialTick());
        if (mc.options.getCameraType().isFirstPerson()) return;
        if (mc.player != null && mc.getCameraEntity() == mc.player && mc.screen == null
                && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK
                && SaberItem.lit(mc.player.getMainHandItem()) && cue != LOCK && cue != BREAK && cue != FINISH && cue != FLURRY && cue != FINALE)
            guardView(mc, event);
        if (t < 0) return;
        if (cue == FLURRY || cue == FINALE) {
            if (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) staged(mc, event, t);
            return;
        }
        if (opponent>=0 && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            float blend = cue == LOCK ? pressure(t) : cue==BREAK ? .78f * (1-ease(t/9))
                    : cue == REVERSAL ? .31f * ease(t/2) * (1-ease((t-2)/8))
                    : .105f * ease(t/2) * (1-ease((t-2)/6));
            shoulder(mc, event, blend * weight * mc.options.fovEffectScale().get().floatValue());
        }
        float angle = switch (cue) {
            case GUARD -> -.65f * Mth.sin(Mth.PI * Math.min(1,t/8));
            case LOCK -> pressure(t) * (2.3f - 1.4f*ease((t-BEAT)/4));
            case BREAK -> .7f*(1-ease(t/3)) - 2.6f*Mth.sin(Mth.PI * Math.min(1,t/9));
            case STAGGER -> 1.15f * Mth.sin(Mth.PI * Math.min(1,t/9));
            case REVERSAL -> -1.65f * Mth.sin(Mth.PI * Math.min(1,t/8));
            default -> .48f*Mth.sin(Mth.PI * Math.min(1,t/8));
        };
        event.setRoll(event.getRoll() + angle * weight * direction * mc.options.damageTiltStrength().get().floatValue());
    }

    // Forge exposes camera angles but Camera.setPosition(Vec3) is protected in 1.20.1.
    // Keep ordinary zoom available if a replacement camera prevents repositioning.
    private static Method position;
    private static boolean unavailable;
    private static Vec3 lastPosition;

    private static void shoulder(Minecraft mc, ViewportEvent.ComputeCameraAngles event, float blend) {
        Camera camera = event.getCamera();
        Vec3 original = camera.getPosition();
        if (unavailable || blend < .001f || original == lastPosition || !camera.isDetached()) return;
        var rival = mc.level.getEntity(opponent);
        if (rival == null) return;
        float partial = (float)event.getPartialTick();
        Vec3 eye = mc.player.getEyePosition(partial);
        Vec3 axis = rival.getEyePosition(partial).subtract(eye);
        Vec3 view = eye.subtract(original);
        if (view.lengthSqr() < 2.25 || axis.normalize().dot(view.normalize()) < .55) return;
        Vec3 focus = eye.add(axis.scale(.5)).add(0, -.39, 0);
        // Slide off the fighter's back so the opponent and crossing remain visible.
        // Favor the weapon side. Looking down Solstice's axis hides the entire blade behind its pommel.
        boolean staff = direction < 0;
        Vec3 offset = view.normalize().cross(new Vec3(0,1,0)).scale(staff ? -2.85 : -3.56)
                .add(view.scale(staff ? .31 : .58)).add(0, .31, 0).scale(blend);
        move(mc,event,blend,eye,offset,focus);
    }

    /** In close, with a breath out for the turn and a punch on the last crossing. */
    private static float flurryZoom(float t) {
        int last = BladeFlurry.BEATS[BladeFlurry.BEATS.length - 1];
        float hit = 0;
        for (int beat : BladeFlurry.BEATS) if (t >= beat) hit = Math.max(hit, 1 - (t - beat) / 4);
        return (-.10f * ease(t/10) + .07f * ease((t-40)/5) * (1-ease((t-last+3)/3)) - .055f * hit * hit)
                * (1-ease((t-BladeFlurry.END)/RETURN));
    }

    /** Leave the player's back and look along the exchange from the side, so both fighters and the crossing stay in frame. */
    private static void staged(Minecraft mc, ViewportEvent.ComputeCameraAngles event, float t) {
        Camera camera = event.getCamera();
        Vec3 original = camera.getPosition();
        if (unavailable || original == lastPosition || !camera.isDetached()) return;
        var rival = mc.level.getEntity(opponent);
        boolean end = cue == FINALE;
        if (rival == null && !end) return;
        float partial = (float)event.getPartialTick();
        // The body may be gone before the camera is home.
        if (rival != null) rest = rival.getPosition(partial);
        float in = ease(t / (end ? 9 : 11));
        float blend = in * (1 - ease((t - lifetime() + RETURN) / (RETURN - 1))) * mc.options.fovEffectScale().get().floatValue();
        if (blend < .001f) return;
        Vec3 eye = mc.player.getEyePosition(partial);
        Vec3 there = rest.add(0, mc.player.getEyeHeight(), 0);
        Vec3 axis = there.subtract(eye).multiply(1, 0, 1);
        if (axis.lengthSqr() < .01) return;
        axis = axis.normalize();
        // Circle toward the open side. Never cross the line between the fighters.
        float angle = (float)Math.toRadians(end ? 48 + 46 * t / closing() : 58 + 26 * t / BladeFlurry.END);
        double radius = end ? 4.5 - .5 * ease(t / 50) : 3.9 - .35 * ease(t / 30);
        Vec3 focus = eye.lerp(there, end ? .5 + .10 * ease((t - 8) / 18) : .5).add(0, end ? -.55 - .28 * ease((t - 10) / 26) : -.42, 0);
        Vec3 out = axis.scale(-Math.cos(angle)).add(new Vec3(axis.z, 0, -axis.x).scale(Math.sin(angle)));
        Vec3 desired = focus.add(out.scale(radius)).add(0, end ? .05 : .30, 0);
        move(mc, event, blend, eye, desired.subtract(original).scale(blend), focus);
        event.setRoll(event.getRoll() + (end ? 1.6f : 1.1f) * blend * mc.options.damageTiltStrength().get().floatValue());
    }

    private static void guardView(Minecraft mc, ViewportEvent.ComputeCameraAngles event) {
        var motion = WeaponMotion.get(mc.player);
        var camera = event.getCamera();
        if (motion == null || unavailable || !camera.isDetached() || camera.getPosition() == lastPosition) return;
        float frame = (float)event.getPartialTick();
        float blend = ease(Mth.lerp(frame, motion.oldShoulder, motion.shoulder)) * mc.options.fovEffectScale().get().floatValue();
        if (blend < .001f) return;
        Vec3 eye = mc.player.getEyePosition(frame);
        Vec3 view = eye.subtract(camera.getPosition());
        Vec3 forward = mc.player.getViewVector(frame);
        if (view.lengthSqr() < 2.25 || view.normalize().dot(forward) < .995) return;
        // A steady over-shoulder view while holding guard keeps the defender's head out of the crossing.
        Vec3 offset = view.normalize().cross(new Vec3(0,1,0)).scale(-2.42)
                .add(view.scale(.55)).add(0,.28,0).scale(blend);
        move(mc,event,blend,eye,offset,eye.add(forward.scale(1.65)).add(0,-.24,0));
    }

    private static void aim(Minecraft mc, ViewportEvent.ComputeCameraAngles event) {
        var motion = WeaponMotion.get(mc.player);
        Camera camera = event.getCamera();
        if (motion==null || !camera.isDetached() || unavailable || camera.getPosition()==lastPosition) return;
        float frame = (float)event.getPartialTick();
        float blend = ease(motion.aim(frame))*mc.options.fovEffectScale().get().floatValue();
        if (blend<.001f) return;
        Vec3 eye = mc.player.getEyePosition(frame);
        Vec3 forward = mc.player.getViewVector(frame);
        Vec3 view = eye.subtract(camera.getPosition());
        // Leave an existing shoulder camera or a tight space alone.
        if (view.lengthSqr()<2.25 || view.normalize().dot(forward)<.995) return;
        Vec3 right = Vec3.directionFromRotation(0,mc.player.getViewYRot(frame)+90);
        Vec3 offset = right.scale(.83).add(view.scale(.34)).add(0,.08,0).scale(blend);
        Vec3 origin = eye;
        Vec3 focus = mc.level.clip(new ClipContext(origin,origin.add(forward.scale(48)),ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,mc.player)).getLocation();
        var area = mc.player.getBoundingBox().expandTowards(focus.subtract(origin)).inflate(.6);
        var target = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(mc.player,origin,focus,
                area,e->e.isPickable() && !e.isSpectator(),origin.distanceToSqr(focus));
        if (target!=null) focus = target.getLocation();
        move(mc,event,blend,eye,offset,focus);
    }

    private static void move(Minecraft mc, ViewportEvent.ComputeCameraAngles event,float blend,
                             Vec3 eye,Vec3 offset,Vec3 focus) {
        Camera camera = event.getCamera();
        Vec3 original = camera.getPosition();
        Vec3 desired = original.add(offset);
        var hit = mc.level.clip(new ClipContext(original, desired, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() != HitResult.Type.MISS) {
            double safe = Math.max(0, hit.getLocation().distanceTo(original) - .32);
            desired = original.add(offset.normalize().scale(safe));
            blend *= (float)(safe / offset.length());
        }
        if (mc.level.clip(new ClipContext(eye, desired, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                mc.player)).getType() != HitResult.Type.MISS) return;
        try {
            if (position == null) position = ObfuscationReflectionHelper.findMethod(Camera.class, "m_90581_", Vec3.class);
            position.invoke(camera, desired);
            lastPosition = camera.getPosition();
        } catch (ReflectiveOperationException | RuntimeException blocked) {
            unavailable = true;
            return;
        }
        Vec3 look = focus.subtract(desired);
        float yaw = (float)Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float)-Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        // Match the moving midpoint without touching the player's actual aim.
        float weight = ease(blend * 3);
        event.setYaw(Mth.rotLerp(weight, event.getYaw(), yaw));
        event.setPitch(Mth.lerp(weight, event.getPitch(), pitch));
    }

    static boolean inDuel(Minecraft mc) {
        return (cue == LOCK || cue == BREAK || cue == FLURRY || cue == FINALE) && frame(mc, mc.getFrameTime()) >= 0;
    }

    static void draw(Minecraft mc, GuiGraphics g, int w, int h) {
        float t = frame(mc, mc.getFrameTime());
        if (t < 0 || (cue != LOCK && cue != BREAK && cue != FLURRY && cue != FINALE)) return;
        float strength = cue == LOCK ? pressure(t) : cue == FLURRY ? 1.35f * ease(t/7) * (1-ease((t-BladeFlurry.END)/9))
                : cue == FINALE ? 2.1f * ease(t/6) * (1-ease((t-closing()+RETURN)/(RETURN-2))) : .78f * (1-ease(t/7));
        int bar = Math.round(h * .043f * strength * mc.options.fovEffectScale().get().floatValue());
        if (bar > 0) {
            g.fill(0, 0, w, bar, 0xDA03050B);
            g.fill(0, h-bar, w, h, 0xDA03050B);
        }
        if (cue == FLURRY) {
            // The verdict arrives with the last crossing and runs on its own clock.
            t = mc.level.getGameTime() + mc.getFrameTime() - resultAt;
            if (t > 20) return;
        } else if (cue != BREAK) return;
        int color = result > 0 ? 0xFFDF82 : result == 0 ? 0xC6DCFF : 0xFF8468;
        int alpha = (int)(255 * (1-ease((t-12)/8)));
        if (alpha < 5) return;
        int y = h/6 + 6 - Math.round(6*ease(t/6));
        int length = (int)(42*ease(t/4));
        g.fill(w/2-length, y+10, w/2+length, y+11, (alpha/2 << 24) | color);
        g.drawCenteredString(mc.font, Component.translatable("hud.pinnacleofpower.duel." +
                (result > 0 ? "win" : result == 0 ? "draw" : "loss")), w/2, y, (alpha << 24) | color);
    }

    private DuelCamera() {}
}
