package com.pinnacle.pop.fleet;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public final class CloneOrderTests {
    @GameTest(template="arena",batch="orders")
    public static void radioSelection(GameTestHelper h) {
        var level=h.getLevel();
        var server=level.getServer();
        var p=new ServerPlayer(server,level,new GameProfile(UUID.randomUUID(),"Commander"));
        p.connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet,PacketSendListener listener) {}
        },p);
        var at=h.absolutePos(new BlockPos(4,2,2));
        for(int x=-2;x<=2;x++) level.setBlockAndUpdate(at.offset(x,-1,2),Blocks.STONE.defaultBlockState());
        p.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        p.setGameMode(GameType.SURVIVAL);
        level.addNewPlayer(p);
        var blue=FieldClone.deploy(level,at.offset(-2,0,2),p.getUUID(),0);
        var gold=FieldClone.deploy(level,at.offset(2,0,2),p.getUUID(),2);
        var guest=FieldClone.deploy(level,at.offset(-1,0,2),UUID.randomUUID(),0);
        var enemy=ModEntities.B1.get().create(level);
        try {
            h.assertTrue(blue!=null && gold!=null && guest!=null && enemy!=null,"Squads deployed");
            var source=p.createCommandSourceStack();
            var commands=server.getCommands();
            h.assertTrue(commands.performPrefixedCommand(source,"clones follow blue")==1
                    && blue.following() && !gold.following() && !guest.following(),"Blue team belongs to sender");
            h.assertTrue(commands.performPrefixedCommand(source,"clones follow")==2
                    && gold.following() && !guest.following(),"Whole squad excludes the second commander");
            enemy.moveTo(at.getX()+.5,at.getY(),at.getZ()+5.5,0,0);
            level.addFreshEntity(enemy);
            h.assertTrue(commands.performPrefixedCommand(source,"clones focus 3")==0,"Ignore ordinary droids");
            enemy.getPersistentData().putBoolean(GroundBattle.UNIT,true);
            h.assertTrue(commands.performPrefixedCommand(source,"clones focus 3")==1
                    && gold.getTarget()==enemy && gold.following() && !blue.focusing(),"Focus preserves formation");
            h.assertTrue(commands.performPrefixedCommand(source,"clones hold gold")==1
                    && !gold.following() && !gold.focusing() && blue.following(),"Recall one team");
            h.succeed();
        } finally {
            if(enemy!=null) enemy.discard();
            if(blue!=null) blue.discard();
            if(gold!=null) gold.discard();
            if(guest!=null) guest.discard();
            p.discard();
        }
    }
}
