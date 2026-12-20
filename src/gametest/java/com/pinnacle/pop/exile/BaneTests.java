package com.pinnacle.pop.exile;

import com.pinnacle.pop.mmo.GalacticLevel;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.story.Campaign;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.UUID;

import static com.pinnacle.pop.exile.BaneSpirit.Move.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class BaneTests {
    private static JsonObject asset(String file) throws IOException {
        try (var in=BaneTests.class.getResourceAsStream("/assets/pinnacleofpower/"+file)) {
            if (in==null) throw new IOException(file);
            return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @GameTest(template="arena",batch="bane")
    public static void voicesAndPoses(GameTestHelper h) throws IOException {
        var lang=asset("lang/en_us.json");
        var lines=new HashSet<String>();
        for (var stage:Campaign.Stage.values()) {
            for (String beat:new String[]{"rise","two","three","fall"}) {
                var key="bane.pinnacleofpower."+stage.name().toLowerCase(Locale.ROOT)+"."+beat;
                h.assertTrue(lang.has(key) && lines.add(lang.get(key).getAsString()),"Missing or repeated "+key);
            }
        }
        var clips=asset("animations/entity/bane_spirit.animation.json").getAsJsonObject("animations");
        var rig=asset("geo/entity/bane_spirit.geo.json").getAsJsonArray("minecraft:geometry").get(0)
                .getAsJsonObject().getAsJsonArray("bones");
        for (var move:BaneSpirit.Move.values()) {
            var clip=clips.getAsJsonObject(move.key());
            h.assertTrue(Math.round(clip.get("animation_length").getAsDouble()*20)==move.ticks,"Duration of "+move);
            h.assertTrue(lang.has("boss.pinnacleofpower.bane."+move.key()),"Counterplay hint "+move);
            if (move.impact>0) h.assertTrue(clip.getAsJsonObject("bones").getAsJsonObject("chest")
                    .getAsJsonObject("rotation").has(Double.toString(move.impact/20.)),"Contact pose "+move);
        }
        h.assertTrue(clips.getAsJsonObject("fall").get("animation_length").getAsDouble()==1,"Death duration");
        for (var clip:clips.entrySet()) {
            var tracks=clip.getValue().getAsJsonObject().getAsJsonObject("bones");
            for (var b:rig) {
                String name=b.getAsJsonObject().get("name").getAsString();
                h.assertTrue(tracks.getAsJsonObject(name).getAsJsonObject(name.equals("root") ? "position" : "rotation")
                        .has("0.0"),"Missing starting pose for "+name+" in "+clip.getKey());
            }
        }
        h.succeed();
    }

    private static final class Fighter extends ServerPlayer implements AutoCloseable {
        int hits;
        Fighter(ServerLevel world) {
            super(world.getServer(),world,new GameProfile(UUID.randomUUID(),"Visitor"));
            connection=new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),this) {
                @Override public void send(Packet<?> packet) {}
            };
            setGameMode(GameType.SURVIVAL);
            moveTo(.5,82,-24.5);
            setOnGround(true);
            world.addNewPlayer(this);
        }
        @Override public boolean hasDisconnected() { return false; }
        @Override public boolean hurt(DamageSource source,float damage) {
            if (source.getEntity() instanceof BaneSpirit) hits++;
            return true;
        }
        @Override public void close() { serverLevel().removePlayerImmediately(this,Entity.RemovalReason.DISCARDED); }
    }

    private static ServerLevel crypt(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ExileWorlds.MORABAND);
        for (int x=-1;x<=0;x++) for (int z=-3;z<=-1;z++) level.getChunk(x,z);
        h.assertTrue(level.getBlockState(BaneTomb.RUNE).is(MorabandBlocks.RUNE.get()),"Sarcophagus rune exists");
        return level;
    }

    private static void tick(BaneSpirit spirit,int ticks) {
        for (int i=0;i<ticks;i++) spirit.tick();
    }

    @GameTest(template="arena",batch="bane")
    public static void ruleOfTwo(GameTestHelper h) {
        var level=crypt(h);
        try (var p=new Fighter(level); var other=new Fighter(level)) {
            p.setShiftKeyDown(true);
            var rune=new BlockHitResult(Vec3.atCenterOf(BaneTomb.RUNE),Direction.UP,BaneTomb.RUNE,false);
            h.assertTrue(p.gameMode.useItemOn(p,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,rune).consumesAction(),"Rune use");
            var spirit=level.getEntitiesOfClass(BaneSpirit.class,BaneTomb.CRYPT).get(0);
            var source=p.damageSources().playerAttack(p);
            h.assertTrue(!BaneTomb.challenge(other) && !spirit.hurt(source,30),"One challenger and a protected intro");
            tick(spirit,RISE.ticks);
            h.assertTrue(spirit.action()==BRAND && !spirit.hurt(other.damageSources().playerAttack(other),10),"Private duel");
            p.moveTo(5.5,81,-20.5);
            tick(spirit,BRAND.ticks);
            h.assertTrue(p.hits==0,"The mark stays behind when dodged");
            spirit.begin(VEIL);
            tick(spirit,VEIL.ticks);
            h.assertTrue(spirit.action()==REAVE && spirit.distanceTo(p)<4 && level.noCollision(spirit),"Flank clears terrain");
            tick(spirit,REAVE.impact-1);
            h.assertTrue(p.hits==0,"No damage during telegraph");
            tick(spirit,REAVE.ticks-REAVE.impact+1);
            h.assertTrue(p.hits==1,"Single hit at contact");
            spirit.moveTo(5.5,81,-26.5);
            spirit.begin(STORM);
            p.moveTo(3,81,-20.5);
            tick(spirit,STORM.ticks);
            h.assertTrue(p.hits==1,"Lightning stays in its lane");
            spirit.begin(MASTER);
            tick(spirit,MASTER.ticks);
            p.moveTo(5.5,81,-24.5);
            tick(spirit,APPRENTICE.ticks);
            h.assertTrue(p.hits==1 && spirit.action()==EXPOSED,"Out then in breaks the Rule");
            spirit.setHealth(280);
            spirit.tick();
            h.assertTrue(spirit.action()==ASCEND && !spirit.hurt(source,24),"Second phase");
            tick(spirit,ASCEND.ticks+VEIL.ticks+REAVE.ticks);
            h.assertTrue(spirit.action()==BRAND,"Two strikes per chain");
            spirit.setHealth(140);
            spirit.tick();
            tick(spirit,ASCEND.ticks+VEIL.ticks+REAVE.ticks+BRAND.ticks);
            h.assertTrue(spirit.action()==STORM,"Three strikes per chain");
            p.moveTo(.5,81,-15);
            tick(spirit,40);
            h.assertTrue(!spirit.isRemoved() && !spirit.hurt(source,20),"Doorway grace pauses both sides");
            p.moveTo(.5,81,-19);
            spirit.tick();
            h.assertTrue(spirit.action()==RECOVER,"Safe return after a knockback");
            p.moveTo(.5,81,0);
            spirit.tick();
            h.assertTrue(spirit.isRemoved() && BaneTomb.challenge(other),"Leaving releases the crypt");
        } finally {
            for (var spirit:level.getEntitiesOfClass(BaneSpirit.class,BaneTomb.CRYPT)) spirit.discard();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="bane_loot")
    public static void independentDrops(GameTestHelper h) {
        var level=crypt(h);
        try (var p=new Fighter(level)) {
            h.assertTrue(BaneTomb.challenge(p),"Begin duel");
            var spirit=level.getEntitiesOfClass(BaneSpirit.class,BaneTomb.CRYPT).get(0);
            var table=level.getServer().getLootData().getLootTable(spirit.getLootTable());
            var source=p.damageSources().playerAttack(p);
            var params=new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY,spirit)
                    .withParameter(LootContextParams.DAMAGE_SOURCE,source).withParameter(LootContextParams.ORIGIN,spirit.position())
                    .create(LootContextParamSets.ENTITY);
            int books=0,essence=0,helmets=0,all=0;
            var random=RandomSource.create(77);
            for (int i=0;i<10000;i++) {
                var drops=table.getRandomItems(params,random.nextLong());
                if (drops.size()==3) all++;
                for (var stack:drops) {
                    if (stack.is(BaneRelics.HOLOCRON.get())) books++;
                    if (stack.is(BaneRelics.ESSENCE.get())) essence++;
                    if (stack.is(BaneRelics.HELMET.get())) helmets++;
                }
            }
            h.assertTrue(Math.abs(books-3000)<200 && Math.abs(essence-8000)<200 && Math.abs(helmets-500)<100 && all>60,
                    "Independent rolls per 10000, got "+books+", "+essence+", "+helmets+", all "+all);
            h.assertTrue(BaneRelics.HELMET.get().getEquipmentSlot()==EquipmentSlot.HEAD,"Wearable trophy");
            spirit.begin(EXPOSED);
            spirit.setHealth(1);
            h.assertTrue(spirit.hurt(source,20) && !spirit.isAlive(),"Challenger can win");
            h.assertTrue(GalacticLevel.total(p)==350 && GalacticLevel.at(350).level()==4,
                    "Bane awards exactly one victory, with overflow through three levels");
            var book=new ItemStack(BaneRelics.HOLOCRON.get());
            p.setItemInHand(InteractionHand.MAIN_HAND,book);
            int before=PowerData.skillPoints(p);
            book.use(level,p,InteractionHand.MAIN_HAND);
            h.assertTrue(book.isEmpty() && PowerData.skillPoints(p)==before+2,"Holocron grants two points once");
            var dark=new ItemStack(BaneRelics.ESSENCE.get());
            p.setItemInHand(InteractionHand.MAIN_HAND,dark);
            PowerData.setMana(p,PowerData.maxMana(p));
            dark.use(level,p,InteractionHand.MAIN_HAND);
            h.assertTrue(!dark.isEmpty(),"Keep essence when mana is full");
            PowerData.setMana(p,0);
            dark.use(level,p,InteractionHand.MAIN_HAND);
            h.assertTrue(dark.isEmpty() && PowerData.mana(p)==PowerData.maxMana(p)*.5f,"Essence restores half");
        } finally {
            for (var spirit:level.getEntitiesOfClass(BaneSpirit.class,BaneTomb.CRYPT)) spirit.discard();
        }
        h.succeed();
    }
}
