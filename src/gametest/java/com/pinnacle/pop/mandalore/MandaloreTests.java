package com.pinnacle.pop.mandalore;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.quest.Quest;
import com.pinnacle.pop.quest.Quests;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

import static com.pinnacle.pop.mandalore.MandaloreSpirit.Move.*;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class MandaloreTests {
    private static final AABB COURT = new AABB(-22,70,-22,23,94,23);

    private static JsonObject asset(String file) throws IOException {
        try (var stream = MandaloreTests.class.getResourceAsStream("/assets/pinnacleofpower/"+file)) {
            if (stream==null) throw new IOException("Missing "+file);
            return JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @GameTest(template="arena",batch="mandalore")
    public static void animationTiming(GameTestHelper h) throws IOException {
        var clips = asset("animations/entity/mandalore_spirit.animation.json").getAsJsonObject("animations");
        var rig = asset("geo/entity/mandalore_spirit.geo.json").getAsJsonArray("minecraft:geometry")
                .get(0).getAsJsonObject().getAsJsonArray("bones");
        for (var move : MandaloreSpirit.Move.values()) {
            var clip = clips.getAsJsonObject(move.name().toLowerCase(Locale.ROOT));
            h.assertTrue(clip!=null && Math.round(clip.get("animation_length").getAsDouble()*20)==move.ticks,
                    "Clip must match the server clock for "+move);
        }
        for (var entry : clips.entrySet()) {
            var bones = entry.getValue().getAsJsonObject().getAsJsonObject("bones");
            for (var joint : rig) {
                String name = joint.getAsJsonObject().get("name").getAsString();
                h.assertTrue(bones.has(name),entry.getKey()+" missing "+name);
                var channel = bones.getAsJsonObject(name).getAsJsonObject(name.equals("root") ? "position" : "rotation");
                h.assertTrue(channel.has("0.0"),entry.getKey()+" needs a starting pose for "+name);
            }
        }
        h.succeed();
    }

    private static final class Fighter extends ServerPlayer {
        int hits;
        float damage;
        Fighter(ServerLevel level) {
            super(level.getServer(),level,new GameProfile(UUID.randomUUID(),"Gladiator"));
            connection = new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),this) {
                @Override public void send(Packet<?> packet) {}
            };
            setGameMode(GameType.SURVIVAL);
            moveTo(.5,81,.5);
            setOnGround(true);
            level.addNewPlayer(this);
        }
        @Override public boolean hasDisconnected() { return false; }
        @Override public boolean hurt(DamageSource src, float amount) {
            // Capture every hit without vanilla's spawn protection or invulnerability frames hiding duplicates.
            if (src.getEntity() instanceof MandaloreSpirit) { hits++; damage = amount; }
            return true;
        }
        void cleanup() { serverLevel().removePlayerImmediately(this, Entity.RemovalReason.DISCARDED); }
    }


    private static ServerLevel court(GameTestHelper h) {
        var level = Galaxy.level(h.getLevel().getServer(),Mandalore.WORLD);
        h.assertTrue(level!=null && Galaxy.destination(level.getServer(),Mandalore.WORLD)!=null,"Galaxy chart destination");
        var orbit = Galaxy.level(level.getServer(),Mandalore.ORBIT);
        h.assertTrue(orbit!=null && Galaxy.boundary(level,300)==orbit && Galaxy.boundary(orbit,40)==level,
                "Mandalore has a return path from orbit");
        for (int x=-2;x<=1;x++) for (int z=-2;z<=2;z++) level.getChunk(x,z);
        return level;
    }

    private static void kneel(Fighter p, int n, int ticks) {
        p.setPos(Mandalore.seal(n).point());
        p.setOnGround(true);
        p.setShiftKeyDown(true);
        for (int i=0;i<ticks;i++) Mandalore.ritual(p);
        p.setShiftKeyDown(false);
        Mandalore.ritual(p);
    }

    @GameTest(template="arena",batch="mandalore")
    public static void reviveAndRematch(GameTestHelper h) {
        var level = court(h);
        var p = new Fighter(level);
        var other = new Fighter(level);
        try {
            for (int i=0;i<4;i++) {
                var pos = BlockPos.containing(Mandalore.seal(i).point()).below();
                h.assertTrue(level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.OCHRE_FROGLIGHT),"Missing seal "+i);
            }
            var beskar=com.pinnacle.pop.armor.Armory.BESKAR.get();
            h.assertTrue(com.pinnacle.pop.space.Exchange.offers(p).stream().noneMatch(o->o.item()==beskar),"Beskar starts locked");
            h.assertTrue(!Mandalore.challenge(p),"Uninitiated challenge");
            kneel(p,1,40);
            kneel(p,0,25);
            kneel(p,0,15);
            h.assertTrue(Mandalore.oaths(p)==0,"Require the correct seal and an uninterrupted kneel");
            for (int i=0;i<3;i++) kneel(p,i,40);
            h.assertTrue(Quests.progress(p,Quest.THREE_OATHS)==3 && !Mandalore.awake(p),"Three memories before revival");
            kneel(p,3,60);
            h.assertTrue(Quests.status(p,Quest.RAISE_MANDALORE)==Quests.Status.READY && Mandalore.challenge(p),"Summon before claiming");
            h.assertTrue(!Mandalore.challenge(p) && !Mandalore.challenge(other),"Private fight and no duplicate");
            var spirit = level.getEntitiesOfClass(MandaloreSpirit.class,COURT).get(0);
            spirit.begin(HUNT);
            h.assertTrue(!spirit.hurt(other.damageSources().playerAttack(other),20),"Another player cannot damage him");
            spirit.setHealth(1);
            spirit.hurt(p.damageSources().playerAttack(p),12);
            h.assertTrue(Mandalore.wins(p)==1 && Quests.status(p,Quest.ULTIMATE_DUEL)==Quests.Status.READY,"First victory");
            h.assertTrue(p.getInventory().countItem(beskar)==1
                    && com.pinnacle.pop.space.Exchange.offers(p).stream().anyMatch(o->o.item()==beskar && o.buying())
                    && com.pinnacle.pop.space.Exchange.offers(other).stream().noneMatch(o->o.item()==beskar),
                    "Duel winner alone earns Beskar and unlocks the quartermaster");
            var mods=net.minecraftforge.fml.ModList.get();
            int expected=(mods.isLoaded("swplanets") ? 4 : 0)+(mods.isLoaded("star_wars_expansion") ? 3 : 0);
            long sets=com.pinnacle.pop.space.Exchange.offers(p).stream().filter(o->o.buying()
                    && net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(o.item()).getPath().startsWith("beskar_armor_")).count();
            h.assertTrue(sets==expected,"Installed Beskar suit pieces, expected "+expected+" got "+sets);
            h.assertTrue(Quests.claim(p,Quest.ULTIMATE_DUEL) && !Quests.claim(p,Quest.ULTIMATE_DUEL),"One-time prize");
            Mandalore.copy(new PlayerEvent.Clone(other,p,true));
            h.assertTrue(Mandalore.awake(other) && Mandalore.wins(other)==1,"Ritual and victory persist across death");
            h.assertTrue(Mandalore.challenge(p),"Immediate rematch");
            p.moveTo(30,81,2);
            var second = level.getEntitiesOfClass(MandaloreSpirit.class,COURT,MandaloreSpirit::isAlive).get(0);
            second.tick();
            h.assertTrue(second.isRemoved() && Mandalore.wins(p)==1,"Leaving ends the fight without a win");
            other.setShiftKeyDown(true);
            other.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            var heart = new BlockHitResult(Mandalore.HEART,Direction.UP,BlockPos.containing(Mandalore.HEART).below(),false);
            var result = other.gameMode.useItemOn(other,level,ItemStack.EMPTY,InteractionHand.MAIN_HAND,heart);
            h.assertTrue(result.consumesAction() && level.getEntitiesOfClass(MandaloreSpirit.class,COURT,
                    MandaloreSpirit::isAlive).size()==1,"Empty-handed rematch from the seal after abandonment");
        } finally {
            for (var spirit : level.getEntitiesOfClass(MandaloreSpirit.class,COURT)) spirit.discard();
            p.cleanup();
            other.cleanup();
        }
        h.succeed();
    }

    @GameTest(template="arena",batch="mandalore_combat")
    public static void answerTheShield(GameTestHelper h) {
        var level = court(h);
        var p = new Fighter(level);
        try {
            for (int i=0;i<4;i++) kneel(p,i,60);
            h.assertTrue(Mandalore.challenge(p),"Challenge after revival");
            var spirit = level.getEntitiesOfClass(MandaloreSpirit.class,COURT).get(0);
            var source = p.damageSources().playerAttack(p);
            p.moveTo(.5,81,-4.5);
            spirit.begin(GUARD);
            h.assertTrue(!spirit.hurt(source,12) && spirit.action()==COUNTER,"Frontal blows trigger the riposte");
            for (int i=0;i<COUNTER.ticks;i++) spirit.tick();
            h.assertTrue(p.hits==1 && p.damage>=15,"Riposte deals heavy damage");
            spirit.begin(GUARD);
            p.moveTo(.5,81,-10.5);
            h.assertTrue(spirit.hurt(source,12) && spirit.action()==EXPOSED,"Flanking breaks the guard");
            p.moveTo(.5,82,-4.5);
            spirit.begin(WAVE);
            for (int i=0;i<WAVE.ticks;i++) spirit.tick();
            h.assertTrue(p.hits==1,"Jump clears the shockwave");
            p.moveTo(.5,81,-4.5);
            spirit.begin(WAVE);
            for (int i=0;i<WAVE.ticks;i++) spirit.tick();
            h.assertTrue(p.hits==2,"One hit per shockwave");
            spirit.face();
            spirit.begin(AIM);
            p.moveTo(4,81,-4.5);
            for (int i=0;i<AIM.ticks+LUNGE.ticks;i++) spirit.tick();
            h.assertTrue(p.hits==2 && spirit.getZ()>1,"Rush commits to the warned lane");
            p.moveTo(.5,81,-10);
            spirit.face();
            spirit.begin(VOLLEY);
            for (int i=0;i<18;i++) spirit.tick();
            p.moveTo(4.5,81,-10);
            for (int i=18;i<VOLLEY.ticks;i++) spirit.tick();
            h.assertTrue(p.hits==3 && p.damage==9,"Dodge one of the twin shots");
            spirit.setHealth(85);
            spirit.tick();
            h.assertTrue(spirit.action()==FURY,"Second phase");
        } finally {
            for (var spirit : level.getEntitiesOfClass(MandaloreSpirit.class,COURT)) spirit.discard();
            p.cleanup();
        }
        h.succeed();
    }
}
