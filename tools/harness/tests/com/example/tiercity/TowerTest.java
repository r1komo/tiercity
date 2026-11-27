package com.example.tiercity;
import java.util.*;
public class TowerTest {
  static long seed = 0x1234567890ABCDEFL;
  static CityLayout.Params P = new CityLayout.Params(3000,300,0,96,2,8,0.03,0.08,0.25,2.0,0.2,10.0,0.06,0.4,5,3,600,0.75,0,1.0,160);
  static final int R = 120;
  static int cx, cz, y0, y1;
  static String[][][] vox;   // [x][z][y-y0]
  static boolean solidFull(int x,int y,int z){ String b=get(x,y,z); return !b.equals("AIR") && !b.endsWith("_SLAB"); }
  static boolean isSlab(int x,int y,int z){ return get(x,y,z).endsWith("_SLAB"); }
  static boolean air(int x,int y,int z){ return get(x,y,z).equals("AIR"); }
  static String get(int x,int y,int z){ int i=x-cx+R, j=z-cz+R; if(i<0||j<0||i>2*R||j>2*R||y<y0||y>y1) return "AIR"; String v=vox[i][j][y-y0]; return v.equals("SNOW")?"AIR":v; }
  // 서 있을 수 있는 높이(절반 단위 *2) 목록
  static List<Integer> stands(int x,int z){
    List<Integer> L=new ArrayList<>();
    for (int y=y0+1;y<y1-2;y++){
      if (solidFull(x,y-1,z) && air(x,y,z) && air(x,y+1,z)) L.add(2*y);
      if (isSlab(x,y,z) && air(x,y+1,z) && air(x,y+2,z)) L.add(2*y+1);
    }
    return L;
  }
  public static void main(String[] a){
    List<int[]> list=new ArrayList<>();
    if (a.length>0 && a[0].equals("default")) { P=CityLayout.Params.DEFAULT; list.add(new int[]{0,0}); }
    // 경사로가 끊긴 탑 찾기
    if (list.isEmpty()) for (int i=-3;i<=3;i++) for (int j=-3;j<=3;j++){ int x=i*768,z=j*768; if(CityLayout.towerTopLayer(P,x,z)>=1) list.add(new int[]{x,z}); }
    int[][] towers=list.toArray(new int[0][]);
    for (int[] t : towers){
      cx=t[0]; cz=t[1];
      int tl=CityLayout.towerTopLayer(P,cx,cz);
      if (tl<1){ System.out.printf("(%d,%d): 탑 아님(최상층 %d)%n",cx,cz,tl); continue; }
      CityLayout.Column cc=CityLayout.column(P,seed,cx+36,cz);
      CityLayout.Tower tw=cc.tower();
      y0=CityLayout.layerBase(0)-30; y1=CityLayout.layerBase(tl)+20;
      vox=new String[2*R+1][2*R+1][y1-y0+1];
      for (int i=0;i<=2*R;i++) for (int j=0;j<=2*R;j++){ CityLayout.Column c=CityLayout.column(P,seed,cx-R+i,cz-R+j);
        for (int y=y0;y<=y1;y++) vox[i][j][y-y0]=CityLayout.block(seed,c,cx-R+i,y,cz-R+j).toString(); }
      // BFS
      Map<Long,Boolean> seen=new HashMap<>(); ArrayDeque<int[]> q=new ArrayDeque<>();
      // 시작: 최하층 광장, 탑 중심에서 x+70 지점
      int sx=cx+70, sz=cz; List<Integer> st=stands(sx,sz); int startL=-1;
      for (int L: st) if (Math.abs(L-2*(CityLayout.layerBase(0)+1))<=4) startL=L;
      if (startL<0){ System.out.printf("(%d,%d): 시작점 없음 %s%n",cx,cz,st); continue; }
      q.add(new int[]{sx,sz,startL}); seen.put(key(sx,sz,startL),true);
      Map<Long,List<Integer>> standCache=new HashMap<>();
      int maxL=startL; boolean[] reachedLayer=new boolean[tl+1]; boolean insideVisited=false;
      while(!q.isEmpty()){
        int[] c=q.poll();
        double rr=Math.hypot(c[0]-cx,c[1]-cz);
        if (rr<=CityLayout.TOWER_RI) insideVisited=true;
        for (int k=0;k<=tl;k++) if (rr>60 && rr<84 && Math.abs(c[2]-2*(CityLayout.layerBase(k)+1))<=1) reachedLayer[k]=true;
        maxL=Math.max(maxL,c[2]);
        int[][] d={{1,0},{-1,0},{0,1},{0,-1}};
        for (int[] dd:d){ int nx=c[0]+dd[0], nz=c[1]+dd[1];
          if (Math.abs(nx-cx)>R-1||Math.abs(nz-cz)>R-1) continue;
          long ck=((long)nx<<32)^(nz&0xffffffffL);
          List<Integer> ns=standCache.computeIfAbsent(ck,kk->stands(nx,nz));
          for (int L: ns){ int dl=L-c[2]; if (dl>1 || dl< -6) continue;   // 위로 0.5칸까지(걷기), 아래로 3칸까지
            // 위로 갈 때 머리 공간: 현재 위치 위로 공간 필요(간단히 생략)
            long kk=key(nx,nz,L); if (seen.containsKey(kk)) continue; seen.put(kk,true); q.add(new int[]{nx,nz,L}); } }
      }
      System.out.printf("(%d,%d) 최상층 %d, 부서진 탑 %s, 경사로 끊김 %s: 내부 진입 %s, 도달 층 %s, 최고 높이 %.1f (목표 %d)%n",
        cx,cz,tl,tw.broken,tw.rampGap,insideVisited,Arrays.toString(reachedLayer),maxL/2.0,CityLayout.layerBase(tl)+1);
    }
  }
  static long key(int x,int z,int L){ return (((long)(x+100000))<<36) ^ (((long)(z+100000))<<12) ^ L; }
}
