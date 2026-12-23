package com.pinnacle.pop.mmo;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.item.SaberForm;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("pinnacleofpower")
@PrefixGameTestTemplate(false)
public class SaberLevelTests {
    @GameTest(template="arena")
    public static void mastery(GameTestHelper h) {
        var world=h.getLevel();
        for (var design:Design.values()) {
            double low=Double.MAX_VALUE, high=0;
            for (var form:SaberForm.values()) {
                var p=new ServerPlayer(world.getServer(),world,new GameProfile(UUID.randomUUID(),"Apprentice"));
                var blade=new ItemStack(design.variant(form).get());
                p.setItemInHand(InteractionHand.MAIN_HAND,blade);
                p.getAttributes().addTransientAttributeModifiers(blade.getAttributeModifiers(EquipmentSlot.MAINHAND));
                var speed=p.getAttribute(Attributes.ATTACK_SPEED);
                double base=speed.getValue(), dps=base*p.getAttributeValue(Attributes.ATTACK_DAMAGE);
                low=Math.min(low,dps);
                high=Math.max(high,dps);
                int xp=0;
                for (int level=1;level<=50;level++) {
                    PowerData.root(p).putInt(GalacticLevel.KEY,xp);
                    SaberMastery.refresh(p);
                    SaberMastery.refresh(p);
                    double expected=base*(1+.04*(level/10));
                    h.assertTrue(Math.abs(speed.getValue()-expected)<.00001,"Speed at "+level+" for "+design+" "+form);
                    xp+=GalacticLevel.at(xp).required();
                }
                p.setItemInHand(InteractionHand.OFF_HAND,blade.copy());
                SaberMastery.refresh(p);
                h.assertTrue(Math.abs(speed.getValue()-base*1.2)<.00001,"Dual wield cannot double mastery");
                SaberItem.toggle(p);
                SaberMastery.refresh(p);
                h.assertTrue(speed.getValue()==base,"Ignition off removes mastery");
                SaberItem.toggle(p);
                SaberMastery.refresh(p);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));
                SaberMastery.refresh(p);
                h.assertTrue(speed.getValue()==base,"No bonus for other weapons or offhand only");
            }
            h.assertTrue(high/low<1.04,"Comparable sustained output for "+design);
        }
        h.succeed();
    }
}
