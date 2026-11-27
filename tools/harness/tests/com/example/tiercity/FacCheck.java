package com.example.tiercity;
import java.util.*;
/** 3층 시설층 검사: 시설 종류별 수, 위층 침범, 광장 침범, 철로/열차, 속도, 위에서 본 글자 지도. */
public class FacCheck {
  static long seed=0x1234567890ABCDEFL;
  static CityLayout.Params T=new CityLayout.Params(6000,300,0,96,2,8,0.03,0.08,0.25,2.0,0.2,10.0,0.06,0.4,5,4,1200,0.75,0,1.0,160);
  static final int K=2;
  static int topBlock(DistrictLayout.Decor d,int x,int z){ for(int y=d.maxY;y>=d.top;y--){ var b=DistrictLayout.decorBlock(seed,d,x,y,z); if(b!=null&&!b.isAir()) return y;} return -1; }
  static char ch(DistrictLayout.Decor d){
    if(d==null) return ' ';
    Object st=d.st;
    if(st instanceof FacilityLayout.RailCol rc) return rc.lat==-2||rc.lat==2?'=':':';
    if(st instanceof FacilityLayout.Span) return 'P';
    if(st instanceof FacilityLayout.Rack) return 'R';
    if(st instanceof FacilityLayout.Hall) return 'H';
    if(st instanceof FacilityLayout.Tank) return 'O';
    if(st instanceof FacilityLayout.Stack) return 'S';
    if(st instanceof FacilityLayout.Yard) return 'Y';
    if(st instanceof FacilityLayout.Boxes) return 'B';
    if(st instanceof FacilityLayout.PipeRun) return '-';
    if(d.surface==DistrictLayout.S_ROAD||d.surface==DistrictLayout.S_PAINT) return '.';
    if(d.surface==DistrictLayout.S_CURB) return d.light!=0?'*':',';
    return ' ';
  }
  public static void main(String[] a){
    System.out.printf("층 반지름: 3층 %.0f, 4층 %.0f, 시설층? %b%n",T.layerRadius(2),T.layerRadius(3),FacilityLayout.facilityLayer(T,2));
    Map<String,Integer> cols=new TreeMap<>(); Map<String,Set<Object>> uniq=new TreeMap<>();
    int ceilBad=0, plazaBad=0, railCols=0, carCols=0, lamps=0, lampsOn=0, snow=0, tot=0;
    int ceilY=CityLayout.layerBottom(K+1);
    for(int x=-2100;x<2100;x+=3) for(int z=-2100;z<2100;z+=3){
      CityLayout.Column c=CityLayout.column(T,seed,x,z); DistrictLayout.Decor d=c.decor()[K]; if(c.layers()[K]==null) continue; tot++;
      if(d==null) continue;
      if(d.light!=0){lamps++; if(d.light==3) lampsOn++;}
      if(d.snowY>=0) snow++;
      if(d.st==null) continue;
      String n=d.st.getClass().getSimpleName(); cols.merge(n,1,Integer::sum); uniq.computeIfAbsent(n,q->Collections.newSetFromMap(new IdentityHashMap<>())).add(d.st);
      int ty=topBlock(d,x,z);
      boolean core=d.st instanceof FacilityLayout.FacSite fs && fs.type==FacilityLayout.CORE;   // 코어 탑은 일부러 위층 바로 아래까지 닿음
      if(CityLayout.insideRim(T,seed,K+1,x,z) && ty>=(core?ceilY:ceilY-2)) ceilBad++;
      if(!(d.st instanceof FacilityLayout.RailCol) && DistrictLayout.nearGrid(x,z,CityLayout.PLAZA_R+CityLayout.PLAZA_BLEND)) plazaBad++;
      if(d.st instanceof FacilityLayout.RailCol rc){ railCols++; for(int y=d.top+2;y<=d.top+7;y++){ var b=d.st.block(seed,x,y,z,d.top); if(b!=null){carCols++;break;} } }
    }
    System.out.printf("3층 표본 %d칸, 위층 침범 %d, 광장 침범 %d, 철로 칸 %d (열차 %d), 가로등 %d(켜짐 %d), 눈 %d%n",tot,ceilBad,plazaBad,railCols,carCols,lamps,lampsOn,snow);
    for(String n:cols.keySet()) System.out.printf("  %-8s 칸 %7d, 개수 %d%n",n,cols.get(n),uniq.get(n).size());
    // 속도
    for(int[] rg:new int[][]{{200,200},{-900,600},{1300,-400}}){
      long t0=System.nanoTime(); int chunks=0; long blocks=0;
      for(int cx=0;cx<6;cx++) for(int cz=0;cz<6;cz++){ chunks++;
        for(int lx=0;lx<16;lx++) for(int lz=0;lz<16;lz++){ int x=rg[0]+cx*16+lx, z=rg[1]+cz*16+lz;
          CityLayout.Column c=CityLayout.column(T,seed,x,z);
          for(CityLayout.Layer l:c.layers()) if(l!=null) for(int y=l.bottom();y<=l.maxY();y++){CityLayout.deckBlock(seed,l,x,y,z);blocks++;}
          for(DistrictLayout.Decor d:c.decor()) if(d!=null) for(int y=d.top;y<=d.maxY;y++){DistrictLayout.decorBlock(seed,d,x,y,z);blocks++;}
        } }
      System.out.printf("구역(%d,%d): 청크당 %.2fms, 블록 %d/청크%n",rg[0],rg[1],(System.nanoTime()-t0)/1e6/chunks,blocks/chunks);
    }
    // 글자 지도
    int x0=a.length>0?Integer.parseInt(a[0]):-300, z0=a.length>1?Integer.parseInt(a[1]):-300, N=a.length>2?Integer.parseInt(a[2]):300;
    if(a.length>0){
      for(int j=0;j<N;j+=3){ StringBuilder sb=new StringBuilder();
        for(int i=0;i<N;i+=2){ CityLayout.Column c=CityLayout.column(T,seed,x0+i,z0+j); sb.append(c.layers()[K]==null?'#':ch(c.decor()[K])); }
        System.out.println(sb); }
    }
  }
}
