package com.pinnacle.pop.mandalore;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.registry.ModEntities;
import com.pinnacle.pop.util.Reward;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.WeakHashMap;

/** The three oaths and the revival are personal. Only an active duel occupies the court. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID)
public final class Mandalore {
    public static final ResourceLocation WORLD = ResourceLocation.fromNamespaceAndPath(PinnacleOfPower.MODID,"mandalore");
    public static final ResourceLocation ORBIT = WORLD.withPath("mandalore_orbit");
    public static final BlockPos PORT = new BlockPos(0,81,40);
    static final Vec3 HEART = new Vec3(.5,81,.5);
    private static final String PATH = "mandalore";
    private static final WeakHashMap<ServerPlayer,Integer> kneeling = new WeakHashMap<>();

    public record Seal(String name, int x, int z, String memory) {
        Vec3 point() { return HEART.add(x,0,z); }
    }
    private static final Seal[] SEALS = {
            new Seal("West seal",-13,0,"My people found a world of stone. We gave it our name."),
            new Seal("East seal",13,0,"A thousand banners fell. The clans fought on under one mask."),
            new Seal("North seal",0,-13,"I went alone to meet the Jedi. I left my spear in the dust."),
            new Seal("Heart seal",0,0,"You have called me back. Now show me how your age fights.")
    };
    public static Seal seal(int n) { return SEALS[Mth.clamp(n,0,3)]; }

    private static CompoundTag data(Player p) { return PowerData.root(p).getCompound(PATH); }
    private static void save(ServerPlayer p, String key, int value) {
        var tag = data(p);
        tag.putInt(key,value);
        PowerData.root(p).put(PATH,tag);
        Quests.refresh(p);
    }
    private static int step(Player p) { return Mth.clamp(data(p).getInt("step"),0,4); }
    public static int oaths(Player p) { return Math.min(3,step(p)); }
    public static boolean awake(Player p) { return step(p)==4; }
    public static int wins(Player p) { return data(p).getInt("wins"); }

    @SubscribeEvent public static void copy(PlayerEvent.Clone event) {
        var old = data(event.getOriginal());
        if (!old.isEmpty()) PowerData.root(event.getEntity()).put(PATH,old.copy());
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mandalore")
                .executes(ctx -> { guide(ctx.getSource().getPlayerOrException()); return 1; })
                .then(Commands.literal("duel")
                        .executes(ctx -> challenge(ctx.getSource().getPlayerOrException()) ? 1 : 0)));
    }

    private static void guide(ServerPlayer p) {
        if (awake(p)) {
            var invitation = Reward.VICTORY.line("Mandalore", Component.literal("Heart seal  •  0, 0 on foot  •  [Challenge]"))
                    .append(Component.literal("  /mandalore duel").withStyle(s -> s.withColor(0xffcf70)));
            p.sendSystemMessage(Reward.link(invitation,"/mandalore duel","Stand on the heart seal to begin a solo duel"));
        } else {
            Seal s = seal(step(p));
            Reward.QUEST.send(p,"The Last Taung", "Mandalore  •  " + s.name + "  •  " + s.x + ", " + s.z
                    + "  •  Hold Sneak for " + (step(p)==3 ? 3 : 2) + "s");
        }
    }

    @SubscribeEvent public static void arrival(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            kneeling.remove(p);
            if (e.getTo().location().equals(WORLD)) guide(p);
        }
    }

    static boolean inside(Player p) {
        return p.level().dimension().location().equals(WORLD) && !p.isSpectator() && !p.isPassenger() && p.isAlive()
                && Math.abs(p.getY()-HEART.y) < 9 && p.position().subtract(HEART).horizontalDistanceSqr() <= 18*18;
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayer p
                && p.level().dimension().location().equals(WORLD)) ritual(p);
    }

    static void ritual(ServerPlayer p) {
        if (!inside(p) || awake(p)) {
            kneeling.remove(p);
            return;
        }
        int stage = step(p);
        Seal seal = seal(stage);
        Vec3 pos = seal.point();
        boolean near = p.position().distanceToSqr(pos) < 2.25 && p.onGround();
        if (p.tickCount%4 == 0) {
            p.serverLevel().sendParticles(p,ParticleTypes.SOUL_FIRE_FLAME,true,pos.x,pos.y+.4,pos.z,4,.19,.38,.19,.015);
            if (near && !p.isShiftKeyDown())
                Reward.QUEST.flash(p,seal.name,Component.literal("Hold Sneak"));
        }
        if (!near || !p.isShiftKeyDown()) {
            kneeling.remove(p);
            return;
        }
        int duration = stage==3 ? 60 : 40;
        int time = kneeling.merge(p,1,Integer::sum);
        if (time%4 == 0) {
            int lit = time*10/duration;
            Reward.QUEST.flash(p,seal.name,Component.literal("◆".repeat(lit)+"◇".repeat(10-lit)));
            double a = time*.32;
            p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,pos.x+Math.sin(a),
                    pos.y+2.*time/duration,pos.z+Math.cos(a),3,.05,.05,.05,.01);
        }
        if (time%10 == 1) p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.8f,.7f+time*.02f);
        if (time < duration) return;
        kneeling.remove(p);
        save(p,"step",stage+1);
        p.playNotifySound(awake(p) ? SoundEvents.TOTEM_USE : SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,.7f,.78f);
        p.serverLevel().sendParticles(ParticleTypes.SOUL,pos.x,pos.y+1,pos.z,awake(p)?70:12,.5,.8,.5,.04);
        Reward.DISCOVERY.send(p, awake(p) ? "Mandalore the Ultimate" : "Memory " + (stage+1) + "/3",seal.memory);
        guide(p);
    }

    @SubscribeEvent public static void touchHeart(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.level().dimension().location().equals(WORLD)
                || e.getHand()!=InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()
                || !p.isShiftKeyDown() || !awake(p) || !e.getPos().equals(BlockPos.containing(HEART).below())) return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        challenge(p);
    }

    static boolean challenge(ServerPlayer p) {
        if (!awake(p)) {
            guide(p);
            return false;
        }
        if (!inside(p) || p.position().distanceToSqr(HEART)>6.25 || !p.onGround()) {
            p.sendSystemMessage(Component.literal("Stand on foot at the heart seal on Mandalore  •  X 0  Z 0"));
            return false;
        }
        var level = p.serverLevel();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            p.sendSystemMessage(Component.literal("Mandalore waits for a world above Peaceful difficulty."));
            return false;
        }
        if (!level.getEntitiesOfClass(MandaloreSpirit.class,new AABB(HEART,HEART).inflate(32),MandaloreSpirit::isAlive).isEmpty()) {
            p.sendSystemMessage(Component.literal("A duel is already underway. The court opens as soon as it ends."));
            return false;
        }
        var spirit = ModEntities.MANDALORE_SPIRIT.get().create(level);
        if (spirit == null) return false;
        spirit.moveTo(.5,81,-7.5,0,0);
        if (!level.noCollision(spirit) || !level.addFreshEntity(spirit)) {
            p.sendSystemMessage(Component.literal("Clear the spirit's path eight blocks north of the heart seal."));
            return false;
        }
        spirit.summon(p);
        return true;
    }

    static void victory(ServerPlayer p) {
        save(p,"wins",wins(p)+1);
        net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(p, com.pinnacle.pop.armor.Armory.BESKAR.get().getDefaultInstance());
        Reward.VICTORY.send(p,"Mandalore the Ultimate","+1 Beskar  •  Wins " + wins(p));
        if (wins(p)==1) p.sendSystemMessage(Component.literal("§6Clan Quartermaster  •  Beskar stock unlocked at the port."));
        guide(p);
    }

    private Mandalore() {}
}
