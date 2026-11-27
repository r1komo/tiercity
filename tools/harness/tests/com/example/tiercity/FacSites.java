package com.example.tiercity;
import java.util.*;
/** 시설층 랜드마크: 기본 설정(4층)에서 종류별 개수, 위층 침범, 단면. 인자로 종류 번호를 주면 그 종류만 단면을 찍는다. */
public class FacSites {
  static long seed=FacCheck.seed; static CityLayout.Params P=CityLayout.Params.DEFAULT; static final int K=2;
  static final String[] NAMES={"","발전소","사물함 묘지","기차역","박물관","수조 시설","잠수함 독","코어 탑"};
  static void section(int xa,int za,int xb,int zb,int y0,int y1,int stepY){
    int n=Math.max(Math.abs(xb-xa),Math.abs(zb-za));
    for(int y=y1;y>=y0;y-=stepY){ StringBuilder sb=new StringBuilder(String.format("%4d ",y));
      for(int i=0;i<=n;i++){ int x=xa+(xb-xa)*i/Math.max(1,n), z=za+(zb-za)*i/Math.max(1,n);
        CityLayout.Column col=CityLayout.column(P,seed,x,z); sb.append(FacSec.c(CityLayout.block(seed,col,x,y,z).toString())); }
      System.out.println(sb); }
  }
  /** 지역 u축을 따라(v 고정) 단면. */
  static void uSection(FacilityLayout.FacSite s,int v,int uLo,int uHi,int y0,int y1,int step){
    if(s.ux) section(s.cx+uLo,s.cz+v,s.cx+uHi,s.cz+v,y0,y1,step); else section(s.cx+v,s.cz+uLo,s.cx+v,s.cz+uHi,y0,y1,step);
  }
  static void vSection(FacilityLayout.FacSite s,int u,int vLo,int vHi,int y0,int y1,int step){
    if(s.ux) section(s.cx+u,s.cz+vLo,s.cx+u,s.cz+vHi,y0,y1,step); else section(s.cx+vLo,s.cz+u,s.cx+vHi,s.cz+u,y0,y1,step);
  }
  public static void main(String[] a){
    Set<Integer> only=new HashSet<>(); for(String s:a) only.add(Integer.parseInt(s));
    System.out.printf("기본 설정: 층 %d, 3층 반지름 %.0f, 4층 반지름 %.0f%n",P.layers(),P.layerRadius(2),P.layerRadius(3));
    int[] cnt=new int[8]; FacilityLayout.FacSite[] first=new FacilityLayout.FacSite[8];
    int R=(int)(P.layerRadius(2)/FacilityLayout.CELL)+1;
    for(int i=-R;i<=R;i++) for(int j=-R;j<=R;j++){
      FacilityLayout.FacSite s=FacilityLayout.site(P,seed,K,i,j); if(s==null) continue; cnt[s.type]++;
      if(first[s.type]==null||Math.hypot(s.cx,s.cz)<Math.hypot(first[s.type].cx,first[s.type].cz)) first[s.type]=s;
    }
    StringBuilder sb=new StringBuilder(); for(int t=1;t<8;t++) sb.append(NAMES[t]).append(' ').append(cnt[t]).append(", "); System.out.println(sb);
    // 가까운 것마다 위층 침범 검사(코어 탑은 일부러 위층 바로 아래까지 닿으므로 아랫면 자체만 검사)
    int ceilY=CityLayout.layerBottom(K+1);
    for(int t=1;t<8;t++){ FacilityLayout.FacSite s=first[t]; if(s==null) continue;
      int bad=0, cols=0, lim=t==FacilityLayout.CORE?ceilY:ceilY-2;
      for(int x=s.x0;x<=s.x1;x+=3) for(int z=s.z0;z<=s.z1;z+=3){ CityLayout.Column c=CityLayout.column(P,seed,x,z); DistrictLayout.Decor d=c.decor()[K]; if(d==null) continue; cols++;
        if(CityLayout.insideRim(P,seed,K+1,x,z)) for(int y=lim;y<=d.maxY;y++){ var b=DistrictLayout.decorBlock(seed,d,x,y,z); if(b!=null&&!b.isAir()){bad++;break;} } }
      System.out.printf("%s (%d,%d) 바닥 %d 천장 %d, 검사 %d칸 중 위층 침범 %d%n",NAMES[t],s.cx,s.cz,s.base,s.ceil,cols,bad);
    }
    for(int t=1;t<8;t++){ FacilityLayout.FacSite s=first[t]; if(s==null||(!only.isEmpty()&&!only.contains(t))||only.isEmpty()) continue;
      System.out.println("== "+NAMES[t]);
      switch(t){
        case FacilityLayout.MUSEUM: uSection(s,0,-58,58,s.base-1,s.base+27,1); System.out.println("-- 정면 방향"); vSection(s,0,-38,52,s.base-1,s.base+27,1); break;
        case FacilityLayout.AQUARIUM: vSection(s,-36,-42,42,s.base-1,s.base+21,1); break;
        case FacilityLayout.DOCK: vSection(s,12,-32,32,s.base-1,s.base+28,1); System.out.println("-- 긴 쪽(v=0)"); uSection(s,0,-60,60,s.base-1,s.base+18,1); break;
        case FacilityLayout.CORE: uSection(s,0,-46,46,s.base-1,s.base+s.coreH+1,6); break;
        case FacilityLayout.POWER: for(Landmarks.Piece pc:s.parts) if(pc instanceof FacilityLayout.Cooling ct){ section(ct.cx-(int)ct.rb-3,ct.cz,ct.cx+(int)ct.rb+3,ct.cz,ct.base-1,ct.base+ct.h+1,4); break; } break;
        case FacilityLayout.STATION: { FacilityLayout.Station st=(FacilityLayout.Station)s;
          if(st.axis==1) section(st.x0-2,st.cz,st.x1+2,st.cz,st.base-6,st.base+37,1); else section(st.cx,st.z0-2,st.cx,st.z1+2,st.base-6,st.base+37,1); break; }
        default: for(int z=s.cz-15;z<s.cz+15;z++){ StringBuilder r=new StringBuilder();
          for(int x=s.cx-30;x<s.cx+30;x++){ CityLayout.Column c=CityLayout.column(P,seed,x,z); r.append(FacSec.c(CityLayout.block(seed,c,x,s.base+1,z).toString())); }
          System.out.println(r); }
      }
    }
  }
}
