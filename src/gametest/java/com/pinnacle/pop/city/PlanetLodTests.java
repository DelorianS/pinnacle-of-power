package com.pinnacle.pop.city;

import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@GameTestHolder(PinnacleOfPower.MODID)
@PrefixGameTestTemplate(false)
public class PlanetLodTests {
    @GameTest(template="arena", batch="distant")
    public static void customOrbitsFallBackToDh(GameTestHelper h) {
        for (var level : h.getLevel().getServer().getAllLevels()) {
            if (!level.dimension().location().equals(Coruscant.ORBIT)) continue;
            var settings=((FlatLevelSource)level.getChunkSource().getGenerator()).settings();
            var stone=settings.withBiomeAndLayers(List.of(new FlatLayerInfo(1,Blocks.STONE)),
                    settings.structureOverrides(),settings.getBiome());
            var structures=settings.withBiomeAndLayers(settings.getLayersInfo(),Optional.empty(),settings.getBiome());
            var lakes=settings.withBiomeAndLayers(settings.getLayersInfo(),settings.structureOverrides(),settings.getBiome());
            lakes.setAddLakes();
            for (var changed : List.of(stone,structures,lakes))
                h.assertTrue(!PlanetColumns.emptyOrbit(new FlatLevelSource(changed)), "Empty orbit shortcut hid terrain");
            h.succeed();
            return;
        }
        h.fail("Missing test orbit");
    }

    @GameTest(template="arena", batch="distant")
    public static void sectionEdges(GameTestHelper h) {
        for (int detail=0; detail<=2; detail++) {
            int step=1<<detail;
            int chunks=4*step;
            for (int origin : new int[]{-2*chunks,-chunks,0,chunks}) {
                for (int i=0; i<64; i++) {
                    int x=PlanetColumns.sample(origin,i,detail);
                    h.assertTrue(Math.floorDiv(x,step)==origin*16/step+i, "Sample outside its cell");
                    h.assertTrue(Math.floorMod(x,step)==step/2, "Uneven sample spacing");
                }
                h.assertTrue(PlanetColumns.sample(origin,63,detail)+step==
                        PlanetColumns.sample(origin+chunks,0,detail), "Section seam");
            }
        }
        h.succeed();
    }

    @GameTest(template="arena", batch="distant")
    public static void terrainMatchesGenerator(GameTestHelper h) {
        var expected = new HashSet<>(Set.of("coruscant","naboo","bespin","geonosis","kessel",
                "dathomir","mandalore","moraband","yavin_4","ilum","kamino",
                "eclipse","starlight_vault","tython","mustafar",
                "coruscant_orbit","naboo_orbit","bespin_orbit","geonosis_orbit","kessel_orbit",
                "mandalore_orbit","yavin_4_orbit","ilum_orbit","kamino_orbit"));
        for (var level : h.getLevel().getServer().getAllLevels()) {
            var id=level.dimension().location();
            var source=level.getChunkSource();
            var gen=source.getGenerator();
            var terrain=PlanetColumns.of(level);
            if (!id.getNamespace().equals(PinnacleOfPower.MODID) || !expected.remove(id.getPath())) {
                h.assertTrue(terrain==null,"Unexpected sampler on "+id);
                continue;
            }
            h.assertTrue(terrain!=null && terrain.height()==level.getHeight()
                    && gen.getBiomeSource().possibleBiomes().size()==1, "Incompatible sampler on "+id);
            var worker=terrain.factory().get();
            var other=terrain.factory().get();
            for (int[] pos : new int[][]{{0,0},{-1,-1},{192,0},{0,568},{606,0},{-607,0},
                    {1011,-800},{-33,30},{-132,-95},{23,-43},{-2,605},{1,0}}) {
                int x=pos[0], z=pos[1];
                var states=worker.at(x,z);
                var reference=gen.getBaseColumn(x,z,level,source.randomState());
                other.at(x+47,z-3);
                for (int y=0; y<terrain.height(); y++) {
                    var block=reference.getBlock(y+level.getMinBuildHeight());
                    if (states==null ? !block.isAir() : states[y]!=block)
                        h.fail("LOD mismatch on "+id+" at "+x+","+(y+level.getMinBuildHeight())+","+z);
                }
            }
        }
        h.assertTrue(expected.isEmpty(),"Missing dimensions "+expected);
        h.succeed();
    }
}
