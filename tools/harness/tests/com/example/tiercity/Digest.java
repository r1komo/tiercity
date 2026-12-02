package com.example.tiercity;
/**
 * 생성 결과 지문: 몇 구역의 모든 블록(전체 높이)을 해시해 출력. 최적화 전후에 같은 값이 나오면 생성 결과가 바뀌지 않은 것.
 * 인자 없으면 기본 구역들(탑·판상 도시·협곡·시설층 근처). 인자: x,z,반폭 를 여러 번.
 */
public class Digest {
  public static void main(String[] a){
    long seed=0x1234567890ABCDEFL;
    int[][] regs = a.length>=3 ? new int[a.length/3][] : new int[][]{{0,0,64},{300,300,40},{384,1500,40},{-2400,900,40},{5000,-3000,32}};
    if (a.length>=3) for (int q=0;q<a.length/3;q++) regs[q]=new int[]{Integer.parseInt(a[3*q]),Integer.parseInt(a[3*q+1]),Integer.parseInt(a[3*q+2])};
    CityLayout.Params P=CityLayout.Params.DEFAULT;
    long all=1469598103934665603L;
    for (int[] r: regs){
      long h=1469598103934665603L, t0=System.nanoTime();
      java.util.IdentityHashMap<Object,Integer> ids=new java.util.IdentityHashMap<>();
      for (int x=r[0]-r[2]; x<r[0]+r[2]; x++) for (int z=r[1]-r[2]; z<r[1]+r[2]; z++){
        CityLayout.Column c=CityLayout.column(P,seed,x,z);
        for (int y=CityLayout.MIN_Y; y<CityLayout.MIN_Y+CityLayout.HEIGHT; y++){
          Object s=CityLayout.block(seed,c,x,y,z);
          int id; if (s==null) id=0; else { Integer v=ids.get(s); if (v==null){ v=s.toString().hashCode(); ids.put(s,v);} id=v; }
          h=(h^id)*1099511628211L; h=(h^y)*1099511628211L;
        }
      }
      System.out.printf("(%d,%d) 반폭 %d: %016x  %.1fs%n", r[0], r[1], r[2], h, (System.nanoTime()-t0)/1e9);
      all=(all^h)*1099511628211L;
    }
    System.out.printf("전체 %016x%n", all);
  }
}
