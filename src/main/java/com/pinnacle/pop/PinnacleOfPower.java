package com.pinnacle.pop;

import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.command.PowerCommands;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.power.Powers;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.registry.ManaItems;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.registry.InstinctSounds;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.compat.Compat;
import com.pinnacle.pop.compat.SaberCombat;
import com.pinnacle.pop.util.Scheduler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(PinnacleOfPower.MODID)
public class PinnacleOfPower {
    public static final String MODID = "pinnacleofpower";

    public PinnacleOfPower() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        com.pinnacle.pop.city.Coruscant.register(modBus);
        com.pinnacle.pop.naboo.Naboo.register(modBus);
        Bespin.register(modBus);
        com.pinnacle.pop.geonosis.Geonosis.register(modBus);
        com.pinnacle.pop.kessel.Kessel.register(modBus);
        com.pinnacle.pop.armor.Armory.register(modBus);
        com.pinnacle.pop.construction.NanoDroids.ITEMS.register(modBus);
        com.pinnacle.pop.campaigns.FrontTrooper.register(modBus);
        com.pinnacle.pop.life.Species.register(modBus);
        com.pinnacle.pop.planet.PlanetRegistry.register(modBus);
        com.pinnacle.pop.trials.TrialBlocks.register(modBus);
        com.pinnacle.pop.exile.MorabandBlocks.register(modBus);
        com.pinnacle.pop.exile.BaneRelics.register(modBus);
        com.pinnacle.pop.quest.JediHolocron.register(modBus);
        com.pinnacle.pop.wish.Prism.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        modBus.addListener(ModEntities::attributes);
        modBus.addListener(ModEntities::placements);
        InstinctSounds.SOUNDS.register(modBus);
        ForceSounds.SOUNDS.register(modBus);
        com.pinnacle.pop.registry.QuestSounds.SOUNDS.register(modBus);
        com.pinnacle.pop.registry.ShipSounds.SOUNDS.register(modBus);
        Sabers.register(modBus);
        com.pinnacle.pop.registry.Helmets.register(modBus);
        com.pinnacle.pop.registry.Arsenal.register(modBus);
        MinecraftForge.EVENT_BUS.register(new com.pinnacle.pop.combat.Momentum());
        ManaItems.register(modBus);
        com.pinnacle.pop.registry.SpaceRegistry.register(modBus);
        com.pinnacle.pop.smuggling.SmugglingRegistry.register(modBus);
        MinecraftForge.EVENT_BUS.register(new com.pinnacle.pop.space.Credits());
        if (Compat.epicFight()) {
            SaberCombat.register(modBus);
            if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
                com.pinnacle.pop.client.DuelistRenderCompat.register(modBus);
                com.pinnacle.pop.client.helmet.EpicFightHelmetCompat.register();
                com.pinnacle.pop.client.jetpack.EpicFightJetpackCompat.register();
                com.pinnacle.pop.client.EpicFightDualBlasterCompat.register();
                com.pinnacle.pop.client.EpicFightTrainCompat.register();
            }
        }
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            Network.register();
            com.pinnacle.pop.campaigns.WarTable.register();
            com.pinnacle.pop.storage.VaultWire.register();
            com.pinnacle.pop.compat.AdAstraCompat.register();
            if (net.minecraftforge.fml.ModList.get().isLoaded("distanthorizons")) {
                try {
                    com.pinnacle.pop.city.DistantCity.connect();
                } catch (LinkageError | RuntimeException failure) {
                    org.slf4j.LoggerFactory.getLogger(MODID).warn("Distant Horizons city generator unavailable", failure);
                }
            }
        }));
        MinecraftForge.EVENT_BUS.register(new PowerManager());
        MinecraftForge.EVENT_BUS.register(new PowerCommands());
        MinecraftForge.EVENT_BUS.register(Powers.SILVER_INSTINCT);
        MinecraftForge.EVENT_BUS.register(Powers.FORCE_LIGHTNING);
        MinecraftForge.EVENT_BUS.register(Powers.EMERALD_LIGHTNING);
        MinecraftForge.EVENT_BUS.register(Powers.FORCE_RESTRAIN);
        MinecraftForge.EVENT_BUS.register(Powers.FORCE_AEGIS);
        MinecraftForge.EVENT_BUS.register(new Scheduler());
    }
}
