package com.pinnacle.pop.quest;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.SaberItem;
import com.pinnacle.pop.registry.Arsenal;
import com.pinnacle.pop.registry.QuestSounds;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.util.Reward;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Supplier;

/** Issue flags use stable names. The wire mask is only for the current journal view. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public enum WeaponCache {
    KNIFE(Quest.FIRST_POSTING, "Dust Cutter", 250, "star_wars_expansion:vibroblade", () -> Items.IRON_SWORD,
            "A dockhand filed seven notches into the grip. One for every berth he escaped.",
            "Opening cut • +3 damage against full-health enemies."),
    RIFLE(Quest.FIELD_TEST, "Picket Line", 300, "", Arsenal.E11_BLASTER,
            "The quartermaster bored a second cooling channel through a captured E-11.",
            "Sustained fire • Each shot builds 3 less heat."),
    GUILD(Quest.MATCHED_PAIR, "Dead Letter", 550, "star_wars_expansion:ee_3", Arsenal.DL44_BLASTER,
            "Gingar scratched the last owner's name off the stock. His contract is still open.",
            "Soft landing • Use a field ability while holding this to gain Slow Falling for 5s."),
    RUNNER(Quest.STEADY_ROUTE, "False Bottom", 550, "", Arsenal.DL44_BLASTER,
            "A customs seal covers the spare power cell. The inspector signed it himself.",
            "Cold draw • +4 damage when fired at zero heat."),
    STAFF(Quest.SHIELD_BREAKER, "Static Rod", 600, "star_wars_expansion:magnaguard_staff", () -> Items.DIAMOND_SWORD,
            "An arena mechanic wound a shattered shield coil around the haft.",
            "Concussion • Melee hits slow hostile targets for 2s."),
    LIGHT(Quest.STORM_OVER_KAMINO, "Rainkeeper", 850, "", () -> Sabers.Design.SOLSTICE.item.get(),
            "The clones etched the coordinates of the last dry platform under the switch.",
            "Resolve • Lit melee hits restore 3 mana, once per second."),
    DARK(Quest.NO_MASTERS, "Quietus", 850, "", () -> Sabers.Design.CINDERWAKE.item.get(),
            "The casing holds a whisper from the Ashen Gate. It grows louder near death.",
            "Execute • Lit melee hits deal +4 damage below 30% enemy health."),
    LANCE(Quest.PRISON_BREAK, "Shift Change", 850, "", Arsenal.AURORA,
            "The miners knew every angle in the tunnels. Their captors never saw the shooter.",
            "Bank shot • Fully charged bolts ricochet once."),
    EDGE(Quest.IRON_LEGACY, "Clan's Reckoning", 1200, "swplanets:darksaber", () -> Items.NETHERITE_SWORD,
            "An old clan challenge runs down the spine. Stand alone and break the line.",
            "Duel • +5 melee damage if no second hostile is within 6m of you."),
    SCOPE(Quest.SPEARHEAD, "Last Horizon", 1500, "", Arsenal.DLT19X_SNIPER,
            "Three posts triangulated the shot. The officer fell before the signal arrived.",
            "Long watch • Fully aimed shots deal +6 damage to mobs beyond 18m.");

    private static final java.util.Map<ServerPlayer,Long> focus=new java.util.WeakHashMap<>();
    private static final String KEY="PinnacleCache";
    public final Quest quest;
    public final String title, lore, perk, optional;
    public final int price;
    private final Supplier<? extends Item> fallback;

    WeaponCache(Quest quest,String title,int price,String optional,Supplier<? extends Item> fallback,String lore,String perk) {
        this.quest=quest;
        this.title=title;
        this.price=price;
        this.optional=optional;
        this.fallback=fallback;
        this.lore=lore;
        this.perk=perk;
    }

    public static WeaponCache forQuest(Quest q) {
        for (var cache:values()) if (cache.quest==q) return cache;
        return null;
    }

    public String tier() { return price>=1200 ? "Mythic" : price>=550 ? "Veteran" : "Scout"; }

    public ItemStack stack() {
        var id=optional.isEmpty() ? null : ResourceLocation.tryParse(optional);
        Item item=id!=null && ForgeRegistries.ITEMS.containsKey(id) ? ForgeRegistries.ITEMS.getValue(id) : fallback.get();
        var stack=new ItemStack(item);
        stack.getOrCreateTag().putString(KEY,name());
        stack.setHoverName(Component.literal(title).withStyle(price>=1200 ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        if (item==Items.IRON_SWORD || item==Items.NETHERITE_SWORD || item==Items.DIAMOND_SWORD)
            stack.enchant(Enchantments.UNBREAKING,2);
        return stack;
    }

    public static WeaponCache read(ItemStack stack) {
        if (!stack.hasTag() || !stack.getTag().contains(KEY)) return null;
        String name=stack.getTag().getString(KEY);
        for (var cache:values()) if (cache.name().equals(name)) return cache;
        return null;
    }

    public int mask() { return 1<<ordinal(); }
    static int issued(ServerPlayer p) {
        int mask=0;
        var data=Quests.data(p);
        for (var cache:values()) if (data.getBoolean("issued_"+cache.name())) mask|=cache.mask();
        return mask;
    }

    static boolean issue(ServerPlayer p,Quest q,boolean replacement) {
        var cache=forQuest(q);
        if (cache==null || Quests.status(p,q)!=Quests.Status.CLAIMED || !p.isAlive() || p.isSpectator()) return false;
        var data=Quests.data(p);
        String flag="issued_"+cache.name();
        // Never interpret a repeated free-issue packet as consent to spend credits.
        if (data.getBoolean(flag)!=replacement) return false;
        if (p.getInventory().getFreeSlot()<0 || replacement && !Credits.spend(p,cache.price)) {
            Reward.QUEST.send(p,cache.title,replacement ? "Free a slot and bring "+cache.price+" credits." : "Free an inventory slot.");
            return false;
        }
        data.putBoolean(flag,true);
        ItemHandlerHelper.giveItemToPlayer(p,cache.stack());
        if (replacement) Reward.LOOT.send(p,cache.title,"Reissued   •   −"+cache.price+" credits");
        p.playNotifySound(QuestSounds.CLAIM.get(),SoundSource.PLAYERS,.65f,1.1f);
        Quests.sync(p,false);
        return true;
    }

    @SubscribeEvent public static void tooltip(ItemTooltipEvent e) {
        var cache=read(e.getItemStack());
        if (cache==null) return;
        var lines=e.getToolTip();
        lines.add(Component.literal(cache.tier()+"  •  "+cache.quest.title).withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal(cache.perk).withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal(cache.lore).withStyle(ChatFormatting.GRAY,ChatFormatting.ITALIC));
    }

    // Only melee hits, never a power, projectile or an attack swapped in after firing.
    @SubscribeEvent public static void cut(LivingDamageEvent e) {
        var source=e.getSource();
        if (e.getAmount()<=0 || !(source.getEntity() instanceof ServerPlayer p)
                || source.getDirectEntity()!=p || !source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                || source.is(DamageTypeTags.IS_PROJECTILE)) return;
        var stack=p.getMainHandItem();
        var cache=read(stack);
        LivingEntity target=e.getEntity();
        if (cache==null || !Technique.hostile(p,target) || stack.getItem() instanceof SaberItem && !SaberItem.lit(stack)) return;
        switch (cache) {
            case KNIFE -> { if (target.getHealth()>=target.getMaxHealth()) e.setAmount(e.getAmount()+3); }
            case STAFF -> target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,40,1,false,false,true));
            case LIGHT -> {
                if (focus.getOrDefault(p,0L)<=p.level().getGameTime()) {
                    com.pinnacle.pop.power.PowerManager.grantMana(p,3,0,false);
                    focus.put(p,p.level().getGameTime()+20);
                }
            }
            case DARK -> { if (target.getHealth()<target.getMaxHealth()*.3f) e.setAmount(e.getAmount()+4); }
            case EDGE -> {
                if (p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(6),
                        m -> m!=target && m.distanceToSqr(p)<=36 && Technique.hostile(p,m)).isEmpty())
                    e.setAmount(e.getAmount()+5);
            }
            default -> {}
        }
    }
}
