package com.example.tiercity;
import java.util.*;
/** 연락탑(v0.72): 0층 광장에서 안쪽 나선 경사로만으로, 바깥 나선 계단만으로 1층 광장까지 걸어갈 수 있는지(BFS). 인자: 탑 수(기본 6). */
public class Tower2 {
  static long seed = 0x1234567890ABCDEFL;
  static CityLayout.Params P = CityLayout.Params.DEFAULT;
  static final int R = CityLayout.TOWER_OUT + 40;
  static int cx, cz, y0, y1, N;
  static byte[] vox; static List<String> pal = new ArrayList<>();
  static int id(String s){ int i=pal.indexOf(s); if(i<0){pal.add(s); i=pal.size()-1;} return i; }
  static String get(int x,int y,int z){ int i=x-cx+R, j=z-cz+R; if(i<0||j<0||i>=N||j>=N||y<y0||y>y1) return "AIR"; String v=pal.get(vox[((y-y0)*N+j)*N+i]); return v.equals("SNOW")?"AIR":v; }
  static boolean solidFull(int x,int y,int z){ String b=get(x,y,z); return !b.equals("AIR") && !b.endsWith("_SLAB") && !b.endsWith("_WALL") && !b.endsWith("FENCE"); }
  static boolean isSlab(int x,int y,int z){ return get(x,y,z).endsWith("_SLAB"); }
  static boolean air(int x,int y,int z){ return get(x,y,z).equals("AIR"); }
  static List<Integer> stands(int x,int z){
    List<Integer> L=new ArrayList<>();
    for (int y=y0+1;y<y1-2;y++){
      if (solidFull(x,y-1,z) && air(x,y,z) && air(x,y+1,z)) L.add(2*y);
      if (isSlab(x,y,z) && air(x,y+1,z) && air(x,y+2,z)) L.add(2*y+1);
    }
    return L;
  }
  static long key(int x,int z,int L){ return (((long)x)<<40)^(((long)z&0xfffff)<<20)^(L&0xfffff); }
  /** mode 0 = 안쪽만(바깥 계단 띠 금지), 1 = 바깥만(벽 안 금지). 1층 광장 높이에 닿으면 true. */
  static boolean walk(int mode){
    int tgt = 2*(CityLayout.layerBase(1)+1);
    int sx=cx+CityLayout.TOWER_OUT+16, sz=cz; int startL=-1;
    for (int L: stands(sx,sz)) if (Math.abs(L-2*(CityLayout.layerBase(0)+1))<=4) startL=L;
    if (startL<0){ System.out.println("  시작점 없음 "+stands(sx,sz)); return false; }
    HashSet<Long> seen=new HashSet<>(); ArrayDeque<int[]> q=new ArrayDeque<>();
    q.add(new int[]{sx,sz,startL}); seen.add(key(sx,sz,startL));
    HashMap<Long,List<Integer>> cache=new HashMap<>();
    int best=startL; int[] bestAt={sx,sz};
    while(!q.isEmpty()){
      int[] c=q.poll();
      double rr=Math.hypot(c[0]-cx,c[1]-cz);
      if (rr>CityLayout.TOWER_OUT+3 && Math.abs(c[2]-tgt)<=1) { System.out.printf("  도달: (%d,%d) 높이 %.1f%n", c[0]-cx, c[1]-cz, c[2]/2.0); return true; }
      if (c[2]>best){ best=c[2]; bestAt=new int[]{c[0],c[1]}; }
      int[][] d={{1,0},{-1,0},{0,1},{0,-1}};
      for (int[] dd:d){ int nx=c[0]+dd[0], nz=c[1]+dd[1];
        if (Math.abs(nx-cx)>R-1||Math.abs(nz-cz)>R-1) continue;
        double nr=Math.hypot(nx-cx,nz-cz);
        if (mode==0 && nr>CityLayout.TOWER_R && nr<=CityLayout.TOWER_OUT && Math.abs(c[2]-2*(CityLayout.layerBase(0)+1))>4 && Math.abs(c[2]-tgt)>4) continue;
        if (mode==1 && nr<=CityLayout.TOWER_RI) continue;
        long ck=((long)nx<<32)^(nz&0xffffffffL);
        List<Integer> ns=cache.computeIfAbsent(ck,kk->stands(nx,nz));
        for (int L: ns){ int dl=L-c[2]; if (dl>1 || dl< -6) continue;
          long kk=key(nx,nz,L); if (!seen.add(kk)) continue; q.add(new int[]{nx,nz,L}); } }
    }
    System.out.printf("  못 감: 가장 높이 %.1f (목표 %.1f) 위치 (%d,%d) r %.1f 각 %.1f도%n", best/2.0, tgt/2.0, bestAt[0]-cx, bestAt[1]-cz, Math.hypot(bestAt[0]-cx,bestAt[1]-cz), Math.toDegrees(Math.atan2(bestAt[1]-cz,bestAt[0]-cx)));
    int by=best/2;
    for (int y=by+4;y>=by-3;y--){ StringBuilder sb=new StringBuilder(String.format("   %d:", y)); for (int t=-3;t<=3;t++){ double ang=Math.atan2(bestAt[1]-cz,bestAt[0]-cx)+t*1.0/CityLayout.TOWER_R; for (int rr=CityLayout.TOWER_R-1; rr<=CityLayout.TOWER_OUT+1; rr++){ int x=cx+(int)Math.round(rr*Math.cos(ang)), z=cz+(int)Math.round(rr*Math.sin(ang)); String b=get(x,y,z); sb.append(b.equals("AIR")?'.':b.endsWith("_SLAB")?'s':b.endsWith("_WALL")?'i':b.charAt(0)); } sb.append(' ');} System.out.println(sb); }
    double a0=Math.atan2(bestAt[1]-cz,bestAt[0]-cx);
    for (int rr2 : new int[]{111,112,113}) { System.out.println("   r="+rr2+" 호를 따라(-6..+24):");
    for (int y=by+5;y>=by-4;y--){ StringBuilder sb=new StringBuilder(String.format("   %d:", y)); for (int t=-6;t<=24;t++){ double ang=a0+t*1.0/rr2; int x=cx+(int)Math.round(rr2*Math.cos(ang)), z=cz+(int)Math.round(rr2*Math.sin(ang)); String b=get(x,y,z); sb.append(b.equals("AIR")?'.':b.endsWith("_SLAB")?'s':b.endsWith("_WALL")?'i':b.charAt(0)); } System.out.println(sb); } }
    return false;
  }
  public static void main(String[] a){
    int want = a.length>0 ? Integer.parseInt(a[0]) : 6;
    N=2*R+1; int found=0, okIn=0, okOut=0;
    for (int ring=0; ring<6 && found<want; ring++) for (int i=-ring;i<=ring && found<want;i++) for (int j=-ring;j<=ring && found<want;j++){
      if (Math.max(Math.abs(i),Math.abs(j))!=ring) continue;
      cx=i*CityLayout.PILLAR_SPACING; cz=j*CityLayout.PILLAR_SPACING;
      int tl=CityLayout.towerTopLayer(P,cx,cz); if (tl<1) continue;
      found++;
      y0=CityLayout.layerBase(0)-12; y1=CityLayout.layerBase(1)+12;
      vox=new byte[(y1-y0+1)*N*N];
      long t0=System.nanoTime();
      for (int ii=0;ii<N;ii++) for (int jj=0;jj<N;jj++){ int x=cx-R+ii, z=cz-R+jj; CityLayout.Column c=CityLayout.column(P,seed,x,z);
        for (int y=y0;y<=y1;y++) vox[((y-y0)*N+jj)*N+ii]=(byte)id(CityLayout.block(seed,c,x,y,z).toString()); }
      CityLayout.Column cc=CityLayout.column(P,seed,cx+CityLayout.TOWER_R-2,cz);
      System.out.printf("탑 (%d,%d) 최상층 %d, 부서짐 %s, 경사로 끊김 %s (복셀 %.1f초)%n", cx, cz, tl, cc.tower().broken, cc.tower().rampGap, (System.nanoTime()-t0)/1e9);
      System.out.println(" 안쪽 경사로:"); if (walk(0)) okIn++;
      System.out.println(" 바깥 계단:"); if (walk(1)) okOut++;
    }
    System.out.printf("탑 %d개: 안쪽 경사로로 도달 %d, 바깥 계단으로 도달 %d%n", found, okIn, okOut);
  }
}
