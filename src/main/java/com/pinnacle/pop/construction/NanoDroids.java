package com.pinnacle.pop.construction;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Homes;
import com.pinnacle.pop.net.FxKind;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.space.Credits;
import com.pinnacle.pop.util.Fx;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;
import java.util.*;

@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class NanoDroids {
    public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,PinnacleOfPower.MODID);
    public static final RegistryObject<Item> DROID=ITEMS.register("nano_droid",()->new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)) {
        @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.literal("Equip in offhand for construction • /nano"));
            lines.add(Component.literal("Uses your blocks + 0.05–0.20 credits each"));
        }
    });
    static final int LIMIT=512;
    private static final String CHANGE="nano_prepaid_twentieths";
    private static final Map<ServerPlayer,Job> jobs=new HashMap<>();
    private static final Set<Block> BASIC=Set.of(Blocks.COBBLESTONE,Blocks.STONE,Blocks.COBBLED_DEEPSLATE);
    private static final Set<Block> MASONRY=Set.of(Blocks.STONE_BRICKS,Blocks.BRICKS,Blocks.MUD_BRICKS,
            Blocks.SANDSTONE,Blocks.SMOOTH_SANDSTONE,Blocks.DEEPSLATE_BRICKS,Blocks.POLISHED_ANDESITE,
            Blocks.POLISHED_DIORITE,Blocks.POLISHED_GRANITE,Blocks.TERRACOTTA,Blocks.POLISHED_BLACKSTONE_BRICKS);

    /** Price in twentieths of a credit. Only plain solid architectural blocks. */
    static int rate(BlockState state) {
        var block=state.getBlock();
        if (state!=block.defaultBlockState() || state.hasBlockEntity()) return 0;
        if (BASIC.contains(block)) return 1;
        if (MASONRY.contains(block)) return 2;
        var id=ForgeRegistries.BLOCKS.getKey(block);
        if (id==null || !id.getNamespace().equals("minecraft")) return 0;
        if (block==Blocks.GLASS || block instanceof StainedGlassBlock) return 4;
        if (id.getPath().endsWith("_concrete") || id.getPath().endsWith("_terracotta") && !(block instanceof GlazedTerracottaBlock)) return 2;
        return 0;
    }

    public static boolean equipped(Player p) {
        return p!=null && p.isAlive() && !p.isSpectator() && !(p instanceof FakePlayer)
                && p.getOffhandItem().is(DROID.get());
    }

    private record Step(BlockPos at,BlockState state) {}
    private static final class Job {
        final ServerLevel world;
        final ArrayDeque<Step> steps;
        int placed, paid, countdown;
        Job(ServerLevel world,List<Step> steps) {
            this.world=world;
            this.steps=new ArrayDeque<>(steps);
        }
    }

    private static boolean safe(ServerPlayer p,BlockPos at) {
        var level=p.serverLevel();
        return at.closerToCenterThan(p.position(),48) && !level.isOutsideBuildHeight(at)
                && level.getWorldBorder().isWithinBounds(at) && level.hasChunkAt(at)
                && !Sanctuaries.protectedAt(level,at) && !Homes.shielded(level,at)
                && level.mayInteract(p,at) && level.getBlockState(at).isAir()
                && level.getEntitiesOfClass(LivingEntity.class,new AABB(at)).isEmpty();
    }

    static int fail(ServerPlayer p,String text) {
        p.sendSystemMessage(Component.literal("Nano droid • "+text));
        return 0;
    }

    private static int balance(ServerPlayer p) {
        return Math.max(0,Math.min(19,PowerData.root(p).getInt(CHANGE)));
    }

    private static int bill(int price,int change) {
        return Math.max(0,(price-change+19)/20);
    }

    private static boolean material(ItemStack stack,Item item) {
        return stack.is(item) && !stack.hasTag() && !stack.isEmpty();
    }

    public static int submit(ServerPlayer p,Map<BlockPos,BlockState> plan) {
        if (!equipped(p) || !p.mayBuild()) return fail(p,"Equip a nano droid in your offhand.");
        if (jobs.containsKey(p)) return fail(p,"Busy. Use /nano cancel to stop.");
        if (plan.isEmpty() || plan.size()>LIMIT) return fail(p,"Choose 1–512 blocks.");
        var steps=new ArrayList<Step>();
        var needed=new HashMap<Item,Integer>();
        int price=0;
        for (var entry:plan.entrySet()) {
            var at=entry.getKey().immutable();
            var state=entry.getValue();
            int cost=rate(state);
            if (cost==0) return fail(p,"Decorative construction only. No erasing, valuables or functional blocks.");
            if (!safe(p,at)) return fail(p,"Needs empty, unprotected space within 48 blocks at "+at.toShortString());
            needed.merge(state.getBlock().asItem(),1,Integer::sum);
            price+=cost;
            steps.add(new Step(at,state));
        }
        for (var stack:p.getInventory().items) if (material(stack,stack.getItem()))
            needed.computeIfPresent(stack.getItem(),(item,n)->n-stack.getCount());
        for (var e:needed.entrySet()) if (e.getValue()>0)
            return fail(p,"Supply "+e.getValue()+" more "+e.getKey().getDescription().getString()+".");
        int due=bill(price,balance(p));
        if (Credits.get(p)<due) return fail(p,"Need "+due+" credits.");
        steps.sort(Comparator.comparing(Step::at));
        jobs.put(p,new Job(p.serverLevel(),steps));
        p.sendSystemMessage(Component.literal("Nano droid • "+steps.size()+" blocks • "+price/20.0+" credits • "+due+" to debit as built"));
        return 1;
    }

    private static void finish(ServerPlayer p,String why) {
        Job job=jobs.remove(p);
        if (job!=null) p.sendSystemMessage(Component.literal("Nano droid • "+why+" • "+job.placed+" placed • "+job.paid+" credits charged"));
    }

    static void advance(ServerPlayer p) {
        var job=jobs.get(p);
        if (job==null) return;
        var level=job.world;
        var step=job.steps.getFirst();
        var at=step.at;
        if (!equipped(p) || !p.mayBuild() || p.level()!=level || !safe(p,at)) {
            finish(p,"Site or access changed");
            return;
        }
        var center=Vec3.atCenterOf(at);
        if (job.countdown==0) {
            Fx.send(level,center,64,FxKind.NANO_BUILD,p.getId(),center.x,center.y,center.z);
            job.countdown=job.placed==0 ? 8 : 3;
            return;
        }
        if (--job.countdown>0) return;
        var item=step.state.getBlock().asItem();
        var stock=p.getInventory().items.stream().filter(stack->material(stack,item)).findFirst().orElse(ItemStack.EMPTY);
        int cost=rate(step.state), change=balance(p), due=bill(cost,change);
        if (stock.isEmpty() || Credits.get(p)<due) {
            finish(p,"Missing materials or credits");
            return;
        }
        // Respect other mods' placement vetoes before notifying neighbors or collecting payment.
        var snapshot=BlockSnapshot.create(level.dimension(),level,at);
        if (!level.setBlock(at,step.state,2)) { finish(p,"Placement failed"); return; }
        if (ForgeEventFactory.onBlockPlace(p,snapshot,Direction.UP) || level.getBlockState(at)!=step.state
                || !material(stock,item) || !Credits.spend(p,due)) {
            snapshot.restore(true,true);
            finish(p,"Placement refused");
            return;
        }
        stock.shrink(1);
        PowerData.root(p).putInt(CHANGE,change+20*due-cost);
        job.paid+=due;
        job.placed++;
        job.steps.removeFirst();
        level.updateNeighborsAt(at,step.state.getBlock());
        if (job.placed%4==1) level.playSound(null,at,step.state.getSoundType().getPlaceSound(),
                net.minecraft.sounds.SoundSource.BLOCKS,.45f,1.4f);
        if (job.steps.isEmpty()) finish(p,"Complete");
    }

    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase==TickEvent.Phase.END && e.player instanceof ServerPlayer p) advance(p);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) jobs.remove(p);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone e) {
        if (e.getOriginal() instanceof ServerPlayer p) {
            jobs.remove(p);
            PowerData.root(e.getEntity()).putInt(CHANGE,balance(p));
        }
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent e) { jobs.clear(); }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("nano").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            p.sendSystemMessage(Component.literal("Nano droid • "+(equipped(p)?"Online":"Equip in offhand")+
                    " • "+(Sanctuaries.protectedAt(p.serverLevel(),p.blockPosition())?"Protected landmark":"Outside reserve")+
                    " • "+balance(p)/20.0+" prepaid credits\nHold building blocks and use /nano fill <from> <to>. Stone 0.05, masonry 0.10, glass 0.20."));
            return 1;
        }).then(Commands.literal("cancel").executes(ctx->{finish(ctx.getSource().getPlayerOrException(),"Cancelled");return 1;}))
        .then(Commands.literal("fill").then(Commands.argument("from",BlockPosArgument.blockPos())
                .then(Commands.argument("to",BlockPosArgument.blockPos()).executes(ctx->{
                    var p=ctx.getSource().getPlayerOrException();
                    if (!(p.getMainHandItem().getItem() instanceof BlockItem block)) return fail(p,"Hold a building block.");
                    var from=BlockPosArgument.getBlockPos(ctx,"from");
                    var to=BlockPosArgument.getBlockPos(ctx,"to");
                    if (!from.closerToCenterThan(p.position(),48) || !to.closerToCenterThan(p.position(),48))
                        return fail(p,"Stay within 48 blocks.");
                    var plan=new HashMap<BlockPos,BlockState>();
                    for (var pos:BlockPos.betweenClosed(from,to)) {
                        if (plan.size()>=LIMIT) return fail(p,"Maximum 512 blocks.");
                        plan.put(pos.immutable(),block.getBlock().defaultBlockState());
                    }
                    return submit(p,plan);
                })))));
    }
}
