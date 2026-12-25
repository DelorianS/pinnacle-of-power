package com.pinnacle.pop.compat;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.combat.Momentum;
import com.pinnacle.pop.entity.SaberDuelist;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.registry.Sabers.Design;
import com.pinnacle.pop.util.Fx;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.collider.MultiOBBCollider;
import yesman.epicfight.api.forgeevent.WeaponCapabilityPresetRegistryEvent;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.skill.guard.GuardSkill;
import yesman.epicfight.skill.guard.ParryingSkill;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.gameasset.EpicFightSkills;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;
import yesman.epicfight.world.capabilities.item.WeaponCapability;
import yesman.epicfight.world.capabilities.item.WeaponCapabilityPresets;
import yesman.epicfight.world.damagesource.EpicFightDamageSource;
import yesman.epicfight.world.entity.eventlistener.PlayerEventListener.EventType;

import java.util.UUID;

import static yesman.epicfight.world.capabilities.item.CapabilityItem.Styles.ONE_HAND;
import static yesman.epicfight.world.capabilities.item.CapabilityItem.Styles.TWO_HAND;

/** Loaded only with Epic Fight. Native weapon categories keep guard, parry and skill compatibility. */
@SuppressWarnings({"deprecation", "removal"})
public final class SaberCombat {
    private static final String COUNTER = "pinnacleofpower_stillwater_parry";
    private static final UUID GUARD_FEEDBACK = UUID.fromString("9f420007-d1ad-4349-ad80-f67851479969");
    private static AnimationAccessor<StaticAnimation> duelist, paired, highGuard, orbit, kickLeft, kickRight;

    static AnimationAccessor<StaticAnimation> vault, roll, catchBlade;
    static AnimationAccessor<FormStrike> pirouette, riposte;
    static AnimationAccessor<FormStrike> powerCut, spinCut, cinderThrust, cinderEnd;
    static AnimationAccessor<StaticAnimation> dominion, water, fang, halo, meridian;
    static AnimationAccessor<FormStrike> breaker, backhand, hew, sunder;
    static AnimationAccessor<FormStrike> slope, ascent, horizon, thrust, sundown;
    static AnimationAccessor<FormStrike> hammer, scythe, rupture, draw, spiral, point,
            cleave, rake, crush, flick, wheel, needle;

    static AnimationAccessor<FormStrike> sunrise, sunset, arc, zenith, cross, rising, reverse,
            sweep, flourish, lance, orbitCut, returnCut, eclipse, tower;

