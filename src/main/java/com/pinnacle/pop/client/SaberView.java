package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;

/** First-person choreography lives in camera space. Never moves the player or changes the hit window. */
public final class SaberView {
    private static int spin, flash, block, rebound;
    private static float strength, guard, oldGuard, run, oldRun;

    private enum Stroke { CUT, BACKHAND, RISE, THRUST, CLEAVE, WHEEL, BREAKER, RIPOSTE, HOOK, COVER, CROSS }
    private record Cut(float progress, Stroke stroke) {}

    public static void clear() {
        spin = flash = block = rebound = 0;
        strength = guard = oldGuard = run = oldRun = 0;
    }

    public static void flourish(LocalPlayer player) {
        if (spin > 0 || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        var stack = player.getMainHandItem().getItem() instanceof SaberItem ? player.getMainHandItem() : player.getOffhandItem();
        if (!(stack.getItem() instanceof SaberItem saber)) return;
        spin = 18;
        player.playSound(saber.design.swing.get(), .72f, .84f);
    }

    public static void clash(int id, int intensity) {
        feedback(id, true, intensity > 0);
        var p = Minecraft.getInstance().player;
        if (p != null && p.getId() == id && intensity == 2) rebound = 10;
    }

    public static void feedback(int id, boolean guarding, boolean powerful) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getId() != id || !mc.options.getCameraType().isFirstPerson()) return;
        flash = 10;
        strength = powerful ? 1 : .5f;
        if (guarding) block = 6;
    }

    public static void tick(LocalPlayer player) {
        if (!(player.getMainHandItem().getItem() instanceof SaberItem)
                && !(player.getOffhandItem().getItem() instanceof SaberItem)) {
            clear();
            return;
        }
        oldGuard = guard;
        oldRun = run;
        boolean braced = block > 0 || (Compat.epicFight() && Epic.guarding(player));
        guard += ((braced ? 1 : 0) - guard) * (braced ? .72f : .32f);
        run += ((player.isSprinting() ? 1 : 0) - run) * .32f;
        if (flash > 0) flash--;
        if (block > 0) block--;
        if (rebound > 0) rebound--;
        if (spin > 0) {
            if (--spin == 10 && player.getMainHandItem().getItem() instanceof SaberItem saber)
                player.playSound(saber.design.swing.get(), .62f, 1.32f);
            if (spin == 1) {
                flash = 10;
                strength = .65f;
            }
        }
    }

    public static float charge(float partial) {
        return strength * Math.max(0, (flash - partial) / 10f);
    }

    public static boolean isFlourishing() { return spin > 0; }

    // Keep all Epic Fight symbols in a separate class so vanilla-only installations can load this renderer.
    private static final class Epic {
        static boolean guarding(LocalPlayer player) {
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getPlayerPatch(player);
            return patch != null && patch.isEpicFightMode()
                    && patch.currentCompositeMotion == yesman.epicfight.api.animation.LivingMotions.BLOCK;
        }

        static Cut attack(LocalPlayer player, InteractionHand hand, float partial) {
            var patch = yesman.epicfight.world.capabilities.EpicFightCapabilities.getPlayerPatch(player);
            if (patch == null || !patch.isEpicFightMode()) return null;
            var playback = patch.getClientAnimator().getPlayerFor(null);
            if (!(playback.getAnimation().get() instanceof yesman.epicfight.api.animation.types.AttackAnimation clip)) return new Cut(0, Stroke.CUT);
            float time = Mth.lerp(partial, playback.getPrevElapsedTime(), playback.getElapsedTime());
            var phase = clip.getPhaseByTime(time);
            if (phase == null) return new Cut(0, Stroke.CUT);
            String path = clip.getRegistryName().getPath();
            Stroke stroke = switch (path.substring(path.lastIndexOf('/') + 1)) {
                case "hammer", "cleave" -> Stroke.CLEAVE;
                case "scythe", "rake" -> Stroke.BACKHAND;
                case "rupture", "crush" -> Stroke.BREAKER;
                case "draw", "flick" -> Stroke.RISE;
                case "spiral", "wheel" -> Stroke.HOOK;
                case "point", "needle" -> Stroke.RIPOSTE;
                case "spear_twohand_auto1", "spear_dash", "sword_dash", "dagger_dual_auto3" -> Stroke.THRUST;
                case "uchigatana_auto1", "tachi_auto1", "dagger_dual_auto4",
                        "longsword_liechtenauer_auto1" -> Stroke.RISE;
                case "longsword_auto3", "tachi_auto3", "greatsword_dash" -> Stroke.CLEAVE;
                case "longsword_liechtenauer_auto3", "sword_dual_auto3" -> Stroke.WHEEL;
                default -> path.endsWith("auto2") || clip.getPhaseOrderByTime(time) % 2 == 1
                        ? Stroke.BACKHAND : Stroke.CUT;
            };
            if (phase.hand != hand) {
                if (!(player.getMainHandItem().getItem() instanceof SaberItem lead)
                        || !(player.getOffhandItem().getItem() instanceof SaberItem)
                        || lead.form == SaberForm.NATIVE || lead.design != Design.SOLSTICE)
                    return new Cut(0, Stroke.CUT);
                stroke = lead.form == SaberForm.DOMINION ? Stroke.CROSS : Stroke.COVER;
            }
            // Align windup, cut and recovery to the actual phase, including accelerated and multi-hit skills.
            if (time < phase.preDelay) return new Cut(.25f * fraction(time, phase.start, phase.preDelay), stroke);
            if (time < phase.contact) return new Cut(.25f + .36f * fraction(time, phase.preDelay, phase.contact), stroke);
            float end = Math.min(clip.getTotalTime(), phase.end);
            return new Cut(.61f + .39f * fraction(time, phase.contact, end), stroke);
        }
    }

    private static float fraction(float t, float a, float b) {
        return Mth.clamp((t - a) / Math.max(.001f, b - a), 0, 1);
    }

    private static float ease(float t) { return t * t * (3 - 2 * t); }

    static Matrix4f pose(PoseStack ps, VertexConsumer out, Design design, SaberStyle style,
                            ItemDisplayContext view, float partial, float extension) {
        var player = Minecraft.getInstance().player;
        if (player == null) return ps.last().pose();
        boolean right = view == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        boolean main = right == (player.getMainArm() == HumanoidArm.RIGHT);
        InteractionHand hand = main ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        Cut cut = Compat.epicFight() ? Epic.attack(player, hand, partial) : null;
        float attack = cut != null ? cut.progress : player.swingingArm == hand ? player.getAttackAnim(partial) : 0;
        Stroke stroke = cut == null ? Stroke.CUT : cut.stroke;
        if ((attack > 0 && attack < 1) || guard > .4f) spin = 0;
        boolean spinning = spin > 0;
        float progress = spinning ? fraction(18 - spin + partial, 0, 18) : attack;
        boolean staff = design == Design.VESPER;
        float side = right ? 1 : -1;
        float time = player.tickCount + partial;
        float brace = Mth.lerp(partial, oldGuard, guard);
        float sprint = Mth.lerp(partial, oldRun, run) * (1 - brace);
        float breath = Mth.sin(time * .106f + (main ? 0 : 1.1f));
        float scale = staff ? .69f : design == Design.CINDERWAKE ? .72f : .78f;
        float grip = style.grip() == 1 ? 18 : style.grip() == 2 ? -14 : 0;
        float tilt = staff ? 84 - grip * .58f : (design == Design.CINDERWAKE ? 17 : main ? 12 : 19) + grip;
        tilt += breath * 1.8f - sprint * 23 - (1 - extension) * 55;
        tilt = Mth.lerp(brace, tilt, main ? 61 : 48);
        float x = (staff ? .33f : design == Design.CINDERWAKE ? .67f : .61f) - brace * .12f;
        float y = (staff ? -.31f : design == Design.CINDERWAKE ? -.39f : -.48f) + .016f * breath + .17f * brace - .11f * sprint;
        float pitch = staff ? -9 : -28 - 12 * sprint;
        if (player.getMainHandItem().getItem() instanceof SaberItem lead) {
            float ready = (1 - brace) * extension;
            if (lead.form == SaberForm.DOMINION) {
                tilt += ready * (main ? -21 : 35);
                y += ready * (main ? .15f : -.06f);
                pitch += ready * 11;
            } else if (lead.form == SaberForm.STILLWATER) {
                tilt += ready * (main ? 28 : -24);
                x -= .075f * ready;
                y += ready * (main ? .03f : .21f);
                pitch -= 13 * ready;
            }
        }
        float depth = staff ? -1.32f : -1.02f;
        depth += charge(partial) * .075f;
        if (rebound > 0) {
            float t = (10 - rebound + partial) / 10;
            float press = (1 - t) * (1 - t);
            float recoil = Mth.sin(t * Mth.PI * 1.72f) * (1 - t);
            depth += .23f * recoil;
            x -= .18f * press;
            y += .14f * recoil;
            pitch += 23 * recoil;
            tilt += (main ? 17 : -12) * press + 4 * Mth.sin(43*t) * press;
        }
        Matrix4f base = new Matrix4f(ps.last().pose());
        // Build the ribbon from earlier points on this exact swing. No frame-rate dependent history.
        if (progress > 0 && extension > .8f) {
            float window = spinning ? .105f : .18f;
            float fade = 1 - ease(fraction(progress, .64f, 1));
            if (spinning) fade = 1 - ease(fraction(progress, .8f, 1));
            float length = staff ? 1.575f : design == Design.CINDERWAKE ? 1.845f : 1.545f;
            Matrix4f prev = null;
            for (int i = 0; i <= 18; i++) {
                float t = i / 18f;
                float at = Math.max(0, progress - window * (1 - t));
                Matrix4f m = transform(new Matrix4f(base), design, side, x, y, depth, pitch, tilt, scale, at, spinning, stroke);
                if (prev != null && at > 0) {
                    ribbon(out, prev, m, length, style.color(design), t * fade);
                    if (staff) ribbon(out, prev, m, -length, style.edge(design), t * fade);
                }
                prev = m;
            }
        }
        var gripMatrix = transform(ps.last().pose(), design, side, x, y, depth, pitch, tilt, scale, progress, spinning, stroke);
        float lift = spinning ? Mth.sin(Mth.PI * progress) : 0;
        float power = Math.max(lift, charge(partial));
        if (power > .02f) orbit(out, gripMatrix, time, power, style.color(design));
        if (!spinning) return gripMatrix;
        // The saber leaves the palm during a flourish. Lower the wrist and catch it on return.
        return transform(base, design, side, x + .12f * lift, y - .52f * lift, depth,
                pitch, tilt - 22 * lift, scale, 0, false, Stroke.CUT);
    }

    private static void orbit(VertexConsumer out, Matrix4f grip, float time, float power, int color) {
        var center = new Matrix4f().translation(grip.getTranslation(new org.joml.Vector3f()));
        for (int ring = 0; ring < 2; ring++) {
            float r = .14f + power * (.21f + ring * .085f);
            float start = time * (ring == 0 ? .27f : -.19f);
            var prev = new Matrix4f(center).rotateZ(start);
            for (int i = 1; i <= 72; i++) {
                var next = new Matrix4f(center).rotateZ(start + Mth.TWO_PI * i / 72);
                int alpha = (int) (power * 215 * (i % 24) / 24);
                strip(out, prev, next, r, r + .008f, color, alpha, alpha);
                strip(out, prev, next, r + .008f, r + .048f, color, alpha / 2, 0);
                if (i % 12 == 0) strip(out, prev, next, r - .012f, r + .032f, 0xFFFFFF, (int) (power * 228), 0);
                prev = next;
            }
        }
    }

    private static Matrix4f transform(Matrix4f m, Design design, float side, float x, float y, float z,
                                      float pitch, float angle, float scale, float p, boolean spin, Stroke stroke) {
        float lift = Mth.sin(Mth.PI * p);
        if (spin) {
            angle += 360 * ease(p);
            x -= .19f * lift;
            y += .59f * lift;
            z -= .77f * lift;
            pitch *= 1 - lift;
        } else {
            float wind = ease(fraction(p, 0, .25f));
            float cut = ease(fraction(p, .22f, .66f));
            float release = ease(fraction(p, .66f, 1));
            boolean staff = design == Design.VESPER;
            boolean heavy = design == Design.CINDERWAKE;
            float load = wind - cut;
            float strike = cut - release;
            switch (stroke) {
                case COVER -> {
                    // Carry the second blade across the wrist, then open the center for the point.
                    x += .14f * strike - .18f * load;
                    y += .18f * load + .08f * lift;
                    angle += 48 * load - 31 * strike;
                    pitch -= 17 * lift;
                    z -= .19f * lift;
                }
                case CROSS -> {
                    x -= .26f * strike;
                    y += .26f * strike - .08f * load;
                    angle += 47 * strike - 55 * load;
                    pitch += 14 * lift;
                    z -= .44f * lift;
                }
                case BREAKER -> {
                    float recoil = Mth.sin(Mth.PI * fraction(p, .62f, 1));
                    x -= .46f * lift;
                    y += .71f * load - .13f * strike + .13f * recoil;
                    pitch += 43 * load - 67 * strike;
                    angle += 54 * load + (staff ? 119 : 148) * strike;
                    z -= .76f * strike + .19f * lift;
                }
                case RIPOSTE -> {
                    x -= .42f * lift;
                    y += .31f * lift;
                    angle += (staff ? -85 : 76) * load - 32 * strike;
                    pitch += 21 * load - (pitch + 88) * strike;
                    z += .09f * load - .93f * strike;
                }
                case HOOK -> {
                    float arc = Mth.TWO_PI * ease(fraction(p, .08f, .85f));
                    angle -= arc * Mth.RAD_TO_DEG;
                    x -= .23f * lift + .15f * Mth.sin(arc);
                    y += .32f * lift + .13f * (1 - Mth.cos(arc));
                    pitch += 12 * lift;
                    z -= .57f * lift;
                }
                case THRUST -> {
                    x -= .39f * strike;
                    y += .26f * strike - .09f * load;
                    angle += (staff ? -63 : 21) * lift;
                    pitch += 19 * load - (88 + pitch) * strike;
                    z += .13f * load - .76f * strike;
                }
                case RISE -> {
                    x -= .46f * cut * (1 - release);
                    y += .52f * strike - .12f * load;
                    angle += (staff ? 78 : 128) * load - 48 * strike;
                    pitch -= 24 * lift;
                    z -= .42f * lift;
                }
                case CLEAVE -> {
                    x -= .47f * lift;
                    y += .68f * load + .06f * strike;
                    angle += 29 * load + 63 * strike;
                    pitch += 31 * load - 77 * strike;
                    z -= .65f * strike;
                }
                case WHEEL -> {
                    x -= .32f * lift;
                    y += .37f * lift;
                    angle += 360 * ease(fraction(p, .12f, .83f)) - 34 * load;
                    pitch *= 1 - lift;
                    z -= .56f * lift;
                }
                default -> {
                    float lead = stroke == Stroke.BACKHAND ? strike : load;
                    float follow = stroke == Stroke.BACKHAND ? load : strike;
                    x += .13f * lead - (staff ? .37f : .57f) * follow;
                    y += (heavy ? .34f : .21f) * lead + .22f * lift;
                    angle += (staff ? -48 : -38) * lead + (heavy ? 113 : staff ? 161 : 95) * follow;
                    pitch *= 1 - .65f * lift;
                    z -= (heavy ? .49f : .33f) * lift;
                }
            }
        }
        return m.translate(x * side, y, z).rotateZ(side * angle * Mth.DEG_TO_RAD)
                .rotateX(pitch * Mth.DEG_TO_RAD).scale(scale);
    }

    private static void ribbon(VertexConsumer out, Matrix4f prev, Matrix4f next, float length, int tint, float fade) {
        strip(out, prev, next, length * .26f, length * .96f, tint, 0, (int) (94 * fade));
        strip(out, prev, next, length * .73f, length * .744f, tint, (int) (110 * fade), 0);
        strip(out, prev, next, length * .96f, length, tint, (int) (154 * fade), (int) (224 * fade));
        strip(out, prev, next, length, length * 1.08f, tint, (int) (138 * fade), 0);
        strip(out, prev, next, length * .982f, length, 0xFFFFFF, 0, (int) (245 * fade));
    }

    private static void strip(VertexConsumer out, Matrix4f p, Matrix4f q, float a, float b, int color, int lo, int hi) {
        int r = color >> 16 & 255, g = color >> 8 & 255, blue = color & 255;
        out.vertex(p, 0, a, 0).color(r, g, blue, lo).endVertex();
        out.vertex(p, 0, b, 0).color(r, g, blue, hi).endVertex();
        out.vertex(q, 0, b, 0).color(r, g, blue, hi).endVertex();
        out.vertex(q, 0, a, 0).color(r, g, blue, lo).endVertex();
    }

    private SaberView() {}
}
