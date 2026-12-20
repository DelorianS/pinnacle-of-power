package com.pinnacle.pop.trials;

import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import static com.pinnacle.pop.life.Species.*;

/** Named mentors are placed once by their own chunk, never by a player tick or save upgrade. */
final class Witnesses {
    private record Mentor(String name, Species kind, int x, double y, int z, int yaw, String advice) {}
    private static final String KEY = "pinnacle_witness";
    private static final Mentor[] CAST = {
        new Mentor("Archivist Tavi", VELI_GUIDE,3,96,25,38,
                "Above the sun mosaic hangs a single blue lens. Hold your gaze on it and crouch. Beyond it, the lit path winds north."),
        new Mentor("Keeper Voska", KESH_COURIER,157,96,26,-54,
                "Solstice is quick. Cinderwake rewards patience. Vesper brings a second blade into every turn."),
        new Mentor("Master Irin", VELI_GUIDE,160,96.5,-33,0,
                "I heard the ice sing when you chose your crystal. Take your place beside the font when you are ready."),
        new Mentor("Master Dova", ORRI_BROKER,156,96.5,-31,-30,
                "Hear the second chime before you raise your guard. A steady hand can send the pulse home."),
        new Mentor("Master Seli", KESH_COURIER,164,96.5,-31,30,
                "I taught your scout a little field medicine. Keep it close on Kamino."),
        new Mentor("Master Rhun", VELI_GUIDE,153,96.5,-28,-60,
                "On Kamino the sea takes whatever the storm leaves behind. Look for ladders under the bridges."),
        new Mentor("Master Ilar", ORRI_BROKER,167,96.5,-28,60,
                "Those lights across the water are still burning. There is time to answer their call.")
    };

    static void place(WorldGenRegion region) {
        var chunk = region.getCenter();
        for (int i=0; i<CAST.length; i++) {
            var m=CAST[i];
            if ((m.x >> 4)!=chunk.x || (m.z >> 4)!=chunk.z) continue;
            var local=m.kind.type().create(region.getLevel());
            if (local==null) continue;
            local.moveTo(m.x+.5,m.y,m.z+.5,m.yaw,0);
            local.setYBodyRot(m.yaw);
            local.setYHeadRot(m.yaw);
            local.setCustomName(Component.literal(m.name).withStyle(style -> style.withColor(0xFFE0A2)));
            local.setPersistenceRequired();
            local.setInvulnerable(true);
            local.setNoAi(true);
            local.getPersistentData().putInt(KEY,i+1);
            region.addFreshEntity(local);
        }
    }

    static void greet(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Inhabitant local) || event.getHand()!=InteractionHand.MAIN_HAND
                || !TrialGenerator.ILUM.equals(local.level().dimension().location()) || !local.hasCustomName() || !local.isNoAi()) return;
        if (event.getEntity() instanceof ServerPlayer p) {
            int index=local.getPersistentData().getInt(KEY)-1;
            if (index<0 || index>=CAST.length || p.distanceToSqr(local)>36) return;
            Mentor m=CAST[index];
            if (index>=2 && com.pinnacle.pop.story.Shatterpoint.mission(p)==com.pinnacle.pop.quest.Quest.SHATTERPOINT) {
                JediTrials.open(p);
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            local.speakToVisitor();
            p.sendSystemMessage(Component.literal("§6"+m.name+"  §r"+m.advice));
            if (index==1 || (index>=2 && JediTrials.stage(p)==JediTrials.Stage.COUNCIL))
                JediTrials.tip(p,"Use the gold font or open /trials.");
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private Witnesses() {}
}
