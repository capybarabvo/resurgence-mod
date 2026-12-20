package com.resurgence.client.ui;
import java.util.*;
public class Diff {
  interface Draw { void run(Raster.Sink s); }
  static float[] field(int W,int H,java.util.function.Consumer<Object> unused,java.util.function.Function<Raster.Sink,Integer> f,int[] cnt){
    float[] t=new float[W*H]; Arrays.fill(t,1f);
    Raster.Sink s=(x0,y0,x1,y1,c)->{ if(x0>=x1||y0>=y1)return; float a=(c>>>24)/255f;
      for(int y=Math.max(0,y0);y<Math.min(H,y1);y++)for(int x=Math.max(0,x0);x<Math.min(W,x1);x++) t[y*W+x]*=(1-a); };
    cnt[0]=f.apply(s); return t; }
  public static void main(String[] a){
    Random R=new Random(42); int W=420,H=360;
    double worstC=0, worstH=0, sumRatioC=0, sumRatioH=0; int n=0; int inexact=0;
    for(int it=0; it<600; it++){
      int w=8+R.nextInt(160), h=8+R.nextInt(120); int r=R.nextInt(Math.min(w,h)/2+1);
      int spread=3+R.nextInt(15);                  // 3..17 -> d = 1..3  (the small-shadow path)
      float st=0.05f+R.nextFloat()*0.55f; int x=60+R.nextInt(120), y=60+R.nextInt(100);
      int[] cr={0},cc={0},ch={0};
      float[] ref=field(W,H,null,s->{ int[] n0={0}; RasterOld.Sink cs=(p,q,u,v,c)->{n0[0]++;s.fill(p,q,u,v,c);}; RasterOld.shadow(cs,x,y,w,h,r,spread,st,0,false); return n0[0];},cr);
      float[] cmp=field(W,H,null,s->{ int[] n0={0}; Raster.Sink cs=(p,q,u,v,c)->{n0[0]++;s.fill(p,q,u,v,c);}; Raster.shadow(cs,x,y,w,h,r,spread,st,0,false); return n0[0];},cc);
      float[] hrd=field(W,H,null,s->{ int[] n0={0}; Raster.Sink cs=(p,q,u,v,c)->{n0[0]++;s.fill(p,q,u,v,c);}; Raster.shadow(cs,x,y,w,h,r,spread,st,0,true); return n0[0];},ch);
      double mC=0,mH=0; for(int i=0;i<ref.length;i++){ mC=Math.max(mC,Math.abs(ref[i]-cmp[i])*255); mH=Math.max(mH,Math.abs(ref[i]-hrd[i])*255);} 
      worstC=Math.max(worstC,mC); worstH=Math.max(worstH,mH); if(mC>2.0) inexact++;
      if(cr[0]>0){ sumRatioC+=cc[0]/(double)cr[0]; sumRatioH+=ch[0]/(double)cr[0]; n++; }
    }
    System.out.printf("600 random shadows (w,h,r,spread,strength all random, incl. pills/circles/r=0):%n");
    System.out.printf("  high quality  (composite): worst pixel error %.2f/255, shapes with error > 2/255: %d, avg rects %.0f%% of old%n", worstC, inexact, 100*sumRatioC/n);
    System.out.printf("  balanced      (hard)     : worst pixel error %.1f/255 (isolated edge pixels), avg rects %.0f%% of old%n", worstH, 100*sumRatioH/n);
  }
}
