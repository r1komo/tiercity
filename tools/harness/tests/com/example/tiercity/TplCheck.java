package com.example.tiercity;
import java.util.*;
/** 템플릿 자리: 층별 개수(2000x2000), 자리 발밑이 판인지, spotsNear가 spot과 같은 결과인지. */
public class TplCheck {
  public static void main(String[] a){
    CityLayout.Params P=FacCheck.T; long seed=FacCheck.seed;
    int[] cnt=new int[4]; int bad=0;
    Set<String> direct=new HashSet<>();
    for(int ci=-6;ci<6;ci++) for(int cj=-6;cj<6;cj++) for(int k=0;k<4;k++){
      TemplateSites.Spot s=TemplateSites.spot(P,seed,k,ci,cj); if(s==null) continue; cnt[k]++; direct.add(s.toString());
      CityLayout.Column c=CityLayout.column(P,seed,s.x(),s.z());
      if(CityLayout.block(seed,c,s.x(),s.y()-1,s.z()).isAir()) bad++;
    }
    Set<String> viaChunks=new HashSet<>(); Set<String> roads=new HashSet<>(); int[] rb={0};
    for(int cx=-6*TemplateSites.CELL;cx<6*TemplateSites.CELL;cx+=16) for(int cz=-6*TemplateSites.CELL;cz<6*TemplateSites.CELL;cz+=16)
      for(TemplateSites.Spot s:TemplateSites.spotsNear(P,seed,cx,cz)){ if(s.road()){ roads.add(s.toString()); var cc=CityLayout.column(P,seed,s.x(),s.z()); if(CityLayout.block(seed,cc,s.x(),s.y()-1,s.z()).isAir()) rb[0]++; } else viaChunks.add(s.toString()); }
    System.out.printf("자리: 1층 %d, 2층 %d, 3층 %d, 4층 %d / 발밑이 공기 %d / 청크 조회와 일치 %b (%d vs %d)%n",
      cnt[0],cnt[1],cnt[2],cnt[3],bad,direct.equals(viaChunks),direct.size(),viaChunks.size()); System.out.println("road wrecks "+roads.size()+" floating "+rb[0]);
  }
}