    public static void register(IEventBus bus) {
        bus.addListener(DuelistPatch::register);
        bus.addListener(DuelistPatch::attributes);
        bus.addListener(SaberCombat::animations);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, SaberClash::crossing);
        MinecraftForge.EVENT_BUS.addListener(SaberClash::swing);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, SaberDeflection::impact);
        MinecraftForge.EVENT_BUS.addListener(SaberFlow::tick);
        bus.addListener(SaberCombat::presets);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, SaberCombat::hit);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, SaberCombat::onJoin);
    }

    private static void animations(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder(PinnacleOfPower.MODID, builder -> {
            LockPose.pose = builder.nextAccessor("saber/lock", LockPose::new);
            LockPose.release = builder.nextAccessor("saber/lock_release", a -> new LockPose(a, true));
            ClashRebound.single = builder.nextAccessor("saber/rebound", a -> new ClashRebound(a, false));
            ClashRebound.paired = builder.nextAccessor("saber/rebound_paired", a -> new ClashRebound(a, true));
            ParryPose.register(builder);
            FlurryPose.register(builder);
            DefeatPose.clip = builder.nextAccessor("saber/defeat", DefeatPose::new);
            ChannelPose.lightning = builder.nextAccessor("force/lightning", a -> new ChannelPose(a, false));
            ChannelPose.sling = builder.nextAccessor("force/sling", a -> new ChannelPose(a, true, true));
            ChannelPose.choke = builder.nextAccessor("force/choke", a -> new ChannelPose(a, true));
            ForcePose.push = builder.nextAccessor("force/push", a -> new ForcePose(a, com.pinnacle.pop.power.impl.ForceArt.Move.PUSH));
            ForcePose.pull = builder.nextAccessor("force/pull", a -> new ForcePose(a, com.pinnacle.pop.power.impl.ForceArt.Move.PULL));
            ForcePose.crush = builder.nextAccessor("force/crush", a -> new ForcePose(a, com.pinnacle.pop.power.impl.ForceArt.Move.CRUSH));
            ForcePose.aegis = builder.nextAccessor("force/aegis", a -> new ForcePose(a, com.pinnacle.pop.power.impl.ForceArt.Move.AEGIS));
            vault = builder.nextAccessor("saber/vault", a -> new SaberStance(a, SaberStance.Form.VAULT));
            roll = builder.nextAccessor("saber/roll", a -> new SaberStance(a, SaberStance.Form.ROLL));
            catchBlade = builder.nextAccessor("saber/catch", a -> new SaberStance(a, SaberStance.Form.CATCH));
            cinderThrust = builder.nextAccessor("saber/cinder_thrust", a -> new FormStrike(a, Animations.LONGSWORD_AUTO2, true, false, -1, false));
            cinderEnd = builder.nextAccessor("saber/cinder_end", a -> new FormStrike(a, Animations.LONGSWORD_AUTO3, true, false, 1, true));
            powerCut = builder.nextAccessor("saber/power_cut", a -> new FormStrike(a, Animations.LONGSWORD_AUTO3, true, false, 1, true));
            MartialStrike.snap = builder.nextAccessor("saber/snap_kick", a -> new MartialStrike(a, MartialStrike.Move.SNAP));
            MartialStrike.push = builder.nextAccessor("saber/thrust_kick", a -> new MartialStrike(a, MartialStrike.Move.PUSH));
            MartialStrike.heel = builder.nextAccessor("saber/turning_heel", a -> new MartialStrike(a, MartialStrike.Move.HEEL));
            MartialStrike.spin = builder.nextAccessor("saber/backspin", a -> new MartialStrike(a, MartialStrike.Move.SPIN));
            spinCut = builder.nextAccessor("saber/spin_cut", a -> new FormStrike(a, Animations.TACHI_AUTO2, false, false, -1, false));
            kickLeft = builder.nextAccessor("saber/kick_left", a -> new SaberStance(a, SaberStance.Form.KICK_LEFT));
            kickRight = builder.nextAccessor("saber/kick_right", a -> new SaberStance(a, SaberStance.Form.KICK_RIGHT));
            duelist = builder.nextAccessor("saber/duelist", a -> new SaberStance(a, SaberStance.Form.DUELIST));
            paired = builder.nextAccessor("saber/paired", a -> new SaberStance(a, SaberStance.Form.PAIRED));
            highGuard = builder.nextAccessor("saber/high_guard", a -> new SaberStance(a, SaberStance.Form.HIGH_GUARD));
            orbit = builder.nextAccessor("saber/orbit", a -> new SaberStance(a, SaberStance.Form.ORBIT));
            dominion = builder.nextAccessor("saber/dominion", a -> new SaberStance(a, SaberStance.Form.DOMINION));
            water = builder.nextAccessor("saber/water", a -> new SaberStance(a, SaberStance.Form.STILLWATER));
            fang = builder.nextAccessor("saber/fang", a -> new SaberStance(a, SaberStance.Form.TWIN_FANG));
            halo = builder.nextAccessor("saber/halo", a -> new SaberStance(a, SaberStance.Form.TWIN_HALO));
            meridian = builder.nextAccessor("saber/meridian", a -> new SaberStance(a, SaberStance.Form.MERIDIAN));
            breaker = builder.nextAccessor("saber/breaker", a -> new FormStrike(a, Animations.LONGSWORD_AUTO1, Meridian.Cut.BREAKER));
            backhand = builder.nextAccessor("saber/backhand", a -> new FormStrike(a, Animations.TACHI_AUTO2, Meridian.Cut.BACKHAND));
            hew = builder.nextAccessor("saber/hew", a -> new FormStrike(a, Animations.TACHI_AUTO1, Meridian.Cut.HEW));
            sunder = builder.nextAccessor("saber/sunder", a -> new FormStrike(a, Animations.TACHI_AUTO3, Meridian.Cut.SUNDER));
            slope = builder.nextAccessor("saber/slope", a -> new FormStrike(a, Animations.LONGSWORD_AUTO1, Meridian.Cut.SLOPE));
            ascent = builder.nextAccessor("saber/ascent", a -> new FormStrike(a, Animations.TACHI_AUTO2, Meridian.Cut.ASCENT));
            horizon = builder.nextAccessor("saber/horizon", a -> new FormStrike(a, Animations.TACHI_AUTO1, Meridian.Cut.HORIZON));
            thrust = builder.nextAccessor("saber/thrust", a -> new FormStrike(a, Animations.LONGSWORD_AUTO2, Meridian.Cut.THRUST));
            sundown = builder.nextAccessor("saber/sundown", a -> new FormStrike(a, Animations.TACHI_AUTO3, Meridian.Cut.SUNDOWN));
            pirouette = builder.nextAccessor("saber/pirouette", a -> new FormStrike(a, Animations.TACHI_AUTO2, false, false, -1, false));
            riposte = builder.nextAccessor("saber/riposte", a -> new FormStrike(a, Animations.LONGSWORD_AUTO1, Meridian.Cut.RIPOSTE));
            // Use the same windup and keyed poses for native chains and form variants.
            sunrise = builder.nextAccessor("saber/sunrise", a -> new FormStrike(a, Animations.SWORD_AUTO1, false, false, 1, false));
            sunset = builder.nextAccessor("saber/sunset", a -> new FormStrike(a, Animations.SWORD_AUTO2, false, false, -1, false));
            arc = builder.nextAccessor("saber/arc", a -> new FormStrike(a, Animations.UCHIGATANA_AUTO2, false, false, -1, false));
            zenith = builder.nextAccessor("saber/zenith", a -> new FormStrike(a, Animations.TACHI_AUTO3, false, false, 1, true));
            cross = builder.nextAccessor("saber/cross", a -> new FormStrike(a, Animations.DAGGER_DUAL_AUTO3, false, true, 1, false));
            rising = builder.nextAccessor("saber/rising", a -> new FormStrike(a, Animations.DAGGER_DUAL_AUTO4, false, true, -1, false));
            reverse = builder.nextAccessor("saber/reverse", a -> new FormStrike(a, Animations.TACHI_AUTO1, false, false, -1, false));
            sweep = builder.nextAccessor("saber/sweep", a -> new FormStrike(a, Animations.TACHI_AUTO2, false, false, -1, false));
            flourish = builder.nextAccessor("saber/flourish", a -> new FormStrike(a, Animations.SPEAR_TWOHAND_AUTO2, false, false, 1, false));
            lance = builder.nextAccessor("saber/lance", a -> new FormStrike(a, Animations.SPEAR_TWOHAND_AUTO1, false, false, 1, false));
            orbitCut = builder.nextAccessor("saber/orbit_cut", a -> new FormStrike(a, Animations.LONGSWORD_LIECHTENAUER_AUTO1, false, false, -1, false));
            returnCut = builder.nextAccessor("saber/return_cut", a -> new FormStrike(a, Animations.LONGSWORD_LIECHTENAUER_AUTO2, false, false, 1, false));
            eclipse = builder.nextAccessor("saber/eclipse", a -> new FormStrike(a, Animations.LONGSWORD_LIECHTENAUER_AUTO3, false, false, -1, true));
            tower = builder.nextAccessor("saber/tower", a -> new FormStrike(a, Animations.GREATSWORD_AUTO2, true, false, 1, false));
            hammer = builder.nextAccessor("saber/hammer", a -> new FormStrike(a, Animations.GREATSWORD_AUTO1, true, false, 1, false));
            scythe = builder.nextAccessor("saber/scythe", a -> new FormStrike(a, Animations.TACHI_AUTO2, true, false, -1, false));
            rupture = builder.nextAccessor("saber/rupture", a -> new FormStrike(a, Animations.LONGSWORD_AUTO3, true, false, 1, true));
            draw = builder.nextAccessor("saber/draw", a -> new FormStrike(a, Animations.UCHIGATANA_AUTO1, false, false, 1, false));
            spiral = builder.nextAccessor("saber/spiral", a -> new FormStrike(a, Animations.LONGSWORD_LIECHTENAUER_AUTO2, false, false, -1, false));
            point = builder.nextAccessor("saber/point", a -> new FormStrike(a, Animations.SPEAR_TWOHAND_AUTO1, false, false, 1, true));
            cleave = builder.nextAccessor("saber/cleave", a -> new FormStrike(a, Animations.SWORD_DUAL_AUTO1, true, true, 1, false));
            rake = builder.nextAccessor("saber/rake", a -> new FormStrike(a, Animations.SWORD_DUAL_AUTO2, true, true, -1, false));
            crush = builder.nextAccessor("saber/crush", a -> new FormStrike(a, Animations.SWORD_DUAL_AUTO3, true, true, 1, true));
            flick = builder.nextAccessor("saber/flick", a -> new FormStrike(a, Animations.DAGGER_DUAL_AUTO1, false, true, 1, false));
            wheel = builder.nextAccessor("saber/wheel", a -> new FormStrike(a, Animations.DAGGER_DUAL_AUTO2, false, true, -1, false));
            FinishingCut.single = builder.nextAccessor("saber/last_light",
                    a -> new FinishingCut(a,Animations.TACHI_AUTO3,FinishingCut.Style.LAST_LIGHT));
            FinishingCut.paired = builder.nextAccessor("saber/crosscut",
                    a -> new FinishingCut(a,Animations.SWORD_DUAL_AUTO3,FinishingCut.Style.CROSSCUT));
            FinishingCut.heavy = builder.nextAccessor("saber/fault_line",
                    a -> new FinishingCut(a,Animations.GREATSWORD_AUTO2,FinishingCut.Style.FAULT_LINE));
            FinishingCut.staff = builder.nextAccessor("saber/final_orbit",
                    a -> new FinishingCut(a,Animations.SPEAR_TWOHAND_AUTO2,FinishingCut.Style.FINAL_ORBIT));
            needle = builder.nextAccessor("saber/needle", a -> new FormStrike(a, Animations.DAGGER_DUAL_AUTO4, false, true, 1, true));
            ReversalCut.clip = builder.nextAccessor("saber/reversal", ReversalCut::new);
        });
    }

    private static void presets(WeaponCapabilityPresetRegistryEvent event) {
        for (Design design : Design.values()) {
            event.getTypeEntry().put(ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID, design.id),
                    item -> forms(weapon(design, item), design, item).swingSound(design.swing.get()).hitSound(Sabers.CLASH.get())
                            .constructor(SaberWeapon::new));
        }
    }

    private static WeaponCapability.Builder forms(WeaponCapability.Builder builder, Design design, Item item) {
        if (!(item instanceof SaberItem saber) || saber.form == SaberForm.NATIVE) return builder;
        boolean heavy = saber.form == SaberForm.DOMINION;
        var style = design.oneHanded() ? ONE_HAND : TWO_HAND;
        var moves = builder.getComboAnimations().get(style);
        var dash = moves.get(moves.size() - 2);
        var air = moves.get(moves.size() - 1);
        if (saber.form == SaberForm.MERIDIAN) {
            builder.livingMotionModifier(style, LivingMotions.IDLE, meridian)
                    .livingMotionModifier(style, LivingMotions.KNEEL, meridian)
                    .livingMotionModifier(style, LivingMotions.RUN, Animations.BIPED_RUN_DUAL)
                    .newStyleCombo(style, slope, ascent, horizon, thrust, sundown, Animations.GREATSWORD_DASH, Animations.GREATSWORD_AIR_SLASH);
            // Solstice keeps its paired signature chain while a second saber occupies the support hand.
            return builder;
        }
        builder.livingMotionModifier(style, LivingMotions.IDLE, heavy ? dominion : water)
                .livingMotionModifier(style, LivingMotions.KNEEL, heavy ? dominion : water);
        if (Meridian.dominion(saber)) builder.newStyleCombo(style, breaker, backhand, hew, sunder, dash, air);
        else if (heavy) builder.newStyleCombo(style, hammer, scythe, tower, rupture, dash, air);
        else builder.newStyleCombo(style, draw, spiral, reverse, arc, point, dash, air);
        if (design.oneHanded()) {
            builder.livingMotionModifier(TWO_HAND, LivingMotions.IDLE, heavy ? fang : halo);
            if (heavy) builder.newStyleCombo(TWO_HAND, cleave, rake, cross, crush,
                    Animations.SWORD_DUAL_DASH, Animations.SWORD_DUAL_AIR_SLASH);
            else builder.newStyleCombo(TWO_HAND, flick, wheel, cross, rake, needle,
                    Animations.DAGGER_DUAL_DASH, Animations.DAGGER_DUAL_AIR_SLASH);
        }
        return builder;
    }

    // Parrying has no advanced guard animation for vanilla spears or greatswords.
    private static final class SaberWeapon extends WeaponCapability {
        SaberWeapon(CapabilityItem.Builder builder) { super(builder); }

        @Override
        public AnimationAccessor<? extends StaticAnimation> getGuardMotion(GuardSkill skill, GuardSkill.BlockType type,
                                                                          PlayerPatch<?> patch) {
            if (skill instanceof ParryingSkill && type == GuardSkill.BlockType.ADVANCED_GUARD) {
                if (getWeaponCategory() == WeaponCategories.GREATSWORD) return Animations.LONGSWORD_GUARD_ACTIVE_HIT1;
                if (getWeaponCategory() == WeaponCategories.SPEAR) return Animations.LONGSWORD_GUARD_ACTIVE_HIT2;
            }
            return super.getGuardMotion(skill, type, patch);
        }
    }

    // Epic Fight reserves the last two entries in each combo for dash and aerial attacks.
    private static WeaponCapability.Builder weapon(Design design, Item item) {
        return switch (design) {
            case SOLSTICE, DARKSABER -> ((WeaponCapability.Builder) WeaponCapabilityPresets.SWORD.apply(item))
                    .collider(new MultiOBBCollider(4, .21, .24, .78, 0, 0, -.89))
                    .reach(.62f)
                    .newStyleCombo(ONE_HAND, sunrise, sunset, draw, arc, zenith, Animations.SWORD_DASH, Animations.SWORD_AIR_SLASH)
                    .newStyleCombo(TWO_HAND, cleave, rake, cross, rising, crush,
                            Animations.SWORD_DUAL_DASH, Animations.SWORD_DUAL_AIR_SLASH)
                    .innateSkill(ONE_HAND, stack -> EpicFightSkills.RUSHING_TEMPO)
                    .livingMotionModifier(ONE_HAND, LivingMotions.IDLE, duelist)
                    .livingMotionModifier(ONE_HAND, LivingMotions.KNEEL, duelist)
                    .livingMotionModifier(ONE_HAND, LivingMotions.RUN, Animations.BIPED_RUN_DUAL)
                    .livingMotionModifier(TWO_HAND, LivingMotions.IDLE, paired);
            case CINDERWAKE -> ((WeaponCapability.Builder) WeaponCapabilityPresets.GREATSWORD.apply(item))
                    .collider(new MultiOBBCollider(5, .32, .32, .94, 0, 0, -1.02))
                    .reach(1.05f)
                    .newStyleCombo(TWO_HAND, hammer, tower, reverse, cinderThrust, cinderEnd,
                            Animations.GREATSWORD_DASH, Animations.GREATSWORD_AIR_SLASH)
                    .livingMotionModifier(TWO_HAND, LivingMotions.IDLE, highGuard)
                    .livingMotionModifier(TWO_HAND, LivingMotions.KNEEL, Animations.BIPED_HOLD_LONGSWORD);
            case VESPER -> ((WeaponCapability.Builder) WeaponCapabilityPresets.SPEAR.apply(item))
                    .styleProvider(patch -> TWO_HAND)
                    .collider(new MultiOBBCollider(6, .22, .25, 1.57, 0, 0, -.14))
                    .reach(.85f)
                    .newStyleCombo(TWO_HAND, lance, sweep, flourish, orbitCut, returnCut, eclipse,
                            Animations.SPEAR_DASH, Animations.SPEAR_TWOHAND_AIR_SLASH)
                    .livingMotionModifier(TWO_HAND, LivingMotions.IDLE, orbit)
                    .livingMotionModifier(TWO_HAND, LivingMotions.KNEEL, Animations.BIPED_HOLD_SPEAR);
        };
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        if (patch == null) return;
        // A cut straight out of a guarded catch has its own motion. Anything else goes to the ordinary chain.
        patch.getEventListener().addEventListener(EventType.BASIC_ATTACK_EVENT, GUARD_FEEDBACK, attack -> {
            var foe = com.pinnacle.pop.combat.BladeDuel.riposteTarget(player);
            if (foe == null || !player.onGround() || player.isPassenger() || player.distanceToSqr(foe) > 14
                    || !(player.getMainHandItem().getItem() instanceof SaberItem saber)) return;
            patch.playAnimationSynchronized(saber.design == Design.VESPER ? returnCut
                    : SaberItem.lit(player.getOffhandItem()) ? cross : riposte, 0);
            attack.setCanceled(true);
        });
        // Priority -1 observes the result even after Epic Fight's guard cancels the attack.
        patch.getEventListener().addEventListener(EventType.TAKE_DAMAGE_EVENT_ATTACK, GUARD_FEEDBACK, attack -> {
            if (attack.getResult() != AttackResult.ResultType.BLOCKED
                    || !SaberItem.lit(player.getMainHandItem()) || !(player.getMainHandItem().getItem() instanceof SaberItem saber)) return;
            if (com.pinnacle.pop.combat.BladeDuel.guarded(player, attack.getDamageSource(), attack.isParried())) {
                if (attack.isParried()) parry(player, saber);
                return;
            }
            var forward = player.getLookAngle();
            var contact = player.getEyePosition().add(forward.scale(.82)).add(0, -.34, 0);
            Fx.send(player.serverLevel(), contact, 48, FxKind.SABER_GUARD, saber.design.ordinal(),
                    contact.x, contact.y, contact.z, forward.x, forward.y, forward.z, attack.isParried() ? 1 : 0,
                    SaberStyle.read(player.getMainHandItem()).packed(), player.getId());
            Fx.soundVar(player.serverLevel(), contact, Sabers.CLASH.get(), .7f, attack.isParried() ? 1.48f : .92f);
            if (attack.isParried()) parry(player, saber);
        }, -1);
    }

    public static int guardPressure(net.minecraft.world.damagesource.DamageSource source) {
        return source instanceof EpicFightDamageSource damage && damage.getAnimation() != null
                && damage.getAnimation().get() instanceof FormStrike strike ? strike.guardPressure() : 0;
    }

    public static boolean canGuard(ServerPlayer player) {
        var patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        return patch != null && patch.getHoldingSkill() == null && !SaberClash.locked(player)
                && !patch.getEntityState().inaction() && !patch.getEntityState().hurt();
    }

    public static boolean mobile(ServerPlayer player) {
        if (SaberClash.locked(player)) return false;
        var patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        return patch != null && !patch.getEntityState().inaction() && !patch.getEntityState().hurt();
    }

    public static void kick(ServerPlayer player, boolean right) {
        var patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        if (patch != null && patch.isEpicFightMode()) patch.playAnimationSynchronized(right ? kickRight : kickLeft, 0);
    }

    public static void rift(ServerPlayer player, SaberForm form) {
        var patch = EpicFightCapabilities.getEntityPatch(player, ServerPlayerPatch.class);
        patch.playAnimationSynchronized(switch (form) {
            case DOMINION -> rupture;
            case STILLWATER -> spiral;
            case MERIDIAN -> sundown;
            case NATIVE -> scythe;
        }, 0);
    }

    public static void parry(ServerPlayer player, SaberItem saber) {
        Momentum.parry(player);
        Compat.restoreStamina(player, .15f);
        if (saber.form == SaberForm.STILLWATER)
            player.getPersistentData().putLong(COUNTER, player.level().getGameTime());
    }

    private static void hit(LivingDamageEvent event) {
        if (event.getAmount() <= 0) return;
        if (event.getEntity() instanceof ServerPlayer victim) SaberFlow.hurt(victim);
        if (!(event.getSource() instanceof EpicFightDamageSource source)) return;
        rewardStrike(event, source);
        // Leave room to answer a heavy opener even without armor. Apply this after form and
        // Vault bonuses, only to actual melee animations against a player with a live blade.
        if (event.getAmount() > 4 && event.getEntity() instanceof ServerPlayer defender
                && SaberItem.lit(defender.getMainHandItem()) && source.getAnimation() != null
                && source.getAnimation().get() instanceof AttackAnimation clip && !(clip instanceof FinishingCut)
                && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
                && (attacker instanceof ServerPlayer || attacker instanceof SaberDuelist)
                && SaberItem.lit(attacker.getMainHandItem())) {
            event.setAmount(com.pinnacle.pop.combat.BladeDuel.limit(event.getAmount()));
        }
    }

    private static void rewardStrike(LivingDamageEvent event, EpicFightDamageSource source) {
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getEntity() instanceof ServerPlayer player)
                || source.getUsedItem() == null || !SaberItem.lit(source.getUsedItem()) || !(source.getUsedItem().getItem() instanceof SaberItem saber)) return;

        var animation = source.getAnimation();
        if (animation != null && animation.get() instanceof MartialStrike strike) {
            strike.hit(player,event);
            return;
        }
        var lead = player.getMainHandItem().getItem() instanceof SaberItem main ? main.form : SaberForm.NATIVE;
        var data = player.getPersistentData();
        boolean counter = false;
        if (lead == SaberForm.STILLWATER && data.contains(COUNTER)) {
            long elapsed = player.level().getGameTime() - data.getLong(COUNTER);
            data.remove(COUNTER);
            counter = elapsed >= 0 && elapsed <= 25;
            if (counter) event.setAmount(event.getAmount() * 1.55f);
        }
        boolean finishing = animation != null && animation.get() instanceof FinishingCut;
        if (finishing) {
            event.setAmount(event.getAmount() * (event.getEntity() instanceof ServerPlayer ? 1.6f : 2.15f));
            com.pinnacle.pop.combat.BladeLock.impact(player,com.pinnacle.pop.combat.BladeLock.REBOUND);
            Fx.soundVar(player.serverLevel(),event.getEntity().position(),
                    com.pinnacle.pop.registry.ForceSounds.SUNDER.get(),.85f,saber.design.pitch);
        }
        if (animation == powerCut) event.setAmount(event.getAmount() * 1.38f);
        boolean end = finishing || animation == powerCut || animation == cinderEnd || animation == sunder || animation == sundown || animation == zenith || animation == eclipse || animation == rupture || animation == point || animation == crush || animation == needle || switch (saber.design) {
            case SOLSTICE, DARKSABER -> animation == Animations.TACHI_AUTO3 || animation == Animations.SWORD_DUAL_AUTO3;
            case CINDERWAKE -> animation == Animations.LONGSWORD_AUTO3;
            case VESPER -> animation == Animations.LONGSWORD_LIECHTENAUER_AUTO3;
        };
        boolean reversal = animation == ReversalCut.clip;
        boolean vault = Momentum.strike(player, end || reversal);
        if (vault) {
            event.setAmount(event.getAmount() * 1.65f);
            Compat.restoreStamina(player, .22f);
            Fx.impact(player.serverLevel(), event.getEntity().position(), 20, .17f, 5, .04f);
            Fx.soundVar(player.serverLevel(), player.position(), Sabers.SURGE.get(), .95f, 1.38f);
        }
        if (end && lead == SaberForm.DOMINION)
            Compat.stun(event.getEntity(), Compat.Stun.KNOCKDOWN, .7f);
        if (reversal) ReversalCut.hit(player, event.getEntity());
        else Sabers.impact(player.serverLevel(), saber.design, SaberStyle.read(source.getUsedItem()), player, event.getEntity(), end || counter || vault, finishing);
        if (counter) Fx.soundVar(player.serverLevel(), event.getEntity().position(), Sabers.RICOCHET.get(), .76f, 1.25f);
        if (end) {
            Fx.soundVar(player.serverLevel(), event.getEntity().position(), Sabers.SURGE.get(), .85f, saber.design.pitch);
            Compat.restoreStamina(player, .12f);
        }
    }

    private SaberCombat() {}
}
