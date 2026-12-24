package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.client.CombatHud;
import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.client.DuelCamera;
import com.pinnacle.pop.compat.ChannelPose;
import com.pinnacle.pop.power.impl.ForceChoke;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.power.impl.ForceArt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import team.lodestar.lodestone.registry.client.LodestoneRenderTypeRegistry;
import team.lodestar.lodestone.systems.rendering.VFXBuilders;
import team.lodestar.lodestone.systems.rendering.rendeertype.RenderTypeToken;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import static com.pinnacle.pop.client.fx.Lode.*;

public final class ForceVisuals {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final int CLASH = 6, STRAIN = 9, SUNDER = 10, BACKSPIN = 11, KICK = 12;
    private static final int SLIP = 13, WAKE = 14, RIPOSTE = 15;
    private static final int RESTRAIN = 16, MEND = 17, DRAIN = 18, CEASE = 19;
    private static final List<Arc> arcs = new ArrayList<>();
    private static final int[] LIFE = {14, 16, 33, 120, 12, 9, 8, 13, 11, BladeLock.DURATION, 12, 10, 6, 4, 7, 6, 0, 16, 12, 0};
    private static final int[] TINT = {0x41D6FF, 0x38FFD1, 0xFF376B, 0xFFBE4C, 0xFF4774, 0xFFF2AF, 0, 0xDC307E, 0x8AF6FF};

    private static final class Arc {
        final int type, owner, target, color;
        final Vec3 origin, axis;
        Vec3 contact;
        int age, facets;

        int lifetime() { return type == RESTRAIN || type == CEASE ? facets : LIFE[type]; }

        Arc(int type, int owner, int target, Vec3 origin, Vec3 axis, int color, int facets) {
            this.type = type;
            this.owner = owner;
            this.target = target;
            this.origin = this.contact = origin;
            this.axis = axis;
            this.color = color;
            this.facets = facets;
        }
    }

    private static final Matrix4f view = new Matrix4f();

    static void captureView(Matrix4f worldView) { view.set(worldView); }

    /** Aim the rendered weapon after Epic Fight, the item transform and camera mods have posed the hand. */
    public static float alignBlade(PoseStack pose, net.minecraft.world.item.ItemStack stack, float partial) {
        if (arcs.isEmpty() && !BladeSparks.active()) return 0;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        for (var arc : arcs) {
            if (arc.type != STRAIN || arc.facets != 0) continue;
            for (int id : new int[]{arc.owner, arc.target}) {
                if (!(mc.level.getEntity(id) instanceof LivingEntity fighter)) continue;
                boolean offhand = fighter.getOffhandItem() == stack;
                if (!offhand && fighter.getMainHandItem() != stack) continue;
                var contact = lockContact(fighter, partial);
                if (contact == null) return 0;
                // The paired blade sweeps up from below to catch the rival at the timing beat.
                float age = arc.age + partial;
                float enter = offhand ? (age - 4) / 10 : age / 3;
                float exit = (BladeLock.DURATION - age) / (offhand ? 6 : 3);
                float weight = (float)Mth.smoothstep(Mth.clamp(Math.min(enter, exit), 0, 1));
                return aimBlade(pose, contact, weight);
            }
        }
        var brief = BladeSparks.catchFor(mc.level, stack);
        return brief == null ? 0 : aimBlade(pose, brief.point(mc.level,partial), brief.weight(partial));
    }

    private static float aimBlade(PoseStack pose, Vec3 contact, float weight) {
        var mc = Minecraft.getInstance();
        var local = contact.subtract(mc.gameRenderer.getMainCamera().getPosition());
        var dir = new Matrix4f(pose.last().pose()).invert().mul(view)
                .transformPosition((float)local.x, (float)local.y, (float)local.z, new org.joml.Vector3f());
        if (dir.lengthSquared() < .0025f || dir.lengthSquared() > 9) return 0;
        float reach = dir.length() + .31f;
        dir.normalize();
        var aim = new org.joml.Quaternionf().rotationTo(0, 1, 0, dir.x, dir.y, dir.z);
        pose.mulPose(new org.joml.Quaternionf().slerp(aim, weight));
        return reach * weight;
    }

    /** The same moving point drives both blades and the contact flare. */
    static Vec3 lockContact(LivingEntity fighter, float partial) {
        for (var arc : arcs) {
            if (arc.type != STRAIN || arc.facets != 0) continue;
            int id = fighter.getId();
            if (arc.owner != id && arc.target != id) continue;
            var other = fighter.level().getEntity(id == arc.owner ? arc.target : arc.owner);
            if (other == null) continue;
            float age = arc.age + partial;
            double pressure = Math.sin(Math.PI * age / BladeLock.DURATION);
            double beat = Math.max(0, 1 - Math.abs(age - BladeLock.BEAT) / 5);
            double heave = .052 * Math.sin(age * .59) + .15 * pressure - .18 * beat;
            // Both weapons use the same world-space axis, independent of render order.
            Vec3 slide = arc.axis.cross(UP).scale(.19 * Math.sin(age * .29) * pressure);
            return fighter.getPosition(partial).lerp(other.getPosition(partial), .5).add(slide)
                    .add(0, (fighter.getEyeHeight() + other.getEyeHeight()) * .5 + heave - .16, 0);
        }
        return null;
    }

