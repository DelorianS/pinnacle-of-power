package com.pinnacle.pop.bounty;

import com.pinnacle.pop.helmet.HelmetPresets.Preset;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.Helmets;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.registry.SpaceRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

import static com.pinnacle.pop.item.SaberTuning.Dial.*;

/** Build a fresh stack for both the client preview and the server's actual handover. */
public final class BountyGear {
    private BountyGear() {}

    public static ItemStack reward(Contract job) {
        return switch (job) {
            case VALE, KOR -> new ItemStack(SpaceRegistry.NUTRITION_BAR.get(),3);
            case VESS, PAX, RENN, NEK -> new ItemStack(SpaceRegistry.CHIP.get(),2);
            case REED, URO, IRIS -> new ItemStack(Arsenal.WESTAR34_BLASTER.get());
            case SIV, RIK, JOR -> new ItemStack(Arsenal.DL44_BLASTER.get());
            case ORUN, LIO, TEK -> new ItemStack(Arsenal.JT12_JETPACK.get());
            case YEN, VORA, BRAK -> new ItemStack(Arsenal.DLT19X_SNIPER.get());
            case TALA -> {
                var helm=helmet(Preset.CYBER_VISOR,"Veil of the Spire");
                helm.enchant(Enchantments.PROJECTILE_PROTECTION,4);
                yield helm;
            }
            case TEL -> {
                var rifle=named(new ItemStack(Arsenal.DLT19X_SNIPER.get()),"Redline");
                rifle.getOrCreateTag().putBoolean("PopRedline",true);
                yield rifle;
            }
            case GOR -> {
                var helm=helmet(Preset.MANDALORIAN,"Rim Warden");
                helm.enchant(Enchantments.ALL_DAMAGE_PROTECTION,4);
                yield helm;
            }
            case ODAN -> {
                var pack=named(new ItemStack(Arsenal.Z6_JETPACK.get()),"Stormwake");
                pack.enchant(Enchantments.BLAST_PROTECTION,4);
                pack.enchant(Enchantments.UNBREAKING,3);
                yield pack;
            }
            case SAI -> {
                var blade=new ItemStack(Sabers.Design.SOLSTICE.variant(SaberForm.STILLWATER).get());
                new SaberStyle(1,3,1,1).with(BANDS,5).with(ACCENT,44).with(TONE,160)
                        .with(RED,46).with(GREEN,255).with(BLUE,192).apply(blade);
                blade.enchant(Enchantments.KNOCKBACK,2);
                yield named(blade,"Still Tide");
            }
            case KIVA -> {
                var blade=new ItemStack(Sabers.Design.VESPER.variant(SaberForm.DOMINION).get());
                new SaberStyle(5,2,3,3).with(CROWN,2).with(ACCENT,12).with(TONE,-235)
                        .with(RED,255).with(GREEN,60).with(BLUE,24).apply(blade);
                blade.enchant(Enchantments.FIRE_ASPECT,2);
                yield named(blade,"Ember Oath");
            }
        };
    }

    private static ItemStack helmet(Preset preset,String name) {
        var helm=new ItemStack(Helmets.CUSTOM_HELMET.get());
        preset.design().apply(helm);
        helm.enchant(Enchantments.UNBREAKING,3);
        return named(helm,name);
    }

    private static ItemStack named(ItemStack stack,String name) {
        return stack.setHoverName(Component.literal(name).withStyle(ChatFormatting.GOLD));
    }

    public static Component description(Contract job) {
        var stack=reward(job);
        return stack.getCount()==1 ? stack.getHoverName() :
                Component.literal(stack.getCount()+" × ").append(stack.getHoverName());
    }
}
