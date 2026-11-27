package com.example.tiercity;
/** 시설층 철로를 따라가며 이웃 선로 블록 사이 높이 차를 센다: 0 평지, 1 오르막 철로로 이어짐, 2 이상 끊김. 이어진 구간 길이도. */
public class RailRide {
  public static void main(String[] a){
    CityLayout.Params P=FacCheck.T; long seed=FacCheck.seed; int K=2;
    long flat=0, step1=0, broken=0; int runs=0, longest=0; long runSum=0;
    for(int axis=0;axis<2;axis++) for(int i=-8;i<=8;i++){
      if(!FacilityLayout.railLine(seed,K,i,axis)) continue;
      int line=axis==0?DistrictLayout.lineX(seed,K,i):DistrictLayout.lineZ(seed,K,i);
      Integer prev=null; int run=0;
      for(int s=-2000;s<2000;s++){
        int x=axis==0?line+2:s, z=axis==0?s:line+2;
        DistrictLayout.Decor d=CityLayout.column(P,seed,x,z).decor()[K];
        Integer t=(d!=null&&d.st instanceof FacilityLayout.RailCol rc)?rc.base:null;
        if(t==null||prev==null){ if(run>0){runs++; runSum+=run; longest=Math.max(longest,run);} run=t==null?0:1; prev=t; continue; }
        int df=Math.abs(t-prev);
        if(df==0) flat++; else if(df==1) step1++; else broken++;
        if(df<=1) run++; else { runs++; runSum+=run; longest=Math.max(longest,run); run=1; }
        prev=t;
      }
      if(run>0){runs++; runSum+=run; longest=Math.max(longest,run);}
    }
    System.out.printf("철로 이음: 평지 %d, 한 칸 턱(오르막 철로) %d, 끊김(2칸 이상) %d / 이어진 구간 %d개, 평균 %d칸, 최장 %d칸%n",
      flat,step1,broken,runs,runSum/Math.max(1,runs),longest);
  }
}