    static void tick() {
        if (Compat.epicFight()) {
            for (var a : arcs) if (a.type == ForceChoke.EFFECT)
                ChannelPose.update(Minecraft.getInstance().level.getEntity(a.owner), true, a.age + 1 < LIFE[a.type]);
        }
        var level = Minecraft.getInstance().level;
        if (level != null) {
            BladeSparks.tick(level);
            for (var a : arcs) {
                if (a.type == ForceChoke.EFFECT && level.getEntity(a.target) instanceof LivingEntity victim && victim.isAlive()) {
                    // Dark-crimson levitation Force aura beneath the suspended victim's feet
                    Vec3 feet = victim.position().add(0, 0.12, 0);
                    Vec3 swirl = randomHorizontal().scale(range(0.18f, 0.52f));
                    glow(level, feet.add(swirl), new Vec3(-swirl.z * 0.08, 0.055, swirl.x * 0.08),
                            new Color(0xFF4568), new Color(0x8A0E2E), range(0.32f, 0.56f), 8, 0.44f);
                    if ((a.age & 1) == 0) {
                        smoke(level, feet.add(swirl.scale(0.8)), new Vec3(0, 0.03, 0),
                                new Color(0x521024), range(0.28f, 0.46f), 11, 0.28f);
                    }
                }
            }
        }
        for (var a : arcs) if (a.type == STRAIN && level != null) {
            Vec3 core = level.getEntity(a.owner) instanceof LivingEntity fighter ? lockContact(fighter, 1) : null;
            Vec3 at = a.contact = core != null ? core : a.origin;
            Color tint = new Color(a.color);
            boolean crest = Math.abs(a.age - BladeLock.BEAT) <= BladeLock.WINDOW;
            Vec3 fan = a.axis.cross(UP).scale(a.facets == 0 ? .16 : -.16);
            glow(level, at, Vec3.ZERO, Color.WHITE, tint, crest ? .215f : .12f, 3, .68f);
            for (int j = 0; j < (crest ? 5 : 2); j++)
                spark(level, at, fan.add(randomUnit().scale(.19)), Color.WHITE, tint, .29f, .022f, 8, 1.48f);
        }
        arcs.removeIf(a -> ++a.age >= a.lifetime() || a.type == 3 && a.facets == 0);
    }

    public static int gripTicks(int owner) {
        for(var a:arcs) if(a.type==ForceChoke.EFFECT && a.owner==owner)
            return Math.max(0,80-(a.facets-1)*10-a.age);
        return 0;
    }

    public static boolean isChoked(int entityId) {
        for (var a : arcs) if (a.type == ForceChoke.EFFECT && a.target == entityId) return true;
        return false;
    }

    public static float chokeAge(int entityId, float partial) {
        for (var a : arcs) if (a.type == ForceChoke.EFFECT && a.target == entityId) {
            return (a.facets - 1) * 10f + a.age + partial;
        }
        return -1f;
    }

    /** The last cut of a duel. Both bodies slow down, and the light goes with the blade. */
    static void finale(ClientLevel level, int winner, int fallen, boolean staged) {
        if (level.getEntity(winner) instanceof LivingEntity one) BladeLock.slow(one, 13, .22f);
        if (!(level.getEntity(fallen) instanceof LivingEntity two)) return;
        BladeLock.slow(two, 13, .30f);
        Vec3 at = two.getBoundingBox().getCenter().add(0, .25, 0);
        glow(level, at, Vec3.ZERO, Color.WHITE, new Color(0xFFE2A6), 1.15f, 5, .8f);
        for (int i = 0; i < 26; i++)
            spark(level, at, randomUnit().scale(range(.08f, .34f)), Color.WHITE, new Color(0xFFB65C), .46f, .026f, 9 + R.nextInt(12), .7f);
        PowerFx.shake(at, .2f, 6, .02f);
        DuelCamera.finale(winner, fallen, staged);
    }

    static void clear() { arcs.clear(); BladeSparks.clear(); DuelCamera.clear(); CombatHud.lock(false, 0); }

    static void restrain(ClientLevel level, int caster, int target, int duration) {
        arcs.removeIf(a -> a.type == RESTRAIN && a.target == target);
        var foe = level.getEntity(target);
        if (foe == null) return;
        Vec3 center = foe.getBoundingBox().getCenter();
        if (duration > 0)
            arcs.add(new Arc(RESTRAIN, caster, target, center, UP, 0xFFD464, duration));
        for (int i=0; i<14; i++) {
            Vec3 out = randomHorizontal();
            Vec3 at = center.add(out.scale(foe.getBbWidth()*.7)).add(0,range(-.4f,.4f),0);
            spark(level, at, out.scale(duration > 0 ? -.065 : .17).add(0,.06,0),
                    Color.WHITE, new Color(0xFFE28E), .39f, .024f, 9, .5f);
        }
    }

