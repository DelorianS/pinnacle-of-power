package com.pinnacle.pop.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/**
 * Mandalorian back-mounted jetpack (Jango Fett's silver/cobalt JT-12 or classic Z-6) with twin thrusters,
 * hover stabilization, and an articulated dorsal concussion missile launcher.
 */
public final class JetpackItem extends ArmorItem {
    public enum Variant {
        JT12("jt12_jetpack", 220, 0.088f, 0.62f, 0.095f, 0.78f, 160, 18f, 4.8f,
                0xC6CDD6, 0x25539B, 0xD8A844, 0x262C36, 0x1E4B8F),
        Z6("z6_jetpack", 300, 0.082f, 0.58f, 0.085f, 0.74f, 180, 22f, 5.5f,
                0x4A6B52, 0x9B352D, 0xDFB145, 0x292E33, 0xD9A93E);

        public final String id;
        public final int maxFuel;
        public final float thrustAccel;
        public final float maxRise;
        public final float horizAccel;
        public final float maxHoriz;
        public final int missileCooldown;
        public final float missileDamage;
        public final float missileRadius;
        public final int primary, secondary, accent, dark, warhead;

        Variant(String id, int maxFuel, float thrustAccel, float maxRise, float horizAccel, float maxHoriz,
                int missileCooldown, float missileDamage, float missileRadius,
                int primary, int secondary, int accent, int dark, int warhead) {
            this.id = id;
            this.maxFuel = maxFuel;
            this.thrustAccel = thrustAccel;
            this.maxRise = maxRise;
            this.horizAccel = horizAccel;
            this.maxHoriz = maxHoriz;
            this.missileCooldown = missileCooldown;
            this.missileDamage = missileDamage;
            this.missileRadius = missileRadius;
            this.primary = primary;
            this.secondary = secondary;
            this.accent = accent;
            this.dark = dark;
            this.warhead = warhead;
        }

        public static Variant byOrdinal(int ord) {
            Variant[] vals = values();
            return vals[Mth.clamp(ord, 0, vals.length - 1)];
        }
    }

    public static final ArmorMaterial BESKAR_MATERIAL = new ArmorMaterial() {
        @Override public int getDurabilityForType(Type type) { return 592; }
        @Override public int getDefenseForType(Type type) { return 8; }
        @Override public int getEnchantmentValue() { return 15; }
        @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(Items.IRON_INGOT); }
        @Override public String getName() { return "pinnacleofpower:jetpack"; }
        @Override public float getToughness() { return 2.5f; }
        @Override public float getKnockbackResistance() { return 0.1f; }
    };

    private static final String TAG_FUEL = "JetpackFuel";
    private static final String TAG_MISSILE_CD = "JetpackMissileCd";

    public final Variant variant;

    public JetpackItem(Variant variant) {
        super(BESKAR_MATERIAL, Type.CHESTPLATE, new Properties().fireResistant().rarity(Rarity.EPIC));
        this.variant = variant;
    }

    public static int getFuel(ItemStack stack) {
        if (!(stack.getItem() instanceof JetpackItem jp)) return 0;
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TAG_FUEL)) return jp.variant.maxFuel;
        return Mth.clamp(tag.getInt(TAG_FUEL), 0, jp.variant.maxFuel);
    }

    public static void setFuel(ItemStack stack, int fuel) {
        if (!(stack.getItem() instanceof JetpackItem jp)) return;
        stack.getOrCreateTag().putInt(TAG_FUEL, Mth.clamp(fuel, 0, jp.variant.maxFuel));
    }

    public static int getMissileCd(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : Math.max(0, tag.getInt(TAG_MISSILE_CD));
    }

    public static void setMissileCd(ItemStack stack, int cd) {
        stack.getOrCreateTag().putInt(TAG_MISSILE_CD, Math.max(0, cd));
    }

    @Nullable
    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return "pinnacleofpower:textures/models/armor/empty.png";
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public Model getGenericArmorModel(LivingEntity living, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return EmptyArmorModel.INSTANCE;
            }

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return com.pinnacle.pop.client.jetpack.JetpackRenderer.instance();
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        int fuel = getFuel(stack);
        int cd = getMissileCd(stack);
        lines.add(Component.translatable("tooltip.pinnacleofpower.jetpack.stats",
                fuel, variant.maxFuel,
                cd == 0 ? Component.translatable("hud.pinnacleofpower.jetpack.ready")
                        : Component.literal(String.format("%.1fs", cd / 20.0f)))
                .withStyle(ChatFormatting.GRAY));
        if (level != null && level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                lines.add(Component.translatable("tooltip.pinnacleofpower.jetpack.controls",
                        com.pinnacle.pop.client.jetpack.JetpackClient.HOVER.getTranslatedKeyMessage(),
                        com.pinnacle.pop.client.jetpack.JetpackClient.MISSILE.getTranslatedKeyMessage())
                        .withStyle(ChatFormatting.AQUA));
            });
        }
    }

    private static final class EmptyArmorModel extends Model {
        static final EmptyArmorModel INSTANCE = new EmptyArmorModel();

        private EmptyArmorModel() {
            super(RenderType::entityCutoutNoCull);
        }

        @Override
        public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
            // Rendered cleanly in 3D by JetpackLayer and JetpackRenderer.
        }
    }
}
