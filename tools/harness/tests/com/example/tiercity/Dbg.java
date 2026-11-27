package com.example.tiercity;
public class Dbg {
  public static void main(String[] a){
    long seed=0x1234567890ABCDEFL; CityLayout.Params T=Phase1.T;
    for (int[] q : new int[][]{{200,100}}){
      int ix=DistrictLayout.cellX(seed,0,q[0]), jz=DistrictLayout.cellZ(seed,0,q[1]);
      DistrictLayout.Lot l=DistrictLayout.lot(T,seed,0,ix,jz);
      System.out.printf("lot %d,%d district %d buildings %d buckets %s merged %b%n",ix,jz,l.district,l.buildings.length,l.buckets==null?"null":""+l.nbx,DistrictLayout.merged(T,seed,0,ix,jz));
      System.out.println(" lines x "+DistrictLayout.lineX(seed,0,ix)+".."+DistrictLayout.lineX(seed,0,ix+1)+" z "+DistrictLayout.lineZ(seed,0,jz)+".."+DistrictLayout.lineZ(seed,0,jz+1));
      for (DistrictLayout.Building b: l.buildings) System.out.printf("  b %d,%d-%d,%d floors %d vols %d%n",b.x0,b.z0,b.x1,b.z1,b.floors,b.vols.length);
    }
  }
}
