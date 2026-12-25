package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.NightTrain;
import com.pinnacle.pop.holonet.Holocast;
import com.pinnacle.pop.city.TempleJedi;
import com.pinnacle.pop.exile.BaneSpirit;
import com.pinnacle.pop.geonosis.Acklay;
import com.pinnacle.pop.kessel.WookieeMiner;
import com.pinnacle.pop.kessel.PitWarden;
import com.pinnacle.pop.mandalore.MandaloreSpirit;
import com.pinnacle.pop.racing.Pod;
import com.pinnacle.pop.law.Constable;
import com.pinnacle.pop.bounty.BountyActor;
import com.pinnacle.pop.bounty.Jabba;
import com.pinnacle.pop.bounty.Assassin;
import com.pinnacle.pop.life.LakeTern;
import com.pinnacle.pop.fleet.CloneCrew;
import com.pinnacle.pop.fleet.FieldClone;
import com.pinnacle.pop.fleet.TroopTransport;
import com.pinnacle.pop.fleet.DockedFighter;
import com.pinnacle.pop.entity.TuskenRaider;
import com.pinnacle.pop.entity.ExarKun;
import com.pinnacle.pop.entity.AshHound;
import com.pinnacle.pop.entity.Rancor;
import com.pinnacle.pop.entity.MeteorEntity;
import com.pinnacle.pop.entity.ReturningSaber;
import com.pinnacle.pop.entity.SaberOrbit;
import com.pinnacle.pop.entity.SaberDuelist;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PinnacleOfPower.MODID);

    public static final RegistryObject<EntityType<ExarKun>> EXAR_KUN = ENTITIES.register("exar_kun", () ->
            EntityType.Builder.of(ExarKun::new, MobCategory.MONSTER).sized(.85f,2.45f)
                    .noSave().fireImmune().clientTrackingRange(10).updateInterval(1).build("exar_kun"));

    public static final RegistryObject<EntityType<BaneSpirit>> BANE_SPIRIT = ENTITIES.register("bane_spirit", () ->
            EntityType.Builder.of(BaneSpirit::new, MobCategory.MONSTER).sized(1.12f,2.8f)
                    .noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1).build("bane_spirit"));

    public static final RegistryObject<EntityType<MandaloreSpirit>> MANDALORE_SPIRIT = ENTITIES.register("mandalore_spirit", () ->
            EntityType.Builder.of(MandaloreSpirit::new, MobCategory.MONSTER).sized(1.05f,2.55f)
                    .noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1).build("mandalore_spirit"));

    public static final RegistryObject<EntityType<AshHound>> ASH_HOUND = ENTITIES.register("ash_hound", () ->
            EntityType.Builder.of(AshHound::new, MobCategory.MONSTER).sized(1.16f, 1.36f)
                    .clientTrackingRange(8).updateInterval(2).build("ash_hound"));
    public static final RegistryObject<EntityType<Rancor>> RANCOR = ENTITIES.register("rancor", () ->
            EntityType.Builder.of(Rancor::new, MobCategory.MONSTER).sized(2.8f, 4f)
                    .clientTrackingRange(10).updateInterval(1).build("rancor"));
    public static final RegistryObject<EntityType<TuskenRaider>> TUSKEN = ENTITIES.register("tusken_raider", () ->
            EntityType.Builder.of(TuskenRaider::new, MobCategory.MONSTER).sized(.74f, 2.05f)
                    .clientTrackingRange(8).updateInterval(2).build("tusken_raider"));

    public static final RegistryObject<EntityType<PitWarden>> WARDEN = ENTITIES.register("pit_warden", () ->
            EntityType.Builder.of(PitWarden::new, MobCategory.MONSTER).sized(.76f, 2.04f)
                    .noSave().noSummon().clientTrackingRange(8).updateInterval(2).build("pit_warden"));

    public static final RegistryObject<EntityType<WookieeMiner>> MINER = ENTITIES.register("wookiee_miner", () ->
            EntityType.Builder.of(WookieeMiner::new, MobCategory.CREATURE).sized(.95f, 2.42f)
                    .noSave().noSummon().clientTrackingRange(8).updateInterval(1).build("wookiee_miner"));

    public static final RegistryObject<EntityType<Acklay>> ACKLAY = ENTITIES.register("acklay", () ->
            EntityType.Builder.of(Acklay::new, MobCategory.MONSTER).sized(3.25f, 3.65f)
                    .noSave().noSummon().clientTrackingRange(10).updateInterval(1).build("acklay"));

    public static final RegistryObject<EntityType<LakeTern>> LAKE_TERN = ENTITIES.register("lake_tern", () ->
            EntityType.Builder.of(LakeTern::new,MobCategory.AMBIENT).sized(.64f,.52f)
                    .noSummon().noSave().clientTrackingRange(10).updateInterval(2).build("lake_tern"));

    public static final RegistryObject<EntityType<Pod>> POD = ENTITIES.register("racing_pod", () ->
            EntityType.Builder.<Pod>of(Pod::new,MobCategory.MISC).sized(1.45f,1.1f)
                    .noSave().noSummon().fireImmune().clientTrackingRange(12).updateInterval(1).build("racing_pod"));

    public static final RegistryObject<EntityType<Assassin>> ASSASSIN = ENTITIES.register("contract_assassin", () ->
            EntityType.Builder.of(Assassin::new,MobCategory.MONSTER).sized(.62f,1.92f)
                    .noSummon().noSave().clientTrackingRange(10).build("contract_assassin"));
    public static final RegistryObject<EntityType<Jabba>> JABBA = ENTITIES.register("jabba", () ->
            EntityType.Builder.of(Jabba::new,MobCategory.CREATURE).sized(1.85f,2.95f)
                    .noSummon().noSave().fireImmune().clientTrackingRange(10).build("jabba"));
    public static final RegistryObject<EntityType<BountyActor>> BOUNTY_ACTOR = ENTITIES.register("bounty_actor", () ->
            EntityType.Builder.of(BountyActor::new,MobCategory.CREATURE).sized(.62f,1.93f)
                    .noSummon().noSave().clientTrackingRange(10).build("bounty_actor"));

    public static final RegistryObject<EntityType<Constable>> NABOO_SECURITY = officer("naboo_security");
    public static final RegistryObject<EntityType<Constable>> CORUSCANT_GUARD = officer("coruscant_guard");

    private static RegistryObject<EntityType<Constable>> officer(String id) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(Constable::new,MobCategory.CREATURE)
                .sized(.62f,1.95f).noSave().clientTrackingRange(8).build(id));
    }

    public static final RegistryObject<EntityType<FieldClone>> FIELD_CLONE = ENTITIES.register("field_clone", () ->
            EntityType.Builder.of(FieldClone::new,MobCategory.CREATURE).sized(.6f,1.95f)
                    .noSummon().noSave().clientTrackingRange(10).build("field_clone"));
    public static final RegistryObject<EntityType<TroopTransport>> TROOP_TRANSPORT = ENTITIES.register("troop_transport", () ->
            EntityType.Builder.of(TroopTransport::new,MobCategory.MISC).sized(4.5f,4f)
                    .noSummon().noSave().fireImmune().clientTrackingRange(12).updateInterval(2).build("troop_transport"));
    public static final RegistryObject<EntityType<CloneCrew>> CLONE_CREW = ENTITIES.register("clone_crew", () ->
            EntityType.Builder.of(CloneCrew::new,MobCategory.CREATURE).sized(.62f,1.93f).clientTrackingRange(8).build("clone_crew"));
    public static final RegistryObject<EntityType<DockedFighter>> FIGHTER = ENTITIES.register("interceptor", () ->
            EntityType.Builder.of(DockedFighter::new,MobCategory.MISC).sized(5.2f,3.2f)
                    .clientTrackingRange(12).fireImmune().noSummon().build("interceptor"));

    public static final RegistryObject<EntityType<Holocast>> HOLOCAST = ENTITIES.register("holocast", () ->
            EntityType.Builder.of(Holocast::new,MobCategory.MISC).sized(.65f,2f)
                    .noSave().noSummon().fireImmune().clientTrackingRange(3).build("holocast"));

    public static final RegistryObject<EntityType<SaberOrbit>> SABER_ORBIT = ENTITIES.register("saber_orbit", () ->
            EntityType.Builder.of(SaberOrbit::new,MobCategory.MISC).sized(.2f,.2f)
                    .noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1).build("saber_orbit"));

    public static final RegistryObject<EntityType<ReturningSaber>> RETURNING_SABER = ENTITIES.register("returning_saber", () ->
            EntityType.Builder.of(ReturningSaber::new,MobCategory.MISC).sized(.36f,.36f)
                    .noSave().noSummon().fireImmune().clientTrackingRange(8).updateInterval(1).build("returning_saber"));

    public static final RegistryObject<EntityType<com.pinnacle.pop.entity.PlasmaBolt>> BOLT = ENTITIES.register("plasma_bolt", () ->
            EntityType.Builder.<com.pinnacle.pop.entity.PlasmaBolt>of(com.pinnacle.pop.entity.PlasmaBolt::new, MobCategory.MISC)
                    .sized(.18f, .18f).clientTrackingRange(8).updateInterval(1).build("plasma_bolt"));
    public static final RegistryObject<EntityType<com.pinnacle.pop.entity.JetpackMissile>> JETPACK_MISSILE = ENTITIES.register("jetpack_missile", () ->
            EntityType.Builder.<com.pinnacle.pop.entity.JetpackMissile>of(com.pinnacle.pop.entity.JetpackMissile::new, MobCategory.MISC)
                    .sized(.32f, .32f).clientTrackingRange(10).updateInterval(1).fireImmune().build("jetpack_missile"));
    public static final RegistryObject<EntityType<SaberDuelist>> SCOUT = duelist("rift_scout");
    public static final RegistryObject<EntityType<SaberDuelist>> ASH = duelist("ash_knight");
    public static final RegistryObject<EntityType<SaberDuelist>> TIDE = duelist("tide_duelist");
    public static final RegistryObject<EntityType<SaberDuelist>> JEDI_KNIGHT = duelist("jedi_knight");
    public static final RegistryObject<EntityType<SaberDuelist>> JEDI_MASTER = duelist("jedi_master");
    public static final RegistryObject<EntityType<SaberDuelist>> SITH_LORD = duelist("sith_lord");

    public static java.util.List<EntityType<SaberDuelist>> duelists() {
        return java.util.List.of(ASH.get(), TIDE.get(), SCOUT.get(), JEDI_KNIGHT.get(), JEDI_MASTER.get(), SITH_LORD.get());
    }

    public static final RegistryObject<EntityType<com.pinnacle.pop.entity.BattleDroid>> B1 = ENTITIES.register("b1_battle_droid", () ->
            EntityType.Builder.of(com.pinnacle.pop.entity.BattleDroid::new, MobCategory.MONSTER)
                    .sized(.6f, 1.95f).clientTrackingRange(10).build("b1_battle_droid"));
    public static final RegistryObject<EntityType<com.pinnacle.pop.entity.SuperBattleDroid>> B2 = ENTITIES.register("b2_super_battle_droid", () ->
            EntityType.Builder.of(com.pinnacle.pop.entity.SuperBattleDroid::new, MobCategory.MONSTER)
                    .sized(1.05f, 2.23f).clientTrackingRange(10).build("b2_super_battle_droid"));
    public static final RegistryObject<EntityType<com.pinnacle.pop.entity.Droideka>> DROIDEKA = ENTITIES.register("droideka", () ->
            EntityType.Builder.of(com.pinnacle.pop.entity.Droideka::new, MobCategory.MONSTER)
                    .sized(1.15f, 1.85f).clientTrackingRange(12).build("droideka"));
    public static final RegistryObject<EntityType<com.pinnacle.pop.entity.CantinaMusician>> CANTINA_MUSICIAN = ENTITIES.register("cantina_musician", () ->
            EntityType.Builder.of(com.pinnacle.pop.entity.CantinaMusician::new, MobCategory.CREATURE)
                    .sized(.64f, 1.95f).clientTrackingRange(10).build("cantina_musician"));

    public static final RegistryObject<EntityType<TempleJedi>> TEMPLE_JEDI = ENTITIES.register("temple_jedi", () ->
            EntityType.Builder.of(TempleJedi::new, MobCategory.CREATURE).sized(.6f,1.95f)
                    .clientTrackingRange(7).noSave().noSummon().build("temple_jedi"));

    public static final RegistryObject<EntityType<com.pinnacle.pop.city.LiftCar>> LIFT_CAR = ENTITIES.register("lift_car", () ->
            EntityType.Builder.of(com.pinnacle.pop.city.LiftCar::new, MobCategory.MISC).sized(.98f,.25f)
                    .clientTrackingRange(6).updateInterval(1).noSummon().fireImmune().build("lift_car"));
    public static final RegistryObject<EntityType<NightTrain>> NIGHT_TRAIN = ENTITIES.register("night_train", () ->
            EntityType.Builder.of(NightTrain::new, MobCategory.MISC).sized(2.84f,3.5f)
                    .clientTrackingRange(6).updateInterval(1).noSave().noSummon().fireImmune().build("night_train"));

    public static final RegistryObject<EntityType<com.pinnacle.pop.entity.Starship>> STARSHIP = ENTITIES.register("starship", () ->
            EntityType.Builder.<com.pinnacle.pop.entity.Starship>of(com.pinnacle.pop.entity.Starship::new, MobCategory.MISC)
                    .sized(3.2f, 2.2f).clientTrackingRange(12).updateInterval(1).fireImmune().build("starship"));

    private static RegistryObject<EntityType<SaberDuelist>> duelist(String id) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(SaberDuelist::new, MobCategory.MONSTER)
                .sized(.63f, 1.95f).clientTrackingRange(10).build(id));
    }

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(EXAR_KUN.get(), ExarKun.attributes().build());
        event.put(BANE_SPIRIT.get(), BaneSpirit.attributes().build());
        event.put(MANDALORE_SPIRIT.get(), MandaloreSpirit.attributes().build());
        event.put(ASH_HOUND.get(), AshHound.attributes().build());
        event.put(RANCOR.get(), Rancor.attributes().build());
        event.put(TUSKEN.get(), TuskenRaider.attributes().build());
        event.put(WARDEN.get(), PitWarden.attributes().build());
        event.put(MINER.get(), WookieeMiner.attributes().build());
        event.put(ACKLAY.get(), Acklay.attributes().build());
        event.put(LAKE_TERN.get(),LakeTern.createMobAttributes().build());
        event.put(JABBA.get(),BountyActor.attributes().build());
        event.put(ASSASSIN.get(),Assassin.attributes().build());
        event.put(BOUNTY_ACTOR.get(),BountyActor.attributes().build());
        event.put(NABOO_SECURITY.get(),Constable.attributes().build());
        event.put(CORUSCANT_GUARD.get(),Constable.attributes().build());
        event.put(FIELD_CLONE.get(), FieldClone.attributes().build());
        event.put(CLONE_CREW.get(), CloneCrew.attributes().build());
        event.put(SCOUT.get(), SaberDuelist.attributes(false, 28, 1).build());
        event.put(ASH.get(), SaberDuelist.attributes(true, 62, 2).build());
        event.put(JEDI_KNIGHT.get(), SaberDuelist.attributes(false, 46, 2).build());
        event.put(JEDI_MASTER.get(), SaberDuelist.attributes(false, 100, 4).build());
        event.put(SITH_LORD.get(), SaberDuelist.attributes(true, 116, 5).build());
        event.put(TIDE.get(), SaberDuelist.attributes(false, 46, 2).build());
        event.put(B2.get(), com.pinnacle.pop.entity.SuperBattleDroid.attributes().build());
        event.put(B1.get(), com.pinnacle.pop.entity.BattleDroid.attributes().build());
        event.put(DROIDEKA.get(), com.pinnacle.pop.entity.Droideka.attributes().build());
        event.put(TEMPLE_JEDI.get(), TempleJedi.attributes().build());
        event.put(CANTINA_MUSICIAN.get(), com.pinnacle.pop.entity.CantinaMusician.attributes().build());
    }

    public static void placements(SpawnPlacementRegisterEvent event) {
        for (var type : duelists()) {
            event.register(type, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
        event.register(B2.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.pinnacle.pop.entity.BattleDroid::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(B1.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.pinnacle.pop.entity.BattleDroid::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(DROIDEKA.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.pinnacle.pop.entity.Droideka::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    public static final RegistryObject<EntityType<MeteorEntity>> METEOR = ENTITIES.register("meteor", () ->
            EntityType.Builder.<MeteorEntity>of(MeteorEntity::new, MobCategory.MISC)
                    .sized(1.6f, 1.6f)
                    .clientTrackingRange(16)   // visible from far away while it falls
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build("meteor"));
}
