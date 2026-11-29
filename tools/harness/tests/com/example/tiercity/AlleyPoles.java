package com.example.tiercity;
/** 골목 전봇대: 개수, 이어진 전선/끊어진 전선, 상대 완목이 실제로 서 있는지(허공이면 원인 출력). */
public class AlleyPoles {
  public static void main(String[] a){
    CityLayout.Params P=Phase1.T; long seed=Phase1.seed;
    int upAir=0; int poles=0, links=0, okArm=0, air=0, other=0; int shown=0, streetToAlley=0, streetToAlleyBad=0;
    for(int x=-700;x<700;x++) for(int z=-700;z<700;z++){
      CityLayout.Column c=CityLayout.column(P,seed,x,z);
      for(int k=0;k<c.decor().length;k++){ DistrictLayout.Decor d=c.decor()[k];
        if(d!=null&&d.pole==1) for(int[] l:DistrictLayout.wireLinks(d,x,z)){ DistrictLayout.Decor td=CityLayout.column(P,seed,l[1],l[3]).decor()[k];
          if(td!=null&&td.st instanceof DistrictLayout.AlleyCol){ streetToAlley++;
            if(!CityLayout.block(seed,CityLayout.column(P,seed,l[1],l[3]),l[1],l[2],l[3]).toString().equals("ANDESITE_WALL")) streetToAlleyBad++; } }
        if(d==null||!(d.st instanceof DistrictLayout.AlleyCol ac)) continue;
        for(DistrictLayout.Fx f:ac.fx){ if(f.type!=5||f.x0!=x||f.z0!=z) continue; poles++;
          if(f.to==null) continue;
          for(int j=0;j<f.to.length;j++){ int[] tt=f.to[j]; if(tt==null) continue; for(int q=0;q+2<tt.length;q+=3){ int[] t={tt[q],tt[q+1],tt[q+2]}; links++;
            CityLayout.Column tc=CityLayout.column(P,seed,t[0],t[2]);
            String b=CityLayout.block(seed,tc,t[0],t[1],t[2]).toString();
            if(b.equals("ANDESITE_WALL")) okArm++; else if(b.equals("AIR")){ air++; if(t[1]>=f.y-2*j-1) upAir++; } else other++;
            if(b.equals("AIR")&&shown<6){ shown++;
              DistrictLayout.Decor td=tc.decor()[k];
              System.out.printf("  air: (%d,%d,%d)->(%d,%d,%d) k%d targetDecor=%s st=%s top=%s%n",x,f.y-2*j,z,t[0],t[1],t[2],k,
                td==null?"null":"ok", td==null?"-":String.valueOf(td.st==null?null:td.st.getClass().getSimpleName()), td==null?"-":String.valueOf(td.top));
            } } } } } }
    System.out.println("air but not drooping (missing target) "+upAir); System.out.printf("alley poles %d, links %d: arm %d, air(broken) %d, other %d; street->alley %d (bad %d)%n",poles,links,okArm,air,other,streetToAlley,streetToAlleyBad);
  }
}
