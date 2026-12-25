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
        readyPad(h,false);
    }

    @GameTest(template="arena",batch="fighter")
    public static void nativeRoundTrip(GameTestHelper h) {
        readyPad(h,true);
    }

    private static void readyPad(GameTestHelper h,boolean nativeShips) {
        var world=h.getLevel();
        var pos=h.absolutePos(new BlockPos(8,0,8)).atY(200);
        // Placement and docking both query the entity tracker in the same tick.
        int x=pos.getX()>>4, z=pos.getZ()>>4;
        boolean forced=world.setChunkForced(x,z,true);
        h.startSequence().thenWaitUntil(()->h.assertTrue(world.isPositionEntityTicking(pos),"Loading hangar pad"))
                .thenExecute(()->{
                    try { roundTrip(h,pos,nativeShips); }
                    finally { if (forced) world.setChunkForced(x,z,false); }
                }).thenSucceed();
    }

    private static void roundTrip(GameTestHelper h,BlockPos pos,boolean nativeShips) {
        var world=h.getLevel();
        int count=0;
        for (var hull:Starship.Hull.values()) {
            if (hull.item==null || hull.nativeFighter()!=nativeShips) continue;
            if (nativeShips) h.assertTrue(hull.available(),"Native ship registered "+hull);
            var ship=ModEntities.STARSHIP.get().create(world);
            ship.setHull(hull);
            var restored=ModEntities.STARSHIP.get().create(world);
            restored.load(ship.saveWithoutId(new CompoundTag()));
            h.assertTrue(restored.model()==hull,"Hull persistence "+hull);
            if (!hull.available()) {
                h.assertTrue(restored.getPickResult().isEmpty(),"Missing mod cannot convert a fighter into a courier");
                continue;
            }
            // A fresh pilot per hull avoids the cooldown from the preceding dismount.
            var p=FleetCrewTests.player(world,"Hangar"+hull.ordinal(),Vec3.atCenterOf(pos.south(4)),new ArrayList<>());
            try {
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.moveTo(Vec3.atCenterOf(pos.south(4)));
                p.getInventory().clearContent();
                p.setYRot(0);
                var stack=new ItemStack(ForgeRegistries.ITEMS.getValue(hull.item));
                stack.setHoverName(Component.literal("Squadron leader"));
                stack.getOrCreateTag().putInt("Finish",33);
                stack.getOrCreateTagElement("Docked").putInt("IonCharge",37);
                h.assertTrue(Starship.Hull.forItem(stack)==hull && Vault.ship(stack),"Recognized by hangar "+hull);
                p.setItemInHand(InteractionHand.MAIN_HAND,stack);
                var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);
                h.assertTrue(p.mayUseItemAt(pos.above(),Direction.UP,stack),"Pilot build permission");
                restored.moveTo(Vec3.atBottomCenterOf(pos.above()));
                h.assertTrue(world.noCollision(restored),"Clear fighter pad "+pos);
                if (hull==Starship.Hull.ARC_170) {
                    var obstruction=pos.east(8).above(2);
                    world.setBlockAndUpdate(obstruction,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                    try {
                        p.gameMode.useItemOn(p,world,stack,InteractionHand.MAIN_HAND,hit);
                        h.assertTrue(stack.getCount()==1,"Obstructed wing must not consume the fighter");
                    } finally { world.removeBlock(obstruction,false); }
                }
                var result=p.gameMode.useItemOn(p,world,stack,InteractionHand.MAIN_HAND,hit);
                var found=world.getEntitiesOfClass(Starship.class,p.getBoundingBox().inflate(9),
                        s->s.isAlive() && p.getUUID().equals(s.owner()));
                h.assertTrue(p.getMainHandItem().isEmpty() && found.size()==1,"One survival placement "+hull+" "+result+" held "+p.getMainHandItem()+" ships "+found.size()+" pos "+pos);
                var deployed=found.get(0);
                h.assertTrue(deployed.model()==hull && deployed.interact(p,InteractionHand.MAIN_HAND).consumesAction()
                        && deployed.getControllingPassenger()==p,
                        "Pinnacle pilot "+hull);
                Vault.dock(p,deployed.getUUID());
                h.assertTrue(deployed.isAlive(),"Occupied ship cannot be docked");
                if (hull==Starship.Hull.ARC_170) {
                    var second=h.makeMockPlayer();
                    var third=h.makeMockPlayer();
                    h.assertTrue(second.startRiding(deployed) && third.startRiding(deployed)
                            && !h.makeMockPlayer().startRiding(deployed),"ARC must have exactly three stations");
                    h.assertTrue(deployed.seatEye(p,1).distanceTo(deployed.seatEye(second,1))>1
                            && deployed.seatEye(second,1).distanceTo(deployed.seatEye(third,1))>1,"Separate crew views");
                    third.stopRiding();
                    second.stopRiding();
                } else h.assertTrue(!h.makeMockPlayer().startRiding(deployed),"Single pilot "+hull);
                p.stopRiding();
                deployed.hurt(deployed.damageSources().generic(),3);
                Vault.dock(p,deployed.getUUID());
                h.assertTrue(deployed.isRemoved() && Vault.withdraw(p,1,false)==1,"Recover "+hull);
                var packed=p.getInventory().getItem(0);
                restored.restoreHull(packed);
                h.assertTrue(packed.is(ForgeRegistries.ITEMS.getValue(hull.item)) && restored.damage()==6 && (restored.driveStatus()&127)==37
                        && packed.getTag().getInt("Finish")==33 && packed.getHoverName().getString().equals("Squadron leader"),
                        "Preserve item identity and damage "+hull);
                count++;
            } finally {
                // The pad is above the template. A failed test must not block the next run.
                world.getEntitiesOfClass(Starship.class,new net.minecraft.world.phys.AABB(pos).inflate(10),
                        s->p.getUUID().equals(s.owner())).forEach(Starship::discard);
                p.discard();
            }
        }
        if (nativeShips) h.assertTrue(count==6,"Test all six native starfighters");
        else if (net.minecraftforge.fml.ModList.get().isLoaded("star_wars_expansion"))
            h.assertTrue(count==3,"Test all installed expansion fighters");
    }
}
