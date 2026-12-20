package com.pinnacle.pop.story;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.space.*;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class MarketTests {
    @GameTest(template="arena",batch="markets")
    public static void provisions(GameTestHelper h) {
        var bar=SpaceRegistry.NUTRITION_BAR.get();
        for (var id:List.of(TatooineTowns.WORLD,Coruscant.CITY,Geonosis.WORLD,Kessel.WORLD,
                Mandalore.WORLD,Bespin.WORLD,Naboo.WORLD,TrialGenerator.ILUM,TrialGenerator.KAMINO)) {
            var world=Galaxy.level(h.getLevel().getServer(),id);
            var p=CampaignTests.actor(world,Campaign.Stage.LEGACY);
            try {
                var port=PortMarkets.port(id);
                boolean closed=id.equals(TrialGenerator.KAMINO);
                h.assertTrue((port==null)==closed,"Port access "+id);
                var offers=Exchange.offers(p);
                h.assertTrue(offers.stream().anyMatch(o->o.item()==bar && o.price()==6 && o.buying())!=closed,"Ration stock "+id);
                if (!closed) h.assertTrue(offers.stream().anyMatch(o->o.item()==port.specialty()),"Regional goods "+id);
                Credits.set(p,13);
                h.assertTrue(Exchange.buy(p,SpaceRegistry.NUTRITION_BAR.getId(),1)==0,"No unauthorized trades");
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SpaceRegistry.DATAPAD.get()));
                int amount=Exchange.buy(p,SpaceRegistry.NUTRITION_BAR.getId(),64);
                h.assertTrue(amount==(closed?0:2) && Credits.get(p)==13-6*amount
                        && p.getInventory().countItem(bar)==amount,"Exact cost and delivery "+id);
            } finally { CampaignTests.discard(p); }
        }
        h.succeed();
    }
}