    static void siphon(ClientLevel level, int caster, int target, int phase, boolean cease) {
        if (!(level.getEntity(target) instanceof LivingEntity victim)) return;
        Vec3 at = victim.getBoundingBox().getCenter();
        int tint = cease ? 0x55DFFF : 0xFF2752;
        arcs.add(new Arc(cease ? CEASE : DRAIN, caster, target, at, UP, tint, phase));
        glow(level, at, Vec3.ZERO, Color.WHITE, new Color(tint), .65f, 6, .8f);
    }

    static void mend(ClientLevel level, int caster, int radius, int rgb) {
        var healer = level.getEntity(caster);
        if (healer == null) return;
        Vec3 at = healer.position().add(0,.16,0);
        arcs.add(new Arc(MEND, caster, -1, at, UP, rgb, radius));
        for (int i=0; i<24; i++) {
            Vec3 out = randomHorizontal();
            glow(level, at.add(out.scale(.6)), out.scale(.07).add(0,range(.07f,.18f),0),
                    Color.WHITE, new Color(rgb), .23f, 11, .72f);
        }
    }

    static void reversal(ClientLevel level, double[] d) {
        int phase = (int)d[0], owner = (int)d[1], foe = (int)d[2], blade = (int)d[3], rival = (int)d[4];
        Vec3 at = new Vec3(d[5], d[6], d[7]), axis = new Vec3(d[8], d[9], d[10]);
        Vec3 right = axis.cross(UP);
        if (phase == 0) {
            // Leave the missed blade's color hanging at head height as the fighter rolls away.
            arcs.add(new Arc(SLIP, owner, foe, at.add(0, .45, 0), axis, rival, 0));
        } else if (phase == 1) {
            arcs.add(new Arc(WAKE, owner, foe, at, axis, blade, 1));
            arcs.add(new Arc(WAKE, owner, foe, at, axis, rival, -1));
            Color tint = new Color(blade);
            for (int i = 0; i < 6; i++) {
                Vec3 heel = at.add(0, -.82, 0).add(right.scale(range(-.24f, .24f)));
                Vec3 out = axis.scale(range(-.29f, -.08f)).add(0, range(.04f, .15f), 0);
                spark(level, heel, out, Color.WHITE, tint, .32f, .021f, 6, .7f);
            }
        } else if (phase == 2) {
            arcs.add(new Arc(RIPOSTE, owner, foe, at, axis, blade, 0));
            boolean close = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(at) < 1.44;
            Color hot = new Color(blade), cold = new Color(rival);
            if (!close) glow(level, at, Vec3.ZERO, Color.WHITE, hot, .84f, 4, .85f);
            Vec3 rise = right.add(UP).normalize();
            for (int i = 0; i < (close ? 6 : 16); i++) {
                // The off-color sparks peel back along the entry cut.
                boolean back = i % 3 == 0;
                Vec3 scatter = randomUnit().scale(.52).add(rise.scale(back ? -.68 : 1));
                spark(level, at, scatter.scale(range(.16f, .44f)), Color.WHITE, back ? cold : hot,
                        .48f, close ? .016f : .032f, 6 + R.nextInt(5), .95f);
            }
        }
    }

    static void martial(ClientLevel level,int owner,int kind,Vec3 at,Vec3 axis,int rgb,double power) {
        if (level.getEntity(owner)==Minecraft.getInstance().player) CombatHud.link(kind==0);
        if (kind==2) return;
        boolean spin=kind==3;
        Color tint=new Color(rgb);
        arcs.add(new Arc(spin?BACKSPIN:KICK,owner,-1,at,axis,rgb,(int)(power*100)));
        int count=spin?36:kind==0?8:16;
        for(int i=0;i<count;i++) {
            double a=i*2*Math.PI/count;
            Vec3 ray=spin?new Vec3(Math.cos(a),0,Math.sin(a))
                    :axis.cross(UP).scale(Math.cos(a)).add(0,Math.sin(a),0);
            Vec3 point=at.add(ray.scale(spin?1.25:.12));
            Vec3 motion=spin?ray.scale(.34).add(ray.cross(UP).scale(.12))
                    :ray.scale(.18).add(axis.scale(.08+power*.13));
            spark(level,point,motion,tint.brighter(),tint,spin?.49f:.33f,.019f,7,.25f);
            if(i%3==0) glow(level,point,motion.scale(.7),tint,tint,.13f,6,.4f);
        }
    }

