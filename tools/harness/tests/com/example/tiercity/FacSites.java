package com.example.tiercity;
import java.util.*;
/** 시설층 랜드마크: 기본 설정(4층)에서 종류별 개수, 위층 침범, 단면(냉각탑, 역 가로 단면, 사물함 묘지 위에서 본 모습). */
public class FacSites {
  static long seed=FacCheck.seed; static CityLayout.Params P=CityLayout.Params.DEFAULT; static final int K=2;
  static void section(int xa,int za,int xb,int zb,int y0,int y1,int stepY){
    int n=Math.max(Math.abs(xb-xa),Math.abs(zb-za));
    for(int y=y1;y>=y0;y-=stepY){ StringBuilder sb=new StringBuilder(String.format("%4d ",y));
      for(int i=0;i<=n;i++){ int x=xa+(xb-xa)*i/Math.max(1,n), z=za+(zb-za)*i/Math.max(1,n);
        CityLayout.Column col=CityLayout.column(P,seed,x,z); sb.append(FacSec.c(CityLayout.block(seed,col,x,y,z).toString())); }
      System.out.println(sb); }
  }
  public static void main(String[] a){
    System.out.printf("기본 설정: 층 %d, 3층 반지름 %.0f, 4층 반지름 %.0f%n",P.layers(),P.layerRadius(2),P.layerRadius(3));
    int[] cnt=new int[4]; FacilityLayout.FacSite[] first=new FacilityLayout.FacSite[4]; int ceilBad=0;
    int R=(int)(P.layerRadius(2)/FacilityLayout.CELL)+1;
    for(int i=-R;i<=R;i++) for(int j=-R;j<=R;j++){
      FacilityLayout.FacSite s=FacilityLayout.site(P,seed,K,i,j); if(s==null) continue; cnt[s.type]++;
      if(first[s.type]==null||Math.hypot(s.cx,s.cz)<Math.hypot(first[s.type].cx,first[s.type].cz)) first[s.type]=s;
      if(s.maxY()>=s.ceil+1 && CityLayout.insideRim(P,seed,K+1,s.cx,s.cz)) ceilBad++;
    }
    System.out.printf("발전소 %d, 사물함 묘지 %d, 기차역 %d, 천장 넘침 %d%n",cnt[1],cnt[2],cnt[3],ceilBad);
    // 가까운 발전소 전체 칸 검사: 위층 침범
    FacilityLayout.FacSite pw=first[1];
    if(pw!=null){
      int bad=0, cols=0; int ceilY=CityLayout.layerBottom(K+1);
      for(int x=pw.x0;x<=pw.x1;x+=3) for(int z=pw.z0;z<=pw.z1;z+=3){ CityLayout.Column c=CityLayout.column(P,seed,x,z); DistrictLayout.Decor d=c.decor()[K]; if(d==null) continue; cols++;
        if(CityLayout.insideRim(P,seed,K+1,x,z)) for(int y=ceilY-2;y<=d.maxY;y++){ var b=DistrictLayout.decorBlock(seed,d,x,y,z); if(b!=null&&!b.isAir()){bad++;break;} } }
      System.out.printf("발전소 (%d,%d) 바닥 %d 천장 %d 부품 %d, 검사 %d칸 중 위층 침범 %d%n",pw.cx,pw.cz,pw.base,pw.ceil,pw.parts.length,cols,bad);
      for(Landmarks.Piece pc:pw.parts) if(pc instanceof FacilityLayout.Cooling ct){
        System.out.printf("-- 냉각탑 (%d,%d) rb %.0f 높이 %d (4칸마다 한 줄)%n",ct.cx,ct.cz,ct.rb,ct.h);
        section(ct.cx-(int)ct.rb-3,ct.cz,ct.cx+(int)ct.rb+3,ct.cz,ct.base-1,ct.base+ct.h+1,4); break; }
    }
    FacilityLayout.FacSite st=first[3];
    if(st instanceof FacilityLayout.Station s){
      System.out.printf("-- 기차역 (%d,%d) 축 %d 선 %d 쪽 %d 길이 %d, 가로 단면(시계탑 지나는 줄)%n",s.cx,s.cz,s.axis,s.line,s.side,s.len);
      if(s.axis==1) section(s.x0-2,s.cz,s.x1+2,s.cz,s.base-1,s.base+37,1); else section(s.cx,s.z0-2,s.cx,s.z1+2,s.base-1,s.base+37,1);
      System.out.println("-- 기차역 가로 단면(승강장 등 줄)");
      if(s.axis==1) section(s.x0-2,s.cz+6,s.x1+2,s.cz+6,s.base-1,s.base+14,1); else section(s.cx+6,s.z0-2,s.cx+6,s.z1+2,s.base-1,s.base+14,1);
    }
    FacilityLayout.FacSite lk=first[2];
    if(lk!=null){
      System.out.printf("-- 사물함 묘지 (%d,%d) 바닥 %d, 위에서 본 모습(바닥+1 높이, 가운데 60x30)%n",lk.cx,lk.cz,lk.base);
      for(int z=lk.cz-15;z<lk.cz+15;z++){ StringBuilder sb=new StringBuilder();
        for(int x=lk.cx-30;x<lk.cx+30;x++){ CityLayout.Column c=CityLayout.column(P,seed,x,z); sb.append(FacSec.c(CityLayout.block(seed,c,x,lk.base+1,z).toString())); }
        System.out.println(sb); }
    }
  }
}
