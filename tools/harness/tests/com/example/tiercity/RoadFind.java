package com.example.tiercity;
/** 도로 찾기: x를 고정하고 z를 훑어 도로(연석 포함) 구간을 출력. 인자: k x z0 z1 */
public class RoadFind {
  public static void main(String[] a){
    long seed = 0x1234567890ABCDEFL; CityLayout.Params P = CityLayout.Params.DEFAULT;
    int k=Integer.parseInt(a[0]), x=Integer.parseInt(a[1]), z0=Integer.parseInt(a[2]), z1=Integer.parseInt(a[3]);
    int start=Integer.MIN_VALUE;
    for (int z=z0; z<=z1+1; z++){ boolean r = z<=z1 && DistrictLayout.roadAt(P,seed,k,x,z);
      if (r && start==Integer.MIN_VALUE) start=z; if (!r && start!=Integer.MIN_VALUE){ System.out.printf("x=%d 도로 z %d..%d, 판 윗면 %s%n", x, start, z-1, CityLayout.standAt(P,seed,k,x,(start+z-1)/2)); start=Integer.MIN_VALUE; } }
  }
}
