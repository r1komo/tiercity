package com.example.tiercity;
/** 전선 끝이 블록 속에 박혀 있는지: 모든 전선 연결의 상대 끝 좌표에 놓인 블록을 본다(완목/연결점이 아니고 단단한 블록이면 박힘). */
public class WireEnd {
  public static void main(String[] a){
    CityLayout.Params P=Phase1.T; long seed=Phase1.seed;
    int links=0, inSolid=0, intoAir=0; int[] byLayer=new int[3];
    for(int x=-700;x<700;x++) for(int z=-700;z<700;z++){
      CityLayout.Column c=CityLayout.column(P,seed,x,z);
      for(int k=0;k<c.decor().length;k++){ DistrictLayout.Decor d=c.decor()[k]; if(d==null) continue;
        for(int[] l:DistrictLayout.wireLinks(d,x,z)){ links++;
          CityLayout.Column t=CityLayout.column(P,seed,l[1],l[3]);
          String b=CityLayout.block(seed,t,l[1],l[2],l[3]).toString();
          if(b.equals("AIR")||b.equals("SNOW")) { intoAir++; continue; }
          if(b.equals("ANDESITE_WALL")||b.equals("LIGHTNING_ROD")) continue;   // 완목/연결점(시험용 대체 블록)
          inSolid++; byLayer[k]++;
          if(inSolid<=8) System.out.printf("  박힘: (%d,%d,%d) -> (%d,%d,%d) %s%n",x,l[0],z,l[1],l[2],l[3],b);
        } }
    }
    System.out.printf("전선 %d개, 끝이 허공(끊어진 전선) %d, 블록 속에 박힘 %d (1층 %d, 2층 %d)%n",links,intoAir,inSolid,byLayer[0],byLayer[1]);
  }
}
