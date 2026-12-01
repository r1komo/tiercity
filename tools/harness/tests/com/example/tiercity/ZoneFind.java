package com.example.tiercity;
/** 1층 특별 구역(외기둥 위 아파트·쇠기둥 숲) 개수와 첫 자리. */
public class ZoneFind {
  public static void main(String[] a){
    long seed = 0x1234567890ABCDEFL; CityLayout.Params P = CityLayout.Params.DEFAULT;
    java.util.HashSet<Object> seen=new java.util.HashSet<>(); int bigN=0; int st=0, pf=0, houses=0, poles=0;
    for (int x=-3000;x<=3000;x+=10) for (int z=-3000;z<=3000;z+=10){
      Landmarks.Piece pc=DistrictLayout.pieceAt(P,seed,1,x,z);
      if (pc==null || !seen.add(pc)) continue;
      if (pc instanceof DistrictLayout.StiltHouses){ st++; houses+=((DistrictLayout.StiltHouses)pc).h.length; if (st<=2) System.out.printf("  외기둥 위 아파트 부지 (%d,%d)-(%d,%d) 바닥 %d%n", pc.x0,pc.z0,pc.x1,pc.z1,((DistrictLayout.StiltHouses)pc).base); }
      if (pc instanceof DistrictLayout.PoleForest){ pf++; poles+=1; if (pc.x1-pc.x0>120 && pf<=400 && (bigN++)<3) System.out.printf("  큰 쇠기둥 숲 부지 (%d,%d)-(%d,%d) 바닥 %d%n", pc.x0,pc.z0,pc.x1,pc.z1,((DistrictLayout.PoleForest)pc).base); }
    }
    System.out.printf("6000x6000 1층: 외기둥 위 아파트 부지 %d(집 %d), 쇠기둥 숲 부지 %d(기둥 %d)%n", st, houses, pf, poles);
  }
}
