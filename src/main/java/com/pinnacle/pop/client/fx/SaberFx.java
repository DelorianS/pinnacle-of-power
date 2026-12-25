package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.client.SaberDraw;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.entity.ReturningSaber;
import com.pinnacle.pop.client.SaberAudio.Cue;
import com.pinnacle.pop.item.SaberTuning.Dial;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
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
import java.util.List;
import java.util.Map;

import static com.pinnacle.pop.client.fx.Lode.*;

@Mod.EventBusSubscriber(modid = "pinnacleofpower", value = Dist.CLIENT)
public final class SaberFx {
    private static final InteractionHand[] HANDS = InteractionHand.values();
    private static final Map<Hand, Draw> active = new HashMap<>();
    private static final Map<ItemStack, Draw> held = new IdentityHashMap<>();
    private static final Map<Hand, Draw> closing = new HashMap<>();
    private static ClientLevel lastLevel;
    private static List<SaberDuelist> nearbyDuelists = List.of();
    private record Hand(LivingEntity player, InteractionHand slot) {}

    static boolean hasHalos() { return Compat.epicFight() && !active.isEmpty(); }

    /** Same filtered blade motion as the hum, interpolated for rendering between ticks. */
    public static float motion(ItemStack stack, float partial) {
        Draw draw = held.get(stack);
        return draw == null ? 0 : Mth.lerp(partial, draw.previousSpeed, draw.hum.speed);
    }

    public static float extension(ItemStack stack, float partial) {
        Draw draw = held.get(stack);
        return draw == null ? (SaberItem.lit(stack) ? 1 : 0) : draw.progress(partial);
    }

    static void tick(ClientLevel level) {
        var mc = Minecraft.getInstance();
        held.clear();
        lastLevel = null;
        nearbyDuelists = List.of();
        if (mc.player == null) return;
        active.entrySet().removeIf(entry -> {
            Hand hand = entry.getKey();
            LivingEntity player = hand.player;
            boolean left = player.isRemoved() || !player.isAlive() || player.level() != level
                    || player.isSpectator() || player.distanceToSqr(mc.player) > 32 * 32;
            Draw draw = entry.getValue();
            if (!left && ReturningSaber.away(player.getItemInHand(hand.slot))) {
                draw.last=null;
                return false;
            }
            if (!left && SaberItem.lit(player.getItemInHand(hand.slot)) && player.getItemInHand(hand.slot).getItem() instanceof SaberItem item && item.design == draw.design) {
                var next = SaberStyle.read(player.getItemInHand(hand.slot));
                if (next.fine().get(Dial.HUM_FILE) == draw.hum.style.fine().get(Dial.HUM_FILE)
                        && next.get(SaberStyle.Setting.HUM) == draw.hum.style.get(SaberStyle.Setting.HUM)
                        && next.get(SaberStyle.Setting.SWITCH) == draw.hum.style.get(SaberStyle.Setting.SWITCH)) return false;
            }
            draw.hum.finish();
            if (!left) {
                sound(level, player, false, draw.design, draw.hum.style);
                ItemStack stack = player.getItemInHand(hand.slot);
                if (stack.getItem() instanceof SaberItem && !SaberItem.lit(stack)) {
                    draw.age = Math.min(draw.age, (int)draw.hum.style.fine().get(Dial.IGNITION));
                    closing.put(hand, draw);
                }
            }
            return true;
        });
        closing.entrySet().removeIf(entry -> {
            Hand h = entry.getKey();
            var stack = h.player.getItemInHand(h.slot);
            Draw draw = entry.getValue();
            if (h.player.isRemoved() || !(stack.getItem() instanceof SaberItem) || SaberItem.lit(stack) || draw.age <= 0) return true;
            draw.closing = true;
            draw.age--;
            held.put(stack, draw);
            return false;
        });
        for (var player : level.players()) tickHolder(level, mc, player);
        if (level != lastLevel || (mc.player.tickCount & 3) == 0) {
            lastLevel = level;
            nearbyDuelists = level.getEntitiesOfClass(SaberDuelist.class, mc.player.getBoundingBox().inflate(32));
        }
        for (var duelist : nearbyDuelists) tickHolder(level, mc, duelist);
    }

    private static void tickHolder(ClientLevel level, Minecraft mc, LivingEntity entity) {
        if (entity.isRemoved() || !entity.isAlive() || entity.level() != level
                || entity.isSpectator() || entity.distanceToSqr(mc.player) > 32 * 32) return;
        for (InteractionHand slot : HANDS) {
            ItemStack stack = entity.getItemInHand(slot);
            if (!SaberItem.lit(stack) || !(stack.getItem() instanceof SaberItem saber)) continue;
            SaberStyle style = SaberStyle.read(stack);
            Hand hand = new Hand(entity, slot);
            Draw draw = active.computeIfAbsent(hand, key -> {
                sound(level, entity, true, saber.design, style);
                return new Draw(entity, saber.design, style);
            });
            held.put(stack, draw);
            draw.tick(level, hand, style);
        }
    }

