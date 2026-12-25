package com.pinnacle.pop.item;

import com.pinnacle.pop.quest.WeaponCache;
import com.pinnacle.pop.story.FieldTraining;
import com.pinnacle.pop.combat.BlasterHandling;
import net.minecraft.server.level.ServerPlayer;
import com.pinnacle.pop.entity.PlasmaBolt;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

import net.minecraft.sounds.SoundEvent;
import java.util.List;
import java.util.function.Supplier;

public final class BlasterItem extends Item {
    public enum Profile {
        KESTREL(false, false, false, false, 10, 24, 10, 9f, 2.25f, .08f, 0f, PlasmaBolt.RED, () -> Arsenal.PULSE.get()),
        AURORA(true, true, false, false, 12, 29, 12, 8f, 2.25f, .08f, 0f, PlasmaBolt.GREEN, () -> Arsenal.LANCE.get()),
        E11(false, true, false, false, 7, 17, 7, 10f, 2.55f, .10f, .12f, PlasmaBolt.RED, () -> Arsenal.E11_SHOT.get()),
        DL44(false, false, false, false, 13, 28, 13, 15f, 2.65f, .04f, .48f, 0xFF2818, () -> Arsenal.DL44_SHOT.get()),
        WESTAR34(false, false, false, false, 6, 12, 6, 8.5f, 2.75f, .06f, .10f, 0x38C8FF, () -> Arsenal.WESTAR34_SHOT.get()),
        DUAL_WESTAR34(false, false, true, false, 4, 9, 4, 8.0f, 2.80f, .07f, .10f, 0x38C8FF, () -> Arsenal.WESTAR34_SHOT.get()),
        DLT19X(false, true, false, true, 26, 34, 26, 22f, 4.6f, .004f, .55f, 0xFF2E14, () -> Arsenal.DLT19X_SHOT.get()),
        LAST_WORD(false, false, false, false, 12, 30, 12, 13f, 3f, .025f, .3f, 0xFFB437, () -> Arsenal.DL44_SHOT.get());

        public final boolean charged, twoHanded, dual, sniper;
        public final int cadence, heatPerShot, cooldown, color;
        public final float damage, speed, spread, knockback;
        private final Supplier<SoundEvent> sound;

        Profile(boolean charged, boolean twoHanded, boolean dual, boolean sniper, int cadence, int heatPerShot, int cooldown,
                float damage, float speed, float spread, float knockback, int color, Supplier<SoundEvent> sound) {
            this.charged = charged;
            this.twoHanded = twoHanded;
            this.dual = dual;
            this.sniper = sniper;
            this.cadence = cadence;
            this.heatPerShot = heatPerShot;
            this.cooldown = cooldown;
            this.damage = damage;
            this.speed = speed;
            this.spread = spread;
            this.knockback = knockback;
            this.color = color;
            this.sound = sound;
        }
    }

    public final Profile profile;
    public final boolean charged;
    public final boolean twoHanded;
    public final boolean dual;
    public final boolean sniper;
    private static final String COOL = "PopCoolAt";
    public static final String DUAL_HAND_TAG = "PopDualHand";

    public BlasterItem(boolean charged) {
        this(charged ? Profile.AURORA : Profile.KESTREL);
    }

    public BlasterItem(Profile profile) {
        super(profile==Profile.LAST_WORD ? new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()
                : new Properties().stacksTo(1).rarity(Rarity.RARE));
        this.profile = profile;
        this.charged = profile.charged;
        this.twoHanded = profile.twoHanded;
        this.dual = profile.dual;
        this.sniper = profile.sniper;
    }

    /** True when wielding a paired dual-blaster item or two one-handed non-charged blasters akimbo. */
    public static boolean isDualWielding(Player p) {
        if (p == null) return false;
        ItemStack main = p.getMainHandItem();
        ItemStack off = p.getOffhandItem();
        if (main.getItem() instanceof BlasterItem m && m.dual && off.isEmpty()) return true;
        return main.getItem() instanceof BlasterItem m && !m.twoHanded && !m.charged && !m.dual
                && off.getItem() instanceof BlasterItem o && !o.twoHanded && !o.charged && !o.dual;
    }

    private static final String VENT="PopVentUntil", LENGTH="PopVentLength", TRIED="PopVentTried";

    public static ItemStack venting(Player p) {
        if (ventLeft(p.getMainHandItem(),p.level())>0) return p.getMainHandItem();
        if (isDualWielding(p) && ventLeft(p.getOffhandItem(),p.level())>0) return p.getOffhandItem();
        return ItemStack.EMPTY;
    }

