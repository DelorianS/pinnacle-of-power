package com.pinnacle.pop.bounty;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** The public palace contact shares the server's existing acceptance and payout checks. */
public final class Jabba extends BountyActor implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final ResourceLocation VOICE = ResourceLocation.fromNamespaceAndPath("star_wars_expansion","hutt_idle");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int nextVoice;

    public Jabba(EntityType<? extends Jabba> type, Level level) {
        super(type,level);
    }

    @Override protected void greet() {
        if (tickCount < nextVoice) return;
        nextVoice = tickCount + 85;
        var voice = ForgeRegistries.SOUND_EVENTS.getValue(VOICE);
        playSound(voice == null ? species().speech(random.nextInt(3)) : voice, .9f,
                (voice == null ? .67f : .96f) + .05f*random.nextFloat());
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"court",4,state -> state.setAndContinue(IDLE)));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
