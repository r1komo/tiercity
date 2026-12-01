package com.example.tiercity;
/** 0층 협곡(v0.73): 원점 둘레 협곡 선·다리 목록, 협곡 안 건물 0, 다리 윗면이 양쪽 판과 이어지는지(가로질러 서는 높이 차 ≤ 1). */
public class TrenchCheck {
  public static void main(String[] a){
    long seed = 0x1234567890ABCDEFL; CityLayout.Params P = CityLayout.Params.DEFAULT;
    int bridges=0, okBridges=0, bldIn=0, samples=0;
    int[] o=new int[7];
    for (int axis=0; axis<2; axis++) for (int ii=-3; ii<=3; ii++){
      int base=ii*CityLayout.TR_SPACING+384;
      // 선이 있는지: 선 가운데 근처에서 판정
      boolean any=false; int firstBridge=Integer.MIN_VALUE;
      for (int v=-6000; v<=6000; v+=7){
        for (int u=base-120; u<=base+120; u+=3){
          int x=axis==0?u:v, z=axis==0?v:u;
          int kind=CityLayout.trenchAt(P,seed,x,z,o);
          if (kind==CityLayout.TR_NONE) continue;
          any=true;
          if (kind==CityLayout.TR_IN && (v+6000)%91==0){ samples++; if (DistrictLayout.buildingAt(P,seed,0,x,z)!=null) bldIn++; }
          if (kind==CityLayout.TR_BRIDGE && o[1]==0 && Math.abs(o[3])<=1 && (firstBridge==Integer.MIN_VALUE || Math.abs(v-firstBridge)>100)){
            firstBridge=v; bridges++;
            // 다리를 가로질러 서는 높이
            int prev=Integer.MIN_VALUE, maxStep=0; boolean gap=false; StringBuilder prof=new StringBuilder();
            int c=u-o[3];
            for (int w=c-o[4]-10; w<=c+o[4]+10; w++){
              int xx=axis==0?w:v, zz=axis==0?v:w;
              CityLayout.Column col=CityLayout.column(P,seed,xx,zz);
              int top=-1; for (int y=CityLayout.layerBase(0)+8; y>=CityLayout.TR_FLOOR; y--){ if(!CityLayout.block(seed,col,xx,y,zz).isAir() && CityLayout.block(seed,col,xx,y+1,zz).isAir() && CityLayout.block(seed,col,xx,y+2,zz).isAir()){ top=y; break; } }
              if (top<CityLayout.layerBase(0)-20) gap=true; prof.append(top<0?"_":String.valueOf(top-CityLayout.layerBase(0))).append(' ');
              if (prev!=Integer.MIN_VALUE) maxStep=Math.max(maxStep,Math.abs(top-prev));
              prev=top;
            }
            boolean ok=!gap && maxStep<=1; if (ok) okBridges++;
            System.out.printf("  다리: 축 %d 선 %d, (%d,%d) 반폭 %d, 가로질러 최대 단차 %d%s%n", axis, ii, axis==0?c:v, axis==0?v:c, o[4], maxStep, gap?" (끊김)":"");
            if (!ok) System.out.println("    높이(판 기준): "+prof);
          }
        }
      }
      if (any) System.out.printf("협곡 선: 축 %d 번호 %d (기준 %d)%n", axis, ii, base);
    }
    System.out.printf("다리 %d개 중 건널 수 있음 %d, 협곡 안 표본 %d 중 건물 %d%n", bridges, okBridges, samples, bldIn);
  }
}
