package com.pinnacle.pop.client.fx;

import com.pinnacle.pop.client.WeaponMotion;
import com.pinnacle.pop.combat.BladeForm;
import com.pinnacle.pop.combat.BladeLock;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.item.SaberItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.pinnacle.pop.client.fx.Lode.*;

/** Short sliding catches share one world-space target with both hilts and the emissive pass. */
final class BladeSparks {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final List<Contact> contacts = new ArrayList<>();
    private static final List<Ember> sparks = new ArrayList<>();

    static final class Contact {
        final int a, b, first, second, kind, beat, life;
        final BladeForm form;
        final Vec3 hit, axis;
        int age;

        Contact(int a, int b, int first, int second, int kind, int beat, int form, Vec3 hit, Vec3 axis) {
            this.a = a;
            this.b = b;
            this.first = first;
            this.second = second;
            this.kind = kind;
            this.beat = beat;
            this.form = form > 0 ? BladeForm.of(form) : kind == BladeLock.PARRY ? BladeForm.RIGHT : BladeForm.HIGH;
            this.hit = hit;
            this.axis = axis;
            life = kind == BladeLock.GUARD ? (beat == 3 ? 8 : 6) :
                    kind == BladeLock.LOCK ? BladeLock.DURATION : 4;
        }

        boolean involves(int id) { return a == id || b == id; }

        float weight(float partial) {
            float t = age + partial;
            return (float)Mth.smoothstep(Mth.clamp(Math.min((t + .18f) / 1.35f, (life - t) / 2.8f), 0, 1));
        }

        Vec3 point(ClientLevel level, float partial) {
            if (kind != BladeLock.GUARD && kind != BladeLock.PARRY && kind != BladeLock.LOCK) return hit;
            if (!(level.getEntity(a) instanceof LivingEntity one)
                    || !(level.getEntity(b) instanceof LivingEntity two)) return hit;
            if (kind == BladeLock.LOCK) {
                Vec3 at = ForceVisuals.lockContact(one, partial);
                return at == null ? hit : at;
            }
            // The blade slides in toward the defender along the line that met it.
            double t = (age + partial) / life;
            Vec3 front = one.getPosition(partial).subtract(two.getPosition(partial)).multiply(1,0,1).normalize();
            Vec3 center = two.getPosition(partial).lerp(one.getPosition(partial), .5);
            double sign = form.side;
            // A hanging blade sheds the cut downward. The others carry it up and away.
            double height = form.height + (form == BladeForm.HANG ? -.20 : .12) * Math.sin(Math.PI * t);
            return center.add(0, (one.getEyeHeight() + two.getEyeHeight()) * .5 + height, 0)
                    .add(front.cross(UP).scale(-.23 + sign * (.19 - .34 * t)))
                    .add(front.scale((kind == BladeLock.PARRY ? .21 : -.07) * Math.sin(Math.PI * t)));
        }
    }

    static Contact catchFor(ClientLevel level, ItemStack stack) {
        for (var c : contacts) {
            boolean crossed = !Compat.epicFight() && (c.kind == BladeLock.REBOUND || c.kind == BladeLock.SCISSOR);
            if (c.kind != BladeLock.GUARD && c.kind != BladeLock.PARRY && !crossed) continue;
            if (level.getEntity(c.a) instanceof LivingEntity a && level.getEntity(c.b) instanceof LivingEntity b
                    && (a.getMainHandItem() == stack || b.getMainHandItem() == stack)) return c;
        }
        return null;
    }

    static Vec3 collide(ClientLevel level, int a, int b, int first, int second, int kind, int beat, int form, Vec3 hit, Vec3 axis, int lockAge) {
        contacts.removeIf(c -> c.involves(a) || c.involves(b));
        if (kind == BladeLock.CANCEL) return hit;
        var c = new Contact(a, b, first, second, kind, beat, form, hit, axis);
        if (kind == BladeLock.LOCK) c.age = lockAge;
        contacts.add(c);
        if (kind == BladeLock.GUARD && level.getEntity(b) instanceof Player p)
            WeaponMotion.brace(p, form);
        Vec3 at = c.point(level, 0);
        int count = switch (kind) {
            case BladeLock.GUARD -> 16 + beat * 4;
            case BladeLock.BREAK, BladeLock.PLUNGE, BladeLock.STAGGER -> 40;
            default -> 27;
        };
        spray(c, at, count, kind == BladeLock.GUARD ? .96f : 1);
        return at;
    }

