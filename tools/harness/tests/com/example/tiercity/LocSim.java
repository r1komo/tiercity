package com.example.tiercity;
/** /tiercity locate 를 그대로 흉내 내 여러 시드·위치에서 시설층 랜드마크 7종이 찾아지는지, 가장 가까운 거리. */
public class LocSim {
  static final String[] NAMES={"","power","lockers","station","museum","aquarium","dock","core"};
  public static void main(String[] a){
    CityLayout.Params P=CityLayout.Params.DEFAULT; int C=Landmarks.CELL;
    long[] seeds={FacCheck.seed, 1L, 12345L, -987654321L, 42L, 7777777L};
    int[][] pos={{300,0},{3000,-2000},{-8000,5000}};
    for(long seed:seeds){ for(int[] ps:pos){ StringBuilder sb=new StringBuilder(String.format("seed %d (%d,%d): ",seed,ps[0],ps[1]));
      for(int type=1;type<=7;type++){
        int ci=Math.floorDiv(ps[0],C), cj=Math.floorDiv(ps[1],C); double best=Double.MAX_VALUE;
        for(int r=0;r<=24;r++){
          for(int i=ci-r;i<=ci+r;i++) for(int j=cj-r;j<=cj+r;j++){
            if(Math.max(Math.abs(i-ci),Math.abs(j-cj))!=r) continue;
            FacilityLayout.FacSite s=FacilityLayout.site(P,seed,2,i,j); if(s==null||s.type!=type) continue;
            best=Math.min(best,Math.hypot(s.cx-ps[0],s.cz-ps[1]));
          }
          if(best<Double.MAX_VALUE&&r*C>best+C) break;
        }
        sb.append(NAMES[type]).append('=').append(best==Double.MAX_VALUE?"X":String.valueOf((int)best)).append(' ');
      }
      System.out.println(sb); } }
  }
}
