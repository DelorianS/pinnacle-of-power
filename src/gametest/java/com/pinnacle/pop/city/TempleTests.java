package com.pinnacle.pop.city;

import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.space.Galaxy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class TempleTests {
    @GameTest(template="arena",batch="temple_upgrade",timeoutTicks=300)
    public static void restoreUneditedGallery(GameTestHelper h) {
        var level=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var chunk=level.getChunk(13,-2);
        var previous=new CityColumn(false,false,true);
        var cursor=new BlockPos.MutableBlockPos();
        for (int x=208;x<224;x++) for (int z=-32;z<-16;z++) {
            var states=previous.build(x,z);
            for (int y=83;y<=309;y++) {
                var state=states[y-CityColumn.MIN];
                if (chunk.getBlockState(cursor.set(x,y,z))!=state) level.setBlock(cursor,state,18);
            }
        }
        var shelf=new BlockPos(211,88,-21);
        var edit=new BlockPos(221,150,-20);
        var original=level.getBlockState(edit);
        level.setBlock(edit,Blocks.EMERALD_BLOCK.defaultBlockState(),18);
        UnderlevelUpgrade.retrofit(level,chunk,true,true);
        h.assertTrue(level.getBlockState(edit).is(Blocks.EMERALD_BLOCK)
                && !level.getBlockState(shelf).is(Coruscant.ARCHIVE.get()),"Protected a player's archive chunk");
        level.setBlock(edit,original,18);
        UnderlevelUpgrade.retrofit(level,chunk,true,true);
        h.assertTrue(level.getBlockState(shelf).is(Coruscant.ARCHIVE.get()),"Untouched archive did not upgrade");
        h.succeed();
    }

    @GameTest(template="arena",batch="temple_residents",timeoutTicks=550)
    public static void dailyRounds(GameTestHelper h) {
        var city=Galaxy.level(h.getLevel().getServer(),Coruscant.CITY);
        var chunks=ChunkPos.rangeClosed(new ChunkPos(9,-2),new ChunkPos(14,2)).toList();
        var roster=TempleJedi.Resident.values();
        for (var role:roster) for (var step:role.steps) {
            h.assertTrue(city.isEmptyBlock(step) && city.isEmptyBlock(step.above())
                    && city.getBlockState(step.below()).isSolid(),"Blocked route for "+role.name+" at "+step);
        }
        for (var chunk:chunks) city.setChunkForced(chunk.x,chunk.z,true);
        h.startSequence().thenWaitUntil(()->{
            for (var role:roster) h.assertTrue(city.isPositionEntityTicking(role.steps[0]),"Temple loading");
        }).thenExecute(()->{
            TempleJedi.populate(city);
            TempleJedi.populate(city);
            var visitors=city.getEntitiesOfClass(TempleJedi.class,new AABB(144,84,-40,240,90,48));
            h.assertTrue(visitors.size()==roster.length,"Expected one Jedi per route, found "+visitors.size());
            for (var role:roster) {
                h.assertTrue(city.getEntity(role.id) instanceof TempleJedi,"Missing resident "+role.name);
                var jedi=(TempleJedi)city.getEntity(role.id);
                h.assertTrue(!jedi.shouldBeSaved(),"Resident would persist in the world save");
                h.assertTrue(jedi.role()==role.ordinal() && jedi.getName().getString().equals(role.name),
                        "Incorrect identity for "+role.name);
            }
        }).thenExecuteAfter(80,()->{
            try {
                for (var role:roster) {
                    var jedi=city.getEntity(role.id);
                    h.assertTrue(jedi!=null && !role.steps[0].closerToCenterThan(jedi.position(),2)
                            && jedi.getBlockY()==85,"Check walking route for "+role.name);
                }
            } finally {
                for (var role:roster) {
                    var jedi=city.getEntity(role.id);
                    if (jedi!=null) jedi.discard();
                }
                for (var chunk:chunks) city.setChunkForced(chunk.x,chunk.z,false);
            }
        }).thenSucceed();
    }
}
