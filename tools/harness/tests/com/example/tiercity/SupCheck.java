package com.example.tiercity;
/** 판 받침 원기둥(v0.72): 층마다 가장자리 띠 한 구간의 개수, 서 있음/매달림/그루터기, 건물·시설과 겹침. */
public class SupCheck {
  public static void main(String[] a){
    long seed = 0x1234567890ABCDEFL; CityLayout.Params P = CityLayout.Params.DEFAULT;
    for (int k=1;k<P.layers();k++){
      double rk=P.layerRadius(k);
      int n=0, stand=0, hang=0, stump=0, held=0, overlap=0, alley=0;
      for (int i=(int)((rk-CityLayout.SUP_BAND-40)/CityLayout.SUP_SPACING); i<=(int)(rk/CityLayout.SUP_SPACING)+1; i++)
        for (int j=-15;j<=15;j++){
          CityLayout.Support s=CityLayout.supportAt(P,seed,k,i,j); if (s==null) continue; n++;
          CityLayout.Column c=CityLayout.column(P,seed,s.cx,s.cz);
          if (c.sup()==null) continue; CityLayout.SupHit hh=null; for (CityLayout.SupHit q : c.sup()) if (q.s.cx==s.cx && q.s.cz==s.cz) hh=q; if (hh==null) continue;
          if (hh.stands) stand++; else hang++;
          if (hh.held) held++; else stump++;
          boolean ov=false; String what="";
          for (int dx=-s.r-3; dx<=s.r+3 && !ov; dx+=2) for (int dz=-s.r-3; dz<=s.r+3 && !ov; dz+=2){
            if (dx*dx+dz*dz>(s.r+3)*(s.r+3)) continue;
            int x=s.cx+dx, z=s.cz+dz;
            if (DistrictLayout.buildingAt(P,seed,k-1,x,z)!=null) { ov=true; what="건물"; }
            CityLayout.Column cc=CityLayout.column(P,seed,x,z);
            DistrictLayout.Decor d=cc.decor()[k-1];
            if (d!=null && d.st!=null) { ov=true; what=d.st.getClass().getSimpleName(); }
          }
          if (ov && what.equals("AlleyCol")) alley++; else if (ov) { overlap++; if (overlap<=3) System.out.printf("  겹침: (%d,%d) r %d %s%n", s.cx, s.cz, s.r, what); }
        }
      System.out.printf("%d층 판(반지름 %.0f) 가장자리 띠 z -1680..1680: 원기둥 %d (아래 판에 섬 %d, 매달림 %d / 위를 받침 %d, 그루터기 %d), 건물·구조물과 겹침 %d (골목 설치물과 닿음 %d)%n",
          k, rk, n, stand, hang, held, stump, overlap, alley);
    }
  }
}
