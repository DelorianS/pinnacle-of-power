package com.pinnacle.pop.law;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.construction.Sanctuaries;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.law.Prison.Station;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public final class PrisonTests {
    private static void stand(ServerPlayer p,BlockPos feet) {
        p.moveTo(Vec3.atBottomCenterOf(feet));
        p.setOnGround(true);
    }

    private static void use(GameTestHelper h,ServerPlayer p,Station station,BlockPos feet) {
        stand(p,feet);
        h.assertTrue(p.level().noCollision(p,p.getBoundingBox()),"Blocked approach to "+station);
        var hit=new BlockHitResult(station.pos.getCenter(),Direction.UP,station.pos,false);
        var click=new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,station.pos,hit);
        MinecraftForge.EVENT_BUS.post(click);
        h.assertTrue(click.isCanceled() && click.getCancellationResult()==InteractionResult.SUCCESS,"Use "+station);
    }

    private static void talk(GameTestHelper h,ServerPlayer p,int x,int z) {
        var pos=Prison.at(x,11,z);
        stand(p,x==-6 ? pos.west(2) : x<0 ? pos.east() : pos.west());
        var crew=p.level().getEntities(p,new AABB(pos),PrisonCrew::member);
        h.assertTrue(crew.size()==1,"Expected one staff member at "+pos);
        var event=new PlayerInteractEvent.EntityInteract(p,InteractionHand.MAIN_HAND,crew.get(0));
        MinecraftForge.EVENT_BUS.post(event);
        h.assertTrue(event.isCanceled(),"Suppress other interactions with prison crew");
    }

    private static void solve(GameTestHelper h,ServerPlayer p) {
        use(h,p,Station.WORKSHOP,Prison.at(18,11,0));
        var s=Police.record(p).getCompound("prison");
        var order=s.getIntArray("order");
        h.assertTrue(order.length==3,"Workshop issues a circuit");
        for (int pad:new int[]{order[0],order[2],order[0],order[1],order[2]}) {
            stand(p,Prison.at(16,11,(pad-1)*3));
            PrisonDetail.tick(p,s);
        }
        h.assertTrue(s.getBoolean("override") && !s.contains("order"),"Incorrect step resets, then correct sequence unlocks");
    }

    @GameTest(template="arena",batch="prison_crew",timeoutTicks=800)
    public static void workAndBreakout(GameTestHelper h) {
        var city=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var loaded=new ArrayList<ChunkPos>();
        var center=new ChunkPos(Coruscant.PRISON);
        for (int x=-2;x<=1;x++) for (int z=-2;z<=2;z++) {
            var pos=new ChunkPos(center.x+x,center.z+z);
            if (city.setChunkForced(pos.x,pos.z,true)) loaded.add(pos);
        }
        h.startSequence().thenWaitUntil(()->{
            for (var pos:loaded) h.assertTrue(city.isPositionEntityTicking(pos.getWorldPosition()),"Loading cell block");
        }).thenExecute(()->{
            var p=PoliceTests.visitor(city,Coruscant.PORT);
            var guest=PoliceTests.visitor(city,Prison.at(0,1,46));
            try {
                var r=Police.record(p);
                r.putInt("level",3);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND,3));
                PlayerIdentity.chargeSpice(p,"Coruscant");
                for (int i=0;i<4;i++) {
                    r.remove("nextStun");
                    Police.stun(p);
                }
                h.assertTrue(r.contains("prison") && r.getInt("custody")==150*20,"Rank 3 intake");
                for (var station:Station.values()) {
                    h.assertTrue(station.present(city),"Missing station "+station);
                    h.assertTrue(Sanctuaries.protectedAt(city,station.pos),"Unprotected station "+station);
                }
                h.assertFalse(Sanctuaries.protectedAt(city,Coruscant.PRISON.atY(-57)),"Keep undercity open");
                h.assertTrue(city.getBlockState(Prison.at(16,10,-3)).is(Blocks.ORANGE_CONCRETE)
                        && city.getBlockState(Prison.at(16,10,0)).is(Blocks.CYAN_CONCRETE)
                        && city.getBlockState(Prison.at(16,10,3)).is(Blocks.PINK_CONCRETE),"Pad color order");
                stand(p,Prison.at(0,1,46));
                Custody.hold(p,r);
                h.assertTrue(Prison.inside(p.blockPosition()) && Prison.leave(p)==0,"Cannot walk or check out early");
                PrisonCrew.staff(city);
                PrisonCrew.staff(city);
                h.assertTrue(city.getEntities(p,new AABB(Coruscant.PRISON).inflate(30),PrisonCrew::member).size()==8,
                        "One shared roster of eight");
                use(h,guest,Station.DESK,Prison.at(0,1,46));
                h.assertTrue(Prison.inside(guest.blockPosition()) && !Police.detained(guest),"Public visit");
                var s=r.getCompound("prison");
                use(h,p,Station.GRATE,Prison.at(-2,11,33));
                h.assertTrue(Police.detained(p),"Grate cannot be skipped");
                use(h,p,Station.INFIRMARY,Prison.at(-18,11,0));
                use(h,p,Station.LAUNDRY,Prison.at(0,11,18));
                int start=r.getInt("custody");
                talk(h,p,-6,0);
                talk(h,p,-6,0);
                h.assertTrue(r.getInt("custody")==start-400,"Delivery credit once");
                solve(h,p);
                p.setShiftKeyDown(true);
                use(h,p,Station.WORKSHOP,Prison.at(18,11,0));
                p.setShiftKeyDown(false);
                h.assertTrue(r.getInt("custody")==start-1000 && !s.getBoolean("override"),"Trade override for time");
                talk(h,p,-15,14);
                h.assertTrue(s.getInt("dice")>=1 && s.getInt("dice")<=6,"Pell rolls one die");
                p.setShiftKeyDown(true);
                for (int i=0;i<2;i++) {
                    s.putInt("dice",11);
                    talk(h,p,-15,14);
                }
                p.setShiftKeyDown(false);
                h.assertTrue(r.getInt("custody")==start-1500 && s.getBoolean("won"),"One game prize per sentence");
                use(h,p,Station.MESS,Prison.at(0,11,-18));
                talk(h,p,15,-14);
                h.assertTrue(s.getBoolean("tool") && !s.getBoolean("ration"),"Nix trades the spare ration");
                solve(h,p);
                use(h,p,Station.LAUNDRY,Prison.at(0,11,18));
                stand(p,Prison.at(-5,11,24));
                s.putInt("run",35);
                p.setShiftKeyDown(true);
                PrisonDetail.tick(p,s);
                h.assertTrue(s.getInt("run")==34,"Crouching evades the scanner");
                p.setShiftKeyDown(false);
                PrisonDetail.tick(p,s);
                h.assertTrue(!s.contains("run") && p.getBlockZ()!=Prison.at(-5,11,24).getZ(),"Red scan returns runner to cell");
                use(h,p,Station.LAUNDRY,Prison.at(0,11,18));
                guest.setShiftKeyDown(true);
                use(h,guest,Station.LAUNDRY,Prison.at(1,11,18));
                h.assertTrue(s.getInt("cover")>0 && Prison.leave(guest)==1,"Visitor can distract and leave");
                s.putInt("run",30);
                use(h,p,Station.GRATE,Prison.at(-2,11,33));
                h.assertTrue(!Police.detained(p) && Police.underworld(p) && Police.warrant(p)==3,"Exit under pursuit");
                h.assertTrue(p.getMainHandItem().is(Items.DIAMOND) && p.getMainHandItem().getCount()==3,"Inventory unchanged");
                h.assertTrue(PlayerIdentity.crimes(p).stream().anyMatch(c->c.startsWith("Prison escape")),"Escape on file");
                for (int i=0;i<8;i++) Police.pulse(p,r);
                h.assertTrue(r.getInt("level")==0 && r.getBoolean("spice"),"Only customs persists");
            } finally {
                guest.discard();
                p.discard();
                for (var pos:loaded) city.setChunkForced(pos.x,pos.z,false);
            }
        }).thenSucceed();
    }

    @GameTest(template="arena",batch="prison_fallback")
    public static void unavailableBlock(GameTestHelper h) {
        var city=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var p=PoliceTests.visitor(city,Coruscant.PORT);
        var location=Station.DESK.pos;
        var original=city.getBlockState(location);
        try {
            city.setBlock(location,Blocks.STONE.defaultBlockState(),18);
            var r=Police.record(p);
            r.putInt("level",1);
            Police.surrender(p);
            h.assertTrue(r.getInt("custody")==Police.VOLUNTARY && !r.contains("prison")
                    && p.blockPosition().equals(Coruscant.PORT),"Unavailable desk keeps short on-site hold");
            h.assertTrue(city.getBlockState(location).is(Blocks.STONE),"No overwriting a modified site");
            for (int i=0;i<Police.VOLUNTARY;i++) Custody.hold(p,r);
            h.assertFalse(Police.wanted(p) || Police.detained(p),"Fallback releases normally");
        } finally {
            city.setBlock(location,original,18);
            p.discard();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="prison_return")
    public static void safeRelease(GameTestHelper h) {
        var city=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var start=Coruscant.PORT.east(4);
        var p=PoliceTests.visitor(city,start);
        var copy=PoliceTests.visitor(city,Coruscant.PORT);
        var old=city.getBlockState(start);
        try {
            var r=Police.record(p);
            r.putInt("level",2);
            Police.surrender(p);
            h.assertTrue(r.getInt("custody")==60*20 && r.contains("prison"),"Cooperating halves the sentence");
            use(h,p,Station.MESS,Prison.at(0,11,-18));
            Police.clone(new PlayerEvent.Clone(copy,p,true));
            var saved=Police.record(copy);
            h.assertTrue(saved.getCompound("prison").getBoolean("ration") && Police.detained(copy),"Progress survives cloning");
            city.setBlock(start,Blocks.STONE.defaultBlockState(),18);
            r.putInt("custody",1);
            Custody.hold(p,r);
            h.assertTrue(!Police.wanted(p) && p.blockPosition().equals(Coruscant.PORT),"Obstructed arrest site falls back to port");
        } finally {
            city.setBlock(start,old,18);
            p.discard();
            copy.discard();
        }
        h.succeed();
    }
}
