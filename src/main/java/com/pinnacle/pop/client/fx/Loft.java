package com.pinnacle.pop.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** A reusable grid of points skinned with smooth normals. Rows run along a body, columns run around it. */
final class Loft {
    private static final int MAX=64*40;
    private final float[] x=new float[MAX], y=new float[MAX], z=new float[MAX];
    private final float[] nx=new float[MAX], ny=new float[MAX], nz=new float[MAX];
    private int rows,cols;
    private boolean closed;

    /** In a closed grid the last column repeats the first and normals run across the seam. */
    Loft begin(int rows,int cols,boolean closed) {
        if (rows*cols>MAX) throw new IllegalArgumentException("Loft of "+rows+" x "+cols);
        this.rows=rows;
        this.cols=cols;
        this.closed=closed;
        return this;
    }

    void set(int row,int col,double px,double py,double pz) {
        int i=row*cols+col;
        x[i]=(float)px; y[i]=(float)py; z[i]=(float)pz;
    }

    /** Works out normals, facing away from each ring's centre, or upward for an open sheet. */
    Loft smooth() {
        for (int r=0;r<rows;r++) {
            float cx=0,cy=0,cz=0;
            int count=closed ? cols-1 : cols;
            for (int c=0;c<count;c++) { int i=r*cols+c; cx+=x[i]; cy+=y[i]; cz+=z[i]; }
            cx/=count; cy/=count; cz/=count;
            int up=Math.max(0,r-1)*cols, down=Math.min(rows-1,r+1)*cols;
            float vote=0;
            for (int c=0;c<cols;c++) {
                int i=r*cols+c;
                int left=closed ? Math.floorMod(c-1,cols-1) : Math.max(0,c-1);
                int right=closed ? (c+1)%(cols-1) : Math.min(cols-1,c+1);
                int a=r*cols+left, b=r*cols+right, u=up+c, d=down+c;
                // At a pole the ring has no width. Borrow the tangent of the neighbouring ring.
                if (r==0) { a=cols+left; b=cols+right; }
                else if (r==rows-1) { a=(rows-2)*cols+left; b=(rows-2)*cols+right; }
                float ax=x[b]-x[a], ay=y[b]-y[a], az=z[b]-z[a];
                float bx=x[d]-x[u], by=y[d]-y[u], bz=z[d]-z[u];
                float px=ay*bz-az*by, py=az*bx-ax*bz, pz=ax*by-ay*bx;
                float len=Mth.sqrt(px*px+py*py+pz*pz);
                if (len<1e-6f) { px=0; py=1; pz=0; len=1; }
                nx[i]=px/len; ny[i]=py/len; nz[i]=pz/len;
                vote+=closed ? nx[i]*(x[i]-cx)+ny[i]*(y[i]-cy)+nz[i]*(z[i]-cz) : ny[i];
            }
            if (vote<0) for (int c=0;c<cols;c++) { int i=r*cols+c; nx[i]=-nx[i]; ny[i]=-ny[i]; nz[i]=-nz[i]; }
        }
        return this;
    }

    /** Opacity for one row of a glow pass. */
    interface Fade { float at(int row); }

    void draw(VertexConsumer out,PoseStack.Pose pose,float u0,float v0,float u1,float v1,int light) {
        draw(out,pose,u0,v0,u1,v1,light,row->1);
    }

    void draw(VertexConsumer out,PoseStack.Pose pose,float u0,float v0,float u1,float v1,int light,Fade fade) {
        for (int r=0;r<rows-1;r++) {
            float a=fade.at(r), b=fade.at(r+1);
            if (a<=.01f && b<=.01f) continue;
            float va=Mth.lerp(r/(rows-1f),v0,v1), vb=Mth.lerp((r+1)/(rows-1f),v0,v1);
            for (int c=0;c<cols-1;c++) {
                float ua=Mth.lerp(c/(cols-1f),u0,u1), ub=Mth.lerp((c+1)/(cols-1f),u0,u1);
                int i=r*cols+c;
                vertex(out,pose,i,ua,va,a,light);
                vertex(out,pose,i+cols,ua,vb,b,light);
                vertex(out,pose,i+cols+1,ub,vb,b,light);
                vertex(out,pose,i+1,ub,va,a,light);
            }
        }
    }

    private void vertex(VertexConsumer out,PoseStack.Pose pose,int i,float u,float v,float alpha,int light) {
        out.vertex(pose.pose(),x[i],y[i],z[i]).color(1f,1f,1f,alpha).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                .normal(pose.normal(),nx[i],ny[i],nz[i]).endVertex();
    }
}
