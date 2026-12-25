package com.pinnacle.pop.life;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** Alternate personal dialogue with local observations. Give each resident a different starting line. */
final class LocalTalk {
    private LocalTalk() {}

    static Component line(Inhabitant speaker, int turn) {
        var id = speaker.level().dimension().location();
        String place;
        if (Coruscant.CITY.equals(id)) place = speaker.getY() < 34 ? "lower_city" : "skyport";
        else if (Bespin.WORLD.equals(id)) place = "bespin";
        else if (Naboo.WORLD.equals(id)) {
            place = Naboo.districtName(speaker.getBlockX(),speaker.getBlockY(),speaker.getBlockZ()).equals("otoh")
                    ? "otoh" : speaker.getY() < 95 ? "quay" : "theed";
        } else if (TrialGenerator.KAMINO.equals(id)) place = "kamino";
        else if (TrialGenerator.ILUM.equals(id)) place = "ilum";
        else if (TatooineTowns.WORLD.equals(id)) place = "dunes";
        else if (Level.OVERWORLD.location().equals(id)) place = "village";
        else if ("swplanets:endor".equals(id.toString())) place = "endor";
        else place = "field";
        // A Veli's standard directions describe the capital. Keep guides elsewhere on local topics.
        boolean localOnly = speaker.kind == Species.VELI_GUIDE && !Coruscant.CITY.equals(id);
        boolean local = turn%2==0 || localOnly;
        int offset = speaker.getUUID().hashCode();
        int localLines = Naboo.WORLD.equals(id) ? 4 : 3;
        int index = local ? Math.floorMod(offset+(localOnly ? turn : turn/2),localLines)
                : Math.floorMod(offset+turn/2,4);
        String topic = local ? place : speaker.kind.id;
        return Component.translatable("dialogue.pinnacleofpower.speaker", speaker.getDisplayName(),
                Component.translatable("dialogue.pinnacleofpower."+topic+"."+index));
    }
}
