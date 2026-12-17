package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.naboo.Naboo;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Keep the vanilla merchant and its offers, memories and restocks on both planets. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID,value=Dist.CLIENT)
public final class HumanRenderer extends MobRenderer<Villager,CitizenModel<Villager>> {
    private static HumanRenderer current;
    private final ResourceLocation[] skins=new ResourceLocation[6];

    static void reload(EntityRendererProvider.Context context) {
        current=new HumanRenderer(context);
    }

    private HumanRenderer(EntityRendererProvider.Context context) {
        super(context,new CitizenModel<>(null),.47f);
        for (int i=0;i<skins.length;i++) skins[i]=ResourceLocation.fromNamespaceAndPath(
                PinnacleOfPower.MODID,"textures/entity/human"+(i==0?"":"_"+i)+".png");
        addLayer(new ItemInHandLayer<>(this,context.getItemInHandRenderer()));
    }

    @SubscribeEvent public static void resident(RenderLivingEvent.Pre<?,?> event) {
        if (current==null || event.getRenderer()==current || !(event.getEntity() instanceof Villager local)) return;
        var world=local.level().dimension().location();
        if (!Naboo.WORLD.equals(world) && !Coruscant.CITY.equals(world)) return;
        event.setCanceled(true);
        current.render(local,local.getYRot(),event.getPartialTick(),event.getPoseStack(),
                event.getMultiBufferSource(),event.getPackedLight());
    }

    static int appearance(Villager v) { return Math.floorMod(v.getUUID().hashCode(),6); }

    static int outfit(Villager v) {
        var job=v.getVillagerData().getProfession();
        if (job==VillagerProfession.CARTOGRAPHER) return 2;
        if (job==VillagerProfession.MASON || job==VillagerProfession.TOOLSMITH) return 4;
        if (job==VillagerProfession.CLERIC) return 3;
        if (job==VillagerProfession.LIBRARIAN) return 5;
        return Math.floorMod(v.getUUID().getMostSignificantBits(),6);
    }

    @Override public ResourceLocation getTextureLocation(Villager v) { return skins[appearance(v)]; }

    @Override protected void scale(Villager v,PoseStack pose,float partial) {
        float size=v.isBaby()?.52f:1;
        pose.scale(size,size,size);
        shadowRadius=.47f*size;
    }
}
