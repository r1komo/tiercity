package com.example.tiercity;
import java.util.*;
public class Walk {
  static long seed=0x1234567890ABCDEFL;  static CityLayout.Params T=Phase1.T;
  static HashMap<Long,CityLayout.Column> cols=new HashMap<>();
  static String blk(int x,int y,int z){ long k=((long)x<<32)^(z&0xffffffffL); CityLayout.Column c=cols.get(k); if(c==null){c=CityLayout.column(T,seed,x,z); cols.put(k,c);} return CityLayout.block(seed,c,x,y,z).toString(); }
  static boolean pass(String b){ return b.equals("AIR")||b.equals("SNOW")||b.equals("WATER"); }
  /** 이웃 칸에 설 수 있는 높이(반 칸 단위), 못 가면 MIN */
  static boolean JUMP=false; static int fromX, fromZ;
  static int land(int x,int z,int h2){
    int up = JUMP ? 2 : 1;
    int yHead=(int)Math.floor(h2/2.0+1.8);
    for (int y=yHead; y>=yHead-26; y--){
      String b=blk(x,y,z);
      if (pass(b)) continue;
      int t2 = b.endsWith("_SLAB") ? 2*y+1 : 2*(y+1);
      if (t2 > h2+up) return Integer.MIN_VALUE;
      int top=(int)Math.floor(t2/2.0+1.8);
      for (int yy=y+1; yy<=top; yy++) if (!pass(blk(x,yy,z))) return Integer.MIN_VALUE;
      if (t2 > h2+1) { // 점프: 지금 자리 머리 위 공간
        for (int yy=yHead; yy<=(int)Math.floor(h2/2.0+1.8+1.25); yy++) if (!pass(blk(fromX,yy,fromZ))) return Integer.MIN_VALUE; }
      return t2;
    }
    return Integer.MIN_VALUE;
  }
  interface Goal { boolean ok(int x,int z,int h2); }
  static int[] bfs(int sx,int sz,int sh2,int x0,int z0,int x1,int z1,Goal g,int maxN){
    ArrayDeque<int[]> q=new ArrayDeque<>(); HashSet<Long> seen=new HashSet<>(); lastSeen=seen;
    q.add(new int[]{sx,sz,sh2}); seen.add(key(sx,sz,sh2)); int n=0; int best=sh2; int bx=sx,bz=sz;
    while(!q.isEmpty() && n<maxN){ int[] s=q.poll(); n++; if(s[2]>best){best=s[2];bx=s[0];bz=s[1];}
      if (g.ok(s[0],s[1],s[2])) return new int[]{1,n,s[0],s[1],s[2]};
      for (int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){ int nx=s[0]+d[0], nz=s[1]+d[1]; if(nx<x0||nx>x1||nz<z0||nz>z1) continue;
        fromX=s[0]; fromZ=s[1]; int h=land(nx,nz,s[2]); if(h==Integer.MIN_VALUE) continue; long k=key(nx,nz,h); if(seen.add(k)) q.add(new int[]{nx,nz,h}); } }
    return new int[]{0,n,best,bx,bz};
  }
  static HashSet<Long> lastSeen;
  static long key(int x,int z,int h){ return (((long)x)<<40)^(((long)z&0xfffffL)<<20)^(h&0xfffff); }
  public static void main(String[] a){
    StartComplex.Hall h=StartComplex.hall(T,seed);
    int[] sp=StartComplex.spawnPos(T,seed);
    System.out.printf("시작 공간: 스폰 %s, 지상 y=%d, 배관 %d토막(타는 배관 %d), 덩어리 %d%n",Arrays.toString(sp),h.ytop,h.segs.length,h.paths.length,h.masses.length);
    System.out.println("스폰 발밑/몸/머리: "+blk(sp[0],sp[1]-1,sp[2])+" "+blk(sp[0],sp[1],sp[2])+" "+blk(sp[0],sp[1]+1,sp[2]));
    JUMP=true;
    int[] r=bfs(sp[0],sp[2],2*sp[1],h.cx-210,h.cz-210,h.cx+210,h.cz+210,(x,z,h2)-> h2>=2*(h.ytop+1) && h2<=2*(h.ytop+2) && Math.max(Math.abs(x-h.shx),Math.abs(z-h.shz))>=8, 3000000);
    System.out.println("스폰 → 지상(점프 포함): "+(r[0]==1?"성공":"실패")+" "+Arrays.toString(r));
    JUMP=false;
    // 2층 주거 건물 계단실: 1층 바닥에서 옥상까지
    int tested=0, ok=0; List<String> fails=new ArrayList<>();
    outer:
    for (int i=-6;i<=6;i++) for (int j=-6;j<=6;j++){
      DistrictLayout.Lot lot=DistrictLayout.lot(T,seed,1,i,j);
      for (DistrictLayout.Building b: lot.buildings){ if(b.stairX==Integer.MIN_VALUE) continue; if(tested>=40) break outer;
        // 1층 바닥 시작: 계단 시작점 바로 바깥(서쪽 c=4)
        int sx=b.stairX-4, sz=b.stairZ; int roof=b.base+b.stairF*b.fh;
        tested++;
        int[] rr=bfs(sx,sz,2*(b.base+1),b.x0-1,b.z0-1,b.x1+1,b.z1+1,(x,z,h2)->h2>=2*(roof+1),400000);
        if(rr[0]==1) ok++; else fails.add(String.format("(%d,%d) base %d 층 %d 최고 %.1f",b.stairX,b.stairZ,b.base,b.stairF,rr[2]/2.0));
      }
    }
    System.out.printf("2층 계단실 옥상까지: %d/%d 성공 %s%n",ok,tested,fails.size()>5?fails.subList(0,5):fails);
  }
}
