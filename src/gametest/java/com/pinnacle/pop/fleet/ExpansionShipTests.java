package com.pinnacle.pop.fleet;

import com.pinnacle.pop.entity.Starship;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.storage.Vault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;

@GameTestHolder("pinnacleofpower")
@PrefixGameTestTemplate(false)
public class ExpansionShipTests {
    @GameTest(template="arena",batch="fighter")
    public static void expansionRoundTrip(GameTestHelper h) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(8,0,8)).atY(200);
        var p=FleetCrewTests.player(world,"Hangar",Vec3.atCenterOf(pos.south(4)),new ArrayList<>());
        int id=0;
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        try {
            for (var hull:Starship.Hull.values()) {
                if (hull.item==null) continue;
                var ship=ModEntities.STARSHIP.get().create(world);
                ship.setHull(hull);
                var restored=ModEntities.STARSHIP.get().create(world);
                restored.load(ship.saveWithoutId(new CompoundTag()));
                h.assertTrue(restored.model()==hull,"Hull persistence "+hull);
                if (!hull.available()) {
                    h.assertTrue(restored.getPickResult().isEmpty(),"Missing mod cannot convert a fighter into a courier");
                    continue;
                }
                p.moveTo(Vec3.atCenterOf(pos.south(4)));
                p.getInventory().clearContent();
                var stack=new ItemStack(ForgeRegistries.ITEMS.getValue(hull.item));
                stack.setHoverName(Component.literal("Squadron leader"));
                stack.getOrCreateTag().putInt("Finish",33);
                h.assertTrue(Vault.ship(stack),"Recognized by hangar "+hull);
                p.setItemInHand(InteractionHand.MAIN_HAND,stack);
                var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
                h.assertTrue(p.mayUseItemAt(pos.above(),Direction.UP,stack),"Pilot build permission");
                restored.moveTo(Vec3.atBottomCenterOf(pos.above()));
                h.assertTrue(world.noCollision(restored),"Clear fighter pad "+pos);
                var result=p.gameMode.useItemOn(p,world,stack,InteractionHand.MAIN_HAND,hit);
                var found=world.getEntitiesOfClass(Starship.class,p.getBoundingBox().inflate(9),
                        s->s.isAlive() && p.getUUID().equals(s.owner()));
                h.assertTrue(p.getMainHandItem().isEmpty() && found.size()==1,"One survival placement "+hull+" "+result+" held "+p.getMainHandItem()+" ships "+found.size()+" pos "+pos);
                var deployed=found.get(0);
                h.assertTrue(deployed.model()==hull && p.startRiding(deployed) && deployed.getControllingPassenger()==p,
                        "Pinnacle pilot "+hull);
                p.stopRiding();
                deployed.hurt(deployed.damageSources().generic(),3);
                Vault.dock(p,deployed.getUUID());
                h.assertTrue(deployed.isRemoved() && Vault.withdraw(p,++id,false)==1,"Recover "+hull);
                var packed=p.getInventory().getItem(0);
                restored.restoreHull(packed);
                h.assertTrue(packed.is(ForgeRegistries.ITEMS.getValue(hull.item)) && restored.damage()==6
                        && packed.getTag().getInt("Finish")==33 && packed.getHoverName().getString().equals("Squadron leader"),
                        "Preserve item identity and damage "+hull);
            }
            if (net.minecraftforge.fml.ModList.get().isLoaded("star_wars_expansion"))
                h.assertTrue(id==3,"Test all installed fighters");
        } finally { p.discard(); }
        h.succeed();
    }
}
