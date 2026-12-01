package com.example.tiercity;
/** 탑·받침 원기둥 자리 청크를 생성기처럼(한 칸씩 block) 채우는 시간. */
public class TowerSpeed {
  public static void main(String[] a){
    long seed = 0x1234567890ABCDEFL; CityLayout.Params P = CityLayout.Params.DEFAULT;
    int[][] chunks = {{96,0},{0,96},{48,48},{-112,16},{160,0}};
    for (int rep=0; rep<2; rep++) for (int[] ch : chunks){
      long t0=System.nanoTime(); long n=0;
      for (int lx=0;lx<16;lx++) for (int lz=0;lz<16;lz++){ int x=ch[0]+lx, z=ch[1]+lz; CityLayout.Column c=CityLayout.column(P,seed,x,z);
        if (c.hasTower()||c.hasElev()||c.hasSupport()){ int top=Math.min(CityLayout.MIN_Y+CityLayout.HEIGHT-1,c.topSolid()); for (int y=CityLayout.MIN_Y;y<=top;y++){ if(!CityLayout.block(seed,c,x,y,z).isAir()) n++; } } }
      if (rep==1) System.out.printf("청크 (%d,%d): %.1fms, 블록 %d%n", ch[0], ch[1], (System.nanoTime()-t0)/1e6, n);
    }
  }
}