    static void halos(GlowBatch batch, float partial) {
        if (!Compat.epicFight()) return;
        var mc = Minecraft.getInstance();
        active.forEach((hand, draw) -> {
            var p = hand.player;
            if (hand.slot==InteractionHand.MAIN_HAND && p instanceof Player owner && SaberDraw.replacesHand(owner)) return;
            if (ReturningSaber.away(p.getItemInHand(hand.slot)) || p.isInvisible() || p.isRemoved() || p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return;
            var style = draw.hum.style;
            float extension = draw.progress(partial);
            var tips = draw.shown;
            if (tips == null || extension < .05f) return;
            // Bloom hugs the whole blade.
            float glow = Math.min(1.4f, style.fine().scale(Dial.HALO)) * extension;
            bloom(batch, tips.root(), tips.front(), style.color(draw.design), glow);
            if (tips.rear() != null) bloom(batch, tips.heel(), tips.rear(), style.edge(draw.design), glow);
        });
    }

    private static void bloom(GlowBatch batch, Vec3 root, Vec3 tip, int tint, float glow) {
        Vec3 mid = root.lerp(tip, .52), half = tip.subtract(root).scale(.68);
        batch.streak(mid.x, mid.y, mid.z, half.x, half.y, half.z, .62f, tint, .30f * glow);
        batch.streak(mid.x, mid.y, mid.z, half.x, half.y, half.z, .27f, tint, .38f * glow);
    }

    /** One lamp per blade, sampled once a frame. The bloom and the swept light reuse the same pose. */
    static void lamps(List<BladeLight.Lamp> out, float partial) {
        active.forEach((hand, draw) -> {
            draw.shown = null;
            var p = hand.player;
            if (p.isRemoved() || p.isInvisible() || VoxelSwarms.isPlayerHidden(p.getId()) || ReturningSaber.away(p.getItemInHand(hand.slot))) return;
            var style = draw.hum.style;
            float extension = draw.progress(partial);
            if (extension < .05f) return;
            var tips = Compat.epicFight() ? SaberSockets.sampleScaled(p, hand.slot, draw.design, style.fine().scale(Dial.LENGTH) * extension, partial) : null;
            draw.shown = tips;
            if (tips == null) tips = carried(p, hand.slot, partial);
            float time = p.tickCount + partial, power = extension * (1.18f + .05f * Mth.sin(time * 2.3f + p.getId()) + .03f * Mth.sin(time * 5.1f));
            power *= Mth.clamp(style.fine().scale(Dial.HALO), .35f, 1.5f);
            draw.lamp.set(tips.root(), tips.front(), style.color(draw.design), power, 5.6f);
            out.add(draw.lamp);
            if (tips.rear() == null) return;
            draw.second.set(tips.heel(), tips.rear(), style.edge(draw.design), power, 5.6f);
            out.add(draw.second);
        });
    }

    // Without a rig to read, hold the light where a raised blade would be.
    private static SaberTrails.Tips carried(LivingEntity p, InteractionHand slot, float partial) {
        float yaw = Mth.lerp(partial, p.yRotO, p.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 ahead = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), side = new Vec3(-ahead.z, 0, ahead.x);
        Vec3 root = p.getPosition(partial).add(0, p.getEyeHeight() * .68, 0).add(ahead.scale(.45))
                .add(side.scale(slot == InteractionHand.MAIN_HAND ? .36 : -.36));
        return new SaberTrails.Tips(root.add(ahead.scale(.62)).add(0, 1.05, 0), null, root, null);
    }

    static void fans(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.MultiBufferSource.BufferSource buffers, float partial) {
        if (!Compat.epicFight() || active.isEmpty()) return;
        var out = SaberTrails.open(buffers);
        for (var draw : active.values())
            if (draw.shown != null && draw.last != null) draw.fan.draw(out, ps.last().pose(), draw.design, draw.hum.style, draw.shown, partial);
        SaberTrails.close(buffers);
    }

    static void clear() {
        active.values().forEach(draw -> draw.hum.finish());
        active.clear();
        closing.clear();
        held.clear();
        lastLevel = null;
        nearbyDuelists = List.of();
    }

    private static void sound(ClientLevel level, LivingEntity player, boolean on, Design design, SaberStyle style) {
        Cue cue = on ? Cue.IGNITE : Cue.RETRACT;
        level.playLocalSound(player.getX(), player.getY(0.6), player.getZ(),
                cue.sample(style, design), SoundSource.PLAYERS,
                cue.level * cue.volume(style), cue.tune(style, style.pitch(design)), false);
    }

    // Epic Fight and vanilla send positional sound events without an item or hand.
    // Restrict replacements to our own cues near a matching drawn saber.
    @SubscribeEvent
    public static void mixCombat(PlaySoundEvent event) {
        var sound = event.getSound();
        if (sound == null || sound.isRelative() || !sound.getLocation().getNamespace().equals("pinnacleofpower")) return;
        String path = sound.getLocation().getPath();
        Cue cue = switch (path) {
            case "solstice_swing", "darksaber_swing", "vesper_swing", "cinderwake_swing" -> Cue.SWING;
            case "saber_clash", "saber_contact", "saber_bind", "saber_repel" -> Cue.CLASH;
            case "saber_lock" -> Cue.LOCK;
            case "saber_ricochet" -> Cue.RICOCHET;
            default -> null;
        };
        if (cue == null) return;
        var mc = Minecraft.getInstance();
        if (!mc.isSameThread()) return;
        double closest = 25;
        Draw selected = null;
        for (var entry : active.entrySet()) {
            var hand = entry.getKey();
            var draw = entry.getValue();
            if (cue == Cue.SWING && !path.equals(draw.design.id + "_swing")) continue;
            double distance = hand.player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ());
            var preferred = hand.player.swinging && hand.player.swingingArm != null
                    ? hand.player.swingingArm : InteractionHand.MAIN_HAND;
            if (hand.slot != preferred) distance += .01;
            if (distance < closest) {
                closest = distance;
                selected = draw;
            }
        }
        if (selected == null) return;
        var style = selected.hum.style;
        float volume = cue.volume(style);
        if (volume == 0) {
            event.setSound(null);
            return;
        }
        boolean custom = cue.available(style);
        if (!custom && volume == 1 && style.fine().get(Dial.TONE) == 0 && style.fine().get(cue.pitch) == 0) return;
        // PlaySoundEvent runs before SoundEngine resolves the original instance.
        if (sound.resolve(mc.getSoundManager()) == null) return;
        var sample = custom ? cue.sample(style, selected.design)
                : net.minecraft.sounds.SoundEvent.createVariableRangeEvent(sound.getLocation());
        event.setSound(new SimpleSoundInstance(sample, sound.getSource(), volume * sound.getVolume(),
                cue.tune(style, sound.getPitch()), RandomSource.create(), sound.getX(), sound.getY(), sound.getZ()));
    }

