package com.example.tiercity;
/** 판 반지름이 작은 설정(사용자 세계, 반지름 2000·최상층 4000 → 모든 층 반지름 2000): 협곡·받침 원기둥·급유탑·1층 구역 수와 컬럼 계산 오류 없음. */
public class SmallWorld {
  public static void main(String[] a){
    long seed = 0x1234567890ABCDEFL;
    CityLayout.Params P = new CityLayout.Params(2000,300,0,96,2,8,0.03,0.08,0.25,2.0,0.2,10.0,0.06,0.4,5,4,4000,0.75,0,1.0,160);
    for (int k=0;k<4;k++) System.out.printf("%d층 반지름 %.0f%n", k, P.layerRadius(k));
    int trench=0, bridge=0, multi=0, sup=0, cols=0, fuel=0, stilt=0, forest=0; int[] o=new int[7];
    java.util.HashSet<Object> seen=new java.util.HashSet<>();
    for (int x=-2100;x<=2100;x+=6) for (int z=-2100;z<=2100;z+=6){
      CityLayout.Column c=CityLayout.column(P,seed,x,z); cols++;
      if (c.tr()!=null){ trench++; if (c.tr()[0]==CityLayout.TR_BRIDGE) bridge++; }
      if (c.sup()!=null){ sup++; if (c.sup().length>1) multi++; }
      Landmarks.Piece p0=DistrictLayout.pieceAt(P,seed,0,x,z), p1=DistrictLayout.pieceAt(P,seed,1,x,z);
      if (p0 instanceof DistrictLayout.FuelTower && seen.add(p0)) fuel++;
      if (p1 instanceof DistrictLayout.StiltHouses && seen.add(p1)) stilt++;
      if (p1 instanceof DistrictLayout.PoleForest && seen.add(p1)) forest++;
    }
    System.out.printf("표본 %d: 협곡 칸 %d(다리 %d), 받침 원기둥 칸 %d(두 층 이상 겹침 %d), 급유탑 %d, 외기둥 아파트 부지 %d, 쇠기둥 숲 %d%n", cols, trench, bridge, sup, multi, fuel, stilt, forest);
  }
}
