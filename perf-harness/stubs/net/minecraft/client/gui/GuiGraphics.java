package net.minecraft.client.gui;
import net.minecraft.network.chat.Component;
public class GuiGraphics {
  public long fills, gradients, strings, pushes, scissors;
  public final Pose pose = new Pose(); { pose.owner=this; }
  public static class Pose { public long n; int depth; public java.util.List<int[]> cur=new java.util.ArrayList<>(); public long merged, raw;
    public void pushMatrix(){n++;depth++; if(owner!=null)owner.mstack.push(owner.m.clone());} 
    public static boolean probe=false;
    public void popMatrix(){ depth--; if(owner!=null)owner.m=owner.mstack.pop(); if(probe&&depth==0){ raw+=cur.size(); merged+=merge(cur).size(); cur.clear(); } }
    public GuiGraphics owner;
    public void scale(float a,float b){ if(owner!=null){owner.m[0]*=a;owner.m[2]*=b;} } public void translate(float a,float b){ if(owner!=null){owner.m[1]+=owner.m[0]*a;owner.m[3]+=owner.m[2]*b;} }
    static java.util.List<int[]> merge(java.util.List<int[]> in){
      java.util.List<int[]> r=new java.util.ArrayList<>(in);
      boolean ch=true; while(ch){ ch=false;
        // sort by y0,y1,x0 and merge horizontally; then by x0,x1,y0 and merge vertically
        r.sort((p,q)->p[5]!=q[5]?Integer.compare(p[5],q[5]):p[1]!=q[1]?Integer.compare(p[1],q[1]):p[3]!=q[3]?Integer.compare(p[3],q[3]):Integer.compare(p[0],q[0]));
        java.util.List<int[]> o=new java.util.ArrayList<>();
        for(int[] x:r){ int[] l=o.isEmpty()?null:o.get(o.size()-1);
          if(l!=null&&l[5]==x[5]&&l[1]==x[1]&&l[3]==x[3]&&l[2]==x[0]){l[2]=x[2];ch=true;} else o.add(x.clone()); }
        r=o;
        r.sort((p,q)->p[5]!=q[5]?Integer.compare(p[5],q[5]):p[0]!=q[0]?Integer.compare(p[0],q[0]):p[2]!=q[2]?Integer.compare(p[2],q[2]):Integer.compare(p[1],q[1]));
        o=new java.util.ArrayList<>();
        for(int[] x:r){ int[] l=o.isEmpty()?null:o.get(o.size()-1);
          if(l!=null&&l[5]==x[5]&&l[0]==x[0]&&l[2]==x[2]&&l[3]==x[1]){l[3]=x[3];ch=true;} else o.add(x.clone()); }
        r=o; }
      return r; } }
  public Pose pose(){return pose;}
  public static boolean tag=false; public static java.util.Map<String,Long> tags=new java.util.TreeMap<>();
  public void fill(int a,int b,int c,int d,int col){fills++; sink+=a^b^c^d^col; if(Pose.probe){ if(pose.depth>0) pose.cur.add(new int[]{a,b,c,d,0,col}); else pose.raw++; } paint(a,b,c,d,col,col);
    if(tag){ String[] f=StackWalker.getInstance().walk(st->{String draw="?",menu="?";
        for(var fr:(Iterable<StackWalker.StackFrame>)st.toList()){
          String cn=fr.getClassName(), mn=fr.getMethodName();
          if(draw.equals("?")&&cn.endsWith(".Draw")) draw=mn;
          if(cn.endsWith("MenuScreen")&&menu.equals("?")) menu=mn+":"+fr.getLineNumber();
        } return new String[]{menu,draw};});
      tags.merge(f[0]+" > "+f[1],1L,Long::sum);} }
  public void fillGradient(int a,int b,int c,int d,int c1,int c2){gradients++; sink+=a^b; paint(a,b,c,d,c1,c2);}
  public void drawString(Font f,Component c,int x,int y,int col,boolean sh){strings++; sink+=x+y;}
  public void drawString(Font f,String s,int x,int y,int col,boolean sh){strings++; sink+=x+y;}
  public void enableScissor(int a,int b,int c,int d){scissors++; clip=new int[]{(int)Math.round(a*guiScale),(int)Math.round(b*guiScale),(int)Math.round(c*guiScale),(int)Math.round(d*guiScale)};} public void disableScissor(){clip=null;}
  public static long sink;
  // ---- optional software canvas (physical pixels) used for visual regression checks
  public int[] canvas; public int cw, ch; public double guiScale=1;
  double[] m={1,0,1,0}; // x_dev = m0*x+m1 ; y_dev = m2*y+m3 (in GUI units)
  java.util.ArrayDeque<double[]> mstack=new java.util.ArrayDeque<>();
  int[] clip=null;
  public void initCanvas(int w,int h,double s,int bg){canvas=new int[w*h];cw=w;ch=h;guiScale=s;java.util.Arrays.fill(canvas,bg);}
  void paint(double x0,double y0,double x1,double y1,int c0,int c1){
    if(canvas==null)return;
    int X0=(int)Math.round((m[0]*x0+m[1])*guiScale),X1=(int)Math.round((m[0]*x1+m[1])*guiScale);
    int Y0=(int)Math.round((m[2]*y0+m[3])*guiScale),Y1=(int)Math.round((m[2]*y1+m[3])*guiScale);
    if(clip!=null){X0=Math.max(X0,clip[0]);Y0=Math.max(Y0,clip[1]);X1=Math.min(X1,clip[2]);Y1=Math.min(Y1,clip[3]);}
    X0=Math.max(X0,0);Y0=Math.max(Y0,0);X1=Math.min(X1,cw);Y1=Math.min(Y1,ch);
    for(int y=Y0;y<Y1;y++){ int c=c0; if(c0!=c1){ float t=(Y1-Y0)<=1?0:(y-Y0)/(float)(Y1-Y0-1); c=lerp(c0,c1,t);} 
      int a=c>>>24; if(a==0)continue; int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
      for(int x=X0;x<X1;x++){ int d=canvas[y*cw+x]; int dr=(d>>16)&255,dg=(d>>8)&255,db=d&255;
        dr=(r*a+dr*(255-a)+127)/255; dg=(g*a+dg*(255-a)+127)/255; db=(b*a+db*(255-a)+127)/255;
        canvas[y*cw+x]=(dr<<16)|(dg<<8)|db; } } }
  static int lerp(int a,int b,float t){int r=0;for(int sh=24;sh>=0;sh-=8){int x=(a>>>sh)&255,y=(b>>>sh)&255;r|=((int)Math.round(x+(y-x)*t))<<sh;}return r;}

  public void reset(){fills=gradients=strings=pushes=scissors=0;pose.n=0;pose.raw=0;pose.merged=0;}
}
