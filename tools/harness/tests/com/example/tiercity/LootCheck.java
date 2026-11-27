package com.example.tiercity;
/** 전리품 통 개수: 층별로 1000x1000 안(4층 설정). 아래 칸이 막혀 있는지(공중에 뜬 통)도 센다. */
public class LootCheck {
  public static void main(String[] a){
    CityLayout.Params P=FacCheck.T; long seed=FacCheck.seed;
    int[] cnt=new int[4], floating=new int[4];
    for(int x=-500;x<500;x++) for(int z=-500;z<500;z++){
      CityLayout.Column c=CityLayout.column(P,seed,x,z);
      for(int k=0;k<4;k++){ DistrictLayout.Decor d=c.decor()[k]; if(d==null) continue;
        for(int y=d.top;y<=d.maxY;y++){ var b=DistrictLayout.decorBlock(seed,d,x,y,z); if(b==null||!b.toString().equals("BARREL")) continue;
          cnt[k]++; if(CityLayout.block(seed,c,x,y-1,z).isAir()) floating[k]++; } }
    }
    for(int k=0;k<4;k++) System.out.printf("층 %d: 통 %d (뜬 것 %d)%n",k,cnt[k],floating[k]);
  }
}
