package com.example.tiercity;
/** /tiercity locate 를 그대로 흉내 내 여러 시드·위치에서 시설층 랜드마크 7종이 찾아지는지, 가장 가까운 거리. */
public class LocSim {
  static final String[] NAMES={"","power","lockers","station","museum","aquarium","dock","core"};
  public static void main(String[] a){
    CityLayout.Params P=CityLayout.Params.DEFAULT; int C=Landmarks.CELL;
    long[] seeds={-4794253430141754253L, FacCheck.seed, 1L, 12345L};
    for(int rad:new int[]{2000,3000,5000,8000,15000}) for(long sd:new long[]{seeds[0],1L,42L}){
      CityLayout.Params D=CityLayout.Params.DEFAULT;
      CityLayout.Params Q=new CityLayout.Params(rad,D.spawnX(),D.spawnZ(),D.fragmentSize(),D.heightRange(),D.bigStep(),D.bigProb(),D.removalBase(),D.removalRim(),
        D.crackHalfMax(),D.crackChance(),D.terrainAmp(),D.tiltMax(),D.talusChance(),D.talusMaxHeight(),D.layers(),D.topRadius(),D.debrisChance(),D.holeMax(),D.buildingDensity(),D.buildingMaxHeight());
      int[] bt=new int[8]; int n=0;
      for(int i=-40;i<=40;i++) for(int j=-40;j<=40;j++){ FacilityLayout.FacSite s=FacilityLayout.site(Q,sd,2,i,j); if(s!=null){n++; bt[s.type]++;} }
      System.out.printf("radius %d seed %d: r2=%.0f sites=%d byType=%s%n",rad,sd,Q.layerRadius(2),n,java.util.Arrays.toString(bt));
    }
    { long seed=seeds[0]; int[] bt=new int[8]; int n=0, rimFail=0;
      for(int i=-40;i<=40;i++) for(int j=-40;j<=40;j++){ FacilityLayout.FacSite s=FacilityLayout.site(P,seed,2,i,j); if(s!=null){n++; bt[s.type]++;} }
      System.out.println("user seed: sites="+n+" byType="+java.util.Arrays.toString(bt)+" r2="+P.layerRadius(2));
      int in=0; for(int i=-40;i<=40;i++) for(int j=-40;j<=40;j++) if(CityLayout.insideRim(P,seed,2,i*C+C/2,j*C+C/2)) in++;
      System.out.println("cell centers inside rim k2: "+in); }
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
