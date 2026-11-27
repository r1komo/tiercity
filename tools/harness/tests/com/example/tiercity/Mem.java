package com.example.tiercity;
public class Mem { public static void main(String[] a) throws Exception {
  long seed=0x1234567890ABCDEFL; CityLayout.Params T=Phase1.T;
  Runtime rt=Runtime.getRuntime();
  for (int k=0;k<2;k++){
    System.gc(); Thread.sleep(200); long m0=rt.totalMemory()-rt.freeMemory();
    java.util.ArrayList<Object> keep=new java.util.ArrayList<>();
    int n=0; for (int i=-8;i<8;i++) for (int j=-8;j<8;j++){ keep.add(DistrictLayout.lot(T,seed,k,i,j)); n++; }
    System.gc(); Thread.sleep(200); long m1=rt.totalMemory()-rt.freeMemory();
    System.out.printf("%d층 구획 %d개: %.1f MB (구획당 %.0f KB)%n",k+1,n,(m1-m0)/1e6,(m1-m0)/1e3/n);
  }
  // 칸 종류 캐시
  System.gc(); Thread.sleep(200); long m0=rt.totalMemory()-rt.freeMemory();
  for (int x=0;x<3000;x+=1) CityLayout.column(T,seed,x,(x*7)%3000);
  System.gc(); Thread.sleep(200); long m1=rt.totalMemory()-rt.freeMemory();
  System.out.printf("column 3000회 뒤 증가 %.1f MB%n",(m1-m0)/1e6);
}}