    // Trace only fast moving tips. A scraping cut throws material along the surface normal.
    static boolean scrape(ClientLevel level, LivingEntity wielder, Vec3 from, Vec3 to, int tint) {
        if (sparks.size() >= 380 || from.distanceToSqr(to) < .001) return false;
        var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, wielder));
        if (hit.getType() != HitResult.Type.BLOCK || hit.isInside()) return false;
        Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        Vec3 motion = to.subtract(from);
        Vec3 tangent = motion.subtract(normal.scale(motion.dot(normal))).normalize();
        Vec3 at = hit.getLocation().add(normal.scale(.023));
        var path = tangent.scale(Mth.clamp(motion.subtract(normal.scale(motion.dot(normal))).length() * 1.25, .30, .95));
        if (path.lengthSqr() > .01) {
            while (scars.size() > 280) scars.remove(0);
            scars.add(new Scar(at, path, .15f, 26));
            // Drops of melted floor stay behind the tip and go out one by one.
            Vec3 across = tangent.cross(normal);
            for (int i = 0; i < 9; i++) {
                Vec3 drop = at.add(path.scale(range(-1, 1))).add(across.scale(range(-.045f, .045f) * (1 + R.nextInt(3))));
                scars.add(new Scar(drop, null, range(.022f, .062f), 34 + R.nextInt(62)));
            }
        }
        for (int i = 0; i < 9; i++) {
            Vec3 v = normal.scale(.78).add(tangent.scale(range(.2f,1.2f))).add(randomUnit().scale(.73));
            sparks.add(new Ember(at,v.scale(range(.06f,.28f)),i % 3 == 0 ? tint : 0xffb34d, false));
        }
        for (int i = 0; i < 4; i++) sparks.add(new Ember(at, normal.scale(range(.05f,.17f)).add(randomUnit().scale(.05)), GOLD, true));
        return true;
    }

    private static final int GOLD = 0xffb545;

    /** Molten line, or a single drop beside it, left where a blade crossed the ground. White cools through orange to dull red. */
    private static final class Scar {
        final Vec3 at, half;
        final float size, phase = range(0, 6.28f);
        final int life;
        int age;
        Scar(Vec3 at, Vec3 half, float size, int life) { this.at = at; this.half = half; this.size = size; this.life = life; }
    }
    private static final List<Scar> scars = new ArrayList<>();

    private static final class Ember {
        Vec3 from, to, velocity;
        final float width;
        final int color, life;
        // A mote is a slow fleck of burning metal: it hangs, sinks and winks out on the floor.
        final boolean mote;
        int age;
        boolean bounced;

        Ember(Vec3 at, Vec3 velocity, int color, boolean mote) {
            this.mote = mote;
            width = mote ? range(.011f,.021f) : range(.014f,.026f);
            from = at;
            to = at.add(velocity.scale(.46));
            this.velocity = velocity;
            this.color = color;
            life = mote ? 20 + R.nextInt(30) : 7 + R.nextInt(9);
        }

        boolean advance(ClientLevel level) {
            if (++age >= life) return true;
            from = to;
            velocity = mote ? velocity.scale(.86).add(range(-.006f,.006f),-.0085,range(-.006f,.006f)) : velocity.scale(.90).add(0,-.031,0);
            to = from.add(velocity);
            if (velocity.y < 0 && Mth.floor(from.y) != Mth.floor(to.y)) {
                var block = BlockPos.containing(to);
                if (level.getBlockState(block).isCollisionShapeFullBlock(level, block)) {
                    if (bounced && !mote) return true;
                    bounced = true;
                    if (mote) {
                        velocity = Vec3.ZERO;
                        to = new Vec3(to.x, block.getY() + 1.012, to.z);
                        return false;
                    }
                    velocity = velocity.multiply(.62,-.36,.62);
                    to = new Vec3(to.x, block.getY() + 1.012, to.z);
                }
            }
            return false;
        }
    }

    private static void spray(Contact c, Vec3 at, int count, float energy) {
        Vec3 side = c.axis.cross(UP).normalize();
        for (int i = 0; i < count && sparks.size() < 400; i++) {
            double direction = (i & 1) == 0 ? 1 : -1;
            var velocity = side.scale(direction * range(.42f,1.15f)).add(randomUnit().scale(.82))
                    .add(0, range(-.22f,.87f), 0).scale(energy * range(.09f,.39f));
            int color = i % 3 == 0 ? (direction > 0 ? c.first : c.second) : i % 2 == 0 ? 0xff9c37 : 0xffdb73;
            sparks.add(new Ember(at, velocity, color, false));
            // Some of it is thrown high and drifts down after the blades have parted.
            if (i % 5 < 2) sparks.add(new Ember(at, new Vec3(range(-1,1), range(.1f,1.5f), range(-1,1)).scale(energy * range(.07f,.19f)),
                    i % 10 < 7 ? GOLD : 0xffe2a0, true));
        }
    }

    static void tick(ClientLevel level) {
        sparks.removeIf(s -> s.advance(level));
        scars.removeIf(s -> ++s.age >= s.life);
        contacts.removeIf(c -> ++c.age >= c.life || !valid(level,c.a) || !valid(level,c.b));
        for (var c : contacts) {
            if (c.kind == BladeLock.LOCK || c.kind == BladeLock.GUARD && c.age < c.life - 2) {
                boolean crest = c.kind == BladeLock.LOCK && Math.abs(c.age - BladeLock.BEAT) <= 2;
                spray(c,c.point(level,1),crest ? 6 : 2,crest ? .91f : .60f);
            }
        }
    }

    private static boolean valid(ClientLevel level, int id) {
        return level.getEntity(id) instanceof LivingEntity e && e.isAlive() && SaberItem.lit(e.getMainHandItem());
    }

    static boolean active() { return !contacts.isEmpty() || !sparks.isEmpty() || !scars.isEmpty(); }

    static void draw(GlowBatch batch, float partial) {
        var mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        for (var c : contacts) {
            Vec3 at = c.point(mc.level,partial);
            float age = c.age + partial;
            float flash = Math.max(0,1 - age / 3);
            float strain = c.kind == BladeLock.LOCK ? Math.max(0,1 - Math.abs(age - BladeLock.BEAT)/4) : 0;
            float fade = Math.min(1, (c.life - age) / 2);
            float size = (.32f + .38f * flash + .20f * strain + .026f * Mth.sin(age * 3.4f))
                    * (camera.distanceToSqr(at) < 2.25 ? .61f : 1);
            Vec3 side = c.axis.cross(UP).scale(size * .25);
            batch.halo(at.add(side), size, c.first, .60f * fade);
            batch.halo(at.subtract(side), size, c.second, .60f * fade);
            // Needle flares at a new angle for every contact, longest on the frame the blades meet.
            float power = Math.max(flash, .45f * strain);
            int seed = c.a * 31 + c.b * 17 + Float.floatToIntBits((float)c.hit.x);
            for (int i = 0; i < 4 && power > .02f; i++) {
                float angle = (seed & 63) * .1f + i * 2.31f, reach = size * (1.1f + ((seed >> 3 + i * 3) & 7) * .30f) * (.35f + 1.25f * power);
                Vec3 ray = batch.across(Mth.cos(angle) * reach, Mth.sin(angle) * reach);
                batch.streak(at.x, at.y, at.z, ray.x, ray.y, ray.z, .035f + .055f * power, i % 2 == 0 ? 0xffe9c4 : i == 1 ? c.first : c.second, power);
                batch.streak(at.x, at.y, at.z, ray.x * .7, ray.y * .7, ray.z * .7, .018f + .02f * power, 0xffffff, power);
            }
            batch.halo(at, size * .53f, 0xfff6d9, fade);
            batch.halo(at, size * .29f, 0xffffff, fade);
        }
        for (var s : scars) {
            float t = (s.age + partial) / s.life, heat = Math.max(0, 1 - t * 3.2f), fade = (1 - t) * (1 - t * .35f);
            if (s.half == null) {
                // Each drop shimmers as it cools.
                float shimmer = .80f + .20f * Mth.sin((s.age + partial) * .9f + s.phase);
                int shell = t < .3f ? 0xffa14a : t < .65f ? 0xff6426 : 0xc93a17, center = t < .3f ? 0xfff6e0 : t < .65f ? 0xffc27a : 0xff7a3a;
                batch.halo(s.at, s.size * 3.1f, shell, .62f * fade * shimmer);
                batch.halo(s.at, s.size * 1.35f, center, Math.min(1, 1.5f * fade) * shimmer);
                continue;
            }
            int core = t < .12f ? 0xfff1c8 : t < .34f ? 0xffa63c : 0xd9481c;
            batch.streak(s.at.x, s.at.y, s.at.z, s.half.x, s.half.y, s.half.z, .15f + .08f * heat, 0xff5a1e, .6f * fade);
            batch.streak(s.at.x, s.at.y, s.at.z, s.half.x, s.half.y, s.half.z, .055f, core, fade);
        }
        for (var s : sparks) {
            var at = s.from.lerp(s.to,partial);
            // Sparks thin out before they can cover the lens.
            float clear = Mth.clamp((float)Math.sqrt(at.distanceToSqr(camera)) / 1.3f - .45f, 0, 1);
            if (clear <= 0) continue;
            float fade = clear * Mth.sqrt(Math.max(0,1 - (s.age + partial) / s.life));
            var tail = s.to.subtract(s.from).scale(.72);
            Vec3 mid = at.subtract(tail.scale(.58));
            float width = s.width * (.45f + fade);
            if (s.mote) {
                float wink = .62f + .38f * Mth.sin((s.age + partial) * 1.7f + s.width * 900);
                batch.halo(at, width * 3.6f, s.color, .75f * fade * wink);
                batch.halo(at, width * 1.5f, 0xfff3cf, fade * wink);
                continue;
            }
            batch.streak(mid.x,mid.y,mid.z,tail.x,tail.y,tail.z,width * 2.1f,s.color,.83f * fade);
            batch.streak(mid.x,mid.y,mid.z,tail.x,tail.y,tail.z,width,0xfff6cc,fade);
            batch.halo(at,width * 3.4f,s.color,fade);
            batch.halo(at,width * 1.75f,0xfff6d9,fade);
        }
    }

    static void clear() { sparks.clear(); scars.clear(); contacts.clear(); }
    private BladeSparks() {}
}
