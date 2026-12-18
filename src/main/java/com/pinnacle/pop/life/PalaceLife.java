package com.pinnacle.pop.life;

import com.pinnacle.pop.planet.PlanetRegistry;
import com.pinnacle.pop.planet.TatooineTowns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Fixed roles share the normal citizen conversation, voice, panic and exchange systems. */
@Mod.EventBusSubscriber(modid="pinnacleofpower")
public final class PalaceLife {
    record Post(String name, Species kind, int x, int y, int z, int radius, float facing,
                String first, String second, UUID id) {
        Post(String name, Species kind, int x, int y, int z, int radius, float facing,
             String first, String second) {
            this(name,kind,x,y,z,radius,facing,first,second,
                    UUID.nameUUIDFromBytes(("pinnacleofpower:palace/"+name).getBytes(StandardCharsets.UTF_8)));
        }

        Component line(int index) {
            return Component.literal(name+"  ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(index%2==0 ? first : second).withStyle(ChatFormatting.GRAY));
        }
    }

    private static final Post MUSICIAN = new Post("Jex",Species.SELN_SURVEYOR,22,1,8,2,155,
                "Give me a minute. The bass rattles the cell bars if I tune it right.",
                "The pipes on the far side keep better time than our last drummer.");

    static final Post[] POSTS = {
        new Post("Rusk",Species.SELN_SURVEYOR,-3,1,14,2,-25,
                "Keep your blaster down. The big one likes to hear the band.",
                "The west booth has a ladder. You can see the whole approach from up there."),
        new Post("Talvek",Species.VEYR_NAVIGATOR,3,1,14,2,35,
                "Mos Eisley? Straight south. Follow the tracks the skiffs leave.",
                "Last visitor walked in with a chain of binders. Left wearing them."),
        new Post("Varko",Species.VEYR_NAVIGATOR,5,1,-2,3,35,
                "Jabba signs his own warrants now. Speak to him on the dais.",
                "A live mark spots you six paces out and the deal is off. Use cover."),
        new Post("Sika",Species.KESH_COURIER,-4,1,2,4,-40,
                "Hear the pump under your feet? The stairs start behind the west arch.",
                "I carry the messages. I never ask what happened to the last courier."),
        new Post("Dova",Species.ORRI_BROKER,14,2,1,1,90,"",""),
        new Post("Reel",Species.VELI_GUIDE,11,2,3,2,-90,
                "Dova buys salvage across the counter. Leave enough for a ride home.",
                "Take the low passage behind the bar. The band plays back there."),
        new Post("Besh",Species.ITHORIAN_BOTANIST,-11,2,3,2,90,
                "Our water is cooler in the tower. Our drinks are stronger down here.",
                "One more song and I will tell you who paid for that warrant."),
        new Post("Yun",Species.KESH_COURIER,-12,2,4,2,155,
                "I won a speeder at this table. Still waiting for the keys.",
                "The little blue lamps mean the watch is on duty."),
        MUSICIAN,
        new Post("Kora",Species.VELI_GUIDE,20,1,8,2,-90,
                "Jex plays the same tune every time a bounty comes in.",
                "We get paid by the set. The long rests are my idea."),
        new Post("Oru",Species.ITHORIAN_BOTANIST,-21,1,-10,2,0,
                "These coils pull water out of the air. Every cup in the palace starts here.",
                "If that valve goes, find the lower pump under the throne."),
        new Post("Krell",Species.VEYR_NAVIGATOR,23,1,-10,3,180,
                "No visitors past the bars. Take your papers to the throne.",
                "The bars hum when that band starts up. I can tell the hour by it."),
        new Post("Pell",Species.SELN_SURVEYOR,1,20,12,5,0,
                "From here you can count the speeders before the gate crew hears them.",
                "Keep clear of the light wells. Sound carries straight down to the throne.")
    };

    private static final Post SOLOIST = new Post("Nim",Species.SELN_SURVEYOR,-4,1,-2,1,90,
            "That rattle is the condenser on the roof. The band plays around it.",
            "Drop a record in the box and they'll take a break. I fill in when they're away.");
    static final Post[] CANTINA = {
        SOLOIST,
        new Post("Tova",Species.KESH_COURIER,-2,1,0,2,-90,
                "Gingar buys information. East door, just under the sign.",
                "Leave your cup on the copper. Sand gets into everything else."),
        new Post("Orek",Species.ITHORIAN_BOTANIST,5,1,-4,2,35,
                "See the little cactus on the bar? It came here in my coat pocket.",
                "I came for a berth to Naboo. Stayed for the music."),
        new Post("Venn",Species.VEYR_NAVIGATOR,-4,1,2,2,90,
                "I only bet on the races at Mos Espa when I know the mechanic.",
                "The best pilots watch the shadows on the canyon wall.")
    };

    @SubscribeEvent public static void visit(TickEvent.LevelTickEvent event) {
        if (event.phase!=TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || level.getGameTime()%40!=0 || !level.dimension().location().equals(TatooineTowns.WORLD)) return;
        if (level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)
                && level.players().stream().anyMatch(p -> !p.isSpectator() && p.isAlive()
                && Math.abs(p.getX()-(TatooineTowns.EISLEY-24))<42 && Math.abs(p.getZ()-(TatooineTowns.LATITUDE+25))<42)) {
            var bar=new BlockPos(TatooineTowns.EISLEY-24,TatooineTowns.portFloor(level),TatooineTowns.LATITUDE+25);
            var stage=bar.offset(-7,2,2);
            if (level.hasChunkAt(stage) && level.getBlockState(stage).is(Blocks.JUKEBOX)) populate(level,bar,CANTINA);
        }
        int x=TatooineTowns.EISLEY, z=TatooineTowns.COURT_Z;
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive() || Math.abs(player.getX()-x)>48 || Math.abs(player.getZ()-z)>48) continue;
            populate(level,new BlockPos(x,TatooineTowns.courtFloor(level),z));
            return;
        }
    }

    // Only visit ticking chunks. The deterministic identity also keeps two simultaneous
    // visitors from creating two casts. Old saves without the bronze dais stay untouched.
    static void populate(ServerLevel level, BlockPos origin) {
        var marker=origin.offset(0,1,-5);
        if (!level.hasChunkAt(marker) || !level.getBlockState(marker).is(PlanetRegistry.MEDALLION.get())) return;
        populate(level,origin,POSTS);
    }

    static void populate(ServerLevel level, BlockPos origin, Post[] posts) {
        for (var post : posts) {
            var feet=origin.offset(post.x,post.y,post.z);
            if (!level.isPositionEntityTicking(feet) || level.getEntity(post.id)!=null
                    || !level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)) continue;
            var at=Vec3.atBottomCenterOf(feet);
            var type=post.kind.type();
            var box=type.getDimensions().makeBoundingBox(at);
            if (!level.noCollision(box) || !level.getEntities(null,box).isEmpty()) continue;
            var guest=type.create(level);
            if (guest==null) continue;
            guest.setUUID(post.id);
            guest.post=post;
            guest.restrictTo(feet,post.radius);
            guest.setCustomName(Component.literal(post.name));
            guest.moveTo(at.x,at.y,at.z,post.facing,0);
            guest.setYHeadRot(post.facing);
            guest.setYBodyRot(post.facing);
            level.addFreshEntity(guest);
        }
    }

    // Two phrases over a syncopated bass. The sound comes from the actual bandstand.
    private static final int[] LEAD = {12,-1,15,17,-1,19,17,-1, 15,10,-1,-1,12,-1,7,-1,
            12,15,-1,19,22,-1,19,17, -1,15,17,-1,12,-1,-1,-1};
    private static final int[] BASS = {0,7,5,3,0,10,7,3};

    static void perform(Inhabitant guest) {
        if (guest.tickCount%40==0 && (!guest.level().hasNearbyAlivePlayer(guest.getX(),guest.getY(),guest.getZ(),90)
                || !guest.getRestrictCenter().closerThan(guest.blockPosition(),12))) {
            guest.discard();
            return;
        }
        long time=guest.level().getGameTime();
        boolean solo=guest.post==SOLOIST;
        if (time%5!=0 || (!solo && guest.post!=MUSICIAN) || guest.getLastHurtByMob()!=null) return;
        var level=guest.level();
        // Nim listens from the floor and fills in only when the band isn't there.
        var stage=solo ? guest.getRestrictCenter().offset(-3,1,4) : guest.getRestrictCenter().south(3).above();
        if (solo && !level.getEntitiesOfClass(com.pinnacle.pop.entity.CantinaMusician.class,
                new net.minecraft.world.phys.AABB(stage).inflate(8)).isEmpty()) return;
        if (!level.hasChunkAt(stage) || !level.hasNearbyAlivePlayer(stage.getX(),stage.getY(),stage.getZ(),22)) return;
        var box=level.getBlockState(stage);
        if (!box.is(Blocks.JUKEBOX) || box.getValue(JukeboxBlock.HAS_RECORD)) return;
        int beat=(int)(time/5%64);
        if (beat>=48) return;
        if (beat%4==0) level.playSound(null,stage,SoundEvents.NOTE_BLOCK_BASS.value(),SoundSource.RECORDS,
                .56f,pitch(BASS[beat/4%8]));
        if (beat%4==2) level.playSound(null,stage,SoundEvents.NOTE_BLOCK_HAT.value(),SoundSource.RECORDS,.19f,.86f);
        int note=LEAD[solo ? (beat+8)%32 : beat%32];
        if (note>=0) level.playSound(null,stage,(solo ? SoundEvents.NOTE_BLOCK_BANJO : SoundEvents.NOTE_BLOCK_FLUTE).value(),SoundSource.RECORDS,
                .33f,pitch(beat>=32 ? note-5 : note));
    }

    private static float pitch(int key) { return (float)Math.pow(2,(key-12)/12.0); }
}
