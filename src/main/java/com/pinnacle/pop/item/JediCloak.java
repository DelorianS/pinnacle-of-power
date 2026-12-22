package com.pinnacle.pop.item;

import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.RobePacket;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.util.List;

@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class JediCloak extends Item {
    private static final String SLOT="PinnacleRobe", STYLE="RobeStyle";
    private final int base;
    public JediCloak(String fabric) {
        super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
        base=fabric.endsWith("ash")?1:fabric.endsWith("dawn")?2:0;
    }

    // Packed appearance is all observers need. Never accept a client-supplied item or NBT.
    public record Style(int dye,int motif,int hem,int cut,boolean hood) {
        public int pack() { return dye | motif<<4 | hem<<6 | cut<<8 | (hood?1024:0); }
        public static Style read(int n) {
            return new Style((n&15)%9,((n>>4)&3)%3,((n>>6)&3)%3,((n>>8)&3)%3,(n&1024)!=0);
        }
    }

    private static CompoundTag data(Player p) {
        var root=p.getPersistentData();
        if(!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static ItemStack worn(Player p) {
        var tag=data(p);
        return tag.contains(SLOT)?ItemStack.of(tag.getCompound(SLOT)):ItemStack.EMPTY;
    }

    /** The server only stores equipped cloaks here. Patrol sight checks need no stack allocation. */
    public static boolean equipped(Player p) {
        return data(p).contains(SLOT,net.minecraft.nbt.Tag.TAG_COMPOUND);
    }

    public static int appearance(Player p) {
        var stack=worn(p);
        if(!(stack.getItem() instanceof JediCloak cloak)) return -1;
        return stack.hasTag() && stack.getTag().contains(STYLE)?Style.read(stack.getTag().getInt(STYLE)).pack():cloak.base;
    }

    private static void store(ServerPlayer p,ItemStack item) {
        if(item.isEmpty()) data(p).remove(SLOT);
        else data(p).put(SLOT,item.save(new CompoundTag()));
        sync(p);
    }

    private static final java.util.Map<ServerPlayer,SaberBelt> belts = new java.util.WeakHashMap<>();

    @SubscribeEvent public static void watchBelt(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        var belt=SaberBelt.of(p);
        if(!belt.equals(belts.get(p))) sync(p,belt);
    }

    private static void sync(ServerPlayer p) {
        sync(p,SaberBelt.of(p));
    }

    private static void sync(ServerPlayer p,SaberBelt belt) {
        belts.put(p,belt);
        Network.CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),new RobePacket.View(p.getUUID(),appearance(p),belt));
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cloak").then(Commands.literal("remove").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            if (worn(player).isEmpty()) {
                player.sendSystemMessage(Component.translatable("robe.pop.empty"));
                return 0;
            }
            change(player, -1);
            return worn(player).isEmpty() ? 1 : 0;
        })));
    }

    public static void change(ServerPlayer p,int requested) {
        var stack=worn(p);
        if(!(stack.getItem() instanceof JediCloak) || !p.isAlive() || p.isSpectator()) return;
        if(requested==-1) {
            int slot = p.getInventory().getFreeSlot();
            if (slot >= 0) {
                p.getInventory().setItem(slot, stack);
            } else if (p.getOffhandItem().isEmpty()) {
                p.setItemInHand(InteractionHand.OFF_HAND, stack);
            } else {
                p.sendSystemMessage(Component.translatable("robe.pop.full"));
                return;
            }
            store(p, ItemStack.EMPTY);
            p.containerMenu.broadcastChanges();
            p.displayClientMessage(Component.translatable("robe.pop.removed"), true);
        } else {
            int next=requested==-2?appearance(p)^1024:requested;
            if(next<0 || Style.read(next).pack()!=next) return;
            stack.getOrCreateTag().putInt(STYLE,next);
            store(p,stack);
        }
        p.level().playSound(null,p.blockPosition(),SoundEvents.ARMOR_EQUIP_LEATHER,SoundSource.PLAYERS,.55f,1.1f);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var held=player.getItemInHand(hand);
        if(player instanceof ServerPlayer p && !p.isSpectator()) {
            var previous=worn(p);
            store(p,held.copyWithCount(1));
            // Set the hand explicitly so Creative mode cannot restore the consumed item.
            p.setItemInHand(hand,previous);
            level.playSound(null,p.blockPosition(),SoundEvents.ARMOR_EQUIP_LEATHER,SoundSource.PLAYERS,.7f,.9f);
            p.displayClientMessage(Component.translatable("robe.pop.worn"), true);
            return InteractionResultHolder.consume(previous);
        }
        return InteractionResultHolder.success(held);
    }

    @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag flags) {
        lines.add(Component.translatable("law.pinnacleofpower.cover").withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
        lines.add(Component.translatable("robe.pop.use").withStyle(net.minecraft.ChatFormatting.GOLD));
    }

    @SubscribeEvent public static void migrate(TickEvent.PlayerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);
        if(chest.getItem() instanceof JediCloak && !data(p).contains(SLOT)) {
            p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY);
            store(p,chest);
        }
    }

    @SubscribeEvent public static void drops(LivingDropsEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        var stack=worn(p);
        if(stack.isEmpty()) return;
        data(p).remove(SLOT);
        var item=new ItemEntity(p.level(),p.getX(),p.getY(),p.getZ(),stack);
        item.setDefaultPickUpDelay();
        e.getDrops().add(item);
    }

    @SubscribeEvent public static void track(PlayerEvent.StartTracking e) {
        if(e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer subject)
            Network.CH.send(PacketDistributor.PLAYER.with(()->viewer),new RobePacket.View(subject.getUUID(),appearance(subject),SaberBelt.of(subject)));
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { if(e.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e) { if(e.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { if(e.getEntity() instanceof ServerPlayer p) sync(p); }
}
