package com.pinnacle.pop.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.pinnacle.pop.fleet.Starport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.HashSet;

/** Bake exposed faces once per atlas. The moving proxy and the real ship share their datum. */
final class LandingMesh {
    private static VertexBuffer pier,ship;
    private static boolean dreadnaught;
    private static TextureAtlasSprite atlas;
    private static ResourceLocation pierWorld;
    private static final AABB CUBE=new AABB(0,0,0,1,1,1);
    private static final int[][] CORNERS={{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6},{0,4,6,2},{1,3,7,5}};

    static void close() {
        if(ship!=null) ship.close();
        if(pier!=null) pier.close();
        ship=pier=null;
        atlas=null;
    }

    private static TextureAtlasSprite sprite(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state).getParticleIcon();
    }

    private static VertexBuffer bake(boolean hull,ResourceLocation world,boolean providence) {
        var cells=hull ? Starport.carrier(providence) : Starport.model(false,world);
        var solid=new HashSet<BlockPos>();
        var textures=new HashMap<BlockState,TextureAtlasSprite>();
        for(var cell:cells) if(cell.state().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,cell.pos())) solid.add(cell.pos());
        var builder=new BufferBuilder(2_097_152);
        builder.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        for(var cell:cells) {
            var state=cell.state();
            if(!hull && state.is(Blocks.WAXED_OXIDIZED_COPPER)) state=Starport.trim(world);
            var pos=cell.pos();
            var sprite=textures.computeIfAbsent(state,LandingMesh::sprite);
            if(solid.contains(pos)) faces(builder,solid,pos,CUBE,sprite,state.getLightEmission()>0);
            else for(var box:state.getShape(EmptyBlockGetter.INSTANCE,pos).toAabbs())
                faces(builder,solid,pos,box,sprite,false);
        }
        var buffer=new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(builder.end());
        VertexBuffer.unbind();
        return buffer;
    }

    private static void faces(BufferBuilder out,HashSet<BlockPos> solid,BlockPos p,AABB box,TextureAtlasSprite s,boolean lamp) {
        for(var direction:Direction.values()) {
            if(box==CUBE && solid.contains(p.relative(direction))) continue;
            int shade=lamp?255:switch(direction) {
                case UP -> 242;
                case DOWN -> 106;
                case EAST,WEST -> 164;
                default -> 199;
            };
            int[] corners=CORNERS[direction.ordinal()];
            for(int i=0;i<4;i++) {
                int corner=corners[i];
                double x=(corner&1)==0?box.minX:box.maxX;
                double y=(corner&2)==0?box.minY:box.maxY;
                double z=(corner&4)==0?box.minZ:box.maxZ;
                out.vertex(p.getX()+x-.5,p.getY()+y,p.getZ()+z-.5)
                        .uv(i<2?s.getU0():s.getU1(),i==1||i==2?s.getV0():s.getV1())
                        .color(shade,shade,shade,255).endVertex();
            }
        }
    }

    static void draw(boolean hull,Matrix4f matrix,float day,ResourceLocation world,boolean providence) {
        draw(hull,matrix,day,world,providence,1);
    }

    static void draw(boolean hull,Matrix4f matrix,float day,ResourceLocation world,boolean providence,float opacity) {
        var current=sprite(Blocks.STONE.defaultBlockState());
        if(current!=atlas) { close(); atlas=current; }
        if(hull && (ship==null || dreadnaught!=providence)) {
            if(ship!=null) ship.close();
            ship=bake(true,world,providence);
            dreadnaught=providence;
        }
        if(!hull && (pier==null || !world.equals(pierWorld))) {
            if(pier!=null) pier.close();
            pier=bake(false,world,false);
            pierWorld=world;
        }
        var buffer=hull?ship:pier;
        RenderSystem.setShaderTexture(0,TextureAtlas.LOCATION_BLOCKS);
        RenderSystem.setShaderColor(.39f+.61f*day,.46f+.54f*day,.62f+.38f*day,opacity);
        buffer.bind();
        buffer.drawWithShader(matrix,RenderSystem.getProjectionMatrix(),GameRenderer.getPositionTexColorShader());
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1,1,1,1);
    }
}
