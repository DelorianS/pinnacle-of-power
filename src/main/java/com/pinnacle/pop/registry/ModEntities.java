package com.pinnacle.pop.registry;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.entity.MeteorEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PinnacleOfPower.MODID);

    public static final RegistryObject<EntityType<MeteorEntity>> METEOR = ENTITIES.register("meteor", () ->
            EntityType.Builder.<MeteorEntity>of(MeteorEntity::new, MobCategory.MISC)
                    .sized(1.6f, 1.6f)
                    .clientTrackingRange(16)   // visible from far away while it falls
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build("meteor"));
}
