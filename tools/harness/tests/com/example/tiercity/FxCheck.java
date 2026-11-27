package com.example.tiercity;
public class FxCheck { public static void main(String[] a){
  long seed=0x1234567890ABCDEFL; CityLayout.Params T=Phase1.T;
  for (int k=0;k<2;k++){
    int arms=0, pipes=0, bad=0, drains=0, dbad=0, wires=0, poles=0, linked=0;
    for (int i=-4;i<=4;i++) for (int j=-4;j<=4;j++){
      DistrictLayout.Lot lot=DistrictLayout.lot(T,seed,k,i,j);
      if (lot.buckets==null) continue;
      java.util.HashSet<DistrictLayout.Alley> als=new java.util.HashSet<>();
      for (java.util.ArrayList<Landmarks.Piece> l: lot.buckets) if (l!=null) for (Landmarks.Piece pc: l) if (pc instanceof DistrictLayout.Alley al) als.add(al);
      for (DistrictLayout.Alley al: als) for (DistrictLayout.Fx f: al.fx){
        if (f.type==0 && f.r==0){ pipes++;
          // 끝 또는 벽쪽 이웃에 실제 블록이 있는지
          boolean ok=false;
          int[][] cells = f.axis==0 ? new int[][]{{f.x0-1,f.z0},{f.x1+1,f.z0},{f.x0,f.z0-1},{f.x0,f.z0+1}} : new int[][]{{f.x0,f.z0-1},{f.x0,f.z1+1},{f.x0-1,f.z0},{f.x0+1,f.z0}};
          for (int[] c: cells){ DistrictLayout.Building b=DistrictLayout.buildingAt(T,seed,k,c[0],c[1]); if (b!=null && b.block(seed,c[0],f.y,c[1],b.base-1)!=null) ok=true; }
          if(!ok) bad++; }
        if (f.type==3){ drains++; boolean ok=true; for (int y=f.y-2;y<=f.y;y++){ boolean any=false; for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){ DistrictLayout.Building b=DistrictLayout.buildingAt(T,seed,k,f.x0+d[0],f.z0+d[1]); if(b!=null&&b.block(seed,f.x0+d[0],y,f.z0+d[1],b.base-1)!=null) any=true;} if(!any) ok=false;} if(!ok) dbad++; }
        if (f.type==4) wires++;
      }
    }
    // 전봇대
    for (int x=200;x<800;x+=1) for (int z=-800;z<-200;z++) {
      CityLayout.Layer l=CityLayout.baseLayer(T,seed,k,x,z); if(l==null) continue;
      DistrictLayout.Decor d=DistrictLayout.decorate(T,seed,k,x,z,l); if(d==null||d.pole!=1) continue; poles++; if(d.armTo!=null) for (int[] t: d.armTo) if (t!=null) linked++; arms+=d.poleArms; }
    System.out.printf("%d층: 가는 배관 %d (벽에 안 닿음 %d), 배수관 %d (끝이 벽에 안 닿음 %d), 골목 전선 %d, 전봇대(샘플) %d, 완목 %d, 이어진 전선 %d%n",k+1,pipes,bad,drains,dbad,wires,poles,arms,linked);
  }
}}
