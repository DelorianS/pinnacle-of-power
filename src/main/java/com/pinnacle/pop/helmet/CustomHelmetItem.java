package com.pinnacle.pop.helmet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pinnacle.pop.client.ClientEvents;
import com.pinnacle.pop.client.helmet.HelmetRenderer;
import com.pinnacle.pop.client.helmet.HelmetWorkshopScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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

/** Fully sculptable, non-cubed custom 3D helmet worn on the head and edited in the Helmet Forge. */
public final class CustomHelmetItem extends ArmorItem {
    public static final ArmorMaterial MATERIAL = new ArmorMaterial() {
        @Override public int getDurabilityForType(Type type) { return 407; }
        @Override public int getDefenseForType(Type type) { return 3; }
        @Override public int getEnchantmentValue() { return 15; }
        @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(Items.IRON_INGOT); }
        @Override public String getName() { return "pinnacleofpower:custom_helmet"; }
        @Override public float getToughness() { return 2.0f; }
        @Override public float getKnockbackResistance() { return 0.05f; }
    };

    public CustomHelmetItem() {
        super(MATERIAL, Type.HELMET, new Properties().fireResistant().rarity(Rarity.EPIC));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HelmetWorkshopScreen.openForHand(hand));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, hand);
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
                return HelmetRenderer.instance();
            }
        });
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("law.pinnacleofpower.cover").withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
        HelmetDesign design = HelmetDesign.read(stack);
        int finish = design.get(HelmetDesign.ShellDial.FINISH);
        lines.add(Component.translatable("helmet.pinnacleofpower.tooltip.finish",
                        Component.translatable("helmet.pinnacleofpower.finish." + finish),
                        design.parts().size())
                .withStyle(ChatFormatting.GRAY));
        if (level != null && level.isClientSide) {
            lines.add(Component.translatable("tooltip.pinnacleofpower.helmet_forge",
                    ClientEvents.WORKSHOP.getTranslatedKeyMessage()).withStyle(ChatFormatting.AQUA));
        }
    }

    private static final class EmptyArmorModel extends Model {
        static final EmptyArmorModel INSTANCE = new EmptyArmorModel();

        private EmptyArmorModel() {
            super(RenderType::entityCutoutNoCull);
        }

        @Override
        public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
            // Rendered exclusively by HelmetLayer and HelmetRenderer as a sculpted 3D mesh.
        }
    }
}
