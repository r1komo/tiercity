package com.example.tiercity;
import java.util.*;
import java.io.*;
public class Phase2 {
  static long seed=0x1234567890ABCDEFL;
  static CityLayout.Params T=new CityLayout.Params(6000,300,0,96,2,8,0.03,0.08,0.25,2.0,0.2,10.0,0.06,0.4,5,3,1200,0.75,0,1.0,160);
  static int K=1;
  static boolean solid(String b){ return !b.equals("AIR"); }
  static int topY(CityLayout.Column c,int x,int z,int from){ for(int y=from;y>=0;y--) if(solid(CityLayout.block(seed,c,x,y,z).toString())) return y; return -1; }
  public static void main(String[] a) throws Exception {
    System.out.printf("반지름: 1층 %.0f, 2층 %.0f, 3층 %.0f / 2층 바닥 %d, 3층 아랫면 %d%n",T.layerRadius(0),T.layerRadius(1),T.layerRadius(2),CityLayout.layerBase(1),CityLayout.layerBottom(2));
    List<Landmarks.Site> sites=new ArrayList<>();
    for (int i=-5;i<5;i++) for (int j=-5;j<5;j++){ Landmarks.Site s=Landmarks.site(T,seed,K,i,j); if(s!=null){ sites.add(s);
      System.out.printf("  %s 중심 (%d,%d) 방향 %d 바닥 y=%d 천장 %d%n", s.type==1?"사원":"공군 기지", s.cx,s.cz,s.rot,s.base,s.ceil);} }
    // 안전 검사(2층 전체 표본)
    int cols=0, ceilBad=0, plazaBad=0, siteOverlap=0, apts=0, stat=0, siteCols=0; Set<Integer> aptIds=new HashSet<>(); int aptMaxH=0;
    double R1=T.layerRadius(1);
    for (int x=(int)-R1;x<R1;x+=3) for (int z=(int)-R1;z<R1;z+=3){
      if ((double)x*x+(double)z*z>R1*R1) continue;
      CityLayout.Column c=CityLayout.column(T,seed,x,z); DistrictLayout.Decor d=c.decor()[K]; if(d==null||d.st==null) continue; cols++;
      int lim = CityLayout.insideRim(T,seed,2,x,z) ? CityLayout.layerBottom(2)-1 : 760;
      int ty=topY(c,x,z,Math.min(lim, d.maxY+2));
      if (CityLayout.insideRim(T,seed,2,x,z) && d.maxY>=CityLayout.layerBottom(2)-1){ for(int y=CityLayout.layerBottom(2)-12;y<=d.maxY;y++){ if(d.st.block(seed,x,y,z,d.top)!=null && y>=CityLayout.layerBottom(2)-1){ceilBad++;break;} } }
      if (d.st instanceof Landmarks.Site) { siteCols++; if (DistrictLayout.nearGrid(x,z,CityLayout.PLAZA_R+CityLayout.PLAZA_BLEND)) plazaBad++; }
      else if (DistrictLayout.nearGrid(x,z,CityLayout.PLAZA_R+CityLayout.PLAZA_BLEND)) plazaBad++;
      if (d.st instanceof DistrictLayout.Building){ apts++; DistrictLayout.Building b=(DistrictLayout.Building)d.st; aptIds.add(b.id); aptMaxH=Math.max(aptMaxH,b.floors*b.fh);
        if (Landmarks.siteAt(T,seed,K,x,z)!=null) siteOverlap++; }
      if (d.st instanceof Landmarks.Statue) stat++;
    }
    System.out.printf("2층 구조물 컬럼 %d: 사원/기지 %d, 아파트 %d(동 %d, 최고 %d), 석상 %d | 천장 침범 %d, 광장 침범 %d, 기지와 겹침 %d%n",cols,siteCols,apts,aptIds.size(),aptMaxH,stat,ceilBad,plazaBad,siteOverlap);
    // 사원 계단 걷기: 계단 앞 땅에서 3단 기단 위까지
    for (Landmarks.Site s: sites) if (s.type==1) { walkTemple(s); }
    // 속도
    for (Landmarks.Site s: sites) { speed("site "+(s.type==1?"사원":"기지"), s.cx-48, s.cz-48); }
    speed("일반 2층", 1500, -2100);
    // 지도
    for (String spec : a) { String[] sp=spec.split(","); dump(Integer.parseInt(sp[0]),Integer.parseInt(sp[1]),Integer.parseInt(sp[2])); }
    if (a.length==0) for (Landmarks.Site s: sites) { int n=s.type==1?260:540; dump(s.cx-n/2, s.cz-n/2, n); }
  }
  static void speed(String name,int x0,int z0){
    long t0=System.nanoTime(); int ch=0;
    for (int cx=0;cx<6;cx++) for (int cz=0;cz<6;cz++){ ch++;
      for (int lx=0;lx<16;lx++) for (int lz=0;lz<16;lz++){ int x=x0+cx*16+lx, z=z0+cz*16+lz; CityLayout.Column c=CityLayout.column(T,seed,x,z);
        for (CityLayout.Layer l: c.layers()) if(l!=null) for(int y=l.bottom();y<=l.maxY();y++) CityLayout.deckBlock(seed,l,x,y,z);
        for (DistrictLayout.Decor d: c.decor()) if(d!=null) for(int y=d.top;y<=d.maxY;y++) DistrictLayout.decorBlock(seed,d,x,y,z); } }
    System.out.printf("속도 %s (%d,%d): 청크당 %.2fms%n",name,x0,z0,(System.nanoTime()-t0)/1e6/ch);
  }
  static void walkTemple(Landmarks.Site s){
    // 지역 좌표 v축(정면) 위로 u=0 줄을 따라 걸어 올라가는지: 이웃 칸과 서는 높이 차가 0.5 이하인지
    double prev=Double.NaN; int worst=0; String bad="";
    for (int v=124; v>=55; v--){
      int[] w=toWorld(s,0,v); CityLayout.Column c=CityLayout.column(T,seed,w[0],w[1]);
      double st=standH(c,w[0],w[1],CityLayout.layerBase(1)+80);
      if (!Double.isNaN(prev) && st-prev>0.5+1e-9){ worst++; bad+=String.format(" v=%d(%.1f→%.1f)",v,prev,st); }
      prev=st;
    }
    System.out.printf("사원(%d,%d) 정면 계단 오르기: 0.5칸 넘는 단차 %d곳%s%n",s.cx,s.cz,worst,bad);
  }
  static int[] toWorld(Landmarks.Site s,int u,int v){ switch(s.rot){case 0: return new int[]{s.cx+u,s.cz+v}; case 1: return new int[]{s.cx+v,s.cz-u}; case 2: return new int[]{s.cx-u,s.cz-v}; default: return new int[]{s.cx-v,s.cz+u};} }
  static double standH(CityLayout.Column c,int x,int z,int from){ for(int y=from;y>=0;y--){ String b=CityLayout.block(seed,c,x,y,z).toString(); if(b.equals("AIR")||b.equals("SNOW")) continue; return b.endsWith("_SLAB")? y+0.5 : y+1.0; } return -1; }
  static void dump(int x0,int z0,int N) throws Exception {
    try (PrintWriter pw=new PrintWriter(new FileWriter("l1map_"+x0+"_"+z0+".txt"))) {
      pw.println(N);
      for (int j=0;j<N;j++){ StringBuilder sb=new StringBuilder();
        for (int i=0;i<N;i++){ int x=x0+i, z=z0+j; CityLayout.Column c=CityLayout.column(T,seed,x,z);
          int lim = CityLayout.insideRim(T,seed,2,x,z) ? CityLayout.layerBottom(2)-1 : 760;
          int y=topY(c,x,z,Math.min(lim, c.topSolid()));
          String b = y<0?"AIR":CityLayout.block(seed,c,x,y,z).toString();
          sb.append(b).append(':').append(y).append(i<N-1?" ":""); }
        pw.println(sb); }
    }
  }
}
