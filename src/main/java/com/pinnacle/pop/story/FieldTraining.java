package com.pinnacle.pop.story;

import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import static com.pinnacle.pop.story.Campaign.Stage.*;

/** Purchases share the skill point balance and live with the owner's story, never on a tradeable item. */
public enum FieldTraining {
    COOLING("cooling", "Blaster cooling"),
    BINDERS("binders", "Quick binders"),
    SIGNAL("signal", "Signal masking");

    static final int MAX=3;
    private final String key;
    final String title;

    FieldTraining(String key,String title) { this.key=key; this.title=title; }

    private boolean eligible(Player p) {
        var stage=Campaign.stage(p);
        return switch (this) {
            case COOLING -> stage==HUNTER || stage==SMUGGLER;
            case BINDERS -> stage==HUNTER;
            case SIGNAL -> stage==SMUGGLER;
        };
    }

    public int rank(Player p) {
        return eligible(p) ? Math.max(0,Math.min(MAX,Campaign.data(p).getInt(key))) : 0;
    }

    static FieldTraining specialty(Player p) { return Campaign.stage(p)==HUNTER ? BINDERS : SIGNAL; }

    boolean buy(ServerPlayer p) {
        int next=rank(p)+1;
        int balance=PowerData.skillPoints(p);
        if (!eligible(p) || next>MAX || balance<next) return false;
        PowerData.setSkillPoints(p,balance-next);
        Campaign.data(p).putInt(key,next);
        PowerManager.sync(p);
        p.playNotifySound(SoundEvents.ANVIL_USE,SoundSource.PLAYERS,.45f,1.35f);
        return true;
    }
}
