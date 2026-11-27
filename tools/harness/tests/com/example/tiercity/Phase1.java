package com.example.tiercity;
import java.util.*;
import java.io.*;
public class Phase1 {
  static long seed=0x1234567890ABCDEFL;
  static CityLayout.Params T=new CityLayout.Params(6000,300,0,96,2,8,0.03,0.08,0.25,2.0,0.2,10.0,0.06,0.4,5,3,1200,0.75,0,1.0,160);
  static boolean solid(String b){ return !b.equals("AIR"); }
  static int topY(CityLayout.Column c,int x,int z,int from){ for(int y=from;y>=0;y--) if(solid(CityLayout.block(seed,c,x,y,z).toString())) return y; return -1; }
  public static void main(String[] a) throws Exception {
    // 1) 건물이 위층 아랫면을 침범하지 않는지, 광장 안에 건물 없는지, 건물 안 빈틈(판도 기초도 없는 칸)
    int bcols=0, ceilBad=0, plazaBad=0, gaps=0; Set<Integer> ids=new HashSet<>(); int maxH=0; long hsum=0;
    for (int x=-1400;x<1400;x+=2) for (int z=-1400;z<1400;z+=2){
      CityLayout.Column c=CityLayout.column(T,seed,x,z); DistrictLayout.Decor d=c.decor()[0];
      DistrictLayout.Building bAt=DistrictLayout.buildingAt(T,seed,0,x,z);
      if (bAt!=null && (d==null || d.st==null) && !c.hasTower() && !c.hasPillar()) gaps++;
      if (d==null||!(d.st instanceof DistrictLayout.Building)) continue; bcols++; ids.add(((DistrictLayout.Building)d.st).id);
      int ty=topY(c,x,z,CityLayout.layerBottom(1)-1);
      int h=ty-((DistrictLayout.Building)d.st).base; maxH=Math.max(maxH,h); hsum+=h;
      if (CityLayout.insideRim(T,seed,1,x,z) && ty>=CityLayout.layerBottom(1)-2) ceilBad++;
      if (DistrictLayout.nearGrid(x,z,CityLayout.PLAZA_R+CityLayout.PLAZA_BLEND)) plazaBad++;
    }
    System.out.printf("건물 컬럼 %d (건물 %d채), 높이 평균 %.0f 최대 %d, 위층 침범 %d, 광장 침범 %d, 건물 속 빈틈 %d%n",bcols,ids.size(),(double)hsum/Math.max(1,bcols),maxH,ceilBad,plazaBad,gaps);
    // 2) 구역별 통계(1층)
    int[] dist=new int[3]; int tot=0, road=0, lights=0, on=0, stub=0, crater=0, pile=0, snow=0, sky=0;
    for (int x=-2900;x<2900;x+=4) for (int z=-2900;z<2900;z+=4){
      if ((double)x*x+(double)z*z>2900.0*2900) continue;
      CityLayout.Column c=CityLayout.column(T,seed,x,z); if(c.layers()[0]==null) continue; tot++;
      dist[DistrictLayout.district(T,seed,0,x,z)]++;
      DistrictLayout.Decor d=c.decor()[0]; boolean os=DistrictLayout.openSky(T,seed,0,x,z); if(os) sky++;
      if(d==null) continue;
      if(d.surface==DistrictLayout.S_ROAD||d.surface==DistrictLayout.S_PAINT||d.surface==DistrictLayout.S_CURB) road++;
      if(d.light!=0){lights++; if(d.light==1) stub++;}
      if(d.surface==DistrictLayout.S_CRATER) crater++; if(d.pile>0) pile++; if(d.snowY>=0) snow++;
    }
    System.out.printf("1층 표본 %d: 빽빽 %.0f%% 듬성 %.0f%% 빈터 %.0f%%, 하늘로 열림 %.0f%% 중 눈 %.0f%%, 도로 %.1f%%, 파인 자국 %.2f%%, 돌무더기 %.1f%%%n",
      tot,100.0*dist[0]/tot,100.0*dist[1]/tot,100.0*dist[2]/tot,100.0*sky/tot,100.0*snow/Math.max(1,sky),100.0*road/tot,100.0*crater/tot,100.0*pile/tot);
    // 가로등: 전수(좁은 범위)
    int l0=0,l0s=0,l1=0,l1on=0;
    for (int x=-600;x<600;x++) for (int z=-600;z<600;z++){
      CityLayout.Column c=CityLayout.column(T,seed,x,z);
      DistrictLayout.Decor d0=c.decor()[0]; if(d0!=null&&d0.light!=0){l0++; if(d0.light==1)l0s++;}
      DistrictLayout.Decor d1=c.decor()[1]; if(d1!=null&&d1.light!=0){l1++; if(d1.light==3)l1on++;}
    }
    System.out.printf("1200x1200 안 가로등: 1층 %d개(부러짐 %d), 2층 %d개(켜짐 %d)%n",l0,l0s,l1,l1on);
    // 3) 스폰/사망 위치가 설 수 있는 곳인지
    for (int[] q : new int[][]{{300,0,0},{3300,0,-1},{700,700,0},{1800,200,0}}){
      int[] r=CityLayout.nearestDeck(T,seed,q[0],q[1],4096,q[2]);
      CityLayout.Column c=CityLayout.column(T,seed,r[0],r[1]);
      String below=CityLayout.block(seed,c,r[0],r[2]-1,r[1]).toString(), at=CityLayout.block(seed,c,r[0],r[2],r[1]).toString(), up=CityLayout.block(seed,c,r[0],r[2]+1,r[1]).toString();
      System.out.printf("(%d,%d) -> %s : 발밑 %s, 몸 %s, 머리 %s%n",q[0],q[1],Arrays.toString(r),below,at,up);
    }
    // 4) 속도: 생성기와 같은 방식으로 청크 채우기
    for (int[] rg : new int[][]{{200,200},{1900,300},{-1100,-900}}){
      long t0=System.nanoTime(); int chunks=0; long blocks=0;
      for (int cx=0;cx<6;cx++) for (int cz=0;cz<6;cz++){ chunks++;
        for (int lx=0;lx<16;lx++) for (int lz=0;lz<16;lz++){ int x=rg[0]+cx*16+lx, z=rg[1]+cz*16+lz;
          CityLayout.Column c=CityLayout.column(T,seed,x,z);
          for (CityLayout.Layer l: c.layers()) if(l!=null) for(int y=l.bottom();y<=l.maxY();y++){ CityLayout.deckBlock(seed,l,x,y,z); blocks++; }
          for (DistrictLayout.Decor d: c.decor()) if(d!=null) for(int y=d.top;y<=d.maxY;y++){ DistrictLayout.decorBlock(seed,d,x,y,z); blocks++; }
        } }
      System.out.printf("구역(%d,%d): 청크당 %.2fms, 블록 %d/청크%n",rg[0],rg[1],(System.nanoTime()-t0)/1e6/chunks,blocks/chunks);
    }
    // 5) 미리보기용 위에서 본 지도(1층, 맨 위 블록과 높이)
    if (a.length>0) for (String spec : a) {
      String[] sp=spec.split(","); int x0=Integer.parseInt(sp[0]), z0=Integer.parseInt(sp[1]), N=Integer.parseInt(sp[2]);
      try (PrintWriter pw=new PrintWriter(new FileWriter("map_"+x0+"_"+z0+".txt"))) {
        pw.println(N);
        for (int j=0;j<N;j++){ StringBuilder sb=new StringBuilder();
          for (int i=0;i<N;i++){ int x=x0+i, z=z0+j; CityLayout.Column c=CityLayout.column(T,seed,x,z);
            int lim = CityLayout.insideRim(T,seed,1,x,z) ? CityLayout.layerBottom(1)-1 : 760;
            int y=topY(c,x,z,Math.min(lim, c.topSolid()));
            String b = y<0?"AIR":CityLayout.block(seed,c,x,y,z).toString();
            sb.append(b).append(':').append(y).append(i<N-1?" ":""); }
          pw.println(sb); }
      }
    }
  }
}
