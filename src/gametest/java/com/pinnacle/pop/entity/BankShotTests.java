package com.pinnacle.pop.entity;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.Arsenal;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class BankShotTests {
    @GameTest(template="arena",batch="bank_shot")
    public static void oneBounce(GameTestHelper h) {
        var l=h.getLevel();
        var p=new ServerPlayer(l.getServer(),l,new GameProfile(UUID.randomUUID(),"Gunslinger"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        var foe=h.spawnWithNoFreeWill(EntityType.ZOMBIE,6,5,6);
        var bystander=h.spawnWithNoFreeWill(EntityType.COW,3,5,5);
        p.moveTo(foe.position().add(-4,0,-4));
        l.addNewPlayer(p);
        var area=p.getBoundingBox().inflate(16);
        try {
            var gun=new ItemStack(Arsenal.LAST_WORD.get());
            p.setItemInHand(InteractionHand.MAIN_HAND,gun);
            p.setShiftKeyDown(true);
            gun.use(l,p,InteractionHand.MAIN_HAND);
            var bolt=l.getEntitiesOfClass(PlasmaBolt.class,area,b->b.getOwner()==p).get(0);
            var wall=new BlockHitResult(p.position().add(0,1,4),Direction.EAST,p.blockPosition().south(4),false);
            h.assertTrue(bolt.bankShot(l,wall),"Sneak-fire arms a bank shot");
            var bank=l.getEntitiesOfClass(PlasmaBolt.class,area,b->b!=bolt && b.getOwner()==p).get(0);
            h.assertTrue(bank.getDeltaMovement().normalize().x>.95 && bank.color()==0xFFB437,
                    "Aim at the hostile instead of the closer bystander");
            h.assertTrue(!bank.bankShot(l,wall) && !bolt.bankShot(l,wall),"Neither projectile can bank twice");
        } finally {
            l.getEntitiesOfClass(PlasmaBolt.class,area,b->b.getOwner()==p).forEach(Entity::discard);
            foe.discard();
            bystander.discard();
            l.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
        }
        h.succeed();
    }
}
