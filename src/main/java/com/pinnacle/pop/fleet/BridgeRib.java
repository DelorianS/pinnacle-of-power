package com.pinnacle.pop.fleet;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Five continuous sections of a 22.5 degree window mullion, mirrored about the command aisle. */
public final class BridgeRib extends Block {
    private static final IntegerProperty SECTION = IntegerProperty.create("section",0,4);
    private static final BooleanProperty LEFT = BooleanProperty.create("left");
    private static final double LEAN = Math.tan(Math.PI / 8);

    public BridgeRib() {
        super(Properties.of().strength(3,6).sound(SoundType.METAL).noOcclusion().dynamicShape());
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(SECTION,LEFT);
    }

    static void place(int side, FlightDeck deck) {
        var rib=FlightDeck.panel("bridge_rib").defaultBlockState().setValue(LEFT,side<0);
        for (int i=0;i<5;i++) {
            for (int x : new int[]{3,6,10}) {
                deck.section(side*(x+offset(i)),15+i,9,rib.setValue(SECTION,i));
            }
        }
    }

    private static int offset(int i) {
        return i==0 ? 1 : i==4 ? -1 : 0;
    }

    /** Project a contact onto the nearer rib plane before drawing its targeting marker. */
    public static boolean blocksMarker(double x,double y) {
        double line=Math.abs(x)-(17.5-y)*LEAN;
        return Math.abs(line-3)<.41 || Math.abs(line-6)<.41 || Math.abs(line-10)<.41;
    }

    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        int i=state.getValue(SECTION);
        double x=8+(state.getValue(LEFT)?-16:16)*((2-i)*LEAN-offset(i));
        return box(x-6,0,2,x+6,16,14);
    }
}