    static void art(ClientLevel level, int type, int caster, int target, Vec3 origin, Vec3 axis, int facets) {
        if (type == ForceChoke.EFFECT) {
            arcs.removeIf(a -> a.type == type && a.owner == caster);
            if (facets == 0) {
                if (Compat.epicFight())
                    ChannelPose.update(level.getEntity(caster), true, false);
                return;
            }
        }
        if (type == ForceArt.BREACH) {
            Vec3 dir = facets == 0 ? axis.reverse() : axis;
            for (int i = 0; i < 32; i++) {
                Vec3 vel = dir.scale(range(.15f, .59f)).add(randomUnit().scale(.32));
                spark(level, origin.add(randomUnit().scale(.45)), vel, Color.WHITE, new Color(TINT[type]),
                        .49f, .033f, 8 + R.nextInt(6), 1.25f);
            }
            glow(level, origin, Vec3.ZERO, Color.WHITE, new Color(TINT[type]), .84f, 5, .79f);
        } else if (type == ForceArt.LAND) {
            arcs.removeIf(a -> a.type == 2 && a.owner == caster);
            Debris.ripple(level, origin, 4.6, .36f);
            for (int i = 0; i < 45; i++) {
                Vec3 out = randomHorizontal();
                spark(level, origin.add(out.scale(.36)), out.scale(range(.17f, .74f)).add(0, range(.1f,.42f), 0),
                        Color.WHITE, new Color(TINT[type]), .63f, .034f, 11, 1.45f);
            }
        } else if (type == ForceArt.MIRROR) {
            for (var a : arcs) if (a.type == 3 && a.owner == caster) a.facets = facets;
            for (int i = 0; i < 18; i++) spark(level, origin, randomUnit().scale(.2).add(axis.scale(.26)),
                    Color.WHITE, new Color(TINT[type]), .38f, .021f, 6, 0);
        } else {
            if (type == 3) arcs.removeIf(a -> a.type == 3 && a.owner == caster);
        }
        arcs.add(new Arc(type, caster, target, origin, axis, TINT[type], facets));
    }

    private record Edge(Vec3 base, Vec3 delta) {}

    private static List<Edge> edges(LivingEntity fighter) {
        List<Edge> spans = new ArrayList<>(2);
        for (var hand : InteractionHand.values()) {
            var held = fighter.getItemInHand(hand);
            if (!(held.getItem() instanceof SaberItem saber) || !SaberItem.lit(held)) continue;
            var base = SaberSockets.sample(fighter, hand, saber.design, 0, 1);
            var tip = SaberSockets.sample(fighter, hand, saber.design, 1, 1);
            if (base == null || tip == null) continue;
            spans.add(new Edge(base.front(), tip.front().subtract(base.front())));
            if (tip.rear() != null) spans.add(new Edge(base.rear(), tip.rear().subtract(base.rear())));
        }
        return spans;
    }

    // Closest pair on two finite spans, including the rear emitter of a staff and offhand sabers.
    private static Vec3 blades(ClientLevel level, int a, int b, Vec3 fallback) {
        if (!(level.getEntity(a) instanceof LivingEntity one)
                || !(level.getEntity(b) instanceof LivingEntity two)) return fallback;
        var mc = Minecraft.getInstance();
        if ((mc.player == one || mc.player == two) && mc.options.getCameraType().isFirstPerson()) return fallback;
        var first = edges(one);
        var second = edges(two);
        Vec3 best = fallback;
        double closest = .49;
        for (var u : first) for (var v : second) {
            Vec3 offset = u.base.subtract(v.base);
            double uu = u.delta.lengthSqr(), vv = v.delta.lengthSqr(), uv = u.delta.dot(v.delta);
            if (uu < .0001 || vv < .0001) continue;
            double du = u.delta.dot(offset), dv = v.delta.dot(offset);
            double determinant = uu * vv - uv * uv;
            double x = determinant < 1e-7 ? .5 : Mth.clamp((uv * dv - vv * du) / determinant, 0, 1);
            double y = Mth.clamp((uv * x + dv) / vv, 0, 1);
            x = Mth.clamp((uv * y - du) / uu, 0, 1);
            Vec3 p = u.base.add(u.delta.scale(x)), q = v.base.add(v.delta.scale(y));
            if (p.distanceToSqr(q) < closest) {
                closest = p.distanceToSqr(q);
                best = p.lerp(q, .5);
            }
        }
        return best;
    }

