package com.pinnacle.pop.power.impl;

import com.pinnacle.pop.net.CombatCue;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.Power;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Bounty Hunter techniques. Bought with skill points like Sorcery, gated by {@link com.pinnacle.pop.power.SkillTree}. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class AssassinArt extends Power {
    public enum Move {
        CLOAK("shadow_cloak"), DART("venom_dart"), STEP("shadow_step"), MARK("death_mark");
        final String id;
        Move(String id) { this.id = id; }
    }

    public static final int CLOAK_TICKS = 160, MARK_TICKS = 200;
    public static final float AMBUSH_BONUS = 1.5f, MARK_BONUS = 1.35f;

    private record Mark(UUID target, long until) {}
    // Game-time deadlines. Both are short lived, so neither survives logout.
    private static final Map<UUID, Long> CLOAKED = new HashMap<>();
    private static final Map<UUID, Mark> MARKS = new HashMap<>();

    private final Move move;

    public AssassinArt(Move move, int cost, int cooldown, int color) {
        super(move.id, cost, cooldown, color);
        this.move = move;
    }

    public static boolean cloaked(LivingEntity e) {
        Long until = CLOAKED.get(e.getUUID());
        return until != null && e.level().getGameTime() < until;
    }

    @Override public boolean cast(ServerPlayer p, ServerLevel level) {
        return switch (move) {
            case CLOAK -> cloak(p, level);
            case DART -> dart(p);
            case STEP -> step(p, level);
            case MARK -> mark(p, level);
        };
    }

    private static boolean cloak(ServerPlayer p, ServerLevel level) {
        CLOAKED.put(p.getUUID(), level.getGameTime() + CLOAK_TICKS);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, CLOAK_TICKS, 0, false, false, true));
        for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.getTarget() == p))
            mob.setTarget(null);
        // Armour and held items still draw on an invisible player, so clients skip the whole model.
        Fx.send(level, p.position(), 96, FxKind.ASSASSIN_CLOAK, p.getId(), CLOAK_TICKS);
        veil(level, p.position());
        Fx.soundVar(level, p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, .8f, 1.3f);
        return true;
    }

    private static boolean dart(ServerPlayer p) {
        var bolt = PlasmaBolt.fire(p, p.getLookAngle(), 0, 0x8DFF4A, 4, 2.8f, 0,
                Arsenal.PULSE.get(), 0);
        bolt.getPersistentData().putBoolean("ArtVenom", true);
        return true;
    }

    /** Applied by the dart once it has actually dealt damage. Poison cannot kill, so a mark stays alive. */
    public static void envenom(LivingEntity target) {
        CombatCue.VENOM.on(target);
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1,false,false,true));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 1,false,false,true));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0,false,false,true));
    }

    private static boolean step(ServerPlayer p, ServerLevel level) {
        var target = aimed(p, 18);
        if (target == null) return deny(p, "No target in sight");
        Vec3 facing = Vec3.directionFromRotation(0, target.getYRot());
        Vec3 side = new Vec3(-facing.z, 0, facing.x);
        double reach = target.getBbWidth() * .5 + 1;
        // Directly behind first, then either flank.
        for (Vec3 offset : new Vec3[]{facing.scale(-reach), side.scale(reach), side.scale(-reach)}) {
            for (double lift : new double[]{0, .6, 1.1}) {
                Vec3 spot = target.position().add(offset).add(0, lift, 0);
                AABB box = p.getDimensions(p.getPose()).makeBoundingBox(spot);
                if (!level.noCollision(p, box) || level.containsAnyLiquid(box) || !level.getWorldBorder().isWithinBounds(box)
                        || level.noCollision(p, box.move(0, -1.5, 0))) continue;
                CombatCue.BLINK.travel(level,p.position(),spot);
                p.stopRiding();
                Vec3 look = target.getEyePosition().subtract(spot.add(0, p.getEyeHeight(), 0));
                float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
                float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
                p.teleportTo(level, spot.x, spot.y, spot.z, yaw, pitch);
                p.setDeltaMovement(Vec3.ZERO);
                p.fallDistance = 0;
                Fx.soundVar(level, spot, SoundEvents.ENDERMAN_TELEPORT, .55f, 1.6f);
                return true;
            }
        }
        return deny(p, "No room behind the target");
    }

    private static boolean mark(ServerPlayer p, ServerLevel level) {
        var target = aimed(p, 48);
        if (target == null) return deny(p, "No target in sight");
        MARKS.put(p.getUUID(), new Mark(target.getUUID(), level.getGameTime() + MARK_TICKS));
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK_TICKS, 0, false, false));
        p.displayClientMessage(Component.literal("Marked  ").withStyle(ChatFormatting.RED)
                .append(target.getDisplayName()), true);
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), net.minecraft.sounds.SoundSource.PLAYERS, .8f, .6f);
        return true;
    }

    /** The living thing under the crosshair, never through walls and never a protected ally. */
    private static LivingEntity aimed(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(range));
        var wall = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        var hit = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end,
                new AABB(eye, end).inflate(1), e -> isValidTarget(p, e) && e.isPickable());
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    private static boolean deny(ServerPlayer p, String why) {
        p.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.RED), true);
        return false;
    }

    private static void veil(ServerLevel level, Vec3 at) {
        CombatCue.VEIL.burst(level,at,CombatCue.VEIL.color);
    }

    private static void reveal(ServerPlayer p) {
        if (CLOAKED.remove(p.getUUID()) != null) p.removeEffect(MobEffects.INVISIBILITY);
    }

    @SubscribeEvent public static void hurt(LivingHurtEvent e) {
        // Taking a hit does not reveal the hunter. Dealing one does, poison ticks excluded.
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p) return;
        var mark = MARKS.get(p.getUUID());
        if (mark != null && p.level().getGameTime() >= mark.until) MARKS.remove(p.getUUID());
        else if (mark != null && mark.target.equals(e.getEntity().getUUID())) e.setAmount(e.getAmount() * MARK_BONUS);
        if (cloaked(p)) {
            e.setAmount(e.getAmount() * AMBUSH_BONUS);
            reveal(p);
        }
    }

    @SubscribeEvent public static void retarget(LivingChangeTargetEvent e) {
        if (e.getNewTarget() instanceof ServerPlayer p && cloaked(p)) e.setCanceled(true);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            reveal(p);
            MARKS.remove(p.getUUID());
        }
    }
}
