package com.pinnacle.pop.client;

import com.mojang.blaze3d.vertex.*;
import com.pinnacle.pop.geonosis.GeonosisColumn;
import com.pinnacle.pop.net.SurfaceScan;
import com.pinnacle.pop.space.OrbitalTerrain;
import net.minecraft.Util;
import net.minecraft.world.level.material.MapColor;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;

/** World-anchored clipmap. Coarse rings share all boundary vertices with the next finer ring. */
final class PlanetMesh {
    private static final int R=96, SIDE=2*R+1, MAX_STEP=64;
    private static final BufferBuilder BUILDER=new BufferBuilder(3_200_000);
    private static CompletableFuture<Bake> pending;
    private static VertexBuffer buffer;
    private static Bake current;
    private static volatile OrbitalTerrain active;
    private static boolean failed;

    private record Bake(OrbitalTerrain planet,int x,int z,SurfaceScan scan,boolean coarse,int[][] samples,
                        BufferBuilder.RenderedBuffer mesh) {}

    static void reset() {
        active=null;
        if(buffer!=null) buffer.close();
        buffer=null;
        current=null;
        failed=false;
    }

    static boolean prepare(OrbitalTerrain planet,double x,double z,SurfaceScan scan) {
        if(active!=planet) {
            reset();
            active=planet;
        }
        if(pending!=null && pending.isDone()) {
            try {
                var done=pending.join();
                if(done!=null && done.planet==planet) {
                    if(buffer==null) buffer=new VertexBuffer(VertexBuffer.Usage.STATIC);
                    buffer.bind();
                    buffer.upload(done.mesh);
                    VertexBuffer.unbind();
                    current=done;
                } else if(done!=null) done.mesh.release();
            } catch(RuntimeException ex) {
                failed=true;
                LoggerFactory.getLogger("pinnacleofpower").warn("Could not build planetary horizon",ex);
            }
            pending=null;
        }
        if(!failed && pending==null && (current==null || current.coarse || current.scan!=scan
                || Math.max(Math.abs(x-current.x),Math.abs(z-current.z))>64)) {
            int cx=(int)Math.round(x/MAX_STEP)*MAX_STEP,cz=(int)Math.round(z/MAX_STEP)*MAX_STEP;
            var previous=current;
            pending=CompletableFuture.supplyAsync(()->bake(planet,cx,cz,scan,previous), Util.backgroundExecutor());
        }
        return current!=null;
    }

    static int x() { return current.x; }
    static int z() { return current.z; }
    static VertexBuffer buffer() { return buffer; }

    private static Bake bake(OrbitalTerrain planet,int x,int z,SurfaceScan scan,Bake previous) {
        // Only one bake can be in flight. Reuse native scratch storage after the GL thread uploads it.
        long started=Util.getMillis();
        var columns=planet.columns();
        boolean coarse=previous==null;
        int[][] cache=new int[7][];
        for(int step=MAX_STEP;step>0;step/=2) {
            int index=Integer.numberOfTrailingZeros(step);
            int[] old=previous==null ? null : previous.samples[index];
            // A fresh live scan changes the overlay, never the underlying columns. Reuse the
            // whole ring, including the empty sky around Cloud City, until the origin moves.
            if(old!=null && previous.x==x && previous.z==z) {
                cache[index]=old;
                continue;
            }
            int[] grid=cache[index]=new int[SIDE*SIDE];
            for(int j=0;j<SIDE;j++) {
                if(active!=planet) return null;
                for(int i=0;i<SIDE;i++) {
                    int dx=(i-R)*step,dz=(j-R)*step;
                    if(!coarse && step>1 && Math.max(Math.abs(dx),Math.abs(dz))<step*R/2) continue;
                    int wx=x+dx,wz=z+dz;
                    int u=old==null?0:i+(x-previous.x)/step,v=old==null?0:j+(z-previous.z)/step;
                    int value=old!=null && u>=0 && v>=0 && u<SIDE && v<SIDE ? old[v*SIDE+u] : 0;
                    if(value==0 && planet==OrbitalTerrain.DESERT && step>=4 && (Math.abs(wx)>128 || Math.abs(wz)>165)) {
                        int top=GeonosisColumn.height(wx,wz);
                        value=OrbitalTerrain.pack(top+1,GeonosisColumn.ridge(wx,wz,top));
                    }
                    if(value==0) value=planet.sample(columns,wx,wz);
                    grid[j*SIDE+i]=value;
                }
            }
            if(coarse) break;
        }
        BUILDER.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        // Sky quad. Alpha zero is reserved for rays outside the terrain mesh.
        for(int i=0;i<4;i++) BUILDER.vertex(i<2?-8:8,i==0||i==3?4:-4,-1).color(0,0,0,0).endVertex();
        for(int step=MAX_STEP;step>0;step/=2) {
            int[] grid=cache[Integer.numberOfTrailingZeros(step)];
            for(int j=-R;j<R;j++) for(int i=-R;i<R;i++) {
                if(!coarse && step>1 && i>=-R/2 && i<R/2 && j>=-R/2 && j<R/2) continue;
                if(planet==OrbitalTerrain.CITY && step<=8) {
                    block(scan,x,z,grid,step,i,j);
                    continue;
                }
                vertex(planet,scan,x,z,grid,step,i,j);
                vertex(planet,scan,x,z,grid,step,i,j+1);
                vertex(planet,scan,x,z,grid,step,i+1,j+1);
                vertex(planet,scan,x,z,grid,step,i+1,j);
            }
            if(coarse) break;
        }
        LoggerFactory.getLogger("pinnacleofpower").debug("Horizon {} at {},{} (coarse={}) in {}ms",planet,x,z,coarse,Util.getMillis()-started);
        return new Bake(planet,x,z,scan,coarse,cache,BUILDER.end());
    }

