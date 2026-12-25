package com.pinnacle.pop.space;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.armor.Armory;
import com.pinnacle.pop.bespin.Bespin;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.NightLine;
import com.pinnacle.pop.geonosis.Geonosis;
import com.pinnacle.pop.entity.Starship.Hull;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.life.Inhabitant;
import com.pinnacle.pop.life.Species;
import com.pinnacle.pop.mandalore.Mandalore;
import com.pinnacle.pop.mmo.GalacticLevel;
import com.pinnacle.pop.naboo.Naboo;
import com.pinnacle.pop.planet.TatooineTowns;
import com.pinnacle.pop.registry.SpaceRegistry;
import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.trials.TrialGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Dockside counters share the existing exchange, including its credit and customs checks. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class PortMarkets {
    public record Port(String name, BlockPos landing, Item specialty, int price, Item supply, int cost) {}
    private static final Map<ResourceLocation,Port> PORTS=Map.of(
            TatooineTowns.WORLD,new Port("Twin Suns Bazaar",TatooineTowns.APPROACH.south(9),Items.WATER_BUCKET,28,Items.COOKED_RABBIT,8),
            Coruscant.CITY,new Port("Skyport Exchange",Coruscant.PORT,Items.COMPASS,38,Items.CLOCK,58),
            Naboo.WORLD,new Port("Theed Greenmarket",Naboo.PORT,Items.HONEY_BOTTLE,14,Items.GOLDEN_CARROT,19),
            Bespin.WORLD,new Port("Cloud City Outfitters",Bespin.PORT,Items.SPYGLASS,44,Items.SCAFFOLDING,4),
            Geonosis.WORLD,new Port("Arena Salvage",Geonosis.PORT,Items.SHIELD,46,Items.IRON_AXE,39),
            Kessel.WORLD,new Port("Shift Market",Kessel.PORT,Items.IRON_PICKAXE,32,Items.LADDER,3),
            Mandalore.WORLD,new Port("Clan Quartermaster",Mandalore.PORT,Items.IRON_CHESTPLATE,92,Items.ANVIL,175),
            TrialGenerator.ILUM,new Port("Glacier Outpost",new BlockPos(0,96,32),Items.LEATHER_BOOTS,22,Items.POWDER_SNOW_BUCKET,40));

    private record FighterOffer(ResourceLocation world, Hull hull, int price) {}
    private static final List<FighterOffer> FIGHTERS=List.of(
            new FighterOffer(Coruscant.CITY,Hull.XWING,3800),
            new FighterOffer(Bespin.WORLD,Hull.TIE,3200),
            new FighterOffer(TrialGenerator.ILUM,Hull.SNOWSPEEDER,2100),
            new FighterOffer(TatooineTowns.WORLD,Hull.Y_WING,3400),
            new FighterOffer(Naboo.WORLD,Hull.N1,4100),
            new FighterOffer(Kessel.WORLD,Hull.UMBARAN,4600),
            new FighterOffer(Coruscant.CITY,Hull.ARC_170,5200),
            new FighterOffer(TrialGenerator.ILUM,Hull.DELTA_7B,4800),
            new FighterOffer(Geonosis.WORLD,Hull.Z95,2900));

    public static Port port(ResourceLocation id) { return PORTS.get(id); }

    static void stock(Player player,List<Exchange.Offer> offers) {
        var id=player.level().dimension().location();
        Port port=port(id);
        if (port==null) return;
        var local=new ArrayList<Exchange.Offer>();
        add(local,offers,SpaceRegistry.NUTRITION_BAR.get(),6);
        add(local,offers,port.specialty,port.price);
        add(local,offers,port.supply,port.cost);
        add(local,offers,Items.TORCH,2);
        add(local,offers,Items.REDSTONE,5);
        add(local,offers,Items.MILK_BUCKET,26);
        for (var listing:FIGHTERS) {
            if (listing.world.equals(id) && listing.hull.available())
                add(local,offers,ForgeRegistries.ITEMS.getValue(listing.hull.item),listing.price);
        }
        if (player instanceof ServerPlayer p) armory(p,id,local,offers);
        offers.addAll(0,local);
    }

    // Rebuilt by Exchange.find on every purchase, including requests from an old market screen.
    private static void armory(ServerPlayer p, ResourceLocation id, List<Exchange.Offer> local, List<Exchange.Offer> offers) {
        int level=GalacticLevel.at(GalacticLevel.total(p)).level();
        if (id.equals(TatooineTowns.WORLD)) {
            add(local,offers,Armory.CARBON_COTTON.get(),24);
            suit(local,offers,"star_wars_expansion:skiff_armor",75);
        } else if (id.equals(Naboo.WORLD)) {
            add(local,offers,Armory.PLASTOID.get(),55);
            if (level>=3) suit(local,offers,"star_wars_expansion:naboo_royal_guard_armor",120);
        } else if (id.equals(Coruscant.CITY)) {
            add(local,offers,Armory.PLASTOID.get(),55);
            if (level>=3) suit(local,offers,"star_wars_expansion:clone_armor",125);
            if (Campaign.defended(p)) suit(local,offers,"star_wars_expansion:clone_armor_501",240);
            if (Campaign.sith(p)) suit(local,offers,"star_wars_expansion:fallen_sith_armor",360);
        } else if (id.equals(Bespin.WORLD)) {
            if (level>=4) suit(local,offers,"swplanets:stormtrooper",145);
        } else if (id.equals(Geonosis.WORLD) || id.equals(Kessel.WORLD)) {
            if (level>=5) {
                add(local,offers,Armory.DURASTEEL.get(),110);
                suit(local,offers,"pinnacleofpower:durasteel",245);
            }
            if (id.equals(Geonosis.WORLD) && Campaign.defended(p))
                suit(local,offers,"star_wars_expansion:clone_armor_212",240);
            if (id.equals(Kessel.WORLD) && level>=8) suit(local,offers,"star_wars_expansion:heavy_combat_armor",290);
        } else if (id.equals(TrialGenerator.ILUM)) {
            add(local,offers,Armory.CARBON_COTTON.get(),24);
            if (Campaign.jediKnight(p)) suit(local,offers,"star_wars_expansion:jedi_temple_guard_armor",340);
        } else if (id.equals(Mandalore.WORLD) && Mandalore.wins(p)>0) {
            add(local,offers,Armory.BESKAR.get(),650);
            suit(local,offers,"swplanets:beskar_armor",650);
            suit(local,offers,"star_wars_expansion:beskar_armor",720);
        }
    }

    // Expansion sets often omit boots. SW Planets calls its trooper helmet a mask.
    private static void suit(List<Exchange.Offer> local, List<Exchange.Offer> offers, String prefix, int price) {
        for (var type : ArmorItem.Type.values()) {
            String part=type==ArmorItem.Type.HELMET && prefix.equals("swplanets:stormtrooper") ? "mask" : type.getName();
            var key=ResourceLocation.parse(prefix+"_"+part);
            if (!ForgeRegistries.ITEMS.containsKey(key)) continue;
            Item item=ForgeRegistries.ITEMS.getValue(key);
            if (item instanceof ArmorItem armor && armor.getType()==type)
                add(local,offers,item,switch (type) {
                    case CHESTPLATE -> price*2;
                    case LEGGINGS -> price*3/2;
                    default -> price;
                });
        }
    }

    static void shop(NightLine.Stop stop,List<Exchange.Offer> offers) {
        if (stop==null) return;
        var local=new ArrayList<Exchange.Offer>();
        switch (stop) {
            case DINER -> {
                supply(local,offers,Items.WHEAT,2);
                supply(local,offers,Items.BEEF,4);
                supply(local,offers,Items.SUGAR,1);
                special(local,offers,Items.COOKED_BEEF,12);
                special(local,offers,Items.RABBIT_STEW,15);
                special(local,offers,Items.PUMPKIN_PIE,9);
                special(local,offers,Items.HONEY_BOTTLE,14);
            }
            case RELAY -> {
                supply(local,offers,Items.COPPER_INGOT,2);
                supply(local,offers,Items.IRON_INGOT,5);
                supply(local,offers,Items.QUARTZ,3);
                special(local,offers,Items.PISTON,29);
                special(local,offers,Items.REPEATER,22);
                special(local,offers,Items.HOPPER,65);
                special(local,offers,Items.OBSERVER,32);
            }
            case CANOPY -> {
                supply(local,offers,Items.BONE,3);
                supply(local,offers,Items.CACTUS,2);
                supply(local,offers,Items.CLAY_BALL,1);
                special(local,offers,Items.MOSS_BLOCK,8);
                special(local,offers,Items.GLOW_BERRIES,12);
                special(local,offers,Items.FLOWERING_AZALEA,24);
                special(local,offers,Items.BONE_MEAL,6);
            }
            case ORBIT -> {
                supply(local,offers,Items.LAPIS_LAZULI,3);
                supply(local,offers,Items.GOLD_INGOT,10);
                supply(local,offers,Items.EMERALD,18);
                special(local,offers,Items.AMETHYST_SHARD,18);
                special(local,offers,Items.SPYGLASS,44);
                special(local,offers,Items.GLOW_INK_SAC,16);
                special(local,offers,Items.TINTED_GLASS,36);
            }
        }
        special(local,offers,SpaceRegistry.NUTRITION_BAR.get(),6);
        offers.clear();
        offers.addAll(local);
    }

    private static void special(List<Exchange.Offer> local,List<Exchange.Offer> offers,Item item,int price) {
        for (var offer:offers) if (offer.item()==item && offer.buying()) {
            local.add(offer);
            return;
        }
        add(local,offers,item,price);
    }

    private static void supply(List<Exchange.Offer> local,List<Exchange.Offer> offers,Item item,int price) {
        for (var offer:offers) if (offer.item()==item) {
            if (offer.buying() && offer.price()<=price) return;
            if (!offer.buying()) price=Math.min(price,offer.price());
        }
        local.add(new Exchange.Offer(item,price,false));
    }

    public static String dish(Item item) {
        if (item==Items.COOKED_BEEF) return "Nerf Steak";
        if (item==Items.RABBIT_STEW) return "Night Shift Stew";
        if (item==Items.PUMPKIN_PIE) return "Sunset Slice";
        if (item==Items.HONEY_BOTTLE) return "Amber Fizz";
        return null;
    }

    // Respect configured buy prices and avoid adding a cheaper source of sellable goods.
    private static void add(List<Exchange.Offer> local,List<Exchange.Offer> offers,Item item,int price) {
        for (var offer:offers) if (offer.item()==item && (offer.buying() || offer.price()>=price)) return;
        local.add(new Exchange.Offer(item,price,true));
    }

    public static BlockPos anchor(ServerLevel level,Port port) {
        return level.dimension().location().equals(TatooineTowns.WORLD)
                ? port.landing.atY(TatooineTowns.portFloor(level)+1) : port.landing;
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
                || p.tickCount%20!=11 || p.isSpectator() || !p.isAlive()) return;
        var level=p.serverLevel();
        Port port=port(level.dimension().location());
        if (port==null || port.landing.distManhattan(p.blockPosition().atY(port.landing.getY()))>58) return;
        var origin=anchor(level,port);
        if (!origin.closerToCenterThan(p.position(),44)) return;
        var trader=ensure(level,port,origin);
        if (trader!=null && p.distanceToSqr(trader)<625)
            level.sendParticles(p,ParticleTypes.WAX_OFF,false,trader.getX(),trader.getY()+2.18,trader.getZ(),4,.32,.09,.32,.01);
    }

    static Inhabitant ensure(ServerLevel level,Port port,BlockPos origin) {
        var uuid=UUID.nameUUIDFromBytes(("pinnacle:market/"+level.dimension().location()).getBytes(StandardCharsets.UTF_8));
        if (level.getEntity(uuid) instanceof Inhabitant broker) return broker;
        // Test a few unobstructed pitches beside the flight lane, including in old saves.
        for (int dx:new int[]{6,-6,4,-4,3,-3}) for (int dz:new int[]{-3,3,0})
            for (int dy:new int[]{0,1,-1,2,-2,3}) {
                var at=origin.offset(dx,dy,dz);
                if (!level.isPositionEntityTicking(at) || !level.getBlockState(at.below()).isFaceSturdy(level,at.below(),Direction.UP)
                        || !level.getFluidState(at).isEmpty() || !level.getFluidState(at.above()).isEmpty()
                        || !level.noCollision(new AABB(at).expandTowards(0,1,0).deflate(.03))) continue;
                var vendor=Species.ORRI_BROKER.type().create(level);
                if (vendor==null) return null;
                vendor.setUUID(uuid);
                vendor.setCustomName(Component.literal("§6✦ §f"+port.name+" §b• §7Trade"));
                vendor.setCustomNameVisible(true);
                vendor.setPersistenceRequired();
                vendor.setInvulnerable(true);
                vendor.setNoAi(true);
                vendor.addTag("pop_port_market");
                float yaw=(float)Math.toDegrees(Math.atan2(dx,-dz));
                vendor.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,yaw,0);
                vendor.setYHeadRot(yaw);
                vendor.setYBodyRot(yaw);
                return level.addFreshEntity(vendor) ? vendor : null;
            }
        return null;
    }
    private PortMarkets() {}
}