    private static int ventLeft(ItemStack stack,Level level) {
        return stack.getItem() instanceof BlasterItem && stack.hasTag()
                ? (int)Math.max(0,stack.getTag().getLong(VENT)-level.getGameTime()) : 0;
    }

    public static int ventAge(ItemStack stack,Level level) {
        return Math.max(0,ventLength(stack)-ventLeft(stack,level));
    }
    public static boolean tried(ItemStack stack) { return stack.getTag().getBoolean(TRIED); }
    public static int ventLength(ItemStack stack) { return stack.getTag().getInt(LENGTH)==26?26:44; }
    public static int windowStart(ItemStack stack) { return ventLength(stack)/2-3; }
    public static final int WINDOW=7;

    private static void beginVent(Player p,ItemStack stack,int ticks) {
        var tag=stack.getOrCreateTag();
        tag.putLong(VENT,p.level().getGameTime()+ticks);
        tag.putInt(LENGTH,ticks);
        tag.remove(TRIED);
        p.getCooldowns().addCooldown(stack.getItem(),ticks);
        Fx.sound((ServerLevel)p.level(),p.position(),Arsenal.VENT.get(),.83f,ticks==44?1:1.25f);
        p.stopUsingItem();
    }

    public static void vent(ServerPlayer p) {
        var main=p.getMainHandItem();
        if (!(main.getItem() instanceof BlasterItem)) return;
        var active=venting(p);
        if (active.isEmpty()) {
            if (p.isUsingItem()) return;
            var hotter=isDualWielding(p) && heat(p.getOffhandItem(),p.level())>heat(main,p.level())?p.getOffhandItem():main;
            if (heat(hotter,p.level())>=35 && !p.getCooldowns().isOnCooldown(hotter.getItem()))
                beginVent(p,hotter,26);
            return;
        }
        if (tried(active)) return;
        var tag=active.getOrCreateTag();
        tag.putBoolean(TRIED,true);
        int timing=ventAge(active,p.level())-windowStart(active);
        if (timing>=0 && timing<WINDOW) {
            tag.remove(VENT);
            tag.remove(LENGTH);
            tag.remove(TRIED);
            tag.remove(COOL);
            tag.remove("PopSteadyAt");
            p.getCooldowns().removeCooldown(active.getItem());
            p.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                    net.minecraft.sounds.SoundSource.PLAYERS,.8f,1.8f);
        } else {
            p.playNotifySound(net.minecraft.sounds.SoundEvents.DISPENSER_FAIL,
                    net.minecraft.sounds.SoundSource.PLAYERS,.65f,.7f);
        }
    }

    public static int heat(ItemStack item, Level level) {
        if (item.hasTag() && item.getTag().contains(LENGTH) && ventLeft(item,level)==0) return 0;
        return item.hasTag() ? (int) Math.min(100, Math.max(0, item.getTag().getLong(COOL) - level.getGameTime())) : 0;
    }

    public static float charge(int ticks) { return Math.min(1, ticks / 22f); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        // The sniper scopes with use and fires with attack, even while it recovers or vents.
        if (sniper && hand == InteractionHand.MAIN_HAND) {
            if (level.isClientSide) net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.pinnacle.pop.client.WeaponMotion.scopeUsed());
            return InteractionResultHolder.consume(stack);
        }
        if (p.getCooldowns().isOnCooldown(this) || !venting(p).isEmpty() || ventLeft(stack,level)>0) return InteractionResultHolder.fail(stack);
        // When akimbo dual-wielding, let mainhand own the alternating firing loop cleanly.
        if (hand == InteractionHand.OFF_HAND && isDualWielding(p)) {
            return InteractionResultHolder.pass(stack);
        }
        p.startUsingItem(hand);
        if (level instanceof ServerLevel server) {
            if (charged) Fx.sound(server, p.position(), Arsenal.CHARGE.get(), .6f, 1);
            else fire(p, stack, 0);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remaining) {
        if (!charged && !level.isClientSide && living instanceof Player p) {
            boolean dualActive = isDualWielding(p);
            int cadence = dualActive ? Math.min(4, profile.cadence) : profile.cadence;
            int elapsed = getUseDuration(stack) - remaining;
            if (elapsed > 0 && elapsed % cadence == 0 && !p.getCooldowns().isOnCooldown(this)) {
                fire(p, stack, 0);
            }
        }
    }

    @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        int ticks = getUseDuration(stack) - remaining;
        if (charged && ticks >= 4 && !level.isClientSide && user instanceof Player p && !p.getCooldowns().isOnCooldown(this))
            fire(p, stack, charge(ticks));
    }

    /** Attack-button shot for a sniper in the main hand. The server rechecks readiness. */
    public static void snipe(ServerPlayer p) {
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof BlasterItem gun) || !gun.sniper || p.getCooldowns().isOnCooldown(gun)
                || ventLeft(stack, p.level()) > 0 || !venting(p).isEmpty()) return;
        gun.fire(p, stack, 0);
    }

    private void fire(Player p, ItemStack stack, float power) {
        ServerLevel level = (ServerLevel) p.level();
        boolean dualActive = isDualWielding(p);
        int handSide;
        ItemStack targetStack = stack;
        Profile shotProfile = profile;
        float pitchBias = 1.0f;

        if (dualActive) {
            int handIndex = stack.getOrCreateTag().getByte(DUAL_HAND_TAG) & 1;
            handSide = handIndex == 0 ? 1 : -1;
            stack.getOrCreateTag().putByte(DUAL_HAND_TAG, (byte) (handIndex ^ 1));
            pitchBias = handSide > 0 ? 1.01f : 0.96f;
            if (!dual) {
                targetStack = handSide > 0 ? p.getMainHandItem() : p.getOffhandItem();
                if (targetStack.getItem() instanceof BlasterItem b) {
                    shotProfile = b.profile;
                }
            }
        } else {
            handSide = (p.getOffhandItem() == stack && !(p.getMainHandItem().getItem() instanceof BlasterItem)) ? -1 : 1;
        }

        float boltPower = shotProfile.sniper ? 0.45f : power;
        boolean redline=shotProfile.sniper && isRedline(targetStack) && p.isShiftKeyDown();
        if (!(p instanceof ServerPlayer shooter) || !venting(p).isEmpty()) return;
        var aim=BlasterHandling.shot(shooter,stack,shotProfile,dualActive);
        var cache=WeaponCache.read(targetStack);
        int draw=cache==WeaponCache.RUNNER && heat(targetStack,level)==0 ? 4 : 0;
        var bolt=PlasmaBolt.fire(p, aim, boltPower, redline ? 0xFF9831 : shotProfile.color,
                shotProfile.damage+draw+(redline ? 6 : 0)+(shotProfile.charged?21*power:0),
                shotProfile.speed+(shotProfile.charged?.9f*power:0), 0, shotProfile.sound.get(), shotProfile.knockback,
                handSide, pitchBias);
        if (shotProfile==Profile.LAST_WORD && p.isShiftKeyDown()) bolt.armRicochet();

        if (cache==WeaponCache.LANCE && power>=1) bolt.armRicochet();
        if (cache==WeaponCache.SCOPE && BlasterHandling.scoped(shooter)) bolt.markLongShot(p.position());

        int heat = Math.min(100, heat(targetStack, level) - (cache==WeaponCache.RIFLE ? 3 : 0)
                + (redline ? 12 : 0) + (shotProfile.charged ? 29 + Math.round(26 * power) : shotProfile.heatPerShot) - FieldTraining.COOLING.rank(p));
        targetStack.getOrCreateTag().remove(LENGTH);
        targetStack.getOrCreateTag().putLong(COOL, level.getGameTime() + heat);
        boolean vent = heat >= 100;
        int cadence = dualActive ? Math.min(4, profile.cadence) : profile.cooldown;
        if (vent) {
            beginVent(p,targetStack,44);
            return;
        }
        int cdTicks = dualActive ? Math.max(1, cadence - 1) : shotProfile.cooldown;
        p.getCooldowns().addCooldown(this, cdTicks);
        if (dualActive && targetStack.getItem() != this) {
            p.getCooldowns().addCooldown(targetStack.getItem(), cdTicks);
        }
    }

    @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
            @Override public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(LivingEntity entity,
                    net.minecraft.world.InteractionHand hand, ItemStack stack) {
                return com.pinnacle.pop.client.VanillaWeaponPose.pose(entity,hand,stack);
            }
        });
    }

    @Override public int getUseDuration(ItemStack stack) { return 72000; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.NONE; }
    @Override public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !after.is(this);
    }

    private static boolean isRedline(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean("PopRedline");
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> text, TooltipFlag flag) {
        if (isRedline(stack)) text.add(Component.literal("Crouch to overcharge   +6 damage   +12 heat").withStyle(ChatFormatting.GOLD));
        text.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.AQUA));
        text.add(Component.translatable("tooltip.pinnacleofpower.aim", Component.keybind("key.pinnacleofpower.guard"))
                .withStyle(ChatFormatting.GRAY));
        text.add(Component.translatable("tooltip.pinnacleofpower.heat", Component.keybind("key.pinnacleofpower.precision")).withStyle(ChatFormatting.GOLD));
    }
}
