package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import static com.pinnacle.pop.client.fx.Lode.*;

public final class SaberFx {
    private static final Map<Hand, Draw> active = new HashMap<>();
    private static final Map<ItemStack, Draw> held = new IdentityHashMap<>();
    private record Hand(LivingEntity player, InteractionHand slot) {}

    public static float extension(ItemStack stack, float partial) {
        Draw draw = held.get(stack);
        return draw == null ? 1 : draw.progress(partial);
    }

    static void tick(ClientLevel level) {
        var mc = Minecraft.getInstance();
        SaberTrails.tick();
        held.clear();
        if (mc.player == null) return;
        active.entrySet().removeIf(entry -> {
            Hand hand = entry.getKey();
            LivingEntity player = hand.player;
            boolean left = player.isRemoved() || !player.isAlive() || player.level() != level
                    || player.isSpectator() || player.distanceToSqr(mc.player) > 32 * 32;
            Draw draw = entry.getValue();
            if (!left && player.getItemInHand(hand.slot).getItem() instanceof SaberItem item && item.design == draw.design) {
                var next = SaberStyle.read(player.getItemInHand(hand.slot));
                if (next.get(SaberStyle.Setting.HUM) == draw.hum.style.get(SaberStyle.Setting.HUM)
                        && next.get(SaberStyle.Setting.SWITCH) == draw.hum.style.get(SaberStyle.Setting.SWITCH)) return false;
            }
            draw.hum.finish();
            if (!left) sound(level, player, false, draw.design, draw.hum.style);
            return true;
        });
        for (LivingEntity player : level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(32),
                e -> e instanceof SaberDuelist || e instanceof Player)) {
            if (!player.isAlive() || player.isSpectator() || player.distanceToSqr(mc.player) > 32 * 32) continue;
            for (InteractionHand slot : InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(slot);
                if (!(stack.getItem() instanceof SaberItem saber)) continue;
                Hand hand = new Hand(player, slot);
                Draw draw = active.computeIfAbsent(hand, key -> {
                    sound(level, player, true, saber.design, SaberStyle.read(stack));
                    return new Draw(player, saber.design, SaberStyle.read(stack));
                });
                held.put(stack, draw);
                draw.tick(level, hand, SaberStyle.read(stack));
            }
        }
    }

    static void clear() {
        SaberTrails.clear();
        active.values().forEach(draw -> draw.hum.finish());
        active.clear();
        held.clear();
    }

    private static void sound(ClientLevel level, LivingEntity player, boolean on, Design design, SaberStyle style) {
        level.playLocalSound(player.getX(), player.getY(0.6), player.getZ(),
                Sabers.activation(style, on), SoundSource.PLAYERS,
                on ? .87f : .62f, style.pitch(design), false);
    }

    private static final class Draw {
        final Design design;
        final Hum hum;
        int age;
        float prevYaw, prevPitch;
        SaberTrails.Tips last;

        Draw(LivingEntity player, Design design, SaberStyle style) {
            this.design = design;
            this.prevYaw = player.getYRot();
            this.prevPitch = player.getXRot();
            this.hum = new Hum(player, design, style);
            Minecraft.getInstance().getSoundManager().play(hum);
        }

        float progress(float partial) {
            float t = Mth.clamp((age - 1 + partial) / 6f, 0, 1);
            return t * t * (3 - 2 * t);
        }

        void tick(ClientLevel level, Hand hand, SaberStyle style) {
            age++;
            hum.style = style;
            LivingEntity player = hand.player;
            var mc = Minecraft.getInstance();
            float dyaw = Mth.wrapDegrees(player.getYRot() - prevYaw);
            float dpitch = player.getXRot() - prevPitch;
            prevYaw = player.getYRot();
            prevPitch = player.getXRot();

            float turn = Mth.clamp((float) Math.hypot(dyaw, dpitch) / 26f, 0f, 1f);
            float animSwing = player.swingingArm == hand.slot ? player.getAttackAnim(1) : 0f;
            float sprint = player.isSprinting() ? 0.25f : 0f;
            float targetSpeed = Mth.clamp(Math.max(turn * 0.72f, Math.max(animSwing, sprint)), 0f, 1f);

            if (!Compat.epicFight() && player == mc.player && player.swinging && player.swingTime == 0
                    && player.swingingArm == hand.slot) {
                level.playLocalSound(player.getX(), player.getY(0.6), player.getZ(),
                        design.swing.get(), SoundSource.PLAYERS, 0.72f, style.pitch(design) * range(0.95f, 1.05f), false);
            }

            if (!Compat.epicFight() || player.isInvisible() || VoxelSwarms.isPlayerHidden(player.getId())
                    || (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())) {
                last = null;
                float rate = targetSpeed > hum.speed ? 0.45f : 0.18f;
                hum.speed = Mth.lerp(rate, hum.speed, targetSpeed);
                return;
            }
            var tips = SaberSockets.sample(player, hand.slot, design, progress(1), 1);
            if (tips == null) {
                last = null;
                float rate = targetSpeed > hum.speed ? 0.45f : 0.18f;
                hum.speed = Mth.lerp(rate, hum.speed, targetSpeed);
                return;
            }
            double speed = last == null ? 0 : last.front().distanceTo(tips.front());
            if (last != null && tips.rear() != null) speed = Math.max(speed, last.rear().distanceTo(tips.rear()));
            targetSpeed = Math.max(targetSpeed, (float) Math.min(speed, 1));
            float rate = targetSpeed > hum.speed ? 0.45f : 0.18f;
            hum.speed = Mth.lerp(rate, hum.speed, targetSpeed);
            boolean sweep = speed > .58 && speed < 5.7 && player.distanceToSqr(player.xo, player.yo, player.zo) < 4;
            if (age < 8 || sweep) {
                Color color = new Color(style.color(design));
                glow(level, tips.front(), Vec3.ZERO, color, Color.WHITE, .08f, 4, .62f);
                spark(level, tips.front(), randomUnit().scale(.08), Color.WHITE, color, .22f, .018f, 6, .25f);
            }
            if (age > 6 && sweep) {
                // Follow the rig between ticks, spending more samples on nearby, fast swings.
                int steps = speed > 1 && player.distanceToSqr(mc.player) < 16 * 16 ? 10 : 4;
                var prev = last;
                for (int i = 1; i <= steps; i++) {
                    float part = (float) i / steps;
                    var next = i == steps ? tips : SaberSockets.sample(player, hand.slot, design, 1, part);
                    if (next == null) break;
                    SaberTrails.add(design, style, prev, next, part, 1f / steps);
                    prev = next;
                }
            }
            last = tips;
        }
    }

    private static final class Hum extends AbstractTickableSoundInstance {
        private final LivingEntity player;
        private final Design design;
        float speed;

        SaberStyle style;

        Hum(LivingEntity player, Design design, SaberStyle style) {
            super(Sabers.hum(style), SoundSource.PLAYERS, RandomSource.create());
            this.style = style;
            this.player = player;
            this.design = design;
            looping = true;
            delay = 0;
            tick();
        }

        @Override public void tick() {
            x = player.getX();
            y = player.getY(.55);
            z = player.getZ();
            pitch = style.pitch(design) * (1 + speed * .28f + .016f * Mth.sin(player.tickCount * .23f));
            volume = Minecraft.getInstance().screen instanceof com.pinnacle.pop.client.SaberWorkshop shop && shop.auditioning()
                    ? 0 : (.21f + speed * .19f) * style.humGain();
            if (player.isRemoved() || !player.isAlive()) stop();
        }

        @Override public boolean canStartSilent() { return true; }

        void finish() { stop(); }
    }

    static void guard(ClientLevel level, int index, Vec3 contact, Vec3 facing, int result, int style, int owner) {
        boolean parried = result > 0;
        Color color = new Color(SaberStyle.decode(style).color(Design.values()[index]));
        Vec3 right = facing.cross(new Vec3(0, 1, 0)).normalize();
        if (right.lengthSqr() < .01) right = new Vec3(1, 0, 0);
        Vec3 up = right.cross(facing).normalize();
        boolean close = mcDistance(contact) < 1.25;
        if (result == 2) {
            // A hot core opens into two twisting streams along the actual return vector.
            Color edge = new Color(SaberStyle.decode(style).edge(Design.values()[index]));
            glow(level, contact, Vec3.ZERO, Color.WHITE, color, close ? .18f : .76f, 4, .92f);
            for (int i = 0; i < 26; i++) {
                float t = (i / 2) / 12f;
                float angle = t * Mth.TWO_PI + (i % 2) * Mth.PI;
                Vec3 radial = right.scale(Mth.cos(angle)).add(up.scale(Mth.sin(angle)));
                Vec3 origin = contact.add(radial.scale(.06 + .17 * (1 - t))).add(facing.scale(.42 * t));
                Vec3 velocity = facing.scale(.24 + t * .89).add(radial.scale(.064 * (1 - t)));
                spark(level, origin, velocity, Color.WHITE, i % 2 == 0 ? color : edge,
                        .68f, close ? .021f : .043f, 5 + i % 3, 0);
            }
        }
        int count = parried ? 24 : 11;
        for (int i = 0; i < count; i++) {
            float angle = Mth.TWO_PI * i / count;
            Vec3 direction = right.scale(Mth.cos(angle)).add(up.scale(Mth.sin(angle)));
            Vec3 velocity = direction.scale(range(.15f, parried ? .55f : .32f)).add(facing.scale(range(.02f, .18f)));
            spark(level, contact.add(direction.scale(.15)), velocity, color, Color.WHITE,
                    parried ? .47f : .26f, close ? .017f : .035f, 7, .4f);
            if (parried) glow(level, contact.add(direction.scale(.38)), direction.scale(.12),
                    color, Color.WHITE, close ? .055f : .11f, 6, .72f);
        }
        if (parried) PowerFx.shake(contact, .17f, 6, .025f);
    }

    static void impact(ClientLevel level, int index, Vec3 at, Vec3 direction, boolean finisher, int packed, int owner) {
        var style = SaberStyle.decode(packed);
        Design design = Design.values()[index];
        Color hot = new Color(style.color(design)), edge = new Color(style.edge(design));
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 across = up.cross(direction).normalize();
        if (across.lengthSqr() < .01) across = new Vec3(1, 0, 0);
        Vec3 axis = across.add(0, design == Design.CINDERWAKE ? 1.8 : .45, 0).normalize();
        if (mcDistance(at) > 1.1) {
            glow(level, at, Vec3.ZERO, Color.WHITE, hot, finisher ? .92f : .54f, 5, .88f);
            glow(level, at, Vec3.ZERO, hot, edge, finisher ? 1.35f : .87f, 9, .31f);
        }
        for (int i = 0; i < (finisher ? 30 : 12); i++) {
            Vec3 fan = axis.scale(i % 2 == 0 ? 1 : -1).add(randomUnit().scale(.72));
            if (design == Design.VESPER && i % 4 < 2) fan = fan.yRot(Mth.PI).add(0, .27, 0);
            spark(level, at, fan.scale(range(.12f, finisher ? .66f : .39f)), Color.WHITE,
                    i % 3 == 0 ? edge : hot, finisher ? .68f : .39f, range(.027f, .067f),
                    6 + R.nextInt(6), design == Design.CINDERWAKE ? 1.2f : .3f);
        }
        if (!finisher) return;
        PowerFx.shake(at, design == Design.CINDERWAKE ? .43f : .24f, 9, .045f);
        var floor = Debris.surface(level, at.x, at.y, at.z);
        if (floor == null) return;
        Vec3 foot = new Vec3(at.x, floor.getY() + 1, at.z);
        if (design == Design.CINDERWAKE) Debris.ripple(level, foot, 3.2, .27f);
        for (int i = 0; i < 2; i++) {
            Color tint = i == 0 ? hot : edge;
            Decals.add(Decals.RING, foot, 11, i * 2, (d, t, age) -> {
                d.radius = .14f + 3.15f * (1 - (1 - t) * (1 - t));
                d.alpha = .94f * (1 - t);
                d.color(tint.getRed()/255f, tint.getGreen()/255f, tint.getBlue()/255f);
            });
        }
    }

    private static double mcDistance(Vec3 point) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(point);
    }

    private SaberFx() {}
}