    static void clash(ClientLevel level, double[] d, Vec3 pos, Vec3 axis) {
        int a = (int)d[0], b = (int)d[1], kind = (int)d[4];
        if (level.getEntity(a) instanceof net.minecraft.world.entity.LivingEntity first) BladeLock.impact(first,kind);
        if (level.getEntity(b) instanceof net.minecraft.world.entity.LivingEntity second) BladeLock.impact(second,kind);
        if (level.getEntity(a) instanceof net.minecraft.world.entity.LivingEntity one
                && level.getEntity(b) instanceof net.minecraft.world.entity.LivingEntity two)
            com.pinnacle.pop.client.DuelPose.contact(one, two, kind, d.length > 14 ? (int)d[14] : 0, d.length > 12 ? (int)d[12] : -1);
        DuelCamera.contact(a, b, kind, d.length > 11 ? (long)d[11] : level.getGameTime(), d.length > 12 ? (int)d[12] : -1);
        if (kind == BladeLock.LOCK || kind == BladeLock.BREAK || kind == BladeLock.CANCEL) {
            arcs.removeIf(arc -> arc.type == STRAIN && arc.owner == a && arc.target == b);
            var local = Minecraft.getInstance().player;
            if (local != null && (local.getId() == a || local.getId() == b))
                CombatHud.lock(kind == BladeLock.LOCK, kind == BladeLock.LOCK ? (long)d[11] : 0);
        }
        int beat = d.length > 13 ? (int)d[13] : 0;
        boolean caught = kind == BladeLock.GUARD || kind == BladeLock.PARRY;
        int lockAge = kind == BladeLock.LOCK ? (int)Mth.clamp(level.getGameTime() - (long)d[11], 0L, BladeLock.DURATION-1L) : 0;
        Vec3 hit = caught || kind == BladeLock.CANCEL || !com.pinnacle.pop.compat.Compat.epicFight() ? pos : blades(level, a, b, pos);
        Vec3 at = BladeSparks.collide(level,a,b,(int)d[2],(int)d[3],kind,beat,d.length > 14 ? (int)d[14] : 0,hit,axis,lockAge);
        if (kind == BladeLock.CANCEL) return;
        boolean close = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(at) < 2.25;
        boolean heavy = kind == BladeLock.BREAK || kind == BladeLock.PLUNGE || kind == BladeLock.STAGGER;
        if (kind!=BladeLock.GUARD) PowerFx.shake(at,heavy ? .19f : .075f,heavy ? 5 : 3,heavy ? .012f : .006f);
        if (!close && kind!=BladeLock.GUARD) {
            glow(level,at,Vec3.ZERO,Color.WHITE,new Color(0xFFF1BF),heavy ? 1.27f : .91f,2,.62f);
        }
        if (kind == BladeLock.PLUNGE) Debris.ripple(level, pos.add(0, -1.2, 0), 2.75, .28f);
        if (!caught) glow(level, at, Vec3.ZERO, Color.WHITE, new Color(0xFFEAB9), close ? .17f : .53f, 4, .88f);
        Vec3 side = axis.cross(UP).normalize();
        for (int i = 0; i < 2; i++) {
            int tint = (int)d[2+i];
            Color color = new Color(tint);
            Vec3 fan = side.scale(i == 0 ? 1 : -1).add(0, .38, 0);
            if (kind == BladeLock.LOCK) {
                var strain = new Arc(STRAIN, a, b, pos, axis, tint, i);
                strain.age = lockAge;
                arcs.add(strain);
            }
            if (heavy || kind == BladeLock.SCISSOR)
                arcs.add(new Arc(SUNDER, a, b, at, kind == BladeLock.PLUNGE ? UP : axis, tint, i));
            if (!caught) arcs.add(new Arc(CLASH, a, b, at, axis.add(fan.scale(.48)).normalize(), tint, i));
            for (int j = 0; j < (close ? 2 : heavy ? 9 : 4); j++) {
                Vec3 vel = fan.add(randomUnit().scale(.88)).scale(range(.09f, .43f));
                spark(level, at, vel, Color.WHITE, color, .52f, close ? .016f : .034f, 6 + R.nextInt(8), 1.15f);
            }
            if (kind == BladeLock.REBOUND || kind == BladeLock.SCISSOR) ClientTasks.after(level, 3, () -> {
                for (int k = 0; k < 8; k++) spark(level, at, randomUnit().scale(.19), color, Color.WHITE, .25f, .018f, 8, .42f);
            });
        }
    }

    record Pen(VFXBuilders.WorldVFXBuilder beam, Matrix4f pose, int rgb, float alpha) {
        void line(Vec3 a, Vec3 b, float w) {
            if (a.distanceToSqr(b) < .00001) return;
            beam.setColorRaw((rgb >> 16 & 255)/255f, (rgb >> 8 & 255)/255f, (rgb & 255)/255f);
            beam.setAlpha(.17f * alpha).renderBeam(pose, a, b, w * 3.8f);
            beam.setAlpha(.93f * alpha).renderBeam(pose, a, b, w);
            beam.setColorRaw(1,1,1).setAlpha(.69f * alpha).renderBeam(pose, a, b, w * .34f);
        }

        // Draw only the live interval of a stroke, tapering both ends as they travel.
        void stroke(Vec3 start, Vec3 end, Vec3 bow, double tail, double head, float width) {
            Vec3 last = null;
            for (int i = 0; i <= 10; i++) {
                double u = Mth.lerp(i * .1, tail, head);
                Vec3 point = start.lerp(end, u).add(bow.scale(4 * u * (1 - u)));
                if (last != null) line(last, point, width * Mth.sin(Mth.PI * (i - .5f) / 10));
                last = point;
            }
        }