    // Tall buildings need flat roofs and vertical walls. Sample each grid cell once
    // and close its exposed edges, including a skirt where the next ring begins.
    private static void block(SurfaceScan scan,int x,int z,int[] grid,int s,int i,int j) {
        int dx=i*s,dz=j*s;
        int index=(j+R)*SIDE+i+R;
        int value=cell(scan,x+dx,z+dz,grid[index]);
        int y=OrbitalTerrain.height(value);
        int rgb=OrbitalTerrain.color(value).col;
        if(rgb==0) rgb=OrbitalTerrain.CITY.soil;
        int flags=128-6*(value&15);
        point(dx,y,dz,rgb,flags);
        point(dx,y,dz+s,rgb,flags);
        point(dx+s,y,dz+s,rgb,flags);
        point(dx+s,y,dz,rgb,flags);
        for(int d=0;d<4;d++) {
            int u=d==0?-1:d==1?1:0, v=d==2?-1:d==3?1:0;
            int a=i+u,b=j+v;
            boolean edge=a< -R || a>=R || b< -R || b>=R
                    || s>1 && a>=-R/2 && a<R/2 && b>=-R/2 && b<R/2;
            int floor=edge ? -64 : OrbitalTerrain.height(cell(scan,x+dx+u*s,z+dz+v*s,grid[index+u+v*SIDE]));
            if(floor>=y) continue;
            int x0=dx+(u>0?s:0),z0=dz+(v>0?s:0),x1=x0+(u==0?s:0),z1=z0+(v==0?s:0);
            int wall=u==0?0x707784:0x585c69;
            point(x0,y,z0,wall,128);
            point(x1,y,z1,wall,128);
            point(x1,floor,z1,wall,128);
            point(x0,floor,z0,wall,128);
        }
    }

    private static int cell(SurfaceScan scan,int x,int z,int fallback) {
        int live=scan==null?0:scan.sample(x,z);
        return live==0 ? fallback : live;
    }

    private static void vertex(OrbitalTerrain planet,SurfaceScan scan,int x,int z,int[] grid,int step,int i,int j) {
        // Collapse every other vertex on the outer rim. The neighbour's edge is twice as long.
        if(step<MAX_STEP) {
            if(Math.abs(i)==R) j&=~1;
            if(Math.abs(j)==R) i&=~1;
        }
        int dx=i*step,dz=j*step;
        int value=scan==null ? 0 : scan.sample(x+dx,z+dz);
        if(value==0) value=grid[(j+R)*SIDE+i+R];
        int y=value==0 ? planet.datum : OrbitalTerrain.height(value);
        // Expansion worlds grade the strip at a seed-dependent elevation.
        if(planet==OrbitalTerrain.DUNES && scan!=null && scan.fixed() && scan.sample(x+dx,z+dz)==0)
            y+=scan.arrival().getY()-46-planet.datum;
        MapColor material=OrbitalTerrain.color(value);
        int rgb=material==MapColor.NONE ? planet.soil : material.col;
        int flags=128-6*(value&15);
        if(material==MapColor.WATER) {
            flags=255;
            rgb=planet==OrbitalTerrain.LAKES ? 0x216587 : 0x1e3956;
        } else if(material==MapColor.GRASS || material==MapColor.PLANT) rgb=0x52723e;
        else if(value==0) flags=4;
        point(dx,y,dz,rgb,flags);
    }

    private static void point(int dx,int y,int dz,int rgb,int flags) {
        BUILDER.vertex(dx,y,dz).color(rgb>>16&255,rgb>>8&255,rgb&255,flags).endVertex();
    }
}
