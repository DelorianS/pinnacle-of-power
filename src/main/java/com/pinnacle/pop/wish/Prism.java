package com.pinnacle.pop.wish;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.Locale;

/** The temple's physical token and three purely visual equipment slots. */
public final class Prism extends Item {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PinnacleOfPower.MODID);
    public static final RegistryObject<Item> HOLOCRON = ITEMS.register("prismatic_holocron", Prism::new);

    public static void register(IEventBus bus) {
        for (Kind k : Kind.values()) k.item = ITEMS.register("prism_"+k.saveKey, () -> new Adornment(k));
        ITEMS.register(bus);
    }

    public enum Kind {
        // Both the registry paths and the worn NBT keys predate this set. The wire uses ordinal order.
        MASK("crown","Guard Mask","Jedi Temple Guard"),
        SABERS("wings","Twin Sabers","Crossed back harness"),
        DROID("wisp","Probe Droid","Hovering recon unit");
        final String saveKey;
        public final String title, description;
        private RegistryObject<Item> item;
        Kind(String saveKey,String title,String description) {
            this.saveKey=saveKey;
            this.title=title;
            this.description=description;
        }
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public Item item() { return item.get(); }
        public ItemStack stack(Finish finish) {
            var s = new ItemStack(item());
            var tag = s.getOrCreateTag();
            tag.putString("PrismGrade",finish.grade.name());
            tag.putFloat("PrismWear",finish.wear);
            tag.putInt("PrismPattern",finish.pattern);
            return s;
        }
    }

    public enum Grade {
        RARE("Rare","Ilum",55,0x57ABFF,0x8BFFFF),
        EPIC("Epic","Umbara",27,0xA882FF,0x68ECFF),
        EXALTED("Exalted","Felucia",12,0xFF73DD,0xFFE1A1),
        MYTHIC("Mythic","Dathomir",5,0xFF555C,0xFFAC5C),
        CELESTIAL("Celestial","High Republic",1,0xFFCE52,0xFFF8DA);

        public final String title, name;
        public final int chance, color, light;
        Grade(String title,String name,int chance,int color,int light) {
            this.title=title; this.name=name; this.chance=chance; this.color=color; this.light=light;
        }
        public static Grade pick(int roll) {
            for (var g : values()) if ((roll-=g.chance)<0) return g;
            throw new IllegalArgumentException("Invalid rarity roll");
        }
    }

    public record Finish(Grade grade,float wear,int pattern) {
        public Finish {
            wear=Float.isFinite(wear) ? Mth.clamp(wear,0,1) : 0;
            pattern=Mth.clamp(pattern,0,999);
        }
        public static Finish roll(RandomSource random) {
            return new Finish(Grade.pick(random.nextInt(100)),random.nextInt(1_000_000)/1_000_000f,random.nextInt(1000));
        }
        public static Finish of(ItemStack stack) {
            var tag=stack.getTag();
            if (tag!=null) for (var g : Grade.values()) if (tag.getString("PrismGrade").equals(g.name()))
                return new Finish(g,tag.getFloat("PrismWear"),tag.getInt("PrismPattern"));
            return new Finish(Grade.RARE,0,0);
        }
        public String condition() {
            return wear < .07f ? "Factory New" : wear < .15f ? "Minimal Wear" : wear < .38f ? "Field-Tested"
                    : wear < .45f ? "Well-Worn" : "Battle-Scarred";
        }
        public String number() { return String.format(Locale.ROOT,"%.6f",wear); }
        public String stamp() { return String.format(Locale.ROOT,"%03d",pattern); }

        /** Seed orders the individual enamel facets. Wear exposes dark metal beneath the finish. */
        public int tint(int index) {
            if (index==0) return grade.light;
            if (index==15) return grade.color; // Plasma and optics keep their hue through wear.
            if (index==1) return mix(grade.color,0x614F53,wear*.48f);
            int sample = Math.floorMod(pattern*41 + index*137 + (pattern ^ (index*73))*19, 997);
            int glaze = mix(grade.color,grade.light,(sample%11)/13f);
            return mix(glaze,0x474B61,Mth.clamp((wear-sample/997f)*2,0,.75f));
        }
        private static int mix(int a,int b,float f) {
            return Mth.lerpInt(f,a>>16,b>>16)<<16 | Mth.lerpInt(f,a>>8&255,b>>8&255)<<8 | Mth.lerpInt(f,a&255,b&255);
        }
    }

    private Prism() { super(new Properties().rarity(Rarity.EPIC).stacksTo(16)); }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if (player instanceof ServerPlayer p) Wishes.invite(p,hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
    @Override public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getPlayer() instanceof ServerPlayer p) Wishes.invite(p,ctx.getHand());
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.literal("One wish  •  Guard Mask, Twin Sabers or Probe Droid").withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal("Use near the Jedi Temple crystal on Coruscant.").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("South star seal   192, 85, 12").withStyle(ChatFormatting.GOLD));
    }

    private static final class Adornment extends Item {
        private final Kind kind;
        Adornment(Kind kind) { super(new Properties().stacksTo(1)); this.kind=kind; }
        @Override public Component getName(ItemStack stack) {
            var g=Finish.of(stack).grade;
            return Component.literal(g.name+" "+kind.title).withStyle(s->s.withColor(g.color));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            if (player instanceof ServerPlayer p && p.isAlive() && !p.isSpectator()) Wishes.equip(p,kind,hand);
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        }
        @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag) {
            var f=Finish.of(stack);
            lines.add(Component.literal(f.grade.title+"  •  "+f.condition()).withStyle(s->s.withColor(f.grade.color)));
            lines.add(Component.literal("Float  "+f.number()+"    Pattern  #"+f.stamp()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Use to equip or swap  •  Cosmetic").withStyle(ChatFormatting.AQUA));
            lines.add(Component.literal("/wish remove "+kind.id()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
