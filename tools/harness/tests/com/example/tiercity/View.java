package com.example.tiercity;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
/**
 * 원근 시점 렌더(원작 장면과 비교용). 인자: camX camY camZ yaw(도, 0 = +x, 90 = +z) pitch(도, 위 +) fov(세로, 도) W H maxDist 출력.png [yMin yMax]
 * 컬럼마다 블록 줄(run)을 캐시하고 DDA로 광선을 쏜다. 면 방향 음영 + 거리 안개, 하늘 패널(위층 아랫면)은 하늘색.
 */
public class View {
  static long seed = 0x1234567890ABCDEFL;
  static CityLayout.Params P = CityLayout.Params.DEFAULT;
  static int Y0 = 150, Y1 = 1100;
  static final HashMap<Long, int[]> cache = new HashMap<>();
  static final List<String> pal = new ArrayList<>(List.of("AIR"));
  static final HashMap<String,Integer> palIdx = new HashMap<>(Map.of("AIR",0));
  static int id(String s){ Integer i=palIdx.get(s); if(i==null){ i=pal.size(); pal.add(s); palIdx.put(s,i);} return i; }
  static int[] runs(int x,int z){
    long k=((long)x<<32)^(z&0xffffffffL);
    int[] r=cache.get(k); if (r!=null) return r;
    CityLayout.Column c=CityLayout.column(P,seed,x,z);
    ArrayList<Integer> L=new ArrayList<>();
    if (!c.isEmpty()) {
      int top=Math.min(Y1,c.topSolid()+2), cur=-1, start=0;
      for (int y=Y0;y<=top;y++){ String n=CityLayout.block(seed,c,x,y,z).toString(); int b=(n.equals("SNOW")||n.endsWith("_CARPET"))?0:id(n);
        if (b!=cur){ if (cur>0){ L.add(start); L.add(y-1); L.add(cur);} cur=b; start=y; } }
      if (cur>0){ L.add(start); L.add(top); L.add(cur);} }
    r=new int[L.size()]; for (int i=0;i<r.length;i++) r[i]=L.get(i);
    cache.put(k,r); return r;
  }
  static int at(int x,int y,int z){ if (y<Y0||y>Y1) return 0; int[] r=runs(x,z); for (int i=0;i<r.length;i+=3) if (y>=r[i]&&y<=r[i+1]) return r[i+2]; return 0; }
  static final HashMap<String,int[]> COL=new HashMap<>();
  static void c(String n,int r,int g,int b){ COL.put(n,new int[]{r,g,b}); }
  static {
    c("LIGHT_GRAY_CONCRETE",176,178,180); c("GRAY_CONCRETE",92,96,100); c("BLACK_CONCRETE",38,40,44); c("WHITE_CONCRETE",232,233,234);
    c("POLISHED_ANDESITE",134,136,135); c("ANDESITE",130,130,131); c("STONE",125,125,125); c("COBBLESTONE",118,118,118);
    c("SMOOTH_STONE",160,160,160); c("STONE_BRICKS",122,121,122); c("CRACKED_STONE_BRICKS",112,112,112);
    c("SNOW_BLOCK",236,242,248); c("GLASS",170,190,200); c("IRON_BARS",120,120,122); c("RAW_IRON_BLOCK",160,110,85);
    c("POLISHED_BLACKSTONE",52,48,54); c("POLISHED_DEEPSLATE",72,72,78); c("IRON_BLOCK",210,210,210); c("CHAIN",60,60,66);
    c("SPRUCE_PLANKS",112,82,50); c("SPRUCE_SLAB",112,82,50); c("SPRUCE_FENCE",112,82,50); c("CALCITE",225,226,220);
    c("WATER",60,90,140); c("LIGHT_BLUE_CONCRETE",-1,-1,-1); c("BROWN_TERRACOTTA",77,52,36); c("TERRACOTTA",150,92,66);
  }
  static int[] colorOf(String n){
    int[] c=COL.get(n); if (c!=null) return c;
    String m=n.replace("_SLAB","").replace("_STAIRS","").replace("_WALL","");
    if (!m.equals(n)) { c=COL.get(m); if (c==null) c=COL.get(m+"S"); if (c==null && m.startsWith("POLISHED_ANDESITE")) c=COL.get("POLISHED_ANDESITE"); if (c!=null) return c; }
    if (n.contains("CONCRETE")) return new int[]{150,150,150};
    if (n.contains("LAMP")||n.contains("LIGHT")||n.contains("LANTERN")||n.contains("FROGLIGHT")) return new int[]{240,215,150};
    return new int[]{128,126,124};
  }
  public static void main(String[] a) throws Exception {
    double cx=Double.parseDouble(a[0]), cy=Double.parseDouble(a[1]), cz=Double.parseDouble(a[2]);
    double yaw=Math.toRadians(Double.parseDouble(a[3])), pitch=Math.toRadians(Double.parseDouble(a[4])), fov=Math.toRadians(Double.parseDouble(a[5]));
    int W=Integer.parseInt(a[6]), H=Integer.parseInt(a[7]); double maxD=Double.parseDouble(a[8]); String out=a[9];
    if (a.length>11){ Y0=Integer.parseInt(a[10]); Y1=Integer.parseInt(a[11]); }
    double[] f={Math.cos(pitch)*Math.cos(yaw), Math.sin(pitch), Math.cos(pitch)*Math.sin(yaw)};
    double[] rgt={-Math.sin(yaw),0,Math.cos(yaw)};
    double[] up={rgt[1]*f[2]-rgt[2]*f[1], rgt[2]*f[0]-rgt[0]*f[2], rgt[0]*f[1]-rgt[1]*f[0]};
    if (up[1]<0){ up[0]=-up[0]; up[1]=-up[1]; up[2]=-up[2]; }
    double th=Math.tan(fov/2), tw=th*W/H;
    BufferedImage img=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
    long t0=System.nanoTime();
    for (int py=0;py<H;py++){
      for (int px=0;px<W;px++){
        double sx=(2*(px+0.5)/W-1)*tw, sy=(1-2*(py+0.5)/H)*th;
        double dx=f[0]+sx*rgt[0]+sy*up[0], dy=f[1]+sx*rgt[1]+sy*up[1], dz=f[2]+sx*rgt[2]+sy*up[2];
        double l=Math.sqrt(dx*dx+dy*dy+dz*dz); dx/=l; dy/=l; dz/=l;
        int[] rgb=trace(cx,cy,cz,dx,dy,dz,maxD);
        img.setRGB(px,py,(rgb[0]<<16)|(rgb[1]<<8)|rgb[2]);
      }
      if (py%40==0) System.out.printf("  줄 %d/%d, 컬럼 %d, %.0f초%n", py, H, cache.size(), (System.nanoTime()-t0)/1e9);
    }
    javax.imageio.ImageIO.write(img,"png",new File(out));
    System.out.println(out+" "+W+"x"+H);
  }
  static int[] sky(double dy){ double t=Math.max(0,Math.min(1,dy*1.6+0.1)); return new int[]{(int)(196-90*t),(int)(210-70*t),(int)(218-40*t)}; }
  static int[] trace(double ox,double oy,double oz,double dx,double dy,double dz,double maxD){
    int x=(int)Math.floor(ox), y=(int)Math.floor(oy), z=(int)Math.floor(oz);
    int sx=dx>0?1:-1, sy=dy>0?1:-1, sz=dz>0?1:-1;
    double tdx=Math.abs(1/dx), tdy=Math.abs(1/dy), tdz=Math.abs(1/dz);
    double tmx=(dx>0?(x+1-ox):(ox-x))*tdx, tmy=(dy>0?(y+1-oy):(oy-y))*tdy, tmz=(dz>0?(z+1-oz):(oz-z))*tdz;
    double t=0; int face=1;
    while (t<maxD){
      if (tmx<tmy && tmx<tmz){ x+=sx; t=tmx; tmx+=tdx; face=0; }
      else if (tmy<tmz){ y+=sy; t=tmy; tmy+=tdy; face=1; }
      else { z+=sz; t=tmz; tmz+=tdz; face=2; }
      if ((y<Y0 && dy<0) || (y>Y1 && dy>0)) break;
      int b=at(x,y,z);
      if (b==0) continue;
      String n=pal.get(b);
      int[] c=colorOf(n);
      if (c[0]<0) return fog(sky(dy), t*0.3, dy);               // 하늘 패널: 하늘
      double sh = face==1 ? (dy<0 ? 1.0 : 0.5) : face==0 ? (dx<0 ? 0.86 : 0.66) : (dz<0 ? 0.78 : 0.72);
      double nz=0.94+0.06*((CityLayout.hash(7,x*31+y,z,5)>>>40&255)/255.0);
      int[] col={(int)(c[0]*sh*nz),(int)(c[1]*sh*nz),(int)(c[2]*sh*nz)};
      return fog(col,t,dy);
    }
    return sky(dy);
  }
  static int[] fog(int[] c,double t,double dy){
    double k=1-Math.exp(-t/1100.0); int[] s=sky(Math.max(dy,0)*0.3);
    return new int[]{clamp(c[0]*(1-k)+s[0]*k),clamp(c[1]*(1-k)+s[1]*k),clamp(c[2]*(1-k)+s[2]*k)};
  }
  static int clamp(double v){ return (int)Math.max(0,Math.min(255,v)); }
}
