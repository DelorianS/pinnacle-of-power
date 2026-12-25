package com.pinnacle.pop.law;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.city.Coruscant;
import com.pinnacle.pop.city.NightLine;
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

    private static void book(ServerPlayer p) {
        var r=Police.record(p);
        r.putInt("level",3);
        Custody.begin(p,r,Police.FORCED);
    }

    private static void recruit(GameTestHelper h,ServerPlayer p) {
        var s=Police.record(p).getCompound("prison");
        p.setShiftKeyDown(true);
        talk(h,p,15,-14);
        talk(h,p,-15,14);
        p.setShiftKeyDown(false);
        h.assertTrue(Breakout.Ally.NIX.joined(s) && Breakout.Ally.PELL.joined(s) && s.getBoolean("tool"),
                "Both friends commit and Nix brings the wrench");
    }

    @GameTest(template="arena",batch="prison_riot",timeoutTicks=1200)
    public static void riotAndLockdown(GameTestHelper h) {
        var city=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var loaded=new ArrayList<ChunkPos>();
        var center=new ChunkPos(Coruscant.PRISON);
        for (int x=-2;x<=1;x++) for (int z=-2;z<=2;z++) {
            var pos=new ChunkPos(center.x+x,center.z+z);
            if (city.setChunkForced(pos.x,pos.z,true)) loaded.add(pos);
        }
        // The reunion straddles a chunk boundary. Both sides must be visible
        // to the entity query on the same tick as the escape.
        for (int side : new int[]{-1,1}) {
            var pos=new ChunkPos(new BlockPos(NightLine.Stop.CENTRAL.x()+side,NightLine.FLOOR,20));
            if (city.setChunkForced(pos.x,pos.z,true)) loaded.add(pos);
        }
        var p=PoliceTests.visitor(city,Coruscant.PORT);
        var other=PoliceTests.visitor(city,Coruscant.PORT.east(2));
        var guest=PoliceTests.visitor(city,Prison.at(0,11,11));
        var yard=new AABB(Coruscant.PRISON).inflate(30);
        h.startSequence().thenWaitUntil(()->{
            for (var pos:loaded) h.assertTrue(city.isPositionEntityTicking(pos.getWorldPosition()),"Loading yard");
        }).thenExecute(()->{
            book(p);
            book(other);
            PrisonCrew.staff(city);
            var r=Police.record(p);
            var s=r.getCompound("prison");
            p.setShiftKeyDown(true);
            talk(h,p,15,-14);
            talk(h,p,-15,14);
            p.setShiftKeyDown(false);
            h.assertFalse(Breakout.planned(s),"No free allies");
            h.assertTrue(PrisonAlert.signal(guest,false)==0 && PrisonAlert.signal(p,false)==0,"Require an inside contact");
            use(h,p,Station.MESS,Prison.at(0,11,-18));
            talk(h,p,15,-14);
            s.putInt("dice",9);
            p.setShiftKeyDown(true);
            talk(h,p,-15,14);
            p.setShiftKeyDown(false);
            h.assertTrue(Breakout.Ally.NIX.friend(p) && Breakout.Ally.PELL.friend(p) && !Breakout.planned(s),
                    "Trade and game earn trust. Planning is optional");
            h.assertFalse(Breakout.Ally.NIX.friend(other) || Breakout.Ally.PELL.friend(other),"Private friendships");
            recruit(h,p);
            solve(h,p);
            use(h,p,Station.LAUNDRY,Prison.at(0,11,18));
            s.putInt("run",35);
            stand(p,Prison.at(-5,11,24));
            PrisonDetail.tick(p,s);
            h.assertTrue(s.getInt("run")==34 && !s.contains("cover"),"Pell loops a red scan without a visitor");
            r.putInt("custody",1);
            Custody.hold(p,r);
            Police.clone(new PlayerEvent.Clone(guest,p,true));
            h.assertTrue(Breakout.Ally.NIX.friend(guest) && Breakout.Ally.PELL.friend(guest),"Friends survive release and clone");
            book(p);
            s=Police.record(p).getCompound("prison");
            h.assertFalse(Breakout.planned(s),"Each term needs a new agreement");
            recruit(h,p);
            use(h,p,Station.LAUNDRY,Prison.at(0,11,18));
            h.assertFalse(s.contains("run"),"Nix needs a distraction to bypass the circuit");
            use(h,other,Station.MESS,Prison.at(0,11,-18));
            talk(h,other,15,-14);
            solve(h,other);
            use(h,other,Station.LAUNDRY,Prison.at(1,11,18));
            var bystander=Police.record(other).getCompound("prison");
            h.assertTrue(PrisonAlert.signal(p,false)==1 && PrisonAlert.signal(p,false)==0,"Only one alarm");
            long start=city.getGameTime();
            var saved=PrisonAlert.load(PrisonAlert.get(city).save(new net.minecraft.nbt.CompoundTag()));
            h.assertTrue(saved.phase(start+399)==PrisonAlert.Phase.RIOT
                    && saved.phase(start+400)==PrisonAlert.Phase.LOCKDOWN
                    && saved.phase(start+600)==PrisonAlert.Phase.QUIET,"Alarm survives a restart with exact deadlines");
            var status=new WatchUpdate(WatchUpdate.Phase.HELD,3,saved.display(start+400),142,false,true);
            h.assertTrue(status.lockdown() && status.alertSeconds()==10 && status.seconds()==142,
                    "Lockdown and release timers are independent");
            PrisonCrew.staff(city);
            PrisonCrew.staff(city);
            h.assertTrue(city.getEntities(p,yard,PrisonCrew::member).size()==16,"One shared riot crowd");
            bystander.putInt("run",35);
            stand(other,Prison.at(-5,11,24));
            PrisonDetail.tick(other,bystander);
            h.assertTrue(bystander.getInt("run")==34,"Another inmate can run during a red scan");
            bystander.putInt("run",490);
            use(h,p,Station.LAUNDRY,Prison.at(0,11,18));
            h.assertTrue(s.getInt("run")==500 && !s.getBoolean("override"),"Nix trips the lock");
            use(h,p,Station.GRATE,Prison.at(-2,11,33));
            h.assertTrue(!Police.detained(p) && Police.underworld(p),"Leave while officers are distracted");
            var allies=city.getEntities(p,p.getBoundingBox().inflate(9),PrisonCrew::member);
            h.assertTrue(allies.size()==2 && allies.stream().noneMatch(a->a.shouldBeSaved() || a.isPushable()),
                    "Both friends emerge at the Night Line, found "+allies.size()+" at "+p.blockPosition());
            PrisonReunion.meet(p,true,true);
            h.assertTrue(city.getEntities(p,p.getBoundingBox().inflate(9),PrisonCrew::member).size()==2,"Shared reunion");
        }).thenExecuteAfter(100,()->{
            for (var guard:new PrisonCrew.Post[]{PrisonCrew.Post.TARN,PrisonCrew.Post.WATCH}) {
                var actor=city.getEntity(guard.id);
                h.assertTrue(actor!=null && actor.getBlockZ()<=guard.feet.getZ()-3,"Guard responds to the crowd");
            }
        }).thenExecuteAfter(310,()->{
            h.assertTrue(PrisonAlert.phase(city)==PrisonAlert.Phase.LOCKDOWN,"Lockdown after instigator escapes");
            var r=Police.record(other);
            var s=r.getCompound("prison");
            int before=r.getInt("custody");
            use(h,other,Station.GRATE,Prison.at(-2,11,33));
            Custody.hold(other,r);
            var cell=other.blockPosition();
            h.assertTrue(Police.detained(other) && r.getInt("custody")==before-1 && s.contains("lockedCell")
                    && !s.contains("run") && !s.contains("cover"),"Close the vent and keep counting time");
            stand(other,Prison.at(0,11,10));
            Custody.hold(other,r);
            h.assertTrue(other.blockPosition().equals(cell),"Enforced return to assigned cell");
            use(h,other,Station.LAUNDRY,Prison.at(0,11,18));
            h.assertFalse(s.contains("run"),"Laundry is sealed");
            Custody.hold(other,r);
            h.assertTrue(!Police.detained(guest) && Prison.leave(guest)==1,"Visitors can still leave");
            use(h,guest,Station.DESK,Prison.at(0,1,46));
            h.assertFalse(Prison.inside(guest.blockPosition()),"No new visits");
            book(guest);
            Police.record(guest).putInt("custody",1);
            Custody.hold(guest,Police.record(guest));
            h.assertFalse(Police.detained(guest) || Prison.inside(guest.blockPosition()),"Release during lockdown");
        }).thenExecuteAfter(220,()->{
            try {
                h.assertTrue(PrisonAlert.phase(city)==PrisonAlert.Phase.QUIET,"All clear");
                // Restore the snapshot of a player who disconnected mid-run and missed the entire lockdown.
                var record=Police.record(other);
                var s=record.getCompound("prison");
                s.putInt("run",100);
                s.putInt("cover",100);
                s.putLong("ventStart",city.getGameTime()-300);
                use(h,other,Station.GRATE,Prison.at(-2,11,33));
                Custody.hold(other,record);
                h.assertTrue(Police.detained(other) && !s.contains("run") && !s.contains("cover")
                        && other.getBlockZ()!=Prison.at(-2,11,33).getZ(),"No stale vent on reconnect");
                use(h,other,Station.LAUNDRY,Prison.at(0,11,18));
                h.assertTrue(Police.record(other).getCompound("prison").getInt("run")==500,"Reopen without losing gear");
                other.setShiftKeyDown(true);
                use(h,other,Station.MESS,Prison.at(0,11,-18));
                h.assertTrue(PrisonAlert.phase(city)==PrisonAlert.Phase.QUIET,"Another player cannot chain riots");
                h.assertTrue(city.getEntities(other,yard,PrisonCrew::member).size()==8,"Permanent roster restored");
            } finally {
                guest.discard();
                other.discard();
                p.discard();
                for (var pos:loaded) city.setChunkForced(pos.x,pos.z,false);
            }
        }).thenSucceed();
    }
}
