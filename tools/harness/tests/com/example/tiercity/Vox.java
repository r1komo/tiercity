package com.example.tiercity;
import java.io.*; import java.util.*;
public class Vox {
  public static void main(String[] a) throws Exception {
    long seed=0x1234567890ABCDEFL; CityLayout.Params T=Phase1.T;
    int x0=Integer.parseInt(a[0]), z0=Integer.parseInt(a[1]), nx=Integer.parseInt(a[2]), nz=Integer.parseInt(a[3]), y0=Integer.parseInt(a[4]), ny=Integer.parseInt(a[5]);
    Map<String,Integer> pal=new LinkedHashMap<>(); pal.put("AIR",0);
    byte[] d=new byte[nx*nz*ny];
    for (int i=0;i<nx;i++) for (int k=0;k<nz;k++){ int x=x0+i,z=z0+k; CityLayout.Column c=CityLayout.column(T,seed,x,z);
      for (int j=0;j<ny;j++){ String n=CityLayout.block(seed,c,x,y0+j,z).toString(); Integer id=pal.get(n); if(id==null){id=pal.size();pal.put(n,id);} d[(j*nz+k)*nx+i]=(byte)(int)id; } }
    try (DataOutputStream o=new DataOutputStream(new FileOutputStream(a[6]))) { o.writeInt(nx);o.writeInt(nz);o.writeInt(ny);o.writeInt(pal.size()); for(String n:pal.keySet()) o.writeUTF(n); o.write(d); }
  }
}
