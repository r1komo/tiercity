package com.example.tiercity;
public class Speed {
  public static void main(String[] a){
    long seed=0x1234567890ABCDEFL; CityLayout.Params D=CityLayout.Params.DEFAULT;
    for (int round=0; round<2; round++){
      long t0=System.nanoTime(); int n=0;
      for (int x=0;x<300;x++) for (int z=0;z<300;z++){ CityLayout.column(D,seed,round*1000+5000+x,5000+z); n++; }
      System.out.printf("일반 구역(4층): 청크당 %.2fms%n",(System.nanoTime()-t0)/1e6/n*256);
    }
    // 탑 청크: 컬럼 + 모든 높이 블록 계산
    long t0=System.nanoTime(); int n=0;
    for (int x=-40;x<40;x++) for (int z=-40;z<40;z++){ CityLayout.Column c=CityLayout.column(D,seed,x,z); n++;
      if (c.hasTower()) for (int y=0;y<=c.topSolid();y++) CityLayout.block(seed,c,x,y,z); }
    System.out.printf("탑 구역(4층 탑, 높이 608): 청크당 %.1fms%n",(System.nanoTime()-t0)/1e6/n*256);
    System.out.println("스폰 -> "+java.util.Arrays.toString(CityLayout.nearestDeck(D,seed,300,0,2048,0)));
  }
}
