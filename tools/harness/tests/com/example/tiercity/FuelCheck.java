package com.example.tiercity;
/** 급유탑(v0.73): 0층 판상 고층 도시의 급유탑 개수(원점 둘레 범위), 하나의 계단으로 발판까지 오를 수 있는지(서는 높이 단차 ≤ 1). */
public class FuelCheck {
  public static void main(String[] a){
    long seed = 0x1234567890ABCDEFL; CityLayout.Params P = CityLayout.Params.DEFAULT;
    java.util.HashSet<Long> seen=new java.util.HashSet<>(); int n=0; DistrictLayout.FuelTower first=null;
    int R=3000;
    for (int x=-R;x<=R;x+=12) for (int z=-R;z<=R;z+=12){
      Landmarks.Piece pc=DistrictLayout.pieceAt(P,seed,0,x,z);
      if (pc instanceof DistrictLayout.FuelTower){ DistrictLayout.FuelTower f=(DistrictLayout.FuelTower)pc; if (seen.add(((long)f.cx<<32)^(f.cz&0xffffffffL))){ n++; if(first==null) first=f; System.out.printf("  급유탑 (%d,%d) 바닥 %d%n", f.cx, f.cz, f.base); } }
    }
    System.out.printf("%dx%d 안 급유탑 %d개%n", 2*R, 2*R, n);
    if (first==null) return;
    // 계단을 따라 서는 높이: 각도를 조금씩 돌며 반지름 8.5에서 맨 위 서는 칸
    DistrictLayout.FuelTower f=first; int prev=-1, maxStep=0, maxH=0;
    for (int i=0;i<=540;i++){ double ang=f.a0+Math.toRadians(i); int x=f.cx+(int)Math.round(8.5*Math.cos(ang)), z=f.cz+(int)Math.round(8.5*Math.sin(ang));
      CityLayout.Column c=CityLayout.column(P,seed,x,z);
      int best=-1; for (int y=f.base+24;y>=f.base;y--){ String b=CityLayout.block(seed,c,x,y,z).toString(), b1=CityLayout.block(seed,c,x,y+1,z).toString(), b2=CityLayout.block(seed,c,x,y+2,z).toString();
        if (!b.equals("AIR") && b1.equals("AIR") && b2.equals("AIR") && y-f.base <= (int)(1+21*(i/540.0))+2){ best=y; break; } }
      if (prev>=0 && best>=0) maxStep=Math.max(maxStep, best-prev); if (best>=0){ prev=best; maxH=Math.max(maxH,best-f.base);} }
    System.out.printf("첫 급유탑 계단: 오르는 최대 단차 %d, 도달 높이 %d (발판 %d)%n", maxStep, maxH, DistrictLayout.FT_DRUM_H);
  }
}