        void ring(Vec3 center, Vec3 normal, double radius, double start, double span, float width) {
            Vec3 u = normal.cross(Math.abs(normal.y) > .97 ? new Vec3(1,0,0) : UP).normalize();
            Vec3 v = normal.cross(u);
            Vec3 last = null;
            int steps = 6 + (int)(span * 5);
            for (int i = 0; i <= steps; i++) {
                double theta = start + span * i / steps;
                Vec3 pt = center.add(u.scale(radius * Math.cos(theta))).add(v.scale(radius * Math.sin(theta)));
                if (last != null) line(last, pt, width * (.24f + .76f * Mth.sin(Mth.PI * (i-.5f)/steps)));
                last = pt;
            }
        }
    }

    static void render(PoseStack ps, MultiBufferSource.BufferSource buffers, float partial, Vec3 camera) {
        if (arcs.isEmpty()) return;
        var mc = Minecraft.getInstance();
        var type = LodestoneRenderTypeRegistry.ADDITIVE_TEXTURE.applyAndCache(RenderTypeToken.createCachedToken(InstinctLight.WHITE));
        var beam = VFXBuilders.createWorld().replaceBufferSource(buffers).setRenderType(type).setLight(LightTexture.FULL_BRIGHT);
        for (var a : arcs) {
            float age = a.age + partial, t = age / a.lifetime();
            float fade = Mth.clamp((1 - t) * 4, 0, 1);
            Pen pen = new Pen(beam, ps.last().pose(), a.color, fade);
            Vec3 at = a.origin, axis = a.axis;
            var caster = mc.level.getEntity(a.owner);
            var target = mc.level.getEntity(a.target);
            switch (a.type) {
                case CEASE, DRAIN -> {
                    if (caster == null || target == null) continue;
                    Vec3 center = target.getPosition(partial).add(0, target.getBbHeight() * .57, 0);
                    Vec3 look = caster.getViewVector(partial);
                    Vec3 palm = caster.getEyePosition(partial).add(look.scale(.85))
                            .add(look.cross(UP).normalize().scale(.34)).add(0,-.32,0);
                    Vec3 normal = palm.subtract(center).normalize();
                    Vec3 side = normal.cross(Math.abs(normal.y) > .98 ? new Vec3(1,0,0) : UP).normalize();
                    Vec3 rise = normal.cross(side);
                    if (a.type == CEASE) {
                        // The halves snap shut, leaving a barred seal until casting returns.
                        float close = Mth.clamp(age / 7, 0, 1);
                        double radius = .55 + .64 * (1-close) * (1-close);
                        if (age < 7) pen.stroke(palm, center, UP.scale(.25), close * .85, 1, .055f);
                        Vec3 seal = center.add(normal.scale(.48));
                        for (int i=0; i<2; i++) {
                            pen.ring(seal, normal, radius, i*Math.PI + close*.7, 2.96, .048f);
                            pen.ring(seal, normal, radius+.12, i*Math.PI - age*.10, 1.8, .025f);
                        }
                        Vec3 bar = side.add(rise).scale(.37*close);
                        pen.line(seal.add(bar), seal.subtract(bar), .07f);
                    } else if (a.facets == 0) {
                        if (age < 7) pen.ring(center, normal, 1.12-age*.1, age*.45, 5.9, .06f);
                    } else {
                        // Stagger the ribbons, with a bright crest travelling from victim to palm.
                        for (int i=0; i<3; i++) {
                            double angle = i*2.094 + age*.16 + a.facets*.08;
                            Vec3 bow = side.scale(Math.cos(angle)).add(rise.scale(Math.sin(angle))).scale(.63);
                            double head = Mth.clamp(t*1.65 - i*.065, 0, 1);
                            double tail = Mth.clamp(t*1.65 - .65, 0, head);
                            Pen ribbon = i == 1 ? new Pen(beam, pen.pose(), 0xC342FA, fade) : pen;
                            ribbon.stroke(center, palm, bow, tail, head, .065f);
                        }
                        pen.ring(palm, normal, .22*(1-t), age*.42, 5.6, .022f);
                    }
                }
                case RESTRAIN -> {
                    if (target == null || !target.isAlive()) continue;
                    Vec3 base = target.getPosition(partial);
                    double radius = target.getBbWidth() * .62 + .08 + .52 * Math.exp(-age * .47);
                    // Two counter-rotating cuffs fasten across the arms and below the knees.
                    for (int i=0; i<2; i++) {
                        double phase = age*.11 * (i == 0 ? 1 : -1);
                        Vec3 center = base.add(0,target.getBbHeight() * (i == 0 ? .22 : .59),0);
                        Vec3 normal = new Vec3(.14*Math.cos(phase),1,.14*Math.sin(phase)).normalize();
                        pen.ring(center, normal, radius, phase, 6.28, .053f);
                        pen.ring(center.add(0,.09,0), normal, radius, phase+Math.PI, 4.9, .023f);
                    }
                    pen.ring(base.add(0,.06,0), UP, radius+.18, -.5*Math.PI, (1-t)*Math.PI*2, .04f);
                }
                case MEND -> {
                    double radius = .25 + (a.facets-.25) * (1 - (1-t)*(1-t));
                    for (int i=0; i<3; i++) {
                        double phase = age*.12+i*Math.PI*2/3;
                        pen.ring(at, UP, radius, phase, 2.06, .08f);
                        pen.ring(at.add(0,.82*t,0), UP, radius*.8, -phase, 1.6, .04f);
                    }
                }
                case 0 -> {
                    float drive = Mth.clamp((age - 3) / 10, 0, 1);
                    for (int i = 0; i < 3; i++) {
                        double r = .44 + drive * (3.64 - .44 * i);
                        Vec3 center = at.add(axis.scale(1.15 + drive * (10 - i * 1.15)));
                        pen.ring(center, axis, r, t*5 + i*2.1, 5.3, .044f + .056f * drive);
                    }
                }
                case 1, 2 -> {
                    if (target == null || caster == null) continue;
                    Vec3 center = target.getPosition(partial).add(0, target.getBbHeight() * .55, 0);
                    if (a.type == 2) {
                        for (int i = 0; i < 3; i++) {
                            Vec3 n = new Vec3(Math.cos(age*.2 + i*2.1), .32 + i*.16, Math.sin(age*.2 + i*2.1)).normalize();
                            pen.ring(center, n, .34 + target.getBbHeight() * (.62 - .4 * t),
                                    age*.31 + i, 5.45, .054f);
                        }
                    } else {
                        Vec3 right = axis.cross(UP).normalize();
                        Vec3 start = caster.getEyePosition(partial).add(axis.scale(.92)).subtract(right.scale(.31)).add(0,-.29,0);
                        for (int i = 0; i < 2; i++) {
                            Vec3 last = start;
                            for (int j = 1; j <= 24; j++) {
                                double u = j/24d, theta = age*.64 + u*9 + i*Math.PI;
                                double r = Math.sin(u*Math.PI)*.32;
                                Vec3 end = start.lerp(center, u).add(right.scale(r*Math.cos(theta))).add(0,r*Math.sin(theta),0);
                                pen.line(last, end, .035f);
                                last = end;
                            }
                        }
                        pen.ring(center, axis, .83 - .36*t, age*.21, 5.9, .053f);
                    }
                }
                case ForceChoke.EFFECT -> {
                    if (target == null || !target.isAlive()) continue;
                    Vec3 base = target.getPosition(partial);
                    Vec3 neck = base.add(0, target.getEyeHeight() * .85, 0);
                    double radius = target.getBbWidth() * .56 + .24 * Math.exp(-age * .43);
                    for (int i = 0; i < 3; i++) {
                        double phase = (age + a.facets * 10) * .23 + i * 2.094;
                        pen.ring(neck, new Vec3(.14 * Math.cos(phase), 1, .14 * Math.sin(phase)).normalize(),
                                radius, phase, 1.82, .036f);
                        Vec3 streak = neck.add(radius * Math.cos(phase), 0, radius * Math.sin(phase));
                        pen.line(streak, streak.add(0, -.42 * (1-t), 0), .016f);
                    }
                    // Swirling crimson levitation rings under the victim's dangling feet
                    Vec3 feet = base.add(0, 0.08, 0);
                    double auraR = target.getBbWidth() * .68 + .14 * Math.sin((age + a.facets * 10) * .28);
                    pen.ring(feet, UP, auraR, -(age + a.facets * 10) * .19, 4.6, .048f);
                    pen.ring(feet.add(0, -.16, 0), UP, auraR * .66, (age + a.facets * 10) * .27, 3.8, .034f);
                }
                case 3 -> {
                    if (caster == null || !caster.isAlive() || caster.isInvisible()) continue;
                    if (mc.options.hideGui && caster == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
                    Vec3 center = caster.getPosition(partial).add(0, .99, 0);
                    boolean local = mc.options.getCameraType().isFirstPerson() && mc.player == caster;
                    for (int i = 0; i < a.facets; i++) {
                        double phase = age*.095 + i*2*Math.PI/a.facets;
                        Vec3 radial = new Vec3(Math.cos(phase), 0, Math.sin(phase));
                        Vec3 c = center.add(radial.scale(1.26)).add(0, Math.sin(phase*2)*.19 - (local ? .62 : 0),0);
                        Vec3 cross = radial.cross(UP).scale(.21);
                        Vec3 top = c.add(0,.43,0), base = c.add(0,-.37,0);
                        pen.line(top, c.add(cross), .042f);
                        pen.line(c.add(cross), base, .036f);
                        pen.line(base, c.subtract(cross), .036f);
                        pen.line(c.subtract(cross), top, .042f);
                        pen.line(c.add(0,-.15,0), c.add(0,.19,0), .055f);
                        pen.ring(center.add(0,local ? -.68 : -.07,0), UP, 1.27, phase-.82, .77, .022f);
                    }
                }
                case STRAIN -> {
                    Vec3 contact = caster instanceof LivingEntity fighter ? lockContact(fighter, partial) : null;
                    Vec3 core = contact != null ? contact : a.contact;
                    double phase = a.facets * Math.PI + age * .36;
                    double radius = .13 + .29 * Math.min(1, Math.abs(age - BladeLock.BEAT) / 12);
                    float crest = Math.max(0, 1 - Math.abs(age - BladeLock.BEAT) / 3);
                    if (crest > 0) {
                        Vec3 cut = axis.cross(UP).normalize().add(0, a.facets == 0 ? .23 : -.23, 0);
                        for (int side : new int[]{-1, 1}) {
                            Vec3 end = cut.scale(side * crest * 1.26);
                            pen.line(core, core.add(end.scale(.36)), .037f * crest);
                            pen.line(core.add(end.scale(.36)), core.add(end), .011f * crest);
                        }
                    }
                    pen.ring(core, axis, radius, phase, 2.75, .027f * fade);
                    pen.ring(core, axis, radius * 1.23, -phase, 1.45, .014f * fade);
                }
                case SLIP -> {
                    float width = camera.distanceToSqr(at) < 1 ? .011f : .036f;
                    Vec3 side = axis.cross(UP).scale(1.08);
                    Vec3 ends = at.add(axis.scale(.76));
                    pen.stroke(ends.subtract(side), ends.add(side), axis.scale(-.35),
                            .38 * t, 1 - .38 * t, width * (1 - t));
                }
                case WAKE -> {
                    if (caster == null || caster.isInvisible()) continue;
                    Vec3 now = caster.getPosition(partial).add(0, caster.getBbHeight() * .55, 0);
                    Vec3 path = now.subtract(at);
                    // Use actual travel so a blocked lunge doesn't draw through a wall.
                    if (path.dot(axis) < .08 || path.lengthSqr() > 16) continue;
                    Vec3 side = axis.cross(UP).scale(a.facets);
                    Vec3 start = at.add(side.scale(.15)).add(0, -.78, 0);
                    Vec3 end = now.add(side.scale(.33)).add(0, -.35, 0);
                    pen.stroke(start, end, side.scale(.24).add(0, -.13, 0), t * t, 1,
                            (a.facets > 0 ? .045f : .024f) * (1 - t));
                }
                case RIPOSTE -> {
                    if (camera.distanceToSqr(at) < .7) continue;
                    Vec3 diagonal = axis.cross(UP).add(UP);
                    Vec3 bow = axis.scale(.54);
                    Vec3 ends = at.subtract(bow);
                    pen.stroke(ends.subtract(diagonal), ends.add(diagonal), bow,
                            t * t, Math.min(1, .55 + age * .24), .085f * (1 - t));
                }
                case BACKSPIN -> {
                    double radius=.78+(a.facets*.01-.78)*(1-(1-t)*(1-t));
                    Vec3 normal=UP.add(axis.cross(UP).scale(.16*(1-t))).normalize();
                    pen.ring(at,normal,radius,age*.47,6.28,.09f*(1-t));
                    for (int i=0;i<3;i++) {
                        pen.ring(at.add(0,-.34*t,0),UP,radius*.81,age*.74+i*2.094,1.63,.045f*(1-t));
                    }
                }
                case KICK -> {
                    double scale=a.facets>100?1:.45;
                    pen.ring(at.add(axis.scale(t*scale)),axis,.1+scale*(1-(1-t)*(1-t)),t*3,5.82,.072f*(1-t));
                    if (scale==1) pen.ring(at,axis,.15+t*.55,-t*2,4.41,.039f*(1-t));
                }
                case SUNDER -> {
                    Vec3 normal = axis.add(0, a.facets == 0 ? .68 : -.68, 0).normalize();
                    pen.ring(at, normal, .16 + 3.7 * (1 - (1-t)*(1-t)),
                            a.facets * Math.PI - t, 4.3, .078f * (1-t));
                }
                case ForceArt.BREACH -> {
                    for (int i = 0; i < 3; i++) {
                        Vec3 center = at.add(axis.scale((a.facets > 0 ? 1 : -1) * (t * 2 - i * .42)));
                        pen.ring(center, axis, .24 + t * (2.6 - i * .46), age*.1 + i*2, 5.8, .095f * fade);
                    }
                }
                case ForceArt.LAND -> {
                    for (int i = 0; i < 2; i++) pen.ring(at.add(0,.16,0), UP,
                            .12 + (4.9 - i*.72) * (1-(1-t)*(1-t)), i*3.14, 6.23, .097f * fade);
                }
                case ForceArt.MIRROR, CLASH -> {
                    double r = .07 + 1.27 * (1 - (1-t)*(1-t));
                    pen.ring(at, axis, r, age*.27 + a.facets*Math.PI, 4.65, .042f * fade);
                }
            }
        }
        buffers.endBatch(type);
    }
}