    private static final class Draw {
        final Design design;
        Hum hum;
        int age;
        boolean closing;
        float prevYaw, prevPitch, previousSpeed;
        SaberTrails.Tips last, shown;
        final SaberTrails.Fan fan = new SaberTrails.Fan();
        final BladeLight.Lamp lamp = new BladeLight.Lamp(), second = new BladeLight.Lamp();
        int nextScrape;

        Draw(LivingEntity player, Design design, SaberStyle style) {
            this.design = design;
            this.prevYaw = player.getYRot();
            this.prevPitch = player.getXRot();
            this.hum = new Hum(player, design, style);
            Minecraft.getInstance().getSoundManager().play(hum);
        }

        float progress(float partial) {
            float t = Mth.clamp((closing ? age + 1 - partial : age - 1 + partial) / hum.style.fine().get(Dial.IGNITION), 0, 1);
            return t * t * (3 - 2 * t);
        }

        void tick(ClientLevel level, Hand hand, SaberStyle style) {
            age++;
            previousSpeed = hum.speed;
            hum.style = style;
            LivingEntity player = hand.player;
            var mc = Minecraft.getInstance();
            if (age % 30 == 0 && !mc.getSoundManager().isActive(hum)) {
                hum.finish();
                hum = new Hum(player, design, style);
                mc.getSoundManager().play(hum);
            }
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

            if (hand.slot==InteractionHand.MAIN_HAND && player instanceof Player owner && SaberDraw.replacesHand(owner)
                    || !Compat.epicFight() || player.isInvisible() || VoxelSwarms.isPlayerHidden(player.getId())
                    || (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson())) {
                last = null;
                fan.clear();
                float rate = targetSpeed > hum.speed ? 0.45f : 0.18f;
                hum.speed = Mth.lerp(rate, hum.speed, targetSpeed);
                return;
            }
            float length = style.fine().scale(Dial.LENGTH);
            var tips = SaberSockets.sampleScaled(player, hand.slot, design, length * progress(1), 1);
            if (tips == null) {
                last = null;
                fan.clear();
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
            if (speed > 5.7) fan.clear();
            fan.add(tips, sweep && age > style.fine().get(Dial.IGNITION) ? (float) speed : 0);
            if (age < style.fine().get(Dial.IGNITION) + 2) {
                Color color = new Color(style.color(design));
                glow(level, tips.front(), Vec3.ZERO, color, Color.WHITE, .08f, 4, .62f);
                spark(level, tips.front(), randomUnit().scale(.08), Color.WHITE, color, .22f, .018f, 6, .25f);
            }
            if (age > style.fine().get(Dial.IGNITION) && sweep) {
                // Follow the rig between ticks, spending more samples on nearby, fast swings.
                int steps = speed > 1 && player.distanceToSqr(mc.player) < 16 * 16 ? 10 : 4;
                var prev = last;
                for (int i = 1; i <= steps; i++) {
                    float part = (float) i / steps;
                    var next = i == steps ? tips : SaberSockets.sampleScaled(player, hand.slot, design, length, part);
                    if (next == null) break;
                    if (age >= nextScrape && player.distanceToSqr(mc.player) < 16 * 16
                            && (BladeSparks.scrape(level,player,prev.front(),next.front(),style.color(design))
                            || prev.rear()!=null && next.rear()!=null
                            && BladeSparks.scrape(level,player,prev.rear(),next.rear(),style.edge(design))))
                        nextScrape = age + 6;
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
            super(Cue.HUM.sample(style, design), SoundSource.PLAYERS, RandomSource.create());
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
            pitch = Cue.HUM.tune(style, style.pitch(design) * (1 + speed * .28f * style.fine().scale(Dial.MOTION)
                    + .016f * Mth.sin(player.tickCount * .23f)));
            volume = Minecraft.getInstance().screen instanceof com.pinnacle.pop.client.SaberWorkshop shop && shop.auditioning()
                    ? 0 : (.21f + speed * .19f) * Cue.HUM.volume(style);
            if (player.isRemoved() || !player.isAlive()) stop();
        }

        @Override public boolean canStartSilent() { return true; }

        void finish() { stop(); }
    }

    private static SaberStyle effectStyle(ClientLevel level, int owner, int index, int packed) {
        if (level.getEntity(owner) instanceof LivingEntity player) {
            for (var held : player.getHandSlots()) {
                if (held.getItem() instanceof SaberItem item && item.design.ordinal() == index) {
                    var current = SaberStyle.read(held);
                    if (current.packed() == packed) return current;
                }
            }
        }
        return SaberStyle.decode(packed);
    }

    static void guard(ClientLevel level, int index, Vec3 contact, Vec3 facing, int result, int style, int owner) {
        boolean parried = result > 0;
        Color color = new Color(effectStyle(level, owner, index, style).color(Design.values()[index]));
        Vec3 right = facing.cross(new Vec3(0, 1, 0)).normalize();
        if (right.lengthSqr() < .01) right = new Vec3(1, 0, 0);
        Vec3 up = right.cross(facing).normalize();
        boolean close = mcDistance(contact) < 1.25;
        if (result == 2) {
            // A hot core opens into two twisting streams along the actual return vector.
            Color edge = new Color(effectStyle(level, owner, index, style).edge(Design.values()[index]));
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
        BladeLight.flash(contact, 0xFFF3DD, parried ? 1.1f : .6f);
        if (parried) PowerFx.shake(contact, .17f, 6, .025f);
    }

    static void impact(ClientLevel level, int index, Vec3 at, Vec3 direction, int strength, int packed, int owner) {
        boolean finisher = strength > 0;
        if (strength == 2 && level.getEntity(owner) instanceof LivingEntity wielder)
            com.pinnacle.pop.combat.BladeLock.impact(wielder,com.pinnacle.pop.combat.BladeLock.REBOUND);
        var style = effectStyle(level, owner, index, packed);
        Design design = Design.values()[index];
        Color hot = new Color(style.color(design)), edge = new Color(style.edge(design));
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 across = up.cross(direction).normalize();
        if (across.lengthSqr() < .01) across = new Vec3(1, 0, 0);
        Vec3 axis = across.add(0, design == Design.CINDERWAKE ? 1.8 : .45, 0).normalize();
        BladeLight.flash(at, finisher ? 0xFFF1DC : style.color(design), finisher ? 1.5f : .7f);
        for (int i = 0; i < (finisher ? 30 : 12); i++) {
            Vec3 fan = axis.scale(i % 2 == 0 ? 1 : -1).add(randomUnit().scale(.72));
            if (design == Design.VESPER && i % 4 < 2) fan = fan.yRot(Mth.PI).add(0, .27, 0);
            spark(level, at, fan.scale(range(.12f, finisher ? .66f : .39f)), Color.WHITE,
                    i % 3 == 0 ? edge : hot, finisher ? .68f : .39f, range(.027f, .067f),
                    6 + R.nextInt(6), design == Design.CINDERWAKE ? 1.2f : .3f);
        }
        if (!finisher) return;
        com.pinnacle.pop.client.DuelCamera.finisher(owner,strength == 2);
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
