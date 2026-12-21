package com.pinnacle.pop.power;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class PlaytestTests {
    @GameTest(template="arena",batch="playtest")
    public static void permissionsAndRestore(GameTestHelper h) throws CommandSyntaxException {
        var level=h.getLevel();
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Tester")) {
            boolean admin;
            @Override public int getPermissionLevel() { return admin?2:0; }
        };
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND),p) {
            @Override public void send(Packet<?> packet) {}
        };
        var commands=new CommandDispatcher<CommandSourceStack>();
        Playtest.register(commands);
        var source=p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        try {
            commands.execute("restrictions remove",source);
            h.fail("Elevated source must not enable testing for a non-operator");
        } catch (CommandSyntaxException expected) {}
        p.admin=true;
        PowerData.setMana(p,7);
        PowerData.setCooldown(p,Powers.FORCE_PUSH,200);
        PowerData.setSelected(p,Powers.indexOf(Powers.FORCE_PUSH));
        var before=SkillTree.unlockedMask(p);
        commands.execute("restrictions remove",source);
        h.assertTrue(Playtest.active(p) && Galaxy.freeTravel(p),"Test travel");
        for (var power:Powers.all()) h.assertTrue(SkillTree.isUnlocked(p,power),"Power blocked "+power.id);
        h.assertTrue(!SkillTree.learned(p,Powers.SILVER_INSTINCT),"Test skill became permanent");
        PowerData.setSelected(p,Powers.indexOf(Powers.SILVER_INSTINCT));
        PowerData.setMana(p,0);
        h.assertTrue(PowerData.mana(p)==PowerData.maxMana(p) && PowerData.cooldownLeft(p,Powers.FORCE_PUSH)==0,"Costs");
        commands.execute("restricts remove",source);
        commands.execute("restrictions restore",source);
        h.assertTrue(!Playtest.active(p) && SkillTree.unlockedMask(p)==before,"Restore skill gates");
        h.assertTrue(PowerData.mana(p)==7 && PowerData.cooldownLeft(p,Powers.FORCE_PUSH)==200,"Restore costs");
        h.assertTrue(Powers.get(PowerData.selected(p))==Powers.FORCE_PUSH,"Restore selection");
        commands.execute("restrictions remove",source);
        p.admin=false;
        h.assertFalse(Playtest.active(p),"Immediate revocation");
        Playtest.check(p);
        p.admin=true;
        h.assertFalse(Playtest.active(p),"Stale override");
        h.succeed();
    }
}
