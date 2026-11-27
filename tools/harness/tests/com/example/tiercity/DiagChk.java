package com.example.tiercity;
public class DiagChk { public static void main(String[] a){
  long seed=0x1234567890ABCDEFL; CityLayout.Params T=Phase1.T;
  for (int k=0;k<2;k++){ int poles=0; long hsum=0; int[] arms=new int[5]; int links=0,dang=0,okEnd=0,longD=0; long lsum=0;
  for (int x=200;x<800;x++) for (int z=-800;z<-200;z++){
    CityLayout.Layer l=CityLayout.baseLayer(T,seed,k,x,z); if(l==null) continue;
    DistrictLayout.Decor d=DistrictLayout.decorate(T,seed,k,x,z,l); if(d==null||d.pole!=1) continue;
    poles++; hsum+=d.poleTop; arms[d.poleArms]++;
    for (int[] w: DistrictLayout.wireLinks(d,x,z)){ if (d.armRel==null) continue;
      int tx=w[1],ty=w[2],tz=w[3]; CityLayout.Layer tl=CityLayout.baseLayer(T,seed,k,tx,tz);
      DistrictLayout.Decor td= tl==null?null:DistrictLayout.decorate(T,seed,k,tx,tz,tl);
      boolean arm = td!=null && td.pole==1 && td.armRel!=null && java.util.Arrays.stream(td.armRel).anyMatch(r->td.top+r==ty);
      if (arm){ okEnd++; int L=Math.abs(tx-x)+Math.abs(tz-z); lsum+=L; if (Math.min(Math.abs(tx-x),Math.abs(tz-z))>=5) longD++; } else dang++;
      links++; }
  }
  System.out.printf("k%d 전봇대 %d 평균높이 %.1f 완목분포 %s 연결 %d(정상 %d, 끊김 %d, 대각 %d, 평균길이 %.1f)%n",k,poles,hsum*1.0/poles,java.util.Arrays.toString(arms),links,okEnd,dang,longD,lsum*1.0/Math.max(1,okEnd));
  }
}}
