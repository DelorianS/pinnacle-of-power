package com.pinnacle.pop.wish;

import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.quest.Deed;
import com.pinnacle.pop.quest.JediHolocron;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.PrismVigil;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Galaxy;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.pinnacle.pop.wish.Prism.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class WishTests {
    private static ServerPlayer visitor(ServerLevel level) {
        var p=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Watcher"));
        p.connection=new ServerGamePacketListenerImpl(p.server,new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        },p);
        p.setGameMode(GameType.SURVIVAL);
        p.moveTo(192.5,85,12.5,180,-18);
        level.addNewPlayer(p);
        return p;
    }

    @GameTest(template="arena",batch="wishes")
    public static void finishAndNetwork(GameTestHelper h) {
        int[] counts=new int[Grade.values().length];
        for (int i=0;i<100;i++) counts[Grade.pick(i).ordinal()]++;
        for (var g:Grade.values()) h.assertTrue(counts[g.ordinal()]==g.chance,"Exact displayed odds "+g);
        float[] edges={0,.07f,.15f,.38f,.45f};
        var labels=new java.util.HashSet<String>();
        for (float edge:edges) labels.add(new Finish(Grade.RARE,edge,0).condition());
        h.assertTrue(labels.size()==5,"Five distinct wear bands");
        var f=new Finish(Grade.MYTHIC,.123456f,973);
        h.assertTrue(f.tint(3)!=new Finish(f.grade(),.99f,f.pattern()).tint(3),"Wear changes finish");
        h.assertTrue(f.tint(3)!=new Finish(f.grade(),f.wear(),51).tint(3),"Seed changes facet");
        var wire=new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var k:Kind.values()) {
                var m=new WishWire.Reveal(UUID.randomUUID(),84,h.getLevel().getSharedSpawnPos().getCenter(),k.stack(f));
                WishWire.write(m,wire);
                var read=WishWire.read(wire);
                h.assertTrue(read.owner().equals(m.owner()) && read.origin().equals(m.origin()) && read.start()==84
                        && read.reward().is(k.item()) && f.equals(Finish.of(read.reward())) && !wire.isReadable(),"Reveal round trip "+k);
            }
        } finally { wire.release(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="wishes")
    public static void legacyWardrobe(GameTestHelper h) {
        var p=visitor(h.getLevel());
        try {
            // Build the previous version's NBT directly, independent of the current registry helpers.
            String[] old={"crown","wings","wisp"};
            Kind[] replacements={Kind.MASK,Kind.SABERS,Kind.DROID};
            var wardrobe=new CompoundTag();
            var root=p.getPersistentData();
            if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
            root.getCompound(Player.PERSISTED_NBT_TAG).put("PrismaticWishes",wardrobe);
            for (int i=0;i<old.length;i++) {
                var stack=new CompoundTag();
                stack.putString("id","pinnacleofpower:prism_"+old[i]);
                stack.putByte("Count",(byte)1);
                var finish=new CompoundTag();
                finish.putString("PrismGrade","MYTHIC");
                finish.putFloat("PrismWear",.056789f);
                finish.putInt("PrismPattern",790+i);
                stack.put("tag",finish);
                wardrobe.put(old[i],stack);
            }
            for (int i=0;i<old.length;i++) {
                var kind=replacements[i];
                var item=Wishes.worn(p,kind);
                h.assertTrue(kind.ordinal()==i && item.is(kind.item()),"Stable slot and network order for "+old[i]);
                h.assertTrue(Finish.of(item).equals(new Finish(Grade.MYTHIC,.056789f,790+i)),"Preserve "+old[i]+" finish");
                h.assertTrue(item.getHoverName().getString().equals("Dathomir "+kind.title),"Updated display name");
                h.assertTrue(Wishes.remove(p,kind)==1 && !wardrobe.contains(old[i]),"Remove old "+old[i]);
                h.assertTrue(ItemStack.matches(p.getInventory().getItem(i),item),"Return exact "+kind.title);
            }
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="wishes")
    public static void specialRewards(GameTestHelper h) {
        var p=visitor(h.getLevel());
        try {
            h.assertTrue(!Quests.claim(p,Quest.QUIET_LIGHT),"No unearned reward");
            Quests.record(p,Deed.PRISM_FOCUS);
            for (int i=0;i<36;i++) p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
            h.assertTrue(!Quests.claim(p,Quest.QUIET_LIGHT),"Keep claimable with a full inventory");
            p.setGameMode(GameType.CREATIVE);
            h.assertTrue(!Quests.claim(p,Quest.QUIET_LIGHT),"Creative overflow must not void a reward");
            p.setGameMode(GameType.SURVIVAL);
            p.getInventory().clearContent();
            h.assertTrue(Quests.claim(p,Quest.QUIET_LIGHT) && !Quests.claim(p,Quest.QUIET_LIGHT),"Study pays once");
            for (int i=0;i<4;i++) Quests.record(p,Deed.PRISM_STAR);
            h.assertTrue(Quests.claim(p,Quest.FOUR_REFLECTIONS),"Complete the circuit");
            for (int n=0;n<2;n++) {
                for (int i=0;i<12;i++) Quests.record(p,Deed.BATTLE_DROID);
                h.assertTrue(Quests.claim(p,Quest.PRISM_SENTINEL) && !Quests.claim(p,Quest.PRISM_SENTINEL),"Fresh patrol needed");
            }
            h.assertTrue(p.getInventory().countItem(HOLOCRON.get())==4 && p.getInventory().countItem(JediHolocron.ITEM.get())==6,
                    "Four wishes, one ordinary series bonus");
            h.assertTrue(Wishes.invite(p,MAIN_HAND)==0,"No overworld wishes");
        } finally { p.discard(); }
        h.succeed();
    }

    @GameTest(template="arena",batch="wishes",timeoutTicks=220)
    public static void crystalAndDelivery(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var p=visitor(level);
        var other=visitor(level);
        h.assertTrue(Wishes.atCrystal(p),"Generated crystal landmark");
        var step=new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p);
        p.setShiftKeyDown(true);
        for(int i=0;i<50;i++) PrismVigil.tick(step);
        p.setShiftKeyDown(false);
        PrismVigil.tick(step);
        p.setShiftKeyDown(true);
        for(int i=0;i<10;i++) PrismVigil.tick(step);
        h.assertTrue(Quests.progress(p,Quest.QUIET_LIGHT)==0,"Releasing sneak breaks the hold");
        for(int i=0;i<50;i++) PrismVigil.tick(step);
        h.assertTrue(Quests.status(p,Quest.QUIET_LIGHT)==Quests.Status.READY,"South seal meditation");
        for(int[] stop:new int[][]{{204,0,90},{192,-12,0},{180,0,-90},{192,12,180}}) {
            p.moveTo(stop[0]+.5,85,stop[1]+.5,stop[2],-18);
            for(int i=0;i<30;i++) PrismVigil.tick(step);
        }
        h.assertTrue(Quests.status(p,Quest.FOUR_REFLECTIONS)==Quests.Status.READY,"Four stars in order");
        p.setShiftKeyDown(false);
        p.setItemInHand(MAIN_HAND,new ItemStack(JediHolocron.ITEM.get()));
        h.assertTrue(Wishes.invite(p,MAIN_HAND)==0,"Ordinary Holocron stays independent");
        p.setItemInHand(MAIN_HAND,new ItemStack(HOLOCRON.get(),2));
        var far=new WishWire.Choice(Wishes.invite(p,MAIN_HAND),Kind.MASK);
        p.moveTo(192.5,85,34.5);
        Wishes.confirm(p,far);
        h.assertTrue(p.getMainHandItem().getCount()==2,"Walking away cancels without payment");
        p.moveTo(192.5,85,12.5);
        var swap=new WishWire.Choice(Wishes.invite(p,MAIN_HAND),Kind.SABERS);
        var token=p.getMainHandItem();
        p.setItemInHand(MAIN_HAND,new ItemStack(Items.STICK));
        Wishes.confirm(p,swap);
        p.setItemInHand(MAIN_HAND,token);
        Wishes.confirm(p,swap);
        h.assertTrue(token.getCount()==2,"Swapping items invalidates the invitation");
        var choice=new WishWire.Choice(Wishes.invite(p,MAIN_HAND),Kind.DROID);
        Wishes.confirm(p,choice);
        Wishes.confirm(p,choice);
        other.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(HOLOCRON.get()));
        h.assertTrue(Wishes.invite(other,InteractionHand.OFF_HAND)==0,"Second visitor cannot overlap the ritual");
        h.assertTrue(token.getCount()==1 && p.getInventory().countItem(Kind.DROID.item())==0,"Single payment, no early reveal");
        for(int i=1;i<36;i++) p.getInventory().setItem(i,new ItemStack(Items.STONE,64));
        var sealed=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("PrismaticWishes");
        var original=ItemStack.of(sealed.getCompound("Offering"));
        var saved=p.saveWithoutId(new CompoundTag()).copy();
        sealed.remove("Offering");
        p.load(saved);
        h.runAfterDelay(Wishes.DELIVERY+3,()->{
            var restored=p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound("PrismaticWishes");
            h.assertTrue(restored.contains("Offering"),"Keep reserved item across save/load with full inventory");
            p.getInventory().setItem(4,ItemStack.EMPTY);
            var tick=new TickEvent.PlayerTickEvent(TickEvent.Phase.END,p);
            Wishes.tick(tick);
            Wishes.tick(tick);
            var result=p.getInventory().getItem(4);
            h.assertTrue(p.getInventory().countItem(Kind.DROID.item())==1 && ItemStack.matches(result,original),"Deliver exact roll once");
            p.getInventory().selected=4;
            Wishes.equip(p,Kind.DROID,MAIN_HAND);
            h.assertTrue(ItemStack.matches(Wishes.worn(p,Kind.DROID),original) && p.getMainHandItem().isEmpty(),"Worn in separate slot");
            h.assertTrue(Wishes.remove(p,Kind.DROID)==1 && Wishes.remove(p,Kind.DROID)==0
                    && ItemStack.matches(p.getMainHandItem(),original),"Restore same cosmetic exactly once");
            p.discard();
            other.discard();
            h.succeed();
        });
    }
}
