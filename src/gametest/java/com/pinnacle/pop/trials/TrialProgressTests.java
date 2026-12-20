package com.pinnacle.pop.trials;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.space.Credits;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.pinnacle.pop.trials.JediTrials.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class TrialProgressTests {
    private static ServerPlayer apprentice(GameTestHelper h, String name) {
        var world=h.getLevel();
        var p=new ServerPlayer(world.getServer(),world,new GameProfile(UUID.randomUUID(),name));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        },p);
        p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(3,2,3)));
        return p;
    }

    @GameTest(template="arena", batch="jedi_trials")
    public static void kyberMatrix(GameTestHelper h) {
        for (int crystal : new int[]{1,3,6}) for (int form=0; form<3; form++) {
            var item=blade(form,crystal);
            var design=Sabers.Design.values()[form];
            h.assertTrue(item.is(design.item.get()) && item.getCount()==1 && SaberItem.lit(item),
                    "Forge did not issue the chosen hilt");
            h.assertTrue(SaberStyle.read(item.copy()).crystal()==crystal, "Forge lost the chosen crystal");
        }
        h.succeed();
    }

    @GameTest(template="arena", batch="jedi_trials")
    public static void defenceRewards(GameTestHelper h) {
        var a=apprentice(h,"CrewA");
        var b=apprentice(h,"CrewB");
        data(a).putString("stage",Stage.DEFENCE.name());
        finish(a,7);
        h.assertTrue(stage(a)==Stage.DEFENCE && Credits.get(a)==0, "A failed defence paid out");
        finish(a,8);
        h.assertTrue(stage(a)==Stage.KNIGHT && Credits.get(a)==350, "First win missing");
        finish(a,13);
        finish(a,3);
        h.assertTrue(data(a).getInt("best")==13 && Credits.get(a)==350, "Replay lost best score or repeated bonus");
        h.assertTrue(stage(b)==Stage.FOCUS && Credits.get(b)==0 && !data(b).contains("best"),
                "Victory leaked to a bystander");
        h.succeed();
    }

    @GameTest(template="arena",batch="jedi_trials")
    public static void evacuationRelay(GameTestHelper h) {
        var route=new StormSiege.Relays();
        for (boolean east:new boolean[]{true,false}) {
            route.reset(east);
            var first=net.minecraft.world.phys.Vec3.atBottomCenterOf(route.target());
            h.assertTrue(!route.complete() && first.x==(east ? 14.5 : -13.5),"Fresh relay assignment");
            int time=900;
            h.assertTrue(route.reach(first.add(0,0,-14),time)==0,"No credit out of order");
            time-=route.reach(first,time);
            h.assertTrue(time==700 && route.reach(first,time)==0,"A relay triggers once for the whole group");
            time-=route.reach(net.minecraft.world.phys.Vec3.atBottomCenterOf(route.target()),time);
            h.assertTrue(route.target().getZ()==-14 && time==500,"North comes last");
            var north=net.minecraft.world.phys.Vec3.atBottomCenterOf(route.target());
            if (east) time=75;
            time-=route.reach(north,time);
            h.assertTrue(route.complete() && time==(east ? 1 : 300) && route.reach(north,time)==0,
                    "Save up to 30 seconds, preserve the final survival check");
        }
        h.succeed();
    }
}
