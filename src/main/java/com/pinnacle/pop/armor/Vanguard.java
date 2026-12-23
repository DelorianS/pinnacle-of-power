package com.pinnacle.pop.armor;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.campaigns.FrontTrooper;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.util.Reward;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.Locale;
import java.util.WeakHashMap;

import static net.minecraft.world.item.ArmorItem.Type.*;

/** The same definitions build journal previews, earned equipment and replacement stock. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public enum Vanguard {
    TREADS(Quest.FIRST_POSTING, BOOTS, "Trail Boots", "Feather Falling II", Enchantments.FALL_PROTECTION, 2, Plating.CARBON_COTTON),
    GUARDS(Quest.FIELD_TEST, LEGGINGS, "Rally Guards", "Projectile Protection II", Enchantments.PROJECTILE_PROTECTION, 2, Plating.PLASTOID),
    SHELL(Quest.SHELL_ARMOR, CHESTPLATE, "Acklay Carapace", "Protection II", Enchantments.ALL_DAMAGE_PROTECTION, 2, Plating.DURASTEEL),
    VISOR(Quest.BREAKTHROUGH, HELMET, "Breach Visor", "Protection II", Enchantments.ALL_DAMAGE_PROTECTION, 2, Plating.PLASTOID),
    SPURS(Quest.IRON_LEGACY, BOOTS, "Taung Spurs", "Feather Falling IV", Enchantments.FALL_PROTECTION, 4, Plating.BESKAR, Plating.CARBON_COTTON),
    CROWN(Quest.SPEARHEAD, HELMET, "Siege Crown", "Protection IV", Enchantments.ALL_DAMAGE_PROTECTION, 4, Plating.BESKAR, Plating.PHRIK);

    private static final String KEY="PinnacleVanguard";
    private static final WeakHashMap<ServerPlayer,Long> ready=new WeakHashMap<>();
    public final Quest quest;
    public final String title, perk;
    public final ArmorItem.Type slot;
    private final Enchantment enchantment;
    private final int level;
    private final Plating[] plates;

    Vanguard(Quest quest, ArmorItem.Type slot, String title, String perk, Enchantment enchantment, int level, Plating... plates) {
        this.quest=quest;
        this.slot=slot;
        this.title=title;
        this.perk=perk;
        this.enchantment=enchantment;
        this.level=level;
        this.plates=plates;
    }

    public static Vanguard reward(Quest q) {
        for (var piece:values()) if (piece.quest==q) return piece;
        return null;
    }

    public int weight() { return plates.length; }
    public String tier() {
        return switch (this) {
            case TREADS, GUARDS -> "Scout";
            case SHELL, VISOR -> "Veteran";
            case SPURS, CROWN -> "Mythic";
        };
    }

    public ItemStack stack() {
        var item=Armory.piece(slot);
        item.setHoverName(Component.literal(title).withStyle(weight()==2 ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        item.getOrCreateTag().putString(KEY,name());
        for (var plate:plates) plate.install(item);
        item.enchant(enchantment,level);
        return item;
    }

    private static Vanguard read(ItemStack item) {
        if (!(item.getItem() instanceof ArmorItem armor) || !item.hasTag()) return null;
        String id=item.getTag().getString(KEY);
        for (var piece:values()) if (piece.slot==armor.getType() && piece.name().equals(id)) return piece;
        return null;
    }

    public static int equipped(Player p) {
        int score=0;
        for (var stack:p.getArmorSlots()) {
            var piece=read(stack);
            if (piece!=null) score+=piece.weight();
        }
        return score;
    }

    public static String bonus(int points) {
        return switch (points) {
            case 2 -> "Speed II for 4s";
            case 3 -> "Heal one heart";
            case 4 -> "Two absorption hearts for 8s";
            default -> "";
        };
    }

    @SubscribeEvent public static void tooltip(ItemTooltipEvent e) {
        var piece=read(e.getItemStack());
        if (piece==null) return;
        int points=e.getEntity()==null ? 0 : equipped(e.getEntity());
        var lines=e.getToolTip();
        lines.add(Component.literal(piece.tier()+"  /  Vanguard +"+piece.weight()).withStyle(ChatFormatting.GOLD));
        String memory=switch(piece) {
            case TREADS -> "The soles still carry dust from your first posting.";
            case GUARDS -> "Scored by the volley that took the first post.";
            case SHELL -> "A ridge of chitin echoes the arches of Petranaki.";
            case VISOR -> "The last assault order flickers across the glass.";
            case SPURS -> "The heart seal rang once when you stepped away.";
            case CROWN -> "Three tiny studs mark three captured posts.";
        };
        lines.add(Component.literal(memory).withStyle(ChatFormatting.GRAY,ChatFormatting.ITALIC));
        lines.add(Component.literal("Hostile kills  •  8s cooldown").withStyle(ChatFormatting.GRAY));
        for (int i=2;i<=4;i++) lines.add(Component.literal(i+"   "+bonus(i)).withStyle(
                points>=i ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        lines.add(Component.literal("Replace at /vanguard").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void rally(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator()
                || !(e.getEntity() instanceof Mob mob) || mob.getSpawnType()==MobSpawnType.SPAWNER) return;
        if (!(mob instanceof Enemy) && !(mob instanceof FrontTrooper unit && !unit.ally())) return;
        long now=p.serverLevel().getGameTime();
        if (ready.getOrDefault(p,0L)>now) return;
        int points=equipped(p);
        if (points<2) return;
        ready.put(p,now+160);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,80,1,false,false,true));
        if (points>=3) p.heal(2);
        if (points>=4 && !p.hasEffect(MobEffects.ABSORPTION) && p.getAbsorptionAmount()==0)
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,160,0,false,false,true));
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.48f,1.3f);
    }

    // A lost or broken item should not require a quest reset. No custom upgrades are duplicated.
    @SubscribeEvent public static void replacements(RegisterCommandsEvent event) {
        var command=Commands.literal("vanguard").executes(ctx -> {
            var p=ctx.getSource().getPlayerOrException();
            Reward.QUEST.send(p,"Vanguard","Replace claimed gear at base specifications. Click a price to buy.");
            for (var piece:values()) if (Quests.status(p,piece.quest)==Quests.Status.CLAIMED)
                p.sendSystemMessage(Reward.link(Component.literal(piece.title+"  •  "+piece.cost()+" credits"),
                        "/vanguard "+piece.id(),"Buy a new "+piece.title));
            return 1;
        });
        for (var piece:values()) command.then(Commands.literal(piece.id()).executes(ctx -> {
            var p=ctx.getSource().getPlayerOrException();
            if (!p.isAlive() || p.isSpectator() || Quests.status(p,piece.quest)!=Quests.Status.CLAIMED) return 0;
            if (p.getInventory().getFreeSlot()<0 || !Credits.spend(p,piece.cost())) {
                Reward.QUEST.send(p,piece.title,"Requires an empty slot and "+piece.cost()+" credits.");
                return 0;
            }
            ItemHandlerHelper.giveItemToPlayer(p,piece.stack());
            Reward.LOOT.send(p,piece.title,"Reissued for "+piece.cost()+" credits");
            return 1;
        }));
        event.getDispatcher().register(command);
    }

    private int cost() { return weight()==2 ? 900 : 350; }
    private String id() { return name().toLowerCase(Locale.ROOT); }
}
