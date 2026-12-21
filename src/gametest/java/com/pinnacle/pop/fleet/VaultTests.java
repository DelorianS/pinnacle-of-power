package com.pinnacle.pop.fleet;

import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.storage.Vault;
import com.pinnacle.pop.storage.VaultWire;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.UUID;

import static com.pinnacle.pop.storage.VaultWire.Action.*;

@GameTestHolder("pinnacleofpower")
@PrefixGameTestTemplate(false)
public class VaultTests {
    private static ServerPlayer player(GameTestHelper h) {
        return FleetCrewTests.player(h.getLevel(),"Quartermaster",Vec3.atCenterOf(h.absolutePos(new BlockPos(2,3,2))),new ArrayList<>());
    }

    @GameTest(template="arena",batch="vault")
    public static void tidyKeepsKit(GameTestHelper h) {
        var p=player(h);
        try {
            var inv=p.getInventory();
            inv.clearContent();
            for (int i:new int[]{0,9,10,11}) inv.setItem(i,new ItemStack(Items.STONE,64));
            inv.setItem(12,new ItemStack(Items.BREAD));
            inv.setItem(13,new ItemStack(Items.STONE).setHoverName(Component.literal("Moon rock")));
            VaultWire.apply(p,new VaultWire.Request(PIN,10,null));
            VaultWire.apply(p,new VaultWire.Request(TIDY,0,null));
            for (int i:new int[]{0,10,12,13}) h.assertTrue(!inv.getItem(i).isEmpty(),"Protected "+i);
            h.assertTrue(inv.getItem(9).isEmpty() && inv.getItem(11).isEmpty(),"Consolidate supplies");
            VaultWire.apply(p,new VaultWire.Request(MATCH,0,null));
            h.assertTrue(inv.getItem(13).hasCustomHoverName(),"Separate custom stacks");
            h.assertTrue(Vault.withdraw(p,1,true)==1 && Vault.withdraw(p,1,false)==64
                    && Vault.withdraw(p,1,false)==63 && Vault.withdraw(p,1,false)==0,"Exact count and no replay");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="vault")
    public static void reservedOverflow(GameTestHelper h) {
        var p=player(h);
        var drop=new ItemEntity(h.getLevel(),p.getX(),p.getY(),p.getZ(),new ItemStack(Items.DIAMOND,32));
        try {
            for (int i=0;i<36;i++) p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
            drop.setTarget(UUID.randomUUID());
            drop.playerTouch(p);
            h.assertTrue(drop.isAlive(),"Respect reserved drops");
            drop.setTarget(p.getUUID());
            drop.playerTouch(p);
            h.assertTrue(drop.isRemoved() && Vault.withdraw(p,1,false)==0,"No room, retain all");
            p.getInventory().setItem(2,new ItemStack(Items.DIAMOND,60));
            h.assertTrue(Vault.withdraw(p,1,false)==4,"Only move what fits");
            p.getInventory().setItem(3,ItemStack.EMPTY);
            h.assertTrue(Vault.withdraw(p,1,false)==28,"Return exact remainder");
        } finally { drop.discard(); p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="vault")
    public static void restockInPlace(GameTestHelper h) {
        var p=player(h);
        try {
            var inv=p.getInventory();
            inv.clearContent();
            inv.setItem(6,new ItemStack(Items.ARROW,3));
            inv.setItem(18,new ItemStack(Items.ARROW,7).setHoverName(Component.literal("Tracer")));
            Vault.deposit(p,new ItemStack(Items.ARROW,64),false);
            h.assertTrue(Vault.restock(p)==61 && inv.getItem(6).getCount()==64 && inv.getItem(18).getCount()==7,
                    "Top up exact matches without moving supplies");
            h.assertTrue(Vault.withdraw(p,1,false)==3,"Three arrows left in vault");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="vault")
    public static void safeDock(GameTestHelper h) {
        var p=player(h);
        var ship=ModEntities.STARSHIP.get().create(h.getLevel());
        try {
            p.getInventory().clearContent();
            ship.setPos(p.position());
            ship.setCustomName(Component.literal("Starling"));
            h.getLevel().addFreshEntity(ship);
            Vault.dock(p,ship.getUUID());
            h.assertTrue(ship.isAlive(),"Cannot dock unowned craft");
            ship.claim(p);
            p.startRiding(ship,true);
            Vault.dock(p,ship.getUUID());
            h.assertTrue(ship.isVehicle() && ship.isAlive(),"No passengers stranded");
            p.stopRiding();
            ship.hurt(ship.damageSources().generic(),4);
            Vault.dock(p,ship.getUUID());
            h.assertTrue(ship.isRemoved() && PlayerIdentity.ownsShip(p),"Stored ship remains registered");
            Vault.dock(p,ship.getUUID());
            h.assertTrue(Vault.withdraw(p,1,false)==1 && Vault.withdraw(p,1,false)==0,"No duplicate ship");
            var item=p.getInventory().getItem(0);
            var other=ModEntities.STARSHIP.get().create(h.getLevel());
            other.restoreHull(item);
            h.assertTrue(item.getHoverName().getString().equals("Starling") && other.damage()==8,"Keep name and hull wear");
        } finally { ship.discard(); p.discard(); }
        h.succeed();
    }
}
