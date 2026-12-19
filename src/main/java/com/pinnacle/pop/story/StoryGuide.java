package com.pinnacle.pop.story;

import com.pinnacle.pop.bounty.Bounties;
import com.pinnacle.pop.exile.ExileWorlds;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.smuggling.Smuggling;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

import static com.pinnacle.pop.story.Campaign.*;

/** A read-only cue. Travel, choices and their validation stay in Campaign. */
public record StoryGuide(String title, String task) {
    static final StoryGuide NONE = new StoryGuide("", "");

    static StoryGuide current(ServerPlayer p) {
        var step = stage(p);
        return switch (step) {
            case CALL -> {
                if (!at(p,TatooineTowns.WORLD) || data(p).getBoolean("arrival"))
                    yield new StoryGuide("Twin Suns", "Choose Land on Tatooine");
                int page = bookmark(p);
                yield new StoryGuide("Twin Suns   " + (page+1) + "/3", switch (page) {
                    case 1 -> "Turn over Jori’s docking token";
                    case 2 -> "Choose the Jedi or run away";
                    default -> "Hear why Irin came for you";
                });
            }
            case RUNAWAY -> new StoryGuide("Berth Seven", "Choose a life with Ves");
            case INITIATE, PADAWAN -> at(p,TrialGenerator.ILUM) ? NONE :
                    new StoryGuide("Jedi trials", "Choose Passage to Ilum");
            case WITCH -> sorcery(p) ? NONE : new StoryGuide("Veil tree",
                    p.level().dimension() == ExileWorlds.DATHOMIR
                            ? "Follow the wisps north and crouch" : "Return to Dathomir");
            case HUNTER -> jobs(p)>0 || Bounties.onContract(p) ? NONE :
                    new StoryGuide("First bounty", at(p,TatooineTowns.WORLD)
                            ? "Find Gingar in the cantina at -2056, 1057" : "Book passage to Mos Eisley");
            case SMUGGLER -> jobs(p)>0 || Smuggling.carrying(p) ? NONE :
                    new StoryGuide("First delivery", at(p,Naboo.WORLD)
                            ? "Find the Fixer in Theed at -6, 124, 44" : "Pilot your Wayfarer to Naboo");
            default -> NONE;
        };
    }

    static void sync(ServerPlayer p, Session s) {
        var guide = current(p);
        if (guide.equals(s.sentGuide)) return;
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p), guide);
        s.sentGuide = guide;
    }

    public static void register(SimpleChannel channel, int id) {
        channel.registerMessage(id, StoryGuide.class, (m,b) -> b.writeUtf(m.title).writeUtf(m.task),
                StoryGuide::read, (m,ctx) -> {
                    var context = ctx.get();
                    context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                            com.pinnacle.pop.client.StoryHud.receive(m)));
                    context.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    private static StoryGuide read(FriendlyByteBuf b) { return new StoryGuide(b.readUtf(), b.readUtf()); }
}
